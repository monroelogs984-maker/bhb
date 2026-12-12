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

/** Dev: -Dbhb.specialtest=true runs each built special on husks in a flat world, screenshots the impact, logs SPECIALTEST results, quits. */
public final class SpecialTest {
    private static final String WORLD = "bhb_special_test";
    private static boolean started;
    private static int tick;

    public static void register() {
        if (Boolean.getBoolean("bhb.specialtest")) MinecraftForge.EVENT_BUS.register(new SpecialTest());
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

    private record Case(String item, int slot, String special, int shotTick) {}
    // generated from weapon_attributes "specials" (polearm has no BMM item to test with)
    private static final Case[] CASES = {
        new Case("bromax_melees:battleaxe", 0, "berserker_whirl", 20),
        new Case("bromax_melees:broadsword", 0, "shield_breaker", 16),
        new Case("bromax_melees:claw", 0, "rending_frenzy", 22),
        new Case("bromax_melees:cleaver", 0, "mincemeat", 22),
        new Case("bromax_melees:dagger", 0, "shadow_dance", 17),
        new Case("bromax_melees:executioners_sword", 0, "verdict", 27),
        new Case("bromax_melees:falchion", 0, "butchers_arc", 19),
        new Case("bromax_melees:flail", 0, "chain_storm", 26),
        new Case("bromax_melees:flamberge", 0, "inferno_upheaval", 26),
        new Case("bromax_melees:gauntlets", 0, "hundred_fists", 26),
        new Case("bromax_melees:glaive", 0, "crescent_moon", 14),
        new Case("bromax_melees:greataxe", 0, "reaving_spin", 13),
        new Case("bromax_melees:greathammer", 0, "tectonic_slam", 20),
        new Case("bromax_melees:greatsword", 0, "earthsplitter", 19),
        new Case("bromax_melees:halberd", 0, "hook_and_haul", 18),
        new Case("bromax_melees:hammer", 0, "anvil_strike", 20),
        new Case("bromax_melees:handaxe", 0, "boomerang_hatchet", 11),
        new Case("bromax_melees:hunters_knife", 0, "hunters_mark", 9),
        new Case("bromax_melees:katana", 0, "falling_petals", 24),
        new Case("bromax_melees:lance", 0, "joust", 17),
        new Case("bromax_melees:longsword", 0, "spinning_backhand", 13),
        new Case("bromax_melees:lumberaxe", 0, "timber", 27),
        new Case("bromax_melees:mace", 0, "bell_ringer", 14),
        new Case("bromax_melees:nunchaku", 0, "dragon_spin", 6),
        new Case("bromax_melees:pike", 0, "hedge_of_points", 10),
        new Case("bromax_melees:quarterstaff", 0, "spinning_wall", 8),
        new Case("bromax_melees:rapier", 0, "hundred_points", 24),
        new Case("bromax_melees:rapier", 1, "fleche", 9),
        new Case("bromax_melees:sabre", 0, "cavalry_cut", 7),
        new Case("bromax_melees:sai", 0, "trap_and_strike", 20),
        new Case("bromax_melees:scythe", 0, "grim_harvest", 16),
        new Case("bromax_melees:shortsword", 0, "riposte_rush", 14),
        new Case("bromax_melees:sickle", 0, "blade_flurry", 30),
        new Case("bromax_melees:spear", 0, "skewer_charge", 15),
        new Case("bromax_melees:staff", 0, "arcane_slam", 14),
        new Case("bromax_melees:stiletto", 0, "gap_finder", 12),
        new Case("bromax_melees:trident", 0, "tidal_thrust", 10),
        new Case("bromax_melees:twinblades", 0, "blade_tornado", 6),
        new Case("bromax_melees:warhammer", 0, "crater", 16),
        new Case("bromax_melees:whip", 0, "lash_pull", 9),
        new Case("bromax_melees:zweihander", 0, "halfsword_breach", 14),
    };
    private static final int SLOT = 160; // ticks per case
    private static net.minecraft.world.entity.monster.Husk front, left, right, behind;
    private static final StringBuilder LOG = new StringBuilder();
    private static net.minecraft.world.phys.Vec3 startPos;
    private static float maxFrontY;

    @SubscribeEvent
    public void onClientTick(net.minecraftforge.event.TickEvent.ClientTickEvent event) {
        if (event.phase != net.minecraftforge.event.TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null) return;
        tick++;
        var server = mc.getSingleplayerServer();
        if (tick == 40) { server.execute(() -> setup(server)); mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); }
        int base = 80;
        int i = (tick - base) / SLOT, t = (tick - base) % SLOT;
        if (tick >= base && i < CASES.length) {
            Case c = CASES[i];
            var def = com.bromax.bromaxbattle.special.SpecialAttack.get(new net.minecraft.resources.ResourceLocation("bromax_battle:" + c.special()));
            if (t == 0) server.execute(() -> prepare(server, c));
            if (t == 30) server.execute(() -> com.bromax.bromaxbattle.special.Specials.onCharge(player(server), true));
            if (t == 92) server.execute(() -> com.bromax.bromaxbattle.special.Specials.onUnleash(player(server), c.slot(), front.getId()));
            if (t > 92 && t < 92 + def.duration) server.execute(() -> maxFrontY = (float) Math.max(maxFrontY, front.getY()));
            if (t == 92 + c.shotTick()) shot(mc, c.special());
            if (t == 92 + c.shotTick() + 8) shot(mc, c.special() + "_after");
            if (t == 92 + def.duration + 4) server.execute(() -> report(server, c));
            if (i == 0 && t == 92 + def.duration + 6) server.execute(() -> {
                var p = player(server);
                com.bromax.bromaxbattle.special.Specials.onCharge(p, true);
                LOG.append("%n  charge again right after: ".formatted() + (com.bromax.bromaxbattle.special.Specials.isBusy(p.getUUID()) ? "ALLOWED (wrong)" : "refused (cooldown)"));
                com.bromax.bromaxbattle.config.BromaxBattleConfig.SPECIAL_COOLDOWN_TICKS.set(0);
                com.bromax.bromaxbattle.special.Specials.onCharge(p, false);
                com.bromax.bromaxbattle.special.Specials.forget(p.getUUID()); // drop the cooldown already running
            });
        }
        if (tick == base + CASES.length * SLOT + 5) { com.bromax.bromaxbattle.BromaxBattle.LOGGER.info("SPECIALTEST results:{}", LOG); mc.stop(); }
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
        lvl.setDayTime(6000);
        front = husk(lvl); left = husk(lvl); right = husk(lvl); behind = husk(lvl);
    }

