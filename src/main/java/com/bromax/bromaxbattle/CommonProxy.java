package com.bromax.bromaxbattle;

import com.bromax.bromaxbattle.api.BhbApi;
import com.bromax.bromaxbattle.combat.CombatHandler;
import com.bromax.bromaxbattle.combat.GuardHandler;
import com.bromax.bromaxbattle.overpower.combat.DamageTradeoff;
import com.bromax.bromaxbattle.overpower.combat.OverpowerManager;
import com.bromax.bromaxbattle.overpower.config.OpConfig;
import com.bromax.bromaxbattle.overpower.dualwield.DualWield;
import com.bromax.bromaxbattle.overpower.network.OpNetwork;
import com.bromax.bromaxbattle.overpower.profile.ProfileRegistry;
import com.bromax.bromaxbattle.overpower.registry.OpRegistries;
import com.bromax.bromaxbattle.weapon.AttackDefinition;
import com.bromax.bromaxbattle.weapon.WeaponCategory;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;

import java.io.File;

public class CommonProxy {
    public void preInit(FMLPreInitializationEvent event) {
        OpConfig.load(new File(event.getModConfigurationDirectory(), "bromax_battle-overpower.cfg"));
        MinecraftForge.EVENT_BUS.register(new OpRegistries());
        MinecraftForge.EVENT_BUS.register(new com.bromax.bromaxbattle.combat.BhbSounds());
        OpNetwork.register();
        // Off-hand attacks are on right-click; CombatHandler's old left-click alternation stays off
        BhbApi.setDualWieldHandledExternally(true);
    }

    /** Client only: hands an attack to the playerAnimator port, schedules its sound and hold-to-attack timing. */
    public void playAttack(EntityPlayer player, WeaponCategory category, AttackDefinition attack, boolean offhand) {}

    /** Client only: whether a player's guard is up. */
    public boolean isGuarding(EntityPlayer player) { return false; }

    /** Client only: the Weaponsmith's Bench examine screen. */
    public void openBench(ItemStack stack) {}

    /** Client only: a packet from the server. */
    public void handleClientPacket(IMessage message) {}

    public void init(FMLInitializationEvent event) {
        CombatHandler handler = new CombatHandler();
        CombatHandler.INSTANCE = handler;
        MinecraftForge.EVENT_BUS.register(handler);
        com.bromax.bromaxbattle.combat.DamageProbe.register();
        ProfileRegistry.load();
        MinecraftForge.EVENT_BUS.register(new DamageTradeoff());
        MinecraftForge.EVENT_BUS.register(new OverpowerManager());
        MinecraftForge.EVENT_BUS.register(new GuardHandler());
        com.bromax.bromaxbattle.special.Specials.register();
        com.bromax.bromaxbattle.mobs.MobAttacks.register();
        com.bromax.bromaxbattle.dev.SpecialServerTest.register();
        com.bromax.bromaxbattle.dev.MobAttackServerTest.register();
        MinecraftForge.EVENT_BUS.register(this);
    }

    /** The off hand's right click is an attack, not a use (the client sends its own packet for it). */
    @SubscribeEvent
    public void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (event.getHand() != EnumHand.OFF_HAND || !DualWield.canDualWield(event.getEntityPlayer())) return;
        event.setCanceled(true);
        event.setCancellationResult(EnumActionResult.FAIL);
    }
}
