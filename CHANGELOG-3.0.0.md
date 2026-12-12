# 3.0.0 (Minecraft 1.20.1, Forge)

## Minecraft 1.20.1 (Forge)
This build is the full 3.0.0, ported from the 1.21.1 version. It replaces 1.4.0.
Requires Forge 47+ and playerAnimator 1.0.2 (client). Patchouli is optional, for the guidebook.

**Requires playerAnimator.**

## Combat
- Every melee weapon has all-new attack animations for its normal, heavy and light swings, now played through playerAnimator.
- Heavy and light swings differ twice as much from normal ones, and swing speed now sets the cooldown.
- Three reach shapes: Standard, Wide (enormous short arc) and Long (narrow, twice as far, longer aimed hits).
- New weapon types: Pike, Stiletto and Greataxe.
- The two-handed list now includes broadswords and staves, and no longer warhammers or lances.
- Hold attack to keep swinging.
- Swing and impact sounds.
- Off-hand attacks reworked; their damage lands with the blade.
- Items BHB doesn't recognise as weapons now attack as in vanilla.

## Fixes
- Many heavy and light swings did less damage per second than normal ones. All now match: a heavy is a bigger hit with a longer wait, a light a smaller hit with a shorter one.
- Guard drops correctly on a missed swing.
- Arms no longer show in first person during attacks.
- No more log errors with GeckoLib installed.
- Claymores, cutlasses and warglaives from other mods are recognised.

## Pack makers
Assign any weapon a type in `config/bromax_battle/category_assignments.json`.
