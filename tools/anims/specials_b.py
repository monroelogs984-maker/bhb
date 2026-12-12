# Type B specials (run after specials_a.py, which defines k/rest/two/spin/hit/eff/ring/line/move/trail/heave/impact).

SLOW = 'minecraft:slowness'

def ghost(t, mode, ticks, dist, h=1.3, **kw): return dict(tick=t, do='ghost', mode=mode, ticks=ticks, distance=dist, height=h, **kw)
def bolt(t, at='target', **kw): return dict(tick=t, do='lightning', at=at, **kw)

def thrust_frames(t0, times, item=-90, two_handed=False, deep_last=True):
    """Quick thrusts at the given ticks, recoiling between them."""
    la_in = (-85, 22, 0, -2) if two_handed else (40, 0, -40)
    la_out = (-80, 22, 0, 0) if two_handed else (40, 0, -40)
    fr = []
    for i, t in enumerate(times):
        deep = deep_last and i == len(times) - 1
        fr.append(k(t, 'EASEINCUBIC', (-90 + (i % 3 - 1) * 6, -4 + (i % 2) * 8, 0, -5 if deep else -3), la_in,
                    (24 if deep else 16, -18 if deep else -10, 0), *LUNGE, item))
        if not deep:
            fr.append(k(t + 1 if times[min(i + 1, len(times) - 1)] - t <= 2 else t + 2, 'EASEOUTSINE', (-75, 12, 5, 0), la_out,
                        (10, 6, 0), *CROUCH, item))
    return fr

def strikes(times, part, n=6, pitch=1.6, s=0.2, at='target'):
    return sum([[snd(t, 'entity.player.attack.sweep', 0.5, pitch + 0.04 * i), fx(t, part, n, at, 0.3, 0.2), shake(t, s, 2)]
                for i, t in enumerate(times)], [])


# ── Shortsword B: Spinning Edge ──────────────────────────────────────────────
fr = [rest(0), k(4, 'EASEOUTSINE', (-80, 60, 15, 0), (-30, -30, -15), (6, 50, 0), *ST, -95)]
fr += spin(6, 14, 1, (-90, 60, 0, 0), (-30, -40, -15), WIDE, -95, 50)
fr += [rest(20)]
write('special_spinning_edge', 'Shortsword: Spinning Edge', 20, 22, fr)
special('spinning_edge', 22,
        [hit(10, 1.0, 'around', 3.5, knockback=0.4)],
        [snd(0, 'item.armor.equip_leather', 0.8, 1.2), snd(7, 'entity.player.attack.sweep', 1.0, 1.1),
         ring(10, 'sweep_attack', 2.2, 8, 0, 1.0), ring(10, 'crit', 2.4, 24, 0.1, 1.1)] + impact(10, 0.4, 4, 1.1),
        [('shortsword', 1)])

# ── Longsword B: Rising Dragon ───────────────────────────────────────────────
write('special_rising_dragon', 'Longsword: Rising Dragon', 30, 32, [
    rest(0),
    k(5,  'EASEOUTSINE',   (-20, 10, 5, 0),    (-20, 20, 0),    (24, 10, 0),  *CROUCH, -160),
    k(9,  'EASEINCUBIC',   (-185, 0, 0, 0),    (-175, 25, 0),   (-14, 0, 0),  (-20, 0, 0), (-20, 0, 0), -60),
    k(14, 'EASEOUTSINE',   (-190, 0, 0, 0),    (-180, 25, 0),   (-16, 0, 0),  (-30, 0, 0), (-30, 0, 0), -55),
    k(18, 'EASEINQUART',   (-45, 0, 0, -1),    (-47, 28, 0),    (32, 0, 0),   *WIDE, -165),
    k(23, 'EASEOUTSINE',   (-42, 0, 0, -1),    (-44, 28, 0),    (30, 0, 0),   *WIDE, -165),
    rest(30),
])
special('rising_dragon', 32,
        [hit(9, 0.4, 'target', 3.5, launch=0.8), hit(18, 0.6, 'front', 3.8, knockback=0.3)],
        [snd(0, 'item.armor.equip_iron', 0.8, 1.0), snd(9, 'entity.player.attack.sweep', 1.0, 0.8), move(9, 0.2, 0.55),
         trail(9, 6, 'end_rod', 2.6, 0.5, 0.3, 2), fx(9, 'crit', 15, 'target', 0.4, 0.3), shake(9, 0.4, 4),
         snd(18, 'entity.player.attack.strong', 1.0, 0.8), fx(18, 'sweep_attack', 2, 'front', 0.4, 0, forward=1.6, height=0.8)]
        + impact(18, 0.7, 7, 0.8),
        [('longsword', 1)])

# ── Broadsword B: Pommel and Cut ─────────────────────────────────────────────
write('special_pommel_and_cut', 'Broadsword: Pommel and Cut', 24, 26, [
    rest(0),
    k(5,  'EASEINCUBIC',   (-100, -5, 0, -3),  (-30, 0, -20),   (18, -10, 0), *LUNGE, 30),
    k(9,  'EASEOUTSINE',   (-160, 50, 30, 0),  (-30, -10, -20), (-4, 35, 0),  *ST, -130),
    k(13, 'EASEINCUBIC',   (-70, -50, -15, -2), (-10, 0, -25),  (24, -30, 0), *WIDE, -100),
    k(17, 'EASEOUTSINE',   (-65, -55, -15, -1), (-10, 0, -25),  (20, -30, 0), *WIDE, -100),
    rest(24),
])
special('pommel_and_cut', 26,
        [hit(5, 0.3, 'target', 3.0, effects=[eff(STAGGER, 15)]), hit(13, 0.7, 'front', 3.5, knockback=0.9)],
        [snd(5, 'block.anvil.land', 0.4, 1.4), snd(5, 'entity.player.attack.knockback', 0.8, 1.2), fx(5, 'crit', 10, 'target', 0.3, 0.2),
         shake(5, 0.4, 3), snd(13, 'entity.player.attack.sweep', 1.0, 0.9), fx(13, 'sweep_attack', 2, 'front', 0.4, 0, forward=1.6, height=1.0)]
        + impact(13, 0.6, 5, 0.9),
        [('broadsword', 1)])

# ── Sabre B: Feint and Flurry ────────────────────────────────────────────────
write('special_feint_and_flurry', 'Sabre: Feint and Flurry', 28, 30, [
    rest(0),
    k(5,  'EASEOUTSINE',   (-150, 50, 25, 0),  (-40, -10, -15), (0, 30, 0),   *ST, -120),
    k(8,  'EASEOUTSINE',   (-100, 20, 10, 0),  (-40, -10, -15), (8, 10, 0),   *ST, -90),
    k(10, 'EASEOUTSINE',   (-150, -50, -25, 0), (-40, -10, -15), (0, -30, 0), *ST, -120),
    k(13, 'EASEINCUBIC',   (-70, 50, 15, -2),  (-10, 0, -25),   (20, 25, 0),  *LUNGE, -100),
    k(15, 'EASEOUTSINE',   (-160, 30, 25, 0),  (-20, 0, -25),   (0, 20, 0),   *LUNGE, -130),
    k(18, 'EASEINCUBIC',   (-60, -40, -10, -2), (-10, 0, -25),  (22, -25, 0), *LUNGE, -100),
    k(20, 'EASEOUTSINE',   (-120, 0, 0, 0),    (-20, 0, -25),   (4, 0, 0),    *LUNGE, -100),
    k(22, 'EASEINCUBIC',   (-92, -4, 0, -4),   (30, 0, -30),    (24, -18, 0), *LUNGE, -90),
    rest(28),
])
special('feint_and_flurry', 30,
        [hit(13, 0.3), hit(18, 0.3), hit(22, 0.4, knockback=0.4)],
        [snd(5, 'item.armor.equip_chain', 0.6, 1.4), snd(8, 'entity.player.attack.nodamage', 0.8, 1.3), fx(9, 'poof', 4, 'front', 0.3, 0.02, forward=1.4, height=1.4)]
        + strikes([13, 18, 22], 'crit', 10, 1.4, 0.3) + [snd(22, 'entity.player.attack.crit', 1.0, 1.1)],
        [('sabre', 1)])

