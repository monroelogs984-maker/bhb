#!/usr/bin/env python3
"""Bakes BHB attack animations (assets/.../animations) into playerAnimator files, one key per tick,
reproducing the old engine's pose math (easing, settle, lunge, hip-bent torso, off arm).
Files without "author": "BHB-converted" are hand-authored and are never overwritten.
The weapon grip is not baked: MixinItemInHandLayer still applies it to converted animations."""
import json, math, os, glob, re

A = os.path.join(os.path.dirname(__file__), '..', 'src/main/resources/assets/bromax_battle')
SRC, DST, ATTR = A + '/engine_animations', A + '/player_animations', A + '/weapon_attributes'
src = open(os.path.join(A, '../../../java/com/bromax/bromaxbattle/weapon/WeaponCategory.java')).read()
start = src.index('{') + 1
CATS = re.findall(r'\b[A-Z][A-Z_]+\b', src[start:src.index(';', start)])
assert 'GREATSWORD' in CATS
TWO = set(re.findall(r'this == (\w+)', src[src.index('isTwoHanded'):src.index('isRanged')]))
RANGED = {'SHORTBOW', 'LONGBOW', 'BOW', 'CROSSBOW'}

def ease(n, t):
    c = 1.70158
    return {'LINEAR': t, 'EASE_IN_QUAD': t*t, 'EASE_OUT_QUAD': t*(2-t),
            'EASE_IN_OUT_QUAD': 2*t*t if t < .5 else -1+(4-2*t)*t,
            'EASE_IN_CUBIC': t**3, 'EASE_OUT_CUBIC': (t-1)**3+1,
            'EASE_IN_OUT_CUBIC': 4*t**3 if t < .5 else (t-1)*(2*t-2)**2+1,
            'EASE_IN_BACK': t*t*((c+1)*t-c), 'EASE_OUT_BACK': (t-1)**2*((c+1)*(t-1)+c)+1}.get(n, t)

def sample(d, bone, tick, keys):
    f = sorted((k for k in d['keyframes'] if k['bone'] == bone), key=lambda k: k['tick'])
    if not f: return [0.0]*3
    get = lambda k: [float(k.get(a, 0)) for a in keys]
    before = ([k for k in f if k['tick'] <= tick] or [None])[-1]
    after = next((k for k in f if k['tick'] >= tick), None)
    if before is None: return get(after)
    if after is None:
        span = d['duration'] - before['tick']
        t = min(1, max(0, (tick-before['tick'])/span)) if span > 0 else 0
        return [v*(1-.25*t*t*(3-2*t)) for v in get(before)]
    if before['tick'] == after['tick']: return get(before)
    e = ease(before.get('easing', 'LINEAR'), (tick-before['tick'])/(after['tick']-before['tick']))
    return [a+(b-a)*e for a, b in zip(get(before), get(after))]

def mat(x, y, z):  # JOML rotationZYX(z, y, x) = Rz*Ry*Rx
    cx, sx, cy, sy, cz, sz = math.cos(x), math.sin(x), math.cos(y), math.sin(y), math.cos(z), math.sin(z)
    return [[cz*cy, cz*sy*sx-sz*cx, cz*sy*cx+sz*sx], [sz*cy, sz*sy*sx+cz*cx, sz*sy*cx-cz*sx], [-sy, cy*sx, cy*cx]]

def apply(m, v): return [sum(m[i][j]*v[j] for j in range(3)) for i in range(3)]

def scaled(x, y, z, k):
    """Euler ZYX of the rotation (x,y,z) slerped k of the way from identity."""
    m = mat(x, y, z)
    ang = math.acos(max(-1, min(1, (m[0][0]+m[1][1]+m[2][2]-1)/2)))
    if ang < 1e-6: return (0, 0, 0)
    ax = [m[2][1]-m[1][2], m[0][2]-m[2][0], m[1][0]-m[0][1]]
    n = math.sqrt(sum(a*a for a in ax)); ax = [a/n for a in ax]
    s, c = math.sin(ang*k), math.cos(ang*k)
    K = [[0, -ax[2], ax[1]], [ax[2], 0, -ax[0]], [-ax[1], ax[0], 0]]
    R = [[(i == j)*c + s*K[i][j] + (1-c)*ax[i]*ax[j] for j in range(3)] for i in range(3)]
    return (math.atan2(R[2][1], R[2][2]), -math.asin(max(-1, min(1, R[2][0]))), math.atan2(R[1][0], R[0][0]))

