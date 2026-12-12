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
    public static final ForgeConfigSpec.BooleanValue VANILLA_SOUNDS;
    // features: on/off switches, also set from the in-game BHB Settings screen
    public static final ForgeConfigSpec.BooleanValue ATTACK_VARIANTS;
    public static final ForgeConfigSpec.BooleanValue SWEEP_ATTACKS;
    public static final ForgeConfigSpec.BooleanValue OFFHAND_ATTACKS;
    public static final ForgeConfigSpec.BooleanValue GUARD;
    public static final ForgeConfigSpec.BooleanValue OVERPOWER;
    public static final ForgeConfigSpec.BooleanValue GLARE_STRIKE;
    public static final ForgeConfigSpec.BooleanValue COMBAT_SOUNDS;
    public static final ForgeConfigSpec.BooleanValue SHOW_MENU_BUTTON;
    public static final ForgeConfigSpec.BooleanValue SPECIAL_ATTACKS;
    public static final ForgeConfigSpec.BooleanValue MOB_ATTACKS;
    public static final ForgeConfigSpec.BooleanValue MOB_ATTACKS_ANY_HUMANOID;
    public static final ForgeConfigSpec.IntValue     MOB_MIN_WINDUP;
    public static final ForgeConfigSpec.IntValue     SPECIAL_CHARGE_TICKS;
    public static final ForgeConfigSpec.DoubleValue  SPECIAL_DAMAGE;
    public static final ForgeConfigSpec.DoubleValue  SPECIAL_SIDE_SHARE;
    public static final ForgeConfigSpec.IntValue     SPECIAL_COOLDOWN_TICKS;
    public static final ForgeConfigSpec.DoubleValue  SPECIAL_MARK_BONUS;
    public static final ForgeConfigSpec.DoubleValue  SCREEN_SHAKE;
    public static final ForgeConfigSpec.ConfigValue<java.util.List<? extends String>> SPECIAL_B;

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
        VANILLA_SOUNDS = BUILDER
            .comment("Swings and hits use Minecraft's own sounds, retuned per weapon, instead of BHB's recorded ones.")
            .define("vanillaSounds", false);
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
        SPECIAL_ATTACKS = BUILDER
            .comment("Special attacks: hold the Special Attack key (Left Alt) to charge, then attack. Off by default.")
            .define("specialAttacks", false);
        MOB_ATTACKS = BUILDER
            .comment("Mobs holding a BHB weapon swing it with BHB's moves (zombies, skeletons, piglins, vindicators...).",
                     "The hit lands at the strike of the swing instead of on contact, so you can back off or guard. Off by default.")
            .define("mobAttacks", false);
        MOB_ATTACKS_ANY_HUMANOID = BUILDER
            .comment("With mobAttacks on: also any other humanoid mob, modded ones included, judged by its size.",
                     "Off: only the mobs in the entity type tag bromax_battle:weapon_moves (vanilla humanoids).",
                     "Mobs in bromax_battle:no_weapon_moves never take part.")
            .define("anyHumanoidMobs", false);
        COMBAT_SOUNDS = BUILDER
            .comment("BHB's swing and impact sounds (volume: combat.combatSoundVolume).")
            .define("combatSounds", true);
        SHOW_MENU_BUTTON = BUILDER
            .comment("Show the BHB Settings button on the pause menu. The screen is still reachable from the Mods list.")
            .define("showMenuButton", true);
        BUILDER.pop();

        BUILDER.comment("Mob weapon moves (features.mobAttacks).").push("mobs");
        MOB_MIN_WINDUP = BUILDER
            .comment("Fewest ticks between a mob starting its swing and the hit, so fast weapons are still readable (20 = 1 second).")
            .defineInRange("minWindupTicks", 8, 0, 40);
        BUILDER.pop();

        BUILDER.comment("Special attacks. A special deals what the weapon would have dealt over the charge and the",
                        "special itself, times damageMultiplier, split over its hits.").push("specials");
        SPECIAL_CHARGE_TICKS = BUILDER
            .comment("Ticks the Special Attack key must be held before the special is ready (20 = 1 second).")
            .defineInRange("chargeTicks", 60, 0, 400);
        SPECIAL_DAMAGE = BUILDER
            .defineInRange("damageMultiplier", 1.5, 0.0, 10.0);
        SPECIAL_SIDE_SHARE = BUILDER
            .comment("Enemies other than the main target take this share of each hit.")
            .defineInRange("sideShare", 0.6, 0.0, 1.0);
        SPECIAL_COOLDOWN_TICKS = BUILDER
            .comment("Ticks after a special ends before another can be charged.")
            .defineInRange("cooldownTicks", 400, 0, 6000);
        SPECIAL_MARK_BONUS = BUILDER
            .comment("Damage taken by enemies Marked by a special (Hunter's Mark) is multiplied by this.")
            .defineInRange("markBonus", 1.2, 1.0, 5.0);
        SCREEN_SHAKE = BUILDER
            .comment("Client: how strongly specials shake the screen. 0 turns it off.")
            .defineInRange("screenShake", 1.0, 0.0, 1.0);
        SPECIAL_B = BUILDER
            .comment("Client: weapon types that use their second special (B) instead of the default (A), e.g. [\"sickle\"].")
            .defineListAllowEmpty(java.util.List.of("useSpecialB"), java.util.List::of, o -> o instanceof String);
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
    public static boolean vanillaSounds()            { return VANILLA_SOUNDS.get(); }
    public static float   combatSoundVolume()        { return combatSounds() ? COMBAT_SOUND_VOLUME.get().floatValue() : 0f; }
    public static boolean attackVariants()           { return ATTACK_VARIANTS.get(); }
    public static boolean sweepAttacks()             { return SWEEP_ATTACKS.get(); }
    public static boolean offhandAttacks()           { return OFFHAND_ATTACKS.get(); }
    public static boolean guard()                    { return GUARD.get(); }
    public static boolean overpower()                { return OVERPOWER.get(); }
    public static boolean glareStrike()              { return OVERPOWER.get() && GLARE_STRIKE.get(); }
    public static boolean combatSounds()             { return COMBAT_SOUNDS.get(); }
    public static boolean showMenuButton()           { return SHOW_MENU_BUTTON.get(); }
    public static boolean specialAttacks()           { return SPECIAL_ATTACKS.get(); }
    public static boolean mobAttacks()               { return MOB_ATTACKS.get(); }
    public static boolean mobAttacksAnyHumanoid()    { return MOB_ATTACKS_ANY_HUMANOID.get(); }
    public static int     mobMinWindup()             { return MOB_MIN_WINDUP.get(); }
    public static int     specialChargeTicks()       { return SPECIAL_CHARGE_TICKS.get(); }
    public static float   specialDamage()            { return SPECIAL_DAMAGE.get().floatValue(); }
    public static float   specialMarkBonus()         { return SPECIAL_MARK_BONUS.get().floatValue(); }
    public static float   specialSideShare()         { return SPECIAL_SIDE_SHARE.get().floatValue(); }
    public static int     specialCooldownTicks()     { return SPECIAL_COOLDOWN_TICKS.get(); }
    public static float   screenShake()              { return SCREEN_SHAKE.get().floatValue(); }
    /** 0 = A (default), 1 = B. */
    public static int specialSlot(com.bromax.bromaxbattle.weapon.WeaponCategory cat) {
        return SPECIAL_B.get().contains(cat.name().toLowerCase(java.util.Locale.ROOT)) ? 1 : 0;
    }
    public static void setSpecialSlot(com.bromax.bromaxbattle.weapon.WeaponCategory cat, int slot) {
        String k = cat.name().toLowerCase(java.util.Locale.ROOT);
        java.util.List<String> l = new java.util.ArrayList<>(SPECIAL_B.get().stream().map(String::valueOf).toList());
        l.remove(k);
        if (slot == 1) l.add(k);
        SPECIAL_B.set(l);
        SPEC.save();
    }
}
