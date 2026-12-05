#!/usr/bin/env python3
"""Hand-authored attacks for every melee weapon except the longsword (see longsword.py).
Each weapon is written out on its own below. Rerun after editing, then tools/bake_aim.py.

Arm: pitch -90 forward, -180 up; yaw + out to the sword side, - across; z - reaches forward.
Body: written as +lean = forward, +turn = sword shoulder back. Legs: - steps forward.
Item: 0 blade up from a raised arm, -90 blade carries on past the hand."""
import json, os, re
A = os.path.join(os.path.dirname(__file__), '../../src/main/resources/assets/bromax_battle')
EASE = {'o': 'EASEOUTSINE', 'i': 'EASEINCUBIC', 'q': 'EASEINQUART', 's': 'EASEINOUTSINE', 'l': 'LINEAR', 'b': 'EASEOUTBACK'}
OFF = dict(free=(-10, -5, -20), back=(35, 0, -28), guard=(-65, 25, -6), out=(-25, -30, -65), hip=(10, 5, -8),
           point=(-85, 15, 0), low=(5, 0, -35), up=(-120, -10, -40))

def P(ra, body=(0, 0, 0), item=-45, legs=(0, 0), la='free'):
    return dict(ra=ra, body=body, item=item, legs=legs, la=la)

def left(p):
    la, ra = p['la'], p['ra']
    if la == 'two':                      # second hand on the same grip
        return (ra[0] - 3, max(5, min(75, ra[1] + 33)), 0, ra[3] if len(ra) > 3 else 0)
    if la == 'mirror':                   # both arms do the same thing
        return (ra[0], -ra[1], -ra[2], ra[3] if len(ra) > 3 else 0)
    return OFF[la] if isinstance(la, str) else la

def build(name, dur, hit, frames):
    """frames: (tick fraction, easing, pose). The frame marked 'q' or 'i' with the hit fraction is the strike."""
    stop = dur + max(5, round(dur * .45))
    moves = []
    for frac, ease, p in frames:
        tick = round(frac * dur)
        b = p['body']
        parts = dict(rightArm=p['ra'], leftArm=left(p), body=(-b[0], -b[1], b[2]),
                     rightLeg=(p['legs'][0], 0, 0), leftLeg=(p['legs'][1], 0, 0), rightItem=(p['item'], 0, 0))
        for part, v in parts.items():
            d = dict(zip(('pitch', 'yaw', 'roll', 'z'), v))
            moves.append({'tick': tick, 'easing': EASE[ease], part: d})
    hit_tick = round(hit * dur)
    json.dump({'name': name, 'author': 'BROMAX', 'bhb_hit': hit_tick,
               'emote': {'isLoop': False, 'beginTick': 0, 'endTick': dur, 'stopTick': stop, 'degrees': True, 'moves': moves}},
              open(f'{A}/player_animations/{name}.json', 'w'), indent=1)
    return hit_tick / stop

# ---- motion shapes ----------------------------------------------------------
def cross(h=-88, w=80, t=28, step=20, la='back', rise=0, end=-62):       # level cut, sword side to far side
    return .57, [(0,'s',P((-30,5,5),item=-10,la=la)),
        (.36,'o',P((h+8+rise,w,16),(0,t,0),-55,(14,-8),la)), (.57,'i',P((h,0,4,-1),(5,-4,0),-88,(18,-22),la)),
        (.8,'o',P((h+12-rise,end,-6),(6,-t,0),-82,(16,-20),la)), (1,'s',P((-52,end*.8,-4),(3,-t*.7,0),-55,(8,-10),la))]

def backhand(h=-85, w=70, t=30, la='hip', end=75):                        # from across the body outward
    return .55, [(0,'s',P((-30,0,0),item=-15,la=la)),
        (.35,'o',P((h+5,-w,-14),(4,-t,0),-60,(-10,12),la)), (.55,'i',P((h,5,6,-1),(3,0,0),-88,(-18,14),la)),
        (.78,'o',P((h+8,end,22),(0,t,0),-80,(-16,12),la)), (1,'s',P((-55,end*.7,16),(0,t*.6,0),-55,(-8,6),la))]

def fall(top=-150, w=45, low=-35, cross_=-45, lean=18, la='back', step=28): # high on the sword side, down across
    return .58, [(0,'s',P((-35,10,5),item=-15,la=la)),
        (.38,'o',P((top,w,18),(-8,24,0),-20,(10,-8),la)), (.58,'q',P((-82,0,0,-1),(lean*.7,-6,0),-82,(22,-30),la)),
        (.78,'o',P((low,cross_,-8),(lean,-26,0),-100,(24,-32),la)), (1,'s',P((low-6,cross_*.8,-4),(lean*.6,-16,0),-85,(14,-18),la))]

