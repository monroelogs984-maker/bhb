package com.bromax.bromaxbattle.overpower.client;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.common.MinecraftForge;

@OnlyIn(Dist.CLIENT)
public final class OpClient {
    private OpClient() {}

    public static void register(IEventBus modBus) {
        modBus.addListener((FMLClientSetupEvent e) -> e.enqueueWork(GlareAnimations::load));
        modBus.addListener((net.minecraftforge.client.event.EntityRenderersEvent.RegisterRenderers e) ->
                e.registerBlockEntityRenderer(com.bromax.bromaxbattle.overpower.registry.OpRegistries.BENCH_BE.get(), BenchRenderer::new));
        MinecraftForge.EVENT_BUS.register(new OverpowerTooltip());
        MinecraftForge.EVENT_BUS.register(new OverpowerHud());
        MinecraftForge.EVENT_BUS.register(new GlareAnimations());
        MinecraftForge.EVENT_BUS.register(new DualWieldClient());
    }
}