def pose(d, cat, t):
    mask = d.get('blend_mask', ['RIGHT_ARM'])
    r = lambda b: [math.radians(v) for v in sample(d, b, t, ('rx', 'ry', 'rz'))]
    rot, pos = {}, {'head': [0, 0, 0], 'torso': [0, 0, 0], 'rightArm': [-5, 2, 0], 'leftArm': [5, 2, 0],
                    'rightLeg': [-1.9, 12, .1], 'leftLeg': [1.9, 12, .1]}
    names = {'RIGHT_ARM': 'rightArm', 'LEFT_ARM': 'leftArm', 'BODY': 'torso', 'RIGHT_LEG': 'rightLeg', 'LEFT_LEG': 'leftLeg'}
    for b in mask:
        if b not in names: continue
        x, y, z = r(b)
        if b == 'RIGHT_ARM': x = -math.pi/10 - x
        if b == 'LEFT_ARM': x = -x
        if b == 'BODY': y = 0
        rot[names[b]] = [x, y, z]
        tr = sample(d, b, t, ('tx', 'ty', 'tz'))
        if any(tr) and b != 'BODY': pos[names[b]] = [p+q for p, q in zip(pos[names[b]], tr)]
    lu = d.get('lunge', 0)*math.sin(math.pi*min(1, t/d['duration']))
    for part, deg in (('torso', 55), ('rightArm', -45), ('rightLeg', -55), ('leftLeg', 65), ('leftArm', 18)):
        if lu > .001: rot.setdefault(part, [0, 0, 0])[0] += lu*math.radians(deg)
    if 'torso' in rot:
        e = scaled(*rot['torso'], .6); rot['torso'] = list(e); R = mat(*e)
        for p in ('head', 'torso', 'rightArm', 'leftArm'):
            q = apply(R, [pos[p][0], pos[p][1]-12, pos[p][2]]); pos[p] = [q[0], q[1]+12, q[2]]
    if 'LEFT_ARM' in mask and cat and cat not in RANGED | {'GAUNTLETS', 'CLAW', 'SAI', 'NUNCHAKU'}:
        right = rot.get('rightArm', [-math.pi/10, 0, 0])
        if cat in TWO:
            h = apply(mat(*right), [-1, 10, 0])
            v = [h[i]+pos['rightArm'][i]-pos['leftArm'][i] for i in range(3)]
            n = math.sqrt(sum(a*a for a in v))
            rot['leftArm'] = [math.asin(max(-1, min(1, v[2]/n))), 0, math.atan2(-v[0], v[1])]
        else:
            strike = -math.pi/10 - right[0]
            rot['leftArm'] = [max(-.5, min(.5, strike*.3)), 0, -.12]
    return rot, pos

def impact_tick(d):
    """The striking arm's first keyframe inside the hit window: where the strike pose is reached."""
    w = d.get('hit_window', {'start': d['duration'] // 2})
    return next((k['tick'] for k in sorted(d['keyframes'], key=lambda k: k['tick'])
                 if k['bone'] == 'RIGHT_ARM' and k['tick'] >= w['start']), w['start'])

ids = sorted({a['animation'].split(':')[1] for f in glob.glob(ATTR + '/*.json') for a in json.load(open(f))['attacks']})
done = kept = skipped = 0
for name in ids:
    out, path = f'{DST}/{name}.json', f'{SRC}/{name}.json'
    if os.path.exists(out) and json.load(open(out)).get('author') != 'BHB-converted': kept += 1; continue
    cat = max((c for c in CATS if name.upper().startswith(c + '_')), key=len, default=None)
    if cat in RANGED or not os.path.exists(path): skipped += 1; continue
    d = json.load(open(path)); moves = []
    end = min(d['duration'], max(impact_tick(d) + 3, round(d['duration'] * .7)))  # leaves a long, smooth return
    for t in range(end + 1):
        rot, pos = pose(d, cat, t)
        moved = 'torso' in rot
        for part in ('head', 'torso', 'rightArm', 'leftArm', 'rightLeg', 'leftLeg'):
            v = {}
            if part in rot: v.update(zip(('pitch', 'yaw', 'roll'), (round(math.degrees(a), 3) for a in rot[part])))
            if (moved and part in ('head', 'torso', 'rightArm', 'leftArm')) or (part in rot and part != 'torso'):
                v.update(zip('xyz', (round(a, 3) for a in pos[part])))
            if v: moves.append({'tick': t, 'easing': 'LINEAR', part: v})
    json.dump({'version': 3, 'name': name, 'author': 'BHB-converted', 'emote': {'isLoop': False, 'beginTick': 0, 'endTick': end,
               'stopTick': d['duration'] + 8, 'degrees': True, 'moves': moves}}, open(out, 'w'), separators=(',', ':'))
    done += 1
print(f'converted {done}, hand-authored kept {kept}, skipped {skipped} of {len(ids)}')

# tell the server where in the swing each attack strikes (share of the whole animation)
HAND = {'greatsword_default': 8, 'greatsword_heavy': 20,
        'longsword_default': 8, 'longsword_heavy': 14, 'longsword_light': 5}
for f in glob.glob(ATTR + '/*.json'):
    text = open(f).read()
    def mark(m):
        name = m.group(1); pa = f'{DST}/{name}.json'
        if not os.path.exists(pa): return m.group(0)
        stop = json.load(open(pa))['emote']['stopTick']
        tick = json.load(open(pa)).get('bhb_hit') or HAND.get(name) or impact_tick(json.load(open(f'{SRC}/{name}.json')))
        return f'{m.group(0)} "impact": {tick / stop:.4f},'
    text = re.sub(r' "impact": [\d.]+,', '', text)
    open(f, 'w').write(re.sub(r'"animation"\s*:\s*"bromax_battle:(\w+)"\s*,', mark, text))
