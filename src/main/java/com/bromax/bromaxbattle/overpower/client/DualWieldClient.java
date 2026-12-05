package com.bromax.bromaxbattle.overpower.client;

import com.bromax.bromaxbattle.animation.AnimationController;
import com.bromax.bromaxbattle.animation.AnimationDefinition;
import com.bromax.bromaxbattle.animation.AnimationRegistry;
import com.bromax.bromaxbattle.client.VariantIndicator;
import com.bromax.bromaxbattle.combat.ComboTracker;
import com.bromax.bromaxbattle.weapon.AttackDefinition;
import com.bromax.bromaxbattle.weapon.WeaponAttributes;
import com.bromax.bromaxbattle.weapon.WeaponRegistry;
import com.bromax.bromaxbattle.overpower.dualwield.DualWield;
import com.bromax.bromaxbattle.overpower.network.OpNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Right-click with a BHB weapon in the off hand attacks with it. Vanilla gets the click first for
 * anything the main hand or the looked-at block uses (bows, food, chests, villagers): this only
 * runs when the click falls through to the off hand.
 */
@OnlyIn(Dist.CLIENT)
public class DualWieldClient {
    private static long readyAt;
    private static long lastAttackTick;
    private static int lockTicks;
    private static final java.util.Random RANDOM = new java.util.Random();

    @SubscribeEvent
    public void onInput(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isUseItem() || event.getHand() != InteractionHand.OFF_HAND) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || !DualWield.canDualWield(player)) return;
        event.setCanceled(true);
        event.setSwingHand(false);
        long now = mc.level.getGameTime();
        if (now < readyAt) return;

        int targetId = -1;
        HitResult hit = mc.hitResult;
        if (hit instanceof EntityHitResult ehr && hit.getType() == HitResult.Type.ENTITY) targetId = ehr.getEntity().getId();
        WeaponAttributes attrs = WeaponRegistry.INSTANCE.getAttributes(player.getOffhandItem());
        int variant = attrs == null ? 0 : ComboTracker.INSTANCE.pickAttackRandom(attrs, RANDOM);
        AttackDefinition chosen = attrs == null || attrs.attacks.isEmpty() ? null : attrs.attacks.get(variant);
        lockTicks = DualWield.lockTicks(player.getOffhandItem(), chosen);
        lastAttackTick = now;
        readyAt = now + lockTicks;
        if (chosen != null) VariantIndicator.updateOffhand(chosen);
        playOffhandAnimation(player, variant);
        PacketDistributor.sendToServer(new OpNetwork.OffhandAttack(targetId, variant));
    }

    /** Off-hand cooldown recovery, 0..1, or -1 when no off-hand attack is recovering. */
    public static float cooldownProgress(float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || lockTicks <= 0) return -1f;
        float p = (mc.level.getGameTime() - lastAttackTick + partialTick) / lockTicks;
        return p >= 1f ? -1f : Math.max(0f, p);
    }

    /** Other players' off-hand swings. */
    public static void remoteSwing(int entityId, int variant) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Entity e = mc.level.getEntity(entityId);
        if (e instanceof Player p && p != mc.player) playOffhandAnimation(p, variant);
    }

    private static void playOffhandAnimation(Player player, int variant) {
        WeaponAttributes attrs = WeaponRegistry.INSTANCE.getAttributes(player.getOffhandItem());
        if (attrs == null || attrs.attacks.isEmpty()) return;
        AttackDefinition attack = attrs.attacks.get(variant >= 0 && variant < attrs.attacks.size() ? variant : 0);
        AnimationDefinition anim = AnimationRegistry.INSTANCE.get(attack.animation);
        if (anim == null) return;
        // one off-hand cooldown, so the next swing never cuts this one off
        float ticks = DualWield.lockTicks(player.getOffhandItem(), attack);
        var client = (net.minecraft.client.player.AbstractClientPlayer) player;
        float fitted = com.bromax.bromaxbattle.client.PlayerAnim.fittedSpeed(client, attack.animation, 1f);
        float speed = attack.speedMultiplier;
        if (fitted > 0f) {
            // fittedSpeed is measured against the main hand's cooldown; rescale it to the off hand's
            speed = fitted * client.getCurrentItemAttackStrengthDelay() / Math.max(1f, ticks);
        }
        if (player == Minecraft.getInstance().player) {
            com.bromax.bromaxbattle.client.SwingSounds.scheduleOffhand(player, attrs.category, attack, ticks);
        }
        AnimationController.INSTANCE.playOffhand(player.getUUID(), anim, speed);
        com.bromax.bromaxbattle.client.PlayerAnim.tryPlayOffhand(client, attack.animation, ticks);
    }
}
