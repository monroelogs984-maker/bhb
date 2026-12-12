# 3.1.0-Neoforge1.21.1

**Requires playerAnimator.**

## Special attacks (off by default)
- Turn them on in BHB Settings (Special Attacks) or the config (`features.specialAttacks`).
- Every melee weapon type has two special attacks, 82 in all: flurries, spins, dashes, leaps, ground slams, thrown weapons and more.
- With a full attack bar, hold Special Attack (Left Alt) for 3 seconds, then attack to unleash it. Let go early to cancel for free. Being Overpowered breaks the charge.
- A special deals what the weapon would have dealt over the charge and the special, times 1.5, spread over its hits. Enemies beside the target take 60%.
- Specials can move you, throw enemies up, pull them in, stagger, slow or mark them, ignore armour or shields, knock riders off or bounce arrows away.
- Screen shake, sparks, flames, heaving ground and the special's name on screen. Screen shake has its own setting.
- A long cooldown follows each special.
- Pick the second special for any weapon type in BHB Settings under Choose Special Attacks.
- Vanilla swords and axes use the Shortsword and Handaxe specials. Bows and crossbows have none.
- New Battle Manual page: Special Attacks.

## Mob weapon moves (off by default)
- New option Mob Weapon Moves: zombies, skeletons, piglins and illagers fight with BHB's moves for the weapon they hold, and punch with the Gauntlets moves when they hold nothing or a non-weapon.
- Their hit lands at the strike of the swing instead of on contact. Step out of reach or guard during the wind-up and it misses.
- New option Any Humanoid Mob: every person-sized mob takes part, modded ones included.
- Bow and crossbow users keep their vanilla attacks.

## New combat sounds
- Swings and hits now use real recordings instead of retuned vanilla sounds: dagger, katana and axe swings, and sharp and heavy hits, matched to each weapon family. Whips keep their old sound.
- Prefer the old ones? Turn on Vanilla Combat Sounds in BHB Settings.
- Sounds by Ben Jaszczak & Brian Nelson and by Independent.nu, both public domain (CC0). Full credits in CREDITS.md.

## Settings
- New BHB Settings screen, from a button in the pause menu or the Mods list. Turn variants, sweeps, off-hand attacks, guard, Overpower, Glare, special attacks, the speed bonus, hold-to-attack and sounds on or off.
- On a server, the server's rules apply.

## Fixes
- Weapons from other mods are matched to a weapon type more reliably: the name decides the family first, stats only choose within it.

## Pack makers
- Entity type tags `bromax_battle:weapon_moves` (mobs that always take part) and `bromax_battle:no_weapon_moves` (never). Config `mobs.minWindupTicks` sets the shortest wind-up before a mob's hit (default 8 = 0.4 s).
- Config `specials` section: charge time, damage multiplier, side-target share, cooldown, Marked bonus.
- Mods (such as a pack's own mod) can add or replace specials as JSON files in `assets/<namespace>/specials/` and link them in a weapon type's `"specials": [A, B]`.
