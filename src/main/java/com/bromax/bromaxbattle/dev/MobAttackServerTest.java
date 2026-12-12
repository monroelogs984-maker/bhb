package com.bromax.bromaxbattle.dev;

import com.bromax.bromaxbattle.BromaxBattle;
import com.bromax.bromaxbattle.config.BromaxBattleConfig;
import com.bromax.bromaxbattle.mobs.MobAttacks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingDamageEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Dev: {@code ./gradlew runServer -PbhbMobServerTest}. Has mobs attack a dummy through
 * Mob.doHurtTarget (what their AI calls) and logs when the damage lands; MOBTEST lines, then stops.
 */
public final class MobAttackServerTest {
    private record Case(String name, EntityType<? extends Mob> type, ItemStack held, boolean feature,
                        boolean anyHumanoid, boolean stepAway) {}

    private static final int SLOT = 60;
    private final List<Case> cases = new ArrayList<>();
    private final StringBuilder log = new StringBuilder();
    private int tick, y = 100;
    private Mob attacker;
    private LivingEntity dummy;
    private float dealt;
    private int landedAt = -1, swingTicks = -1;

    public static void register() {
        if (Boolean.getBoolean("bhb.mobservertest")) MinecraftForge.EVENT_BUS.register(new MobAttackServerTest());
    }

    private static ItemStack item(String id) {
        return new ItemStack(BuiltInRegistries.ITEM.get(new ResourceLocation(id)));
    }

    @net.minecraftforge.eventbus.api.SubscribeEvent
    public void onDamage(LivingDamageEvent e) {
        if (e.getEntity() != dummy || attacker == null || e.getSource().getEntity() != attacker) return;
        dealt += e.getAmount();
        if (landedAt < 0) landedAt = (tick - 40) % SLOT;
    }

    @net.minecraftforge.eventbus.api.SubscribeEvent
    public void onTick(net.minecraftforge.event.TickEvent.ServerTickEvent e) {
        if (e.phase != net.minecraftforge.event.TickEvent.Phase.END) return;
        ServerLevel level = e.getServer().overworld();
        tick++;
        if (tick == 20) setup(level);
        int t = tick - 40;
        if (t < 0) return;
        int i = t / SLOT, k = t % SLOT;
        if (i >= cases.size()) {
            BromaxBattle.LOGGER.info("MOBTEST results:{}", log);
            e.getServer().halt(false);
            tick = Integer.MIN_VALUE;
            return;
        }
        Case c = cases.get(i);
        if (k == 0) prepare(level, c);
        if (k == 2) {
            attacker.doHurtTarget(dummy);
            swingTicks = MobAttacks.isSwinging(attacker) ? 0 : -1;
            if (c.stepAway) dummy.teleportTo(0.5, y, 8.5);
        }
        if (swingTicks >= 0 && MobAttacks.isSwinging(attacker)) swingTicks++;
        if (k == SLOT - 1) {
            log.append(String.format(Locale.ROOT, "%n  %-28s swung=%-5s landed=%s dealt=%.2f",
                    c.name, swingTicks >= 0, landedAt < 0 ? "never" : "tick+" + (landedAt - 2), dealt));
            attacker.discard();
            dummy.discard();
        }
    }

    private void setup(ServerLevel level) {
        level.getServer().setDifficulty(Difficulty.NORMAL, true);
        for (int cx = -1; cx <= 1; cx++) for (int cz = -1; cz <= 1; cz++) level.setChunkForced(cx, cz, true);
        for (int x = -12; x <= 12; x++) for (int z = -12; z <= 12; z++) {
            level.setBlock(new BlockPos(x, y - 1, z), Blocks.STONE.defaultBlockState(), 2);
            for (int h = 0; h < 4; h++) level.setBlock(new BlockPos(x, y + h, z), Blocks.AIR.defaultBlockState(), 2);
        }
        ItemStack longsword = item("bromax_melees:iron_longsword");
        if (longsword.isEmpty()) longsword = new ItemStack(Items.IRON_SWORD);
        ItemStack dagger = item("bromax_melees:iron_dagger");
        cases.add(new Case("off: zombie longsword", EntityType.ZOMBIE, longsword, false, false, false));
        cases.add(new Case("zombie longsword", EntityType.ZOMBIE, longsword, true, false, false));
        cases.add(new Case("zombie longsword, step away", EntityType.ZOMBIE, longsword, true, false, true));
        cases.add(new Case("zombie dagger", EntityType.ZOMBIE, dagger, true, false, false));
        cases.add(new Case("zombie empty hand (fists)", EntityType.ZOMBIE, ItemStack.EMPTY, true, false, false));
        cases.add(new Case("zombie holding a torch", EntityType.ZOMBIE, new ItemStack(Items.TORCH), true, false, false));
        cases.add(new Case("vindicator iron axe", EntityType.VINDICATOR, new ItemStack(Items.IRON_AXE), true, false, false));
        cases.add(new Case("piglin golden sword", EntityType.PIGLIN, new ItemStack(Items.GOLDEN_SWORD), true, false, false));
        cases.add(new Case("skeleton bow (stay vanilla)", EntityType.SKELETON, new ItemStack(Items.BOW), true, false, false));
        cases.add(new Case("witch, any off (vanilla)", EntityType.WITCH, ItemStack.EMPTY, true, false, false));
        cases.add(new Case("witch, any on", EntityType.WITCH, ItemStack.EMPTY, true, true, false));
        cases.add(new Case("spider, any on (vanilla)", EntityType.SPIDER, ItemStack.EMPTY, true, true, false));
        cases.add(new Case("enderman, any on (vanilla)", EntityType.ENDERMAN, ItemStack.EMPTY, true, true, false));
    }

    private void prepare(ServerLevel level, Case c) {
        BromaxBattleConfig.MOB_ATTACKS.set(c.feature);
        BromaxBattleConfig.MOB_ATTACKS_ANY_HUMANOID.set(c.anyHumanoid);
        dealt = 0;
        landedAt = -1;
        swingTicks = -1;
        attacker = c.type.create(level);
        attacker.setNoAi(true);
        attacker.setItemSlot(EquipmentSlot.MAINHAND, c.held.copy());
        if (attacker.getAttribute(Attributes.ATTACK_DAMAGE) == null) {
            BromaxBattle.LOGGER.warn("MOBTEST {} has no attack damage", c.name);
        }
        attacker.moveTo(0.5, y, 0.5, 0, 0);
        level.addFreshEntity(attacker);
        var husk = EntityType.HUSK.create(level);
        husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);
        husk.setHealth(500);
        husk.setNoAi(true);
        husk.moveTo(0.5, y, 1.6, 180, 0);
        level.addFreshEntity(husk);
        dummy = husk;
    }
}