def rise(start=-5, w=55, top=-140, lean=-8, la='low', twist=22):          # low to high
    return .55, [(0,'s',P((-30,5,5),item=-20,la=la)),
        (.34,'o',P((start,w,22,1),(20,twist,0),-110,(-26,22),la)), (.55,'i',P((-85,2,4,-1),(4,-4,0),-88,(-18,16),la)),
        (.78,'o',P((top,-28,-6),(lean,-twist,0),-45,(-8,8),la)), (1,'s',P((top+30,-20,-4),(lean*.5,-twist*.6,0),-45,(-4,4),la))]

def chop(top=-138, lean=26, step=40, la='two', hold=.14, low=-30, yaw=-6): # overhead, straight down
    return .66, [(0,'s',P((-35,0,0),item=-10,la=la)),
        (.34,'o',P((top+8,yaw,0),(-9,0,0),-14,(10,-8),la)), (.34+hold,'o',P((top,yaw,0),(-13,0,0),-16,(14,-16),la)),
        (.66,'q',P((-62,yaw-4,0,-1),(lean*.85,0,0),-88,(30,-step),la)), (.8,'o',P((low,yaw-4,0),(lean,0,0),-108,(30,-step),la)),
        (1,'s',P((low-4,yaw-2,0),(lean*.65,0,0),-90,(18,-step*.6),la))]

def thrust(h=-90, back=-22, reach=-3, lean=14, step=36, la='back', item=-90): # straight out
    return .55, [(0,'s',P((-30,5,5),item=-20,la=la)),
        (.34,'o',P((back,18,14,3),(-4,26,0),-72,(-8,6),la)), (.55,'i',P((h,-4,0,reach),(lean,-16,0),item,(step*.9,-step),la)),
        (.76,'l',P((h+2,-4,0,reach),(lean+1,-16,0),item,(step*.9,-step),la)), (1,'s',P((-62,0,3,-1),(lean*.5,-8,0),-65,(step*.45,-step*.5),la))]

def double(h=-88, a=18, b=-16, lean=8, la='guard', item=-90):             # two quick jabs
    return .3, [(0,'s',P((-35,10,8,1),item=-50,la=la)),
        (.14,'o',P((-30,20,14,2),(0,18,0),-70,(-6,4),la)), (.3,'i',P((h,a*.2,0,-2),(lean,-10,0),item,(14,-18),la)),
        (.5,'s',P((-45,a,12,2),(2,14,0),-70,(6,-10),la)), (.7,'i',P((h-8,b,0,-3),(lean+5,-18,0),item,(22,-28),la)),
        (1,'s',P((-55,0,4),(4,-6,0),-60,(10,-12),la))]

def sweep(h=-62, w=100, t=55, lean=22, la='two', end=-75, crouch=26):     # huge low swing with the whole body
    return .56, [(0,'s',P((-35,10,5),item=-30,la=la)),
        (.36,'o',P((h+4,w,24),(lean*.4,t,0),-82,(-crouch,crouch),la)), (.56,'i',P((h-14,5,6,-1),(lean,0,0),-90,(-crouch,crouch),la)),
        (.8,'o',P((h,end,-8),(lean,-t,0),-90,(crouch*.5,-crouch),la)), (1,'s',P((h+8,end*.7,-4),(lean*.5,-t*.6,0),-70,(8,-12),la))]

def spin(h=-84, la='out', lean=6, turns=1):                               # full turn into a cut
    return .64, [(0,'s',P((-35,15,10),item=-30,la=la)),
        (.22,'o',P((h+12,85,30),(0,75,0),-70,(10,-12),la)), (.46,'l',P((h,60,40),(lean,-150*turns,0),-85,(-14,14),la)),
        (.64,'l',P((h,5,18,-1),(lean,-360*turns,0),-90,(18,-24),la)), (.82,'o',P((h+14,-60,0),(lean,-390*turns,0),-80,(18,-22),la)),
        (1,'s',P((-50,-35,0),(2,-360*turns,0),-55,(8,-10),la))]

def uppercut(la='two', top=-165, lean=-18, crouch=30):                    # scoop from the knees to overhead
    return .6, [(0,'s',P((-30,0,0),item=-20,la=la)),
        (.38,'o',P((8,14,10,1),(34,14,0),-100,(-crouch,crouch),la)), (.6,'q',P((-95,0,0,-1),(2,0,0),-85,(-14,20),la)),
        (.8,'o',P((top,-8,0),(lean,-8,0),-25,(4,-8),la)), (1,'s',P((top+45,-6,0),(lean*.4,-4,0),-40,(2,-4),la))]

