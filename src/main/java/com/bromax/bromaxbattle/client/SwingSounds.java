package com.bromax.bromaxbattle.client;

import com.bromax.bromaxbattle.combat.CombatSounds;
import com.bromax.bromaxbattle.weapon.AttackDefinition;
import com.bromax.bromaxbattle.weapon.WeaponCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.event.TickEvent;

/** Holds the swing whoosh until just before the strike. A new swing replaces an unplayed one. */
@Mod.EventBusSubscriber(modid = "bromax_battle", value = Dist.CLIENT)
public final class SwingSounds {

    private static final int LEAD_TICKS = 2;

    private static final class Slot {
        CombatSounds.Cue cue;
        int ticksLeft;
    }

    private static final Slot MAIN = new Slot();
    private static final Slot OFF = new Slot();

    public static void schedule(Player player, WeaponCategory category, AttackDefinition attack) {
        schedule(MAIN, player, category, attack,
                player.getCurrentItemAttackStrengthDelay() / Math.max(0.1f, attack.speedMultiplier));
    }

    /** {@code ticks}: how long the off-hand swing lasts. */
    public static void scheduleOffhand(Player player, WeaponCategory category, AttackDefinition attack, float ticks) {
        schedule(OFF, player, category, attack, ticks);
    }

    private static void schedule(Slot slot, Player player, WeaponCategory category, AttackDefinition attack, float ticks) {
        slot.cue = CombatSounds.swing(category, attack, player.getRandom());
        if (slot.cue == null) return;
        int strike = attack.impact > 0f ? Math.round(attack.impact * ticks) : attack.hitDelay;
        slot.ticksLeft = Math.max(0, strike - LEAD_TICKS);
        if (slot.ticksLeft == 0) play(slot, player);
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.isPaused()) return;
        for (Slot slot : new Slot[]{MAIN, OFF}) {
            if (slot.cue == null) continue;
            if (mc.player == null) slot.cue = null;
            else if (--slot.ticksLeft <= 0) play(slot, mc.player);
        }
    }

    private static void play(Slot slot, Player player) {
        if (slot.cue.volume() > 0f) {
            player.level().playLocalSound(player.getX(), player.getEyeY(), player.getZ(),
                    slot.cue.sound(), SoundSource.PLAYERS, slot.cue.volume(), slot.cue.pitch(), false);
        }
        slot.cue = null;
    }
}
