package com.bromax.bromaxbattle.config;

import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

public class BromaxBattleConfig {

    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();
    public  static final ModConfigSpec SPEC;

    public static final ModConfigSpec.BooleanValue ENABLE_NAME_HEURISTICS;
    public static final ModConfigSpec.DoubleValue  COMBO_RESET_TICKS;
    public static final ModConfigSpec.DoubleValue  BASE_REACH;
    public static final ModConfigSpec.BooleanValue ENABLE_SPEED_DAMAGE_BONUS;
    public static final ModConfigSpec.DoubleValue  COMBAT_SOUND_VOLUME;
    public static final ModConfigSpec.BooleanValue HOLD_TO_ATTACK;
    // features: on/off switches, also set from the in-game BHB Settings screen
    public static final ModConfigSpec.BooleanValue ATTACK_VARIANTS;
    public static final ModConfigSpec.BooleanValue SWEEP_ATTACKS;
    public static final ModConfigSpec.BooleanValue OFFHAND_ATTACKS;
    public static final ModConfigSpec.BooleanValue GUARD;
    public static final ModConfigSpec.BooleanValue OVERPOWER;
    public static final ModConfigSpec.BooleanValue GLARE_STRIKE;
    public static final ModConfigSpec.BooleanValue COMBAT_SOUNDS;
    public static final ModConfigSpec.BooleanValue SHOW_MENU_BUTTON;
    public static final ModConfigSpec.BooleanValue CHARGE_ATTACKS;
    public static final ModConfigSpec.DoubleValue  CHARGE_DAMAGE;
    public static final ModConfigSpec.IntValue     CHARGE_COOLDOWN_TICKS;

    static {
        BUILDER.push("classifier");
        ENABLE_NAME_HEURISTICS = BUILDER
            .comment("Allow weapon type detection via item name / registry name patterns. Disable if getting false positives.")
            .define("enableNameHeuristics", true);
        BUILDER.pop();

        BUILDER.push("combat");
        COMBO_RESET_TICKS = BUILDER
            .comment("Ticks before the combo resets after the last attack.")
            .defineInRange("comboResetTicks", 40.0, 10.0, 200.0);
        BASE_REACH = BUILDER
            .comment("Base melee reach in blocks. Per-weapon range_bonus is added on top.")
            .defineInRange("baseReach", 3.5, 1.0, 10.0);
        ENABLE_SPEED_DAMAGE_BONUS = BUILDER
            .comment("Bonus damage based on movement speed at the moment of attack: "
                   + "5% of base weapon damage at sprint speed, 10% at sprint-jump speed, "
                   + "15% beyond vanilla max (mounts, elytra, speed effects).")
            .define("enableSpeedDamageBonus", true);
        HOLD_TO_ATTACK = BUILDER
            .comment("Holding the attack button with a BHB melee weapon keeps swinging.")
            .define("holdToAttack", true);
        COMBAT_SOUND_VOLUME = BUILDER
            .comment("Volume of BHB's swing and impact sounds. 0 turns them off.")
            .defineInRange("combatSoundVolume", 1.0, 0.0, 2.0);
        BUILDER.pop();

        BUILDER.comment("Turn BHB's features on or off. The same switches are in the BHB Settings screen (pause menu).",
                        "On a server, the server's file decides the combat rules; sounds, hold-to-attack and the button are per player.")
               .push("features");
        ATTACK_VARIANTS = BUILDER
            .comment("Rare heavy and light swings. Off: every swing is the weapon's standard attack.")
            .define("attackVariants", true);
        SWEEP_ATTACKS = BUILDER
            .comment("Wide and long weapons also hit enemies around the target.")
            .define("sweepAttacks", true);
        OFFHAND_ATTACKS = BUILDER
            .comment("Attack with an off-hand weapon using the use button.")
            .define("offhandAttacks", true);
        GUARD = BUILDER
            .comment("Raise your weapon to block with the guard key.")
            .define("guard", true);
        OVERPOWER = BUILDER
            .comment("Overpower bars: hits build pressure, and a full bar overpowers the target. Off also turns off Glare Strike.")
            .define("overpower", true);
        GLARE_STRIKE = BUILDER
            .comment("Counter-attack window after taking a hit under pressure.")
            .define("glareStrike", true);
        CHARGE_ATTACKS = BUILDER
            .comment("Charge attacks: hold the Charge Attack key (Left Alt) and attack for a big swing with a cooldown.")
            .define("chargeAttacks", true);
        COMBAT_SOUNDS = BUILDER
            .comment("BHB's swing and impact sounds (volume: combat.combatSoundVolume).")
            .define("combatSounds", true);
        SHOW_MENU_BUTTON = BUILDER
            .comment("Show the BHB Settings button on the pause menu. The screen is still reachable from the Mods list.")
            .define("showMenuButton", true);
        BUILDER.pop();

        BUILDER.push("charge");
        CHARGE_DAMAGE = BUILDER
            .comment("Damage multiplier of a charge attack's main hit. Its sweep or pierce hits deal 70% of that.")
            .defineInRange("damageMultiplier", 2.0, 1.0, 10.0);
        CHARGE_COOLDOWN_TICKS = BUILDER
            .comment("Ticks before another charge attack (20 = 1 second). Quick weapons (daggers, katanas...) recharge in 60% of this.")
            .defineInRange("cooldownTicks", 100, 0, 1200);
        BUILDER.pop();

        SPEC = BUILDER.build();
    }

    public static void register(ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, SPEC, "bromax_battle.toml");
    }

    public static boolean enableNameHeuristics()    { return ENABLE_NAME_HEURISTICS.get(); }
    public static float   comboResetTicks()          { return COMBO_RESET_TICKS.get().floatValue(); }
    public static float   baseReach()                { return BASE_REACH.get().floatValue(); }
    public static boolean enableSpeedDamageBonus()   { return ENABLE_SPEED_DAMAGE_BONUS.get(); }
    public static boolean holdToAttack()             { return HOLD_TO_ATTACK.get(); }
    public static float   combatSoundVolume()        { return combatSounds() ? COMBAT_SOUND_VOLUME.get().floatValue() : 0f; }
    public static boolean attackVariants()           { return ATTACK_VARIANTS.get(); }
    public static boolean sweepAttacks()             { return SWEEP_ATTACKS.get(); }
    public static boolean offhandAttacks()           { return OFFHAND_ATTACKS.get(); }
    public static boolean guard()                    { return GUARD.get(); }
    public static boolean overpower()                { return OVERPOWER.get(); }
    public static boolean glareStrike()              { return OVERPOWER.get() && GLARE_STRIKE.get(); }
    public static boolean combatSounds()             { return COMBAT_SOUNDS.get(); }
    public static boolean showMenuButton()           { return SHOW_MENU_BUTTON.get(); }
    public static boolean chargeAttacks()            { return CHARGE_ATTACKS.get(); }
    public static float   chargeDamage()             { return CHARGE_DAMAGE.get().floatValue(); }
    public static int     chargeCooldownTicks()      { return CHARGE_COOLDOWN_TICKS.get(); }
}
