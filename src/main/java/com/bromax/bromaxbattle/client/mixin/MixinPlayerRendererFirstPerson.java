package com.bromax.bromaxbattle.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.kosmx.playerAnim.api.firstPerson.FirstPersonMode;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * First person draws the same posed arms and weapon as third person, but from the eyes most of a
 * swing sits above or beside the view. Moves that model forward and down so it can be seen; the
 * motion itself is unchanged. The dispatcher pops the pose stack afterwards.
 */
@Mixin(PlayerRenderer.class)
public class MixinPlayerRendererFirstPerson {

    @Inject(method = "render(Lnet/minecraft/client/player/AbstractClientPlayer;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("HEAD"))
    private void bhb_bringIntoView(AbstractClientPlayer player, float yaw, float partialTick, PoseStack poseStack,
                                   MultiBufferSource buffer, int light, CallbackInfo ci) {
        if (!FirstPersonMode.isFirstPersonPass() || !(com.bromax.bromaxbattle.client.PlayerAnim.isActive(player)
                || com.bromax.bromaxbattle.client.PlayerAnim.isOffhandActive(player))) return;
        double forward = Double.parseDouble(System.getProperty("bhb.fp.forward", "0.45"));
        double down    = Double.parseDouble(System.getProperty("bhb.fp.down", "0.05"));
        double view = Math.toRadians(player.getViewYRot(partialTick));
        // follow the view up and down, so the swing stays framed when looking at tall or short targets
        double pitch = Math.toRadians(player.getViewXRot(partialTick));
        double ahead = forward * Math.cos(pitch) - down * Math.sin(pitch);
        double drop = forward * Math.sin(pitch) + down * Math.cos(pitch);
        poseStack.translate(-Math.sin(view) * ahead, -drop, Math.cos(view) * ahead);
    }
}
