package com.bromax.bromaxbattle.combat;

import com.bromax.bromaxbattle.BromaxBattle;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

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
    public static final SoundEvent SWING_LIGHT = make("combat.swing.light");
    public static final SoundEvent SWING_BLADE = make("combat.swing.blade");
    public static final SoundEvent SWING_HEAVY = make("combat.swing.heavy");
    public static final SoundEvent HIT_SHARP = make("combat.hit.sharp");
    public static final SoundEvent HIT_HEAVY = make("combat.hit.heavy");

    private static SoundEvent make(String name) {
        ResourceLocation id = new ResourceLocation(BromaxBattle.MOD_ID, name);
        return new SoundEvent(id).setRegistryName(id);
    }

    @SubscribeEvent
    public void onRegister(RegistryEvent.Register<SoundEvent> event) {
        event.getRegistry().registerAll(SWING_LIGHT, SWING_BLADE, SWING_HEAVY, HIT_SHARP, HIT_HEAVY);
    }
}
