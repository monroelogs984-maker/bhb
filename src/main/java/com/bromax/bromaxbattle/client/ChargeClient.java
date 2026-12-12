package com.bromax.bromaxbattle.client;

import com.bromax.bromaxbattle.animation.AnimationController;
import com.bromax.bromaxbattle.animation.AnimationDefinition;
import com.bromax.bromaxbattle.animation.AnimationRegistry;
import com.bromax.bromaxbattle.overpower.network.OpNetwork;
import com.bromax.bromaxbattle.weapon.WeaponAttributes;
import com.bromax.bromaxbattle.weapon.WeaponRegistry;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;
import java.util.HashSet;
import java.util.Set;
import com.bromax.bromaxbattle.combat.ChargeAttacks;
import com.bromax.bromaxbattle.weapon.WeaponAttributes;
import com.bromax.bromaxbattle.weapon.WeaponRegistry;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/** Charge Attack key (default Left Alt, not Ctrl: that's sprint) and the recharge bar under the crosshair. */
public final class ChargeClient {
    public static final KeyMapping KEY = new KeyMapping("key.bromax_battle.charge", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_LEFT_ALT, "key.categories.bromax_battle");

    private static long readyAt;
    private static int total = 1;

    public static void register(IEventBus modBus) {
        modBus.addListener((RegisterKeyMappingsEvent e) -> e.register(KEY));
        NeoForge.EVENT_BUS.addListener(ChargeClient::onLayer);
    }

    /**
     * Called as an attack starts: if the key is held and the charge is ready, tells the server the
     * attack is a charge attack and starts the client's copy of the cooldown.
     */
    public static boolean tryBegin(Player player) {
        Minecraft mc = Minecraft.getInstance();
        if (player != mc.player || mc.level == null || mc.screen != null || !KEY.isDown()) return false;
        if (!ChargeAttacks.canCharge(player) || mc.level.getGameTime() < readyAt) return false;
        WeaponAttributes attrs = WeaponRegistry.INSTANCE.getAttributes(player.getMainHandItem());
        total = Math.max(1, ChargeAttacks.cooldownTicks(attrs.category));
        readyAt = mc.level.getGameTime() + total;
        PacketDistributor.sendToServer(new OpNetwork.ChargeIntent());
        return true;
    }

    /** The server's word on the cooldown wins over the client's guess. */
    public static void receive(int ticksLeft, int totalTicks) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        readyAt = mc.level.getGameTime() + ticksLeft;
        total = Math.max(1, totalTicks);
    }

    private static void onLayer(RenderGuiLayerEvent.Post event) {
        if (!VanillaGuiLayers.CROSSHAIR.equals(event.getName())) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui || !ChargeAttacks.canCharge(mc.player)) return;
        long left = readyAt - mc.level.getGameTime();
        // recharging: a filling bar; just ready: a short white flash
        if (left <= -10) return;
        GuiGraphics g = event.getGuiGraphics();
        int x = g.guiWidth() / 2 - 8, y = g.guiHeight() / 2 + 14;
        g.fill(x - 1, y - 1, x + 17, y + 2, 0x80000000);
        if (left > 0) {
            int w = Math.round(16f * (1f - (float) left / total));
            g.fill(x, y, x + w, y + 1, 0xFFE0A030);
        } else {
            g.fill(x, y, x + 16, y + 1, 0xFFFFFFFF);
        }
    }

    private ChargeClient() {}
}
