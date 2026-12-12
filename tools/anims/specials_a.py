# Type A specials for every melee type (run through specials.py, which defines write/f/special/snd/fx/shake).
# Pose shorthand: k(tick, easing, rightArm, leftArm, body, rightLeg, leftLeg, itemPitch).
# Arms: pitch -180 = straight up, -90 = straight ahead; yaw - = across to the left, + = out to the right;
# 4th value = forward offset (negative reaches further). Body: +pitch leans in, +yaw = sword shoulder back,
# a full spin runs the yaw 0 -> -360. Legs: + right leg back / - left leg forward makes the fighting stance.

def k(t, e, ra, la, body=(0, 0, 0), rl=(0, 0, 0), ll=(0, 0, 0), it=-20):
    return f(t, e, ra, la, body, rl, ll, it)

def rest(t, it=-20):
    return k(t, 'EASEINOUTSINE', (-30, 5, 5, 0), (-10, 0, -5), it=it)

def two(t, it=-10):  # two-handed rest
    return k(t, 'EASEINOUTSINE', (-35, 0, 0, 0), (-40, 30, 0), it=it)

ST = ((14, 0, 0), (-10, 0, 0))      # fighting stance
WIDE = ((24, 0, 0), (-20, 0, 0))
LUNGE = ((44, 0, 0), (-50, 0, 0))
CROUCH = ((30, 0, 0), (-40, 0, 0))

def eff(id, ticks, amp=0): return {'id': id, 'ticks': ticks, 'amp': amp}
STAGGER = 'bromax_battle:staggered'
def ring(t, part, r, n=24, speed=0.08, h=0.2): return dict(tick=t, do='ring', particle='minecraft:' + part, radius=r, count=n, speed=speed, height=h)
def line(t, part, a, b, n=3, spread=0.2, speed=0.02, h=0.2): return {'tick': t, 'do': 'line', 'particle': 'minecraft:' + part, 'from': a, 'to': b, 'count': n, 'spread': spread, 'speed': speed, 'height': h}
def move(t, fwd, up=0.0): return {'tick': t, 'do': 'move', 'forward': fwd, 'up': up}
def trail(t, n, part='end_rod', h=1.6, fwd=0.9, side=0.3, c=2): return {'tick': t, 'do': 'flames', 'particle': 'minecraft:' + part, 'ticks': n, 'height': h, 'forward': fwd, 'side': side, 'count': c}
def heave(t, fwd, r, arc, n=40, h=0.8): return {'tick': t, 'do': 'upheaval', 'forward': fwd, 'radius': r, 'arc': arc, 'ticks': n, 'height': h}
def hit(t, share, shape='target', rng=3.5, **kw): return dict(tick=t, share=share, shape=shape, range=rng, **kw)
def impact(t, s=0.5, n=5, pitch=1.0): return [shake(t, s, n), snd(t, 'entity.player.attack.strong', 1.0, pitch)]

def spin(t0, t1, turns=1, ra=(-90, 70, 0, 0), la=(-20, -40, -10), legs=ST, it=-90, start=0):
    """Body keyframes for whole turns between t0 and t1, a quarter turn per frame."""
    n = 4 * turns
    out = []
    for i in range(1, n + 1):
        t = round(t0 + (t1 - t0) * i / n)
        out.append(k(t, 'LINEAR', ra, la, (8, start - 90 * i, 0), *legs, it))
    return out


# ── Shortsword A: Riposte Rush ───────────────────────────────────────────────
# Drop low, dash a short step in, three quick stabs at chest height.
write('special_riposte_rush', 'Shortsword: Riposte Rush', 22, 24, [
    rest(0),
    k(4,  'EASEOUTSINE',   (-25, 30, 10, 2),   (-40, -20, -10), (16, 20, 0),  *CROUCH, -40),
    k(8,  'EASEINCUBIC',   (-88, -2, 0, -3),   (20, 0, -20),    (18, -14, 0), *LUNGE, -90),
    k(10, 'EASEOUTSINE',   (-60, 10, 5, 0),    (10, 0, -20),    (14, -6, 0),  *LUNGE, -70),
    k(11, 'EASEINCUBIC',   (-92, 4, 0, -3),    (20, 0, -20),    (18, -14, 0), *LUNGE, -90),
    k(13, 'EASEOUTSINE',   (-60, 10, 5, 0),    (10, 0, -20),    (14, -6, 0),  *LUNGE, -70),
    k(14, 'EASEINCUBIC',   (-96, -6, 0, -4),   (30, 0, -25),    (22, -20, 0), *LUNGE, -92),
    k(18, 'EASEINOUTSINE', (-70, 5, 3, -1),    (10, 0, -15),    (10, -8, 0),  *ST, -60),
    rest(22),
])
special('riposte_rush', 24,
        [hit(8, 0.3, rng=3.5), hit(11, 0.3, rng=3.5), hit(14, 0.4, rng=3.5, knockback=0.3)],
        [snd(0, 'item.armor.equip_leather', 0.8, 1.3), move(5, 0.9, 0.05), fx(5, 'cloud', 5, 'player', 0.3, 0.02, height=0.2)]
        + sum([[snd(t, 'entity.player.attack.sweep', 0.6, 1.8 + i * 0.1), fx(t, 'crit', 8, 'target', 0.3, 0.2), shake(t, 0.25, 2)]
               for i, t in enumerate((8, 11, 14))], [])
        + [snd(14, 'entity.player.attack.crit', 1.0, 1.2)],
        [('shortsword', 0)])

# ── Broadsword A: Shield Breaker ─────────────────────────────────────────────
# Both hands on the hilt, high over the right shoulder, then a crushing overhead that leaves the
# target staggered for a second.
write('special_shield_breaker', 'Broadsword: Shield Breaker', 26, 28, [
    rest(0),
    k(10, 'EASEOUTSINE',   (-170, 30, 20, 0),  (-160, 40, 10),  (-6, 30, 0),  *ST, -120),
    k(13, 'EASEINOUTSINE', (-175, 32, 22, 0),  (-165, 42, 10),  (-8, 34, 0),  *ST, -125),
    k(16, 'EASEINQUART',   (-55, -5, 0, -2),   (-55, 25, 0),    (26, -6, 0),  *WIDE, -160),
    k(20, 'EASEOUTSINE',   (-50, -5, 0, -1),   (-50, 25, 0),    (28, -6, 0),  *WIDE, -162),
    rest(26),
])
special('shield_breaker', 28,
        [hit(16, 1.0, 'front', 3.5, knockback=0.5, effects=[eff(STAGGER, 20)])],
        [snd(0, 'item.armor.equip_iron', 1.0, 0.9), snd(9, 'entity.player.attack.sweep', 0.6, 0.6),
         snd(16, 'item.shield.break', 1.0, 0.8), snd(16, 'block.anvil.land', 0.5, 0.8),
         fx(16, 'crit', 25, 'target', 0.5, 0.3), fx(16, 'poof', 8, 'target', 0.4, 0.05)] + impact(16, 0.7, 7, 0.8),
        [('broadsword', 0)])

# ── Sabre A: Cavalry Cut ─────────────────────────────────────────────────────
# Sabre held high and back like a rider, then a dash forward through the enemies with a flat cut.
write('special_cavalry_cut', 'Sabre: Cavalry Cut', 24, 26, [
    rest(0),
    k(5,  'EASEOUTSINE',   (-150, 60, 30, 0),  (-50, -20, -20), (6, 30, 0),   *CROUCH, -120),
    k(8,  'EASEINCUBIC',   (-95, -60, -10, -2), (-20, 0, -30),  (20, -30, 0), *LUNGE, -95),
    k(12, 'EASEOUTSINE',   (-90, -80, -15, -1), (-10, 0, -30),  (14, -40, 0), *LUNGE, -95),
    k(18, 'EASEINOUTSINE', (-60, -40, -5, 0),  (-10, 0, -15),   (6, -15, 0),  *ST, -60),
    rest(24),
])
special('cavalry_cut', 26,
        [hit(7, 1.0, 'line', 6.0, knockback=0.4)],
        [snd(0, 'entity.horse.breathe', 0.6, 1.2), snd(3, 'item.armor.equip_chain', 0.8, 1.1), move(6, 1.9, 0.05),
         snd(7, 'entity.player.attack.sweep', 1.0, 1.1), fx(6, 'cloud', 8, 'player', 0.4, 0.03, height=0.1),
         line(7, 'sweep_attack', 1.5, 5.5, 1, 0.1, 0, 1.2), fx(8, 'crit', 15, 'front', 1.0, 0.3, forward=3, height=1.2)]
        + impact(8, 0.4, 4, 1.2),
        [('sabre', 0)])

