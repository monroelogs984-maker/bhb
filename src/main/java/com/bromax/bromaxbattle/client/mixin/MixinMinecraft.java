package com.bromax.bromaxbattle.client.mixin;

import com.bromax.bromaxbattle.client.HoldAttack;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hold-to-attack goes through vanilla's own click, so hits, misses and other mods behave as for a real one. */
@Mixin(Minecraft.class)
public abstract class MixinMinecraft {
    @Shadow protected int missTime;

    @Shadow private boolean startAttack() { throw new AssertionError(); }

    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void bhb_waitForSwing(org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> cir) {
        if (HoldAttack.isLocked((Minecraft) (Object) this)) cir.setReturnValue(false);
    }

    @Inject(method = "startAttack", at = @At("RETURN"))
    private void bhb_fitBar(org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> cir) {
        Minecraft mc = (Minecraft) (Object) this;
        if (mc.player != null) HoldAttack.fitCooldownBar(mc.player);
    }

    @Inject(method = "handleKeybinds", at = @At("TAIL"))
    private void bhb_holdAttack(CallbackInfo ci) {
        if (!HoldAttack.shouldSwing((Minecraft) (Object) this)) return;
        missTime = 0;
        startAttack();
    }
}
