package com.bromax.bromaxbattle.dev;

import com.bromax.bromaxbattle.BromaxBattle;
import com.bromax.bromaxbattle.config.BromaxBattleConfig;
import com.bromax.bromaxbattle.special.SpecialAttack;
import com.bromax.bromaxbattle.special.Specials;
import com.bromax.bromaxbattle.weapon.WeaponAttributes;
import com.bromax.bromaxbattle.weapon.WeaponRegistry;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Dev: {@code ./gradlew runServer -PbhbSpecialServerTest} (optionally {@code -PbhbSpecialOnly=name,name}).
 * Runs every special with a fake player on a headless server at sprint speed against four husks that keep
 * their AI (so knockback, launch and pull move them) but can't walk, logs SPECIALTEST lines, then stops.
 */
public final class SpecialServerTest {
    private record Case(Item item, int slot, SpecialAttack special) {}

    private static final int SLOT = 140;
    private static final double[][] AT = {{0, 2.8}, {1.7, 2.0}, {-1.7, 2.0}, {2.5, -2.2}};
    private static final String[] NAMES = {"front", "left", "right", "behind"};

    private final List<Case> cases = new ArrayList<>();
    private final StringBuilder log = new StringBuilder();
    private FakePlayer player;
    private final Husk[] husks = new Husk[4];
    private Vec3 origin;
    private int tick, y;
    private boolean sprint;
    private static Field nextTickTime;
    private float frontTop;
    private double frontNear, frontFar;

    public static void register() {
        if (Boolean.getBoolean("bhb.specialservertest")) MinecraftForge.EVENT_BUS.register(new SpecialServerTest());
    }

    @net.minecraftforge.eventbus.api.SubscribeEvent
    public void onDamage(net.minecraftforge.event.entity.living.LivingDamageEvent e) {
        if (player == null || e.getEntity() == husks[0] || !(e.getEntity() instanceof Husk)) return;
        BromaxBattle.LOGGER.info("SPECIALTEST side damage {} from {} (direct {}) at tick {}", e.getAmount(),
                e.getSource().getMsgId(), e.getSource().getDirectEntity(), (tick - 40) % SLOT);
    }

    @net.minecraftforge.eventbus.api.SubscribeEvent
    public void onTick(net.minecraftforge.event.TickEvent.ServerTickEvent e) {
        if (e.phase != net.minecraftforge.event.TickEvent.Phase.END) return;
        MinecraftServer server = e.getServer();
        if (sprint) pullNextTick(server);
        ServerLevel level = server.overworld();
        tick++;
        if (tick == 20) setup(server, level);
        if (tick <= 20 || player == null) return;
        int t = tick - 40;
        if (t < 0) return;
        int i = t / SLOT, k = t % SLOT;
        if (i >= cases.size()) {
            if (k == 0) {
                BromaxBattle.LOGGER.info("SPECIALTEST results ({} specials):{}", cases.size(), log);
                server.halt(false);
            }
            return;
        }
        Case c = cases.get(i);
        int charge = BromaxBattleConfig.specialChargeTicks();
        int unleash = 6 + charge + 1;
        if (k == 0) prepare(level, c);
        if (k == 5) {
            ready();
            Specials.onCharge(player, true);
            if (!Specials.isBusy(player.getUUID())) log.append(String.format(Locale.ROOT, "%n  %-18s CHARGE REFUSED", c.special.id.getPath()));
        }
        if (k == unleash) Specials.onUnleash(player, c.slot, husks[0].getId());
        Specials.tick(player);
        physics();
        if (k > unleash) {
            frontTop = (float) Math.max(frontTop, husks[0].getY() - y);
            double d = husks[0].position().subtract(origin).horizontalDistance();
            frontNear = Math.min(frontNear, d);
            frontFar = Math.max(frontFar, d);
        }
        if (k == unleash + c.special.duration + 6) report(c);
    }

    /** Run the next tick right away: dev runtime uses Mojang names, so the field is found by name. */
    private static void pullNextTick(MinecraftServer server) {
        try {
            if (nextTickTime == null) {
                nextTickTime = MinecraftServer.class.getDeclaredField("nextTickTime");
                nextTickTime.setAccessible(true);
            }
            nextTickTime.setLong(server, net.minecraft.Util.getMillis());
        } catch (ReflectiveOperationException ex) {
            BromaxBattle.LOGGER.warn("SPECIALTEST cannot sprint: {}", ex.toString());
        }
    }