# ── Rapier A: Hundred Points ─────────────────────────────────────────────────
# Sideways fencing stance, then six thrusts too fast to follow, glittering at the tip; the last is the deep one.
thr = [8, 11, 14, 17, 20, 24]
fr = [rest(0), k(5, 'EASEOUTSINE', (-60, 25, 10, 2), (40, 0, -40), (6, 25, 0), *CROUCH, -70)]
for i, t in enumerate(thr):
    deep = i == len(thr) - 1
    fr.append(k(t, 'EASEINCUBIC', (-90 + (i % 3 - 1) * 8, -4 + (i % 2) * 10, 0, -5 if deep else -3), (40, 0, -40),
                (24 if deep else 18, -22 if deep else -14, 0), *LUNGE, -90))
    if not deep:
        fr.append(k(t + 2, 'EASEOUTSINE', (-75, 15, 5, 0), (40, 0, -40), (12, 10, 0), *CROUCH, -80))
fr += [k(28, 'EASEINOUTSINE', (-60, 0, 3, -1), (14, 0, -18), (8, -8, 0), *ST, -65), rest(32)]
write('special_hundred_points', 'Rapier: Hundred Points', 32, 34, fr)
special('hundred_points', 34,
        [hit(t, 0.14, rng=3.8) for t in thr[:-1]] + [hit(24, 0.30, rng=3.8, knockback=0.4)],
        [snd(0, 'item.armor.equip_leather', 0.8, 1.4)]
        + sum([[snd(t, 'item.trident.hit', 0.5, 1.8 + i * 0.05), fx(t, 'end_rod', 4, 'target', 0.2, 0.05), fx(t, 'crit', 4, 'target', 0.2, 0.15),
                shake(t, 0.15, 2)] for i, t in enumerate(thr[:-1])], [])
        + [snd(24, 'block.amethyst_block.chime', 1.0, 1.6), snd(24, 'entity.player.attack.crit', 1.0, 1.3),
           fx(24, 'firework', 20, 'target', 0.3, 0.15), fx(24, 'end_rod', 12, 'target', 0.3, 0.1), shake(24, 0.4, 4)],
        [('rapier', 0)])

# ── Greatsword A: Earthsplitter ──────────────────────────────────────────────
# Greatsword drawn up high behind the head, brought down into the ground: a crack of heaved earth runs ahead.
write('special_earthsplitter', 'Greatsword: Earthsplitter', 32, 34, [
    two(0),
    k(12, 'EASEOUTSINE',   (-185, -5, 0, 0),   (-182, 25, 0),   (-14, 0, 0),  *ST, -60),
    k(16, 'EASEINOUTSINE', (-190, -5, 0, 0),   (-186, 25, 0),   (-16, 0, 0),  *ST, -55),
    k(19, 'EASEINQUART',   (-40, -5, 0, -1),   (-42, 26, 0),    (34, 0, 0),   *WIDE, -165),
    k(24, 'EASEOUTSINE',   (-38, -5, 0, -1),   (-40, 26, 0),    (34, 0, 0),   *WIDE, -165),
    two(32),
])
special('earthsplitter', 34,
        [hit(19, 1.0, 'line', 7.0, launch=0.7, knockback=0.2)],
        [snd(0, 'item.armor.equip_netherite', 1.0, 0.7), snd(12, 'entity.ravager.roar', 0.4, 1.4),
         snd(19, 'entity.generic.explode', 0.7, 0.8), snd(19, 'item.mace.smash_ground_heavy', 1.0, 0.8),
         heave(19, 4.0, 4.0, 22, 40, 0.9), line(19, 'cloud', 1.0, 7.5, 3, 0.25, 0.04), line(20, 'crit', 1.0, 7.5, 2, 0.2, 0.2)]
        + impact(19, 0.9, 9, 0.7),
        [('greatsword', 0)])

# ── Zweihander A: Halfsword Breach ───────────────────────────────────────────
# The off hand grips the blade halfway down, the point is set at the chest and driven through armour.
write('special_halfsword_breach', 'Zweihander: Halfsword Breach', 26, 28, [
    two(0),
    k(8,  'EASEOUTSINE',   (-60, 30, 10, 2),   (-75, -10, 0, 1), (-4, 30, 0), *CROUCH, -95),
    k(11, 'EASEINOUTSINE', (-62, 32, 10, 2),   (-77, -12, 0, 1), (-4, 34, 0), *CROUCH, -95),
    k(14, 'EASEINCUBIC',   (-88, 0, 0, -4),    (-92, 4, 0, -5),  (26, -20, 0), *LUNGE, -92),
    k(19, 'EASEOUTSINE',   (-86, 0, 0, -4),    (-90, 4, 0, -5),  (26, -20, 0), *LUNGE, -92),
    two(26),
])
special('halfsword_breach', 28,
        [hit(14, 1.0, 'target', 4.2, knockback=0.6, pierce=True)],
        [snd(0, 'item.armor.equip_iron', 1.0, 0.8), snd(8, 'block.grindstone.use', 0.4, 1.6),
         snd(14, 'item.trident.hit', 1.0, 0.7), snd(14, 'block.chain.break', 1.0, 0.8),
         fx(14, 'crit', 20, 'target', 0.25, 0.35), fx(14, 'electric_spark', 15, 'target', 0.2, 0.2)] + impact(14, 0.6, 5, 0.8),
        [('zweihander', 0)])

# ── Katana A: Falling Petals ─────────────────────────────────────────────────
# Hand on the hilt, a blur of six cuts (petals and slash marks, no damage yet), then the blade is
# slowly sheathed and everything lands at once.
cuts = [8, 9, 10, 11, 12, 13]
fr = [rest(0), k(5, 'EASEOUTSINE', (-40, -40, -20, 1), (-40, -30, -10), (10, 30, 0), *CROUCH, -20)]
for i, t in enumerate(cuts):
    side = 1 if i % 2 else -1
    fr.append(k(t, 'LINEAR', (-110 + 15 * (i % 3), 60 * side, 15 * side, -1), (-30, 0, -15), (16, -20 * side, 0), *LUNGE, -100))
fr += [k(16, 'EASEOUTSINE', (-80, -20, -10, 0), (-30, 0, -15), (10, -10, 0), *LUNGE, -95),
       k(22, 'EASEINOUTSINE', (-40, -40, -20, 1), (-40, -30, -10), (4, 10, 0), *ST, -170),
       k(24, 'EASEINCUBIC', (-35, -42, -20, 1), (-40, -32, -10), (2, 8, 0), *ST, -175),
       rest(30)]
write('special_falling_petals', 'Katana: Falling Petals', 30, 32, fr)
special('falling_petals', 32,
        [hit(24, 1.0, 'front', 4.0, knockback=0.3)],
        [snd(0, 'block.cherry_leaves.place', 1.0, 1.0), snd(5, 'item.armor.equip_chain', 0.6, 1.6)]
        + sum([[snd(t, 'entity.player.attack.sweep', 0.5, 1.9), fx(t, 'sweep_attack', 1, 'front', 0.6, 0, forward=1.8, height=1.2),
                fx(t, 'cherry_leaves', 6, 'front', 1.0, 0.05, forward=2.0, height=1.4)] for t in cuts], [])
        + [snd(22, 'item.armor.equip_chain', 0.8, 1.8), snd(24, 'block.amethyst_block.break', 1.0, 1.4),
           snd(24, 'entity.player.attack.crit', 1.0, 1.0), fx(24, 'cherry_leaves', 40, 'front', 1.6, 0.1, forward=2.0, height=1.2),
           fx(24, 'crit', 25, 'target', 0.6, 0.3)] + impact(24, 0.5, 6),
        [('katana', 0)])

# ── Executioner Sword A: Verdict ─────────────────────────────────────────────
# A long, slow raise, a held pause at the top, and the drop. Wounded targets take half again.
write('special_verdict', 'Executioner Sword: Verdict', 36, 38, [
    two(0),
    k(16, 'EASEINOUTSINE', (-185, 0, 0, 0),    (-182, 28, 0),   (-12, 0, 0),  *ST, -50),
    k(24, 'LINEAR',        (-188, 0, 0, 0),    (-185, 28, 0),   (-14, 0, 0),  *ST, -48),
    k(27, 'EASEINQUART',   (-45, 0, 0, -1),    (-47, 28, 0),    (30, 0, 0),   *WIDE, -165),
    k(32, 'EASEOUTSINE',   (-42, 0, 0, -1),    (-44, 28, 0),    (30, 0, 0),   *WIDE, -165),
    two(36),
])
special('verdict', 38,
        [hit(27, 1.0, 'target', 3.8, wounded=1.5, knockback=0.3)],
        [snd(0, 'item.armor.equip_netherite', 1.0, 0.6), snd(8, 'block.bell.resonate', 0.5, 0.6),
         snd(24, 'entity.warden.heartbeat', 1.0, 0.8), snd(27, 'entity.player.attack.knockback', 1.0, 0.5),
         snd(27, 'item.mace.smash_ground', 1.0, 0.7), fx(27, 'crit', 30, 'target', 0.4, 0.3),
         fx(27, 'large_smoke', 8, 'target', 0.4, 0.02)] + impact(27, 1.0, 9, 0.6),
        [('executioner_sword', 0)])

