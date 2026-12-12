package com.bromax.bromaxbattle.client;

import com.bromax.bromaxbattle.config.BromaxBattleConfig;
import com.bromax.bromaxbattle.weapon.AttackDefinition;
import com.bromax.bromaxbattle.weapon.WeaponAttributes;
import com.bromax.bromaxbattle.weapon.WeaponRegistry;
import com.bromax.bromaxlib.accessor.IMinecraftClick;
import com.bromax.bromaxlib.accessor.ISwingTicker;
import com.bromax.bromaxlib.client.AttackHooks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.util.math.RayTraceResult;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** Holding attack with a BHB melee weapon swings again as soon as the last swing and the cooldown are done. */
@SideOnly(Side.CLIENT)
public final class HoldAttack {
    private static int swingOverAt;
    private static float barSpeed;

    public static void register() {
        AttackHooks.CLICK_FILTER.add(mc -> !isLocked(mc));
        AttackHooks.AFTER_CLICK.add(mc -> { if (mc.player != null) fitCooldownBar(mc.player); });
        AttackHooks.AFTER_KEYBINDS.add(mc -> { if (shouldSwing(mc)) ((IMinecraftClick) mc).bromaxlib$click(); });
    }

    /** Called for every swing, so a slow variant isn't cut off by the next one. */
    public static void onSwing(EntityPlayerSP player, AttackDefinition attack) {
        swingOverAt = player.ticksExisted + (int) Math.ceil(
                player.getCooldownPeriod() / Math.max(0.1f, attack.speedMultiplier));
        barSpeed = attack.speedMultiplier;
    }

    /** Called once vanilla has reset the cooldown bar: stretches or shortens the refill to match the swing. */
    static void fitCooldownBar(EntityPlayerSP player) {
        if (barSpeed <= 0f) return;
        float delay = player.getCooldownPeriod();
        ((ISwingTicker) player).bromaxlib$setTicksSinceLastSwing(Math.round(delay - delay / Math.max(0.1f, barSpeed)));
        barSpeed = 0f;
    }

    /** A swing is still running, so another click would only cut it off (the server refuses it). */
    static boolean isLocked(Minecraft mc) {
        EntityPlayerSP player = mc.player;
        if (player == null || mc.objectMouseOver == null || mc.objectMouseOver.typeOfHit == RayTraceResult.Type.BLOCK) return false;
        if (player.ticksExisted >= swingOverAt - 1 || swingOverAt - player.ticksExisted > 400) return false;
        WeaponAttributes attrs = WeaponRegistry.INSTANCE.getAttributes(player.getHeldItemMainhand());
        return attrs != null && !attrs.category.isRanged();
    }

    static boolean shouldSwing(Minecraft mc) {
        EntityPlayerSP player = mc.player;
        if (!BromaxBattleConfig.holdToAttack() || player == null || mc.currentScreen != null) return false;
        if (com.bromax.bromaxbattle.client.special.SpecialClient.blocksAttacks()) return false;
        if (!mc.gameSettings.keyBindAttack.isKeyDown() || player.isHandActive() || player.isSpectator()) return false;
        // blocks keep vanilla's hold-to-mine
        if (mc.objectMouseOver == null || mc.objectMouseOver.typeOfHit == RayTraceResult.Type.BLOCK) return false;
        // a respawn or new world restarts ticksExisted
        if (player.ticksExisted < swingOverAt && swingOverAt - player.ticksExisted <= 400) return false;
        if (player.getCooledAttackStrength(0f) < 1f) return false;
        WeaponAttributes attrs = WeaponRegistry.INSTANCE.getAttributes(player.getHeldItemMainhand());
        return attrs != null && !attrs.category.isRanged();
    }

    private HoldAttack() {}
}
