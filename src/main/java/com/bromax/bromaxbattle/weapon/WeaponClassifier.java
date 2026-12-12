package com.bromax.bromaxbattle.weapon;

import com.bromax.bromaxbattle.config.BromaxBattleConfig;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.*;
import net.neoforged.neoforge.common.Tags;

import java.util.*;
import java.util.regex.Pattern;

/**
 * Weapon classifier. Per-item JSON overrides and config category assignments win before this runs.
 *
 *  1. Family from the item's class or tags: sword, axe, bow, crossbow, trident, spear.
 *  2. The registry name's keywords pick the weapon (then the display name, if name heuristics are on),
 *     as long as they agree with the family on melee vs ranged.
 *  3. No name match: stats choose within the family (slow swords are greatswords or longswords).
 *  4. No family: reach (polearm), then the damage/speed profile.
 * Tuned against S202's 214 hand-assigned weapons: 199 match (the old vote system matched 133).
 */
public class WeaponClassifier {


    // ── Name keyword table (first match wins) ──────────────────────────────────
    private static final List<Map.Entry<Pattern, WeaponCategory>> NAME_PATTERNS = new ArrayList<>();
    static {
        // names that would otherwise match nothing, or a shorter name below
        add("khopesh",                          WeaponCategory.FALCHION);
        add("sledge_?hammer|sledge hammer",     WeaponCategory.GREATHAMMER);
        add("morning_? ?star",                  WeaponCategory.MACE);
        add("baton|cudgel|(^|_| )club($|_| )",  WeaponCategory.MACE);
        add("(^|_| )fists?($|_| )",             WeaponCategory.GAUNTLETS);
        add("boline",                           WeaponCategory.SICKLE);
        add("(^|_| )bill(hook)?($|_| )",        WeaponCategory.POLEARM);
        add("reaper",                           WeaponCategory.SCYTHE);
        add("twin_?blades?",                    WeaponCategory.TWINBLADES);
        add("great_?hammer",                    WeaponCategory.GREATHAMMER);
        add("(^|_)sai($|_)",                    WeaponCategory.SAI);
        add("(^|_|\\b)pike($|_|\\b)",            WeaponCategory.PIKE);
        add("stilett?o",                        WeaponCategory.STILETTO);
        add("great_? ?axe",                      WeaponCategory.GREATAXE);
        // swords (ordered most-specific first)
        add("claymore",                         WeaponCategory.GREATSWORD);
        add("cutlass|scimitar",                 WeaponCategory.SABRE);
        add("war_? ?glaive",                    WeaponCategory.FALCHION);
        add("executioner",                      WeaponCategory.EXECUTIONER_SWORD);
        add("zweihander|zweihänder|zweihand",   WeaponCategory.ZWEIHANDER);
        add("flamberge",                        WeaponCategory.FLAMBERGE);
        add("greatsword|great_sword",           WeaponCategory.GREATSWORD);
        add("broadsword|broad_sword",           WeaponCategory.BROADSWORD);
        add("longsword|long_sword",             WeaponCategory.LONGSWORD);
        add("shortsword|short_sword",           WeaponCategory.SHORTSWORD);
        add("falchion",                         WeaponCategory.FALCHION);
        add("katana",                           WeaponCategory.KATANA);
        add("sabre|saber",                      WeaponCategory.SABRE);
        add("rapier|estoc",                     WeaponCategory.RAPIER);
        // knives / daggers
        add("dagger|dirk",             WeaponCategory.DAGGER);
        add("hunter.*knife|hunting.*knife|knife.*hunter", WeaponCategory.HUNTERS_KNIFE);
        add("knife|kris|katar",                 WeaponCategory.DAGGER);
        // polearms
        add("halberd",                          WeaponCategory.HALBERD);
        add("glaive",                           WeaponCategory.GLAIVE);
        add("lance",                            WeaponCategory.LANCE);
        add("trident",                          WeaponCategory.TRIDENT);
        add("spear|javelin|ranseur",       WeaponCategory.SPEAR);
        add("polearm|pole_arm|naginata|voulge", WeaponCategory.POLEARM);
        // blunt
        add("warhammer|war_hammer|maul",        WeaponCategory.WARHAMMER);
        add("hammer",                           WeaponCategory.HAMMER);
        add("mace|morningstar|flange",          WeaponCategory.MACE);
        add("flail",                            WeaponCategory.FLAIL);
        // axes
        add("battleaxe|battle_axe", WeaponCategory.BATTLEAXE);
        add("lumberaxe|lumber_axe|woodcutting",         WeaponCategory.LUMBERAXE);
        add("cleaver|butcher",                  WeaponCategory.CLEAVER);
        add("handaxe|hand_axe|hatchet",         WeaponCategory.HANDAXE);
        // other melee
        add("scythe",                           WeaponCategory.SCYTHE);
        add("sickle",                           WeaponCategory.SICKLE);
        add("gauntlet|brass_knuckle|knuckle",   WeaponCategory.GAUNTLETS);
        add("claw",                             WeaponCategory.CLAW);
        add("nunchaku|nunchuck",                WeaponCategory.NUNCHAKU);
        add("quarterstaff|quarter_staff",       WeaponCategory.QUARTERSTAFF);
        add("whip|flail.*chain",                WeaponCategory.WHIP);
        add("staff|wand|scepter|sceptre",       WeaponCategory.STAFF);
        // ranged
        add("longbow|long_bow",                 WeaponCategory.LONGBOW);
        add("shortbow|short_bow",               WeaponCategory.SHORTBOW);
        add("crossbow|arbalest",                WeaponCategory.CROSSBOW);
        // any other axe (after battleaxe, greataxe, lumberaxe...; pickaxes are filtered out before this)
        add("(^|_| )axe($|_| )",                WeaponCategory.HANDAXE);
    }