# ── Falchion A: Butcher's Arc ────────────────────────────────────────────────
# Two heavy forward chops, right shoulder then left, putting the weight into each.
write('special_butchers_arc', "Falchion: Butcher's Arc", 26, 28, [
    rest(0),
    k(6,  'EASEOUTSINE',   (-165, 40, 25, 0),  (-30, -10, -20), (-4, 30, 0),  *ST, -130),
    k(10, 'EASEINCUBIC',   (-60, -30, -10, -2), (-10, 0, -20),  (24, -20, 0), *WIDE, -155),
    k(15, 'EASEOUTSINE',   (-170, -40, -25, 0), (-30, -10, -20), (-4, -25, 0), *ST, -130),
    k(19, 'EASEINQUART',   (-55, 25, 10, -2),  (-10, 0, -20),   (28, 15, 0),  *WIDE, -160),
    k(22, 'EASEOUTSINE',   (-52, 25, 10, -1),  (-10, 0, -20),   (28, 15, 0),  *WIDE, -160),
    rest(26),
])
special('butchers_arc', 28,
        [hit(10, 0.4, 'front', 3.5), hit(19, 0.6, 'front', 3.5, knockback=0.5)],
        [snd(0, 'item.armor.equip_iron', 0.8, 1.0), snd(10, 'entity.player.attack.knockback', 1.0, 0.8),
         fx(10, 'crit', 12, 'target', 0.4, 0.3), shake(10, 0.4, 4), snd(19, 'entity.player.attack.strong', 1.0, 0.7),
         snd(19, 'entity.zombie.attack_wooden_door', 0.5, 1.2), fx(19, 'crit', 20, 'target', 0.4, 0.3), shake(19, 0.7, 6)],
        [('falchion', 0)])

# ── Dagger A: Shadow Dance ───────────────────────────────────────────────────
# Vanish in smoke and appear behind the target, then four stabs into its back.
stabs = [8, 11, 14, 17]
fr = [rest(0), k(3, 'EASEOUTSINE', (-20, 20, 15, 1), (-20, -10, -10), (20, 20, 0), *CROUCH, -150)]
for i, t in enumerate(stabs):
    fr.append(k(t, 'EASEINCUBIC', (-100 + (i % 2) * 20, -10 + (i % 2) * 15, 0, -3), (-60, 0, -20), (22, -12, 0), *CROUCH, -170))
    fr.append(k(t + 2, 'EASEOUTSINE', (-60, 10, 5, 0), (-40, 0, -15), (16, 0, 0), *CROUCH, -160))
fr.append(rest(24))
write('special_shadow_dance', 'Dagger: Shadow Dance', 24, 26, fr)
special('shadow_dance', 26,
        [hit(8, 0.2), hit(11, 0.2), hit(14, 0.2), hit(17, 0.4)],
        [snd(1, 'entity.enderman.teleport', 0.6, 1.4), {'tick': 4, 'do': 'behind', 'range': 6.0, 'distance': 1.0},
         fx(5, 'large_smoke', 10, 'player', 0.3, 0.02)]
        + sum([[snd(t, 'entity.player.attack.sweep', 0.5, 2.0), fx(t, 'crit', 6, 'target', 0.2, 0.2), shake(t, 0.2, 2)] for t in stabs], [])
        + [snd(17, 'entity.player.attack.crit', 1.0, 1.1)],
        [('dagger', 0)])

# ── Hunter's Knife A: Hunter's Mark ──────────────────────────────────────────
# A quick marking slash; the target glows and takes extra damage from everything for 5 s.
write('special_hunters_mark', "Hunter's Knife: Hunter's Mark", 18, 20, [
    rest(0),
    k(5,  'EASEOUTSINE',   (-130, 50, 25, 0),  (-30, -10, -15), (4, 25, 0),   *ST, -110),
    k(9,  'EASEINCUBIC',   (-75, -50, -15, -2), (-10, 0, -20),  (18, -25, 0), *LUNGE, -100),
    k(13, 'EASEOUTSINE',   (-70, -55, -15, -1), (-10, 0, -20),  (14, -25, 0), *ST, -100),
    rest(18),
])
special('hunters_mark', 20,
        [hit(9, 1.0, 'target', 4.0, effects=[eff('bromax_battle:marked', 100), eff('minecraft:glowing', 100)])],
        [snd(0, 'item.crossbow.loading_start', 0.6, 1.4), snd(9, 'entity.player.attack.sweep', 0.8, 1.5),
         snd(10, 'entity.experience_orb.pickup', 0.6, 0.5), fx(9, 'damage_indicator', 6, 'target', 0.3, 0.1),
         fx(10, 'enchanted_hit', 15, 'target', 0.4, 0.2), shake(9, 0.3, 3)],
        [('hunters_knife', 0)])

# ── Sai A: Trap and Strike ───────────────────────────────────────────────────
# The off-hand sai catches the enemy's weapon (staggered: it can't attack), the main sai strikes three times.
write('special_trap_and_strike', 'Sai: Trap and Strike', 26, 28, [
    rest(0),
    k(6,  'EASEINCUBIC',   (-40, 20, 10, 0),   (-95, 25, 10, -3), (12, 20, 0), *ST, -40),
    k(9,  'EASEOUTSINE',   (-45, 25, 10, 0),   (-90, 30, 25, -2), (12, 24, 0), *ST, -40),
    k(12, 'EASEINCUBIC',   (-95, -5, 0, -3),   (-90, 30, 25, -2), (18, -10, 0), *LUNGE, -90),
    k(14, 'EASEOUTSINE',   (-60, 10, 0, 0),    (-90, 30, 25, -2), (14, 5, 0),  *LUNGE, -80),
    k(16, 'EASEINCUBIC',   (-100, -15, 0, -3), (-90, 30, 25, -2), (18, -14, 0), *LUNGE, -90),
    k(18, 'EASEOUTSINE',   (-60, 10, 0, 0),    (-90, 30, 25, -2), (14, 5, 0),  *LUNGE, -80),
    k(20, 'EASEINCUBIC',   (-130, 0, 0, -3),   (-60, 20, 15, -1), (22, -16, 0), *LUNGE, -120),
    rest(26),
])
special('trap_and_strike', 28,
        [hit(6, 0.1, effects=[eff(STAGGER, 30)]), hit(12, 0.25), hit(16, 0.25), hit(20, 0.4, knockback=0.4)],
        [snd(6, 'block.chain.hit', 1.0, 1.3), snd(6, 'item.shield.block', 0.8, 1.4), fx(6, 'electric_spark', 12, 'target', 0.3, 0.2),
         shake(6, 0.3, 3)]
        + sum([[snd(t, 'entity.player.attack.sweep', 0.5, 1.8), fx(t, 'crit', 8, 'target', 0.3, 0.2), shake(t, 0.25, 2)] for t in (12, 16)], [])
        + [snd(20, 'entity.player.attack.crit', 1.0, 1.1), fx(20, 'crit', 16, 'target', 0.3, 0.3), shake(20, 0.45, 4)],
        [('sai', 0)])

# ── Stiletto A: Gap Finder ───────────────────────────────────────────────────
# A still moment of aim, then one exact thrust between the plates: ignores armour.
write('special_gap_finder', 'Stiletto: Gap Finder', 20, 22, [
    rest(0),
    k(6,  'EASEOUTSINE',   (-75, 20, 5, 2),    (-60, -10, 0),   (6, 25, 0),   *CROUCH, -85),
    k(10, 'LINEAR',        (-76, 21, 5, 2),    (-62, -10, 0),   (6, 26, 0),   *CROUCH, -85),
    k(12, 'EASEINCUBIC',   (-90, -2, 0, -5),   (30, 0, -25),    (24, -22, 0), *LUNGE, -90),
    k(16, 'EASEOUTSINE',   (-88, -2, 0, -4),   (30, 0, -25),    (24, -22, 0), *LUNGE, -90),
    rest(20),
])
special('gap_finder', 22,
        [hit(12, 1.0, 'target', 3.8, pierce=True)],
        [snd(4, 'block.note_block.hat', 0.6, 1.8), fx(8, 'end_rod', 2, 'weapon', 0.05, 0.0, height=1.4, forward=1.2),
         snd(12, 'item.trident.hit', 0.8, 1.9), snd(12, 'entity.player.attack.crit', 1.0, 1.4),
         fx(12, 'crit', 18, 'target', 0.15, 0.4), shake(12, 0.4, 3)],
        [('stiletto', 0)])

