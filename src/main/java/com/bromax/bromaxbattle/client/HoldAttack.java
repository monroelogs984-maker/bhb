package com.bromax.bromaxbattle.client;

import com.bromax.bromaxbattle.config.BromaxBattleConfig;
import com.bromax.bromaxbattle.weapon.AttackDefinition;
import com.bromax.bromaxbattle.weapon.WeaponAttributes;
import com.bromax.bromaxbattle.weapon.WeaponRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.HitResult;

/** Holding attack with a BHB melee weapon swings again as soon as the last swing and the cooldown are done. */
public final class HoldAttack {
    private static int swingOverAt;

    /** Called for every swing, so a slow variant isn't cut off by the next one. */
    public static void onSwing(LocalPlayer player, AttackDefinition attack) {
        swingOverAt = player.tickCount + (int) Math.ceil(
                player.getCurrentItemAttackStrengthDelay() / Math.max(0.1f, attack.speedMultiplier));
        barSpeed = attack.speedMultiplier;
    }

    private static float barSpeed;

    /** Called once vanilla has reset the cooldown bar: stretches or shortens the refill to match the swing. */
    public static void fitCooldownBar(LocalPlayer player) {
        if (barSpeed <= 0f) return;
        float delay = player.getCurrentItemAttackStrengthDelay();
        ((AttackTicker) player).bhb_setAttackTicker(Math.round(delay - delay / Math.max(0.1f, barSpeed)));
        barSpeed = 0f;
    }

    /** A swing is still running, so another click would only cut it off (the server refuses it). */
    public static boolean isLocked(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (player == null || mc.hitResult == null || mc.hitResult.getType() == HitResult.Type.BLOCK) return false;
        if (player.tickCount >= swingOverAt - 1 || swingOverAt - player.tickCount > 400) return false;
        WeaponAttributes attrs = WeaponRegistry.INSTANCE.getAttributes(player.getMainHandItem());
        return attrs != null && !attrs.category.isRanged();
    }

    public static boolean shouldSwing(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (!BromaxBattleConfig.holdToAttack() || player == null || mc.screen != null) return false;
        if (com.bromax.bromaxbattle.client.special.SpecialClient.blocksAttacks()) return false;
        if (!mc.options.keyAttack.isDown() || player.isUsingItem() || player.isSpectator()) return false;
        // blocks keep vanilla's hold-to-mine
        if (mc.hitResult == null || mc.hitResult.getType() == HitResult.Type.BLOCK) return false;
        // a respawn or new world restarts tickCount
        if (player.tickCount < swingOverAt && swingOverAt - player.tickCount <= 400) return false;
        if (player.getAttackStrengthScale(0f) < 1f) return false;
        WeaponAttributes attrs = WeaponRegistry.INSTANCE.getAttributes(player.getMainHandItem());
        return attrs != null && !attrs.category.isRanged();
    }
}
