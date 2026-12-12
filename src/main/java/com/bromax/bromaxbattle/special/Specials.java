package com.bromax.bromaxbattle.special;

import com.bromax.bromaxbattle.BromaxBattle;
import com.bromax.bromaxbattle.api.BhbHitEvent;
import com.bromax.bromaxbattle.combat.CombatHandler;
import com.bromax.bromaxbattle.config.BromaxBattleConfig;
import com.bromax.bromaxbattle.overpower.network.OpNetwork;
import com.bromax.bromaxbattle.overpower.registry.OpRegistries;
import com.bromax.bromaxbattle.weapon.WeaponAttributes;
import com.bromax.bromaxbattle.weapon.WeaponRegistry;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityOwnable;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.effect.EntityLightningBolt;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.entity.projectile.EntityFireball;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.CombatRules;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EntityDamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.LivingKnockBackEvent;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

import java.util.ArrayList;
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

    private static final UUID SLOW_ID = UUID.nameUUIDFromBytes("bromax_battle:special_charge".getBytes());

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
    private static final ThreadLocal<Boolean> NO_KNOCKBACK = ThreadLocal.withInitial(() -> false);
    /** Game time until which projectiles bounce off the player (Spinning Wall and similar). */
    private static final Map<UUID, Long> DEFLECT_UNTIL = new ConcurrentHashMap<>();

    public static void register() {
        MinecraftForge.EVENT_BUS.register(new Specials());
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        for (EntityPlayerMP p : FMLCommonHandler.instance().getMinecraftServerInstance().getPlayerList().getPlayers()) tick(p);
    }

    /**
     * Special hits push only as far as the special says: vanilla's knockback on every small hit would
     * shove the target out of reach of the next one.
     */
    @SubscribeEvent
    public void onKnockback(LivingKnockBackEvent e) {
        if (NO_KNOCKBACK.get()) e.setCanceled(true);
    }

    /** Marked targets take extra damage from everyone. */
    @SubscribeEvent
    public void onHurt(LivingHurtEvent e) {
        if (OpRegistries.MARKED != null && e.getEntityLiving().isPotionActive(OpRegistries.MARKED)) {
            e.setAmount(e.getAmount() * BromaxBattleConfig.specialMarkBonus());
        }
    }

    /** Deflecting: projectiles that would hit the player bounce back instead. */
    @SubscribeEvent
    public void onProjectile(ProjectileImpactEvent e) {
        if (e.getRayTraceResult() == null || !(e.getRayTraceResult().entityHit instanceof EntityPlayerMP)) return;
        EntityPlayerMP p = (EntityPlayerMP) e.getRayTraceResult().entityHit;
        Long until = DEFLECT_UNTIL.get(p.getUniqueID());
        if (until == null || p.world.getTotalWorldTime() > until) return;
        Entity proj = e.getEntity();
        if (owner(proj) == p) return;
        e.setCanceled(true);
        proj.motionX *= -0.4;
        proj.motionY *= -0.4;
        proj.motionZ *= -0.4;
        proj.velocityChanged = true;
        p.world.playSound(null, p.posX, p.posY, p.posZ, SoundEvents.ITEM_SHIELD_BLOCK, SoundCategory.PLAYERS, 0.8f, 1.3f);
    }

    private static Entity owner(Entity proj) {
        if (proj instanceof EntityArrow) return ((EntityArrow) proj).shootingEntity;
        if (proj instanceof EntityThrowable) return ((EntityThrowable) proj).getThrower();
        if (proj instanceof EntityFireball) return ((EntityFireball) proj).shootingEntity;
        return null;
    }

    /** The special this player would use with the weapon in hand, in the given slot (else the type's other one). */
    public static SpecialAttack specialFor(EntityPlayer player, int slot) {
        if (!BromaxBattleConfig.specialAttacks()) return null;
        WeaponAttributes attrs = WeaponRegistry.INSTANCE.getAttributes(player.getHeldItemMainhand());
        if (attrs == null || attrs.category.isRanged()) return null;
        int s = slot == 1 ? 1 : 0;
        ResourceLocation id = attrs.specials[s] != null ? attrs.specials[s] : attrs.specials[1 - s];
        return id == null ? null : SpecialAttack.get(id);
    }

    public static boolean isBusy(UUID id) {
        return ACTIVE.containsKey(id) || CHARGING_SINCE.containsKey(id);
    }

    // ── charging ─────────────────────────────────────────────────────────────

    public static void onCharge(EntityPlayerMP player, boolean start) {
        UUID id = player.getUniqueID();
        long now = player.world.getTotalWorldTime();
        if (!start) {
            stopCharging(player);
            sync(player);
            return;
        }
        Long ready = READY_AT.get(id);
        boolean ok = specialFor(player, 0) != null && !ACTIVE.containsKey(id)
                && now >= (ready == null ? 0L : ready)
                && now >= CombatHandler.INSTANCE.attackReadyAt(id)
                && player.getCooledAttackStrength(0.5f) >= 0.9f
                && !player.isPotionActive(OpRegistries.OVERPOWERED);
        if (ok) {
            CHARGING_SINCE.put(id, now);
            IAttributeInstance speed = player.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED);
            if (speed.getModifier(SLOW_ID) == null) {
                speed.applyModifier(new AttributeModifier(SLOW_ID, "bhb special charge", -0.4, 2).setSaved(false));
            }
        }
        sync(player);
    }

    private static void stopCharging(EntityPlayerMP player) {
        CHARGING_SINCE.remove(player.getUniqueID());
        player.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).removeModifier(SLOW_ID);
    }

    public static void onUnleash(EntityPlayerMP player, int slot, int targetId) {
        UUID id = player.getUniqueID();
        long now = player.world.getTotalWorldTime();
        Long since = CHARGING_SINCE.get(id);
        int chargeTicks = BromaxBattleConfig.specialChargeTicks();
        SpecialAttack special = specialFor(player, slot);
        // a couple of ticks of slack for the network
        if (Boolean.getBoolean("bhb.debug")) BromaxBattle.LOGGER.info("[BHB] unleash {} since={} now={} special={}", player.getName(), since, now, special == null ? null : special.id);
        if (since == null || special == null || now - since < chargeTicks - 3) {
            stopCharging(player);
            sync(player);
            return;
        }
        stopCharging(player);
        float dps = (float) (player.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue()
                * player.getEntityAttribute(SharedMonsterAttributes.ATTACK_SPEED).getAttributeValue());
        float pool = dps * (chargeTicks + special.duration) / 20f * BromaxBattleConfig.specialDamage();
        Active a = new Active(special, now, pool, player.getHeldItemMainhand().getItem(), targetId);
        ACTIVE.put(id, a);
        CombatHandler.INSTANCE.lockAttacksUntil(id, now + special.duration);
        READY_AT.put(id, now + special.duration + BromaxBattleConfig.specialCooldownTicks());
        OpNetwork.sendToTrackingAndSelf(player, new OpNetwork.SpecialStart(player.getEntityId(), special.id.toString()));
        sync(player);
        BromaxBattle.LOGGER.debug("[BHB] {} unleashed {} (pool {})", player.getName(), special.id, pool);
    }

    private static void sync(EntityPlayerMP player) {
        if (player.connection == null) return; // dev tests' fake players
        long now = player.world.getTotalWorldTime();
        Long ready = READY_AT.get(player.getUniqueID());
        int total = BromaxBattleConfig.specialCooldownTicks();
        OpNetwork.sendToPlayer(player, new OpNetwork.SpecialState(CHARGING_SINCE.containsKey(player.getUniqueID()),
                (int) Math.max(0, (ready == null ? 0L : ready) - now), Math.max(1, total)));
    }

    public static void forget(UUID id) {
        CHARGING_SINCE.remove(id);
        READY_AT.remove(id);
        ACTIVE.remove(id);
        DEFLECT_UNTIL.remove(id);
    }

    // ── running ──────────────────────────────────────────────────────────────

    /** Runs every tick for each online player (dev tests call it for their fake player). */
    public static void tick(EntityPlayerMP player) {
        UUID id = player.getUniqueID();
        if (CHARGING_SINCE.containsKey(id) && (player.isPotionActive(OpRegistries.OVERPOWERED) || !player.isEntityAlive()
                || specialFor(player, 0) == null)) {
            stopCharging(player);
            sync(player);
        }
        Active a = ACTIVE.get(id);
        if (a == null) return;
        long t = player.world.getTotalWorldTime() - a.start;
        if (!player.isEntityAlive() || player.getHeldItemMainhand().getItem() != a.weapon) {
            ACTIVE.remove(id);
            return;
        }
        // run every tick we haven't yet (a lag spike skips none)
        for (int k = a.tick + 1; k <= t && k <= a.special.duration; k++) run(player, a, k);
        a.tick = (int) Math.min(t, a.special.duration);
        if (t >= a.special.duration) {
            ACTIVE.remove(id);
            player.resetCooldown();
        }
    }

    private static EnumParticleTypes particle(String name) {
        int colon = name.indexOf(':');
        return EnumParticleTypes.getByName(colon >= 0 ? name.substring(colon + 1) : name);
    }

    private static void run(EntityPlayerMP player, Active a, int tick) {
        WorldServer level = player.getServerWorld();
        for (SpecialAttack.Step s : a.special.steps) {
            if (s.tick() != tick || !s.server()) continue;
            try {
                switch (s.type()) {
                    case "sound": {
                        SoundEvent ev = ForgeRegistries.SOUND_EVENTS.getValue(new ResourceLocation(s.s("sound", "minecraft:entity.player.attack.sweep")));
                        if (ev != null) level.playSound(null, player.posX, player.posY, player.posZ, ev, SoundCategory.PLAYERS, s.f("volume", 1f), s.f("pitch", 1f));
                        break;
                    }
                    case "particles": {
                        EnumParticleTypes type = particle(s.s("particle", "crit"));
                        if (type != null) {
                            Vec3d at = point(player, level, a, s);
                            float spread = s.f("spread", 0.3f);
                            level.spawnParticle(type, at.x, at.y, at.z, s.i("count", 8), spread, spread, spread, s.f("speed", 0.05f));
                        }
                        break;
                    }
                    case "ring": {
                        // particles in a circle around the user: shockwaves
                        EnumParticleTypes type = particle(s.s("particle", "cloud"));
                        if (type != null) {
                            float r = s.f("radius", 3f);
                            int n = s.i("count", 24);
                            float speed = s.f("speed", 0.05f);
                            for (int k = 0; k < n; k++) {
                                double ang = Math.PI * 2 * k / n;
                                double cx = Math.cos(ang), cz = Math.sin(ang);
                                level.spawnParticle(type, player.posX + cx * r, player.posY + s.f("height", 0.2f), player.posZ + cz * r,
                                        0, cx, 0.05, cz, speed);
                            }
                        }
                        break;
                    }
                    case "line": {
                        // particles along a straight line ahead of the user: fissures, paths
                        EnumParticleTypes type = particle(s.s("particle", "crit"));
                        if (type != null) {
                            Vec3d fwd = flat(player);
                            float from = s.f("from", 1f), to = s.f("to", 5f);
                            int per = s.i("count", 4);
                            float spread = s.f("spread", 0.2f);
                            for (float d = from; d <= to; d += 0.5f) {
                                Vec3d at = pos(player).add(fwd.scale(d)).addVector(0, s.f("height", 0.2f), 0);
                                level.spawnParticle(type, at.x, at.y, at.z, per, spread, spread * 0.5, spread, s.f("speed", 0.02f));
                            }
                        }
                        break;
                    }
                    case "behind": {
                        // step behind the main target, facing it
                        EntityLivingBase t = mainTarget(player, level, a, s.f("range", 5f));
                        if (t != null) {
                            Vec3d dir = pos(t).subtract(pos(player));
                            dir = new Vec3d(dir.x, 0, dir.z).normalize();
                            Vec3d to = pos(t).add(dir.scale(t.width * 0.5 + s.f("distance", 1.0f)));
                            AxisAlignedBB moved = player.getEntityBoundingBox().offset(to.x - player.posX, to.y - player.posY, to.z - player.posZ);
                            if (level.getCollisionBoxes(player, moved).isEmpty()) {
                                float yaw = (float) (Math.atan2(dir.x, -dir.z) * 180 / Math.PI);
                                level.spawnParticle(EnumParticleTypes.SMOKE_LARGE, player.posX, player.posY + 1, player.posZ, 12, 0.3, 0.5, 0.3, 0.02);
                                player.setPositionAndRotation(to.x, to.y, to.z, yaw, player.rotationPitch);
                                if (player.connection != null) player.connection.setPlayerLocation(to.x, to.y, to.z, yaw, player.rotationPitch);
                            }
                        }
                        break;
                    }
                    case "lightning": {
                        // a lightning strike that only looks real: no fire, no damage of its own
                        Vec3d at = point(player, level, a, s);
                        level.addWeatherEffect(new EntityLightningBolt(level, at.x, Math.floor(at.y - 0.5), at.z, true));
                        break;
                    }
                    case "deflect":
                        DEFLECT_UNTIL.put(player.getUniqueID(), level.getTotalWorldTime() + s.i("ticks", 30));
                        break;
                    case "move": {
                        Vec3d fwd = flat(player);
                        float f = s.f("forward", 0f);
                        player.motionX = fwd.x * f;
                        player.motionY = s.f("up", 0f);
                        player.motionZ = fwd.z * f;
                        player.velocityChanged = true;
                        break;
                    }
                    default:
                        break;
                }
            } catch (Exception e) {
                BromaxBattle.LOGGER.warn("[BHB] Special step {} failed: {}", s.type(), e.toString());
            }
        }
        for (SpecialAttack.Hit h : a.special.hits) if (h.tick() == tick) hit(player, level, a, h);
    }

    private static double horizontal(Vec3d v) {
        return Math.sqrt(v.x * v.x + v.z * v.z);
    }

    private static void hit(EntityPlayerMP player, WorldServer level, Active a, SpecialAttack.Hit h) {
        EntityLivingBase main = mainTarget(player, level, a, h.range());
        if (Boolean.getBoolean("bhb.debug")) BromaxBattle.LOGGER.info("[BHB] special {} hit at tick: main={}", a.special.id, main);
        List<EntityLivingBase> targets = new ArrayList<>();
        if (main != null) targets.add(main);
        if (h.shape() != SpecialAttack.Shape.TARGET) {
            Vec3d fwd = flat(player);
            Vec3d eye = player.getPositionEyes(1f);
            Vec3d end = eye.add(player.getLookVec().scale(h.range()));
            for (EntityLivingBase e : level.getEntitiesWithinAABB(EntityLivingBase.class,
                    player.getEntityBoundingBox().grow(h.range(), 2, h.range()), e -> e != main && fair(player, e))) {
                Vec3d to = pos(e).subtract(pos(player));
                boolean in;
                switch (h.shape()) {
                    case FRONT: in = horizontal(to) <= h.range() && new Vec3d(to.x, 0, to.z).normalize().dotProduct(fwd) >= 0; break;
                    case AROUND: in = horizontal(to) <= h.range(); break;
                    case LINE: in = e.getEntityBoundingBox().grow(0.5).calculateIntercept(eye, end) != null; break;
                    default: in = false;
                }
                if (in) targets.add(e);
            }
        }
        float side = BromaxBattleConfig.specialSideShare();
        Vec3d fwd = flat(player);
        // 1.12.2 has one flag for "past armour" and "past shields": an unblockable hit that armour should
        // still soften takes the armour off up front
        boolean bypass = h.pierce() || h.unblockable();
        DamageSource source = bypass ? new EntityDamageSource("player", player).setDamageBypassesArmor()
                : DamageSource.causePlayerDamage(player);
        for (EntityLivingBase e : targets) {
            float amount = a.pool * h.share() * (e == main ? 1f : side);
            if (h.shieldbreak() && e instanceof EntityPlayer && ((EntityPlayer) e).isActiveItemStackBlocking()) {
                ((EntityPlayer) e).disableShield(true);
                level.playSound(null, e.posX, e.posY, e.posZ, SoundEvents.ITEM_SHIELD_BREAK, SoundCategory.PLAYERS, 1f, 0.9f);
            }
            if (h.dismount() && e.isRiding()) e.dismountRidingEntity();
            if (h.wounded() != 1f && e.getHealth() < e.getMaxHealth() * 0.5f) amount *= h.wounded();
            if (h.unblockable() && !h.pierce()) {
                amount = CombatRules.getDamageAfterAbsorb(amount, (float) e.getTotalArmorValue(),
                        (float) e.getEntityAttribute(SharedMonsterAttributes.ARMOR_TOUGHNESS).getAttributeValue());
            }
            e.hurtResistantTime = 0; // multi-hits must all land
            boolean landed;
            NO_KNOCKBACK.set(true);
            try {
                landed = e.attackEntityFrom(source, amount);
            } finally {
                NO_KNOCKBACK.set(false);
            }
            if (Boolean.getBoolean("bhb.debug")) BromaxBattle.LOGGER.info("[BHB] special hit {} on {} for {}: landed={} hurtTime={} dead={}",
                    a.special.id, e.getName(), amount, landed, e.hurtResistantTime, e.isDead);
            if (!landed) continue;
            if (h.knockback() > 0) e.knockBack(player, h.knockback(), -fwd.x, -fwd.z);
            if (h.launch() > 0) e.motionY += h.launch();
            if (h.pull() > 0) {
                Vec3d to = pos(player).subtract(pos(e));
                double d = horizontal(to);
                if (d > 1.5) {
                    e.motionX += to.x / d * h.pull();
                    e.motionY += 0.15;
                    e.motionZ += to.z / d * h.pull();
                }
            }
            if (h.knockback() > 0 || h.launch() > 0 || h.pull() > 0) e.velocityChanged = true;
            if (h.fireTicks() > 0) e.setFire((h.fireTicks() + 19) / 20);
            for (SpecialAttack.Effect ef : h.effects()) {
                Potion potion = ForgeRegistries.POTIONS.getValue(ef.id());
                if (potion != null) e.addPotionEffect(new PotionEffect(potion, ef.ticks(), ef.amplifier(), false, true));
            }
            if (e == main && !a.landed) {
                // once per special, like a single swing: every multi-hit counting would pile on Overpower
                // pressure and weapon wear
                a.landed = true;
                WeaponAttributes attrs = WeaponRegistry.INSTANCE.getAttributes(player.getHeldItemMainhand());
                MinecraftForge.EVENT_BUS.post(new BhbHitEvent(player, e, null, attrs == null ? null : attrs.category, false));
                ItemStack weapon = player.getHeldItemMainhand();
                weapon.hitEntity(e, player);
            }
        }
    }

    /** The entity the player aimed at when unleashing, else the nearest enemy ahead. */
    private static EntityLivingBase mainTarget(EntityPlayerMP player, WorldServer level, Active a, float range) {
        Entity aimed = level.getEntityByID(a.mainId);
        if (aimed instanceof EntityLivingBase && aimed.isEntityAlive() && fair(player, (EntityLivingBase) aimed)
                && aimed.getDistance(player) <= range + 2.5f) return (EntityLivingBase) aimed;
        Vec3d fwd = flat(player);
        EntityLivingBase best = null;
        double bestD = Double.MAX_VALUE;
        for (EntityLivingBase e : level.getEntitiesWithinAABB(EntityLivingBase.class,
                player.getEntityBoundingBox().grow(range, 2, range), e -> fair(player, e))) {
            Vec3d to = pos(e).subtract(pos(player));
            double d = horizontal(to);
            if (d > range || new Vec3d(to.x, 0, to.z).normalize().dotProduct(fwd) < 0.5) continue;
            if (d < bestD) { bestD = d; best = e; }
        }
        return best;
    }

    private static Vec3d point(EntityPlayerMP player, WorldServer level, Active a, SpecialAttack.Step s) {
        Vec3d fwd = flat(player);
        Vec3d right = new Vec3d(-fwd.z, 0, fwd.x);
        Vec3d pos = pos(player);
        switch (s.s("at", "weapon")) {
            case "target": {
                EntityLivingBase t = mainTarget(player, level, a, 6f);
                if (t != null) return pos(t).addVector(0, t.height * 0.5, 0);
                // fall through to in front
            }
            case "front":
                return pos.add(fwd.scale(s.f("forward", 2f))).addVector(0, s.f("height", 0.2f), 0);
            case "player":
                return pos.addVector(0, s.f("height", 1f), 0);
            default:
                return pos.add(fwd.scale(s.f("forward", 0.8f))).add(right.scale(s.f("side", 0f))).addVector(0, s.f("height", 1.5f), 0);
        }
    }

    private static Vec3d flat(EntityPlayer player) {
        float yaw = player.rotationYaw * ((float) Math.PI / 180f);
        return new Vec3d(-Math.sin(yaw), 0, Math.cos(yaw));
    }

    /** Hits skip the user, their allies and pets, other players they can't hurt, and armour stands. */
    private static boolean fair(EntityPlayer attacker, EntityLivingBase e) {
        if (e == attacker || !e.isEntityAlive() || e instanceof EntityArmorStand || e.isOnSameTeam(attacker)) return false;
        if (e instanceof IEntityOwnable && attacker.getUniqueID().equals(((IEntityOwnable) e).getOwnerId())) return false;
        return !(e instanceof EntityPlayer) || attacker.canAttackPlayer((EntityPlayer) e);
    }

    private Specials() {}

    /** Where the entity is. Not getPositionVector(): Forge's FakePlayer reports (0, 0, 0) there. */
    private static Vec3d pos(net.minecraft.entity.Entity e) {
        return new Vec3d(e.posX, e.posY, e.posZ);
    }
}
