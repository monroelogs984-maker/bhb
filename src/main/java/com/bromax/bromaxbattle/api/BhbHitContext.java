package com.bromax.bromaxbattle.api;

import com.bromax.bromaxbattle.weapon.AttackDefinition;
import com.bromax.bromaxbattle.weapon.WeaponCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * The BHB hit currently being applied, available through {@link BhbApi#currentHit()} while the
 * target's hurt() runs, so damage listeners and enchantments can react to the swing that caused it.
 *
 * @param weapon   the weapon that swung (the off-hand weapon for off-hand hits)
 * @param variant  the attack variant, or null for a weapon without BHB attacks
 * @param offhand  true for a dual-wield off-hand hit
 */
public record BhbHitContext(Player attacker, ItemStack weapon, @Nullable AttackDefinition variant,
                            @Nullable WeaponCategory category, boolean offhand) {

    public enum Kind { DEFAULT, HEAVY, LIGHT }

    /** Heavy variants hit harder than default, light variants softer (see the variant formula). */
    public Kind kind() {
        if (variant == null) return Kind.DEFAULT;
        if (variant.damageMultiplier > 1.001f) return Kind.HEAVY;
        if (variant.damageMultiplier < 0.999f) return Kind.LIGHT;
        return Kind.DEFAULT;
    }
}