# ── Greatsword B: Cyclone ────────────────────────────────────────────────────
fr = [two(0), k(5, 'EASEOUTSINE', (-88, 70, 10, 0), (-82, 80, 10), (8, 70, 0), *ST, -95)]
fr += spin(6, 26, 2, (-92, 40, 0, 0), (-86, 60, 0), WIDE, -95, 70)
fr += [two(32)]
write('special_cyclone', 'Greatsword: Cyclone', 32, 34, fr)
special('cyclone', 34,
        [hit(12, 0.4, 'around', 4.5, pull=0.5), hit(22, 0.6, 'around', 4.5, pull=0.6)],
        [snd(0, 'item.armor.equip_netherite', 0.8, 0.8), trail(6, 20, 'cloud', 1.3, 1.8, 0.0, 2), snd(6, 'entity.breeze.idle_ground', 0.8, 0.6),
         snd(10, 'entity.player.attack.sweep', 1.0, 0.6), snd(20, 'entity.player.attack.sweep', 1.0, 0.7),
         ring(12, 'cloud', 3.5, 30, -0.15, 0.6), ring(22, 'cloud', 3.5, 30, -0.15, 0.6), ring(22, 'sweep_attack', 3.0, 8, 0, 1.0),
         shake(12, 0.4, 4), shake(22, 0.7, 6)],
        [('greatsword', 1)])

# ── Zweihander B: Storm of Wrath ─────────────────────────────────────────────
fr = [two(0)]
for i, t in enumerate((8, 16, 24)):
    s = 1 if i % 2 == 0 else -1
    fr.append(k(t - 4, 'EASEOUTSINE', (-185, 40 * s, 20 * s, 0), (-180, 25 + 30 * s, 0), (-10, 35 * s, 0), *ST, -60))
    fr.append(k(t, 'EASEINQUART', (-50, -40 * s, -15 * s, -1), (-52, 25 - 30 * s, 0), (30, -30 * s, 0), *WIDE, -165))
fr += [two(32)]
write('special_storm_of_wrath', 'Zweihander: Storm of Wrath', 32, 34, fr)
special('storm_of_wrath', 34,
        [hit(8, 0.3, 'front', 4.0), hit(16, 0.3, 'front', 4.0), hit(24, 0.4, 'front', 4.0, knockback=0.7)],
        sum([[snd(t, 'entity.player.attack.sweep', 1.0, 0.6 + 0.08 * i), snd(t, 'entity.player.attack.strong', 0.8, 0.7),
              fx(t, 'sweep_attack', 2, 'front', 0.6, 0, forward=1.8, height=1.0), shake(t, 0.4 + 0.2 * i, 5)] for i, t in enumerate((8, 16, 24))], [])
        + [snd(24, 'entity.lightning_bolt.thunder', 0.3, 1.6)],
        [('zweihander', 1)])

# ── Katana B: Iaido Dash ─────────────────────────────────────────────────────
write('special_iaido_dash', 'Katana: Iaido Dash', 30, 32, [
    rest(0),
    k(5,  'EASEOUTSINE',   (-40, -40, -20, 1), (-40, -30, -10), (14, 30, 0),  *CROUCH, -20),
    k(8,  'EASEINCUBIC',   (-95, 70, 20, -1),  (-30, 0, -20),   (20, -30, 0), *LUNGE, -100),
    k(14, 'EASEOUTSINE',   (-90, 80, 20, 0),   (-30, 0, -20),   (16, -35, 0), *LUNGE, -100),
    k(20, 'EASEINOUTSINE', (-40, -40, -20, 1), (-40, -30, -10), (4, 10, 0),   *ST, -170),
    k(22, 'EASEINCUBIC',   (-35, -42, -20, 1), (-40, -32, -10), (2, 8, 0),    *ST, -175),
    rest(30),
])
special('iaido_dash', 32,
        [hit(22, 1.0, 'line', 7.0, knockback=0.3)],
        [snd(0, 'item.armor.equip_chain', 0.6, 1.6), {'tick': 7, 'do': 'move', 'forward': 2.2, 'up': 0.05},
         snd(7, 'entity.player.attack.sweep', 0.8, 2.0), fx(7, 'cloud', 8, 'player', 0.3, 0.02, height=0.2),
         line(8, 'cherry_leaves', -5.0, 0.0, 3, 0.3, 0.02, 1.2),
         snd(20, 'item.armor.equip_chain', 0.8, 1.8), snd(22, 'block.amethyst_block.break', 1.0, 1.2), snd(22, 'entity.player.attack.crit', 1.0, 1.0),
         line(22, 'sweep_attack', -5.0, 0.0, 1, 0.2, 0, 1.2), line(22, 'crit', -5.0, 0.0, 3, 0.3, 0.2, 1.2)] + impact(22, 0.5, 5),
        [('katana', 1)])

# ── Flamberge B: Serpent Wave ────────────────────────────────────────────────
fr = [two(0)]
for i, t in enumerate((8, 15, 22)):
    s = 1 if i % 2 == 0 else -1
    fr.append(k(t - 4, 'EASEOUTSINE', (-95, 60 * s, 10 * s, 0), (-85, 30 + 50 * s, 0), (6, 50 * s, 0), *ST, -95))
    fr.append(k(t, 'EASEINCUBIC', (-95, -50 * s, -10 * s, -1), (-85, 30 - 40 * s, 0), (12, -40 * s, 0), *WIDE, -95))
fr += [two(30)]
write('special_serpent_wave', 'Flamberge: Serpent Wave', 30, 32, fr)
special('serpent_wave', 32,
        [hit(t, sh, 'front', 4.2, effects=[eff(SLOW, 60, 1)]) for t, sh in ((8, 0.3), (15, 0.3))] + [hit(22, 0.4, 'front', 4.2, knockback=0.5, effects=[eff(SLOW, 80, 2)])],
        sum([[snd(t, 'entity.player.attack.sweep', 0.9, 0.8 + 0.1 * i), snd(t, 'block.fire.extinguish', 0.4, 1.2),
              line(t, 'flame', 1.0, 4.0, 2, 0.4, 0.02, 0.5), fx(t, 'sweep_attack', 1, 'front', 0.3, 0, forward=1.8, height=1.0), shake(t, 0.3, 3)]
             for i, t in enumerate((8, 15, 22))], []),
        [('flamberge', 1)])

# ── Executioner Sword B: Headsman's Circle ───────────────────────────────────
fr = [two(0), k(10, 'EASEOUTSINE', (-95, 80, 15, 0), (-90, 90, 10), (8, 80, 0), *ST, -95)]
fr += spin(12, 28, 1, (-95, 40, 0, 0), (-90, 60, 0), WIDE, -95, 80)
fr += [two(36)]
write('special_headsmans_circle', "Executioner Sword: Headsman's Circle", 36, 38, fr)
special('headsmans_circle', 38,
        [hit(20, 1.0, 'around', 4.5, knockback=1.2)],
        [snd(0, 'item.armor.equip_netherite', 1.0, 0.6), snd(8, 'block.bell.resonate', 0.4, 0.5), trail(12, 16, 'large_smoke', 1.3, 1.8, 0.0, 1),
         snd(16, 'entity.player.attack.sweep', 1.0, 0.4), ring(20, 'sweep_attack', 3.2, 10, 0, 1.0), ring(20, 'large_smoke', 3.6, 24, 0.03, 0.8),
         snd(20, 'entity.player.attack.knockback', 1.0, 0.5)] + impact(20, 0.9, 8, 0.6),
        [('executioner_sword', 1)])

