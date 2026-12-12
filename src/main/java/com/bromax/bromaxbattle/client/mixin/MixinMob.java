package com.bromax.bromaxbattle.client.mixin;

import com.bromax.bromaxbattle.mobs.MobAttacks;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Common (both sides), despite the package: every mob melee attack (goals, brains, modded AI)
 * goes through Mob.doHurtTarget, so this is where a BHB swing replaces the instant hit.
 */
@Mixin(Mob.class)
public class MixinMob {
    @Inject(method = "doHurtTarget", at = @At("HEAD"), cancellable = true)
    private void bhb_weaponMoves(Entity target, CallbackInfoReturnable<Boolean> cir) {
        if (MobAttacks.intercept((Mob) (Object) this, target)) cir.setReturnValue(false);
    }
}