def stab_down(la='guard', top=-155, lean=34, step=24, item=-165):         # reversed point driven downward
    return .62, [(0,'s',P((-35,5,0),item=-60,la=la)),
        (.4,'o',P((top,8,6),(-10,12,0),-150,(8,-6),la)), (.62,'q',P((-72,-8,0,-2),(lean,-8,0),item,(26,-step-8),la)),
        (.8,'l',P((-45,-10,0,-2),(lean+6,-8,0),item,(28,-step-10),la)), (1,'s',P((-45,0,0),(lean*.5,-4,0),-90,(14,-step*.5),la))]

def slam(la='two', top=-170, lean=40, crouch=34):                         # leap-and-pound, deepest finish
    return .7, [(0,'s',P((-35,0,0),item=-10,la=la)),
        (.28,'o',P((-100,20,8),(8,18,0),-30,(-14,14),la)), (.52,'o',P((top,0,0),(-16,0,0),-5,(24,-30),la)),
        (.7,'q',P((-55,-4,0,-1),(lean,0,0),-90,(-crouch,-crouch*.4),la)), (.86,'l',P((-12,-4,0),(lean+8,0,0),-100,(-crouch,-crouch*.4),la)),
        (1,'s',P((-25,-2,0),(lean*.6,0,0),-80,(-crouch*.5,-8),la))]

def flick(h=-90, side=35, la='hip'):                                       # wrist snap, arm barely moves
    return .5, [(0,'s',P((-55,10,5),item=-45,la=la)),
        (.3,'o',P((h-30,side,24,1),(-3,10,0),-5,(4,-4),la)), (.5,'q',P((h+8,-6,0,-2),(8,-8,0),-105,(12,-16),la)),
        (.72,'o',P((-62,-18,-6,-1),(8,-10,0),-120,(10,-12),la)), (1,'s',P((-55,0,0),(2,-3,0),-60,(4,-5),la))]

def whirl(h=-150, la='two', lean=6):                                       # circles overhead, then comes round
    return .72, [(0,'s',P((-40,20,10),item=-30,la=la)),
        (.18,'o',P((h,70,20),(-6,30,0),-70,(6,-6),la)), (.36,'l',P((h-15,-20,0),(-10,-10,0),-70,(10,-8),la)),
        (.54,'l',P((h+15,60,30),(-4,40,0),-80,(14,-12),la)), (.72,'q',P((-85,0,4,-1),(lean+8,-8,0),-90,(22,-28),la)),
        (.86,'o',P((-62,-60,-6),(lean+10,-34,0),-85,(20,-24),la)), (1,'s',P((-48,-40,0),(lean,-20,0),-60,(10,-12),la))]

def punch(side=1, h=-92, lean=12, t=34, la='guard'):                       # fist weapons: straight
    return .5, [(0,'s',P((-70,14,6,0),(0,8,0),-5,(0,0),la)),
        (.3,'o',P((-35,24,12,4),(-4,t,0),-5,(-8,8),la)), (.5,'q',P((h,-8*side,0,-4),(lean,-t,0),0,(24,-30),la)),
        (.7,'l',P((h,-8*side,0,-4),(lean+2,-t,0),0,(24,-30),la)), (1,'s',P((-68,8,6),(2,-4,0),-5,(8,-8),la))]

def hook(h=-92, w=85, t=45, la='guard'):                                   # fist weapons: round the side
    return .54, [(0,'s',P((-70,14,6),(0,8,0),-5,(0,0),la)),
        (.34,'o',P((h+14,w,50,1),(0,t,0),0,(12,-10),la)), (.54,'i',P((h,0,45,-3),(6,-8,0),0,(18,-22),la)),
        (.76,'o',P((h+4,-62,35,-1),(8,-t,0),0,(14,-18),la)), (1,'s',P((-65,0,10),(2,-8,0),-5,(6,-8),la))]

def both(top=-175, lean=30, la='mirror', low=-45):                         # both hands come down or out together
    return .62, [(0,'s',P((-60,12,8),item=-10,la=la)),
        (.38,'o',P((top,26,22),(-16,0,0),-10,(8,-8),la)), (.62,'q',P((-80,4,4,-3),(lean*.8,0,0),-40,(26,-34),la)),
        (.8,'o',P((low,-14,0,-2),(lean,0,0),-70,(26,-34),la)), (1,'s',P((-58,6,6),(lean*.4,0,0),-20,(10,-12),la))]

def flurry(h=-86, la='mirror'):                                            # open arms, then scissor shut
    return .55, [(0,'s',P((-60,15,10),item=-20,la=la)),
        (.35,'o',P((h-10,88,30,1),(-10,0,0),-45,(-8,8),la)), (.55,'q',P((h,-24,0,-3),(14,0,0),-75,(24,-30),la)),
        (.76,'o',P((h+22,-48,-10,-2),(20,0,0),-85,(24,-30),la)), (1,'s',P((-55,0,6),(6,0,0),-35,(10,-12),la))]

