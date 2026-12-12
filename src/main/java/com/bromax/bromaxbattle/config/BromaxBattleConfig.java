package com.bromax.bromaxbattle.config;

import com.bromax.bromaxbattle.weapon.WeaponCategory;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.common.config.Property;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * config/bromax_battle.cfg. The feature switches are also set from the in-game BHB Settings screen;
 * on a server, the server's file decides the combat rules.
 */
public class BromaxBattleConfig {

    private static Configuration cfg;

    private static boolean enableNameHeuristics  = true;
    private static float   comboResetTicks       = 40f;
    private static float   baseReach             = 3.5f;
    private static float   combatSoundVolume     = 1.0f;

    // Switches the settings screen can flip: kept as Properties so a change saves straight back
    public static Property SPEED_BONUS, HOLD_TO_ATTACK, VANILLA_SOUNDS,
            ATTACK_VARIANTS, SWEEP_ATTACKS, OFFHAND_ATTACKS, GUARD, OVERPOWER, GLARE_STRIKE,
            SPECIAL_ATTACKS, MOB_ATTACKS, MOB_ATTACKS_ANY_HUMANOID, COMBAT_SOUNDS, SHOW_MENU_BUTTON,
            SCREEN_SHAKE, SPECIAL_B;

    private static int   mobMinWindup = 8;
    private static int   specialChargeTicks = 60, specialCooldownTicks = 400;
    private static float specialDamage = 1.5f, specialSideShare = 0.6f, specialMarkBonus = 1.2f;

    public static void load(File configFile) {
        cfg = new Configuration(configFile);
        cfg.load();

        enableNameHeuristics = cfg.getBoolean("enableNameHeuristics", "classifier", enableNameHeuristics,
            "Allow weapon type detection via item name / registry name patterns. Disable if getting false positives.");

        String c = "combat";
        comboResetTicks = cfg.getFloat("comboResetTicks", c, comboResetTicks, 10f, 200f,
            "Ticks before the combo resets after the last attack.");
        baseReach = cfg.getFloat("baseReach", c, baseReach, 1f, 10f,
            "Base melee reach in blocks. Per-weapon range_bonus is added on top.");
        SPEED_BONUS = cfg.get(c, "enableSpeedDamageBonus", true,
            "Bonus damage based on movement speed at the moment of attack: "
            + "5% of base weapon damage at sprint speed, 10% at sprint-jump speed, "
            + "15% beyond vanilla max (mounts, elytra, speed effects).");
        HOLD_TO_ATTACK = cfg.get(c, "holdToAttack", true,
            "Holding the attack button with a BHB melee weapon keeps swinging.");
        combatSoundVolume = cfg.getFloat("combatSoundVolume", c, combatSoundVolume, 0f, 2f,
            "Volume of BHB's swing and impact sounds. 0 turns them off.");
        VANILLA_SOUNDS = cfg.get(c, "vanillaSounds", false,
            "Swings and hits use Minecraft's own sounds, retuned per weapon, instead of BHB's recorded ones.");

        String f = "features";
        cfg.setCategoryComment(f, "Turn BHB's features on or off. The same switches are in the BHB Settings screen (pause menu).\n"
            + "On a server, the server's file decides the combat rules; sounds, hold-to-attack and the button are per player.");
        ATTACK_VARIANTS = cfg.get(f, "attackVariants", true, "Rare heavy and light swings. Off: every swing is the weapon's standard attack.");
        SWEEP_ATTACKS = cfg.get(f, "sweepAttacks", true, "Wide and long weapons also hit enemies around the target.");
        OFFHAND_ATTACKS = cfg.get(f, "offhandAttacks", true, "Attack with an off-hand weapon using the use button.");
        GUARD = cfg.get(f, "guard", true, "Raise your weapon to block with the guard key.");
        OVERPOWER = cfg.get(f, "overpower", true,
            "Overpower bars: hits build pressure, and a full bar overpowers the target. Off also turns off Glare Strike.");
        GLARE_STRIKE = cfg.get(f, "glareStrike", true, "Counter-attack window after taking a hit under pressure.");
        SPECIAL_ATTACKS = cfg.get(f, "specialAttacks", false,
            "Special attacks: hold the Special Attack key (Left Alt) to charge, then attack. Off by default.");
        MOB_ATTACKS = cfg.get(f, "mobAttacks", false,
            "Mobs holding a weapon swing it with BHB's moves (zombies, skeletons, zombie pigmen, vindicators...).\n"
            + "The hit lands at the strike of the swing instead of on contact, so you can back off or guard. Off by default.");
        MOB_ATTACKS_ANY_HUMANOID = cfg.get(f, "anyHumanoidMobs", false,
            "With mobAttacks on: also any other humanoid mob, modded ones included, judged by its size.\n"
            + "Off: only the mobs in mobs.weaponMoves (vanilla humanoids). Mobs in mobs.noWeaponMoves never take part.");
        COMBAT_SOUNDS = cfg.get(f, "combatSounds", true, "BHB's swing and impact sounds (volume: combat.combatSoundVolume).");
        SHOW_MENU_BUTTON = cfg.get(f, "showMenuButton", true,
            "Show the BHB Settings button on the pause menu. The screen is still reachable from the Mods list.");

        String m = "mobs";
        cfg.setCategoryComment(m, "Mob weapon moves (features.mobAttacks).");
        mobMinWindup = cfg.getInt("minWindupTicks", m, mobMinWindup, 0, 40,
            "Fewest ticks between a mob starting its swing and the hit, so fast weapons are still readable (20 = 1 second).");
        com.bromax.bromaxbattle.mobs.MobAttacks.setLists(
            cfg.getStringList("weaponMoves", m, com.bromax.bromaxbattle.mobs.MobAttacks.DEFAULT_MOVERS,
                "Entity IDs that always take part when mobAttacks is on."),
            cfg.getStringList("noWeaponMoves", m, new String[0], "Entity IDs that never take part."));

        String s = "specials";
        cfg.setCategoryComment(s, "Special attacks. A special deals what the weapon would have dealt over the charge and the\n"
            + "special itself, times damageMultiplier, split over its hits.");
        specialChargeTicks = cfg.getInt("chargeTicks", s, specialChargeTicks, 0, 400,
            "Ticks the Special Attack key must be held before the special is ready (20 = 1 second).");
        specialDamage = cfg.getFloat("damageMultiplier", s, specialDamage, 0f, 10f, "");
        specialSideShare = cfg.getFloat("sideShare", s, specialSideShare, 0f, 1f,
            "Enemies other than the main target take this share of each hit.");
        specialCooldownTicks = cfg.getInt("cooldownTicks", s, specialCooldownTicks, 0, 6000,
            "Ticks after a special ends before another can be charged.");
        specialMarkBonus = cfg.getFloat("markBonus", s, specialMarkBonus, 1f, 5f,
            "Damage taken by enemies Marked by a special (Hunter's Mark) is multiplied by this.");
        SCREEN_SHAKE = cfg.get(s, "screenShake", 1.0, "Client: how strongly specials shake the screen. 0 turns it off.", 0.0, 1.0);
        SPECIAL_B = cfg.get(s, "useSpecialB", new String[0],
            "Client: weapon types that use their second special (B) instead of the default (A), e.g. sickle.");

        if (cfg.hasChanged()) cfg.save();
    }

