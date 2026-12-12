package com.bromax.bromaxbattle.dev;

import com.bromax.bromaxbattle.BromaxBattle;
import com.bromax.bromaxbattle.weapon.WeaponAttributes;
import com.bromax.bromaxbattle.weapon.WeaponRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/** Dev only: -Dbhb.dumpCategories=true logs the category BHB resolves for every item once a world is up, then stops. */
public final class CategoryDump {
    public static void registerIfRequested() {
        if (!Boolean.getBoolean("bhb.dumpCategories")) return;
        NeoForge.EVENT_BUS.addListener((ServerStartedEvent e) -> {
            int n = 0;
            for (Item item : BuiltInRegistries.ITEM) {
                WeaponAttributes a = WeaponRegistry.INSTANCE.getAttributes(new ItemStack(item));
                if (a == null) continue;
                BromaxBattle.LOGGER.info("BHBCAT {} -> {} [{}]", BuiltInRegistries.ITEM.getKey(item), a.category, item.getClass().getName());
                n++;
            }
            BromaxBattle.LOGGER.info("BHBCAT done: {} weapons", n);
            e.getServer().halt(false);
        });
    }

    private CategoryDump() {}
}