# ── Falchion B: Hooked Cleave ────────────────────────────────────────────────
write('special_hooked_cleave', 'Falchion: Hooked Cleave', 26, 28, [
    rest(0),
    k(5,  'EASEINCUBIC',   (-95, -10, 0, -4),  (-30, 0, -20),   (20, -10, 0), *LUNGE, -100),
    k(9,  'EASEOUTSINE',   (-50, 40, 20, 1),   (-30, -10, -20), (-10, 25, 0), *ST, -60),
    k(13, 'EASEOUTSINE',   (-170, 30, 20, 0),  (-30, -10, -20), (-6, 25, 0),  *ST, -130),
    k(16, 'EASEINQUART',   (-55, -20, -10, -2), (-10, 0, -20),  (28, -15, 0), *WIDE, -160),
    k(20, 'EASEOUTSINE',   (-52, -20, -10, -1), (-10, 0, -20),  (28, -15, 0), *WIDE, -160),
    rest(26),
])
special('hooked_cleave', 28,
        [hit(6, 0.3, 'target', 4.5, pull=0.9), hit(16, 0.7, 'target', 3.5, knockback=0.5)],
        [snd(6, 'entity.fishing_bobber.retrieve', 1.0, 0.8), fx(6, 'crit', 8, 'target', 0.3, 0.2), shake(6, 0.3, 3),
         snd(16, 'entity.player.attack.strong', 1.0, 0.7), snd(16, 'entity.zombie.attack_wooden_door', 0.5, 1.1), fx(16, 'crit', 20, 'target', 0.4, 0.3)]
        + impact(16, 0.6, 6, 0.8),
        [('falchion', 1)])

# ── Dagger B: Fan of Knives ──────────────────────────────────────────────────
write('special_fan_of_knives', 'Dagger: Fan of Knives', 20, 22, [
    rest(0),
    k(5,  'EASEOUTSINE',   (-150, -60, -30, 0), (-30, 20, 10),  (0, -35, 0),  *ST, -130),
    k(8,  'EASEINCUBIC',   (-90, 60, 20, -2),  (-20, 0, -20),   (16, 30, 0),  *LUNGE, -90),
    k(13, 'EASEOUTSINE',   (-85, 65, 20, -1),  (-20, 0, -20),   (12, 30, 0),  *LUNGE, -90),
    rest(20),
])
special('fan_of_knives', 22,
        [hit(10, 1.0, 'front', 7.0)],
        [snd(0, 'item.armor.equip_leather', 0.8, 1.4), snd(8, 'item.trident.throw', 1.0, 1.6), snd(8, 'entity.arrow.shoot', 0.8, 1.4),
         ghost(8, 'throw', 6, 7.0, 1.4, count=5, spread=70),
         snd(10, 'entity.arrow.hit', 1.0, 1.2), fx(10, 'crit', 10, 'target', 0.3, 0.3), shake(10, 0.3, 3)],
        [('dagger', 1)])

# ── Hunter's Knife B: Pounce ─────────────────────────────────────────────────
write('special_pounce', "Hunter's Knife: Pounce", 26, 28, [
    rest(0),
    k(4,  'EASEOUTSINE',   (-30, 20, 15, 1),   (-30, -20, -15), (30, 10, 0),  *CROUCH, -150),
    k(8,  'EASEOUTSINE',   (-160, 10, 10, 0),  (-150, -10, -10), (-10, 0, 0), (-40, 0, 0), (-30, 0, 0), -150),
    k(12, 'EASEINCUBIC',   (-80, 0, 0, -3),    (-60, 0, -10),   (30, 0, 0),   *CROUCH, -170),
    k(15, 'EASEOUTSINE',   (-50, 10, 5, 0),    (-50, 0, -10),   (26, 0, 0),   *CROUCH, -160),
    k(18, 'EASEINCUBIC',   (-95, -10, 0, -3),  (-60, 0, -10),   (30, -10, 0), *CROUCH, -170),
    rest(26),
])
special('pounce', 28,
        [hit(12, 0.45), hit(18, 0.55, knockback=0.3)],
        [snd(2, 'entity.wolf.growl', 0.5, 1.4), move(5, 1.0, 0.5), snd(5, 'entity.player.attack.sweep', 0.6, 1.6),
         fx(5, 'cloud', 6, 'player', 0.3, 0.02, height=0.1)] + strikes([12, 18], 'crit', 10, 1.5, 0.35)
        + [snd(18, 'entity.player.attack.crit', 1.0, 1.1)],
        [('hunters_knife', 1)])

# ── Sai B: Twin Prongs ───────────────────────────────────────────────────────
fr = [rest(0), k(3, 'EASEOUTSINE', (-90, 60, 20, 0), (-90, -60, -20, 0), (8, 30, 0), *ST, -90)]
fr += spin(4, 22, 2, (-95, 60, 10, 0), (-95, -60, -10, 0), WIDE, -90, 30)
fr += [rest(28)]
write('special_twin_prongs', 'Sai: Twin Prongs', 28, 30, fr)
tp = [6, 9, 12, 15, 18, 21]
special('twin_prongs', 30,
        [hit(t, 1 / 6, 'around', 3.0) for t in tp],
        [snd(0, 'block.chain.place', 0.8, 1.4)] + strikes(tp, 'crit', 5, 1.5, 0.15, 'player'),
        [('sai', 1)])

# ── Stiletto B: Needle Storm ─────────────────────────────────────────────────
ns = [6, 8, 10, 12, 14, 16, 18, 20]
fr = [rest(0), k(4, 'EASEOUTSINE', (-75, 15, 5, 1), (30, 0, -30), (8, 15, 0), *CROUCH, -88)]
fr += thrust_frames(6, ns, -90)
fr += [rest(26)]
write('special_needle_storm', 'Stiletto: Needle Storm', 26, 28, fr)
special('needle_storm', 28,
        [hit(t, 0.1) for t in ns[:-1]] + [hit(20, 0.3, knockback=0.3)],
        [snd(0, 'block.note_block.hat', 0.6, 2.0)]
        + sum([[snd(t, 'item.trident.hit', 0.3, 2.0), fx(t, 'crit', 3, 'target', 0.15, 0.2), shake(t, 0.1, 1)] for t in ns], [])
        + [snd(20, 'entity.player.attack.crit', 1.0, 1.4), fx(20, 'end_rod', 8, 'target', 0.2, 0.1)],
        [('stiletto', 1)])

