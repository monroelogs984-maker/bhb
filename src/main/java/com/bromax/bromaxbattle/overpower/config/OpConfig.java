package com.bromax.bromaxbattle.overpower.config;

import net.minecraftforge.common.config.Configuration;

import java.io.File;

/** Tuning for the Overpower system (config/bromax_battle-overpower.cfg). */
public final class OpConfig {
    private OpConfig() {}

    // Building pressure
    public static float PLAYER_HIT_PRESSURE = 14f, HEAVY_MULT = 1.6f, LIGHT_MULT = 0.7f, CRIT_MULT = 1.25f,
            RELIEF_FRACTION = 0.35f, MOB_HIT_PRESSURE = 12f, ELITE_MULT = 1.4f, BOSS_MULT = 2f,
            ORDINARY_MOB_CAP = 70f, ELITE_HEALTH = 40f, BOSS_RESISTANCE = 0.5f;
    public static String[] ELITES = {};
    // Decay
    public static int   DECAY_DELAY_TICKS = 40;
    public static float MOB_DECAY_PER_TICK = 0.6f, PLAYER_DECAY_PER_TICK = 1.2f, STEADY_DRAIN_PER_SECOND = 2f;
    // Overpowered
    public static int   OVERPOWERED_TICKS = 60, BOSS_STAGGER_TICKS = 30;
    public static float BREAK_KNOCKBACK = 0.8f;
    // Glare Strike
    public static float GLARE_THRESHOLD = 45f;
    public static int   GLARE_WINDOW_TICKS = 8, GLARE_POSE_TICKS = 10, GLARE_STAGGER_TICKS = 24;
    public static float GLARE_DAMAGE = 9f, GLARE_DAMAGE_TAKEN = 0.3f, GLARE_FLIP_PRESSURE = 60f;
    // Dual wield and guard
    public static float OFFHAND_DAMAGE = 0.85f;
    public static int   GUARD_COOLDOWN_TICKS = 30;
    public static float GUARD_BLOCKED_PRESSURE = 0.5f;
    // HUD
    public static int   HUD_LINGER_TICKS = 80;

