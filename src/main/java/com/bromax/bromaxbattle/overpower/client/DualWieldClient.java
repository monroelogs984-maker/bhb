package com.bromax.bromaxbattle.overpower.client;

import com.bromax.bromaxbattle.client.PlayerAnim;
import com.bromax.bromaxbattle.client.SwingSounds;
import com.bromax.bromaxbattle.client.VariantIndicator;
import com.bromax.bromaxbattle.combat.ComboTracker;
import com.bromax.bromaxbattle.overpower.dualwield.DualWield;
import com.bromax.bromaxbattle.overpower.network.OpNetwork;
import com.bromax.bromaxbattle.weapon.AttackDefinition;
import com.bromax.bromaxbattle.weapon.WeaponAttributes;
import com.bromax.bromaxbattle.weapon.WeaponRegistry;
import com.bromax.bromaxlib.animation.AnimationController;
import com.bromax.bromaxlib.animation.AnimationDefinition;
import com.bromax.bromaxlib.animation.AnimationRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.RayTraceResult;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.util.Random;

/**
 * Right-click with a BHB weapon in the off hand attacks with it. Vanilla gets the click first for
 * anything the main hand or the looked-at block uses (bows, food, chests, villagers): this only
 * runs when the click falls through to the off hand's item.
 */
@SideOnly(Side.CLIENT)
public class DualWieldClient {
    private static long readyAt;
    private static long lastAttackTick;
    private static int lockTicks;
    private static final Random RANDOM = new Random();

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onUse(PlayerInteractEvent.RightClickItem event) {
        if (!event.getWorld().isRemote || event.getHand() != EnumHand.OFF_HAND) return;
        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayerSP player = mc.player;
        if (player == null || event.getEntityPlayer() != player || !DualWield.canDualWield(player)) return;
        event.setCanceled(true);
        event.setCancellationResult(EnumActionResult.FAIL);
        long now = mc.world.getTotalWorldTime();
        if (now < readyAt) return;

        int targetId = -1;
        RayTraceResult hit = mc.objectMouseOver;
        if (hit != null && hit.typeOfHit == RayTraceResult.Type.ENTITY && hit.entityHit != null) targetId = hit.entityHit.getEntityId();
        WeaponAttributes attrs = WeaponRegistry.INSTANCE.getAttributes(player.getHeldItemOffhand());
        int variant = attrs == null ? 0 : ComboTracker.INSTANCE.pickAttackRandom(attrs, RANDOM);
        AttackDefinition chosen = attrs == null || attrs.attacks.isEmpty() ? null : attrs.attacks.get(variant);
        lockTicks = DualWield.lockTicks(player.getHeldItemOffhand(), chosen);
        lastAttackTick = now;
        readyAt = now + lockTicks;
        if (chosen != null) VariantIndicator.updateOffhand(chosen);
        playOffhandAnimation(player, variant);
        OpNetwork.sendToServer(new OpNetwork.OffhandAttack(targetId, variant));
    }

    /** Off-hand cooldown recovery, 0..1, or -1 when no off-hand attack is recovering. */
    public static float cooldownProgress(float partialTick) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.world == null || lockTicks <= 0) return -1f;
        float p = (mc.world.getTotalWorldTime() - lastAttackTick + partialTick) / lockTicks;
        return p >= 1f ? -1f : Math.max(0f, p);
    }

    /** Other players' off-hand swings. */
    public static void remoteSwing(int entityId, int variant) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.world == null) return;
        Entity e = mc.world.getEntityByID(entityId);
        if (e instanceof EntityPlayer && e != mc.player) playOffhandAnimation((EntityPlayer) e, variant);
    }

    private static void playOffhandAnimation(EntityPlayer player, int variant) {
        WeaponAttributes attrs = WeaponRegistry.INSTANCE.getAttributes(player.getHeldItemOffhand());
        if (attrs == null || attrs.attacks.isEmpty()) return;
        AttackDefinition attack = attrs.attacks.get(variant >= 0 && variant < attrs.attacks.size() ? variant : 0);
        AnimationDefinition anim = AnimationRegistry.INSTANCE.get(attack.animation);
        // one off-hand cooldown, so the next swing never cuts this one off
        float ticks = DualWield.lockTicks(player.getHeldItemOffhand(), attack);
        if (player == Minecraft.getMinecraft().player) SwingSounds.scheduleOffhand(player, attrs.category, attack, ticks);
        if (anim != null) AnimationController.INSTANCE.playOffhand(player.getUniqueID(), anim, attack.speedMultiplier);
        if (player instanceof AbstractClientPlayer
                && PlayerAnim.tryPlayOffhand((AbstractClientPlayer) player, attack.animation, ticks)) {
            AnimationController.INSTANCE.markOffhandExternal(player.getUniqueID());
        }
    }
}
