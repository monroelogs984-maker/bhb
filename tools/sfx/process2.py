"""Freesound picks -> game-ready mono .ogg at matched loudness, keeping each sound's own fast attack.
Run from the fs/ folder: process2.py <out_dir>. Writes <out_dir>/sources.tsv for the credits."""
import array, math, os, subprocess, sys

OUT = sys.argv[1]
os.makedirs(OUT, exist_ok=True)
R = 48000

# (freesound id, author, title, pool)
PICKS = [
    (395266, "deleted_user_6479820", "Sword Movement Single 1", "swing_blade"),
    (395265, "deleted_user_6479820", "Sword Movement Single 2", "swing_blade"),
    (395264, "deleted_user_6479820", "Sword Movement Single 3", "swing_blade"),
    (395263, "deleted_user_6479820", "Sword Movement Single 4", "swing_blade"),
    (840716, "Nomagician", "Sword Swing 1", "swing_blade"),
    (840715, "Nomagician", "Sword Swing 2", "swing_blade"),
    (840717, "Nomagician", "Sword Swing 3", "swing_blade"),
    (515625, "mrickey13", "Throw/Swipe", "swing_light"),
    (389590, "Jofae", "Swing Woosh", "swing_light"),
    (742832, "Sadiquecat", "Woosh - Metal tea strainer 1", "swing_light"),
    (420668, "SypherZent", "Basic Melee Swing / Miss / Whoosh", "swing_light"),
    (422506, "Nightflame", "Swinging staff whoosh (strong) 01", "swing_heavy"),
    (422504, "Nightflame", "Swinging staff whoosh (strong) 02", "swing_heavy"),
    (422510, "Nightflame", "Swinging staff whoosh (strong) 05", "swing_heavy"),
    (422511, "Nightflame", "Swinging staff whoosh (strong) 06", "swing_heavy"),
    (422505, "Nightflame", "Swinging staff whoosh (strong) 09", "swing_heavy"),
    (442903, "qubodup", "Slash", "hit_sharp"),
    (539163, "khenshom", "Slap hit on the face or shoulder", "hit_sharp"),
    (868714, "BenParamoreAudio", "BodyHit_1", "hit_sharp"),
    (868718, "BenParamoreAudio", "BodyHit_5", "hit_sharp"),
    (868715, "BenParamoreAudio", "BodyHit_2", "hit_heavy"),
    (868716, "BenParamoreAudio", "BodyHit_3", "hit_heavy"),
    (868717, "BenParamoreAudio", "BodyHit_4", "hit_heavy"),
    (276600, "insanity54", "body_hit.wav", "hit_heavy"),
    (344402, "jawbutch", "Body Wall Impact.wav", "hit_heavy"),
]
TARGET = {"swing": -9.0, "hit": -8.0}
MAXLEN = {"swing": 0.40, "hit": 0.35}


def find(sid):
    for d in ("sw", "ht", "pk"):
        p = f"{d}/{sid}.ogg"
        if os.path.exists(p): return p
    raise FileNotFoundError(sid)


def pcm(path, af="anull"):
    raw = subprocess.run(["ffmpeg", "-v", "error", "-i", path, "-af", af, "-ac", "1", "-ar", str(R), "-f", "f32le", "-"],
                         capture_output=True, check=True).stdout
    a = array.array("f"); a.frombytes(raw); return a


def loudest_db(a):
    w = R // 100
    best = max(math.sqrt(sum(x * x for x in a[i:i + w]) / w) for i in range(0, max(1, len(a) - w), w // 2))
    return 20 * math.log10(max(best, 1e-9))


rows = []
counts = {}
for sid, author, title, pool in PICKS:
    kind = pool.split("_")[0]
    src = find(sid)
    a = pcm(src)
    w = R // 200
    env = [math.sqrt(sum(x * x for x in a[i:i + w]) / w) for i in range(0, len(a) - w, w)]
    pk = max(env)
    on = [i for i, e in enumerate(env) if e > pk * 10 ** (-35 / 20)]
    start = max(0.0, on[0] * 0.005 - 0.004)
    end = min(on[-1] * 0.005 + 0.03, start + MAXLEN[kind])
    dur = end - start
    fade = min(0.06, dur * 0.3)
    base = (f"atrim={start:.3f}:{end:.3f},asetpts=PTS-STARTPTS,highpass=f=60,"
            f"afade=t=in:d=0.003,afade=t=out:st={dur - fade:.3f}:d={fade:.3f}")
    counts[pool] = counts.get(pool, 0) + 1
    name = f"{pool}_{counts[pool]}"
    out = os.path.join(OUT, name + ".ogg")
    gain = TARGET[kind] - loudest_db(pcm(src, base))
    for _ in range(4):
        subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", src, "-af",
                        f"{base},volume={gain:.2f}dB,alimiter=limit={0.7 if kind == "swing" else 0.6}:attack=1:release=40:level=disabled",
                        "-ac", "1", "-ar", "44100", "-c:a", "libvorbis", "-q:a", "6", out], check=True)
        chk = pcm(out)
        off = TARGET[kind] - loudest_db(chk)
        if abs(off) < 0.4: break
        gain += off
    peak = max(abs(x) for x in chk)
    rows.append((name, sid, author, title))
    print(f"{name:16s} <- {sid} {author[:18]:18s} {title[:34]:34s} {dur*1000:4.0f}ms loudest {loudest_db(chk):5.1f} peak {20*math.log10(peak):5.1f}")
with open(os.path.join(OUT, "sources.tsv"), "w") as f:
    for r in rows: f.write("\t".join(map(str, r)) + "\n")
