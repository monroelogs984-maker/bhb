#!/usr/bin/env python3
"""Special attacks: animations (player_animations/special_*.json), definitions (specials/*.json) and the
weapon links ("specials": [A, B] in weapon_attributes). Rerun after editing.

Definition format: duration = ticks the special lasts for every weapon. hits: tick, share (all add up to 1),
shape target|front|around|line, range, knockback, launch, fire (ticks). steps (tick + do):
  server: sound (sound, volume, pitch), particles (particle, count, spread, speed, at weapon|front|target|player,
          height, forward, side), move (forward, up: sets the user's velocity)
  client: shake (strength 0-1, ticks), flames (particle trail on the weapon: ticks, height, forward, side, count),
          upheaval (visual-only blocks heave up: forward, radius, arc degrees, ticks, height)"""
import json, os
HERE = os.path.dirname(__file__)
A = os.path.join(HERE, '../../src/main/resources/assets/bromax_battle')
exec(open(os.path.join(HERE, 'longsword.py')).read().split('# Default:')[0])  # write(), f()

def special(name, duration, hits, steps, weapons):
    # BHB's engine (and the preview tool) want a timing entry per animation; the special plays through
    # playerAnimator, so only its length and main hit matter here
    d = json.load(open(f'{A}/engine_animations/longsword_default.json'))
    k = duration / d['duration']; d['duration'] = duration
    for fr in d['keyframes']: fr['tick'] = round(fr['tick'] * k)
    hit = max(hits, key=lambda h: h['share'])['tick']
    d['hit_window'] = {'start': max(0, hit - 1), 'end': min(duration, hit + 2)}
    if 'trail' in d: d['trail'] = {'start': max(0, hit - 2), 'end': min(duration, hit + 2)}
    json.dump(d, open(f'{A}/engine_animations/special_{name}.json', 'w'), indent=2)
    json.dump({'animation': f'bromax_battle:special_{name}', 'duration': duration, 'hits': hits,
               'steps': sorted(steps, key=lambda s: s['tick'])}, open(f'{A}/specials/{name}.json', 'w'), indent=1)
    for cat, slot in weapons:
        p = f'{A}/weapon_attributes/{cat}.json'
        j = json.load(open(p))
        sp = j.get('specials', [None, None])
        sp[slot] = f'bromax_battle:{name}'
        j['specials'] = sp
        json.dump(j, open(p, 'w'), indent=2); open(p, 'a').write('\n')

def snd(t, s, v=1.0, p=1.0): return {'tick': t, 'do': 'sound', 'sound': 'minecraft:' + s, 'volume': v, 'pitch': p}
def fx(t, part, n, at='weapon', spread=0.3, speed=0.05, **kw): return dict(tick=t, do='particles', particle='minecraft:' + part, count=n, at=at, spread=spread, speed=speed, **kw)
def shake(t, s, n): return {'tick': t, 'do': 'shake', 'strength': s, 'ticks': n}

os.makedirs(f'{A}/specials', exist_ok=True)

# ── Sickle A: Blade Flurry ───────────────────────────────────────────────────
# The sickle rises up menacingly, five fast cuts from alternating sides (sparks, clangs, small shakes),
# then a rising hook where the real damage lands.
write('special_blade_flurry', 'Sickle: Blade Flurry', 38, 40, [
    f(0,  'EASEINOUTSINE', (-30, 5, 5, 0),       (-10, 0, -5),    (0, 0, 0),    (0, 0, 0),   (0, 0, 0),   -20),
    f(9,  'EASEOUTSINE',   (-175, 10, 15, 0),    (-60, -30, -20), (-10, 10, 0), (-4, 0, 0),  (4, 0, 0),   -150),
    f(12, 'EASEINOUTSINE', (-178, 14, 18, 0),    (-62, -32, -22), (-12, 12, 0), (-4, 0, 0),  (4, 0, 0),   -155),
    f(14, 'EASEINCUBIC',   (-70, -55, -10, -1),  (-20, 0, -30),   (10, -20, 0), (14, 0, 0),  (-10, 0, 0), -95),
    f(17, 'EASEOUTSINE',   (-140, 55, 20, -1),   (-30, 10, -25),  (6, 20, 0),   (14, 0, 0),  (-10, 0, 0), -120),
    f(20, 'EASEINCUBIC',   (-60, -35, -25, -2),  (-10, 0, -35),   (14, -25, 0), (18, 0, 0),  (-14, 0, 0), -80),
    f(23, 'EASEOUTSINE',   (-150, 40, 30, -1),   (-35, 10, -20),  (6, 18, 0),   (18, 0, 0),  (-14, 0, 0), -130),
    f(26, 'EASEINCUBIC',   (-95, 0, 0, -2),      (-15, 0, -30),   (16, 0, 0),   (22, 0, 0),  (-18, 0, 0), -90),
    f(30, 'EASEOUTQUART',  (-165, -10, 10, -1),  (10, 0, -40),    (-4, -10, 0), (24, 0, 0),  (-20, 0, 0), -170),
    f(34, 'EASEINOUTSINE', (-150, -5, 8, 0),     (0, 0, -30),     (0, -6, 0),   (16, 0, 0),  (-12, 0, 0), -150),
    f(38, 'EASEINOUTSINE', (-35, 5, 5, 0),       (-10, 0, -5),    (0, 0, 0),    (2, 0, 0),   (-2, 0, 0),  -20),
])
cuts = [14, 17, 20, 23, 26]
steps = [snd(0, 'item.armor.equip_chain', 1.0, 0.6), snd(3, 'entity.evoker.prepare_attack', 0.5, 1.4),
         fx(6, 'enchanted_hit', 6, height=2.4, forward=0.3), fx(10, 'enchanted_hit', 6, height=2.5, forward=0.3)]
