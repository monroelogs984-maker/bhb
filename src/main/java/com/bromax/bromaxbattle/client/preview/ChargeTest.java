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
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.components.AbstractWidget;

/** Dev: -Dbhb.chargetest=true opens a flat world, compares a normal hit, a charge hit and a charge during the cooldown on zombies, logs it and quits. */
public final class ChargeTest {
    private static final String WORLD = "bhb_charge_test";
    private static boolean started;
    private static int tick;

    public static void register() {
        if (Boolean.getBoolean("bhb.chargetest")) NeoForge.EVENT_BUS.register(new ChargeTest());
    }

    @SubscribeEvent
    public void onScreenOpening(ScreenEvent.Opening event) {
        if (started || !(event.getNewScreen() instanceof TitleScreen)) return;
        started = true;
        Minecraft mc = Minecraft.getInstance();
        mc.tell(() -> {
            if (mc.getLevelSource().levelExists(WORLD)) {
                mc.createWorldOpenFlows().openWorld(WORLD, () -> mc.setScreen(new TitleScreen()));
                return;
            }
            GameRules rules = new GameRules();
            LevelSettings settings = new LevelSettings(WORLD, GameType.CREATIVE, false, Difficulty.PEACEFUL,
                    true, rules, new WorldDataConfiguration(net.minecraft.world.level.DataPackConfig.DEFAULT, FeatureFlags.DEFAULT_FLAGS));
            mc.createWorldOpenFlows().createFreshLevel(WORLD, settings, new WorldOptions(0L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(),
                    new TitleScreen());
        });
    }

    private static net.minecraft.world.entity.monster.Zombie front, left, right, behind;
    private static final StringBuilder LOG = new StringBuilder();

    @SubscribeEvent
    public void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null) return;
        tick++;
        var server = mc.getSingleplayerServer();
        if (tick == 40) server.execute(() -> setup(server));
        if (tick == 60) server.execute(() -> hit(server, false, "normal"));
        if (tick == 100) server.execute(() -> report("normal"));
        if (tick == 110) server.execute(() -> hit(server, true, "charge"));
        if (tick == 150) server.execute(() -> report("charge"));
        if (tick == 160) server.execute(() -> hit(server, true, "charge again (cooling down)"));
        if (tick == 200) server.execute(() -> report("charge again (cooling down)"));
        if (tick == 205) { com.bromax.bromaxbattle.BromaxBattle.LOGGER.info("CHARGETEST results:{}", LOG); mc.stop(); }
    }

    private static net.minecraft.server.level.ServerPlayer player(net.minecraft.server.MinecraftServer s) {
        return s.getPlayerList().getPlayers().get(0);
    }

    private static void setup(net.minecraft.server.MinecraftServer s) {
        var p = player(s);
        var lvl = p.serverLevel();
        p.setGameMode(GameType.SURVIVAL);
        s.setDifficulty(Difficulty.NORMAL, true);
        p.setInvulnerable(true);
        p.teleportTo(lvl, 0.5, -60, 0.5, 0f, 0f); // facing +Z
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(
                net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse("bromax_melees:diamond_longsword"))));
        com.bromax.bromaxbattle.config.BromaxBattleConfig.ATTACK_VARIANTS.set(false);
        front = zombie(lvl, 0.5, 2.5); left = zombie(lvl, 2.0, 1.8); right = zombie(lvl, -1.0, 1.8); behind = zombie(lvl, 0.5, -1.5);
    }

    private static net.minecraft.world.entity.monster.Zombie zombie(net.minecraft.server.level.ServerLevel lvl, double x, double z) {
        var zb = new net.minecraft.world.entity.monster.Husk(net.minecraft.world.entity.EntityType.HUSK, lvl);
        zb.setNoAi(true);
        zb.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(500);
        zb.setHealth(500);
        zb.moveTo(x, -60, z, 180f, 0f);
        lvl.addFreshEntity(zb);
        return zb;
    }

    private static void hit(net.minecraft.server.MinecraftServer s, boolean charge, String what) {
        var p = player(s);
        for (var z : new net.minecraft.world.entity.monster.Zombie[]{front, left, right, behind}) { z.setHealth(500); z.setDeltaMovement(0, 0, 0); z.moveTo(z.getX(), -60, z.getZ()); }
        if (charge) com.bromax.bromaxbattle.combat.ChargeAttacks.onIntent(p);
        p.attack(front);
    }

    private static void report(String what) {
        LOG.append(String.format(java.util.Locale.ROOT, "%n  %-28s front %.1f  left %.1f  right %.1f  behind %.1f  front moved %.2f",
                what, 500 - front.getHealth(), 500 - left.getHealth(), 500 - right.getHealth(), 500 - behind.getHealth(),
                Math.hypot(front.getX() - 0.5, front.getZ() - 2.5)));
    }

    private static void shot(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, "bhb_settings_" + name + ".png", mc.getMainRenderTarget(), msg -> {});
    }
}
