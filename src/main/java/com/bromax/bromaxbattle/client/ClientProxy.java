package com.bromax.bromaxbattle.client;

import com.bromax.bromaxbattle.CommonProxy;
import com.bromax.bromaxbattle.weapon.WeaponAttributes;
import com.bromax.bromaxbattle.weapon.WeaponCategory;
import com.bromax.bromaxbattle.weapon.WeaponRegistry;
import com.bromax.bromaxlib.animation.AnimationController;
import com.bromax.bromaxlib.animation.AnimationDefinition;
import com.bromax.bromaxlib.animation.AnimationRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.item.ItemStack;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.util.Locale;
import java.util.UUID;

@SideOnly(Side.CLIENT)
public class ClientProxy extends CommonProxy {

    @Override
    public void preInit(FMLPreInitializationEvent event) {
        super.preInit(event);
        MinecraftForge.EVENT_BUS.register(this);   // model registration fires before init
        // before any client player exists, so every player gets the attack layers
        PlayerAnim.register();
        com.bromax.bromaxlib.playeranim.minecraftApi.HeldItemHooks.register(WeaponAim::apply);
        // the swing starts (and the server learns its variant) before the attack packet goes out
        com.bromax.bromaxlib.client.AttackHooks.BEFORE_ATTACK.add((player, target) -> {
            if (com.bromax.bromaxbattle.combat.CombatHandler.INSTANCE != null)
                com.bromax.bromaxbattle.combat.CombatHandler.INSTANCE.clientAttack(player);
        });
        HoldAttack.register();
        WeaponReachClient.register();
        GuardClient.registerKey();
        com.bromax.bromaxbattle.client.special.SpecialClient.register();
        MobAnim.register();
        MinecraftForge.EVENT_BUS.register(new MobAnim());
        MinecraftForge.EVENT_BUS.register(new PauseMenuButton());
        com.bromax.bromaxbattle.dev.DevWorld.registerClient();
        com.bromax.bromaxbattle.client.preview.MobAnimShot.register();
    }

    @net.minecraftforge.fml.common.eventhandler.SubscribeEvent
    public void onModels(net.minecraftforge.client.event.ModelRegistryEvent event) {
        net.minecraft.item.Item bench = com.bromax.bromaxbattle.overpower.registry.OpRegistries.BENCH_ITEM;
        net.minecraftforge.client.model.ModelLoader.setCustomModelResourceLocation(bench, 0,
                new net.minecraft.client.renderer.block.model.ModelResourceLocation(bench.getRegistryName(), "inventory"));
    }

    @Override
    public boolean isGuarding(net.minecraft.entity.player.EntityPlayer player) {
        return GuardClient.isGuarding(player);
    }

    @Override
    public void openBench(ItemStack stack) {
        com.bromax.bromaxbattle.overpower.client.BenchScreen.open(stack);
    }

