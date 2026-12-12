package com.bromax.bromaxbattle.dev;

import com.bromax.bromaxbattle.BromaxBattle;
import com.bromax.bromaxbattle.config.BromaxBattleConfig;
import com.bromax.bromaxbattle.special.SpecialAttack;
import com.bromax.bromaxbattle.special.Specials;
import com.bromax.bromaxbattle.weapon.WeaponAttributes;
import com.bromax.bromaxbattle.weapon.WeaponRegistry;
import com.mojang.authlib.GameProfile;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.monster.EntityHusk;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.PotionEffect;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Dev: -Dbhb.specialservertest=true. Every special, one at a time, by a fake player at four
 * husks (front, left, right, behind); logs damage per husk, movement and effects as SPECIALTEST.
 */
public final class SpecialServerTest {
    private static final class Case {
        final Item item; final int slot; final SpecialAttack special;
        Case(Item item, int slot, SpecialAttack special) { this.item = item; this.slot = slot; this.special = special; }
    }

    private static final int SLOT = 140;
    private static final double[][] AT = {{0, 2.8}, {1.7, 2.0}, {-1.7, 2.0}, {2.5, -2.2}};
    private static final String[] NAMES = {"front", "left", "right", "behind"};

    private final List<Case> cases = new ArrayList<>();
    private final StringBuilder log = new StringBuilder();
    private FakePlayer player;
    private final EntityHusk[] husks = new EntityHusk[4];
    private Vec3d origin;
    private int tick = -1, y;
    private float frontTop;
    private double frontNear, frontFar;

    public static void register() {
        if (Boolean.getBoolean("bhb.specialservertest")) MinecraftForge.EVENT_BUS.register(new SpecialServerTest());
    }

    @SubscribeEvent
    public void onDamage(LivingDamageEvent e) {
        if (player == null || e.getEntityLiving() == husks[0] || !(e.getEntityLiving() instanceof EntityHusk)) return;
        BromaxBattle.LOGGER.info("SPECIALTEST side damage {} at tick {}", e.getAmount(), (tick - 40) % SLOT);
    }

