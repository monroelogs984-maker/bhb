package com.bromax.bromaxbattle.weapon;

import net.minecraft.resources.ResourceLocation;

import java.util.Collections;
import java.util.List;

public class WeaponAttributes {
    public final WeaponCategory        category;
    public final List<AttackDefinition> attacks;
    public final ResourceLocation       idleAnimation;
    public final int                    totalWeight;
    /** The charge attack's swing, or null to use the heavy swing's animation. */
    public AttackDefinition             charge;

    public WeaponAttributes(WeaponCategory category, List<AttackDefinition> attacks,
                            ResourceLocation idleAnimation) {
        this.category      = category;
        this.attacks       = Collections.unmodifiableList(attacks);
        this.idleAnimation = idleAnimation;
        int w = 0;
        for (AttackDefinition a : attacks) w += a.weight;
        this.totalWeight = Math.max(1, w);
    }
}
