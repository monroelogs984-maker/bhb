package com.bromax.bromaxbattle.api;

import com.bromax.bromaxbattle.weapon.AttackDefinition;
import com.bromax.bromaxbattle.weapon.WeaponCategory;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;

import javax.annotation.Nullable;

/**
 * The BHB hit currently being applied, available through {@link BhbApi#currentHit()} while the
 * target's damage call runs, so damage listeners and enchantments can react to the swing that caused it.
 */
public final class BhbHitContext {
    public enum Kind { DEFAULT, HEAVY, LIGHT }

    public final EntityPlayer attacker;
    /** The weapon that swung (the off-hand weapon for off-hand hits). */
    public final ItemStack weapon;
    @Nullable public final AttackDefinition variant;
    @Nullable public final WeaponCategory category;
    public final boolean offhand;

    public BhbHitContext(EntityPlayer attacker, ItemStack weapon, @Nullable AttackDefinition variant,
                         @Nullable WeaponCategory category, boolean offhand) {
        this.attacker = attacker;
        this.weapon = weapon;
        this.variant = variant;
        this.category = category;
        this.offhand = offhand;
    }

    /** Heavy variants hit harder than default, light variants softer. */
    public Kind kind() {
        if (variant == null) return Kind.DEFAULT;
        if (variant.damageMultiplier > 1.001f) return Kind.HEAVY;
        if (variant.damageMultiplier < 0.999f) return Kind.LIGHT;
        return Kind.DEFAULT;
    }
}
