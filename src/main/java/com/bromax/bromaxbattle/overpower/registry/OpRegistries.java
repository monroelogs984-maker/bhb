package com.bromax.bromaxbattle.overpower.registry;

import com.bromax.bromaxbattle.BromaxBattle;
import com.bromax.bromaxbattle.overpower.bench.BenchBlock;
import com.bromax.bromaxbattle.overpower.bench.BenchTile;
import com.bromax.bromaxbattle.overpower.combat.OverpowerData;
import com.google.common.collect.MapMaker;
import net.minecraft.block.Block;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AbstractAttributeMap;
import net.minecraft.entity.ai.attributes.IAttribute;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.ai.attributes.RangedAttribute;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.NonNullList;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.event.entity.EntityEvent;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.GameRegistry;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.ConcurrentMap;

/** Overpower's effects, attributes, the Weaponsmith's Bench and BHB's creative tab. */
public final class OpRegistries {
    public OpRegistries() {}

    /** Multiplies the Overpower pressure this entity's hits deal. */
    public static final IAttribute OVERPOWER_POWER = attribute("overpower_power", 1.0, 0.0, 10.0);
    /** Divides the Overpower pressure this entity takes. */
    public static final IAttribute OVERPOWER_RESISTANCE = attribute("overpower_resistance", 1.0, 0.1, 10.0);
    /** Multiplies the Glare Strike window. */
    public static final IAttribute GLARE_WINDOW = attribute("glare_window", 1.0, 0.0, 10.0);
    /** Multiplies the Glare Strike thrust damage. */
    public static final IAttribute GLARE_DAMAGE = attribute("glare_damage", 1.0, 0.0, 10.0);
    private static final IAttribute[] ALL = {OVERPOWER_POWER, OVERPOWER_RESISTANCE, GLARE_WINDOW, GLARE_DAMAGE};

    public static Potion OVERPOWERED, EXPOSED, STAGGERED, GLARING, MARKED, CRACKED;
    public static BenchBlock BENCH;
    public static Item BENCH_ITEM;

    public static final CreativeTabs TAB = new CreativeTabs(BromaxBattle.MOD_ID) {
        @Override
        public ItemStack getTabIconItem() {
            return new ItemStack(Items.IRON_SWORD);
        }

        @Override
        public void displayAllRelevantItems(NonNullList<ItemStack> items) {
            items.add(new ItemStack(BENCH_ITEM));
            ItemStack guide = guideBook();
            if (!guide.isEmpty()) items.add(guide);
        }
    };

    /** Per-entity Overpower state. Never saved, so a weak identity map is enough. */
    private static final ConcurrentMap<Entity, OverpowerData> DATA = new MapMaker().weakKeys().makeMap();

    public static OverpowerData data(Entity e) {
        return DATA.computeIfAbsent(e, k -> new OverpowerData());
    }

    public static boolean hasData(Entity e) {
        return DATA.containsKey(e);
    }

    /** An entity's value of one of the Overpower attributes (1.0 if it lacks it). */
    public static double value(EntityLivingBase e, IAttribute attr) {
        IAttributeInstance inst = e.getEntityAttribute(attr);
        return inst == null ? attr.getDefaultValue() : inst.getAttributeValue();
    }

    private static IAttribute attribute(String name, double def, double min, double max) {
        return new RangedAttribute(null, BromaxBattle.MOD_ID + "." + name, def, min, max)
                .setDescription(name).setShouldWatch(true);
    }

    private static String uuid(String name) {
        return UUID.nameUUIDFromBytes((BromaxBattle.MOD_ID + ":" + name).getBytes(StandardCharsets.UTF_8)).toString();
    }

    /** Every living entity gets the four Overpower attributes. */
    @SubscribeEvent
    public void onConstruct(EntityEvent.EntityConstructing event) {
        if (!(event.getEntity() instanceof EntityLivingBase)) return;
        AbstractAttributeMap map = ((EntityLivingBase) event.getEntity()).getAttributeMap();
        for (IAttribute a : ALL) {
            if (map.getAttributeInstance(a) == null) map.registerAttribute(a);
        }
    }

