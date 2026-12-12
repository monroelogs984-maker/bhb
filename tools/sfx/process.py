"""Turn picked takes into game-ready mono .ogg files at matched loudness.
Usage: process.py <out_dir>  (paths below are relative to the sfx-dl/ folder it is run from)"""
import math, os, subprocess, sys, wave, array

OUT = sys.argv[1]
os.makedirs(OUT, exist_ok=True)

SWING_DB = -9.0   # loudest 10 ms, dBFS
HIT_DB = -8.0

# (source, output name, kind)
PICKS = []
for n in ["02", "03", "05"]: PICKS.append((f"cuts/dagger_{n}.wav", f"swing_light_dagger{n}", "swing"))
for n in ["04", "07"]: PICKS.append((f"cuts/seax_{n}.wav", f"swing_light_seax{n}", "swing"))
for n in ["00", "04", "05", "06", "07"]: PICKS.append((f"cuts/katana_{n}.wav", f"swing_blade_katana{n}", "swing"))
for n in ["01", "02", "03", "05", "06"]: PICKS.append((f"cuts/axe_{n}.wav", f"swing_heavy_axe{n}", "swing"))
for n in ["10", "14", "15", "17", "18"]: PICKS.append((f"x/hits/hits/hit{n}.mp3.flac", f"hit_sharp_{n}", "hit"))
for n in ["27", "28", "29", "30", "32"]: PICKS.append((f"x/hits/hits/hit{n}.mp3.flac", f"hit_heavy_{n}", "hit"))


def pcm(path, filters):
    raw = subprocess.run(["ffmpeg", "-v", "error", "-i", path, "-af", filters, "-ac", "1", "-ar", "48000", "-f", "s16le", "-"],
                         capture_output=True, check=True).stdout
    a = array.array("h"); a.frombytes(raw)
    return a


def peak_rms_db(a):
    w = 480
    best = max(math.sqrt(sum(x * x for x in a[i:i + w]) / w) for i in range(0, max(1, len(a) - w), w // 2))
    return 20 * math.log10(max(best / 32768, 1e-9))


for src, name, kind in PICKS:
    if kind == "swing":
        base = "highpass=f=90"
        dur = len(pcm(src, "anull")) / 48000
        shape = f"afade=t=in:d=0.006,afade=t=out:st={max(0.0, dur - 0.07):.3f}:d=0.07"
        target = SWING_DB
    else:
        # start at the hit itself, keep 450 ms, let it die away
        base = "silenceremove=start_periods=1:start_threshold=-40dB:start_silence=0.004,highpass=f=45,atrim=0:0.45"
        shape = "afade=t=in:d=0.002,afade=t=out:st=0.28:d=0.17"
        target = HIT_DB
    shaped = pcm(src, f"{base},{shape}")
    gain = target - peak_rms_db(shaped)
    out = os.path.join(OUT, name + ".ogg")
    for attempt in range(4):  # encode, measure, correct
        subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", src, "-af",
                        f"{base},{shape},volume={gain:.2f}dB,alimiter=limit={0.85 if kind == "swing" else 0.75 if "sharp" in name else 0.6}:attack=1:release=40:level=disabled",
                        "-ac", "1", "-ar", "44100", "-c:a", "libvorbis", "-q:a", "5", out], check=True)
        check = pcm(out, "anull")
        off = target - peak_rms_db(check)
        if abs(off) < 0.4: break
        gain += off
    pk = 20 * math.log10(max(max(abs(x) for x in check) / 32768, 1e-9))
    print(f"{name:26s} gain {gain:+6.1f}dB -> loudest {peak_rms_db(check):6.1f} peak {pk:5.1f} len {len(check)/48000*1000:4.0f}ms "
          f"{os.path.getsize(out)//1024}KB")
