package com.bromax.bromaxbattle.special;

import com.bromax.bromaxbattle.BromaxBattle;
import com.bromax.bromaxbattle.combat.CombatHandler;
import com.bromax.bromaxbattle.config.BromaxBattleConfig;
import com.bromax.bromaxbattle.overpower.network.OpNetwork;
import com.bromax.bromaxbattle.overpower.registry.OpRegistries;
import com.bromax.bromaxbattle.weapon.WeaponAttributes;
import com.bromax.bromaxbattle.weapon.WeaponRegistry;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server rules for special attacks. Hold the key: charging starts (only with a full attack bar and no
 * special cooldown), the player slows down. Attack once the charge is full: the special runs for its
 * fixed duration, dealing the weapon's damage-per-second over the charge and the special, times
 * {@code specials.damageMultiplier}, split over its hits. Then a long cooldown.
 */
public final class Specials {

    private static final java.util.UUID SLOW_ID = java.util.UUID.nameUUIDFromBytes("bromax_battle:special_charge".getBytes());

    private static final class Active {
        final SpecialAttack special;
        final long start;
        final float pool;
        final Item weapon;
        final int mainId;
        int tick = -1;
        boolean landed;

        Active(SpecialAttack special, long start, float pool, Item weapon, int mainId) {
            this.special = special;
            this.start = start;
            this.pool = pool;
            this.weapon = weapon;
            this.mainId = mainId;
        }
    }

    private static final Map<UUID, Long> CHARGING_SINCE = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> READY_AT = new ConcurrentHashMap<>();
    private static final Map<UUID, Active> ACTIVE = new ConcurrentHashMap<>();
    /** Game time until which projectiles bounce off the player (Spinning Wall and similar). */
    private static final ThreadLocal<Boolean> NO_KNOCKBACK = ThreadLocal.withInitial(() -> false);
    private static final Map<UUID, Long> DEFLECT_UNTIL = new ConcurrentHashMap<>();
    private static final net.minecraft.resources.ResourceKey<net.minecraft.world.damagesource.DamageType> PIERCE = damageType("special_pierce");
    private static final net.minecraft.resources.ResourceKey<net.minecraft.world.damagesource.DamageType> UNBLOCKABLE = damageType("special_unblockable");
    private static final net.minecraft.resources.ResourceKey<net.minecraft.world.damagesource.DamageType> PIERCE_UNBLOCKABLE = damageType("special_pierce_unblockable");