    private static net.minecraft.world.entity.monster.Husk husk(net.minecraft.server.level.ServerLevel lvl) {
        var h = new net.minecraft.world.entity.monster.Husk(net.minecraft.world.entity.EntityType.HUSK, lvl);
        h.setNoAi(true);
        h.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(500);
        lvl.addFreshEntity(h);
        return h;
    }

    private static void prepare(net.minecraft.server.MinecraftServer s, Case c) {
        var p = player(s);
        p.teleportTo(p.serverLevel(), 0.5, -60, 0.5, 0f, 0f); // facing +Z
        p.setDeltaMovement(0, 0, 0);
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(
                net.minecraft.core.registries.BuiltInRegistries.ITEM.get(new net.minecraft.resources.ResourceLocation(c.item()))));
        double[][] at = {{0.5, 2.8}, {2.2, 2.0}, {-1.2, 2.0}, {3.0, -2.2}};
        var hs = new net.minecraft.world.entity.monster.Husk[]{front, left, right, behind};
        for (int k = 0; k < 4; k++) {
            hs[k].setHealth(500); hs[k].clearFire(); hs[k].setDeltaMovement(0, 0, 0);
            hs[k].moveTo(at[k][0], -60, at[k][1], 180f, 0f);
        }
        startPos = p.position();
        maxFrontY = -60;
    }

    private static void report(net.minecraft.server.MinecraftServer s, Case c) {
        var p = player(s);
        double dps = p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE)
                * p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED);
        var def = com.bromax.bromaxbattle.special.SpecialAttack.get(new net.minecraft.resources.ResourceLocation("bromax_battle:" + c.special()));
        double pool = dps * (60 + def.duration) / 20.0 * 1.5;
        LOG.append(String.format(java.util.Locale.ROOT,
                "%n  %-18s pool %.1f | front %.1f left %.1f right %.1f behind %.1f | player moved %.1f | front rose %.2f, burning %s",
                c.special(), pool, 500 - front.getHealth(), 500 - left.getHealth(), 500 - right.getHealth(), 500 - behind.getHealth(),
                p.position().distanceTo(startPos), maxFrontY + 60, front.isOnFire()));
    }

    private static void shot(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, "bhb_special_" + name + ".png", mc.getMainRenderTarget(), msg -> {});
    }
}