# ── Spear B: Vaulting Strike ─────────────────────────────────────────────────
write('special_vaulting_strike', 'Spear: Vaulting Strike', 32, 34, [
    two(0, -90),
    k(4,  'EASEOUTSINE',   (-30, 0, 0, 0),     (-30, 25, 0),    (20, 0, 0),   *CROUCH, -170),
    k(10, 'EASEOUTSINE',   (-175, 0, 0, 0),    (-170, 25, 0),   (-14, 0, 0),  (-50, 0, 0), (-50, 0, 0), -10),
    k(16, 'EASEINOUTSINE', (-178, 0, 0, 0),    (-172, 25, 0),   (-10, 0, 0),  (-40, 0, 0), (-40, 0, 0), -10),
    k(20, 'EASEINQUART',   (-60, 0, 0, -2),    (-62, 25, 0, -1), (34, 0, 0),  *CROUCH, -175),
    k(26, 'EASEOUTSINE',   (-58, 0, 0, -1),    (-60, 25, 0),    (30, 0, 0),   *CROUCH, -175),
    two(32, -90),
])
special('vaulting_strike', 34,
        [hit(20, 1.0, 'around', 3.8, launch=0.3)],
        [snd(0, 'item.armor.equip_iron', 0.8, 1.0), move(5, 0.6, 0.85), snd(5, 'entity.player.attack.sweep', 0.6, 0.6),
         fx(5, 'cloud', 8, 'player', 0.4, 0.03, height=0.1), snd(20, 'item.trident.hit_ground', 1.0, 0.8),
         snd(20, 'item.mace.smash_ground', 1.0, 0.9), ring(20, 'cloud', 2.5, 24, 0.1), heave(20, 0.0, 3.0, 360, 30, 0.6)]
        + impact(20, 0.8, 8, 0.8),
        [('spear', 1)])

# ── Trident B: Storm Call ────────────────────────────────────────────────────
write('special_storm_call', 'Trident: Storm Call', 30, 32, [
    rest(0),
    k(8,  'EASEOUTSINE',   (-180, 0, 0, 0),    (-60, -10, -10), (-10, 0, 0),  *ST, -10),
    k(16, 'LINEAR',        (-182, 0, 0, 0),    (-60, -10, -10), (-12, 0, 0),  *ST, -10),
    k(20, 'EASEINCUBIC',   (-110, 0, 0, -2),   (-40, 0, -20),   (14, 0, 0),   *ST, -60),
    k(24, 'EASEOUTSINE',   (-105, 0, 0, -1),   (-40, 0, -20),   (12, 0, 0),   *ST, -60),
    rest(30),
])
special('storm_call', 32,
        [hit(20, 1.0, 'target', 7.0, effects=[eff(STAGGER, 20)])],
        [snd(0, 'item.trident.return', 1.0, 0.7), snd(8, 'item.trident.thunder', 0.8, 1.0), trail(8, 12, 'electric_spark', 3.2, 0.3, 0.3, 3),
         bolt(20), fx(20, 'electric_spark', 30, 'target', 0.6, 0.3), snd(21, 'entity.lightning_bolt.impact', 1.0, 1.0)] + impact(20, 0.8, 8, 1.0),
        [('trident', 1)])

# ── Halberd B: Axe-head Sweep ────────────────────────────────────────────────
fr = [two(0, -90), k(6, 'EASEOUTSINE', (-88, 75, 15, 0), (-82, 85, 10), (8, 75, 0), *ST, -95)]
fr += spin(8, 20, 1, (-92, 40, 0, 0), (-86, 60, 0), WIDE, -95, 75)
fr += [two(28, -90)]
write('special_axe_head_sweep', 'Halberd: Axe-head Sweep', 28, 30, fr)
special('axe_head_sweep', 30,
        [hit(14, 1.0, 'around', 4.8, knockback=0.6)],
        [snd(0, 'item.armor.equip_iron', 0.8, 0.9), trail(8, 12, 'crit', 1.3, 2.0, 0.0, 2), snd(10, 'entity.player.attack.sweep', 1.0, 0.6),
         ring(14, 'sweep_attack', 3.4, 10, 0, 1.0)] + impact(14, 0.6, 6, 0.8),
        [('halberd', 1)])

# ── Glaive B: Glaive Dance ───────────────────────────────────────────────────
fr = [two(0, -90), k(3, 'EASEOUTSINE', (-88, 60, 10, 0), (-82, 70, 10), (8, 60, 0), *ST, -95)]
fr += spin(4, 28, 4, (-90, 30, 0, 0), (-85, 50, 0), WIDE, -95, 60)
fr += [two(34, -90)]
write('special_glaive_dance', 'Glaive: Glaive Dance', 34, 36, fr)
gd = [8, 14, 20, 26]
special('glaive_dance', 36,
        [hit(t, 0.25, 'around', 4.0) for t in gd[:-1]] + [hit(26, 0.25, 'around', 4.0, knockback=0.6)],
        [snd(0, 'item.armor.equip_chain', 0.8, 1.1), trail(4, 24, 'end_rod', 1.3, 1.6, 0.0, 1)]
        + sum([[snd(t, 'entity.player.attack.sweep', 0.8, 1.0 + 0.1 * i), ring(t, 'sweep_attack', 2.8, 6, 0, 1.0), shake(t, 0.25, 3)]
               for i, t in enumerate(gd)], []),
        [('glaive', 1)])

# ── Lance B: Unhorse ─────────────────────────────────────────────────────────
write('special_unhorse', 'Lance: Unhorse', 24, 26, [
    rest(0, -90),
    k(7,  'EASEOUTSINE',   (-70, 20, 10, 3),   (-40, -20, -10), (-6, 30, 0),  *CROUCH, -80),
    k(11, 'EASEINCUBIC',   (-105, 0, 0, -4),   (-40, -20, -10), (24, -15, 0), *LUNGE, -100),
    k(17, 'EASEOUTSINE',   (-100, 0, 0, -3),   (-40, -20, -10), (20, -15, 0), *LUNGE, -100),
    rest(24, -90),
])
special('unhorse', 26,
        [hit(11, 1.0, 'line', 5.0, knockback=1.6, launch=0.35, dismount=True)],
        [snd(0, 'entity.horse.angry', 0.6, 1.2), snd(11, 'entity.player.attack.knockback', 1.0, 0.6), snd(11, 'item.trident.hit', 1.0, 0.7),
         fx(11, 'crit', 20, 'target', 0.5, 0.3), fx(11, 'poof', 10, 'target', 0.4, 0.05)] + impact(11, 0.8, 7, 0.7),
        [('lance', 1)])

# ── Pike B: Long Reach ───────────────────────────────────────────────────────
write('special_long_reach', 'Pike: Long Reach', 24, 26, [
    two(0, -90),
    k(7,  'EASEOUTSINE',   (-75, 10, 0, 3),    (-72, 30, 0, 3),  (-8, 20, 0), *CROUCH, -90),
    k(11, 'EASEINCUBIC',   (-90, 0, 0, -6),    (-88, 18, 0, -5), (26, -12, 0), *LUNGE, -90),
    k(17, 'EASEOUTSINE',   (-88, 0, 0, -6),    (-86, 18, 0, -5), (24, -12, 0), *LUNGE, -90),
    two(24, -90),
])
special('long_reach', 26,
        [hit(11, 1.0, 'line', 7.0, knockback=0.6)],
        [snd(0, 'item.armor.equip_iron', 0.8, 0.9), snd(11, 'item.trident.throw', 0.8, 0.8), snd(11, 'item.trident.hit', 1.0, 1.0),
         line(11, 'crit', 1.5, 7.0, 2, 0.1, 0.1, 1.4), fx(11, 'crit', 15, 'target', 0.3, 0.3)] + impact(11, 0.5, 5, 1.0),
        [('pike', 1)])

# ── Polearm B: Sweep the Leg ─────────────────────────────────────────────────
write('special_sweep_the_leg', 'Polearm: Sweep the Leg', 24, 26, [
    two(0, -90),
    k(7,  'EASEOUTSINE',   (-40, 70, 15, 0),   (-35, 85, 10),   (24, 60, 0),  *CROUCH, -150),
    k(11, 'EASEINCUBIC',   (-40, -50, -10, -1), (-35, -10, 0),  (34, -40, 0), *CROUCH, -150),
    k(16, 'EASEOUTSINE',   (-40, -60, -10, 0), (-35, -20, 0),   (30, -45, 0), *CROUCH, -150),
    two(24, -90),
])
special('sweep_the_leg', 26,
        [hit(11, 1.0, 'front', 4.5, launch=0.2, effects=[eff(SLOW, 80, 2)])],
        [snd(0, 'item.armor.equip_iron', 0.8, 1.0), snd(10, 'entity.player.attack.sweep', 1.0, 0.7),
         line(11, 'cloud', 1.0, 4.0, 4, 0.6, 0.03, 0.1), fx(11, 'sweep_attack', 2, 'front', 0.6, 0, forward=1.8, height=0.3)] + impact(11, 0.5, 5, 0.9),
        [('polearm', 1)])

