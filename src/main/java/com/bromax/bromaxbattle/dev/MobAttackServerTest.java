package com.bromax.bromaxbattle.dev;

import com.bromax.bromaxbattle.BromaxBattle;
import com.bromax.bromaxbattle.config.BromaxBattleConfig;
import com.bromax.bromaxbattle.mobs.MobAttacks;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.monster.EntityEnderman;
import net.minecraft.entity.monster.EntityHusk;
import net.minecraft.entity.monster.EntityPigZombie;
import net.minecraft.entity.monster.EntitySkeleton;
import net.minecraft.entity.monster.EntitySpider;
import net.minecraft.entity.monster.EntityVindicator;
import net.minecraft.entity.monster.EntityWitch;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

/**
 * Dev: -Dbhb.mobservertest=true. Mob weapon moves on and off: when each mob's hit lands after it
 * starts its attack, how much it deals, and which mobs take part. Logs MOBTEST.
 */
public final class MobAttackServerTest {
    private static final class Case {
        final String name; final Function<World, EntityLiving> type; final ItemStack held;
        final boolean feature, anyHumanoid, stepAway;
        Case(String name, Function<World, EntityLiving> type, ItemStack held, boolean feature, boolean anyHumanoid, boolean stepAway) {
            this.name = name; this.type = type; this.held = held; this.feature = feature; this.anyHumanoid = anyHumanoid; this.stepAway = stepAway;
        }
    }

    private static final int SLOT = 60;
    private final List<Case> cases = new ArrayList<>();
    private final StringBuilder log = new StringBuilder();
    private int tick = -1, y = 100;
    private EntityLiving attacker;
    private EntityLivingBase dummy;
    private float dealt;
    private int landedAt = -1, swingTicks = -1;

    public static void register() {
        if (Boolean.getBoolean("bhb.mobservertest")) MinecraftForge.EVENT_BUS.register(new MobAttackServerTest());
    }

    private static ItemStack item(String id) {
        Item it = ForgeRegistries.ITEMS.getValue(new ResourceLocation(id));
        return it == null ? ItemStack.EMPTY : new ItemStack(it);
    }

    @SubscribeEvent
    public void onDamage(LivingDamageEvent e) {
        if (e.getEntityLiving() != dummy || attacker == null || e.getSource().getTrueSource() != attacker) return;
        dealt += e.getAmount();
        if (landedAt < 0) landedAt = (tick - 40) % SLOT;
    }

    @SubscribeEvent
    public void onTick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        MinecraftServer server = FMLCommonHandler.instance().getMinecraftServerInstance();
        if (server == null || server.getPlayerList().getCurrentPlayerCount() == 0 && tick < 0) return;
        WorldServer level = server.getWorld(0);
        tick++;
        if (tick == 20) setup(server, level);
        int t = tick - 40;
        if (t < 0) return;
        int i = t / SLOT, k = t % SLOT;
        if (i >= cases.size()) {
            BromaxBattle.LOGGER.info("MOBTEST results:{}", log);
            tick = Integer.MIN_VALUE;
            DevWorld.quit();
            return;
        }
        Case c = cases.get(i);
        if (k == 0) prepare(level, c);
        if (k == 2) {
            attacker.attackEntityAsMob(dummy);
            swingTicks = MobAttacks.isSwinging(attacker) ? 0 : -1;
            if (c.stepAway) dummy.setPositionAndUpdate(0.5, y, 8.5);
        }
        if (swingTicks >= 0 && MobAttacks.isSwinging(attacker)) swingTicks++;
        if (k == SLOT - 1) {
            log.append(String.format(Locale.ROOT, "%n  %-28s swung=%-5s landed=%s dealt=%.2f",
                    c.name, swingTicks >= 0, landedAt < 0 ? "never" : "tick+" + (landedAt - 2), dealt));
            attacker.setDead();
            dummy.setDead();
        }
    }

    private void setup(MinecraftServer server, WorldServer level) {
        server.setDifficultyForAllWorlds(EnumDifficulty.NORMAL);
        for (int x = -12; x <= 12; x++) for (int z = -12; z <= 12; z++) {
            level.setBlockState(new BlockPos(x, y - 1, z), Blocks.STONE.getDefaultState(), 2);
            for (int h = 0; h < 4; h++) level.setBlockState(new BlockPos(x, y + h, z), Blocks.AIR.getDefaultState(), 2);
        }
        if (!server.getPlayerList().getPlayers().isEmpty()) server.getPlayerList().getPlayers().get(0).setPositionAndUpdate(0.5, y, -10.5);
        ItemStack longsword = item("bromax_melees:iron_longsword");
        if (longsword.isEmpty()) longsword = new ItemStack(Items.IRON_SWORD);
        ItemStack dagger = item("bromax_melees:iron_dagger");
        cases.add(new Case("off: zombie longsword", EntityZombie::new, longsword, false, false, false));
        cases.add(new Case("zombie longsword", EntityZombie::new, longsword, true, false, false));
        cases.add(new Case("zombie longsword, step away", EntityZombie::new, longsword, true, false, true));
        cases.add(new Case("zombie dagger", EntityZombie::new, dagger, true, false, false));
        cases.add(new Case("zombie empty hand (fists)", EntityZombie::new, ItemStack.EMPTY, true, false, false));
        cases.add(new Case("zombie holding a torch", EntityZombie::new, new ItemStack(Blocks.TORCH), true, false, false));
        cases.add(new Case("vindicator iron axe", EntityVindicator::new, new ItemStack(Items.IRON_AXE), true, false, false));
        cases.add(new Case("zombie pigman golden sword", EntityPigZombie::new, new ItemStack(Items.GOLDEN_SWORD), true, false, false));
        cases.add(new Case("skeleton bow (stay vanilla)", EntitySkeleton::new, new ItemStack(Items.BOW), true, false, false));
        cases.add(new Case("witch, any off (vanilla)", EntityWitch::new, ItemStack.EMPTY, true, false, false));
        cases.add(new Case("witch, any on", EntityWitch::new, ItemStack.EMPTY, true, true, false));
        cases.add(new Case("spider, any on (vanilla)", EntitySpider::new, ItemStack.EMPTY, true, true, false));
        cases.add(new Case("enderman, any on (vanilla)", EntityEnderman::new, ItemStack.EMPTY, true, true, false));
    }

    private void prepare(WorldServer level, Case c) {
        BromaxBattleConfig.setForTest(BromaxBattleConfig.MOB_ATTACKS, c.feature);
        BromaxBattleConfig.setForTest(BromaxBattleConfig.MOB_ATTACKS_ANY_HUMANOID, c.anyHumanoid);
        dealt = 0;
        landedAt = -1;
        swingTicks = -1;
        attacker = c.type.apply(level);
        attacker.setNoAI(true);
        attacker.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, c.held.copy());
        attacker.setLocationAndAngles(0.5, y, 0.5, 0, 0);
        level.spawnEntity(attacker);
        EntityHusk husk = new EntityHusk(level);
        husk.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(500);
        husk.setHealth(500);
        husk.setNoAI(true);
        husk.setLocationAndAngles(0.5, y, 1.6, 180, 0);
        level.spawnEntity(husk);
        dummy = husk;
    }
}
