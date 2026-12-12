package com.bromax.bromaxbattle.overpower.client;

import com.bromax.bromaxbattle.overpower.config.OpConfig;
import com.bromax.bromaxbattle.overpower.network.OpNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.resources.I18n;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Two-sided Overpower bar drawn in place of the XP bar while it's in use.
 *
 *   [ pressure on you  |  your pressure on the target ]
 *   dark red from the centre leftward, bright red from the centre rightward.
 *
 * It flashes gold while a Glare Strike window is open, and the level-number slot shows the
 * target's pressure (or GLARE). After combat it lingers briefly, then the XP bar returns.
 */
@SideOnly(Side.CLIENT)
public class OverpowerHud {
    private static float self, target;
    private static int glareLeft, glareWindow;
    private static boolean glaring;
    private static long lastActiveTick = Long.MIN_VALUE / 2;
    private static long receivedAtTick;

    public static void receive(OpNetwork.Hud p) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.world == null) return;
        self = p.self;
        target = p.target;
        glareLeft = p.glareTicksLeft;
        glareWindow = p.glareWindow;
        glaring = p.glaring;
        receivedAtTick = mc.world.getTotalWorldTime();
        if (p.changed || glareLeft > 0 || glaring) lastActiveTick = receivedAtTick;
    }

    /** Up when a bar changes, then back to the XP bar after lingerTicks without another change. */
    private static boolean visible(Minecraft mc) {
        if (mc.world == null || mc.player == null || !com.bromax.bromaxbattle.config.BromaxBattleConfig.overpower()) return false;
        long now = mc.world.getTotalWorldTime();
        if (glaring || glareLeft - (now - receivedAtTick) > 0) return true;
        return now - lastActiveTick <= OpConfig.HUD_LINGER_TICKS;
    }

    @SubscribeEvent
    public void onOverlay(RenderGameOverlayEvent.Pre event) {
        if (event.getType() != RenderGameOverlayEvent.ElementType.EXPERIENCE) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (!visible(mc) || mc.gameSettings.hideGUI || mc.player.isSpectator()) return;
        event.setCanceled(true);
        int w = event.getResolution().getScaledWidth(), h = event.getResolution().getScaledHeight();
        draw(mc, w, h);
        drawLabel(mc, w, h);
    }

    private static void draw(Minecraft mc, int w, int h) {
        int x0 = w / 2 - 91, y = h - 29, half = 91;
        long now = mc.world.getTotalWorldTime();
        int windowLeft = (int) Math.max(0, glareLeft - (now - receivedAtTick));
        boolean glareOpen = windowLeft > 0;
        boolean flash = glareOpen && (now / 2) % 2 == 0;

        Gui.drawRect(x0 - 1, y - 1, x0 + 183, y + 6, glareOpen ? (flash ? 0xFFFFD040 : 0xFF806010) : 0xFF1A0505);
        Gui.drawRect(x0, y, x0 + 182, y + 5, 0xFF2A0C0C);
        int left = Math.round(half * Math.min(1f, self / 100f));
        int right = Math.round(half * Math.min(1f, target / 100f));
        if (left > 0) Gui.drawRect(x0 + half - left, y, x0 + half, y + 5, glaring ? 0xFFFFC040 : 0xFF7A1010);
        if (right > 0) Gui.drawRect(x0 + half + 1, y, x0 + half + 1 + right, y + 5, 0xFFE02020);
        // highlight row and centre tick
        if (right > 0) Gui.drawRect(x0 + half + 1, y, x0 + half + 1 + right, y + 1, 0xFFFF7060);
        Gui.drawRect(x0 + half, y - 1, x0 + half + 1, y + 6, 0xFFE0C0A0);
        if (glareOpen && glareWindow > 0) {
            int span = Math.round(182f * windowLeft / glareWindow);
            Gui.drawRect(x0 + 91 - span / 2, y + 5, x0 + 91 + span / 2, y + 6, 0xFFFFD040);
        }
    }

    private static void drawLabel(Minecraft mc, int w, int h) {
        long now = mc.world.getTotalWorldTime();
        boolean glareOpen = glareLeft - (now - receivedAtTick) > 0;
        String text = glareOpen ? I18n.format("hud.bromax_battle.glare") : Math.round(target) + "%";
        int color = glareOpen ? 0xFFD040 : (target >= 100f ? 0xFF4040 : 0xE05050);
        FontRenderer font = mc.fontRenderer;
        int x = (w - font.getStringWidth(text)) / 2;
        int y = h - 31 - 4;
        font.drawString(text, x + 1, y, 0);
        font.drawString(text, x - 1, y, 0);
        font.drawString(text, x, y + 1, 0);
        font.drawString(text, x, y - 1, 0);
        font.drawString(text, x, y, color);
    }
}
