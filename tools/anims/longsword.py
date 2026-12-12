#!/usr/bin/env python3
"""Hand-authored longsword set: a flat cross cut, a two-handed overhead chop and a quick lunge.
Rerun after editing, then tools/bake_aim.py."""
import json, os
DST = os.path.join(os.path.dirname(__file__), '../../src/main/resources/assets/bromax_battle/player_animations')
PARTS = ('rightArm', 'leftArm', 'body', 'rightLeg', 'leftLeg', 'rightItem')

def pose(a):
    p, y, r, *off = (*a, 0, 0)[:3] if len(a) < 4 else a
    d = {'pitch': p, 'yaw': y, 'roll': r}
    return d

def write(name, text, end, stop, frames):
    moves = []
    for tick, easing, parts in frames:
        for part in PARTS:
            v = parts[part]
            d = dict(zip(('pitch', 'yaw', 'roll'), v[:3]))
            if len(v) > 3: d['z'] = v[3]
            moves.append({'tick': tick, 'easing': easing, part: d})
    json.dump({'name': name, 'author': 'BROMAX', 'description': text,
               'emote': {'isLoop': False, 'beginTick': 0, 'endTick': end, 'stopTick': stop,
                         'degrees': True, 'moves': moves}},
              open(f'{DST}/{name}.json', 'w'), indent=1)

def f(tick, easing, ra, la, body, rl, ll, item):
    # the whole-player part turns the other way from the limbs: written here as +pitch = lean in,
    # +yaw = sword shoulder back, and flipped for the file
    body = (-body[0], -body[1], body[2])
    return (tick, easing, dict(rightArm=ra, leftArm=la, body=body, rightLeg=rl, leftLeg=ll, rightItem=(item, 0, 0)))

# Default: wide, level cut from the right side across to the left. z is how far the shoulder travels.
write('longsword_default', 'Longsword cross cut', 14, 21, [
    f(0,  'EASEINOUTSINE', (-30, 5, 5, 0),     (-10, 0, -5),    (0, 0, 0),   (0, 0, 0),   (0, 0, 0),   -10),
    f(5,  'EASEOUTSINE',   (-78, 80, 18, 0),   (-45, -20, -25), (0, 28, 0),  (14, 0, 0),  (-8, 0, 0),  -55),
    f(8,  'EASEINCUBIC',   (-90, 0, 4, -1),    (-20, 0, -30),   (4, -4, 0),  (18, 0, 0),  (-22, 0, 0), -88),
    f(11, 'EASEOUTSINE',   (-76, -62, -6, 0),  (10, 0, -40),    (5, -30, 0), (16, 0, 0),  (-20, 0, 0), -82),
    f(14, 'EASEINOUTSINE', (-52, -50, -4, 0),  (0, 0, -25),     (3, -22, 0), (8, 0, 0),   (-10, 0, 0), -55),
])
# Heavy: both hands raise the blade over the head, then a deep chop with a long step.
write('longsword_heavy', 'Longsword two-handed overhead chop', 19, 26, [
    f(0,  'EASEINOUTSINE', (-35, 0, 0, 0),     (-40, 30, 0),    (0, 0, 0),   (0, 0, 0),   (0, 0, 0),   -10),
    f(8,  'EASEOUTSINE',   (-132, -6, 0, 0),   (-130, 32, 0),   (-10, 0, 0), (12, 0, 0),  (-10, 0, 0), -14),
    f(11, 'EASEOUTSINE',   (-138, -6, 0, 0),   (-136, 32, 0),   (-12, 0, 0), (14, 0, 0),  (-16, 0, 0), -16),
    f(14, 'EASEINQUART',   (-62, -10, 0, -1),  (-64, 30, 0),    (22, 0, 0),  (30, 0, 0),  (-40, 0, 0), -88),
    f(16, 'EASEOUTSINE',   (-30, -10, 0, 0),   (-36, 28, 0),    (26, 0, 0),  (30, 0, 0),  (-40, 0, 0), -108),
    f(19, 'EASEINOUTSINE', (-32, -8, 0, 0),    (-38, 28, 0),    (18, 0, 0),  (20, 0, 0),  (-26, 0, 0), -90),
])
# Light: the hand draws back to the hip and shoots straight out into a lunge.
write('longsword_light', 'Longsword lunge', 9, 15, [
    f(0, 'EASEINOUTSINE', (-30, 5, 5, 0),     (-10, 0, -5),   (0, 0, 0),   (0, 0, 0),   (0, 0, 0),   -20),
    f(3, 'EASEOUTSINE',   (-22, 18, 14, 3),   (-65, 20, -8),  (-4, 24, 0), (-8, 0, 0),  (6, 0, 0),   -72),
    f(5, 'EASEINCUBIC',   (-92, -4, 0, -3),   (35, 0, -28),   (14, -16, 0),(34, 0, 0),  (-38, 0, 0), -90),
    f(7, 'LINEAR',        (-90, -4, 0, -3),   (38, 0, -30),   (15, -16, 0),(34, 0, 0),  (-38, 0, 0), -90),
    f(9, 'EASEINOUTSINE', (-62, 0, 3, -1),    (14, 0, -18),   (8, -8, 0),  (18, 0, 0),  (-20, 0, 0), -65),
])
# Charge: spinning backhand. Turn away with the blade drawn across to the left hip, then whirl back
# through a rising cut from low left to high right with a long lunge (the default cuts right to left).
write('longsword_charge', 'Longsword spinning backhand (charge attack)', 24, 30, [
    f(0,  'EASEINOUTSINE', (-30, 5, 5, 0),      (-10, 0, -5),    (0, 0, 0),     (0, 0, 0),   (0, 0, 0),   -10),
    f(6,  'EASEOUTSINE',   (-45, -85, -20, 1),  (-30, 30, 10),   (6, -120, 0),  (10, 0, 0),  (-6, 0, 0),  -70),
    f(9,  'EASEINOUTSINE', (-40, -92, -22, 1),  (-28, 32, 10),   (8, -128, 0),  (12, 0, 0),  (-8, 0, 0),  -72),
    f(13, 'EASEINCUBIC',   (-95, 0, 10, -2),    (20, 0, -35),    (14, 0, 0),    (30, 0, 0),  (-36, 0, 0), -90),
    f(16, 'EASEOUTSINE',   (-140, 70, 25, -1),  (10, 0, -40),    (10, 38, 0),   (32, 0, 0),  (-38, 0, 0), -100),
    f(20, 'EASEINOUTSINE', (-110, 55, 15, 0),   (0, 0, -30),     (6, 28, 0),    (20, 0, 0),  (-24, 0, 0), -80),
    f(24, 'EASEINOUTSINE', (-45, 15, 5, 0),     (-10, 0, -10),   (2, 6, 0),     (6, 0, 0),   (-6, 0, 0),  -30),
])
