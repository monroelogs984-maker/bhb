package com.bromax.bromaxbattle.dev;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.GameType;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Dev tests on 1.12.2 run in a real (obfuscated) client, since BROMAX's Lib's mixins target SRG
 * names: -Dbhb.specialservertest, -Dbhb.mobservertest or -Dbhb.mobshot opens a fresh flat world
 * from the title screen and the test runs on its integrated server.
 */
public final class DevWorld {
    private static boolean launched;

    public static boolean requested() {
        return Boolean.getBoolean("bhb.specialservertest") || Boolean.getBoolean("bhb.mobservertest") || Boolean.getBoolean("bhb.mobshot");
    }

    @SideOnly(Side.CLIENT)
    public static void registerClient() {
        if (requested()) MinecraftForge.EVENT_BUS.register(new DevWorld());
    }

    @SideOnly(Side.CLIENT)
    @SubscribeEvent
    public void onGui(GuiOpenEvent event) {
        if (launched || !(event.getGui() instanceof GuiMainMenu)) return;
        launched = true;
        Minecraft.getMinecraft().addScheduledTask(() -> {
            String name = "bhb_test_" + System.currentTimeMillis();
            WorldSettings settings = new WorldSettings(0L, GameType.CREATIVE, false, false, WorldType.FLAT).enableCommands();
            Minecraft.getMinecraft().launchIntegratedServer(name, name, settings);
        });
    }

    /** No tick sprint in 1.12.2: winding the server's clock back makes it run the missed ticks at once. */
    public static void sprint(MinecraftServer server, long ms) {
        try {
            long now = ObfuscationReflectionHelper.getPrivateValue(MinecraftServer.class, server, "field_175591_ab");
            ObfuscationReflectionHelper.setPrivateValue(MinecraftServer.class, server, now - ms, "field_175591_ab");
        } catch (RuntimeException ignored) {}
    }

    public static void quit() {
        FMLCommonHandler.instance().exitJava(0, false);
    }

    private DevWorld() {}
}