# ── Spear A: Skewer Charge ───────────────────────────────────────────────────
# Spear levelled, three running strides forward, piercing everything in the way.
fr = [two(0, -90), k(4, 'EASEOUTSINE', (-85, 5, 0, 0), (-80, 25, 0, 1), (20, -10, 0), *CROUCH, -90)]
for i, t in enumerate((7, 11, 15)):
    legs = LUNGE if i % 2 == 0 else ((-40, 0, 0), (40, 0, 0))
    fr.append(k(t, 'LINEAR', (-90, 0, 0, -3), (-85, 22, 0, -2), (26, -10, 0), *legs, -90))
fr += [k(20, 'EASEOUTSINE', (-88, 0, 0, -2), (-82, 22, 0, -1), (14, -6, 0), *ST, -90), two(26, -90)]
write('special_skewer_charge', 'Spear: Skewer Charge', 26, 28, fr)
special('skewer_charge', 28,
        [hit(7, 0.3, 'line', 4.0, knockback=0.2), hit(11, 0.3, 'line', 4.0, knockback=0.2), hit(15, 0.4, 'line', 4.0, knockback=0.6)],
        [snd(0, 'entity.horse.gallop', 0.8, 1.2), move(5, 1.0, 0.05), move(9, 1.0, 0.05), move(13, 0.9, 0.05),
         fx(5, 'cloud', 6, 'player', 0.3, 0.02, height=0.1), fx(9, 'cloud', 6, 'player', 0.3, 0.02, height=0.1),
         fx(13, 'cloud', 6, 'player', 0.3, 0.02, height=0.1)]
        + sum([[snd(t, 'item.trident.hit', 0.7, 1.2), fx(t, 'crit', 10, 'front', 0.5, 0.3, forward=2.5, height=1.3), shake(t, 0.3, 3)]
               for t in (7, 11, 15)], []),
        [('spear', 0)])

# ── Trident A: Tidal Thrust ──────────────────────────────────────────────────
# Trident drawn back over the shoulder, then a thrust that sends a pushing wall of water forward.
write('special_tidal_thrust', 'Trident: Tidal Thrust', 24, 26, [
    rest(0),
    k(7,  'EASEOUTSINE',   (-150, 30, 20, 2),  (-60, -10, -10), (-4, 30, 0),  *ST, -150),
    k(10, 'EASEINCUBIC',   (-88, 0, 0, -4),    (-80, 20, 0, -2), (24, -16, 0), *LUNGE, -90),
    k(16, 'EASEOUTSINE',   (-86, 0, 0, -3),    (-78, 20, 0, -2), (22, -16, 0), *LUNGE, -90),
    rest(24),
])
special('tidal_thrust', 26,
        [hit(10, 1.0, 'front', 4.5, knockback=1.3)],
        [snd(0, 'item.trident.return', 1.0, 0.9), snd(7, 'ambient.underwater.enter', 0.6, 1.2),
         snd(10, 'item.trident.riptide_1', 1.0, 1.0), snd(10, 'entity.generic.splash', 1.0, 0.8),
         line(10, 'splash', 1.0, 5.0, 12, 0.4, 0.2, 0.6), line(10, 'bubble_pop', 1.0, 5.0, 6, 0.4, 0.05, 1.0),
         line(12, 'falling_water', 1.5, 5.0, 4, 0.5, 0.0, 1.5)] + impact(10, 0.5, 5, 1.0),
        [('trident', 0)])

# ── Halberd A: Hook and Haul ─────────────────────────────────────────────────
# Reach out with the hook, haul the target in, then chop down with the axe head.
write('special_hook_and_haul', 'Halberd: Hook and Haul', 28, 30, [
    two(0, -90),
    k(6,  'EASEINCUBIC',   (-95, -10, 0, -4),  (-90, 20, 0, -3), (24, 0, 0),   *LUNGE, -90),
    k(10, 'EASEOUTSINE',   (-60, 20, 10, 1),   (-55, 40, 10, 1), (-10, 25, 0), *ST, -70),
    k(15, 'EASEOUTSINE',   (-175, 0, 0, 0),    (-170, 25, 0),   (-10, 5, 0),  *ST, -40),
    k(18, 'EASEINQUART',   (-55, -5, 0, -1),   (-55, 25, 0),    (28, 0, 0),   *WIDE, -150),
    k(22, 'EASEOUTSINE',   (-52, -5, 0, -1),   (-52, 25, 0),    (28, 0, 0),   *WIDE, -150),
    two(28, -90),
])
special('hook_and_haul', 30,
        [hit(7, 0.3, 'target', 5.0, pull=0.9), hit(18, 0.7, 'front', 3.5, knockback=0.3)],
        [snd(0, 'item.armor.equip_iron', 0.8, 0.9), snd(7, 'block.chain.place', 1.0, 0.8), snd(8, 'entity.fishing_bobber.retrieve', 1.0, 0.7),
         fx(7, 'crit', 8, 'target', 0.3, 0.2), shake(7, 0.3, 3), snd(18, 'entity.player.attack.strong', 1.0, 0.8),
         fx(18, 'crit', 20, 'target', 0.4, 0.3), shake(18, 0.6, 6)],
        [('halberd', 0)])

# ── Glaive A: Crescent Moon ──────────────────────────────────────────────────
# A long sweeping cut three-quarters of the way around, the blade leaving a pale arc of light.
write('special_crescent_moon', 'Glaive: Crescent Moon', 26, 28, [
    two(0, -90),
    k(7,  'EASEOUTSINE',   (-80, 70, 20, 0),   (-70, 80, 10),   (6, 80, 0),   *ST, -95),
    k(10, 'EASEINOUTSINE', (-82, 74, 20, 0),   (-72, 84, 10),   (6, 84, 0),   *ST, -95),
    k(13, 'LINEAR',        (-90, -10, 0, -1),  (-80, 30, 0),    (10, -40, 0), *WIDE, -95),
    k(16, 'LINEAR',        (-88, -40, -10, -1), (-80, 20, 0),   (10, -140, 0), *WIDE, -95),
    k(19, 'EASEOUTSINE',   (-85, -50, -15, 0), (-75, 10, 0),    (8, -190, 0), *WIDE, -95),
    k(23, 'EASEINOUTSINE', (-60, -20, -5, 0),  (-50, 20, 0),    (4, -360, 0), *ST, -90),
    two(26, -90),
])
special('crescent_moon', 28,
        [hit(14, 1.0, 'around', 4.2, knockback=0.5)],
        [snd(0, 'item.armor.equip_chain', 0.8, 1.0), trail(10, 9, 'end_rod', 1.4, 1.6, 0.0, 3),
         snd(12, 'entity.player.attack.sweep', 1.0, 0.8), snd(13, 'block.amethyst_block.resonate', 0.8, 1.6),
         ring(14, 'end_rod', 3.2, 36, 0.02, 1.2), ring(14, 'sweep_attack', 2.5, 6, 0, 1.0)] + impact(14, 0.5, 5, 0.9),
        [('glaive', 0)])

# ── Lance A: Joust ───────────────────────────────────────────────────────────
# Lance couched under the arm, a six-block charge that ploughs through anything in the way.
fr = [rest(0, -90), k(3, 'EASEOUTSINE', (-80, 10, 10, 2), (-40, -20, -10), (16, 10, 0), *CROUCH, -90)]
for i, t in enumerate((6, 10, 14, 18)):
    legs = LUNGE if i % 2 == 0 else ((-40, 0, 0), (40, 0, 0))
    fr.append(k(t, 'LINEAR', (-85, 5, 5, -2), (-40, -20, -10), (24, 0, 0), *legs, -90))
fr += [k(22, 'EASEOUTSINE', (-80, 5, 5, -1), (-30, -10, -10), (10, 0, 0), *ST, -90), rest(28, -90)]
write('special_joust', 'Lance: Joust', 28, 30, fr)
special('joust', 30,
        [hit(8, 0.25, 'line', 4.0, knockback=0.4), hit(12, 0.25, 'line', 4.0, knockback=0.4), hit(17, 0.5, 'line', 4.0, knockback=1.2, launch=0.25)],
        [snd(0, 'entity.horse.angry', 0.6, 1.0), move(4, 1.1, 0.05), move(8, 1.1, 0.05), move(12, 1.0, 0.05),
         snd(4, 'entity.horse.gallop', 1.0, 1.0), snd(8, 'entity.horse.gallop', 1.0, 1.1), snd(12, 'entity.horse.gallop', 1.0, 1.2)]
        + [fx(t, 'cloud', 8, 'player', 0.4, 0.03, height=0.1) for t in (4, 8, 12)]
        + [snd(17, 'entity.player.attack.knockback', 1.0, 0.7), snd(17, 'item.trident.hit', 1.0, 0.8),
           fx(17, 'crit', 20, 'front', 0.6, 0.3, forward=2.5, height=1.2)] + impact(17, 0.7, 7, 0.8),
        [('lance', 0)])