# ── Mace B: Spiked Spin ──────────────────────────────────────────────────────
fr = [rest(0), k(4, 'EASEOUTSINE', (-90, 70, 15, 0), (-30, -40, -20), (8, 50, 0), *ST, -95)]
fr += spin(5, 21, 2, (-92, 75, 10, 0), (-30, -50, -20), WIDE, -95, 50)
fr += [rest(28)]
write('special_spiked_spin', 'Mace: Spiked Spin', 28, 30, fr)
special('spiked_spin', 30,
        [hit(11, 0.4, 'around', 3.6), hit(19, 0.6, 'around', 3.6, knockback=0.7)],
        [snd(0, 'item.armor.equip_iron', 0.8, 0.9), snd(9, 'entity.player.attack.sweep', 1.0, 0.6), snd(17, 'entity.player.attack.sweep', 1.0, 0.7),
         ring(11, 'crit', 2.4, 20, 0.1, 1.0), ring(19, 'crit', 2.4, 30, 0.15, 1.0), shake(11, 0.4, 4), shake(19, 0.7, 6),
         snd(19, 'entity.player.attack.knockback', 1.0, 0.7)],
        [('mace', 1)])

# ── Warhammer B: Armour Crack ────────────────────────────────────────────────
write('special_armour_crack', 'Warhammer: Armour Crack', 28, 30, [
    two(0),
    k(10, 'EASEOUTSINE',   (-120, 80, 20, 0),  (-110, 90, 10),  (0, 70, 0),   *ST, -100),
    k(13, 'EASEINOUTSINE', (-122, 84, 20, 0),  (-112, 94, 10),  (0, 74, 0),   *ST, -100),
    k(16, 'EASEINQUART',   (-95, -20, -5, -2), (-90, 10, 0, -1), (20, -25, 0), *WIDE, -100),
    k(21, 'EASEOUTSINE',   (-92, -25, -5, -1), (-88, 5, 0),     (18, -28, 0), *WIDE, -100),
    two(28),
])
special('armour_crack', 30,
        [hit(16, 1.0, 'target', 3.8, knockback=0.5, effects=[eff('bromax_battle:cracked', 160)])],
        [snd(0, 'item.armor.equip_netherite', 1.0, 0.7), snd(16, 'item.shield.break', 1.0, 0.6), snd(16, 'block.anvil.destroy', 0.6, 1.0),
         fx(16, 'crit', 25, 'target', 0.4, 0.3), fx(16, 'electric_spark', 20, 'target', 0.4, 0.2)] + impact(16, 0.8, 7, 0.6),
        [('warhammer', 1)])

# ── Hammer B: Shockwave ──────────────────────────────────────────────────────
write('special_shockwave', 'Hammer: Shockwave', 24, 26, [
    rest(0),
    k(8,  'EASEOUTSINE',   (-180, 0, 0, 0),    (-170, 20, 0),   (-12, 0, 0),  *ST, -110),
    k(12, 'EASEINQUART',   (-30, 0, 0, -1),    (-30, 20, 0),    (40, 0, 0),   *CROUCH, -175),
    k(17, 'EASEOUTSINE',   (-28, 0, 0, -1),    (-28, 20, 0),    (38, 0, 0),   *CROUCH, -175),
    rest(24),
])
special('shockwave', 26,
        [hit(12, 1.0, 'around', 4.5, knockback=1.0, launch=0.2)],
        [snd(0, 'item.armor.equip_iron', 0.8, 0.9), snd(12, 'item.mace.smash_ground_heavy', 1.0, 1.0), snd(12, 'entity.generic.explode', 0.4, 1.2),
         ring(12, 'cloud', 1.5, 24, 0.25), ring(13, 'poof', 3.0, 30, 0.1), ring(14, 'cloud', 4.2, 36, 0.05), heave(12, 0.0, 3.0, 360, 25, 0.5)]
        + impact(12, 0.8, 8, 0.8),
        [('hammer', 1)])

# ── Flail B: Over the Shield ─────────────────────────────────────────────────
write('special_over_the_shield', 'Flail: Over the Shield', 26, 28, [
    rest(0),
    k(8,  'EASEOUTSINE',   (-175, 60, 35, 0),  (-30, -10, -20), (-6, 30, 0),  *ST, -170),
    k(12, 'LINEAR',        (-175, -40, 30, 0), (-30, -10, -20), (-6, 10, 0),  *ST, -170),
    k(16, 'EASEINCUBIC',   (-110, -10, 0, -2), (-20, 0, -25),   (26, -10, 0), *WIDE, -150),
    k(20, 'EASEOUTSINE',   (-105, -10, 0, -1), (-20, 0, -25),   (24, -10, 0), *WIDE, -150),
    rest(26),
])
special('over_the_shield', 28,
        [hit(16, 1.0, 'target', 4.0, unblockable=True, shieldbreak=True, knockback=0.4)],
        [snd(0, 'block.chain.place', 1.0, 0.8), snd(8, 'block.chain.hit', 0.8, 0.8), snd(12, 'block.chain.hit', 0.8, 1.0),
         snd(16, 'item.mace.smash_air', 1.0, 1.0), snd(16, 'entity.player.attack.strong', 1.0, 0.8), fx(16, 'crit', 20, 'target', 0.4, 0.3)]
        + impact(16, 0.6, 6, 0.8),
        [('flail', 1)])

# ── Greathammer B: Giant's Swing ─────────────────────────────────────────────
fr = [two(0), k(10, 'EASEOUTSINE', (-95, 85, 15, 0), (-90, 95, 10), (8, 85, 0), *ST, -95)]
fr += spin(12, 26, 1, (-95, 40, 0, 0), (-90, 60, 0), WIDE, -95, 85)
fr += [two(34)]
write('special_giants_swing', "Greathammer: Giant's Swing", 34, 36, fr)
special('giants_swing', 36,
        [hit(18, 1.0, 'around', 4.5, knockback=0.9, launch=0.7)],
        [snd(0, 'item.armor.equip_netherite', 1.0, 0.6), snd(8, 'entity.ravager.roar', 0.4, 1.2), snd(14, 'entity.player.attack.sweep', 1.0, 0.4),
         ring(18, 'sweep_attack', 3.2, 10, 0, 1.0), ring(18, 'explosion', 3.0, 6, 0, 1.0), snd(18, 'entity.generic.explode', 0.5, 1.0)]
        + impact(18, 1.0, 10, 0.6),
        [('greathammer', 1)])

# ── Handaxe B: Chop Chop ─────────────────────────────────────────────────────
cc = [6, 10, 14, 18]
fr = [rest(0)]
for i, t in enumerate(cc):
    fr.append(k(t - 2, 'EASEOUTSINE', (-155, 20 - 15 * (i % 2), 15, 0), (-30, -10, -20), (0, 15, 0), *ST, -130))
    fr.append(k(t, 'EASEINCUBIC', (-75, -10 + 20 * (i % 2), 0, -2), (-20, 0, -20), (20, -8, 0), *WIDE, -150))