for i, t in enumerate(cuts):
    steps += [snd(t, 'entity.player.attack.sweep', 0.8, 1.5 + 0.06 * i), snd(t, 'block.anvil.land', 0.2, 2.0),
              fx(t, 'electric_spark', 14, 'target', 0.35, 0.15), fx(t, 'crit', 6, 'target', 0.3, 0.2), shake(t, 0.3, 3)]
steps += [snd(30, 'entity.player.attack.crit', 1.0, 0.9), snd(30, 'block.anvil.land', 0.45, 1.3),
          fx(30, 'sweep_attack', 2, 'front', 0.4, 0, forward=1.6, height=1.0), fx(30, 'electric_spark', 40, 'target', 0.6, 0.3),
          shake(30, 0.8, 7)]
special('blade_flurry', 40,
        [{'tick': t, 'share': 0.08, 'shape': 'target', 'range': 3.5} for t in cuts]
        + [{'tick': 30, 'share': 0.6, 'shape': 'front', 'range': 3.5, 'knockback': 0.6}],
        steps, [('sickle', 0)])

# ── Flamberge A: Inferno Upheaval ────────────────────────────────────────────
# Both hands hold the flamberge straight up, it catches fire, then it comes down into the ground:
# the floor in front heaves up (visual only), enemies there are thrown up and set alight.
write('special_inferno_upheaval', 'Flamberge: Inferno Upheaval', 42, 44, [
    f(0,  'EASEINOUTSINE', (-35, 0, 0, 0),       (-40, 30, 0),    (0, 0, 0),    (0, 0, 0),   (0, 0, 0),   -10),
    f(10, 'EASEOUTSINE',   (-180, -10, 0, 0),    (-178, 28, 0),   (-12, 0, 0),  (-4, 0, 0),  (4, 0, 0),   -95),
    f(14, 'EASEINOUTSINE', (-182, -10, 0, 0),    (-180, 28, 0),   (-14, 0, 0),  (-4, 0, 0),  (4, 0, 0),   -95),
    f(22, 'EASEINOUTSINE', (-178, -12, 2, 0),    (-176, 26, 2),   (-14, 0, 0),  (-4, 0, 0),  (4, 0, 0),   -98),
    f(26, 'EASEINQUART',   (-50, -8, 0, -1),     (-52, 28, 0),    (30, 0, 0),   (30, 0, 0),  (-40, 0, 0), -160),
    f(30, 'EASEOUTSINE',   (-46, -8, 0, -1),     (-48, 28, 0),    (32, 0, 0),   (30, 0, 0),  (-40, 0, 0), -162),
    f(38, 'EASEINOUTSINE', (-40, -6, 0, 0),      (-42, 26, 0),    (14, 0, 0),   (14, 0, 0),  (-18, 0, 0), -60),
    f(42, 'EASEINOUTSINE', (-35, 0, 0, 0),       (-40, 30, 0),    (0, 0, 0),    (0, 0, 0),   (0, 0, 0),   -10),
])
special('inferno_upheaval', 44,
        [{'tick': 26, 'share': 1.0, 'shape': 'front', 'range': 4.5, 'launch': 0.45, 'knockback': 0.5, 'fire': 60}],
        [snd(0, 'item.armor.equip_iron', 1.0, 0.7), snd(10, 'item.firecharge.use', 0.9, 0.8),
         {'tick': 12, 'do': 'flames', 'ticks': 14, 'height': 3.3, 'forward': 0.25, 'side': 0.15, 'count': 4},
         snd(12, 'block.fire.ambient', 1.0, 0.8), snd(16, 'entity.blaze.shoot', 0.5, 0.6),
         {'tick': 26, 'do': 'upheaval', 'forward': 2.0, 'radius': 4.5, 'arc': 150, 'ticks': 50, 'height': 0.9},
         shake(26, 1.0, 10), snd(26, 'entity.generic.explode', 0.6, 0.9), snd(26, 'item.firecharge.use', 1.0, 0.6),
         fx(26, 'explosion', 1, 'front', 0, 0, forward=2.0), fx(26, 'flame', 50, 'front', 1.4, 0.06, forward=2.2),
         fx(26, 'lava', 10, 'front', 1.2, 0, forward=2.2), fx(26, 'large_smoke', 15, 'front', 1.4, 0.02, forward=2.2),
         fx(30, 'flame', 20, 'front', 1.6, 0.03, forward=2.5)],
        [('flamberge', 0)])

