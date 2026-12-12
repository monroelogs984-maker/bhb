package com.bromax.bromaxbattle.combat;

import com.bromax.bromaxbattle.config.BromaxBattleConfig;
import com.bromax.bromaxbattle.overpower.network.OpNetwork;
import com.bromax.bromaxbattle.weapon.AttackDefinition;
import com.bromax.bromaxbattle.weapon.WeaponAttributes;
import com.bromax.bromaxbattle.weapon.WeaponCategory;
import com.bromax.bromaxbattle.weapon.WeaponRegistry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Charge attacks: hold the Charge Attack key and attack. The client sends an intent just before the
 * attack; the server starts the cooldown and arms the next main-hand hit, which then uses the weapon's
 * charge swing, deals {@code charge.damageMultiplier} and adds its weapon type's effect at impact.
 * A swing at empty air still spends the charge.
 */
public final class ChargeAttacks {

    /** What a weapon type's charge attack does on top of its damage. */
    public enum Style {
        /** Blunt and heavy weapons: big knockback that lifts the target. */
        HEAVY,
        /** Wide blades and polearms: a sweep that hits everything in front. */
        WIDE,
        /** Thrusting weapons: a lunge that pierces everything in a line. */
        THRUST,
        /** Quick blades: a guaranteed critical hit, and the charge comes back sooner. */
        QUICK
    }

    private static final int ARM_TICKS = 10;
    private static final float SIDE_HIT = 0.7f;
    private static final Map<UUID, Long> ARMED_UNTIL = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> READY_AT = new ConcurrentHashMap<>();

    public static Style style(WeaponCategory c) {
        switch (c) {
            case MACE: case WARHAMMER: case HAMMER: case FLAIL: case GREATHAMMER: case EXECUTIONER_SWORD:
            case GREATAXE: case QUARTERSTAFF: case STAFF: case NUNCHAKU: case GAUNTLETS:
                return Style.HEAVY;
            case RAPIER: case SPEAR: case TRIDENT: case LANCE: case PIKE: case STILETTO:
                return Style.THRUST;
            case SHORTSWORD: case SABRE: case KATANA: case DAGGER: case HUNTERS_KNIFE: case SAI:
            case HANDAXE: case SICKLE: case CLAW:
                return Style.QUICK;
            default:
                return Style.WIDE;
        }
    }

    /** The swing a charge attack plays: the weapon's own charge swing, or its slowest (heavy) swing for now. */
    public static AttackDefinition chargeFor(WeaponAttributes attrs) {
        if (attrs.charge != null) return attrs.charge;
        AttackDefinition best = null;
        for (AttackDefinition a : attrs.attacks) {
            if (best == null || a.speedMultiplier < best.speedMultiplier) best = a;
        }
        return best;
    }

    public static int cooldownTicks(WeaponCategory c) {
        int t = BromaxBattleConfig.chargeCooldownTicks();
        return style(c) == Style.QUICK ? Math.round(t * 0.6f) : t;
    }

    /** Charge attacks are on and the main hand holds a BHB melee weapon. */
    public static boolean canCharge(Player player) {
        if (!BromaxBattleConfig.chargeAttacks()) return false;
        WeaponAttributes attrs = WeaponRegistry.INSTANCE.getAttributes(player.getMainHandItem());
        return attrs != null && !attrs.category.isRanged() && !attrs.attacks.isEmpty();
    }

    // ── server ──────────────────────────────────────────────────────────────

    public static void onIntent(ServerPlayer player) {
        UUID id = player.getUUID();
        long now = player.level().getGameTime();
        Long ready = READY_AT.get(id);
        if (canCharge(player) && (ready == null || now >= ready)) {
            WeaponCategory cat = WeaponRegistry.INSTANCE.getAttributes(player.getMainHandItem()).category;
            ARMED_UNTIL.put(id, now + ARM_TICKS);
            READY_AT.put(id, now + cooldownTicks(cat));
        }
        sync(player);
    }

    /** True once if the player's next attack is armed as a charge attack. */
    public static boolean consume(Player player) {
        Long until = ARMED_UNTIL.remove(player.getUUID());
        return until != null && player.level().getGameTime() <= until;
    }