fr += [rest(24)]
write('special_chop_chop', 'Handaxe: Chop Chop', 24, 26, fr)
special('chop_chop', 26,
        [hit(t, 0.2) for t in cc[:-1]] + [hit(18, 0.4, knockback=0.4)],
        sum([[snd(t, 'item.axe.strip', 0.5, 1.3 + 0.05 * i), snd(t, 'entity.player.attack.sweep', 0.5, 1.4), fx(t, 'crit', 6, 'target', 0.3, 0.2),
              shake(t, 0.2, 2)] for i, t in enumerate(cc)], []) + [snd(18, 'entity.player.attack.strong', 1.0, 0.9)],
        [('handaxe', 1)])

# ── Battleaxe B: Splitting Chop ──────────────────────────────────────────────
write('special_splitting_chop', 'Battleaxe: Splitting Chop', 28, 30, [
    two(0),
    k(10, 'EASEOUTSINE',   (-185, 0, 0, 0),    (-180, 25, 0),   (-14, 0, 0),  *ST, -60),
    k(14, 'EASEINOUTSINE', (-188, 0, 0, 0),    (-183, 25, 0),   (-16, 0, 0),  *ST, -58),
    k(17, 'EASEINQUART',   (-50, 0, 0, -1),    (-52, 26, 0),    (32, 0, 0),   *WIDE, -165),
    k(22, 'EASEOUTSINE',   (-48, 0, 0, -1),    (-50, 26, 0),    (30, 0, 0),   *WIDE, -165),
    two(28),
])
special('splitting_chop', 30,
        [hit(17, 1.0, 'target', 3.8, shieldbreak=True, unblockable=True, knockback=0.4, effects=[eff(STAGGER, 15)])],
        [snd(0, 'item.armor.equip_iron', 1.0, 0.8), snd(17, 'item.shield.break', 1.0, 0.8), snd(17, 'item.axe.strip', 1.0, 0.6),
         fx(17, 'crit', 25, 'target', 0.4, 0.3), fx(17, 'poof', 8, 'target', 0.4, 0.05)] + impact(17, 0.8, 8, 0.7),
        [('battleaxe', 1)])

# ── Cleaver B: Cleave Through ────────────────────────────────────────────────
write('special_cleave_through', 'Cleaver: Cleave Through', 24, 26, [
    rest(0),
    k(7,  'EASEOUTSINE',   (-165, 40, 25, 0),  (-30, -10, -20), (-4, 30, 0),  *ST, -130),
    k(11, 'EASEINCUBIC',   (-70, -30, -10, -3), (-10, 0, -20),  (28, -20, 0), *LUNGE, -155),
    k(16, 'EASEOUTSINE',   (-65, -35, -10, -2), (-10, 0, -20),  (26, -20, 0), *LUNGE, -155),
    rest(24),
])
special('cleave_through', 26,
        [hit(11, 1.0, 'line', 5.5, knockback=0.5)],
        [snd(0, 'item.armor.equip_iron', 0.8, 1.0), move(9, 0.6, 0.05), snd(11, 'entity.player.attack.strong', 1.0, 0.8),
         snd(11, 'entity.zombie.attack_wooden_door', 0.6, 1.0), line(11, 'crit', 1.0, 5.0, 3, 0.3, 0.2, 1.2)] + impact(11, 0.6, 6, 0.8),
        [('cleaver', 1)])

# ── Lumberaxe B: Splitter ────────────────────────────────────────────────────
write('special_splitter', 'Lumberaxe: Splitter', 28, 30, [
    two(0),
    k(10, 'EASEOUTSINE',   (-185, 0, 0, 0),    (-180, 25, 0),   (-14, 0, 0),  *ST, -60),
    k(15, 'EASEINQUART',   (-40, 0, 0, -1),    (-42, 26, 0),    (34, 0, 0),   *WIDE, -170),
    k(21, 'EASEOUTSINE',   (-38, 0, 0, -1),    (-40, 26, 0),    (32, 0, 0),   *WIDE, -170),
    two(28),
])
special('splitter', 30,
        [hit(15, 1.0, 'line', 6.0, launch=0.4)],
        [snd(0, 'item.axe.strip', 1.0, 0.8), snd(15, 'block.wood.break', 1.0, 0.5), snd(15, 'item.mace.smash_ground', 1.0, 0.9),
         heave(15, 3.5, 3.5, 18, 35, 0.7), line(15, 'cloud', 1.0, 6.5, 3, 0.2, 0.03)] + impact(15, 0.8, 8, 0.7),
        [('lumberaxe', 1)])

# ── Greataxe B: Earth Cleaver ────────────────────────────────────────────────
write('special_earth_cleaver', 'Greataxe: Earth Cleaver', 34, 36, [
    two(0),
    k(12, 'EASEOUTSINE',   (-185, 10, 0, 0),   (-182, 30, 0),   (-16, 10, 0), *ST, -60),
    k(16, 'EASEINQUART',   (-30, 0, 0, -1),    (-32, 26, 0),    (40, 0, 0),   *CROUCH, -175),
    k(24, 'LINEAR',        (-30, 0, 0, -1),    (-32, 26, 0),    (40, 0, 0),   *CROUCH, -175),
    k(28, 'EASEOUTSINE',   (-60, 0, 0, 0),     (-60, 26, 0),    (20, 0, 0),   *ST, -120),
    two(34),
])
special('earth_cleaver', 36,
        [hit(16, 0.4, 'front', 3.0), hit(22, 0.6, 'line', 7.0, launch=0.6)],
        [snd(0, 'item.armor.equip_netherite', 1.0, 0.6), snd(16, 'item.mace.smash_ground_heavy', 1.0, 0.7), shake(16, 0.6, 5),
         line(16, 'cloud', 0.5, 2.0, 4, 0.3, 0.05), snd(19, 'block.stone.break', 1.0, 0.6),
         heave(22, 4.0, 4.0, 25, 45, 1.0), snd(22, 'entity.generic.explode', 0.7, 0.8), line(22, 'large_smoke', 1.0, 7.5, 2, 0.3, 0.02)]
        + impact(22, 1.0, 10, 0.6),
        [('greataxe', 1)])

# ── Twinblades B: Mirror Strike ──────────────────────────────────────────────
write('special_mirror_strike', 'Twinblades: Mirror Strike', 24, 26, [
    two(0, -90),
    k(5,  'EASEOUTSINE',   (-160, 50, 25, 0),  (-160, -50, -25, 0), (-6, 0, 0), *ST, -130),
    k(9,  'EASEINCUBIC',   (-70, -40, -15, -2), (-70, 40, 15, -2),  (24, 0, 0), *WIDE, -100),
    k(13, 'EASEOUTSINE',   (-60, 60, 15, 0),   (-60, -60, -15, 0), (10, 0, 0),  *WIDE, -95),
    k(16, 'EASEINCUBIC',   (-90, 90, 0, -1),   (-90, -90, 0, -1),  (14, 0, 0),  *WIDE, -95),
    two(24, -90),
])
special('mirror_strike', 26,
        [hit(9, 0.6, 'target', 3.5), hit(16, 0.4, 'front', 3.8, knockback=0.6)],
        [snd(0, 'item.armor.equip_chain', 0.8, 1.2), snd(9, 'entity.player.attack.sweep', 1.0, 1.3), snd(9, 'entity.player.attack.crit', 1.0, 1.1),
         fx(9, 'crit', 20, 'target', 0.3, 0.3), fx(9, 'sweep_attack', 2, 'target', 0.2, 0), shake(9, 0.4, 4),
         snd(16, 'entity.player.attack.sweep', 1.0, 1.0), ring(16, 'sweep_attack', 2.4, 6, 0, 1.0)] + impact(16, 0.4, 4, 1.0),
        [('twinblades', 1)])