    @Override
    public void handleClientPacket(net.minecraftforge.fml.common.network.simpleimpl.IMessage msg) {
        Minecraft.getMinecraft().addScheduledTask(() -> {
            if (msg instanceof com.bromax.bromaxbattle.overpower.network.OpNetwork.Hud) {
                com.bromax.bromaxbattle.overpower.client.OverpowerHud.receive((com.bromax.bromaxbattle.overpower.network.OpNetwork.Hud) msg);
            } else if (msg instanceof com.bromax.bromaxbattle.overpower.network.OpNetwork.Glare) {
                com.bromax.bromaxbattle.overpower.network.OpNetwork.Glare g = (com.bromax.bromaxbattle.overpower.network.OpNetwork.Glare) msg;
                com.bromax.bromaxbattle.overpower.client.GlareAnimations.play(g.entityId, g.poseTicks);
            } else if (msg instanceof com.bromax.bromaxbattle.overpower.network.OpNetwork.OffhandSwing) {
                com.bromax.bromaxbattle.overpower.network.OpNetwork.OffhandSwing g = (com.bromax.bromaxbattle.overpower.network.OpNetwork.OffhandSwing) msg;
                com.bromax.bromaxbattle.overpower.client.DualWieldClient.remoteSwing(g.entityId, g.variant);
            } else if (msg instanceof com.bromax.bromaxbattle.overpower.network.OpNetwork.GuardState) {
                com.bromax.bromaxbattle.overpower.network.OpNetwork.GuardState g = (com.bromax.bromaxbattle.overpower.network.OpNetwork.GuardState) msg;
                GuardClient.receive(g.entityId, g.up, g.cooldownTicks);
            } else if (msg instanceof com.bromax.bromaxbattle.overpower.network.OpNetwork.SpecialStart) {
                com.bromax.bromaxbattle.overpower.network.OpNetwork.SpecialStart g = (com.bromax.bromaxbattle.overpower.network.OpNetwork.SpecialStart) msg;
                com.bromax.bromaxbattle.client.special.SpecialClient.start(g.entityId, g.special);
            } else if (msg instanceof com.bromax.bromaxbattle.overpower.network.OpNetwork.SpecialState) {
                com.bromax.bromaxbattle.overpower.network.OpNetwork.SpecialState g = (com.bromax.bromaxbattle.overpower.network.OpNetwork.SpecialState) msg;
                com.bromax.bromaxbattle.client.special.SpecialClient.state(g.charging, g.cooldownLeft, g.cooldownTotal);
            } else if (msg instanceof com.bromax.bromaxbattle.overpower.network.OpNetwork.MobSwing) {
                MobAnim.receive((com.bromax.bromaxbattle.overpower.network.OpNetwork.MobSwing) msg);
            }
        });
    }

    /** Plays the attack through playerAnimator when it has a file; the old engine then only keeps lunge and movement. */
    @Override
    public void playAttack(net.minecraft.entity.player.EntityPlayer player, WeaponCategory category,
                           com.bromax.bromaxbattle.weapon.AttackDefinition attack, boolean offhand) {
        if (!(player instanceof net.minecraft.client.entity.AbstractClientPlayer)) return;
        if (player == Minecraft.getMinecraft().player) {
            SwingSounds.schedule(player, category, attack);
            HoldAttack.onSwing((EntityPlayerSP) player, attack);
        }
        net.minecraft.client.entity.AbstractClientPlayer p = (net.minecraft.client.entity.AbstractClientPlayer) player;
        float ticks = com.bromax.bromaxbattle.combat.CombatHandler.swingTicks(player, attack);
        if (offhand) {
            if (PlayerAnim.tryPlayOffhand(p, attack.animation, ticks)) AnimationController.INSTANCE.markOffhandExternal(p.getUniqueID());
        } else if (PlayerAnim.tryPlay(p, attack.animation, ticks)) {
            AnimationController.INSTANCE.markExternal(p.getUniqueID());
        }
    }

    @Override
    public void init(FMLInitializationEvent event) {
        super.init(event); // registers CombatHandler — must not be skipped
        MinecraftForge.EVENT_BUS.register(this);
        MinecraftForge.EVENT_BUS.register(new SwingSounds());
        MinecraftForge.EVENT_BUS.register(new GuardClient());
        MinecraftForge.EVENT_BUS.register(new com.bromax.bromaxbattle.overpower.client.DualWieldClient());
        MinecraftForge.EVENT_BUS.register(new com.bromax.bromaxbattle.overpower.client.OverpowerHud());
        MinecraftForge.EVENT_BUS.register(new com.bromax.bromaxbattle.overpower.client.GlareAnimations());
        MinecraftForge.EVENT_BUS.register(new com.bromax.bromaxbattle.overpower.client.OverpowerTooltip());
        net.minecraftforge.fml.client.registry.ClientRegistry.bindTileEntitySpecialRenderer(
                com.bromax.bromaxbattle.overpower.bench.BenchTile.class,
                new com.bromax.bromaxbattle.overpower.client.BenchRenderer());
        AnimationController.offArmResolver = ClientProxy::offArmMode;
        com.bromax.bromaxbattle.client.preview.AnimationPreview.register();
    }

