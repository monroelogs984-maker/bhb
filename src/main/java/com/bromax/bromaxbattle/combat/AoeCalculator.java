package com.bromax.bromaxbattle.combat;

import com.bromax.bromaxbattle.config.BromaxBattleConfig;
import com.bromax.bromaxbattle.weapon.WeaponCategory;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;

import java.util.*;

public class AoeCalculator {

    private static final class Profile {
        final float radius;
        final float cosHalfArc;
        final float damageMult;

        Profile(float radius, float halfArcDeg, float damageMult) {
            this.radius     = radius;
            this.cosHalfArc = (float) Math.cos(Math.toRadians(halfArcDeg));
            this.damageMult = damageMult;
        }
    }

    static final int MAX_TARGETS = 8;

    /** The three reach shapes: sweep length, sweep half-angle, and extra reach on the aimed target. */
    public enum Shape {
        STANDARD(2.5f, 55f, 0f),
        LONG    (5.0f, 27.5f, 1.5f),
        WIDE    (2.0f, 100f, 0f);

        final float radius, halfArc;
        public final float extraReach;

        Shape(float radius, float halfArc, float extraReach) {
            this.radius = radius;
            this.halfArc = halfArc;
            this.extraReach = extraReach;
        }
    }

    private static final EnumMap<WeaponCategory, Profile> PROFILES = new EnumMap<>(WeaponCategory.class);
    private static final EnumMap<WeaponCategory, Shape> SHAPES = new EnumMap<>(WeaponCategory.class);

    private static void put(Shape shape, WeaponCategory cat, float damageMult) {
        SHAPES.put(cat, shape);
        PROFILES.put(cat, new Profile(shape.radius, shape.halfArc, damageMult));
    }

    /** This weapon type's reach shape, or null for types that have none (ranged). */
    public static Shape shape(WeaponCategory cat) {
        return SHAPES.get(cat);
    }

    /** How much further than normal this weapon can hit the enemy being aimed at. */
    public static float extraReach(WeaponCategory cat) {
        if (cat == WeaponCategory.PIKE) return 2.0f;   // the longest polearm of all
        Shape shape = SHAPES.get(cat);
        return shape == null ? 0f : shape.extraReach;
    }

    static {
        put(Shape.STANDARD, WeaponCategory.SHORTSWORD, 0.55f);
        put(Shape.STANDARD, WeaponCategory.LONGSWORD, 0.60f);
        put(Shape.STANDARD, WeaponCategory.SABRE, 0.58f);
        put(Shape.STANDARD, WeaponCategory.FALCHION, 0.58f);
        put(Shape.STANDARD, WeaponCategory.KATANA, 0.58f);
        put(Shape.STANDARD, WeaponCategory.TWINBLADES, 0.50f);
        put(Shape.STANDARD, WeaponCategory.EXECUTIONER_SWORD, 0.72f);
        put(Shape.STANDARD, WeaponCategory.DAGGER, 0.45f);
        put(Shape.STANDARD, WeaponCategory.STILETTO, 0.45f);
        put(Shape.STANDARD, WeaponCategory.HUNTERS_KNIFE, 0.50f);
        put(Shape.STANDARD, WeaponCategory.SAI, 0.48f);
        put(Shape.STANDARD, WeaponCategory.MACE, 0.55f);
        put(Shape.STANDARD, WeaponCategory.WARHAMMER, 0.70f);
        put(Shape.STANDARD, WeaponCategory.HAMMER, 0.55f);
        put(Shape.STANDARD, WeaponCategory.HANDAXE, 0.55f);
        put(Shape.STANDARD, WeaponCategory.BATTLEAXE, 0.65f);
        put(Shape.STANDARD, WeaponCategory.SICKLE, 0.50f);
        put(Shape.STANDARD, WeaponCategory.CLAW, 0.48f);
        put(Shape.STANDARD, WeaponCategory.NUNCHAKU, 0.50f);
        put(Shape.STANDARD, WeaponCategory.SWORD, 0.60f);
        put(Shape.STANDARD, WeaponCategory.AXE, 0.55f);
        put(Shape.STANDARD, WeaponCategory.GAUNTLETS, 0.45f);
        put(Shape.STANDARD, WeaponCategory.CLEAVER, 0.65f);
        put(Shape.WIDE, WeaponCategory.BROADSWORD, 0.65f);
        put(Shape.WIDE, WeaponCategory.GREATSWORD, 0.68f);
        put(Shape.WIDE, WeaponCategory.FLAMBERGE, 0.65f);
        put(Shape.WIDE, WeaponCategory.ZWEIHANDER, 0.68f);
        put(Shape.WIDE, WeaponCategory.GLAIVE, 0.65f);
        put(Shape.WIDE, WeaponCategory.FLAIL, 0.55f);
        put(Shape.WIDE, WeaponCategory.LUMBERAXE, 0.65f);
        put(Shape.WIDE, WeaponCategory.SCYTHE, 0.60f);
        put(Shape.WIDE, WeaponCategory.STAFF, 0.50f);
        put(Shape.WIDE, WeaponCategory.QUARTERSTAFF, 0.55f);
        put(Shape.WIDE, WeaponCategory.GREATHAMMER, 0.75f);
        put(Shape.WIDE, WeaponCategory.GREATAXE, 0.68f);
        put(Shape.LONG, WeaponCategory.RAPIER, 0.45f);
        put(Shape.LONG, WeaponCategory.SPEAR, 0.55f);
        put(Shape.LONG, WeaponCategory.TRIDENT, 0.58f);
        put(Shape.LONG, WeaponCategory.HALBERD, 0.62f);
        put(Shape.LONG, WeaponCategory.LANCE, 0.60f);
        put(Shape.LONG, WeaponCategory.WHIP, 0.45f);
        put(Shape.LONG, WeaponCategory.POLEARM, 0.60f);
        put(Shape.LONG, WeaponCategory.PIKE, 0.55f);
        // the two that stretch further than their shape
        PROFILES.put(WeaponCategory.PIKE, new Profile(5.5f, 27.5f, 0.55f));
        PROFILES.put(WeaponCategory.WHIP, new Profile(6.0f, 27.5f, 0.45f));
    }

