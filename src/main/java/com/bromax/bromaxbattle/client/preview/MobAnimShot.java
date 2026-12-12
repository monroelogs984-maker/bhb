package com.bromax.bromaxbattle.client.preview;

import com.bromax.bromaxbattle.BromaxBattle;
import com.bromax.bromaxbattle.config.BromaxBattleConfig;
import com.bromax.bromaxbattle.mobs.MobAttacks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.common.MinecraftForge;

import java.util.ArrayList;
import java.util.List;

/** Dev: -PbhbMobShot. A row of armed mobs swinging at the camera; screenshots/bhb_mob_*.png, then quits. */
public final class MobAnimShot {
    private static final String WORLD = "bhb_mob_test";
    private static boolean started;
    private static int tick;
    private static final List<Mob> MOBS = new ArrayList<>();

    public static void register() {
        if (Boolean.getBoolean("bhb.mobshot")) MinecraftForge.EVENT_BUS.register(new MobAnimShot());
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
            LevelSettings settings = new LevelSettings(WORLD, GameType.CREATIVE, false, Difficulty.NORMAL,
                    true, new GameRules(), new WorldDataConfiguration(net.minecraft.world.level.DataPackConfig.DEFAULT, FeatureFlags.DEFAULT_FLAGS));
            mc.createWorldOpenFlows().createFreshLevel(WORLD, settings, new WorldOptions(0L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());
        });
    }

    private static ItemStack item(String id, ItemStack fallback) {
        var it = BuiltInRegistries.ITEM.get(new ResourceLocation(id));
        return it == Items.AIR ? fallback : new ItemStack(it);
    }

    @SubscribeEvent
    public void onClientTick(net.minecraftforge.event.TickEvent.ClientTickEvent event) {
        if (event.phase != net.minecraftforge.event.TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null) return;
        MinecraftServer server = mc.getSingleplayerServer();
        tick++;
        if (tick == 40) {
            mc.options.hideGui = true;
            server.execute(() -> setup(server));
        }
        // a swing every 30 ticks, screenshots through it
        if (tick >= 80 && tick < 80 + 30 * 4) {
            int t = (tick - 80) % 30, swing = (tick - 80) / 30;
            if (t == 0) server.execute(() -> {
                ServerPlayer p = server.getPlayerList().getPlayers().get(0);
                for (Mob m : MOBS) MobAttacks.intercept(m, p);
            });
            if (t == 3 || t == 6 || t == 9 || t == 14) {
                Screenshot.grab(mc.gameDirectory, "bhb_mob_" + swing + "_" + t + ".png", mc.getMainRenderTarget(), msg -> {});
            }
        }
        if (tick == 80 + 30 * 4 + 5) {
            BromaxBattle.LOGGER.info("MOBSHOT done");
            mc.stop();
        }
    }

    private static void setup(MinecraftServer server) {
        var level = server.overworld();
        BromaxBattleConfig.MOB_ATTACKS.set(true);
        BromaxBattleConfig.ATTACK_VARIANTS.set(true);
        server.setDifficulty(Difficulty.NORMAL, true);
        level.setDayTime(6000);
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0);
        ServerPlayer p = server.getPlayerList().getPlayers().get(0);
        p.setGameMode(GameType.SPECTATOR);
        p.teleportTo(level, 0.5, y + 0.4, -4.2, 0f, 8f);
        Object[][] row = {
            {EntityType.HUSK, item("bromax_melees:iron_longsword", new ItemStack(Items.IRON_SWORD))},
            {EntityType.VINDICATOR, new ItemStack(Items.IRON_AXE)},
            {EntityType.PIGLIN, new ItemStack(Items.GOLDEN_SWORD)},
            {EntityType.HUSK, ItemStack.EMPTY},
            {EntityType.WITHER_SKELETON, item("bromax_melees:iron_greatsword", new ItemStack(Items.STONE_SWORD))},
        };
        for (int i = 0; i < row.length; i++) {
            @SuppressWarnings("unchecked")
            Mob m = ((EntityType<? extends Mob>) row[i][0]).create(level);
            m.setNoAi(true);
            m.setInvulnerable(true);
            m.setItemSlot(EquipmentSlot.MAINHAND, (ItemStack) row[i][1]);
            m.setLeftHanded(false);
            double x = 0.5 + (i - 2) * 1.6;
            m.moveTo(x, y, 1.6, 180f, 0f);
            m.setYBodyRot(180f);
            m.setYHeadRot(180f);
            if (m instanceof net.minecraft.world.entity.monster.piglin.Piglin piglin) piglin.setImmuneToZombification(true);
            level.addFreshEntity(m);
            MOBS.add(m);
        }
    }
}
