package com.bromax.bromaxbattle.client.mixin;

import com.bromax.bromaxbattle.client.MobAnim;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Poses mobs mid BHB swing (MobAnim). Players are left to playerAnimator. */
@Mixin(LivingEntityRenderer.class)
public abstract class MixinLivingEntityRenderer<T extends LivingEntity, M extends EntityModel<T>> {
    @Shadow protected M model;

    @Inject(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE",
                     target = "Lnet/minecraft/client/model/EntityModel;setupAnim(Lnet/minecraft/world/entity/Entity;FFFFF)V",
                     shift = At.Shift.AFTER))
    private void bhb_mobSwingPose(T entity, float yaw, float partialTick, PoseStack pose,
            MultiBufferSource buffers, int light, CallbackInfo ci) {
        MobAnim.pose(entity, model, partialTick);
    }

    @Inject(method = "setupRotations", at = @At("RETURN"))
    private void bhb_mobSwingBody(T entity, PoseStack pose, float bob, float yBodyRot, float partialTick,
            float scale, CallbackInfo ci) {
        MobAnim.body(entity, pose, partialTick);
    }
}
