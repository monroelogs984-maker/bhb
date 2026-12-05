# BHB 3.0.0 (1.21.1 NeoForge)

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
- Guard drops correctly on a missed swing.
- Arms no longer show in first person during attacks.
- No more log errors with GeckoLib installed.
- Claymores, cutlasses and warglaives from other mods are recognised.

## Pack makers
Assign any weapon a type in `config/bromax_battle/category_assignments.json`.
