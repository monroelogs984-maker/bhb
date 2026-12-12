package com.bromax.bromaxbattle.combat;

import com.bromax.bromaxbattle.weapon.AttackDefinition;
import com.bromax.bromaxbattle.weapon.WeaponAttributes;

import java.util.*;

public class ComboTracker {
    public static final ComboTracker INSTANCE = new ComboTracker();

    /**
     * Picks a variant index for the given player and weapon.
     *
     * Uses tickCount as the primary seed so server and client compute the same
     * result for the same attack — they share the same tickCount for the local
     * player and neither side has accumulated a separate counter to drift.
     */
    /**
     * Client-side pick for the local player's own attacks. The client chooses, plays the animation
     * and sends the choice to the server ahead of the attack, so the damage always matches what
     * was shown. (Seeding both sides from tickCount desynced: the two counters differ.)
     */
    public int pickAttackRandom(WeaponAttributes attrs, java.util.Random random) {
        List<AttackDefinition> attacks = attrs.attacks;
        if (attacks.size() <= 1 || attrs.totalWeight <= 0) return 0;
        if (!com.bromax.bromaxbattle.config.BromaxBattleConfig.attackVariants()) return standard(attacks);
        int roll = random.nextInt(attrs.totalWeight);
        int cumulative = 0;
        for (int i = 0; i < attacks.size(); i++) {
            cumulative += attacks.get(i).weight;
            if (roll < cumulative) return i;
        }
        return attacks.size() - 1;
    }

    public int pickAttack(UUID playerId, WeaponAttributes attrs, int currentTick) {
        List<AttackDefinition> attacks = attrs.attacks;
        if (attacks.isEmpty()) return 0;
        if (attacks.size() == 1) return 0;
        if (!com.bromax.bromaxbattle.config.BromaxBattleConfig.attackVariants()) return standard(attacks);

        long seed = (long) currentTick * 0x9e3779b97f4a7c15L ^ playerId.getMostSignificantBits();
        int roll = new Random(seed).nextInt(attrs.totalWeight);

        int cumulative = 0;
        for (int i = 0; i < attacks.size(); i++) {
            cumulative += attacks.get(i).weight;
            if (roll < cumulative) return i;
        }
        return attacks.size() - 1;
    }

    /** The weapon's standard swing: its most common attack. */
    private static int standard(List<AttackDefinition> attacks) {
        int best = 0;
        for (int i = 1; i < attacks.size(); i++) if (attacks.get(i).weight > attacks.get(best).weight) best = i;
        return best;
    }
}
