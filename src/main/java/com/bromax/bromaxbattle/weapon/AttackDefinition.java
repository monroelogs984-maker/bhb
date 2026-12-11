package com.bromax.bromaxbattle.weapon;

import net.minecraft.util.ResourceLocation;

public class AttackDefinition {
    public final ResourceLocation animation;
    public final int   weight;
    public final float speedMultiplier;
    public final float damageMultiplier;
    public final int   hitDelay;
    /** Share of the swing at which the strike lands (from the playerAnimator file); 0 = use hitDelay. */
    public final float impact;

    public AttackDefinition(ResourceLocation animation,
                             int weight, float speedMultiplier, float damageMultiplier,
                             int hitDelay, float impact) {
        this.animation        = animation;
        this.weight           = Math.max(1, weight);
        this.speedMultiplier  = speedMultiplier  > 0 ? speedMultiplier  : 1.0f;
        this.damageMultiplier = damageMultiplier > 0 ? damageMultiplier : 1.0f;
        this.hitDelay         = Math.max(0, hitDelay);
        this.impact           = impact > 0f && impact < 1f ? impact : 0f;
    }
}