    private static void add(String pattern, WeaponCategory cat) {
        NAME_PATTERNS.add(new AbstractMap.SimpleImmutableEntry<>(
            Pattern.compile(pattern, Pattern.CASE_INSENSITIVE), cat));
    }

    private enum Family { SWORD, AXE, BOW, CROSSBOW, TRIDENT, SPEAR, OTHER }

    /**
     * Family first (class or tag: sword, axe, bow...), then the item's name picks the exact weapon,
     * and only without a name match do stats choose within the family. Names used to lose to the
     * generic sword/axe tags (a "rapier" swung like a shortsword), and the old axe speed check
     * compared a negative modifier with 0.6, so every modded axe became a battleaxe.
     */
    public static synchronized ClassificationResult classify(ItemStack stack) {
        if (stack.isEmpty()) return ClassificationResult.NONE;
        Item item = stack.getItem();
        net.minecraft.resources.ResourceLocation regLoc = BuiltInRegistries.ITEM.getKey(item);
        String path = regLoc != null ? regLoc.getPath().toLowerCase(Locale.ROOT) : "";
        Family family = family(stack, item);
        double damage = getAttributeValue(stack, Attributes.ATTACK_DAMAGE);
        if (!looksLikeWeapon(item, family, damage, path)) return ClassificationResult.NONE;
        boolean ranged = family == Family.BOW || family == Family.CROSSBOW;

        // the item's name, as long as it fits the family (no "bow" melee weapons, no "sword" bows)
        WeaponCategory named = keyword(path);
        if (named != null && isRanged(named) == ranged) return new ClassificationResult(named, 0.85f);
        if (BromaxBattleConfig.enableNameHeuristics()) {
            named = keyword(stack.getHoverName().getString().toLowerCase(Locale.ROOT));
            if (named != null && isRanged(named) == ranged) return new ClassificationResult(named, 0.65f);
        }

        // attack speed shown in the tooltip: base 4 plus the item's modifier (vanilla sword 1.6, axe 0.8-1.0)
        double speed = 4.0 + getAttributeValue(stack, Attributes.ATTACK_SPEED);
        switch (family) {
            case BOW:      return new ClassificationResult(WeaponCategory.BOW, 0.90f);
            case CROSSBOW: return new ClassificationResult(WeaponCategory.CROSSBOW, 0.90f);
            case TRIDENT:  return new ClassificationResult(WeaponCategory.TRIDENT, 0.95f);
            case SPEAR:    return new ClassificationResult(WeaponCategory.SPEAR, 0.90f);
            case SWORD:
                if (speed <= 1.0) return new ClassificationResult(WeaponCategory.GREATSWORD, 0.75f);
                if (speed <= 1.3) return new ClassificationResult(WeaponCategory.LONGSWORD, 0.75f);
                return new ClassificationResult(WeaponCategory.SHORTSWORD, 0.90f);
            case AXE:      return new ClassificationResult(WeaponCategory.HANDAXE, 0.90f);
            default:       break;
        }

        // no family and no name: reach, then the stats profile
        if (getAttributeValue(stack, Attributes.ENTITY_INTERACTION_RANGE) > 1.5)
            return new ClassificationResult(WeaponCategory.POLEARM, 0.65f);
        WeaponCategory statCat = guessFromStats(damage, speed - 4.0);
        if (statCat != null) return new ClassificationResult(statCat, 0.70f);
        if (damage >= 5.0) return new ClassificationResult(WeaponCategory.SHORTSWORD, 0.30f);
        return ClassificationResult.NONE;
    }