    private static net.minecraft.resources.ResourceKey<net.minecraft.world.damagesource.DamageType> damageType(String name) {
        return net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DAMAGE_TYPE,
                new ResourceLocation(BromaxBattle.MOD_ID, name));
    }

    public static void register() {
        MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.TickEvent.ServerTickEvent e) -> {
            if (e.phase != net.minecraftforge.event.TickEvent.Phase.END) return;
            for (ServerPlayer p : e.getServer().getPlayerList().getPlayers()) tick(p);
        });
        // Special hits push only as far as the special says: vanilla's knockback on every small hit would
        // shove the target out of reach of the next one
        MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.entity.living.LivingKnockBackEvent e) -> {
            if (NO_KNOCKBACK.get()) e.setCanceled(true);
        });
        // Marked targets take extra damage from everyone
        MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.entity.living.LivingHurtEvent e) -> {
            if (e.getEntity().hasEffect(OpRegistries.MARKED.get())) e.setAmount(e.getAmount() * BromaxBattleConfig.specialMarkBonus());
        });
        // Deflecting: projectiles that would hit the player bounce back instead
        MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.entity.ProjectileImpactEvent e) -> {
            if (!(e.getRayTraceResult() instanceof net.minecraft.world.phys.EntityHitResult hit)) return;
            if (!(hit.getEntity() instanceof ServerPlayer p)) return;
            Long until = DEFLECT_UNTIL.get(p.getUUID());
            if (until == null || p.level().getGameTime() > until) return;
            var proj = e.getProjectile();
            if (proj.getOwner() == p) return;
            e.setCanceled(true);
            proj.setDeltaMovement(proj.getDeltaMovement().scale(-0.4));
            proj.hurtMarked = true;
            p.serverLevel().playSound(null, p.getX(), p.getY(), p.getZ(), net.minecraft.sounds.SoundEvents.SHIELD_BLOCK,
                    SoundSource.PLAYERS, 0.8f, 1.3f);
        });
    }

    /** The special this player would use with the weapon in hand, in the given slot (else the type's other one). */
    public static SpecialAttack specialFor(Player player, int slot) {
        if (!BromaxBattleConfig.specialAttacks()) return null;
        WeaponAttributes attrs = WeaponRegistry.INSTANCE.getAttributes(player.getMainHandItem());
        if (attrs == null || attrs.category.isRanged()) return null;
        int s = slot == 1 ? 1 : 0;
        ResourceLocation id = attrs.specials[s] != null ? attrs.specials[s] : attrs.specials[1 - s];
        return id == null ? null : SpecialAttack.get(id);
    }

    public static boolean isBusy(UUID id) {
        return ACTIVE.containsKey(id) || CHARGING_SINCE.containsKey(id);
    }

    // ── charging ─────────────────────────────────────────────────────────────

    public static void onCharge(ServerPlayer player, boolean start) {
        UUID id = player.getUUID();
        long now = player.level().getGameTime();
        if (!start) {
            stopCharging(player);
            sync(player);
            return;
        }
        boolean ok = specialFor(player, 0) != null && !ACTIVE.containsKey(id)
                && now >= READY_AT.getOrDefault(id, 0L)
                && now >= CombatHandler.INSTANCE.attackReadyAt(id)
                && player.getAttackStrengthScale(0.5f) >= 0.9f
                && !player.hasEffect(OpRegistries.OVERPOWERED.get());
        if (ok) {
            CHARGING_SINCE.put(id, now);
            AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
            if (speed != null && speed.getModifier(SLOW_ID) == null)
                speed.addTransientModifier(new AttributeModifier(SLOW_ID, "bhb special charge", -0.4, AttributeModifier.Operation.MULTIPLY_TOTAL));
        }
        sync(player);
    }

    private static void stopCharging(ServerPlayer player) {
        CHARGING_SINCE.remove(player.getUUID());
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) speed.removeModifier(SLOW_ID);
    }

    public static void onUnleash(ServerPlayer player, int slot, int targetId) {
        UUID id = player.getUUID();
        long now = player.level().getGameTime();
        Long since = CHARGING_SINCE.get(id);
        int chargeTicks = BromaxBattleConfig.specialChargeTicks();
        SpecialAttack special = specialFor(player, slot);
        // a couple of ticks of slack for the network
        if (since == null || special == null || now - since < chargeTicks - 3) {
            stopCharging(player);
            sync(player);
            return;
        }
        stopCharging(player);
        float dps = (float) (player.getAttributeValue(Attributes.ATTACK_DAMAGE) * player.getAttributeValue(Attributes.ATTACK_SPEED));
        float pool = dps * (chargeTicks + special.duration) / 20f * BromaxBattleConfig.specialDamage();
        Active a = new Active(special, now, pool, player.getMainHandItem().getItem(), targetId);
        ACTIVE.put(id, a);
        CombatHandler.INSTANCE.lockAttacksUntil(id, now + special.duration);
        READY_AT.put(id, now + special.duration + BromaxBattleConfig.specialCooldownTicks());
        OpNetwork.sendToTrackingAndSelf(player, new OpNetwork.SpecialStart(player.getId(), special.id.toString()));
        sync(player);
        BromaxBattle.LOGGER.debug("[BHB] {} unleashed {} (pool {})", player.getName().getString(), special.id, pool);
    }

    private static void sync(ServerPlayer player) {
        long now = player.level().getGameTime();
        long ready = READY_AT.getOrDefault(player.getUUID(), 0L);
        int total = BromaxBattleConfig.specialCooldownTicks();
        OpNetwork.sendToPlayer(player, new OpNetwork.SpecialState(CHARGING_SINCE.containsKey(player.getUUID()),
                (int) Math.max(0, ready - now), Math.max(1, total)));
    }

    public static void forget(UUID id) {
        CHARGING_SINCE.remove(id);
        READY_AT.remove(id);
        ACTIVE.remove(id);
        DEFLECT_UNTIL.remove(id);
    }

    // ── running ──────────────────────────────────────────────────────────────

    /** Runs every tick for each online player (dev tests call it for their fake player). */
    public static void tick(ServerPlayer player) {
        UUID id = player.getUUID();
        if (CHARGING_SINCE.containsKey(id) && (player.hasEffect(OpRegistries.OVERPOWERED.get()) || !player.isAlive()
                || specialFor(player, 0) == null)) {
            stopCharging(player);
            sync(player);
        }
        Active a = ACTIVE.get(id);
        if (a == null) return;
        long t = player.level().getGameTime() - a.start;
        if (!player.isAlive() || player.getMainHandItem().getItem() != a.weapon) {
            ACTIVE.remove(id);
            return;
        }
        // run every tick we haven't yet (a lag spike skips none)
        for (int k = a.tick + 1; k <= t && k <= a.special.duration; k++) run(player, a, k);
        a.tick = (int) Math.min(t, a.special.duration);
        if (t >= a.special.duration) {
            ACTIVE.remove(id);
            player.resetAttackStrengthTicker();
        }
    }

    private static void run(ServerPlayer player, Active a, int tick) {
        ServerLevel level = player.serverLevel();
        for (SpecialAttack.Step s : a.special.steps) {
            if (s.tick() != tick || !s.server()) continue;
            try {
                switch (s.type()) {
                    case "sound" -> {
                        SoundEvent ev = BuiltInRegistries.SOUND_EVENT.get(new ResourceLocation(s.s("sound", "minecraft:entity.player.attack.sweep")));
                        if (ev != null) level.playSound(null, player.getX(), player.getY(), player.getZ(), ev, SoundSource.PLAYERS, s.f("volume", 1f), s.f("pitch", 1f));
                    }
                    case "particles" -> {
                        var type = BuiltInRegistries.PARTICLE_TYPE.get(new ResourceLocation(s.s("particle", "minecraft:crit")));
                        if (type instanceof ParticleOptions opt) {
                            Vec3 at = point(player, level, a, s);
                            float spread = s.f("spread", 0.3f);
                            level.sendParticles(opt, at.x, at.y, at.z, s.i("count", 8), spread, spread, spread, s.f("speed", 0.05f));
                        }
                    }
                    case "ring" -> {
                        // particles in a circle around the user: shockwaves
                        var type = BuiltInRegistries.PARTICLE_TYPE.get(new ResourceLocation(s.s("particle", "minecraft:cloud")));
                        if (type instanceof ParticleOptions opt) {
                            float r = s.f("radius", 3f);
                            int n = s.i("count", 24);
                            float speed = s.f("speed", 0.05f);
                            for (int k = 0; k < n; k++) {
                                double ang = Math.PI * 2 * k / n;
                                double cx = Math.cos(ang), cz = Math.sin(ang);
                                level.sendParticles(opt, player.getX() + cx * r, player.getY() + s.f("height", 0.2f), player.getZ() + cz * r,
                                        0, cx, 0.05, cz, speed);
                            }
                        }
                    }
                    case "line" -> {
                        // particles along a straight line ahead of the user: fissures, paths
                        var type = BuiltInRegistries.PARTICLE_TYPE.get(new ResourceLocation(s.s("particle", "minecraft:crit")));
                        if (type instanceof ParticleOptions opt) {
                            Vec3 fwd = flat(player);
                            float from = s.f("from", 1f), to = s.f("to", 5f);
                            int per = s.i("count", 4);
                            float spread = s.f("spread", 0.2f);
                            for (float d = from; d <= to; d += 0.5f) {
                                Vec3 at = player.position().add(fwd.scale(d)).add(0, s.f("height", 0.2f), 0);
                                level.sendParticles(opt, at.x, at.y, at.z, per, spread, spread * 0.5, spread, s.f("speed", 0.02f));
                            }
                        }
                    }
                    case "behind" -> {
                        // step behind the main target, facing it
                        LivingEntity t = mainTarget(player, level, a, s.f("range", 5f));
                        if (t != null) {
                            Vec3 dir = t.position().subtract(player.position());
                            dir = new Vec3(dir.x, 0, dir.z).normalize();
                            Vec3 to = t.position().add(dir.scale(t.getBbWidth() * 0.5 + s.f("distance", 1.0f)));
                            if (level.noCollision(player, player.getBoundingBox().move(to.subtract(player.position())))) {
                                float yaw = (float) (Math.atan2(-(-dir.x), -dir.z) * 180 / Math.PI);
                                level.sendParticles(net.minecraft.core.particles.ParticleTypes.LARGE_SMOKE,
                                        player.getX(), player.getY() + 1, player.getZ(), 12, 0.3, 0.5, 0.3, 0.02);
                                player.moveTo(to.x, to.y, to.z, yaw, player.getXRot());
                                player.connection.teleport(to.x, to.y, to.z, yaw, player.getXRot());
                            }
                        }
                    }
                    case "lightning" -> {
                        // a lightning strike that only looks real: no fire, no damage of its own
                        Vec3 at = point(player, level, a, s);
                        var bolt = net.minecraft.world.entity.EntityType.LIGHTNING_BOLT.create(level);
                        if (bolt != null) {
                            bolt.moveTo(at.x, Math.floor(at.y - 0.5), at.z);
                            bolt.setVisualOnly(true);
                            level.addFreshEntity(bolt);
                        }
                    }
                    case "deflect" -> DEFLECT_UNTIL.put(player.getUUID(), level.getGameTime() + s.i("ticks", 30));
                    case "move" -> {
                        Vec3 fwd = flat(player);
                        player.setDeltaMovement(fwd.scale(s.f("forward", 0f)).add(0, s.f("up", 0f), 0));
                        player.hurtMarked = true;
                    }
                    default -> { }
                }
            } catch (Exception e) {
                BromaxBattle.LOGGER.warn("[BHB] Special step {} failed: {}", s.type(), e.toString());
            }
        }
        for (SpecialAttack.Hit h : a.special.hits) if (h.tick() == tick) hit(player, level, a, h);
    }

    private static void hit(ServerPlayer player, ServerLevel level, Active a, SpecialAttack.Hit h) {
        LivingEntity main = mainTarget(player, level, a, h.range());
        List<LivingEntity> targets = new ArrayList<>();
        if (main != null) targets.add(main);
        if (h.shape() != SpecialAttack.Shape.TARGET) {
            Vec3 fwd = flat(player);
            Vec3 eye = player.getEyePosition();
            Vec3 end = eye.add(player.getLookAngle().scale(h.range()));
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(h.range(), 2, h.range()),
                    e -> e != main && fair(player, e))) {
                Vec3 to = e.position().subtract(player.position());
                boolean in = switch (h.shape()) {
                    case FRONT -> to.horizontalDistance() <= h.range() && new Vec3(to.x, 0, to.z).normalize().dot(fwd) >= 0;
                    case AROUND -> to.horizontalDistance() <= h.range();
                    case LINE -> e.getBoundingBox().inflate(0.5).clip(eye, end).isPresent();
                    default -> false;
                };
                if (in) targets.add(e);
            }
        }
        float side = BromaxBattleConfig.specialSideShare();
        Vec3 fwd = flat(player);
        var typeKey = h.pierce() ? (h.unblockable() ? PIERCE_UNBLOCKABLE : PIERCE) : (h.unblockable() ? UNBLOCKABLE : null);
        var source = typeKey != null
                ? new net.minecraft.world.damagesource.DamageSource(level.registryAccess()
                        .registryOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE).getHolderOrThrow(typeKey), player)
                : player.damageSources().playerAttack(player);
        for (LivingEntity e : targets) {
            float amount = a.pool * h.share() * (e == main ? 1f : side);
            if (h.shieldbreak() && e instanceof Player blocker && blocker.isBlocking()) {
                blocker.disableShield(true);
                level.playSound(null, e.getX(), e.getY(), e.getZ(), net.minecraft.sounds.SoundEvents.SHIELD_BREAK, SoundSource.PLAYERS, 1f, 0.9f);
            }
            if (h.dismount() && e.isPassenger()) e.stopRiding();
            if (h.wounded() != 1f && e.getHealth() < e.getMaxHealth() * 0.5f) amount *= h.wounded();
            e.invulnerableTime = 0; // multi-hits must all land
            boolean landed;
            NO_KNOCKBACK.set(true);
            try {
                landed = e.hurt(source, amount);
            } finally {
                NO_KNOCKBACK.set(false);
            }
            if (!landed) continue;
            if (h.knockback() > 0) e.knockback(h.knockback(), -fwd.x, -fwd.z);
            if (h.launch() > 0) e.setDeltaMovement(e.getDeltaMovement().add(0, h.launch(), 0));
            if (h.pull() > 0) {
                Vec3 to = player.position().subtract(e.position());
                double d = to.horizontalDistance();
                if (d > 1.5) e.setDeltaMovement(e.getDeltaMovement().add(to.x / d * h.pull(), 0.15, to.z / d * h.pull()));
            }
            if (h.knockback() > 0 || h.launch() > 0 || h.pull() > 0) e.hurtMarked = true;
            if (h.fireTicks() > 0) e.setRemainingFireTicks(Math.max(e.getRemainingFireTicks(), h.fireTicks()));
            for (SpecialAttack.Effect ef : h.effects()) {
                var effect = BuiltInRegistries.MOB_EFFECT.get(ef.id());
                if (effect != null)
                        e.addEffect(new net.minecraft.world.effect.MobEffectInstance(effect, ef.ticks(), ef.amplifier(), false, true, true), player);
            }
            if (e == main && !a.landed) {
                // once per special, like a single swing: every multi-hit counting would pile on Overpower
                // pressure and weapon wear
                a.landed = true;
                MinecraftForge.EVENT_BUS.post(new com.bromax.bromaxbattle.api.BhbHitEvent(player, e, null,
                        WeaponRegistry.INSTANCE.getAttributes(player.getMainHandItem()).category, false));
                {
                    var weapon = player.getMainHandItem();
                    weapon.hurtEnemy(e, player);
                }
            }
        }
    }

    /** The entity the player aimed at when unleashing, else the nearest enemy ahead. */
    private static LivingEntity mainTarget(ServerPlayer player, ServerLevel level, Active a, float range) {
        Entity aimed = level.getEntity(a.mainId);
        if (aimed instanceof LivingEntity le && le.isAlive() && fair(player, le) && le.distanceTo(player) <= range + 2.5f) return le;
        Vec3 fwd = flat(player);
        LivingEntity best = null;
        double bestD = Double.MAX_VALUE;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(range, 2, range), e -> fair(player, e))) {
            Vec3 to = e.position().subtract(player.position());
            double d = to.horizontalDistance();
            if (d > range || new Vec3(to.x, 0, to.z).normalize().dot(fwd) < 0.5) continue;
            if (d < bestD) { bestD = d; best = e; }
        }
        return best;
    }

    private static Vec3 point(ServerPlayer player, ServerLevel level, Active a, SpecialAttack.Step s) {
        Vec3 fwd = flat(player);
        Vec3 right = new Vec3(-fwd.z, 0, fwd.x);
        switch (s.s("at", "weapon")) {
            case "target": {
                LivingEntity t = mainTarget(player, level, a, 6f);
                if (t != null) return t.position().add(0, t.getBbHeight() * 0.5, 0);
                // fall through to in front
            }
            case "front":
                return player.position().add(fwd.scale(s.f("forward", 2f))).add(0, s.f("height", 0.2f), 0);
            case "player":
                return player.position().add(0, s.f("height", 1f), 0);
            default:
                return player.position().add(fwd.scale(s.f("forward", 0.8f))).add(right.scale(s.f("side", 0f))).add(0, s.f("height", 1.5f), 0);
        }
    }

    private static Vec3 flat(Player player) {
        float yaw = player.getYRot() * ((float) Math.PI / 180f);
        return new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
    }

    /** Hits skip the user, their allies and pets, other players they can't hurt, and armour stands. */
    private static boolean fair(Player attacker, LivingEntity e) {
        if (e == attacker || !e.isAlive() || e instanceof ArmorStand || e.isAlliedTo(attacker)) return false;
        if (e instanceof OwnableEntity o && attacker.getUUID().equals(o.getOwnerUUID())) return false;
        return !(e instanceof Player p) || attacker.canHarmPlayer(p);
    }

    private Specials() {}
}