    /**
     * Off-arm mode for BROMAX's Lib from the animation's weapon category (longest category name
     * that prefixes the id: hunters_knife_* beats a shorter match). Paired weapons and bows keep
     * their authored left arm.
     */
    private static AnimationController.OffArmMode offArmMode(AnimationDefinition def) {
        WeaponCategory cat = categoryOf(def);
        if (cat == null || cat.isRanged()) return AnimationController.OffArmMode.AUTHORED;
        switch (cat) {
            case GAUNTLETS: case CLAW: case SAI: case NUNCHAKU:
                return AnimationController.OffArmMode.AUTHORED;
            default:
                return cat.isTwoHanded() ? AnimationController.OffArmMode.TWO_HANDED
                                         : AnimationController.OffArmMode.ONE_HANDED;
        }
    }

    public static WeaponCategory categoryOf(AnimationDefinition def) {
        if (def == null || def.id == null) return null;
        String path = def.id.getResourcePath().toUpperCase(Locale.ROOT);
        WeaponCategory best = null;
        for (WeaponCategory c : WeaponCategory.values()) {
            if (path.startsWith(c.name() + "_") && (best == null || c.name().length() > best.name().length())) best = c;
        }
        return best;
    }


    /**
     * Draws a 16×2-pixel colored bar just below the crosshair to indicate the
     * next attack's variant type:  red = heavy,  blue = light,  white = default.
     * Fills as the attack cooldown recovers; only while holding a BHB weapon.
     */
    /**
     * 16x2-pixel bars just below the crosshair for the next attack's variant type: red = heavy,
     * blue = light, white = default. Each fills as its cooldown recovers and only shows while
     * recovering. The main-hand bar sits 9px below the crosshair, the off-hand bar under it.
     * Guard marks bracket the crosshair.
     */
    @SubscribeEvent
    public void onRenderOverlayPost(RenderGameOverlayEvent.Post event) {
        if (event.getType() != RenderGameOverlayEvent.ElementType.CROSSHAIRS) return;
        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayerSP player = mc.player;
        if (player == null || mc.gameSettings.hideGUI) return;

        ScaledResolution res = event.getResolution();
        int cx = res.getScaledWidth() / 2;
        int cy = res.getScaledHeight() / 2;
        float partial = event.getPartialTicks();

        if (WeaponRegistry.INSTANCE.getAttributes(player.getHeldItemMainhand()) != null) {
            float strength = player.getCooledAttackStrength(0.0f);
            if (strength > 0f && strength < 1.0f) drawBar(cx - 8, cy + 9, strength, VariantIndicator.getColor());
        }
        float off = com.bromax.bromaxbattle.overpower.client.DualWieldClient.cooldownProgress(partial);
        if (off > 0f && off < 1.0f) drawBar(cx - 8, cy + 14, off, VariantIndicator.getOffhandColor());

        GuardClient.renderMarks(cx, cy, partial);
    }

    private static void drawBar(int barX, int barY, float progress, int color) {
        int fill = (int) (progress * 16f);
        Gui.drawRect(barX, barY, barX + 16, barY + 2, 0x88000000);
        Gui.drawRect(barX, barY, barX + fill, barY + 2, color);
        // Bright leading-edge pixel
        if (fill > 0 && fill < 16) Gui.drawRect(barX + fill - 1, barY, barX + fill, barY + 2, 0xFFFFFFFF);
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.player == null || mc.world == null || mc.isGamePaused()) return;

        UUID pid = mc.player.getUniqueID();
        ItemStack held = mc.player.getHeldItemMainhand();
        WeaponAttributes attrs = WeaponRegistry.INSTANCE.getAttributes(held);

        if (attrs == null || attrs.idleAnimation == null) {
            AnimationController.INSTANCE.clearIdle(pid);
            return;
        }
        if (AnimationController.INSTANCE.isPlaying(pid)) return;

        AnimationDefinition anim = AnimationRegistry.INSTANCE.get(attrs.idleAnimation);
        if (anim == null) return;
        AnimationController.INSTANCE.playIdleIfInactive(pid, anim);
    }
}
