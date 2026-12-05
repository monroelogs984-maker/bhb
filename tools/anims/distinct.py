#!/usr/bin/env python3
"""Flags attacks that look alike: the largest angle by which two ever differ (arms, body, blade, legs)."""
import json, glob, os, itertools
A = os.path.join(os.path.dirname(__file__), '../../src/main/resources/assets/bromax_battle')
KEYS = [('rightArm', 'pitch'), ('rightArm', 'yaw'), ('leftArm', 'pitch'), ('leftArm', 'yaw'), ('body', 'pitch'),
        ('body', 'yaw'), ('rightItem', 'pitch'), ('rightLeg', 'pitch'), ('leftLeg', 'pitch')]
def curve(name):
    e = json.load(open(f'{A}/player_animations/{name}.json'))['emote']; out = []
    for part, axis in KEYS:
        k = sorted((m['tick'] / e['endTick'], m[part][axis]) for m in e['moves'] if axis in m.get(part, {}))
        row = []
        for i in range(21):
            t = i / 20
            lo = ([x for x in k if x[0] <= t] or k[:1])[-1] if k else (0, 0)
            hi = next((x for x in k if x[0] >= t), k[-1]) if k else (0, 0)
            f = 0 if hi[0] == lo[0] else (t - lo[0]) / (hi[0] - lo[0])
            row.append(lo[1] + (hi[1] - lo[1]) * min(1, max(0, f)))
        out.append(row)
    return out
names, weapons = [], {}
for fn in glob.glob(A + '/weapon_attributes/*.json'):
    w = os.path.basename(fn)[:-5]
    if 'bow' in w: continue
    weapons[w] = [a['animation'].split(':')[1] for a in json.load(open(fn))['attacks']]
    names += weapons[w]
C = {n: curve(n) for n in names}
def diff(a, b): return max(abs(x - y) for r, s in zip(C[a], C[b]) for x, y in zip(r, s))
within = sorted((diff(a, b), a, b) for v in weapons.values() for a, b in itertools.combinations(v, 2))
every = sorted((diff(a, b), a, b) for a, b in itertools.combinations(sorted(set(names)), 2))
print('attacks', len(set(names)))
print('closest within one weapon:', [(round(d), a, b) for d, a, b in within[:4]])
print('pairs under 30 degrees anywhere:', [(round(d), a, b) for d, a, b in every if d < 30])
print('closest overall:', [(round(d), a, b) for d, a, b in every[:5]])