# ── Pike A: Hedge of Points ──────────────────────────────────────────────────
# Brace the pike low and planted; for two seconds anything in front that comes close is struck again and again.
fr = [two(0, -90), k(6, 'EASEOUTSINE', (-75, 0, 0, -1), (-72, 24, 0, 0), (20, 0, 0), *CROUCH, -90)]
for t in range(10, 40, 6):
    fr.append(k(t, 'EASEINCUBIC', (-80, 0, 0, -3), (-77, 24, 0, -2), (24, 0, 0), *CROUCH, -90))
    fr.append(k(t + 3, 'EASEOUTSINE', (-75, 0, 0, -1), (-72, 24, 0, 0), (20, 0, 0), *CROUCH, -90))
fr.append(two(46, -90))
write('special_hedge_of_points', 'Pike: Hedge of Points', 46, 48, fr)
jabs = list(range(10, 40, 6)) + [40]
special('hedge_of_points', 48,
        [hit(t, 1 / len(jabs), 'front', 5.0, knockback=0.25) for t in jabs],
        [snd(0, 'item.armor.equip_iron', 1.0, 0.8), snd(6, 'block.wood.place', 1.0, 0.7), fx(6, 'cloud', 6, 'player', 0.4, 0.02, height=0.1)]
        + sum([[snd(t, 'item.trident.hit', 0.5, 1.3), fx(t, 'crit', 8, 'front', 0.6, 0.2, forward=3.5, height=1.0), shake(t, 0.15, 2)] for t in jabs], []),
        [('pike', 0)])

# ── Polearm A: Reaping Wheel ─────────────────────────────────────────────────
# The polearm whirled around the body twice like a wheel, cutting all around.
fr = [two(0, -90), k(5, 'EASEOUTSINE', (-85, 60, 10, 0), (-80, 70, 10), (6, 60, 0), *ST, -95)]
fr += spin(6, 22, 2, (-88, 40, 0, 0), (-80, 60, 0), WIDE, -95, 60)
fr += [two(28, -90)]
write('special_reaping_wheel', 'Polearm: Reaping Wheel', 28, 30, fr)
special('reaping_wheel', 30,
        [hit(12, 0.4, 'around', 4.0), hit(20, 0.6, 'around', 4.0, knockback=0.6)],
        [snd(0, 'item.armor.equip_iron', 0.8, 0.9), trail(6, 16, 'sweep_attack', 1.2, 1.6, 0.0, 1),
         snd(8, 'entity.player.attack.sweep', 1.0, 0.8), snd(16, 'entity.player.attack.sweep', 1.0, 0.9),
         ring(12, 'sweep_attack', 2.8, 8, 0, 1.0), ring(20, 'sweep_attack', 2.8, 8, 0, 1.0), shake(12, 0.4, 4), shake(20, 0.6, 5)],
        [('polearm', 0)])

# ── Mace A: Bell Ringer ──────────────────────────────────────────────────────
# A big wind-up and a crown strike right on the head: a bell rings and the target is dazed.
write('special_bell_ringer', 'Mace: Bell Ringer', 24, 26, [
    rest(0),
    k(8,  'EASEOUTSINE',   (-175, 30, 30, 0),  (-40, -10, -20), (-8, 30, 0),  *ST, -120),
    k(11, 'EASEINOUTSINE', (-178, 32, 30, 0),  (-42, -10, -20), (-10, 34, 0), *ST, -125),
    k(14, 'EASEINQUART',   (-95, -5, 0, -2),   (-20, 0, -25),   (24, -10, 0), *WIDE, -150),
    k(18, 'EASEOUTSINE',   (-92, -5, 0, -1),   (-20, 0, -25),   (24, -10, 0), *WIDE, -150),
    rest(24),
])
special('bell_ringer', 26,
        [hit(14, 1.0, 'target', 3.8, effects=[eff(STAGGER, 30), eff('minecraft:nausea', 80), eff('minecraft:slowness', 60, 1)])],
        [snd(0, 'item.armor.equip_iron', 0.8, 1.0), snd(14, 'block.bell.use', 1.0, 0.9), snd(16, 'block.bell.resonate', 0.8, 1.0),
         snd(14, 'entity.player.attack.knockback', 1.0, 0.8), fx(14, 'crit', 20, 'target', 0.4, 0.3),
         fx(15, 'note', 6, 'target', 0.6, 1.0), fx(18, 'note', 4, 'target', 0.6, 1.0)] + impact(14, 0.7, 7, 0.8),
        [('mace', 0)])

# ── Warhammer A: Crater ──────────────────────────────────────────────────────
# Leap with the hammer over the head and slam down: a ring of earth heaves up and enemies are thrown.
write('special_crater', 'Warhammer: Crater', 30, 32, [
    two(0),
    k(4,  'EASEOUTSINE',   (-180, 0, 0, 0),    (-178, 28, 0),   (-14, 0, 0),  (-30, 0, 0), (-30, 0, 0), -80),
    k(12, 'EASEINOUTSINE', (-190, 0, 0, 0),    (-186, 28, 0),   (-18, 0, 0),  (-50, 0, 0), (-50, 0, 0), -70),
    k(16, 'EASEINQUART',   (-40, 0, 0, -1),    (-42, 28, 0),    (36, 0, 0),   *CROUCH, -170),
    k(22, 'EASEOUTSINE',   (-38, 0, 0, -1),    (-40, 28, 0),    (34, 0, 0),   *CROUCH, -170),
    two(30),
])
special('crater', 32,
        [hit(16, 1.0, 'around', 4.0, launch=0.5, knockback=0.6)],
        [snd(0, 'item.armor.equip_netherite', 1.0, 0.8), move(3, 0.4, 0.75), snd(3, 'entity.player.attack.sweep', 0.6, 0.5),
         heave(16, 0.0, 4.0, 360, 40, 0.9), ring(16, 'cloud', 2.5, 30, 0.12), ring(17, 'poof', 4.0, 30, 0.05),
         snd(16, 'item.mace.smash_ground_heavy', 1.0, 0.8), snd(16, 'entity.generic.explode', 0.6, 0.9)] + impact(16, 1.0, 10, 0.7),
        [('warhammer', 0)])

# ── Hammer A: Anvil Strike ───────────────────────────────────────────────────
# Three ringing smith's blows, sparks flying; the third one stuns.
taps = [8, 14, 20]
fr = [rest(0)]
for i, t in enumerate(taps):
    fr.append(k(t - 4, 'EASEOUTSINE', (-160, 10, 15, 0), (-40, -10, -20), (-4, 15, 0), *ST, -120))
    fr.append(k(t, 'EASEINCUBIC', (-80, -5, 0, -2), (-30, 0, -20), (20 + 6 * i, -5, 0), *WIDE, -150))
fr += [k(24, 'EASEOUTSINE', (-78, -5, 0, -1), (-30, 0, -20), (30, -5, 0), *WIDE, -150), rest(28)]
write('special_anvil_strike', 'Hammer: Anvil Strike', 28, 30, fr)
special('anvil_strike', 30,
        [hit(8, 0.2), hit(14, 0.2), hit(20, 0.6, knockback=0.3, effects=[eff(STAGGER, 40)])],
        sum([[snd(t, 'block.anvil.use', 0.6, 1.2 + 0.15 * i), snd(t, 'block.anvil.land', 0.3, 1.6),
              fx(t, 'electric_spark', 16, 'target', 0.4, 0.3), fx(t, 'lava', 2, 'target', 0.2, 0), shake(t, 0.25 + 0.25 * i, 3 + 2 * i)]
             for i, t in enumerate(taps)], [])
        + [snd(20, 'entity.player.attack.knockback', 1.0, 0.8), fx(21, 'crit', 15, 'target', 0.4, 0.3)],
        [('hammer', 0)])

# ── Flail A: Chain Storm ─────────────────────────────────────────────────────
# Three whirls of the chain overhead, hitting all around, then a crushing slam in front.
fr = [rest(0)]
for i, t in enumerate((4, 8, 12, 16, 20)):
    yaw = (60, -30, -100, 0, 80)[i]
    fr.append(k(t, 'LINEAR', (-175, yaw, 30, 0), (-30, -10, -20), (-6, yaw * 0.2, 0), *ST, -170))
fr += [k(26, 'EASEINQUART', (-60, -10, 0, -2), (-20, 0, -25), (30, -10, 0), *WIDE, -170),
       k(30, 'EASEOUTSINE', (-58, -10, 0, -1), (-20, 0, -25), (30, -10, 0), *WIDE, -170), rest(36)]