def shove(h=-88, la='two', lean=20):                                       # shoulder charge with the haft or guard
    return .56, [(0,'s',P((-45,20,10),item=-20,la=la)),
        (.36,'o',P((-48,40,20,3),(-6,52,0),-10,(-18,18),la)), (.56,'q',P((h,-20,0,-3),(lean,-34,0),-30,(32,-44),la)),
        (.78,'l',P((h-4,-24,0,-3),(lean+3,-38,0),-30,(32,-44),la)), (1,'s',P((-55,-8,0),(lean*.4,-16,0),-30,(14,-18),la))]

def windmill(la='two', side=34, lean=20):                                 # the weapon wheels backwards, up and over
    return .72, [(0,'s',P((-30,10,5),item=-30,la=la)),
        (.18,'l',P((30,side,16),(14,26,0),-70,(12,-10),la)), (.34,'l',P((95,side+10,20),(4,34,0),-40,(10,-8),la)),
        (.54,'l',P((-175,side*.6,10),(-14,14,0),-10,(16,-20),la)), (.72,'q',P((-78,0,0,-2),(lean,-10,0),-90,(28,-38),la)),
        (1,'s',P((-14,-16,0),(lean+10,-18,0),-95,(18,-24),la))]

def counter_whirl(h=-140, la='two', lean=14):                             # circles overhead the other way, ends outward
    return .7, [(0,'s',P((-40,-30,0),item=-30,la=la)),
        (.18,'o',P((h,-65,-10),(-6,-40,0),-70,(-8,8),la)), (.36,'l',P((h-30,25,10),(-12,12,0),-70,(-10,10),la)),
        (.52,'l',P((h+20,-50,-20),(-2,-46,0),-80,(-14,12),la)), (.7,'q',P((-84,5,6,-1),(lean,8,0),-90,(-26,20),la)),
        (.86,'o',P((-60,72,20),(lean+6,38,0),-85,(-22,18),la)), (1,'s',P((-46,50,14),(lean*.6,24,0),-60,(-10,8),la))]

def hookpull(h=-104, la='two', yank=-20):                                  # reach past, catch and tear back
    return .66, [(0,'s',P((-35,10,5),item=-30,la=la)),
        (.24,'o',P((h-34,40,8,-1),(-6,20,0),-40,(10,-12),la)), (.44,'o',P((h-8,-16,0,-4),(26,-12,0),-100,(30,-40),la)),
        (.66,'q',P((yank,26,12,3),(-14,24,0),-110,(-20,26),la)), (.84,'l',P((yank+12,30,14,4),(-18,28,0),-105,(-22,28),la)),
        (1,'s',P((-30,16,8,1),(-6,10,0),-60,(-8,10),la))]

def rising_thrust(la='guard', low=6, top=-128, lean=-10):                  # point driven up from the hip
    return .58, [(0,'s',P((-30,5,5),item=-40,la=la)),
        (.36,'o',P((low,12,10,3),(30,20,0),-125,(-36,34),la)), (.58,'q',P((top,-8,0,-4),(lean,-18,0),-96,(24,-36),la)),
        (.78,'l',P((top-8,-8,0,-4),(lean-3,-18,0),-94,(24,-36),la)), (1,'s',P((-70,0,4,-1),(0,-6,0),-70,(8,-12),la))]

def press(la='two', h=-104, lean=30, side=52):                             # flat of the haft driven forward and down
    return .6, [(0,'s',P((-50,20,10),item=-10,la=la)),
        (.38,'o',P((h-20,side,30,2),(-14,8,0),-5,(10,-8),la)), (.6,'q',P((h+30,side*.4,16,-4),(lean,0,0),-20,(-34,30),la)),
        (.8,'o',P((h+62,side*.3,12,-3),(lean+14,0,0),-30,(-38,34),la)), (1,'s',P((-48,20,10),(lean*.4,0,0),-20,(-14,12),la))]

# ---- motions used by one weapon only ---------------------------------------
def pike_brace():                      # couch the shaft at the hip, then drive the whole stride behind it
    return .6, [(0,'s',P((-30,10,5),item=-70,la='two')),
        (.3,'o',P((12,28,18,3),(8,44,0),-48,(20,-4),'two')), (.44,'s',P((8,30,18,3),(14,50,0),-46,(26,-8),'two')),
        (.6,'q',P((-84,6,4,-5),(22,-22,0),-96,(46,-66),'two')), (.82,'l',P((-86,6,4,-5),(24,-24,0),-96,(46,-66),'two')),
        (1,'s',P((-34,10,5,0),(10,-6,0),-70,(14,-20),'two'))]

