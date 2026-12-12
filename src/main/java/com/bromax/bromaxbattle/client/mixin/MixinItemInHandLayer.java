package com.bromax.bromaxbattle.client.mixin;

import com.bromax.bromaxbattle.animation.AnimationController;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.UUID;

/**
 * Injects grip + WEAPON_HAND bone rotation into ItemInHandLayer.renderArmWithItem.
 *
 * Injection point is right before the ItemInHandRenderer.renderItem call, AFTER
 * vanilla's translate-to-hand and base rotations — so the PoseStack origin sits
 * at the item itself and rotations pivot there instead of at the model root
 * (a HEAD injection made large rotations swing the item out of the hand).
 * A small pivot shift toward the grip end keeps long weapons anchored in the
 * fist while they turn. The caller pops its own push after renderItem, so the
 * PoseStack stays balanced.
 */
// priority above playerAnimator's, so its item rotation is already on the pose when the weapon is aimed
@Mixin(value = ItemInHandLayer.class, priority = 2000)
public class MixinItemInHandLayer {

    // Item-frame offset from the render origin toward the grip end of the blade
    private static final float GRIP_PIVOT = 0.18f;

    @org.spongepowered.asm.mixin.Unique
    private final org.joml.Matrix4f bhb_modelPose = new org.joml.Matrix4f();

    @Inject(method = "renderArmWithItem", at = @At("HEAD"))
    private void bhb_rememberModelPose(LivingEntity entity, ItemStack stack, ItemDisplayContext context,
            HumanoidArm arm, PoseStack poseStack, MultiBufferSource buffer, int light, CallbackInfo ci) {
        bhb_modelPose.set(poseStack.last().pose());
    }

    /** Mobs mid BHB swing: the file's weapon angle, at the hand, before vanilla's item rotations. */
    @Inject(method = "renderArmWithItem",
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;mulPose(Lorg/joml/Quaternionf;)V", ordinal = 0))
    private void bhb_mobSwingItem(LivingEntity entity, ItemStack stack, ItemDisplayContext context,
            HumanoidArm arm, PoseStack poseStack, MultiBufferSource buffer, int light, CallbackInfo ci) {
        com.bromax.bromaxbattle.client.MobAnim.item(entity, arm, poseStack);
    }

    @Inject(method = "renderArmWithItem",
            at = @At(value = "INVOKE",
                     target = "Lnet/minecraft/client/renderer/ItemInHandRenderer;renderItem(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;ZLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V"))
    private void bhb_applyWeaponHandRotation(
            LivingEntity livingEntity,
            ItemStack stack,
            ItemDisplayContext displayContext,
            HumanoidArm arm,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int combinedLight,
            CallbackInfo ci) {

        if (!(livingEntity instanceof AbstractClientPlayer player)) return;
        UUID id = player.getUUID();
        boolean mainhand = (arm == player.getMainArm());

        boolean external = mainhand ? AnimationController.INSTANCE.isExternal(id)
                : AnimationController.INSTANCE.isOffhandExternal(id);
        boolean playing = mainhand ? com.bromax.bromaxbattle.client.PlayerAnim.isActive(player)
                : com.bromax.bromaxbattle.client.PlayerAnim.isOffhandActive(player);
        if (external && !playing) return;

        // BHB's grip, unless the playerAnimator file angles the weapon itself
        var current = AnimationController.INSTANCE.currentAnimation(id, !mainhand);
        boolean fileAnglesItem = playing && current != null
                && com.bromax.bromaxbattle.client.PlayerAnim.posesItem(current);
        if (!fileAnglesItem) {
            org.joml.Quaternionf grip = AnimationController.INSTANCE.getGripRotation(id, mainhand);
            float[] angles = AnimationController.INSTANCE.getWeaponAngles(
                    id, mainhand, AnimationController.INSTANCE.getPartialTick(id));
            if (grip != null || angles != null) {
                // Pivot at the grip end of the blade so the weapon turns in the fist
                poseStack.translate(-GRIP_PIVOT, -GRIP_PIVOT, 0f);
                if (grip != null) poseStack.mulPose(grip);
                if (angles != null) {
                    if (Math.abs(angles[0]) > 0.001f) poseStack.mulPose(Axis.XP.rotation(angles[0]));
                    if (Math.abs(angles[1]) > 0.001f) poseStack.mulPose(Axis.YP.rotation(angles[1]));
                    if (Math.abs(angles[2]) > 0.001f) poseStack.mulPose(Axis.ZP.rotation(angles[2]));
                }
                poseStack.translate(GRIP_PIVOT, GRIP_PIVOT, 0f);
            }
        }

        if (playing) {
            org.joml.Quaternionf aim = com.bromax.bromaxbattle.client.WeaponAim.correction(
                    id, !mainhand, bhb_modelPose, poseStack.last().pose());
            if (aim != null) poseStack.mulPose(aim);
        }
    }
}
