#!/usr/bin/env python3
"""Writes aim.json: for each melee attack, when it strikes and which way the hand is travelling then.
The renderer points the blade forward at that moment and leads with an edge (or the point, for thrusts)."""
import json, math, os, glob
exec(open(os.path.join(os.path.dirname(__file__), 'bhb_to_playeranim.py')).read().split('ids = sorted(')[0])

SKIP = ('gauntlets', 'claw', 'whip', 'nunchaku', 'staff', 'quarterstaff', 'bow', 'crossbow', 'longbow', 'shortbow')

def track(moves, tick):
    out = {}
    for axis, default in (('pitch', -18), ('yaw', 0), ('roll', 0), ('x', -5), ('y', 2), ('z', 0)):
        keys = sorted((m['tick'], m['rightArm'][axis]) for m in moves if axis in m.get('rightArm', {}))
        if not keys: out[axis] = default; continue
        lo = ([k for k in keys if k[0] <= tick] or [keys[0]])[-1]
        hi = next((k for k in keys if k[0] >= tick), keys[-1])
        f = 0 if hi[0] == lo[0] else (tick - lo[0]) / (hi[0] - lo[0])
        out[axis] = lo[1] + (hi[1] - lo[1]) * min(1, max(0, f))
    return out

def hand(moves, tick):
    a = track(moves, tick)
    r = apply(mat(*(math.radians(a[k]) for k in ('pitch', 'yaw', 'roll'))), [-1, 10, 0])
    return [r[0] + a['x'], r[1] + a['y'], r[2] + a['z']]

aim = {}
for f in glob.glob(ATTR + '/*.json'):
    j = json.load(open(f))
    for atk in j['attacks'] + ([j['charge']] if 'charge' in j else []):
        name = atk['animation'].split(':')[1]; pa = f'{DST}/{name}.json'
        if name.rsplit('_', 1)[0] in SKIP or 'impact' not in atk or not os.path.exists(pa): continue
        e = json.load(open(pa))['emote']; hit = round(atk['impact'] * e['stopTick'])
        v = [b - a for a, b in zip(hand(e['moves'], max(0, hit - 3)), hand(e['moves'], hit))]
        n = math.sqrt(sum(x*x for x in v))
        v = [x / n for x in v] if n > .5 else [0, 1, 0]
        aim['bromax_battle:' + name] = {'hit': hit, 'end': e['endTick'], 'stop': e['stopTick'],
                                        'swing': [round(x, 4) for x in v], 'thrust': v[2] < -.8}
json.dump(aim, open(A + '/aim.json', 'w'), indent=0, sort_keys=True)
print(len(aim), 'attacks aimed,', sum(a['thrust'] for a in aim.values()), 'thrusts')
