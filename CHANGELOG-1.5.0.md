# BROMAX's Haphazard Battle 1.5.0 (1.12.2)

Requires BROMAX's Lib 3.0.0.

- Melee attacks now use the same animations as BHB 3.0.0 on 1.21.1, played through BROMAX's Lib's
  new playerAnimator port. Swings stretch to fit the weapon's attack cooldown.
- First person shows the weapon swinging (no arms), like 3.0.0.
- Near the strike the weapon turns so an edge (or the point, for thrusts) leads.
- Off-hand swings play the same animations, mirrored.
- Damage lands at the strike pose of the swing instead of after a fixed delay.
- Bows, crossbows and idle poses still use the old animations.

## BHB 3.0.0 features, ported to 1.12.2

- **Overpower:** hits build pressure on the target; at 100% it's Overpowered/Exposed/Staggered. Two-sided pressure bar replaces the XP bar in combat. Per-weapon Overpower/Glare levels (43 profiles) with their small damage trade-off. Config: `config/bromax_battle-overpower.cfg`.
- **Glare Strike:** a window after breaking a target, with pose + thrust animations.
- **Guard** (default key Tab): raises the main-hand weapon and stops one hit from the front. A block still adds half pressure, then the guard drops on a cooldown. Crosshair brackets, guard poses, first-person guard view.
- **Off-hand attacks:** right-click with a BHB weapon in the off hand. Own cooldown bar, uses the off-hand weapon's damage, enchantments and durability.
- **Client-chosen variants:** the server applies the variant you see. Variant speed sets the attack lock, and the cooldown bar is fitted to it.
- **Hold to attack** (config `holdToAttack`), swing and impact sounds (config `combatSoundVolume`).
- **New weapon types:** Pike (+2 reach, long thrust AoE), Stiletto, Greataxe. Wide/long sweep shapes. Sweeping Edge applies to BHB sweeps.
- **Weaponsmith's Bench:** place a weapon on it to examine its variants and Overpower ratings.
- **Battle Manual** (Patchouli 1.0-23.6, optional): crafted from a book + iron ingot when Patchouli is installed.
- DPS-neutral variant tables; only items that look like weapons are classified; non-BHB items attack as vanilla.
- `BhbApi` / `BhbHitEvent` / `BhbHitContext` for addons.
- Needs BROMAX's Lib 3.0.0 with the attack hooks (`AttackHooks`).
