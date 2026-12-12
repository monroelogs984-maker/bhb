package com.bromax.bromaxbattle.combat;

import com.bromax.bromaxbattle.config.BromaxBattleConfig;
import com.bromax.bromaxbattle.weapon.AttackDefinition;
import com.bromax.bromaxbattle.weapon.WeaponCategory;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;

/**
 * Swing and impact sounds per weapon family: BHB's recorded sounds (BhbSounds, credits there), or with
 * combat.vanillaSounds on, vanilla ones retuned by pitch and volume. Whips always use vanilla.
 */
public final class CombatSounds {

    public record Cue(SoundEvent sound, float volume, float pitch) {}

    private enum Family { LIGHT, BLADE, HEAVY, BLUNT, THRUST, WHIP, NONE }

    private static Family family(WeaponCategory c) {
        if (c == null || c.isRanged()) return Family.NONE;
        return switch (c) {
            case DAGGER, STILETTO, HUNTERS_KNIFE, SAI, SICKLE, CLAW -> Family.LIGHT;
            case GREATSWORD, ZWEIHANDER, FLAMBERGE, EXECUTIONER_SWORD, BATTLEAXE, LUMBERAXE, GREATAXE,
                 SCYTHE, HALBERD, GLAIVE -> Family.HEAVY;
            case MACE, WARHAMMER, HAMMER, FLAIL, GREATHAMMER, GAUNTLETS, NUNCHAKU,
                 QUARTERSTAFF, STAFF -> Family.BLUNT;
            case SPEAR, PIKE, TRIDENT, LANCE, POLEARM, RAPIER -> Family.THRUST;
            case WHIP -> Family.WHIP;
            default -> Family.BLADE;
        };
    }

    /** The whoosh of the swing, or null for weapons that should stay quiet. */
    public static Cue swing(WeaponCategory category, AttackDefinition attack, RandomSource random) {
        if (!BromaxBattleConfig.vanillaSounds()) {
            switch (family(category)) {
                case LIGHT:  return cue(BhbSounds.SWING_LIGHT.get(), 0.50f, 1.05f, attack, random);
                case BLADE:  return cue(BhbSounds.SWING_BLADE.get(), 0.60f, 1.00f, attack, random);
                case HEAVY:  return cue(BhbSounds.SWING_HEAVY.get(), 0.80f, 1.00f, attack, random);
                case BLUNT:  return cue(BhbSounds.SWING_HEAVY.get(), 0.75f, 0.92f, attack, random);
                case THRUST: return cue(BhbSounds.SWING_LIGHT.get(), 0.55f, 1.12f, attack, random);
                default: break;
            }
        }
        return switch (family(category)) {
            case LIGHT  -> cue(SoundEvents.PLAYER_ATTACK_SWEEP, 0.30f, 1.70f, attack, random);
            case BLADE  -> cue(SoundEvents.PLAYER_ATTACK_SWEEP, 0.40f, 1.25f, attack, random);
            case HEAVY  -> cue(SoundEvents.PLAYER_ATTACK_SWEEP, 0.60f, 0.75f, attack, random);
            case BLUNT  -> cue(SoundEvents.PLAYER_ATTACK_SWEEP, 0.40f, 0.55f, attack, random);
            case THRUST -> cue(SoundEvents.PLAYER_ATTACK_NODAMAGE, 0.60f, 1.35f, attack, random);
            case WHIP   -> cue(SoundEvents.FISHING_BOBBER_THROW, 0.70f, 0.60f, attack, random);
            case NONE   -> null;
        };
    }

    private static Cue impact(WeaponCategory category, AttackDefinition attack, RandomSource random) {
        if (!BromaxBattleConfig.vanillaSounds()) {
            switch (family(category)) {
                case LIGHT:  return cue(BhbSounds.HIT_SHARP.get(), 0.60f, 1.10f, attack, random);
                case BLADE:  return cue(BhbSounds.HIT_SHARP.get(), 0.70f, 1.00f, attack, random);
                case HEAVY:  return cue(BhbSounds.HIT_HEAVY.get(), 0.85f, 0.95f, attack, random);
                case BLUNT:  return cue(BhbSounds.HIT_HEAVY.get(), 0.85f, 1.00f, attack, random);
                case THRUST: return cue(BhbSounds.HIT_SHARP.get(), 0.65f, 1.05f, attack, random);
                default: break;
            }
        }
        return switch (family(category)) {
            case LIGHT  -> cue(SoundEvents.PLAYER_ATTACK_WEAK, 0.70f, 1.30f, attack, random);
            case BLADE  -> cue(SoundEvents.PLAYER_ATTACK_STRONG, 0.70f, 1.05f, attack, random);
            case HEAVY  -> cue(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 0.80f, 0.75f, attack, random);
            case BLUNT  -> cue(SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, 0.25f, 1.30f, attack, random);
            case THRUST -> cue(SoundEvents.PLAYER_ATTACK_STRONG, 0.60f, 1.35f, attack, random);
            case WHIP   -> cue(SoundEvents.PLAYER_ATTACK_WEAK, 0.80f, 1.60f, attack, random);
            case NONE   -> null;
        };
    }

    /** Harder-hitting variants sound lower and a little louder; every play varies slightly. */
    private static Cue cue(SoundEvent sound, float volume, float pitch, AttackDefinition attack, RandomSource random) {
        float weight = attack == null ? 1f : (float) Math.sqrt(Math.max(0.5f, Math.min(1.8f, attack.damageMultiplier)));
        float jitter = 0.94f + random.nextFloat() * 0.12f;
        return new Cue(sound, volume * weight * BromaxBattleConfig.combatSoundVolume(), pitch / weight * jitter);
    }

    /** Server side: everyone nearby hears the hit land. */
    public static void playImpact(Entity target, WeaponCategory category, AttackDefinition attack) {
        Cue c = impact(category, attack, target.level().getRandom());
        if (c == null || c.volume() <= 0f) return;
        target.level().playSound(null, target.getX(), target.getY(0.5), target.getZ(),
                c.sound(), SoundSource.PLAYERS, c.volume(), c.pitch());
    }
}