write('special_chain_storm', 'Flail: Chain Storm', 36, 38, fr)
special('chain_storm', 38,
        [hit(8, 0.15, 'around', 3.5), hit(13, 0.15, 'around', 3.5), hit(18, 0.15, 'around', 3.5), hit(26, 0.55, 'front', 3.8, knockback=0.6)],
        [snd(0, 'block.chain.place', 1.0, 0.9)]
        + sum([[snd(t, 'block.chain.hit', 0.8, 0.8 + i * 0.1), snd(t, 'entity.player.attack.sweep', 0.6, 0.7 + i * 0.1),
                ring(t, 'sweep_attack', 2.4, 5, 0, 2.2), shake(t, 0.2, 2)] for i, t in enumerate((8, 13, 18))], [])
        + [snd(26, 'item.mace.smash_ground', 1.0, 0.9), fx(26, 'crit', 20, 'target', 0.4, 0.3), fx(26, 'poof', 10, 'front', 0.6, 0.05, forward=2.0)]
        + impact(26, 0.8, 8, 0.8),
        [('flail', 0)])

# ── Greathammer A: Tectonic Slam ─────────────────────────────────────────────
# A huge overhead slam: a cone of earth bursts up in front and throws enemies.
write('special_tectonic_slam', 'Greathammer: Tectonic Slam', 34, 36, [
    two(0),
    k(14, 'EASEOUTSINE',   (-185, 10, 0, 0),   (-182, 32, 0),   (-16, 15, 0), *ST, -60),
    k(17, 'EASEINOUTSINE', (-190, 10, 0, 0),   (-186, 32, 0),   (-18, 18, 0), *ST, -55),
    k(20, 'EASEINQUART',   (-35, -5, 0, -1),   (-38, 26, 0),    (38, -5, 0),  *WIDE, -170),
    k(26, 'EASEOUTSINE',   (-34, -5, 0, -1),   (-36, 26, 0),    (36, -5, 0),  *WIDE, -170),
    two(34),
])
special('tectonic_slam', 36,
        [hit(20, 1.0, 'front', 6.0, launch=0.55, knockback=0.5)],
        [snd(0, 'item.armor.equip_netherite', 1.0, 0.6), snd(14, 'entity.ravager.roar', 0.4, 1.0),
         heave(20, 3.0, 4.0, 70, 45, 1.1), snd(20, 'item.mace.smash_ground_heavy', 1.0, 0.6), snd(20, 'entity.generic.explode', 0.8, 0.7),
         fx(20, 'explosion', 2, 'front', 0.8, 0, forward=3.0), fx(21, 'large_smoke', 20, 'front', 1.6, 0.02, forward=3.5)] + impact(20, 1.0, 12, 0.6),
        [('greathammer', 0)])

# ── Handaxe A: Boomerang Hatchet ─────────────────────────────────────────────
# Throw a spinning copy of the axe: it flies out, hits, and comes back to hit again on the way home.
write('special_boomerang_hatchet', 'Handaxe: Boomerang Hatchet', 24, 26, [
    rest(0),
    k(4,  'EASEOUTSINE',   (-160, 40, 30, 0),  (-50, -20, -20), (-6, 35, 0),  *ST, -130),
    k(7,  'EASEINCUBIC',   (-80, -20, -10, -3), (-10, 0, -30),  (22, -25, 0), *LUNGE, -80),
    k(12, 'EASEOUTSINE',   (-60, -10, 0, 0),   (-10, 0, -20),   (10, -10, 0), *ST, -40),
    k(20, 'EASEINOUTSINE', (-80, 10, 0, -1),   (-20, 0, -15),   (6, 0, 0),    *ST, -60),
    rest(24),
])
special('boomerang_hatchet', 26,
        [hit(11, 0.5, 'target', 7.0), hit(19, 0.5, 'line', 7.0, knockback=0.3)],
        [snd(0, 'item.armor.equip_leather', 0.8, 1.0), snd(7, 'item.trident.throw', 1.0, 1.1),
         {'tick': 7, 'do': 'ghost', 'mode': 'boomerang', 'ticks': 16, 'distance': 6.0, 'height': 1.4},
         snd(11, 'entity.player.attack.strong', 1.0, 1.1), fx(11, 'crit', 12, 'target', 0.4, 0.3), shake(11, 0.3, 3),
         snd(15, 'entity.phantom.flap', 0.8, 1.6), snd(19, 'entity.player.attack.sweep', 1.0, 1.2), fx(19, 'crit', 12, 'target', 0.4, 0.3)],
        [('handaxe', 0)])

# ── Battleaxe A: Berserker Whirl ─────────────────────────────────────────────
# Three furious spins, axe held out, driving forward into the crowd.
fr = [rest(0), k(3, 'EASEOUTSINE', (-80, 70, 20, 0), (-30, -40, -20), (8, 40, 0), *ST, -95)]
fr += spin(4, 22, 3, (-88, 75, 10, 0), (-30, -50, -20), WIDE, -95, 40)
fr += [rest(28)]
write('special_berserker_whirl', 'Battleaxe: Berserker Whirl', 28, 30, fr)
special('berserker_whirl', 30,
        [hit(8, 0.3, 'around', 3.5), hit(14, 0.3, 'around', 3.5), hit(20, 0.4, 'around', 3.5, knockback=0.6)],
        [snd(0, 'entity.ravager.roar', 0.4, 1.6), move(4, 0.5), move(10, 0.5), move(16, 0.5)]
        + sum([[snd(t, 'entity.player.attack.sweep', 1.0, 0.7 + i * 0.1), ring(t, 'sweep_attack', 2.2, 6, 0, 1.0),
                fx(t, 'crit', 10, 'player', 1.2, 0.2), shake(t, 0.3 + i * 0.15, 3)] for i, t in enumerate((8, 14, 20))], []),
        [('battleaxe', 0)])

# ── Cleaver A: Mincemeat ─────────────────────────────────────────────────────
# Six fast butcher's chops on one target, the last one heavy.
chops = [6, 9, 12, 15, 18, 22]
fr = [rest(0)]
for i, t in enumerate(chops):
    fr.append(k(t - 2, 'EASEOUTSINE', (-150, 15 - 10 * (i % 2), 15, 0), (-30, -10, -20), (0, 10, 0), *ST, -130))
    fr.append(k(t, 'EASEINCUBIC', (-75, -5 + 10 * (i % 2), 0, -2), (-20, 0, -20), (20 + (8 if i == 5 else 0), -5, 0), *WIDE, -150))
fr += [rest(28)]
write('special_mincemeat', 'Cleaver: Mincemeat', 28, 30, fr)
special('mincemeat', 30,
        [hit(t, 0.13) for t in chops[:-1]] + [hit(22, 0.35, knockback=0.4)],
        sum([[snd(t, 'entity.zombie.attack_wooden_door', 0.3, 1.5 + 0.05 * i), snd(t, 'entity.player.attack.sweep', 0.4, 1.6),
              fx(t, 'crit', 6, 'target', 0.3, 0.2), shake(t, 0.2, 2)] for i, t in enumerate(chops[:-1])], [])
        + [snd(22, 'entity.player.attack.strong', 1.0, 0.8), snd(22, 'entity.zombie.attack_wooden_door', 0.6, 1.0),
           fx(22, 'crit', 20, 'target', 0.4, 0.3), shake(22, 0.6, 5)],
        [('cleaver', 0)])

# ── Lumberaxe A: Timber! ─────────────────────────────────────────────────────
# A felling swing, then a ghostly log topples onto the area in front.
write('special_timber', 'Lumberaxe: Timber!', 32, 34, [
    two(0),
    k(7,  'EASEOUTSINE',   (-90, 80, 20, 0),   (-80, 90, 10),   (6, 70, 0),   *ST, -95),
    k(11, 'EASEINCUBIC',   (-90, -30, -10, -1), (-85, 10, 0),   (16, -40, 0), *WIDE, -95),
    k(16, 'EASEOUTSINE',   (-80, -40, -10, 0), (-75, 0, 0),     (10, -45, 0), *WIDE, -95),
    k(24, 'EASEINOUTSINE', (-50, 0, 0, 0),     (-50, 30, 0),    (-6, 0, 0),   *ST, -20),
    two(32),
])
special('timber', 34,
        [hit(11, 0.4, 'front', 3.5), hit(27, 0.6, 'front', 4.5, knockback=0.2, effects=[eff(STAGGER, 20)])],
        [snd(0, 'item.axe.strip', 1.0, 0.8), snd(11, 'item.axe.strip', 1.0, 0.6), snd(11, 'block.wood.break', 1.0, 0.7),
         fx(11, 'crit', 12, 'target', 0.4, 0.3), shake(11, 0.4, 4),
         {'tick': 13, 'do': 'ghost', 'mode': 'fall', 'block': 'minecraft:oak_log', 'ticks': 14, 'distance': 3.0, 'height': 5.0},
         snd(14, 'block.wood.hit', 1.0, 0.5), snd(20, 'block.wood.break', 1.0, 0.5),
         snd(27, 'entity.generic.explode', 0.5, 1.2), snd(27, 'block.wood.fall', 1.0, 0.5),
         fx(27, 'poof', 15, 'front', 1.0, 0.05, forward=3.0)] + impact(27, 0.8, 8, 0.6),
        [('lumberaxe', 0)])

