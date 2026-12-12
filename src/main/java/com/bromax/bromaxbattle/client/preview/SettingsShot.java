package com.bromax.bromaxbattle.client.preview;

import com.bromax.bromaxbattle.BromaxBattle;
import com.bromax.bromaxbattle.animation.AnimationRegistry;
import com.bromax.bromaxbattle.weapon.WeaponRegistry;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Difficulty;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.components.AbstractWidget;

/** Dev: -Dbhb.settingsshot=true opens a flat world, screenshots the pause menu and BHB Settings, then quits. */
public final class SettingsShot {
    private static final String WORLD = "bhb_settings_shot";
    private static boolean started;
    private static int tick;

    public static void register() {
        if (Boolean.getBoolean("bhb.settingsshot")) MinecraftForge.EVENT_BUS.register(new SettingsShot());
    }

    @SubscribeEvent
    public void onScreenOpening(ScreenEvent.Opening event) {
        if (started || !(event.getNewScreen() instanceof TitleScreen)) return;
        started = true;
        Minecraft mc = Minecraft.getInstance();
        mc.tell(() -> {
            if (mc.getLevelSource().levelExists(WORLD)) {
                mc.createWorldOpenFlows().loadLevel(new TitleScreen(), WORLD);
                return;
            }
            GameRules rules = new GameRules();
            LevelSettings settings = new LevelSettings(WORLD, GameType.CREATIVE, false, Difficulty.PEACEFUL,
                    true, rules, new WorldDataConfiguration(net.minecraft.world.level.DataPackConfig.DEFAULT, FeatureFlags.DEFAULT_FLAGS));
            mc.createWorldOpenFlows().createFreshLevel(WORLD, settings, new WorldOptions(0L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());
        });
    }

    @SubscribeEvent
    public void onClientTick(net.minecraftforge.event.TickEvent.ClientTickEvent event) {
        if (event.phase != net.minecraftforge.event.TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        tick++;
        if (tick == 60) mc.setScreen(new PauseScreen(true));
        if (tick == 80) shot(mc, "pause");
        if (tick == 85) {
            // press the button the way a player would
            for (var c : mc.screen.children()) {
                if (c instanceof AbstractWidget w && w.getMessage().getString().equals("BHB Settings")) { w.onClick(w.getX() + 1, w.getY() + 1); break; }
            }
        }
        if (tick == 105) shot(mc, "settings");
        if (tick == 110) mc.stop();
    }

    private static void shot(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, "bhb_settings_" + name + ".png", mc.getMainRenderTarget(), msg -> {});
    }
}