# ── Longsword A: Spinning Backhand ───────────────────────────────────────────
# Turn away with the blade drawn across to the left hip, then whirl back through a rising cut that
# sweeps everything in front.
write('special_spinning_backhand', 'Longsword: Spinning Backhand', 24, 30, [
    f(0,  'EASEINOUTSINE', (-30, 5, 5, 0),      (-10, 0, -5),    (0, 0, 0),     (0, 0, 0),   (0, 0, 0),   -10),
    f(6,  'EASEOUTSINE',   (-45, -85, -20, 1),  (-30, 30, 10),   (6, -120, 0),  (10, 0, 0),  (-6, 0, 0),  -70),
    f(9,  'EASEINOUTSINE', (-40, -92, -22, 1),  (-28, 32, 10),   (8, -128, 0),  (12, 0, 0),  (-8, 0, 0),  -72),
    f(13, 'EASEINCUBIC',   (-95, 0, 10, -2),    (20, 0, -35),    (14, 0, 0),    (30, 0, 0),  (-36, 0, 0), -90),
    f(16, 'EASEOUTSINE',   (-140, 70, 25, -1),  (10, 0, -40),    (10, 38, 0),   (32, 0, 0),  (-38, 0, 0), -100),
    f(20, 'EASEINOUTSINE', (-110, 55, 15, 0),   (0, 0, -30),     (6, 28, 0),    (20, 0, 0),  (-24, 0, 0), -80),
    f(24, 'EASEINOUTSINE', (-45, 15, 5, 0),     (-10, 0, -10),   (2, 6, 0),     (6, 0, 0),   (-6, 0, 0),  -30),
])
special('spinning_backhand', 30,
        [{'tick': 13, 'share': 1.0, 'shape': 'front', 'range': 3.8, 'knockback': 0.4}],
        [snd(0, 'item.armor.equip_iron', 0.8, 1.0), snd(11, 'entity.player.attack.sweep', 1.0, 0.7),
         fx(13, 'sweep_attack', 3, 'front', 0.8, 0, forward=1.8, height=1.0), fx(13, 'crit', 15, 'target', 0.4, 0.3),
         shake(13, 0.5, 5), snd(13, 'entity.player.attack.strong', 1.0, 0.9)],
        [('longsword', 0)])

# ── Rapier B: Fleche ─────────────────────────────────────────────────────────
# Coil low, then launch forward several blocks into a fully extended thrust that pierces a line.
write('special_fleche', 'Rapier: Fleche', 22, 24, [
    f(0,  'EASEINOUTSINE', (-30, 5, 5, 0),      (-10, 0, -5),    (0, 0, 0),     (0, 0, 0),   (0, 0, 0),   -20),
    f(5,  'EASEOUTSINE',   (-20, 20, 15, 3),    (-60, 20, -8),   (-6, 24, 0),   (-14, 0, 0), (10, 0, 0),  -80),
    f(8,  'EASEINCUBIC',   (-92, -4, 0, -4),    (40, 0, -30),    (22, -18, 0),  (44, 0, 0),  (-50, 0, 0), -90),
    f(14, 'LINEAR',        (-90, -4, 0, -4),    (42, 0, -32),    (22, -18, 0),  (44, 0, 0),  (-50, 0, 0), -90),
    f(18, 'EASEINOUTSINE', (-60, 0, 3, -1),     (14, 0, -18),    (8, -8, 0),    (18, 0, 0),  (-20, 0, 0), -65),
    f(22, 'EASEINOUTSINE', (-30, 5, 5, 0),      (-10, 0, -5),    (0, 0, 0),     (0, 0, 0),   (0, 0, 0),   -20),
])
special('fleche', 24,
        [{'tick': 9, 'share': 1.0, 'shape': 'line', 'range': 5.0, 'knockback': 0.3}],
        [snd(2, 'item.armor.equip_leather', 1.0, 1.2), {'tick': 6, 'do': 'move', 'forward': 1.6, 'up': 0.1},
         snd(6, 'item.trident.throw', 0.6, 1.4), snd(6, 'entity.player.attack.sweep', 0.6, 2.0),
         fx(6, 'cloud', 6, 'player', 0.3, 0.02, height=0.2), fx(9, 'crit', 20, 'front', 1.0, 0.3, forward=2.5, height=1.4),
         snd(9, 'item.trident.hit', 1.0, 1.5), shake(9, 0.35, 4)],
        [('rapier', 1)])
exec(open(os.path.join(HERE, 'specials_a.py')).read())
exec(open(os.path.join(HERE, 'specials_b.py')).read())
print('specials written')