    private static void sync(ServerPlayer player) {
        Long ready = READY_AT.get(player.getUUID());
        long now = player.level().getGameTime();
        WeaponAttributes attrs = WeaponRegistry.INSTANCE.getAttributes(player.getMainHandItem());
        int total = attrs == null ? BromaxBattleConfig.chargeCooldownTicks() : cooldownTicks(attrs.category);
        PacketDistributor.sendToPlayer(player, new OpNetwork.ChargeState(ready == null ? 0 : (int) Math.max(0, ready - now), total));
    }

    public static void forget(UUID id) {
        ARMED_UNTIL.remove(id);
        READY_AT.remove(id);
    }

    /** The weapon type's effect, after the charge attack's main hit landed for {@code damage}. */
    public static void applyEffect(ServerLevel level, Player attacker, Entity target, WeaponCategory cat, float damage) {
        Vec3 look = attacker.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0, look.z).normalize();
        Vec3 at = target.position().add(0, target.getBbHeight() * 0.5, 0);
        switch (style(cat)) {
            case HEAVY -> {
                if (target instanceof LivingEntity le) {
                    le.knockback(1.6, -flat.x, -flat.z);
                    le.setDeltaMovement(le.getDeltaMovement().add(0, 0.3, 0));
                    le.hurtMarked = true;
                }
                level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 1, 0, 0, 0, 0);
                level.playSound(null, at.x, at.y, at.z, SoundEvents.PLAYER_ATTACK_KNOCKBACK, attacker.getSoundSource(), 1.2f, 0.7f);
            }
            case WIDE -> {
                AABB box = attacker.getBoundingBox().inflate(3.5, 1.0, 3.5);
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, e -> fair(attacker, target, e))) {
                    Vec3 to = e.position().subtract(attacker.position());
                    if (to.horizontalDistance() > 3.5 || new Vec3(to.x, 0, to.z).normalize().dot(flat) < 0.1) continue;
                    e.hurt(attacker.damageSources().playerAttack(attacker), damage * SIDE_HIT);
                }
                for (int i = -2; i <= 2; i++) {
                    Vec3 d = flat.yRot(i * 0.45f).scale(2.2);
                    level.sendParticles(ParticleTypes.SWEEP_ATTACK, attacker.getX() + d.x, attacker.getY() + 1.0, attacker.getZ() + d.z, 1, 0, 0, 0, 0);
                }
                level.playSound(null, attacker.getX(), attacker.getY(), attacker.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, attacker.getSoundSource(), 1.2f, 0.8f);
            }
            case THRUST -> {
                Vec3 eye = attacker.getEyePosition();
                Vec3 end = eye.add(look.scale(5.0));
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(eye, end).inflate(1.0), e -> fair(attacker, target, e))) {
                    if (e.getBoundingBox().inflate(0.4).clip(eye, end).isEmpty()) continue;
                    e.hurt(attacker.damageSources().playerAttack(attacker), damage * SIDE_HIT);
                }
                for (int i = 1; i <= 10; i++) {
                    Vec3 p = eye.add(look.scale(i * 0.5));
                    level.sendParticles(ParticleTypes.CRIT, p.x, p.y - 0.2, p.z, 2, 0.05, 0.05, 0.05, 0.0);
                }
                level.playSound(null, at.x, at.y, at.z, SoundEvents.TRIDENT_HIT, attacker.getSoundSource(), 1.0f, 1.2f);
            }
            case QUICK -> {
                level.sendParticles(ParticleTypes.ENCHANTED_HIT, at.x, at.y, at.z, 16, 0.3, 0.3, 0.3, 0.4);
                level.playSound(null, at.x, at.y, at.z, SoundEvents.PLAYER_ATTACK_STRONG, attacker.getSoundSource(), 1.0f, 1.4f);
            }
        }
    }

    /** Side hits skip the main target, the attacker, their allies and pets, and armour stands. */
    private static boolean fair(Player attacker, Entity main, LivingEntity e) {
        if (e == attacker || e == main || !e.isAlive() || e instanceof ArmorStand || e.isAlliedTo(attacker)) return false;
        if (e instanceof OwnableEntity o && attacker.getUUID().equals(o.getOwnerUUID())) return false;
        return !(e instanceof Player p) || attacker.canHarmPlayer(p);
    }

    private ChargeAttacks() {}
}