# ── Greataxe A: Reaving Spin ─────────────────────────────────────────────────
# One huge full spin with the greataxe held at arm's length, leaving a trail.
fr = [two(0), k(6, 'EASEOUTSINE', (-85, 70, 10, 0), (-80, 80, 10), (8, 70, 0), *ST, -95)]
fr += spin(8, 18, 1, (-90, 40, 0, 0), (-85, 60, 0), WIDE, -95, 70)
fr += [two(26)]
write('special_reaving_spin', 'Greataxe: Reaving Spin', 26, 28, fr)
special('reaving_spin', 28,
        [hit(13, 1.0, 'around', 4.2, knockback=0.7)],
        [snd(0, 'item.armor.equip_netherite', 0.8, 0.8), trail(8, 10, 'crit', 1.3, 1.8, 0.0, 3),
         snd(9, 'entity.player.attack.sweep', 1.0, 0.6), ring(13, 'sweep_attack', 3.0, 8, 0, 1.0),
         ring(13, 'crit', 3.2, 30, 0.1, 1.2)] + impact(13, 0.7, 6, 0.7),
        [('greataxe', 0)])

# ── Twinblades A: Blade Tornado ──────────────────────────────────────────────
# The twinblade spun like a propeller while turning, travelling forward and hitting all around.
fr = [two(0, -90), k(3, 'EASEOUTSINE', (-90, 40, 0, 0), (-85, -20, 0), (6, 30, 0), *ST, -90)]
fr += spin(4, 20, 2, (-92, 0, 0, -1), (-88, 30, 0, -1), WIDE, -90, 30)
fr += [two(26, -90)]
write('special_blade_tornado', 'Twinblades: Blade Tornado', 26, 28, fr)
tor = [6, 9, 12, 15, 18]
special('blade_tornado', 28,
        [hit(t, 0.2, 'around', 3.2, knockback=0.15) for t in tor],
        [snd(0, 'item.armor.equip_chain', 0.8, 1.2), move(4, 0.45), move(10, 0.45), move(16, 0.45),
         trail(4, 16, 'sweep_attack', 1.3, 1.2, 0.0, 1)]
        + sum([[snd(t, 'entity.player.attack.sweep', 0.7, 1.2 + 0.08 * i), fx(t, 'crit', 8, 'player', 1.0, 0.2), shake(t, 0.2, 2)]
               for i, t in enumerate(tor)], []),
        [('twinblades', 0)])

# ── Scythe A: Grim Harvest ───────────────────────────────────────────────────
# Scythe drawn far back, then a slow full reap around the body that drags enemies in, souls rising.
fr = [two(0), k(10, 'EASEOUTSINE', (-100, 80, 20, 0), (-90, 90, 10), (6, 90, 0), *ST, -150)]
fr += spin(12, 22, 1, (-95, 20, 0, 0), (-90, 40, 0), WIDE, -150, 90)
fr += [two(30)]
write('special_grim_harvest', 'Scythe: Grim Harvest', 30, 32, fr)
special('grim_harvest', 32,
        [hit(16, 1.0, 'around', 5.0, pull=0.8)],
        [snd(0, 'particle.soul_escape', 1.0, 0.6), snd(6, 'entity.wither.ambient', 0.3, 1.6),
         trail(4, 8, 'soul', 1.2, 0.6, 0.3, 1), trail(12, 10, 'soul_fire_flame', 1.3, 1.8, 0.0, 2),
         snd(14, 'entity.player.attack.sweep', 1.0, 0.5), ring(16, 'sweep_attack', 3.5, 10, 0, 1.0), ring(16, 'soul', 3.5, 30, 0.05, 0.6),
         snd(16, 'entity.vex.charge', 0.8, 0.7), ring(18, 'soul', 2.0, 20, 0.03, 0.4)] + impact(16, 0.6, 6, 0.7),
        [('scythe', 0)])

# ── Gauntlets A: Hundred Fists ───────────────────────────────────────────────
# Eight rapid alternating punches, then a rising uppercut that launches.
punches = [6, 8, 10, 12, 14, 16, 18, 20]
fr = [k(0, 'EASEINOUTSINE', (-40, 10, 10, 0), (-40, -10, -10, 0), (0, 0, 0), *ST, -20),
      k(4, 'EASEOUTSINE', (-70, 20, 0, 1), (-70, -20, 0, 1), (10, 0, 0), *CROUCH, -20)]
for i, t in enumerate(punches):
    if i % 2 == 0:
        fr.append(k(t, 'EASEINCUBIC', (-90, 0, 0, -4), (-60, -25, 0, 1), (16, -15, 0), *CROUCH, -20))
    else:
        fr.append(k(t, 'EASEINCUBIC', (-60, 25, 0, 1), (-90, 0, 0, -4), (16, 15, 0), *CROUCH, -20))
fr += [k(23, 'EASEOUTSINE', (-30, 30, 10, 1), (-60, -20, 0), (24, 20, 0), *CROUCH, -20),
       k(26, 'EASEINCUBIC', (-175, -10, 0, -1), (-50, -20, 0), (-12, -20, 0), (-20, 0, 0), (10, 0, 0), -20),
       k(30, 'EASEOUTSINE', (-170, -10, 0, 0), (-50, -20, 0), (-10, -15, 0), *ST, -20),
       k(34, 'EASEINOUTSINE', (-40, 10, 10, 0), (-40, -10, -10, 0), (0, 0, 0), *ST, -20)]
write('special_hundred_fists', 'Gauntlets: Hundred Fists', 34, 36, fr)
special('hundred_fists', 36,
        [hit(t, 0.08, rng=3.0) for t in punches] + [hit(26, 0.36, rng=3.2, launch=0.75)],
        [snd(0, 'item.armor.equip_iron', 0.8, 1.2)]
        + sum([[snd(t, 'entity.player.attack.weak', 0.6, 1.4 + 0.05 * i), fx(t, 'crit', 4, 'target', 0.25, 0.2), shake(t, 0.12, 2)]
               for i, t in enumerate(punches)], [])
        + [snd(26, 'entity.player.attack.knockback', 1.0, 0.9), snd(26, 'entity.breeze.wind_burst', 0.6, 1.2),
           fx(26, 'gust', 1, 'target', 0, 0), fx(26, 'crit', 20, 'target', 0.4, 0.4)] + impact(26, 0.7, 6, 0.9),
        [('gauntlets', 0)])

# ── Claw A: Rending Frenzy ───────────────────────────────────────────────────
# Six alternating rakes, each leaving claw marks, the last a double rake.
rakes = [6, 9, 12, 15, 18, 22]
fr = [k(0, 'EASEINOUTSINE', (-40, 10, 10, 0), (-40, -10, -10, 0), (0, 0, 0), *ST, -20)]
for i, t in enumerate(rakes):
    if i == 5:
        fr.append(k(t - 2, 'EASEOUTSINE', (-170, 30, 20, 0), (-170, -30, -20, 0), (-8, 0, 0), *ST, -20))
        fr.append(k(t, 'EASEINCUBIC', (-60, -20, 0, -2), (-60, 20, 0, -2), (26, 0, 0), *WIDE, -20))
    elif i % 2 == 0:
        fr.append(k(t - 2, 'EASEOUTSINE', (-150, 50, 25, 0), (-40, -10, -10), (0, 20, 0), *ST, -20))
        fr.append(k(t, 'EASEINCUBIC', (-70, -40, -10, -2), (-40, -10, -10), (18, -15, 0), *WIDE, -20))
    else:
        fr.append(k(t - 2, 'EASEOUTSINE', (-40, 10, 10), (-150, -50, -25, 0), (0, -20, 0), *ST, -20))
        fr.append(k(t, 'EASEINCUBIC', (-40, 10, 10), (-70, 40, 10, -2), (18, 15, 0), *WIDE, -20))
fr += [k(28, 'EASEINOUTSINE', (-40, 10, 10, 0), (-40, -10, -10, 0), (0, 0, 0), *ST, -20)]
write('special_rending_frenzy', 'Claw: Rending Frenzy', 28, 30, fr)
special('rending_frenzy', 30,
        [hit(t, 0.13, rng=3.2) for t in rakes[:-1]] + [hit(22, 0.35, 'front', 3.2, knockback=0.4)],
        [snd(0, 'entity.cat.hiss', 0.6, 0.8)]
        + sum([[snd(t, 'entity.player.attack.sweep', 0.5, 1.7), fx(t, 'damage_indicator', 4, 'target', 0.3, 0.1),
                fx(t, 'sweep_attack', 1, 'target', 0.1, 0), shake(t, 0.2, 2)] for t in rakes[:-1]], [])
        + [snd(22, 'entity.ravager.attack', 0.8, 1.4), fx(22, 'sweep_attack', 3, 'target', 0.4, 0), fx(22, 'crit', 20, 'target', 0.4, 0.3),
           shake(22, 0.6, 5)],
        [('claw', 0)])

