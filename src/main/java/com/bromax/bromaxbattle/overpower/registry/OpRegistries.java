package com.bromax.bromaxbattle.overpower.registry;

import com.bromax.bromaxbattle.BromaxBattle;
import com.bromax.bromaxbattle.overpower.combat.OverpowerData;
import com.google.common.collect.MapMaker;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.event.entity.EntityAttributeModificationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.List;
import java.util.concurrent.ConcurrentMap;

public final class OpRegistries {
    private OpRegistries() {}

    public static final DeferredRegister<Attribute> ATTRIBUTES = DeferredRegister.create(ForgeRegistries.ATTRIBUTES, BromaxBattle.MOD_ID);
    public static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(ForgeRegistries.MOB_EFFECTS, BromaxBattle.MOD_ID);
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, BromaxBattle.MOD_ID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, BromaxBattle.MOD_ID);
    public static final DeferredRegister<net.minecraft.world.level.block.entity.BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, BromaxBattle.MOD_ID);
    public static final DeferredRegister<net.minecraft.world.item.CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, BromaxBattle.MOD_ID);

    /** Multiplies the Overpower pressure this entity's hits deal. */
    public static final RegistryObject<Attribute> OVERPOWER_POWER = attribute("overpower_power", 1.0, 0.0, 10.0);
    /** Divides the Overpower pressure this entity takes. */
    public static final RegistryObject<Attribute> OVERPOWER_RESISTANCE = attribute("overpower_resistance", 1.0, 0.1, 10.0);
    /** Multiplies the Glare Strike window. */
    public static final RegistryObject<Attribute> GLARE_WINDOW = attribute("glare_window", 1.0, 0.0, 10.0);
    /** Multiplies the Glare Strike thrust damage. */
    public static final RegistryObject<Attribute> GLARE_DAMAGE = attribute("glare_damage", 1.0, 0.0, 10.0);

    public static final RegistryObject<MobEffect> OVERPOWERED = EFFECTS.register("overpowered", () ->
            new OpEffect(MobEffectCategory.HARMFUL, 0x8B1A1A)
                    .addAttributeModifier(Attributes.MOVEMENT_SPEED, uuid("overpowered_slow"), -0.35, AttributeModifier.Operation.MULTIPLY_TOTAL)
                    .addAttributeModifier(Attributes.ATTACK_DAMAGE, uuid("overpowered_weak"), -0.15, AttributeModifier.Operation.MULTIPLY_TOTAL));
    /** Bosses resist the slowness: the disadvantage only. */
    public static final RegistryObject<MobEffect> EXPOSED = EFFECTS.register("exposed", () ->
            new OpEffect(MobEffectCategory.HARMFUL, 0xB03030)
                    .addAttributeModifier(Attributes.ATTACK_DAMAGE, uuid("exposed_weak"), -0.15, AttributeModifier.Operation.MULTIPLY_TOTAL));
    /** Can't move or deal damage. */
    public static final RegistryObject<MobEffect> STAGGERED = EFFECTS.register("staggered", () ->
            new OpEffect(MobEffectCategory.HARMFUL, 0xD0B060)
                    .addAttributeModifier(Attributes.MOVEMENT_SPEED, uuid("staggered_slow"), -0.95, AttributeModifier.Operation.MULTIPLY_TOTAL));
    /** Hunter's Mark and similar specials: takes extra damage (see Specials). */
    public static final RegistryObject<MobEffect> MARKED = EFFECTS.register("marked", () ->
            new OpEffect(MobEffectCategory.HARMFUL, 0xC8402A));
    /** Armour Crack and similar specials: less armour. */
    public static final RegistryObject<MobEffect> CRACKED = EFFECTS.register("cracked", () ->
            new OpEffect(MobEffectCategory.HARMFUL, 0x8A8A8A)
                    .addAttributeModifier(Attributes.ARMOR, uuid("cracked_armor"), -0.3, AttributeModifier.Operation.MULTIPLY_TOTAL));
    /** The Glare Strike pose: takes reduced damage. */
    public static final RegistryObject<MobEffect> GLARING = EFFECTS.register("glaring", () ->
            new OpEffect(MobEffectCategory.BENEFICIAL, 0xFFC040));

    public static final RegistryObject<com.bromax.bromaxbattle.overpower.bench.BenchBlock> BENCH =
            BLOCKS.register("weaponsmith_bench", () -> new com.bromax.bromaxbattle.overpower.bench.BenchBlock(
                    net.minecraft.world.level.block.state.BlockBehaviour.Properties.of()
                            .mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                            .strength(2.5f).sound(net.minecraft.world.level.block.SoundType.WOOD).noOcclusion()));
    public static final RegistryObject<Item> BENCH_ITEM =
            ITEMS.register("weaponsmith_bench", () -> new BlockItem(BENCH.get(), new Item.Properties()));
    public static final RegistryObject<net.minecraft.world.level.block.entity.BlockEntityType<com.bromax.bromaxbattle.overpower.bench.BenchBlockEntity>> BENCH_BE =
            BLOCK_ENTITIES.register("weaponsmith_bench", () -> net.minecraft.world.level.block.entity.BlockEntityType.Builder
                    .of(com.bromax.bromaxbattle.overpower.bench.BenchBlockEntity::new, BENCH.get()).build(null));

    /** Per-entity Overpower state. Never saved, so a weak identity map does what the 1.21 attachment did. */
    private static final ConcurrentMap<Entity, OverpowerData> DATA = new MapMaker().weakKeys().makeMap();

    public static OverpowerData data(Entity e) {
        return DATA.computeIfAbsent(e, k -> new OverpowerData());
    }

    public static boolean hasData(Entity e) {
        return DATA.containsKey(e);
    }

    private static RegistryObject<Attribute> attribute(String name, double def, double min, double max) {
        return ATTRIBUTES.register(name, () -> new RangedAttribute(
                "attribute.name." + BromaxBattle.MOD_ID + "." + name, def, min, max).setSyncable(true));
    }

    private static ResourceLocation id(String path) {
        return new ResourceLocation(BromaxBattle.MOD_ID, path);
    }

    private static String uuid(String name) {
        return java.util.UUID.nameUUIDFromBytes((BromaxBattle.MOD_ID + ":" + name).getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();
    }

    public static void register(IEventBus modBus) {
        ATTRIBUTES.register(modBus);
        EFFECTS.register(modBus);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        TABS.register(modBus);
        modBus.addListener(OpRegistries::addAttributes);
        modBus.addListener((net.minecraftforge.event.BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == net.minecraft.world.item.CreativeModeTabs.FUNCTIONAL_BLOCKS) e.accept(BENCH_ITEM);
        });
    }

    /** BHB's own tab: the Weaponsmith's Bench, and the Battle Manual when Patchouli is installed. */
    public static final RegistryObject<net.minecraft.world.item.CreativeModeTab> TAB =
            TABS.register("main", () -> net.minecraft.world.item.CreativeModeTab.builder()
                    .title(net.minecraft.network.chat.Component.translatable("itemGroup.bromax_battle"))
                    .icon(() -> new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_SWORD))
                    .displayItems((params, out) -> {
                        out.accept(BENCH_ITEM.get());
                        net.minecraft.world.item.ItemStack guide = guideBook();
                        if (!guide.isEmpty()) out.accept(guide);
                    })
                    .build());

    /** The Battle Manual through Patchouli's API (by reflection: Patchouli is optional). */
    public static net.minecraft.world.item.ItemStack guideBook() {
        if (!net.minecraftforge.fml.ModList.get().isLoaded("patchouli")) return net.minecraft.world.item.ItemStack.EMPTY;
        try {
            Class<?> api = Class.forName("vazkii.patchouli.api.PatchouliAPI");
            Object inst = api.getMethod("get").invoke(null);
            Object stack = inst.getClass().getMethod("getBookStack", ResourceLocation.class)
                    .invoke(inst, id("guide"));
            return stack instanceof net.minecraft.world.item.ItemStack s ? s : net.minecraft.world.item.ItemStack.EMPTY;
        } catch (ReflectiveOperationException | RuntimeException e) {
            BromaxBattle.LOGGER.warn("[BHB] Couldn't get the Battle Manual from Patchouli: {}", e.toString());
            return net.minecraft.world.item.ItemStack.EMPTY;
        }
    }

    /** Every living entity gets the four Overpower attributes. */
    private static void addAttributes(EntityAttributeModificationEvent event) {
        List<RegistryObject<Attribute>> all = List.of(OVERPOWER_POWER, OVERPOWER_RESISTANCE, GLARE_WINDOW, GLARE_DAMAGE);
        for (EntityType<? extends net.minecraft.world.entity.LivingEntity> type : event.getTypes()) {
            for (RegistryObject<Attribute> attr : all) {
                if (!event.has(type, attr.get())) event.add(type, attr.get());
            }
        }
    }

    private static final class OpEffect extends MobEffect {
        OpEffect(MobEffectCategory category, int color) {
            super(category, color);
        }
    }
}
