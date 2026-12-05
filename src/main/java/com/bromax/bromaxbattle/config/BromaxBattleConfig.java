package com.bromax.bromaxbattle.config;

import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.common.ForgeConfigSpec;

public class BromaxBattleConfig {

    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();
    public  static final ForgeConfigSpec SPEC;

    public static final ForgeConfigSpec.BooleanValue ENABLE_NAME_HEURISTICS;
    public static final ForgeConfigSpec.DoubleValue  COMBO_RESET_TICKS;
    public static final ForgeConfigSpec.DoubleValue  BASE_REACH;
    public static final ForgeConfigSpec.BooleanValue ENABLE_SPEED_DAMAGE_BONUS;
    public static final ForgeConfigSpec.DoubleValue  COMBAT_SOUND_VOLUME;
    public static final ForgeConfigSpec.BooleanValue HOLD_TO_ATTACK;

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

        SPEC = BUILDER.build();
    }

    public static void register() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, SPEC, "bromax_battle.toml");
    }

    public static boolean enableNameHeuristics()    { return ENABLE_NAME_HEURISTICS.get(); }
    public static float   comboResetTicks()          { return COMBO_RESET_TICKS.get().floatValue(); }
    public static float   baseReach()                { return BASE_REACH.get().floatValue(); }
    public static boolean enableSpeedDamageBonus()   { return ENABLE_SPEED_DAMAGE_BONUS.get(); }
    public static boolean holdToAttack()             { return HOLD_TO_ATTACK.get(); }
    public static float   combatSoundVolume()        { return COMBAT_SOUND_VOLUME.get().floatValue(); }
}
