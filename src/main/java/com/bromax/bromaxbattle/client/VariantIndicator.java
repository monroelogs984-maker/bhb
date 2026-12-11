package com.bromax.bromaxbattle.client;

import com.bromax.bromaxbattle.weapon.AttackDefinition;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Tracks the most recently rolled attack variants so the cooldown bars can show their type:
 * red = heavy, blue = light, white = default. One for each hand.
 */
@SideOnly(Side.CLIENT)
public final class VariantIndicator {
    public enum Kind { DEFAULT, HEAVY, LIGHT }

    private static Kind current = Kind.DEFAULT;
    private static Kind offhand = Kind.DEFAULT;

    public static void update(AttackDefinition variant) {
        current = kindOf(variant);
    }

    /** The off-hand attack's variant, for the second cooldown bar. */
    public static void updateOffhand(AttackDefinition variant) {
        offhand = kindOf(variant);
    }

    public static Kind kindOf(AttackDefinition variant) {
        if (variant == null) return Kind.DEFAULT;
        if (variant.speedMultiplier < 0.99f) return Kind.HEAVY;
        if (variant.speedMultiplier > 1.01f) return Kind.LIGHT;
        return Kind.DEFAULT;
    }

    public static int getColor() {
        return colorOf(current);
    }

    public static int getOffhandColor() {
        return colorOf(offhand);
    }

    private static int colorOf(Kind kind) {
        switch (kind) {
            case HEAVY: return 0xFFFF4444;
            case LIGHT: return 0xFF44AAFF;
            default:    return 0xFFFFFFFF;
        }
    }

    private VariantIndicator() {}
}