def pike_fell():                       # stand it upright, then let the whole length topple forward
    return .72, [(0,'s',P((-40,10,5),item=-50,la='two')),
        (.28,'o',P((-84,12,6),(-4,6,0),12,(4,-4),'two')), (.5,'s',P((-112,10,6),(-14,0,0),20,(12,-20),'two')),
        (.72,'q',P((-84,0,0,-3),(28,0,0),-90,(30,-48),'two')), (.84,'o',P((-62,0,0,-2),(36,0,0),-94,(34,-50),'two')),
        (1,'s',P((-46,6,3),(20,0,0),-80,(16,-24),'two'))]

def pike_prod():                       # two short pokes from a planted stance
    return .62, [(0,'s',P((-45,14,8),(0,30,0),-80,(10,-16),'two')),
        (.2,'i',P((-72,6,4,-2),(6,12,0),-86,(12,-22),'two')), (.38,'o',P((-30,18,12,2),(0,36,0),-76,(8,-14),'two')),
        (.62,'q',P((-82,-2,0,-4),(10,-6,0),-92,(16,-34),'two')), (.8,'l',P((-82,-2,0,-4),(11,-6,0),-92,(16,-34),'two')),
        (1,'s',P((-45,14,8),(2,22,0),-80,(10,-16),'two'))]

def stiletto_slip():                   # low and hidden, then up under the ribs
    return .52, [(0,'s',P((-15,8,10),item=-90,la='guard')),
        (.34,'o',P((24,24,16,3),(24,34,0),-118,(-26,22),'point')), (.52,'q',P((-76,-14,0,-3),(8,-24,0),-112,(18,-32),'back')),
        (.72,'l',P((-90,-18,-8,-3),(2,-28,0),-104,(16,-30),'back')), (1,'s',P((-35,0,5),(6,-8,0),-85,(8,-12),'guard'))]

def stiletto_twist():                  # grab with the off hand, sink the point, wrench it sideways
    return .5, [(0,'s',P((-40,12,10),item=-85,la='point')),
        (.3,'o',P((-18,34,60,3),(-8,40,0),-90,(-6,8),(-96,-4,0,-4))), (.5,'q',P((-94,-4,70,-4),(22,-18,0),-92,(34,-44),(-60,10,0,-2))),
        (.66,'s',P((-92,-6,-60,-4),(24,-20,0),-92,(34,-44),(-52,12,0,-2))), (.82,'q',P((-56,58,-70,0),(8,30,0),-80,(18,-24),(-20,0,-20))),
        (1,'s',P((-45,20,0),(4,8,0),-80,(8,-12),'guard'))]

def stiletto_flip():                   # a tight outward snap from across the chest
    return .46, [(0,'s',P((-55,-20,-10),item=-70,la='back')),
        (.28,'o',P((-74,-52,-40,-1),(6,-32,0),-35,(-8,10),'back')), (.46,'q',P((-92,22,30,-3),(4,16,0),-96,(-20,14),'back')),
        (.66,'o',P((-84,58,55,-1),(2,30,0),-110,(-18,12),'back')), (1,'s',P((-50,15,10),(2,8,0),-70,(-6,4),'back'))]

def greataxe_shoulder():               # carried on the shoulder, heaved off it and down across the body
    return .62, [(0,'s',P((-55,10,5),item=-25,la='two')),
        (.22,'o',P((-104,34,26),(4,30,0),38,(6,-6),'two')), (.42,'s',P((-112,40,30),(-12,48,0),44,(14,-18),'two')),
        (.62,'q',P((-78,-8,0,-2),(26,-16,0),-82,(28,-40),'two')), (.8,'o',P((-26,-52,-12),(36,-42,0),-108,(30,-42),'two')),
        (1,'s',P((-30,-34,-6),(20,-24,0),-90,(16,-22),'two'))]

def greataxe_pendulum():               # let it swing down and back, ride it over the top, bury it
    return .74, [(0,'s',P((-45,5,5),item=-40,la='two')),
        (.2,'s',P((18,34,14,2),(16,34,0),-112,(-16,18),'two')), (.38,'o',P((-62,74,30),(2,40,0),-86,(-8,8),'two')),
        (.54,'o',P((-158,30,16),(-14,18,0),-14,(18,-26),'two')), (.74,'q',P((-60,-6,0,-1),(38,-6,0),-92,(38,-52),'two')),
        (.87,'l',P((-14,-8,0),(48,-6,0),-106,(40,-52),'two')), (1,'s',P((-24,-4,0),(28,-4,0),-90,(22,-28),'two'))]

