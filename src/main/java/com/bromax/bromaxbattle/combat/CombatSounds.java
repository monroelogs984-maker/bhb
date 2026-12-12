package com.bromax.bromaxbattle.combat;

import com.bromax.bromaxbattle.config.BromaxBattleConfig;
import com.bromax.bromaxbattle.weapon.AttackDefinition;
import com.bromax.bromaxbattle.weapon.WeaponCategory;
import net.minecraft.entity.Entity;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;

import java.util.Random;

/** Swing and impact sounds: BHB's recorded ones per weapon family, or vanilla ones retuned (combat.vanillaSounds). */
public final class CombatSounds {

    public static final class Cue {
        public final SoundEvent sound;
        public final float volume, pitch;
        Cue(SoundEvent sound, float volume, float pitch) { this.sound = sound; this.volume = volume; this.pitch = pitch; }
    }

    private enum Family { LIGHT, BLADE, HEAVY, BLUNT, THRUST, WHIP, NONE }

    private static Family family(WeaponCategory c) {
        if (c == null || c.isRanged()) return Family.NONE;
        switch (c) {
            case DAGGER: case STILETTO: case HUNTERS_KNIFE: case SAI: case SICKLE: case CLAW:
                return Family.LIGHT;
            case GREATSWORD: case ZWEIHANDER: case FLAMBERGE: case EXECUTIONER_SWORD: case BATTLEAXE:
            case LUMBERAXE: case GREATAXE: case SCYTHE: case HALBERD: case GLAIVE:
                return Family.HEAVY;
            case MACE: case WARHAMMER: case HAMMER: case FLAIL: case GREATHAMMER: case GAUNTLETS:
            case NUNCHAKU: case QUARTERSTAFF: case STAFF:
                return Family.BLUNT;
            case SPEAR: case PIKE: case TRIDENT: case LANCE: case POLEARM: case RAPIER:
                return Family.THRUST;
            case WHIP:
                return Family.WHIP;
            default:
                return Family.BLADE;
        }
    }

    /** The whoosh of the swing, or null for weapons that should stay quiet. */
    public static Cue swing(WeaponCategory category, AttackDefinition attack, Random random) {
        if (!BromaxBattleConfig.vanillaSounds()) {
            switch (family(category)) {
                case LIGHT:  return cue(BhbSounds.SWING_LIGHT, 0.50f, 1.05f, attack, random);
                case BLADE:  return cue(BhbSounds.SWING_BLADE, 0.60f, 1.00f, attack, random);
                case HEAVY:  return cue(BhbSounds.SWING_HEAVY, 0.80f, 1.00f, attack, random);
                case BLUNT:  return cue(BhbSounds.SWING_HEAVY, 0.75f, 0.92f, attack, random);
                case THRUST: return cue(BhbSounds.SWING_LIGHT, 0.55f, 1.12f, attack, random);
                default: break;
            }
        }
        switch (family(category)) {
            case LIGHT:  return cue(SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.30f, 1.70f, attack, random);
            case BLADE:  return cue(SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.40f, 1.25f, attack, random);
            case HEAVY:  return cue(SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.60f, 0.75f, attack, random);
            case BLUNT:  return cue(SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.40f, 0.55f, attack, random);
            case THRUST: return cue(SoundEvents.ENTITY_PLAYER_ATTACK_NODAMAGE, 0.60f, 1.35f, attack, random);
            case WHIP:   return cue(SoundEvents.ENTITY_BOBBER_THROW, 0.70f, 0.60f, attack, random);
            default:     return null;
        }
    }

    private static Cue impact(WeaponCategory category, AttackDefinition attack, Random random) {
        if (!BromaxBattleConfig.vanillaSounds()) {
            switch (family(category)) {
                case LIGHT:  return cue(BhbSounds.HIT_SHARP, 0.60f, 1.10f, attack, random);
                case BLADE:  return cue(BhbSounds.HIT_SHARP, 0.70f, 1.00f, attack, random);
                case HEAVY:  return cue(BhbSounds.HIT_HEAVY, 0.85f, 0.95f, attack, random);
                case BLUNT:  return cue(BhbSounds.HIT_HEAVY, 0.85f, 1.00f, attack, random);
                case THRUST: return cue(BhbSounds.HIT_SHARP, 0.65f, 1.05f, attack, random);
                default: break;
            }
        }
        switch (family(category)) {
            case LIGHT:  return cue(SoundEvents.ENTITY_PLAYER_ATTACK_WEAK, 0.70f, 1.30f, attack, random);
            case BLADE:  return cue(SoundEvents.ENTITY_PLAYER_ATTACK_STRONG, 0.70f, 1.05f, attack, random);
            case HEAVY:  return cue(SoundEvents.ENTITY_PLAYER_ATTACK_KNOCKBACK, 0.80f, 0.75f, attack, random);
            case BLUNT:  return cue(SoundEvents.ENTITY_ZOMBIE_ATTACK_DOOR_WOOD, 0.25f, 1.30f, attack, random);
            case THRUST: return cue(SoundEvents.ENTITY_PLAYER_ATTACK_STRONG, 0.60f, 1.35f, attack, random);
            case WHIP:   return cue(SoundEvents.ENTITY_PLAYER_ATTACK_WEAK, 0.80f, 1.60f, attack, random);
            default:     return null;
        }
    }

    /** Harder-hitting variants sound lower and a little louder; every play varies slightly. */
    private static Cue cue(SoundEvent sound, float volume, float pitch, AttackDefinition attack, Random random) {
        float weight = attack == null ? 1f : (float) Math.sqrt(Math.max(0.5f, Math.min(1.8f, attack.damageMultiplier)));
        float jitter = 0.94f + random.nextFloat() * 0.12f;
        return new Cue(sound, volume * weight * BromaxBattleConfig.combatSoundVolume(), pitch / weight * jitter);
    }

    /** Server side: everyone nearby hears the hit land. */
    public static void playImpact(Entity target, WeaponCategory category, AttackDefinition attack) {
        Cue c = impact(category, attack, target.world.rand);
        if (c == null || c.volume <= 0f) return;
        target.world.playSound(null, target.posX, target.posY + target.height * 0.5, target.posZ,
                c.sound, SoundCategory.PLAYERS, c.volume, c.pitch);
    }

    private CombatSounds() {}
}