    private void setup(MinecraftServer server, ServerLevel level) {
        server.setDifficulty(Difficulty.NORMAL, true);
        level.setDayTime(6000);
        BromaxBattleConfig.SPECIAL_COOLDOWN_TICKS.set(0);
        BromaxBattleConfig.SPECIAL_ATTACKS.set(true); // off by default
        y = 100;
        for (int cx = -2; cx <= 2; cx++) for (int cz = -2; cz <= 2; cz++) level.setChunkForced(cx, cz, true);
        for (int x = -20; x <= 20; x++) for (int z = -20; z <= 20; z++) {
            level.setBlock(new BlockPos(x, y - 1, z), Blocks.STONE.defaultBlockState(), 2);
            for (int h = 0; h < 4; h++) level.setBlock(new BlockPos(x, y + h, z), Blocks.AIR.defaultBlockState(), 2);
        }
        player = new FakePlayer(level, new GameProfile(UUID.nameUUIDFromBytes("bhb-special-test".getBytes()), "SpecialTest"));
        player.setInvulnerable(true);
        level.addFreshEntity(player);
        for (int h = 0; h < 4; h++) {
            Husk husk = new Husk(EntityType.HUSK, level);
            husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);
            husk.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
            husk.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(0);
            husk.setPersistenceRequired();
            husk.moveTo(0.5, y, 0.5);
            level.addFreshEntity(husk);
            husks[h] = husk;
        }
        Set<String> only = new HashSet<>();
        for (String s : System.getProperty("bhb.specialtest.only", "").split(",")) if (!s.isBlank()) only.add(s.trim());
        Set<String> seen = new HashSet<>();
        List<Item> items = new ArrayList<>();
        BuiltInRegistries.ITEM.forEach(items::add);
        // BMM's own weapons first: vanilla swords/axes/maces also carry categories but are weaker
        // and of those the plain iron ones (no material prefix), whose tiers add no hit effects of their own
        items.sort(java.util.Comparator.comparing((Item it) -> !BuiltInRegistries.ITEM.getKey(it).getNamespace().equals("bromax_melees"))
                .thenComparingLong(it -> BuiltInRegistries.ITEM.getKey(it).getPath().chars().filter(ch -> ch == '_').count()));
        for (Item item : items) {
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
            WeaponAttributes attrs = WeaponRegistry.INSTANCE.getAttributes(new ItemStack(item));
            if (attrs == null || attrs.specials == null || attrs.category.isRanged()) continue;
            for (int s = 0; s < 2; s++) {
                ResourceLocation sp = attrs.specials[s];
                if (sp == null || !seen.add(sp.toString())) continue;
                if (!only.isEmpty() && !only.contains(sp.getPath())) continue;
                SpecialAttack special = SpecialAttack.get(sp);
                if (special != null) cases.add(new Case(item, s, special));
                else log.append("%n  MISSING %s (%s)".formatted(sp, id));
            }
        }
        cases.sort((a, b) -> a.special.id.getPath().compareTo(b.special.id.getPath()));
        sprint = true; // 1.20.1 has no tick sprint: onTick pulls the next tick forward instead
        BromaxBattle.LOGGER.info("SPECIALTEST: {} specials, sprinting", cases.size());
    }

    private void prepare(ServerLevel level, Case c) {
        Specials.forget(player.getUUID());
        player.moveTo(0.5, y, 0.5, 0f, 0f); // facing +Z
        player.setDeltaMovement(Vec3.ZERO);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(c.item));
        call(player, "detectEquipmentUpdates");
        origin = player.position();
        for (int h = 0; h < 4; h++) {
            Husk husk = husks[h];
            husk.removeAllEffects();
            husk.setHealth(500);
            husk.clearFire();
            husk.resetFallDistance();
            husk.setDeltaMovement(Vec3.ZERO);
            husk.moveTo(0.5 + AT[h][0], y, 0.5 + AT[h][1], 180f, 0f);
        }
        frontTop = 0;
        frontNear = frontFar = AT[0][1];
    }

    /** The fake player isn't ticked: fill its attack bar and apply its velocity by hand. */
    private void ready() {
        try {
            Field f = LivingEntity.class.getDeclaredField("attackStrengthTicker");
            f.setAccessible(true);
            f.setInt(player, 1000);
        } catch (ReflectiveOperationException ex) {
            throw new RuntimeException(ex);
        }
    }

    private void physics() {
        Vec3 v = player.getDeltaMovement();
        if (v.lengthSqr() < 1e-6) return;
        player.move(MoverType.SELF, v);
        double drag = player.onGround() ? 0.546 : 0.91;
        player.setDeltaMovement(v.x * drag, (v.y - 0.08) * 0.98, v.z * drag);
        if (player.onGround() && player.getDeltaMovement().horizontalDistanceSqr() < 1e-4) player.setDeltaMovement(Vec3.ZERO);
    }

    private void report(Case c) {
        double dps = player.getAttributeValue(Attributes.ATTACK_DAMAGE) * player.getAttributeValue(Attributes.ATTACK_SPEED);
        double pool = dps * (BromaxBattleConfig.specialChargeTicks() + c.special.duration) / 20.0 * BromaxBattleConfig.specialDamage();
        StringBuilder dmg = new StringBuilder();
        for (int h = 0; h < 4; h++) dmg.append(String.format(Locale.ROOT, " %s %.1f", NAMES[h], 500 - husks[h].getHealth()));
        StringBuilder fx = new StringBuilder();
        husks[0].getActiveEffects().forEach(ef -> fx.append(' ').append(String.valueOf(BuiltInRegistries.MOB_EFFECT.getKey(ef.getEffect())).replace("minecraft:", "").replace("bromax_battle:", "")));
        log.append(String.format(Locale.ROOT, "%n  %-18s %s %-22s pool %.1f |%s | moved %.1f | front: rose %.2f, dist %.1f..%.1f%s%s",
                c.special.id.getPath(), c.slot == 0 ? "A" : "B", BuiltInRegistries.ITEM.getKey(c.item).getPath(), pool, dmg, player.position().distanceTo(origin), frontTop,
                frontNear, frontFar, husks[0].isOnFire() ? ", burning" : "", fx.length() > 0 ? ", effects:" + fx : ""));
    }

    private static void call(Object o, String name) {
        try {
            Method m = LivingEntity.class.getDeclaredMethod(name);
            m.setAccessible(true);
            m.invoke(o);
        } catch (ReflectiveOperationException ex) {
            throw new RuntimeException(ex);
        }
    }
}