    @SubscribeEvent
    public void onTick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        MinecraftServer server = FMLCommonHandler.instance().getMinecraftServerInstance();
        if (server == null || server.getPlayerList().getCurrentPlayerCount() == 0 && tick < 0) return;
        WorldServer level = server.getWorld(0);
        tick++;
        if (tick == 20) setup(server, level);
        if (tick <= 20 || player == null) return;
        DevWorld.sprint(server, 400);
        int t = tick - 40;
        if (t < 0) return;
        int i = t / SLOT, k = t % SLOT;
        if (i >= cases.size()) {
            if (k == 0) {
                BromaxBattle.LOGGER.info("SPECIALTEST results ({} specials):{}", cases.size(), log);
                DevWorld.quit();
            }
            return;
        }
        Case c = cases.get(i);
        int charge = BromaxBattleConfig.specialChargeTicks();
        int unleash = 6 + charge + 1;
        if (k == 0) prepare(c);
        if (k == 5) {
            ready();
            Specials.onCharge(player, true);
            if (!Specials.isBusy(player.getUniqueID())) log.append(String.format(Locale.ROOT, "%n  %-18s CHARGE REFUSED", c.special.id.getResourcePath()));
        }
        if (k == unleash) Specials.onUnleash(player, c.slot, husks[0].getEntityId());
        Specials.tick(player);
        physics();
        if (k > unleash) {
            frontTop = (float) Math.max(frontTop, husks[0].posY - y);
            double dx = husks[0].posX - origin.x, dz = husks[0].posZ - origin.z, d = Math.sqrt(dx * dx + dz * dz);
            frontNear = Math.min(frontNear, d);
            frontFar = Math.max(frontFar, d);
        }
        if (k == unleash + c.special.duration + 6) report(c);
    }

    private void setup(MinecraftServer server, WorldServer level) {
        server.setDifficultyForAllWorlds(EnumDifficulty.NORMAL);
        level.setWorldTime(6000);
        BromaxBattleConfig.setForTest(BromaxBattleConfig.SPECIAL_ATTACKS, true); // off by default
        ObfuscationReflectionHelper.setPrivateValue(BromaxBattleConfig.class, null, 0, "specialCooldownTicks");
        y = 100;
        for (int x = -20; x <= 20; x++) for (int z = -20; z <= 20; z++) {
            level.setBlockState(new BlockPos(x, y - 1, z), Blocks.STONE.getDefaultState(), 2);
            for (int h = 0; h < 4; h++) level.setBlockState(new BlockPos(x, y + h, z), Blocks.AIR.getDefaultState(), 2);
        }
        // the real (creative) player stands by, so the arena's chunks stay loaded and its husks tick
        if (!server.getPlayerList().getPlayers().isEmpty()) server.getPlayerList().getPlayers().get(0).setPositionAndUpdate(0.5, y, -10.5);
        player = FakePlayerFactory.get(level, new GameProfile(UUID.nameUUIDFromBytes("bhb-special-test".getBytes()), "SpecialTest"));
        player.setEntityInvulnerable(true);
        // not added to the world: 1.12.2 would track it and send to its missing connection
        for (int h = 0; h < 4; h++) {
            EntityHusk husk = new EntityHusk(level);
            husk.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(500);
            husk.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0);
            husk.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(0);
            husk.enablePersistence();
            husk.setLocationAndAngles(0.5, y, 0.5, 0, 0);
            level.spawnEntity(husk);
            husks[h] = husk;
        }
        Set<String> only = new HashSet<>();
        for (String s : System.getProperty("bhb.specialtest.only", "").split(",")) if (!s.trim().isEmpty()) only.add(s.trim());
        Set<String> seen = new HashSet<>();
        List<Item> items = new ArrayList<>(ForgeRegistries.ITEMS.getValuesCollection());
        // BMM's own weapons first, the plain iron ones (no material prefix) before tiers
        items.sort(Comparator.comparing((Item it) -> !it.getRegistryName().getResourceDomain().equals("bromax_melees"))
                .thenComparingLong(it -> it.getRegistryName().getResourcePath().chars().filter(ch -> ch == '_').count()));
        for (Item item : items) {
            WeaponAttributes attrs = WeaponRegistry.INSTANCE.getAttributes(new ItemStack(item));
            if (attrs == null || attrs.category.isRanged()) continue;
            for (int s = 0; s < 2; s++) {
                ResourceLocation sp = attrs.specials[s];
                if (sp == null || !seen.add(sp.toString())) continue;
                if (!only.isEmpty() && !only.contains(sp.getResourcePath())) continue;
                SpecialAttack special = SpecialAttack.get(sp);
                if (special != null) cases.add(new Case(item, s, special));
                else log.append(String.format("%n  MISSING %s (%s)", sp, item.getRegistryName()));
            }
        }
        cases.sort(Comparator.comparing(c -> c.special.id.getResourcePath()));
        BromaxBattle.LOGGER.info("SPECIALTEST: {} specials", cases.size());
    }

    private void prepare(Case c) {
        Specials.forget(player.getUniqueID());
        player.setLocationAndAngles(0.5, y, 0.5, 0f, 0f); // facing +Z
        player.motionX = player.motionY = player.motionZ = 0;
        player.setHeldItem(EnumHand.MAIN_HAND, new ItemStack(c.item));
        // the weapon's attribute modifiers are applied in onUpdate, which a fake player never runs
        if (lastStack != null) player.getAttributeMap().removeAttributeModifiers(lastStack.getAttributeModifiers(net.minecraft.inventory.EntityEquipmentSlot.MAINHAND));
        lastStack = player.getHeldItemMainhand();
        player.getAttributeMap().applyAttributeModifiers(lastStack.getAttributeModifiers(net.minecraft.inventory.EntityEquipmentSlot.MAINHAND));
        origin = pos(player);
        for (int h = 0; h < 4; h++) {
            EntityHusk husk = husks[h];
            husk.clearActivePotions();
            husk.setHealth(500);
            husk.extinguish();
            husk.fallDistance = 0;
            husk.motionX = husk.motionY = husk.motionZ = 0;
            husk.setLocationAndAngles(0.5 + AT[h][0], y, 0.5 + AT[h][1], 180f, 0f);
        }
        frontTop = 0;
        frontNear = frontFar = AT[0][1];
    }

    private ItemStack lastStack;

    /** The fake player isn't ticked: fill its attack bar and apply its velocity by hand. */
    private void ready() {
        ObfuscationReflectionHelper.setPrivateValue(EntityLivingBase.class, player, 1000, "field_184617_aD");
    }

    private void physics() {
        double vx = player.motionX, vy = player.motionY, vz = player.motionZ;
        if (vx * vx + vy * vy + vz * vz < 1e-6) return;
        player.move(MoverType.SELF, vx, vy, vz);
        double drag = player.onGround ? 0.546 : 0.91;
        player.motionX = vx * drag;
        player.motionY = (vy - 0.08) * 0.98;
        player.motionZ = vz * drag;
        if (player.onGround && player.motionX * player.motionX + player.motionZ * player.motionZ < 1e-4) {
            player.motionX = player.motionY = player.motionZ = 0;
        }
    }

    private void report(Case c) {
        double dps = player.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue()
                * player.getEntityAttribute(SharedMonsterAttributes.ATTACK_SPEED).getAttributeValue();
        double pool = dps * (BromaxBattleConfig.specialChargeTicks() + c.special.duration) / 20.0 * BromaxBattleConfig.specialDamage();
        StringBuilder dmg = new StringBuilder();
        for (int h = 0; h < 4; h++) dmg.append(String.format(Locale.ROOT, " %s %.1f", NAMES[h], 500 - husks[h].getHealth()));
        StringBuilder fx = new StringBuilder();
        for (PotionEffect ef : husks[0].getActivePotionEffects()) {
            fx.append(' ').append(String.valueOf(ef.getPotion().getRegistryName()).replace("minecraft:", "").replace("bromax_battle:", ""));
        }
        for (PotionEffect ef : player.getActivePotionEffects()) fx.append(" player:").append(ef.getPotion().getRegistryName());
        log.append(String.format(Locale.ROOT, "%n  %-18s %s %-22s pool %.1f |%s | moved %.1f | front: rose %.2f, dist %.1f..%.1f%s%s",
                c.special.id.getResourcePath(), c.slot == 0 ? "A" : "B", c.item.getRegistryName().getResourcePath(), pool, dmg,
                pos(player).distanceTo(origin), frontTop, frontNear, frontFar,
                husks[0].isBurning() ? ", burning" : "", fx.length() > 0 ? ", effects:" + fx : ""));
    }

    /** Where the entity is. Not getPositionVector(): Forge's FakePlayer reports (0, 0, 0) there. */
    private static Vec3d pos(net.minecraft.entity.Entity e) {
        return new Vec3d(e.posX, e.posY, e.posZ);
    }
}
