package com.bromax.bromaxbattle.combat;

import com.bromax.bromaxbattle.BromaxBattle;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * BHB's own recorded combat sounds (assets/bromax_battle/sounds/combat, listed in sounds.json).
 *
 * Credits (see also CREDITS.md and assets/bromax_battle/sounds/credits.txt). All are public domain or
 * free of rights; BHB only cut, cleaned, level-matched and converted them:
 *   swings  - "Medieval Sound Effects - Weapon Textures" by Ben Jaszczak & Brian Nelson (Still North Media),
 *             CC0, https://opengameart.org/content/medieval-sound-effects-weapon-textures
 *             (Dagger, Seax, Katana and Axe Swing recordings)
 *   hits    - "37 hits/punches" by Independent.nu (ljudbank), rights released for any use ("Rättigheterna är helt
 *             fria på samtliga ljud"), CC0 on OpenGameArt, https://opengameart.org/content/37-hitspunches
 */
public final class BhbSounds {
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, BromaxBattle.MOD_ID);

    public static final DeferredHolder<SoundEvent, SoundEvent> SWING_LIGHT = sound("combat.swing.light");
    public static final DeferredHolder<SoundEvent, SoundEvent> SWING_BLADE = sound("combat.swing.blade");
    public static final DeferredHolder<SoundEvent, SoundEvent> SWING_HEAVY = sound("combat.swing.heavy");
    public static final DeferredHolder<SoundEvent, SoundEvent> HIT_SHARP = sound("combat.hit.sharp");
    public static final DeferredHolder<SoundEvent, SoundEvent> HIT_HEAVY = sound("combat.hit.heavy");

    private BhbSounds() {}

    private static DeferredHolder<SoundEvent, SoundEvent> sound(String path) {
        return SOUNDS.register(path, () -> SoundEvent.createVariableRangeEvent(
                ResourceLocation.fromNamespaceAndPath(BromaxBattle.MOD_ID, path)));
    }

    public static void register(IEventBus modBus) {
        SOUNDS.register(modBus);
    }
}