def greataxe_rip():                    # jab the haft butt forward, then tear the blade back through
    return .64, [(0,'s',P((-50,10,5),item=-30,la='two')),
        (.22,'o',P((-74,-30,-10,-4),(14,-38,0),30,(18,-30),'two')), (.4,'s',P((-70,-40,-14,-2),(10,-44,0),20,(14,-24),'two')),
        (.64,'q',P((-82,18,12,-2),(6,14,0),-90,(-22,18),'two')), (.82,'o',P((-70,86,32),(0,52,0),-96,(-26,20),'two')),
        (1,'s',P((-48,48,18),(0,26,0),-60,(-12,10),'two'))]

# ---- the weapons, one at a time --------------------------------------------
W = {}
def weapon(names, *attacks):
    for n, a in zip(names.split() if ' ' in names else [f'{names}_{s}' for s in ('default', 'heavy', 'light')], attacks):
        W[n] = a            # (duration in ticks, shape)

# swords
weapon('greatsword',        (19, sweep(h=-84, w=92, t=40, lean=8, crouch=18, end=-70)), (28, chop(top=-118, lean=36, step=56, hold=.16, low=0)), (14, rise(start=20, w=36, top=-158, la='two', lean=-18, twist=14)))
weapon('zweihander',        (21, fall(top=-142, w=62, low=-30, cross_=-62, lean=26, la='two', step=36)), (30, spin(h=-86, la='two', lean=10)), (13, press(h=-86, lean=6, side=88)))
weapon('flamberge',         (19, rise(start=0, w=75, top=-148, la='two', twist=40)), (29, counter_whirl(h=-156, lean=20)), (12, backhand(h=-88, w=62, t=24, la='two', end=62)))
weapon('executioner_sword', (22, chop(top=-172, lean=10, step=12, hold=.22, low=-62, yaw=40)), (32, windmill(side=-26, lean=30)), (13, sweep(h=-48, w=75, t=30, lean=30, crouch=14, end=-50)))
weapon('broadsword',        (15, fall(top=-112, w=100, low=-66, cross_=-64, lean=6, la='two', step=12)), (22, cross(h=-108, w=118, t=72, la='two', rise=-22, end=-18)), (11, backhand(h=-56, w=104, t=44, la='two', end=40)))
weapon('shortsword',        (12, thrust(h=-74, back=10, reach=-2, lean=20, step=20, la='guard')), (18, fall(top=-165, w=14, low=-22, cross_=-14, lean=28, la='out')), (9, flick(h=-82, side=55, la='guard')))
weapon('sabre',             (13, backhand(h=-96, w=78, t=36, la='hip', end=82)), (19, spin(h=-90, la='hip', lean=2)), (10, rising_thrust(la='hip', low=-12, top=-136, lean=-4)))
weapon('falchion',          (14, fall(top=-128, w=82, low=-48, cross_=-70, lean=10, la='out', step=20)), (21, uppercut(la='back', top=-150, crouch=26)), (10, cross(h=-68, w=58, t=18, la='out', rise=-12, end=-38)))
weapon('katana',            (13, rise(start=-24, w=-48, top=-112, la='two', twist=-34)), (20, fall(top=-168, w=24, low=-18, cross_=-30, lean=24, la='two', step=44)), (10, cross(h=-96, w=-58, t=-34, la='two', end=66)))
weapon('rapier',            (11, thrust(h=-92, back=-62, reach=-4, lean=6, step=44, la='up')), (17, thrust(h=-64, back=4, reach=-4, lean=34, step=58, la='back')), (9, double(h=-96, a=26, b=-6, lean=2, la='up')))
# short blades
weapon('dagger',            (9,  double(h=-84, a=12, b=-26, lean=14, la='guard')), (15, stab_down(la='guard')), (7, flick(h=-98, side=-30, la='guard')))
weapon('hunters_knife',     (10, rise(start=14, w=26, top=-108, lean=4, la='out', twist=14)), (16, stab_down(la='back', top=-122, lean=46, step=40, item=-140)), (8, backhand(h=-70, w=52, t=18, la='out', end=48)))
weapon('sai',               (10, flurry(h=-80)), (16, both(top=-158, lean=22, low=-62)), (7, punch(h=-60, lean=24, t=14, la='point')))
# axes
weapon('axe axe_chop_right axe_chop_left axe_diagonal_right axe_backswing'.replace('axe ', '', 1),
       (16, chop(top=-132, lean=20, step=26, la='free', yaw=18)), (16, chop(top=-132, lean=22, step=26, la='back', yaw=-34)),
       (15, fall(top=-144, w=70, low=-28, cross_=-58, lean=22, la='low')), (17, backhand(h=-128, w=104, t=56, la='back', end=36)))
