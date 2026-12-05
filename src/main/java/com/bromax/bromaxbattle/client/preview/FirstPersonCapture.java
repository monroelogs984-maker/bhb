package com.bromax.bromaxbattle.client.preview;

import com.bromax.bromaxbattle.animation.AnimationController;
import com.bromax.bromaxbattle.animation.AnimationRegistry;
import com.bromax.bromaxbattle.client.PlayerAnim;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.resources.ResourceLocation;

/**
 * Dev capture: {@code -Dbhb.fp=<animation>:<weapon>:<tick,tick,...>} freezes the local player at each
 * tick and saves a first-person and a third-person screenshot to screenshots/bhb_fp/, then quits.
 */
final class FirstPersonCapture {
    static final String SPEC = System.getProperty("bhb.fp", "");
    private static int age;

    private FirstPersonCapture() {}

    static void tick(Minecraft mc) {
        String[] spec = SPEC.split(";");
        age++;
        if (age == 1) {
            new java.io.File(mc.gameDirectory, "screenshots/bhb_fp").mkdirs();
            mc.options.pauseOnLostFocus = false;
            mc.options.hideGui = false;
            mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
        }
        int step = (age - 40) / 10, phase = (age - 40) % 10;
        if (age < 40) return;
        int n = 0;
        for (String clip : spec) {
            String[] p = clip.split(":");
            String[] ticks = p[2].split(",");
            if (step < n + ticks.length * 2) {
                int i = step - n;
                int tick = Integer.parseInt(ticks[i / 2]);
                boolean third = i % 2 == 1;
                ResourceLocation id = ResourceLocation.fromNamespaceAndPath("bromax_battle", p[0]);
                if (phase == 0) {
                    mc.player.connection.sendCommand("item replace entity @s weapon.mainhand with bromax_melees:" + p[1]);
                    mc.player.setXRot(Float.parseFloat(System.getProperty("bhb.fp.pitch", "0")));
                    mc.options.setCameraType(third ? CameraType.THIRD_PERSON_BACK : CameraType.FIRST_PERSON);
                }
                if (phase >= 3) {
                    AnimationController.INSTANCE.pose(mc.player.getUUID(), AnimationRegistry.INSTANCE.get(id), tick);
                    PlayerAnim.pose(mc.player, id, tick);
                }
                if (phase == 8) {
                    var st = dev.kosmx.playerAnim.minecraftApi.PlayerAnimationAccess.getPlayerAnimLayer(mc.player);
                    com.bromax.bromaxbattle.BromaxBattle.LOGGER.info("[BHBFP] third={} active={} mode={} cfg={}", third, st.isActive(), st.getFirstPersonMode(0f), st.getFirstPersonConfiguration(0f));
                    Screenshot.grab(mc.gameDirectory, "bhb_fp/" + p[0] + "_" + tick + (third ? "_third" : "_first") + ".png",
                            mc.getMainRenderTarget(), m -> {});
                }
                return;
            }
            n += ticks.length * 2;
        }
        mc.stop();
    }
}