    @SubscribeEvent
    public void registerPotions(RegistryEvent.Register<Potion> event) {
        OVERPOWERED = new OpEffect("overpowered", true, 0x8B1A1A)
                .registerPotionAttributeModifier(SharedMonsterAttributes.MOVEMENT_SPEED, uuid("overpowered_slow"), -0.35, 2)
                .registerPotionAttributeModifier(SharedMonsterAttributes.ATTACK_DAMAGE, uuid("overpowered_weak"), -0.15, 2);
        // Bosses resist the slowness: the disadvantage only
        EXPOSED = new OpEffect("exposed", true, 0xB03030)
                .registerPotionAttributeModifier(SharedMonsterAttributes.ATTACK_DAMAGE, uuid("exposed_weak"), -0.15, 2);
        // Can't move or deal damage
        STAGGERED = new OpEffect("staggered", true, 0xD0B060)
                .registerPotionAttributeModifier(SharedMonsterAttributes.MOVEMENT_SPEED, uuid("staggered_slow"), -0.95, 2);
        // The Glare Strike pose: takes reduced damage
        GLARING = new OpEffect("glaring", false, 0xFFC040);
        // Hunter's Mark and similar specials: takes extra damage (see Specials)
        MARKED = new OpEffect("marked", true, 0xC8402A);
        // Armour Crack and similar specials: less armour
        CRACKED = new OpEffect("cracked", true, 0x8A8A8A)
                .registerPotionAttributeModifier(SharedMonsterAttributes.ARMOR, uuid("cracked_armor"), -0.3, 2);
        event.getRegistry().registerAll(OVERPOWERED, EXPOSED, STAGGERED, GLARING, MARKED, CRACKED);
    }

    @SubscribeEvent
    public void registerBlocks(RegistryEvent.Register<Block> event) {
        BENCH = new BenchBlock();
        event.getRegistry().register(BENCH);
        GameRegistry.registerTileEntity(BenchTile.class, BENCH.getRegistryName());
    }

    @SubscribeEvent
    public void registerItems(RegistryEvent.Register<Item> event) {
        BENCH_ITEM = new ItemBlock(BENCH).setRegistryName(BENCH.getRegistryName());
        event.getRegistry().register(BENCH_ITEM);
    }

    /** The Battle Manual through Patchouli's API (by reflection: Patchouli is optional). */
    public static ItemStack guideBook() {
        if (!Loader.isModLoaded("patchouli")) return ItemStack.EMPTY;
        try {
            Class<?> api = Class.forName("vazkii.patchouli.common.item.ItemModBook");
            Object stack = api.getMethod("forBook", String.class).invoke(null, BromaxBattle.MOD_ID + ":guide");
            return stack instanceof ItemStack ? (ItemStack) stack : ItemStack.EMPTY;
        } catch (ReflectiveOperationException | RuntimeException e) {
            BromaxBattle.LOGGER.warn("[BHB] Couldn't get the Battle Manual from Patchouli: {}", e.toString());
            return ItemStack.EMPTY;
        }
    }

    /** No status icon: these show only as their effect on the bar and the body. */
    private static final class OpEffect extends Potion {
        OpEffect(String name, boolean bad, int color) {
            super(bad, color);
            setRegistryName(new ResourceLocation(BromaxBattle.MOD_ID, name));
            setPotionName("effect." + BromaxBattle.MOD_ID + "." + name);
        }

        @Override
        public boolean hasStatusIcon() {
            return false;
        }

        @Override
        public boolean shouldRender(PotionEffect effect) {
            return false;
        }

        @Override
        public boolean shouldRenderHUD(PotionEffect effect) {
            return false;
        }
    }
}
