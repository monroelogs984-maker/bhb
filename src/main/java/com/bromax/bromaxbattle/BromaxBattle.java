package com.bromax.bromaxbattle;

import com.bromax.bromaxbattle.config.BromaxBattleConfig;
import com.bromax.bromaxbattle.weapon.WeaponRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.SidedProxy;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerStartingEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.File;

@Mod(modid = BromaxBattle.MOD_ID, name = BromaxBattle.MOD_NAME, version = BromaxBattle.VERSION,
        dependencies = "required-after:bromaxlib@[3.0.0,)",
        guiFactory = "com.bromax.bromaxbattle.client.BhbGuiFactory")
public class BromaxBattle {
    public static final String MOD_ID = "bromax_battle";
    public static final String MOD_NAME = "BROMAX's Haphazard Battle";
    public static final String VERSION = "1.5.0";
    public static final Logger LOGGER = LogManager.getLogger(MOD_NAME);

    @SidedProxy(
        clientSide = "com.bromax.bromaxbattle.client.ClientProxy",
        serverSide = "com.bromax.bromaxbattle.CommonProxy"
    )
    public static CommonProxy proxy;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        BromaxBattleConfig.load(new File(event.getModConfigurationDirectory(), "bromax_battle.cfg"));
        proxy.preInit(event);
    }

    /** Dev: -Dbhb.dumpCategories=true logs the category BHB resolves for every item (after all mods registered). */
    @Mod.EventHandler
    public void dumpCategories(net.minecraftforge.fml.common.event.FMLLoadCompleteEvent event) {
        if (!Boolean.getBoolean("bhb.dumpCategories")) return;
        for (net.minecraft.item.Item item : net.minecraftforge.fml.common.registry.ForgeRegistries.ITEMS) {
            com.bromax.bromaxbattle.weapon.WeaponAttributes a = com.bromax.bromaxbattle.weapon.WeaponRegistry.INSTANCE.getAttributes(new net.minecraft.item.ItemStack(item));
            if (a != null) LOGGER.info("BHBCAT {} -> {}", item.getRegistryName(), a.category);
        }
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        WeaponRegistry.INSTANCE.init();
        proxy.init(event);
    }

    @Mod.EventHandler
    public void serverStarting(FMLServerStartingEvent event) {
        com.bromax.bromaxbattle.combat.DamageProbe.registerCommand(event);
    }
}