    public static void load(File file) {
        Configuration c = new Configuration(file);
        c.load();
        String p = "pressure";
        c.setCategoryComment(p, "Building pressure. A full bar (100) overpowers the entity.");
        PLAYER_HIT_PRESSURE = c.getFloat("playerHitPressure", p, PLAYER_HIT_PRESSURE, 0, 100,
                "Pressure a player's standard hit adds to the target, before the weapon's Overpower level (x0.5 at -2 .. x1.5 at +2).");
        HEAVY_MULT = c.getFloat("heavyMultiplier", p, HEAVY_MULT, 0, 10, "Multiplier for BHB heavy swings (the rare slow, hard-hitting variant).");
        LIGHT_MULT = c.getFloat("lightMultiplier", p, LIGHT_MULT, 0, 10, "Multiplier for BHB light swings (the rare quick, weaker variant).");
        CRIT_MULT = c.getFloat("critMultiplier", p, CRIT_MULT, 0, 10, "Multiplier for BHB crits.");
        RELIEF_FRACTION = c.getFloat("reliefFraction", p, RELIEF_FRACTION, 0, 1,
                "Landing a hit also takes this share of the pressure dealt off your own bar.");
        MOB_HIT_PRESSURE = c.getFloat("mobHitPressure", p, MOB_HIT_PRESSURE, 0, 100, "Pressure a mob's hit adds to a player.");
        ELITE_MULT = c.getFloat("eliteMultiplier", p, ELITE_MULT, 0, 10,
                "Multiplier for elite mobs (max health >= eliteHealth, or listed in elites).");
        BOSS_MULT = c.getFloat("bossMultiplier", p, BOSS_MULT, 0, 10, "Multiplier for bosses (anything that isn't a non-boss, like the Wither and the Ender Dragon).");
        ORDINARY_MOB_CAP = c.getFloat("ordinaryMobCap", p, ORDINARY_MOB_CAP, 0, 100,
                "Ordinary mobs can't push a player past this (only elites and bosses can fully overpower a player).");
        ELITE_HEALTH = c.getFloat("eliteHealth", p, ELITE_HEALTH, 1, 10000, "Mobs with at least this much max health count as elites.");
        ELITES = c.getStringList("elites", p, ELITES, "Entity IDs that always count as elites, e.g. minecraft:vindication_illager.");
        BOSS_RESISTANCE = c.getFloat("bossResistance", p, BOSS_RESISTANCE, 0, 1, "Pressure taken by bosses is multiplied by this.");

        p = "decay";
        DECAY_DELAY_TICKS = c.getInt("delayTicks", p, DECAY_DELAY_TICKS, 0, 600, "Ticks without pressure before the bar starts draining.");
        MOB_DECAY_PER_TICK = c.getFloat("mobPerTick", p, MOB_DECAY_PER_TICK, 0, 100, "");
        PLAYER_DECAY_PER_TICK = c.getFloat("playerPerTick", p, PLAYER_DECAY_PER_TICK, 0, 100, "Players drain fast so swarms can't chain-lock them.");
        STEADY_DRAIN_PER_SECOND = c.getFloat("steadyPerSecond", p, STEADY_DRAIN_PER_SECOND, 0, 100,
                "Every bar also loses this much per second at all times, even mid-fight, so an advantage fades unless it's kept up.");

        p = "overpowered";
        OVERPOWERED_TICKS = c.getInt("durationTicks", p, OVERPOWERED_TICKS, 1, 1200, "How long Overpowered (slowness + weakness) lasts after a full bar.");
        BOSS_STAGGER_TICKS = c.getInt("bossStaggerTicks", p, BOSS_STAGGER_TICKS, 0, 600, "Breaking a boss's bar staggers it instead of slowing it.");
        BREAK_KNOCKBACK = c.getFloat("breakKnockback", p, BREAK_KNOCKBACK, 0, 5, "Knockback when a bar breaks (the only knockback Overpower deals).");

        p = "glare";
        c.setCategoryComment(p, "Glare Strike: while under pressure, taking a hit opens a short window to counter the attacker.");
        GLARE_THRESHOLD = c.getFloat("threshold", p, GLARE_THRESHOLD, 0, 100,
                "Pressure needed for a hit to open a Glare window, at Glare level 0 (-2 needs +20, +2 needs -20).");
        GLARE_WINDOW_TICKS = c.getInt("windowTicks", p, GLARE_WINDOW_TICKS, 1, 100, "Window length at Glare level 0 (x0.5 at -2 .. x1.75 at +2).");
        GLARE_POSE_TICKS = c.getInt("poseTicks", p, GLARE_POSE_TICKS, 1, 60, "Show-off pose before the thrust.");
        GLARE_DAMAGE = c.getFloat("damage", p, GLARE_DAMAGE, 0, 1000, "The thrust's damage, the same for every weapon (scaled by the glare_damage attribute).");
        GLARE_DAMAGE_TAKEN = c.getFloat("damageTakenDuringPose", p, GLARE_DAMAGE_TAKEN, 0, 1, "Damage the player takes during the pose is multiplied by this.");
        GLARE_STAGGER_TICKS = c.getInt("staggerTicks", p, GLARE_STAGGER_TICKS, 0, 200, "");
        GLARE_FLIP_PRESSURE = c.getFloat("flipPressure", p, GLARE_FLIP_PRESSURE, 0, 200, "Pressure the thrust adds to the attacker (the player's own bar resets).");

        p = "dualwield";
        c.setCategoryComment(p, "Dual wielding: right-click attacks with a BHB weapon in the off hand.");
        OFFHAND_DAMAGE = c.getFloat("offhandDamage", p, OFFHAND_DAMAGE, 0, 2, "Off-hand hits deal the off-hand weapon's damage times this.");

        p = "guard";
        c.setCategoryComment(p, "Guard: the guard key (Tab by default) raises a weapon to block one frontal hit.");
        GUARD_COOLDOWN_TICKS = c.getInt("cooldownTicks", p, GUARD_COOLDOWN_TICKS, 0, 600,
                "After blocking a hit the guard drops and can't be raised again for this long.");
        GUARD_BLOCKED_PRESSURE = c.getFloat("blockedPressure", p, GUARD_BLOCKED_PRESSURE, 0, 1,
                "A blocked hit still adds this fraction of its normal Overpower pressure to the blocker.");

        HUD_LINGER_TICKS = c.getInt("lingerTicks", "hud", HUD_LINGER_TICKS, 0, 1200,
                "Client: the Overpower bar replaces the XP bar when a bar changes, and the XP bar returns after this many ticks without another change.");
        if (c.hasChanged()) c.save();
    }
}
