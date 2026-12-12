package com.bromax.bromaxbattle.combat;

import com.bromax.bromaxbattle.BromaxBattle;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.RegistryObject;
import net.minecraftforge.registries.DeferredRegister;

/**
 * BHB's own recorded combat sounds (assets/bromax_battle/sounds/combat, listed in sounds.json).
 *
 * Credits (full list with links: CREDITS.md and assets/bromax_battle/sounds/credits.txt). Every sound is
 * CC0 (public domain) from Freesound; BHB only trimmed, level-matched and converted them:
 *   blade swings - "Sword Movement Single 1-4" (a since-deleted Freesound user), "Sword Swing 1-3" by Nomagician
 *   light swings - "Throw/Swipe" by mrickey13, "Swing Woosh" by Jofae, "Woosh - Metal tea strainer 1" by Sadiquecat,
 *                  "Basic Melee Swing / Miss / Whoosh" by SypherZent
 *   heavy swings - "Swinging staff whoosh (strong)" 01, 02, 05, 06, 09 by Nightflame
 *   sharp hits   - "Slash" by qubodup, "Slap hit on the face or shoulder" by khenshom, "BodyHit_1/5" by BenParamoreAudio
 *   heavy hits   - "BodyHit_2/3/4" by BenParamoreAudio, "body_hit" by insanity54, "Body Wall Impact" by jawbutch
 */
public final class BhbSounds {
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, BromaxBattle.MOD_ID);

    public static final RegistryObject<SoundEvent> SWING_LIGHT = sound("combat.swing.light");
    public static final RegistryObject<SoundEvent> SWING_BLADE = sound("combat.swing.blade");
    public static final RegistryObject<SoundEvent> SWING_HEAVY = sound("combat.swing.heavy");
    public static final RegistryObject<SoundEvent> HIT_SHARP = sound("combat.hit.sharp");
    public static final RegistryObject<SoundEvent> HIT_HEAVY = sound("combat.hit.heavy");

    private BhbSounds() {}

    private static RegistryObject<SoundEvent> sound(String path) {
        return SOUNDS.register(path, () -> SoundEvent.createVariableRangeEvent(
                new ResourceLocation(BromaxBattle.MOD_ID, path)));
    }

    public static void register(IEventBus modBus) {
        SOUNDS.register(modBus);
    }
}