# ── Scythe B: Echo Arc ───────────────────────────────────────────────────────
write('special_echo_arc', 'Scythe: Echo Arc', 34, 36, [
    two(0),
    k(7,  'EASEOUTSINE',   (-100, 80, 20, 0),  (-90, 90, 10),   (6, 80, 0),   *ST, -150),
    k(11, 'EASEINCUBIC',   (-95, -50, -10, -1), (-90, 0, 0),    (14, -50, 0), *WIDE, -150),
    k(16, 'EASEOUTSINE',   (-90, -60, -10, 0), (-85, -10, 0),   (10, -55, 0), *WIDE, -150),
    k(26, 'EASEINOUTSINE', (-60, -20, 0, 0),   (-55, 20, 0),    (4, -10, 0),  *ST, -120),
    two(34),
])
special('echo_arc', 36,
        [hit(11, 0.5, 'front', 4.5), hit(31, 0.5, 'front', 4.5, knockback=0.5)],
        [snd(0, 'particle.soul_escape', 1.0, 0.8), snd(11, 'entity.player.attack.sweep', 1.0, 0.6), fx(11, 'sweep_attack', 3, 'front', 0.8, 0, forward=1.8, height=1.0),
         shake(11, 0.4, 4), trail(12, 18, 'soul', 1.2, 1.8, 0.0, 1), snd(28, 'entity.vex.charge', 0.8, 0.6),
         snd(31, 'entity.player.attack.sweep', 1.0, 0.45), fx(31, 'sweep_attack', 3, 'front', 0.8, 0, forward=1.8, height=1.0),
         fx(31, 'soul', 20, 'front', 1.2, 0.05, forward=2.0, height=1.0)] + impact(31, 0.5, 5, 0.6),
        [('scythe', 1)])

# ── Sickle B: Harvest Hook ───────────────────────────────────────────────────
write('special_harvest_hook', 'Sickle: Harvest Hook', 24, 26, [
    rest(0),
    k(5,  'EASEOUTSINE',   (-40, 40, 15, 1),   (-30, -10, -15), (24, 20, 0),  *CROUCH, -150),
    k(9,  'EASEINCUBIC',   (-40, -40, -15, -2), (-30, -10, -15), (30, -20, 0), *CROUCH, -170),
    k(14, 'EASEOUTSINE',   (-20, -10, -5, 2),  (-30, -10, -15), (-6, -5, 0),  *ST, -150),
    k(17, 'EASEINCUBIC',   (-140, 10, 10, -1), (-30, -10, -15), (10, 0, 0),   *ST, -130),
    rest(24),
])
special('harvest_hook', 26,
        [hit(9, 0.4, 'target', 4.0, pull=0.8, effects=[eff(SLOW, 80, 3)]), hit(17, 0.6, 'target', 3.5, launch=0.3)],
        [snd(0, 'item.armor.equip_chain', 0.8, 0.7), snd(9, 'entity.player.attack.sweep', 0.8, 1.3), snd(10, 'entity.fishing_bobber.retrieve', 1.0, 0.9),
         fx(9, 'crit', 10, 'target', 0.3, 0.2), shake(9, 0.3, 3), snd(17, 'entity.player.attack.strong', 1.0, 1.0), fx(17, 'electric_spark', 20, 'target', 0.4, 0.3)]
        + impact(17, 0.5, 5, 1.0),
        [('sickle', 1)])

# ── Gauntlets B: Ground Pound ────────────────────────────────────────────────
write('special_ground_pound', 'Gauntlets: Ground Pound', 24, 26, [
    k(0,  'EASEINOUTSINE', (-40, 10, 10, 0),   (-40, -10, -10, 0), (0, 0, 0), *ST, -20),
    k(8,  'EASEOUTSINE',   (-185, 10, 0, 0),   (-185, -10, 0, 0), (-12, 0, 0), *ST, -20),
    k(12, 'EASEINQUART',   (-20, 0, 0, -2),    (-20, 0, 0, -2),   (44, 0, 0),  *CROUCH, -20),
    k(18, 'EASEOUTSINE',   (-22, 0, 0, -2),    (-22, 0, 0, -2),   (40, 0, 0),  *CROUCH, -20),
    k(24, 'EASEINOUTSINE', (-40, 10, 10, 0),   (-40, -10, -10, 0), (0, 0, 0), *ST, -20),
])
special('ground_pound', 26,
        [hit(12, 1.0, 'around', 4.0, launch=0.5, knockback=0.4)],
        [snd(0, 'item.armor.equip_iron', 0.8, 1.2), snd(12, 'item.mace.smash_ground_heavy', 1.0, 1.1), snd(12, 'entity.generic.explode', 0.4, 1.3),
         ring(12, 'cloud', 2.0, 24, 0.2), ring(13, 'poof', 3.5, 30, 0.08), heave(12, 0.0, 3.0, 360, 25, 0.6)] + impact(12, 0.8, 8, 1.0),
        [('gauntlets', 1)])

# ── Claw B: Pounce ───────────────────────────────────────────────────────────
write('special_claw_pounce', 'Claw: Pounce', 26, 28, [
    k(0,  'EASEINOUTSINE', (-40, 10, 10, 0),   (-40, -10, -10, 0), (0, 0, 0), *ST, -20),
    k(4,  'EASEOUTSINE',   (-30, 30, 15, 1),   (-30, -30, -15, 1), (30, 0, 0), *CROUCH, -20),
    k(9,  'EASEOUTSINE',   (-170, 30, 20, 0),  (-170, -30, -20, 0), (-10, 0, 0), (-40, 0, 0), (-30, 0, 0), -20),
    k(13, 'EASEINCUBIC',   (-60, -20, 0, -2),  (-60, 20, 0, -2),  (30, 0, 0),  *CROUCH, -20),
    k(16, 'EASEOUTSINE',   (-150, 40, 20, 0),  (-150, -40, -20, 0), (6, 0, 0), *CROUCH, -20),
    k(19, 'EASEINCUBIC',   (-55, -30, 0, -2),  (-55, 30, 0, -2),  (32, 0, 0),  *CROUCH, -20),
    k(26, 'EASEINOUTSINE', (-40, 10, 10, 0),   (-40, -10, -10, 0), (0, 0, 0), *ST, -20),
])
special('claw_pounce', 28,
        [hit(13, 0.45), hit(19, 0.55, knockback=0.4)],
        [snd(2, 'entity.cat.hiss', 0.7, 0.7), move(5, 1.0, 0.5), fx(5, 'cloud', 6, 'player', 0.3, 0.02, height=0.1),
         snd(13, 'entity.ravager.attack', 0.6, 1.6), fx(13, 'sweep_attack', 2, 'target', 0.3, 0), fx(13, 'damage_indicator', 4, 'target', 0.3, 0.1), shake(13, 0.4, 3),
         snd(19, 'entity.ravager.attack', 0.8, 1.4), fx(19, 'sweep_attack', 3, 'target', 0.3, 0), fx(19, 'crit', 15, 'target', 0.4, 0.3), shake(19, 0.6, 5)],
        [('claw', 1)])

# ── Nunchaku B: Snap Combo ───────────────────────────────────────────────────
sc = [7, 13, 19]
fr = [rest(0)]
for i, t in enumerate(sc):
    s = 1 if i % 2 == 0 else -1
    fr.append(k(t - 3, 'EASEOUTSINE', (-150, 50 * s, 20 * s, 0), (-60, -30, -10), (0, 25 * s, 0), *ST, -150))
    fr.append(k(t, 'EASEINCUBIC', (-90, -30 * s, -10 * s, -2), (-60, -30, -10), (18, -20 * s, 0), *WIDE, -100))
