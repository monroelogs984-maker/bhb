package com.bromax.bromaxbattle.client.preview;

import com.bromax.bromaxbattle.BromaxBattle;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.Util;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

import java.io.File;
import java.util.List;

/**
 * Dev-only gallery capture for the CurseForge page ({@code ./gradlew runClient -PbhbShowcase}).
 *
 * Opens or creates the world "bhb_showcase", flattens a small patch in a meadow, then plays a
 * list of clips: a target dummy in front of the player, a BMM weapon in hand, real attacks
 * through MultiPlayerGameMode. Every rendered frame of a clip is cropped to 16:9, scaled to
 * 750x422 and written to screenshots/showcase/&lt;clip&gt;/NNNNN.png with a frame timestamp list,
 * so the frames can be assembled at a constant rate afterwards. Quits when done.
 */
@OnlyIn(Dist.CLIENT)
public final class Showcase {
    private static final boolean ENABLED = Boolean.getBoolean("bhb.showcase");
    private static final String FILTER = System.getProperty("bhb.showcase.only", "");
    private static final String WORLD = "bhb_showcase";
    private static final int OUT_W = 750, OUT_H = 422;

    /** thirdPerson: film from a camera beside the player; gui: keep the HUD (hotbar, hearts, Overpower bar). */
    private record Clip(String name, String weapon, boolean thirdPerson, boolean gui, int seconds) {}

    private static final List<Clip> CLIPS = List.of(
            new Clip("fp_longsword", "bromax_melees:longsword", false, false, 6),
            new Clip("fp_greathammer", "bromax_melees:greathammer", false, false, 6),
            new Clip("fp_spear", "bromax_melees:spear", false, false, 6),
            new Clip("fp_katana", "bromax_melees:katana", false, false, 6),
            new Clip("tp_longsword", "bromax_melees:longsword", true, false, 6),
            new Clip("tp_greatsword", "bromax_melees:diamond_greatsword", true, false, 6),
            new Clip("tp_halberd", "bromax_melees:halberd", true, false, 6),
            new Clip("tp_twinblades", "bromax_melees:twinblades", true, false, 6),
            new Clip("hud_overpower", "bromax_melees:diamond_longsword", false, true, 8));

    private boolean started;
    private int tick;            // ticks since joining the world
    private int clipIndex = -1;
    private int clipTick;        // ticks since the current clip was staged
    private int lastAttack;
    private boolean recording;
    private File clipDir;
    private int frame;
    private long recordStart;
    private StringBuilder times;
    private String playerName;
    private volatile boolean locationReady;
    private int readyTick = -1;
    /** F1 also hides the first-person hand, so the HUD is cancelled per frame instead. */
    private boolean hideHud;
    private boolean sideCamera;
    private net.minecraft.client.ParticleStatus oldParticles;

    public static void register() {
        if (ENABLED) NeoForge.EVENT_BUS.register(new Showcase());
    }