    public static void save() {
        if (cfg != null && cfg.hasChanged()) cfg.save();
    }

    public static boolean enableNameHeuristics()    { return enableNameHeuristics; }
    public static float   comboResetTicks()          { return comboResetTicks; }
    public static float   baseReach()                { return baseReach; }
    public static boolean enableSpeedDamageBonus()   { return SPEED_BONUS.getBoolean(); }
    public static boolean holdToAttack()             { return HOLD_TO_ATTACK.getBoolean(); }
    public static boolean vanillaSounds()            { return VANILLA_SOUNDS.getBoolean(); }
    public static float   combatSoundVolume()        { return combatSounds() ? combatSoundVolume : 0f; }
    public static boolean attackVariants()           { return ATTACK_VARIANTS.getBoolean(); }
    public static boolean sweepAttacks()             { return SWEEP_ATTACKS.getBoolean(); }
    public static boolean offhandAttacks()           { return OFFHAND_ATTACKS.getBoolean(); }
    public static boolean guard()                    { return GUARD.getBoolean(); }
    public static boolean overpower()                { return OVERPOWER.getBoolean(); }
    public static boolean glareStrike()              { return overpower() && GLARE_STRIKE.getBoolean(); }
    public static boolean combatSounds()             { return COMBAT_SOUNDS.getBoolean(); }
    public static boolean showMenuButton()           { return SHOW_MENU_BUTTON.getBoolean(); }
    public static boolean specialAttacks()           { return SPECIAL_ATTACKS.getBoolean(); }
    public static boolean mobAttacks()               { return MOB_ATTACKS.getBoolean(); }
    public static boolean mobAttacksAnyHumanoid()    { return MOB_ATTACKS_ANY_HUMANOID.getBoolean(); }
    public static int     mobMinWindup()             { return mobMinWindup; }
    public static int     specialChargeTicks()       { return specialChargeTicks; }
    public static float   specialDamage()            { return specialDamage; }
    public static float   specialMarkBonus()         { return specialMarkBonus; }
    public static float   specialSideShare()         { return specialSideShare; }
    public static int     specialCooldownTicks()     { return specialCooldownTicks; }
    public static float   screenShake()              { return (float) SCREEN_SHAKE.getDouble(); }

    /** 0 = A (default), 1 = B. */
    public static int specialSlot(WeaponCategory cat) {
        return Arrays.asList(SPECIAL_B.getStringList()).contains(cat.name().toLowerCase(Locale.ROOT)) ? 1 : 0;
    }

    public static void setSpecialSlot(WeaponCategory cat, int slot) {
        String k = cat.name().toLowerCase(Locale.ROOT);
        List<String> l = new ArrayList<>(Arrays.asList(SPECIAL_B.getStringList()));
        l.remove(k);
        if (slot == 1) l.add(k);
        SPECIAL_B.set(l.toArray(new String[0]));
        save();
    }

    /** Dev tests flip switches without touching the file. */
    public static void setForTest(Property p, boolean value) {
        p.set(value);
    }
}