fr += [rest(26)]
write('special_snap_combo', 'Nunchaku: Snap Combo', 26, 28, fr)
special('snap_combo', 28,
        [hit(7, 0.3, effects=[eff(STAGGER, 8)]), hit(13, 0.3, effects=[eff(STAGGER, 8)]), hit(19, 0.4, knockback=0.4, effects=[eff(STAGGER, 20)])],
        sum([[snd(t, 'entity.firework_rocket.blast', 0.5, 1.8), snd(t, 'entity.player.attack.knockback', 0.6, 1.4),
              fx(t, 'crit', 10, 'target', 0.3, 0.3), shake(t, 0.3, 3)] for t in sc], []),
        [('nunchaku', 1)])

# ── Quarterstaff B: Vault Kick ───────────────────────────────────────────────
write('special_vault_kick', 'Quarterstaff: Vault Kick', 26, 28, [
    two(0, -90),
    k(5,  'EASEOUTSINE',   (-40, 0, 0, 0),     (-40, 25, 0),    (20, 0, 0),   *CROUCH, -170),
    k(10, 'EASEOUTSINE',   (-20, 0, 0, 0),     (-20, 25, 0),    (-20, 0, 0),  (-70, 0, 0), (-70, 0, 0), -170),
    k(14, 'EASEINCUBIC',   (-20, 0, 0, 0),     (-20, 25, 0),    (-30, 0, 0),  (-90, 0, 0), (-90, 0, 0), -170),
    k(19, 'EASEOUTSINE',   (-50, 0, 0, 0),     (-50, 25, 0),    (6, 0, 0),    *ST, -120),
    two(26, -90),
])
special('vault_kick', 28,
        [hit(14, 1.0, 'target', 3.8, knockback=1.6, launch=0.2)],
        [snd(0, 'item.armor.equip_leather', 1.0, 1.0), move(7, 0.7, 0.45), snd(7, 'block.wood.hit', 0.8, 1.2),
         snd(14, 'entity.player.attack.knockback', 1.0, 0.8), snd(14, 'entity.player.big_fall', 1.0, 1.2), fx(14, 'poof', 12, 'target', 0.4, 0.08),
         fx(14, 'crit', 15, 'target', 0.4, 0.3)] + impact(14, 0.7, 6, 0.9),
        [('quarterstaff', 1)])

# ── Whip B: Thunder Crack ────────────────────────────────────────────────────
write('special_thunder_crack', 'Whip: Thunder Crack', 22, 24, [
    rest(0),
    k(6,  'EASEOUTSINE',   (-180, 10, 20, 0),  (-40, -10, -20), (-10, 15, 0), *ST, -170),
    k(9,  'EASEINCUBIC',   (-80, 0, 0, -3),    (-20, 0, -25),   (22, -5, 0),  *LUNGE, -100),
    k(14, 'EASEOUTSINE',   (-75, 0, 0, -2),    (-20, 0, -25),   (20, -5, 0),  *LUNGE, -100),
    rest(22),
])
special('thunder_crack', 24,
        [hit(9, 1.0, 'front', 6.0, effects=[eff(STAGGER, 30)])],
        [snd(0, 'item.armor.equip_leather', 0.8, 0.8), snd(9, 'entity.lightning_bolt.thunder', 0.4, 2.0), snd(9, 'entity.firework_rocket.large_blast', 1.0, 1.4),
         line(9, 'electric_spark', 1.0, 6.0, 4, 0.5, 0.2, 1.2), fx(9, 'flash', 1, 'front', 0, 0, forward=3.0, height=1.2)] + impact(9, 0.6, 5, 1.2),
        [('whip', 1)])

# ── Staff B: Warding Spin ────────────────────────────────────────────────────
fr = [two(0, -10)]
for i, t in enumerate(range(4, 30, 3)):
    s = 1 if i % 2 else -1
    fr.append(k(t, 'LINEAR', (-120, 30 * s, 0, 0), (-120, 30 - 30 * s, 0), (-4, 20 * s, 0), *ST, -10 + 80 * (1 if i % 2 else 0)))
fr += [two(34, -10)]
write('special_warding_spin', 'Staff: Warding Spin', 34, 36, fr)
ws = [8, 16, 24, 30]
special('warding_spin', 36,
        [hit(t, 0.25, 'around', 3.2) for t in ws[:-1]] + [hit(30, 0.25, 'around', 3.2, knockback=0.8)],
        [snd(0, 'block.enchantment_table.use', 1.0, 1.1), {'tick': 3, 'do': 'deflect', 'ticks': 30}, trail(3, 28, 'enchant', 1.6, 0.6, 0.0, 3)]
        + sum([[snd(t, 'entity.player.attack.sweep', 0.6, 1.2), ring(t, 'enchant', 2.0, 20, 0.2, 1.0), shake(t, 0.2, 2)] for t in ws], [])
        + [snd(30, 'entity.illusioner.cast_spell', 1.0, 1.2), ring(30, 'witch', 2.5, 24, 0.1, 0.8)],
        [('staff', 1)])

# vanilla swords and axes (BHB's generic categories) borrow the Shortsword and Handaxe pairs
for _cat, _pair in (('sword', ('riposte_rush', 'spinning_edge')), ('axe', ('boomerang_hatchet', 'chop_chop'))):
    _p = f'{A}/weapon_attributes/{_cat}.json'
    _w = json.load(open(_p))
    _w['specials'] = [f'bromax_battle:{n}' for n in _pair]
    json.dump(_w, open(_p, 'w'), indent=2); open(_p, 'a').write('\n')

_names_b = {
    'spinning_edge': 'Spinning Edge', 'rising_dragon': 'Rising Dragon', 'pommel_and_cut': 'Pommel and Cut', 'feint_and_flurry': 'Feint and Flurry',
    'cyclone': 'Cyclone', 'storm_of_wrath': 'Storm of Wrath', 'iaido_dash': 'Iaido Dash', 'serpent_wave': 'Serpent Wave',
    'headsmans_circle': "Headsman's Circle", 'hooked_cleave': 'Hooked Cleave', 'fan_of_knives': 'Fan of Knives', 'pounce': 'Pounce',
    'twin_prongs': 'Twin Prongs', 'needle_storm': 'Needle Storm', 'vaulting_strike': 'Vaulting Strike', 'storm_call': 'Storm Call',
    'axe_head_sweep': 'Axe-head Sweep', 'glaive_dance': 'Glaive Dance', 'unhorse': 'Unhorse', 'long_reach': 'Long Reach',
    'sweep_the_leg': 'Sweep the Leg', 'spiked_spin': 'Spiked Spin', 'armour_crack': 'Armour Crack', 'shockwave': 'Shockwave',
    'over_the_shield': 'Over the Shield', 'giants_swing': "Giant's Swing", 'chop_chop': 'Chop Chop', 'splitting_chop': 'Splitting Chop',
    'cleave_through': 'Cleave Through', 'splitter': 'Splitter', 'earth_cleaver': 'Earth Cleaver', 'mirror_strike': 'Mirror Strike',
    'echo_arc': 'Echo Arc', 'harvest_hook': 'Harvest Hook', 'ground_pound': 'Ground Pound', 'claw_pounce': 'Pounce',
    'snap_combo': 'Snap Combo', 'vault_kick': 'Vault Kick', 'thunder_crack': 'Thunder Crack', 'warding_spin': 'Warding Spin',
}
_j = json.load(open(_lang))
for _k, _v in _names_b.items():
    _j[f'special.bromax_battle.{_k}'] = _v
json.dump(_j, open(_lang, 'w'), indent=2, ensure_ascii=False)
open(_lang, 'a').write('\n')