# ── Nunchaku A: Dragon Spin ──────────────────────────────────────────────────
# The nunchaku whirled all around the body, ten blurring strikes on everything close.
fr = [rest(0), k(3, 'EASEOUTSINE', (-120, 40, 20, 0), (-60, -30, -10), (4, 20, 0), *ST, -150)]
for i in range(10):
    t = 6 + 2 * i
    fr.append(k(t, 'LINEAR', (-90 - 70 * (i % 2), (60, -60, 20, -20)[i % 4], 20, 0), (-60, -30 + 20 * (i % 2), -10),
                (8, (40, -40, 10, -10)[i % 4], 0), *ST, -150 + 40 * (i % 2)))
fr += [k(26, 'EASEOUTSINE', (-70, 20, 10, 0), (-40, -20, -10), (6, 0, 0), *ST, -60), rest(30)]
write('special_dragon_spin', 'Nunchaku: Dragon Spin', 30, 32, fr)
whirl = [6 + 2 * i for i in range(10)]
special('dragon_spin', 32,
        [hit(t, 0.1, 'around', 3.0) for t in whirl],
        [snd(0, 'block.chain.place', 0.8, 1.4)]
        + sum([[snd(t, 'entity.player.attack.weak', 0.5, 1.5 + 0.04 * i), fx(t, 'crit', 5, 'player', 1.0, 0.2)] for i, t in enumerate(whirl)], [])
        + [snd(6, 'entity.ender_dragon.flap', 0.4, 1.8), snd(16, 'entity.ender_dragon.flap', 0.4, 2.0), ring(24, 'sweep_attack', 2.0, 6, 0, 1.0),
           shake(24, 0.4, 4)],
        [('nunchaku', 0)])

# ── Quarterstaff A: Spinning Wall ────────────────────────────────────────────
# The staff spun fast in front like a wheel: arrows bounce off for 1.5 s and anything close gets struck.
fr = [two(0, -90)]
for i, t in enumerate(range(4, 30, 3)):
    fr.append(k(t, 'LINEAR', (-90, 20 * (1 if i % 2 else -1), 0, -1), (-90, 30 - 20 * (1 if i % 2 else -1), 0, -1),
                (8, 10 * (1 if i % 2 else -1), 0), *ST, -90 + (90 if i % 2 else -90)))
fr += [two(34, -90)]
write('special_spinning_wall', 'Quarterstaff: Spinning Wall', 34, 36, fr)
wall = [8, 14, 20, 26]
special('spinning_wall', 36,
        [hit(t, 0.25, 'around', 3.0) for t in wall[:-1]] + [hit(wall[-1], 0.25, 'around', 3.0, knockback=0.6)],
        [snd(0, 'item.armor.equip_leather', 1.0, 1.0), {'tick': 4, 'do': 'deflect', 'ticks': 30},
         trail(4, 26, 'sweep_attack', 1.3, 1.0, 0.0, 1)]
        + sum([[snd(t, 'entity.player.attack.sweep', 0.6, 1.3), snd(t, 'block.wood.hit', 0.6, 1.2), fx(t, 'crit', 8, 'front', 0.6, 0.2, forward=1.5, height=1.3),
                shake(t, 0.2, 2)] for t in wall], []),
        [('quarterstaff', 0)])

# ── Whip A: Lash Pull ────────────────────────────────────────────────────────
# A long lash snaps around a target up to 8 blocks away and yanks it right up to you.
write('special_lash_pull', 'Whip: Lash Pull', 20, 22, [
    rest(0),
    k(5,  'EASEOUTSINE',   (-170, 40, 25, 0),  (-40, -10, -20), (-6, 30, 0),  *ST, -150),
    k(8,  'EASEINCUBIC',   (-90, -10, 0, -3),  (-20, 0, -25),   (18, -15, 0), *LUNGE, -90),
    k(12, 'EASEOUTSINE',   (-30, 30, 20, 2),   (-30, -10, -20), (-14, 25, 0), *ST, -30),
    rest(20),
])
special('lash_pull', 22,
        [hit(9, 1.0, 'target', 8.0, pull=1.4, effects=[eff('minecraft:slowness', 40, 1)])],
        [snd(0, 'item.armor.equip_leather', 0.8, 0.9), snd(8, 'entity.player.attack.sweep', 0.6, 1.4),
         snd(9, 'entity.firework_rocket.blast', 1.0, 1.6), snd(9, 'entity.fishing_bobber.retrieve', 1.0, 0.8),
         fx(9, 'crit', 12, 'target', 0.3, 0.3), shake(9, 0.4, 3), snd(12, 'entity.fishing_bobber.throw', 1.0, 0.6)],
        [('whip', 0)])

# ── Staff A: Arcane Slam ─────────────────────────────────────────────────────
# The staff raised in both hands and driven into the ground: an arcane shockwave rolls outward.
write('special_arcane_slam', 'Staff: Arcane Slam', 26, 28, [
    two(0, -10),
    k(9,  'EASEOUTSINE',   (-175, 0, 0, 0),    (-172, 28, 0),   (-10, 0, 0),  *ST, -10),
    k(12, 'EASEINOUTSINE', (-178, 0, 0, 0),    (-175, 28, 0),   (-12, 0, 0),  *ST, -10),
    k(14, 'EASEINQUART',   (-50, 0, 0, -1),    (-52, 28, 0),    (24, 0, 0),   *CROUCH, -10),
    k(20, 'EASEOUTSINE',   (-48, 0, 0, -1),    (-50, 28, 0),    (22, 0, 0),   *CROUCH, -10),
    two(26, -10),
])
special('arcane_slam', 28,
        [hit(14, 1.0, 'around', 4.5, knockback=0.9, launch=0.2)],
        [snd(0, 'block.enchantment_table.use', 1.0, 0.9), trail(4, 10, 'enchant', 2.8, 0.4, 0.3, 4),
         snd(14, 'entity.illusioner.cast_spell', 1.0, 0.8), snd(14, 'entity.breeze.wind_burst', 0.8, 0.8),
         ring(14, 'witch', 2.0, 24, 0.1), ring(15, 'enchant', 3.0, 30, 0.3), ring(16, 'end_rod', 4.0, 36, 0.02, 0.4)]
        + impact(14, 0.6, 6, 0.9),
        [('staff', 0)])

# player-facing names
_lang = f'{A}/lang/en_us.json'
_names = {
    'riposte_rush': 'Riposte Rush', 'shield_breaker': 'Shield Breaker', 'cavalry_cut': 'Cavalry Cut', 'hundred_points': 'Hundred Points',
    'earthsplitter': 'Earthsplitter', 'halfsword_breach': 'Halfsword Breach', 'falling_petals': 'Falling Petals', 'verdict': 'Verdict',
    'butchers_arc': "Butcher's Arc", 'shadow_dance': 'Shadow Dance', 'hunters_mark': "Hunter's Mark", 'trap_and_strike': 'Trap and Strike',
    'gap_finder': 'Gap Finder', 'skewer_charge': 'Skewer Charge', 'tidal_thrust': 'Tidal Thrust', 'hook_and_haul': 'Hook and Haul',
    'crescent_moon': 'Crescent Moon', 'joust': 'Joust', 'hedge_of_points': 'Hedge of Points', 'reaping_wheel': 'Reaping Wheel',
    'bell_ringer': 'Bell Ringer', 'crater': 'Crater', 'anvil_strike': 'Anvil Strike', 'chain_storm': 'Chain Storm',
    'tectonic_slam': 'Tectonic Slam', 'boomerang_hatchet': 'Boomerang Hatchet', 'berserker_whirl': 'Berserker Whirl',
    'mincemeat': 'Mincemeat', 'timber': 'Timber!', 'reaving_spin': 'Reaving Spin', 'blade_tornado': 'Blade Tornado',
    'grim_harvest': 'Grim Harvest', 'hundred_fists': 'Hundred Fists', 'rending_frenzy': 'Rending Frenzy', 'dragon_spin': 'Dragon Spin',
    'spinning_wall': 'Spinning Wall', 'lash_pull': 'Lash Pull', 'arcane_slam': 'Arcane Slam',
}
_j = json.load(open(_lang))
for _k, _v in _names.items():
    _j[f'special.bromax_battle.{_k}'] = _v
json.dump(_j, open(_lang, 'w'), indent=2, ensure_ascii=False)
open(_lang, 'a').write('\n')