weapon('handaxe',           (13, fall(top=-178, w=16, low=-66, cross_=-8, lean=22, la='guard', step=32)), (19, whirl(h=-138, la='out', lean=4)), (10, backhand(h=-108, w=46, t=16, la='guard', end=40)))
weapon('battleaxe',         (20, fall(top=-120, w=104, low=8, cross_=-40, lean=44, la='two', step=20)), (27, windmill(side=62, lean=22)), (14, uppercut(top=-128, lean=-8, crouch=18)))
weapon('lumberaxe',         (19, cross(h=-74, w=108, t=58, la='two', end=-40)), (33, slam(top=-176, lean=48, crouch=44)), (12, hookpull(h=-60, la='two', yank=-62)))
weapon('cleaver',           (14, chop(top=-104, lean=44, step=8, la='out', hold=.22, low=4, yaw=30)), (23, spin(h=-62, la='out', lean=20)), (9, flick(h=-72, side=20, la='low')))
# blunt
weapon('mace',              (14, fall(top=-172, w=52, low=-58, cross_=-18, lean=10, la='guard', step=22)), (20, rise(start=18, w=40, top=-172, lean=-20, la='out', twist=30)), (10, shove(h=-70, la='guard', lean=10)))
weapon('hammer',            (13, flick(h=-110, side=18, la='hip')), (19, chop(top=-164, lean=38, step=30, la='back', hold=.2)), (10, cross(h=-104, w=48, t=16, la='guard', end=-34)))
weapon('warhammer',         (21, backhand(h=-126, w=104, t=58, la='guard', end=18)), (31, windmill(la='guard', side=8, lean=48)), (13, rising_thrust(la='guard', low=40, top=-74, lean=18)))
weapon('greathammer',       (22, slam(top=-132, lean=26, crouch=14)), (30, sweep(h=-40, w=112, t=75, lean=36, crouch=40, end=-85)), (15, rising_thrust(la='two', low=36, top=-80, lean=16)))
weapon('flail',             (16, whirl(h=-168, la='back', lean=2)), (25, spin(h=-120, la='out', lean=-4, turns=2)), (11, fall(top=-120, w=96, low=-66, cross_=-78, lean=6, la='back', step=14)))
# polearms
weapon('spear',             (14, thrust(h=-70, back=6, reach=-5, lean=30, step=44, la='two', item=-72)), (21, stab_down(la='two', top=-168, lean=26, step=40, item=-130)), (10, double(h=-76, a=8, b=-10, lean=18, la='two')))
weapon('trident',           (15, thrust(h=-120, back=-150, reach=-4, lean=14, step=30, la='point')), (23, stab_down(la='out', top=-184, lean=44, step=34, item=-175)), (11, sweep(h=-124, w=66, t=12, lean=-14, crouch=40, end=-52)))
weapon('lance',             (18, thrust(h=-80, back=-40, reach=-6, lean=30, step=56, la='guard')), (25, shove(h=-76, la='guard', lean=44)), (12, thrust(h=-112, back=-70, reach=-2, lean=-4, step=18, la='guard')))
weapon('halberd',           (18, chop(top=-124, lean=12, step=46, hold=.06, low=-58, yaw=-16)), (26, fall(top=-196, w=36, low=14, cross_=-20, lean=52, la='two', step=52)), (13, hookpull(h=-118, yank=-48)))
weapon('glaive',            (17, sweep(h=-76, w=118, t=48, lean=12, crouch=14, end=-100)), (28, spin(h=-32, la='two', lean=38, turns=2)), (12, rise(start=-36, w=88, top=-120, la='two', twist=46)))
weapon('polearm_thrust polearm_sweep polearm_overhead',
       (15, thrust(h=-108, back=-58, reach=-5, lean=4, step=52, la='two')), (18, cross(h=-80, w=96, t=46, la='two', end=-88)), (20, chop(top=-146, lean=24, step=34)))