    private static Family family(ItemStack stack, Item item) {
        if (item instanceof BowItem || stack.is(Tags.Items.TOOLS_BOW)) return Family.BOW;
        if (item instanceof CrossbowItem || stack.is(Tags.Items.TOOLS_CROSSBOW)) return Family.CROSSBOW;
        if (item instanceof TridentItem) return Family.TRIDENT;
        if (item instanceof SwordItem || stack.is(ItemTags.SWORDS)) return Family.SWORD;
        if (item instanceof AxeItem || stack.is(ItemTags.AXES)) return Family.AXE;
        // c:tools/spear covers tridents too in 1.21 conventions; TridentItem is caught above
        if (stack.is(Tags.Items.TOOLS_SPEAR)) return Family.SPEAR;
        return Family.OTHER;
    }

    private static WeaponCategory keyword(String name) {
        if (name.isEmpty()) return null;
        for (Map.Entry<Pattern, WeaponCategory> e : NAME_PATTERNS) {
            if (e.getKey().matcher(name).find()) return e.getValue();
        }
        return null;
    }

    private static boolean isRanged(WeaponCategory c) {
        return c == WeaponCategory.BOW || c == WeaponCategory.LONGBOW || c == WeaponCategory.SHORTBOW
                || c == WeaponCategory.CROSSBOW;
    }

    /**
     * A weapon family, or something that deals damage and is named like a weapon. Tools only count
     * by name (smith hammers, sickles, fang daggers); pickaxes never do.
     */
    private static boolean looksLikeWeapon(Item item, Family family, double damage, String path) {
        if (family != Family.OTHER) return true;
        if (damage <= 0 || path.contains("pick")) return false;
        return keyword(path) != null;
    }

    private static WeaponCategory guessFromStats(double damage, double speed) {
        // speed values are modifiers (added to base 4.0), not absolute
        if (speed < -3.2 && damage > 8)  return WeaponCategory.WARHAMMER;
        if (speed < -3.0 && damage > 6)  return WeaponCategory.GREATSWORD;
        if (speed < -2.5 && damage > 5)  return WeaponCategory.BATTLEAXE;
        if (speed > -1.0 && damage < 3)  return WeaponCategory.DAGGER;
        if (speed > -1.5 && damage < 5)  return WeaponCategory.SHORTSWORD;
        if (speed < -2.0 && damage > 3)  return WeaponCategory.LONGSWORD;
        return null;
    }

    /** Sums MAINHAND modifier amounts for the given attribute from the stack's
     *  ITEM_ATTRIBUTE_MODIFIERS component (or the item's defaults). */
    private static double getAttributeValue(ItemStack stack, Holder<Attribute> attribute) {
        double[] out = {0};
        try {
            stack.forEachModifier(EquipmentSlotGroup.MAINHAND, (attr, mod) -> {
                if (attr.equals(attribute)) out[0] += mod.amount();
            });
        } catch (Exception ignored) {}
        return out[0];
    }
}