    private List<Clip> clips() {
        if (FILTER.isEmpty()) return CLIPS;
        return CLIPS.stream().filter(c -> c.name().contains(FILTER)).toList();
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
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_SENDCOMMANDFEEDBACK).set(false, null);
            LevelSettings settings = new LevelSettings(WORLD, GameType.SURVIVAL, false, Difficulty.EASY, true, rules,
                    new WorldDataConfiguration(net.minecraft.world.level.DataPackConfig.DEFAULT, FeatureFlags.DEFAULT_FLAGS));
            mc.createWorldOpenFlows().createFreshLevel(WORLD, settings, new WorldOptions(20261021L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET)
                            .getHolderOrThrow(WorldPresets.NORMAL).value().createWorldDimensions(),
                    new TitleScreen());
        });
    }

    @SubscribeEvent
    public void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null) return;
        tick++;
        if (tick == 20) {
            playerName = mc.player.getGameProfile().getName();
            mc.options.pauseOnLostFocus = false;
            mc.options.framerateLimit().set(30);
            mc.options.enableVsync().set(false);
            mc.options.bobView().set(false);
            moveToMeadow(mc.getSingleplayerServer());
        }
        if (!locationReady) return;
        if (readyTick < 0) {
            readyTick = tick;
            run("advancement grant " + playerName + " everything");
            run("recipe give " + playerName + " *");
        }
        if (tick == readyTick + 60) {
            run("execute at " + playerName + " run fill ~-12 ~ ~-12 ~12 ~2 ~12 minecraft:air replace minecraft:tall_grass");
            run("execute at " + playerName + " run fill ~-12 ~ ~-12 ~12 ~2 ~12 minecraft:air replace minecraft:short_grass");
            run("execute at " + playerName + " run tp " + playerName + " ~ ~ ~ 200 4");
        }
        if (tick < readyTick + 100) return;
        mc.getToasts().clear(); // no advancement/recipe popups in footage

        if (clipIndex >= clips().size()) {
            captureBench(mc);
            return;
        }
        if (clipIndex < 0 || clipTick >= stagedLength(clips().get(clipIndex))) {
            finishClip(mc);
            clipIndex++;
            if (clipIndex >= clips().size()) {
                captureBench(mc);
                return;
            }
            clipTick = 0;
            stage(clips().get(clipIndex));
        }
        Clip clip = clips().get(clipIndex);
        clipTick++;

        if (clipTick == 30) {
            mc.gui.getChat().clearMessages(false);
            hideHud = !clip.gui();
            if (oldParticles == null) oldParticles = mc.options.particles().get();
            mc.options.particles().set(clip.thirdPerson() ? net.minecraft.client.ParticleStatus.DECREASED
                    : net.minecraft.client.ParticleStatus.MINIMAL);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            if (clip.thirdPerson()) {
                ArmorStand cam = nearest(mc, ArmorStand.class);
                if (cam != null) {
                    mc.setCameraEntity(cam);
                    sideCamera = true;
                }
            }
            startRecording(mc, clip);
        }
        if (recording && clipTick >= 40) {
            Zombie target = nearest(mc, Zombie.class);
            if (target != null && mc.player.getAttackStrengthScale(0.5F) >= 0.95F && clipTick - lastAttack >= 6) {
                // BHB lunges the player forward on every swing; put the dummy back 3 blocks ahead
                run("execute at " + playerName + " rotated 200 0 as @e[type=minecraft:zombie] run tp @s ^ ^ ^3.0 facing entity "
                        + playerName + " feet");
                mc.gameMode.attack(mc.player, target);
                mc.player.swing(InteractionHand.MAIN_HAND);
                lastAttack = clipTick;
            }
        }
    }

    private static int stagedLength(Clip clip) {
        return 40 + clip.seconds() * 20 + 10;
    }

    /**
     * Finds a naturally flat, dry spot in plains-like grassland (heights from the world generator,
     * so nothing has to be loaded) and puts the player there.
     */
    private void moveToMeadow(MinecraftServer server) {
        server.execute(() -> {
            var level = server.overworld();
            var gen = level.getChunkSource().getGenerator();
            var rs = level.getChunkSource().randomState();
            BlockPos best = null;
            search:
            for (int r = 0; r <= 4096; r += 64) {
                for (int dx = -r; dx <= r; dx += 64) {
                    for (int dz = -r; dz <= r; dz += 64) {
                        if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                        int h = gen.getBaseHeight(dx, dz, net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG, level, rs);
                        int floor = gen.getBaseHeight(dx, dz, net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG, level, rs);
                        if (h != floor || h <= level.getSeaLevel() + 1) continue; // water
                        var biome = level.getUncachedNoiseBiome(dx >> 2, h >> 2, dz >> 2);
                        if (!(biome.is(Biomes.PLAINS) || biome.is(Biomes.SUNFLOWER_PLAINS) || biome.is(Biomes.MEADOW))) continue;
                        int min = h, max = h;
                        for (int ox = -12; ox <= 12; ox += 6) {
                            for (int oz = -12; oz <= 12; oz += 6) {
                                int hh = gen.getBaseHeight(dx + ox, dz + oz, net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG, level, rs);
                                min = Math.min(min, hh);
                                max = Math.max(max, hh);
                            }
                        }
                        if (max - min <= 1) {
                            best = new BlockPos(dx, h, dz);
                            break search;
                        }
                    }
                }
            }
            if (best == null) best = new BlockPos(0, gen.getBaseHeight(0, 0,
                    net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG, level, rs), 0);
            BromaxBattle.LOGGER.info("[BHB showcase] location {}", best);
            run("weather clear 1000000");
            run("time set 2300");
            run("tp " + playerName + " " + best.getX() + ".5 " + best.getY() + " " + best.getZ() + ".5 200 4");
            locationReady = true;
        });
    }

    private void stage(Clip clip) {
        String p = playerName;
        run("kill @e[type=minecraft:zombie]");
        // keep wandering animals and dropped items out of shot
        run("execute at " + p + " run kill @e[type=!minecraft:player,distance=..48]");
        run("kill @e[type=minecraft:armor_stand]");
        run("effect clear " + p);
        run("item replace entity " + p + " weapon.offhand with minecraft:air");
        if (clip.gui()) {
            run("item replace entity " + p + " hotbar.0 with " + clip.weapon());
            run("item replace entity " + p + " hotbar.1 with bromax_melees:diamond_greatsword");
            run("item replace entity " + p + " hotbar.2 with bromax_melees:spear");
            run("item replace entity " + p + " hotbar.3 with bromax_melees:katana");
            run("item replace entity " + p + " hotbar.4 with minecraft:cooked_beef 16");
            run("item replace entity " + p + " hotbar.5 with minecraft:torch 32");
        } else {
            run("clear " + p);
            run("item replace entity " + p + " weapon.mainhand with " + clip.weapon());
        }
        run("execute as " + p + " at @s run tp @s ~ ~ ~ 200 4");
        run("execute at " + p + " rotated 200 0 run summon minecraft:zombie ^ ^ ^3.0 "
                + "{NoAI:1b,Silent:1b,PersistenceRequired:1b,Health:1000f,"
                + "attributes:[{id:\"minecraft:generic.max_health\",base:1000d},"
                + "{id:\"minecraft:generic.knockback_resistance\",base:1d}],"
                + "ArmorItems:[{},{},{},{id:\"minecraft:iron_helmet\",count:1}]}");
        run("execute as @e[type=minecraft:zombie] at @s run tp @s ~ ~ ~ facing entity " + p + " feet");
        // Resistance V cancels the damage but keeps the red hit flash, so the dummy never dies
        run("effect give @e[type=minecraft:zombie] minecraft:resistance infinite 4 true");
        if (clip.thirdPerson()) {
            run("execute at " + p + " rotated 200 0 run summon minecraft:armor_stand ^-3.6 ^1.25 ^1.6 "
                    + "{Invisible:1b,Marker:1b,NoGravity:1b,Silent:1b}");
            run("execute at " + p + " rotated 200 0 positioned ^ ^1.0 ^1.5 "
                    + "as @e[type=minecraft:armor_stand] run tp @s ^-3.1 ^0.15 ^0.2 facing ~ ~ ~");
        }
        lastAttack = -100;
    }

    private void startRecording(Minecraft mc, Clip clip) {
        clipDir = new File(mc.gameDirectory, "screenshots/showcase/" + clip.name());
        clipDir.mkdirs();
        for (File old : clipDir.listFiles()) old.delete();
        frame = 0;
        times = new StringBuilder();
        recordStart = Util.getNanos();
        recording = true;
        BromaxBattle.LOGGER.info("[BHB showcase] recording {}", clip.name());
    }

    private void finishClip(Minecraft mc) {
        if (!recording) return;
        recording = false;
        String data = times.toString();
        File dir = clipDir;
        Util.ioPool().execute(() -> {
            try {
                java.nio.file.Files.writeString(new File(dir, "times.txt").toPath(), data);
            } catch (java.io.IOException e) {
                BromaxBattle.LOGGER.error("[BHB showcase] times.txt", e);
            }
        });
        mc.setCameraEntity(mc.player);
        hideHud = false;
        sideCamera = false;
        BromaxBattle.LOGGER.info("[BHB showcase] finished {} ({} frames)", dir.getName(), frame);
    }

    /** Last shot: the Weaponsmith's Bench screen for a greatsword, then quit. */
    private int benchTick = -1;
    private int benchOldGuiScale;

    private void captureBench(Minecraft mc) {
        if (benchTick < 0) {
            benchTick = 0;
            benchOldGuiScale = mc.options.guiScale().get();
            mc.options.guiScale().set(2);
            mc.resizeDisplay();
            var item = BuiltInRegistries.ITEM.get(ResourceLocation.parse("bromax_melees:diamond_greatsword"));
            com.bromax.bromaxbattle.overpower.client.BenchScreen.open(new ItemStack(item));
        }
        benchTick++;
        if (benchTick == 20) {
            clipDir = new File(mc.gameDirectory, "screenshots/showcase/still_bench");
            clipDir.mkdirs();
            saveFrame(mc, new File(clipDir, "bench.png"), false);
        }
        if (benchTick == 60) {
            mc.options.guiScale().set(benchOldGuiScale);
            if (oldParticles != null) mc.options.particles().set(oldParticles);
            mc.options.save();
            mc.stop();
        }
    }

    @SubscribeEvent
    public void onRenderGui(RenderGuiEvent.Pre event) {
        if (hideHud) event.setCanceled(true);
    }

    /** Side-camera clips: the camera is an armor stand, so drop the first-person hand. */
    @SubscribeEvent
    public void onRenderHand(RenderHandEvent event) {
        if (sideCamera) event.setCanceled(true);
    }

    /** No player name tags in gallery footage. */
    @SubscribeEvent
    public void onNameTag(RenderNameTagEvent event) {
        if (clipIndex >= 0) event.setCanRender(net.neoforged.neoforge.common.util.TriState.FALSE);
    }

    @SubscribeEvent
    public void onRenderFrame(RenderFrameEvent.Post event) {
        if (!recording) return;
        Minecraft mc = Minecraft.getInstance();
        times.append(frame).append(' ').append((Util.getNanos() - recordStart) / 1_000_000L).append('\n');
        saveFrame(mc, new File(clipDir, String.format("%05d.png", frame++)), true);
    }

    /** crop16x9: crop to 16:9 and scale to OUT_W x OUT_H; otherwise scale the whole frame to OUT_W wide. */
    private static void saveFrame(Minecraft mc, File out, boolean crop16x9) {
        NativeImage full = Screenshot.takeScreenshot(mc.getMainRenderTarget());
        int fw = full.getWidth(), fh = full.getHeight();
        int cw = fw, ch = fw * 9 / 16;
        if (ch > fh) {
            ch = fh;
            cw = fh * 16 / 9;
        }
        if (!crop16x9) {
            cw = fw;
            ch = fh;
        }
        NativeImage small = new NativeImage(OUT_W, crop16x9 ? OUT_H : OUT_W * fh / fw, false);
        full.resizeSubRectTo((fw - cw) / 2, (fh - ch) / 2, cw, ch, small);
        full.close();
        Util.ioPool().execute(() -> {
            try {
                small.writeToFile(out);
            } catch (java.io.IOException e) {
                BromaxBattle.LOGGER.error("[BHB showcase] frame", e);
            } finally {
                small.close();
            }
        });
    }

    private static <T extends Entity> T nearest(Minecraft mc, Class<T> type) {
        AABB box = mc.player.getBoundingBox().inflate(8);
        return mc.level.getEntitiesOfClass(type, box).stream()
                .min(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(mc.player)))
                .orElse(null);
    }

    private static void run(String command) {
        MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
        if (server == null) return;
        server.execute(() -> server.getCommands().performPrefixedCommand(
                server.createCommandSourceStack().withSuppressedOutput().withPermission(4), command));
    }
}