    public static boolean hasAoe(WeaponCategory cat) {
        return com.bromax.bromaxbattle.config.BromaxBattleConfig.sweepAttacks() && PROFILES.containsKey(cat);
    }

    public static float getDamageMult(WeaponCategory cat) {
        Profile p = PROFILES.get(cat);
        return p != null ? p.damageMult : 0f;
    }

    /**
     * The category's AOE multiplier raised by Sweeping Edge (or any enchantment that adds
     * sweeping damage ratio): the ratio closes that share of the gap to full damage, so
     * Sweeping Edge III (0.75) takes a 0.60 longsword sweep to 0.90. Item base ratios
     * (base_* modifiers some mods put on swords) don't count, so unenchanted balance is unchanged.
     */
    public static float getDamageMult(Player player, WeaponCategory cat) {
        float base = getDamageMult(cat);
        if (base <= 0f) return 0f;
        float ratio = enchantSweepRatio(player);
        return base + (1f - base) * Math.min(1f, ratio);
    }

    private static float enchantSweepRatio(Player player) {
        var attr = player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.SWEEPING_DAMAGE_RATIO);
        if (attr == null) return 0f;
        double sum = 0;
        for (var mod : attr.getModifiers()) {
            if (mod.operation() == net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE
                    && mod.id().getPath().startsWith("enchantment.")) {
                sum += mod.amount();
            }
        }
        return (float) Math.max(0, sum);
    }

    public static List<LivingEntity> getTargets(Player player, Entity primaryTarget, WeaponCategory cat) {
        Profile p = PROFILES.get(cat);
        if (p == null) return Collections.emptyList();

        float effectiveRadius = p.radius * (BromaxBattleConfig.baseReach() / 3.5f);

        AABB searchBox = player.getBoundingBox().inflate(effectiveRadius);
        List<LivingEntity> nearby = player.level().getEntitiesOfClass(
                LivingEntity.class, searchBox, e -> e != player);
        if (nearby.isEmpty()) return Collections.emptyList();

        double yawRad = Math.toRadians(player.getYRot());
        double fx = -Math.sin(yawRad);
        double fz =  Math.cos(yawRad);

        List<LivingEntity> result = new ArrayList<>();
        for (LivingEntity entity : nearby) {
            if (entity.isDeadOrDying()) continue;
            if (entity == primaryTarget) continue;
            if (entity.invulnerableTime > 0) continue;

            double dx   = entity.getX() - player.getX();
            double dz   = entity.getZ() - player.getZ();
            double dist = Math.sqrt(dx * dx + dz * dz);
            if (dist < 0.01 || dist > effectiveRadius) continue;
            double dot = (dx / dist) * fx + (dz / dist) * fz;
            if (dot < p.cosHalfArc) continue;

            result.add(entity);
            if (result.size() >= MAX_TARGETS) break;
        }
        return result;
    }
}
