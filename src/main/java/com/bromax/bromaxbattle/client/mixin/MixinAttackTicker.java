package com.bromax.bromaxbattle.client.mixin;

import com.bromax.bromaxbattle.client.AttackTicker;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(LivingEntity.class)
public abstract class MixinAttackTicker implements AttackTicker {
    @Shadow protected int attackStrengthTicker;

    @Override
    public void bhb_setAttackTicker(int ticks) {
        attackStrengthTicker = ticks;
    }
}