weapon('scythe',            (18, sweep(h=-28, w=104, t=72, lean=42, crouch=46, end=-112)), (27, hookpull(h=-80, yank=6)), (12, backhand(h=-46, w=92, t=52, la='two', end=88)))
weapon('quarterstaff',      (13, cross(h=-86, w=70, t=38, la='two', end=-90)), (22, counter_whirl(h=-120, lean=6)), (9, double(h=-100, a=48, b=-44, lean=6, la='two', item=-35)))
weapon('staff',             (17, rise(start=-30, w=20, top=-176, lean=-14, la='two', twist=8)), (29, press(h=-120, lean=34, side=60)), (11, shove(h=-106, lean=6)))
weapon('twinblades',        (16, spin(h=-130, la='mirror', lean=-10)), (30, spin(h=-70, la='mirror', lean=20, turns=-2)), (10, double(h=-70, a=70, b=-64, lean=10, la='two', item=-55)))
# 1.3.0 weapons
weapon('pike',              (18, pike_brace()), (27, pike_fell()), (12, pike_prod()))
weapon('stiletto',          (9,  stiletto_slip()), (16, stiletto_twist()), (7, stiletto_flip()))
weapon('greataxe',          (21, greataxe_shoulder()), (31, greataxe_pendulum()), (15, greataxe_rip()))
# others
weapon('sickle',            (11, cross(h=-52, w=88, t=34, la='low', rise=16, end=-80)), (17, uppercut(la='low', top=-120, lean=-4, crouch=44)), (8, backhand(h=-114, w=34, t=44, la='low', end=28)))
weapon('gauntlets',         (11, punch(h=-92)), (20, both(top=-186, lean=44, low=-20)), (8, hook(h=-96, w=72, t=36)))
weapon('claw',              (11, fall(top=-106, w=92, low=2, cross_=-76, lean=34, la='guard', step=40)), (19, flurry(h=-112)), (8, rise(start=2, w=72, top=-118, lean=0, la='guard', twist=34)))
weapon('nunchaku',          (13, whirl(h=-96, la='guard', lean=0)), (21, whirl(h=-174, la='two', lean=26)), (9, flick(h=-90, side=88, la='out')))
weapon('whip',              (17, fall(top=-196, w=40, low=-52, cross_=-8, lean=6, la='out', step=12)), (24, whirl(h=-188, la='point', lean=-6)), (11, backhand(h=-132, w=110, t=12, la='point', end=112)))
# the generic sword's nine, a mirrored pair of each stroke plus a stab
weapon('sword_upswing_right sword_upswing_left sword_descend_right sword_descend_left sword_overhead_right sword_overhead_left sword_slash_right sword_slash_left sword_stab',
       (12, rise(start=-8, w=50, top=-134, twist=20)), (12, rise(start=26, w=-72, top=-126, la='out', twist=-40)),
       (13, fall(top=-146, w=48, low=-36, cross_=-46, lean=16)), (13, fall(top=-138, w=-44, low=-40, cross_=46, lean=14, la='out')),
       (14, chop(top=-140, lean=20, step=30, la='back', yaw=12)), (14, chop(top=-140, lean=18, step=26, la='guard', yaw=-30)),
       (12, cross(h=-108, w=64, t=20, rise=-14)), (12, backhand(h=-64, w=60, t=44, la='low')), (12, thrust(h=-90, step=30)))

# ---- write and register ------------------------------------------------------
shares = {name: build(name, dur, shape[0], shape[1]) for name, (dur, shape) in W.items()}
for fn in os.listdir(f'{A}/weapon_attributes'):
    path = f'{A}/weapon_attributes/{fn}'; text = open(path).read()
    def mark(m):
        old = m.group(0)
        return f'{m.group(1)}, "impact": {shares[m.group(2)]:.4f},' if m.group(2) in shares else old
    new = re.sub(r'("animation"\s*:\s*"bromax_battle:(\w+)"),(?:\s*"impact": [\d.]+,)?', mark, text)
    json.loads(new)
    open(path, 'w').write(new)
used = {a['animation'].split(':')[1] for fn in os.listdir(f'{A}/weapon_attributes')
        for a in json.load(open(f'{A}/weapon_attributes/{fn}'))['attacks']}
print(len(W), 'written; missing:', sorted(n for n in used - set(W) if not re.search('bow|longsword', n)), 'unused:', sorted(set(W) - used))

# The engine also wants a timing entry in engine_animations/ for every attack; give newer weapons one.
LIKE = {'pike': 'spear', 'stiletto': 'dagger', 'greataxe': 'battleaxe'}
for new, old in LIKE.items():
    for kind in ('default', 'heavy', 'light'):
        d = json.load(open(f'{A}/engine_animations/{old}_{kind}.json'))
        pa = json.load(open(f'{A}/player_animations/{new}_{kind}.json'))
        dur, hit = pa['emote']['endTick'], pa['bhb_hit']
        k = dur / d['duration']
        d['duration'] = dur
        for frame in d['keyframes']: frame['tick'] = round(frame['tick'] * k)
        d['hit_window'] = {'start': max(0, hit - 1), 'end': min(dur, hit + 2)}
        if 'trail' in d: d['trail'] = {'start': max(0, hit - 2), 'end': min(dur, hit + 2)}
        json.dump(d, open(f'{A}/engine_animations/{new}_{kind}.json', 'w'), indent=2)
