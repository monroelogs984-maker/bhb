package com.bromax.bromaxbattle.weapon;

public enum WeaponCategory {
    SHORTSWORD, LONGSWORD, BROADSWORD, SABRE, RAPIER,
    GREATSWORD, ZWEIHANDER, KATANA, FLAMBERGE, EXECUTIONER_SWORD, FALCHION,
    SWORD,

    DAGGER, HUNTERS_KNIFE, SAI, STILETTO,

    SPEAR, TRIDENT, HALBERD, GLAIVE, LANCE, PIKE,
    POLEARM,

    MACE, WARHAMMER, HAMMER, FLAIL, GREATHAMMER,

    HANDAXE, BATTLEAXE, CLEAVER, LUMBERAXE, GREATAXE,
    AXE,

    TWINBLADES, SCYTHE, SICKLE, GAUNTLETS, CLAW, NUNCHAKU, QUARTERSTAFF, WHIP, STAFF,

    SHORTBOW, LONGBOW, CROSSBOW, BOW;

    public boolean isTwoHanded() {
        // the melee list matches the weapons that carry BMM's Two-Handed trait
        return this == GREATSWORD || this == ZWEIHANDER || this == FLAMBERGE
            || this == EXECUTIONER_SWORD || this == BROADSWORD
            || this == BATTLEAXE || this == LUMBERAXE || this == GREATAXE || this == GREATHAMMER
            || this == POLEARM || this == HALBERD || this == GLAIVE
            || this == PIKE || this == TRIDENT || this == SPEAR
            || this == TWINBLADES || this == SCYTHE || this == QUARTERSTAFF || this == STAFF
            || this == LONGBOW || this == BOW || this == CROSSBOW;
    }

    public boolean isRanged() {
        return this == SHORTBOW || this == LONGBOW || this == BOW || this == CROSSBOW;
    }
}
