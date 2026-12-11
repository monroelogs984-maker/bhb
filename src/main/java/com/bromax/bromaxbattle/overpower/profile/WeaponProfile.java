package com.bromax.bromaxbattle.overpower.profile;

/**
 * A weapon category's place on the Overpower / Glare Strike spectrum, each -2 (low) to +2 (good).
 * Investing in the minigame costs a little raw damage; low investment gains a little.
 */
public final class WeaponProfile {
    public static final WeaponProfile NEUTRAL = new WeaponProfile(0, 0);

    private final int overpower, glare;

    public WeaponProfile(int overpower, int glare) {
        this.overpower = Math.max(-2, Math.min(2, overpower));
        this.glare     = Math.max(-2, Math.min(2, glare));
    }

    public int overpower() { return overpower; }
    public int glare()     { return glare; }

    /** Damage multiplier: 1 - perLevel x (overpower + glare). */
    public float damageMultiplier(float perLevel) {
        return 1f - perLevel * (overpower + glare);
    }
}
