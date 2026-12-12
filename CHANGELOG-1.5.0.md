# 1.5.0-1.12.2: BROMAX's Haphazard Battle for Minecraft 1.12.2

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

## Also in 1.5.0: the BHB 3.1.0 features (ported 2026-12-12)

- **Special attacks (off by default).** Turn them on in BHB Settings or the config (`features.specialAttacks`).
  Every melee weapon type has two, 82 in all. With a full attack bar, hold Special Attack (Left Alt) for 3 seconds,
  then attack. Long cooldown. Pick each type's second special under Choose Special Attacks.
- **Mob weapon moves (off by default).** Zombies, skeletons, zombie pigmen and illagers swing their weapon with
  BHB's moves (or punch, empty-handed); the hit lands at the strike, so you can step back or guard.
  Any Humanoid Mob extends it to every person-sized mob. Config lists `mobs.weaponMoves` / `mobs.noWeaponMoves`.
- **New combat sounds:** CC0 recordings from Freesound (credits in CREDITS.md). Vanilla Combat Sounds brings back the old ones.
- **BHB Settings screen** from the pause menu or the Mods list: every feature on or off. On a server, its rules apply.
- Weapons from other mods are matched to a weapon type more reliably (the name decides the family first).
- Differences from 1.21.1: about 40 special sounds and some particles that 1.12.2 lacks use the closest 1.12.2 ones;
  an unblockable (but not armour-piercing) special hit has armour taken off up front, since 1.12.2 can't skip shields alone.
- Needs BROMAX's Lib 3.0.0 with its mob animation hooks (EntityAnimationHooks).
