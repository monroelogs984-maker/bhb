package com.bromax.bromaxbattle.overpower;

import com.bromax.bromaxbattle.api.BhbApi;
import com.bromax.bromaxbattle.overpower.combat.DamageTradeoff;
import com.bromax.bromaxbattle.overpower.combat.OverpowerManager;
import com.bromax.bromaxbattle.overpower.config.OpConfig;
import com.bromax.bromaxbattle.overpower.network.OpNetwork;
import com.bromax.bromaxbattle.overpower.profile.ProfileRegistry;
import com.bromax.bromaxbattle.overpower.registry.OpRegistries;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.loading.FMLEnvironment;

/** Overpower (pressure bar, Glare Strike), off-hand dual wielding and the Weaponsmith's Bench. */
public final class OverpowerSetup {
    private OverpowerSetup() {}

    public static void init(IEventBus modBus) {
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, OpConfig.SPEC, "bromax_battle-overpower.toml");
        OpRegistries.register(modBus);
        OpNetwork.register();
        ProfileRegistry.load();
        // Off-hand attacks are on right-click now; CombatHandler's old left-click alternation stays off
        BhbApi.setDualWieldHandledExternally(true);

        MinecraftForge.EVENT_BUS.register(new DamageTradeoff());
        MinecraftForge.EVENT_BUS.register(new com.bromax.bromaxbattle.combat.WeaponReach());
        MinecraftForge.EVENT_BUS.register(new OverpowerManager());
        MinecraftForge.EVENT_BUS.register(new com.bromax.bromaxbattle.combat.GuardHandler());
        com.bromax.bromaxbattle.overpower.debug.OpTest.register();
        if (FMLEnvironment.dist == Dist.CLIENT) {
            com.bromax.bromaxbattle.overpower.client.OpClient.register(modBus);
        }
    }
}
