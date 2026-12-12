package com.bromax.bromaxbattle.dev;

import com.bromax.bromaxbattle.BromaxBattle;
import com.bromax.bromaxbattle.weapon.WeaponAttributes;
import com.bromax.bromaxbattle.weapon.WeaponRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.server.ServerStartedEvent;

/** Dev only: -Dbhb.dumpCategories=true logs the category BHB resolves for every item once a world is up, then stops. */
public final class CategoryDump {
    public static void registerIfRequested() {
        if (!Boolean.getBoolean("bhb.dumpCategories")) return;
        MinecraftForge.EVENT_BUS.addListener((ServerStartedEvent e) -> {
            int n = 0;
            for (Item item : BuiltInRegistries.ITEM) {
                WeaponAttributes a = WeaponRegistry.INSTANCE.getAttributes(new ItemStack(item));
                if (a == null) continue;
                BromaxBattle.LOGGER.info("BHBCAT {} -> {} [{}]", BuiltInRegistries.ITEM.getKey(item), a.category, item.getClass().getName());
                n++;
            }
            BromaxBattle.LOGGER.info("BHBCAT done: {} weapons", n);
            if (Boolean.getBoolean("bhb.dumpSignals")) dumpSignals(e.getServer());
            e.getServer().halt(false);
        });
    }

    /** One JSON line per item with any weapon signal, for tuning the classifier offline. */
    private static void dumpSignals(net.minecraft.server.MinecraftServer server) {
        java.nio.file.Path out = server.getServerDirectory().toPath().resolve("bhb_signals.jsonl");
        try (java.io.BufferedWriter w = java.nio.file.Files.newBufferedWriter(out)) {
            for (Item item : BuiltInRegistries.ITEM) {
                ItemStack st = new ItemStack(item);
                double[] dmg = {0}, spd = {0}, reach = {0};
                st.getAttributeModifiers(net.minecraft.world.entity.EquipmentSlot.MAINHAND).forEach((attr, mod) -> {
                    if (attr.equals(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE)) dmg[0] += mod.getAmount();
                    if (attr.equals(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED)) spd[0] += mod.getAmount();
                    if (attr.equals(net.minecraftforge.common.ForgeMod.ENTITY_REACH.get())) reach[0] += mod.getAmount();
                });
                boolean sword = item instanceof net.minecraft.world.item.SwordItem, axe = item instanceof net.minecraft.world.item.AxeItem,
                        bow = item instanceof net.minecraft.world.item.BowItem, xbow = item instanceof net.minecraft.world.item.CrossbowItem,
                        trident = item instanceof net.minecraft.world.item.TridentItem, digger = item instanceof net.minecraft.world.item.DiggerItem;
                boolean tSword = st.is(net.minecraft.tags.ItemTags.SWORDS), tAxe = st.is(net.minecraft.tags.ItemTags.AXES),
                        tBow = st.is(net.minecraftforge.common.Tags.Items.TOOLS_BOWS), tXbow = st.is(net.minecraftforge.common.Tags.Items.TOOLS_CROSSBOWS),
                        tSpear = st.is(net.minecraftforge.common.Tags.Items.TOOLS_TRIDENTS);
                if (dmg[0] <= 0 && !(sword || axe || bow || xbow || trident || tSword || tAxe || tBow || tXbow || tSpear)) continue;
                WeaponAttributes a = WeaponRegistry.INSTANCE.getAttributes(st);
                com.google.gson.JsonObject j = new com.google.gson.JsonObject();
                j.addProperty("id", BuiltInRegistries.ITEM.getKey(item).toString());
                j.addProperty("name", st.getHoverName().getString());
                j.addProperty("cls", item.getClass().getName());
                j.addProperty("dmg", dmg[0]); j.addProperty("spd", spd[0]); j.addProperty("reach", reach[0]);
                j.addProperty("sword", sword); j.addProperty("axe", axe); j.addProperty("bow", bow); j.addProperty("xbow", xbow);
                j.addProperty("trident", trident); j.addProperty("digger", digger);
                j.addProperty("tSword", tSword); j.addProperty("tAxe", tAxe); j.addProperty("tBow", tBow); j.addProperty("tXbow", tXbow); j.addProperty("tSpear", tSpear);
                j.addProperty("cat", a == null ? "" : a.category.name());
                w.write(j.toString()); w.newLine();
            }
        } catch (java.io.IOException ex) {
            BromaxBattle.LOGGER.error("Signal dump failed", ex);
        }
    }

    private CategoryDump() {}
}
