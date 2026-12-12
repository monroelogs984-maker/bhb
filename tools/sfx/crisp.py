"""Per file: event length and rise (10 ms RMS, within 30 dB of the loudest), energy above 3 kHz and 6 kHz
relative to the whole sound, and clipped samples. Crisp swings: rise <= 60 ms, length <= 250 ms, >3k >= -15 dB."""
import array, math, subprocess, sys
R = 48000
def pcm(p, af="anull"):
    raw = subprocess.run(["ffmpeg", "-v", "error", "-i", p, "-af", af, "-ac", "1", "-ar", str(R), "-f", "f32le", "-"],
                         capture_output=True, check=True).stdout
    a = array.array("f"); a.frombytes(raw); return a
def rms(a): return math.sqrt(sum(x * x for x in a) / max(1, len(a)))
for p in sys.argv[1:]:
    a = pcm(p)
    if not a: continue
    W = R // 100
    env = [rms(a[i:i + W]) for i in range(0, len(a) - W, W)]
    pk = max(env); ip = env.index(pk)
    on = [i for i, e in enumerate(env) if e > pk * 10 ** (-30 / 20)]
    s, e = on[0], on[-1]
    full = rms(a[s * W:(e + 1) * W])
    h3 = rms(pcm(p, "highpass=f=3000,highpass=f=3000,highpass=f=3000")[s * W:(e + 1) * W])
    h6 = rms(pcm(p, "highpass=f=6000,highpass=f=6000,highpass=f=6000")[s * W:(e + 1) * W])
    clip = sum(1 for x in a if abs(x) >= 0.995)
    d = lambda x: 20 * math.log10(max(x, 1e-9) / full)
    print(f"{p.split('/')[-1][:44]:44s} len {(e - s + 1) * 10:4d}ms rise {(ip - s) * 10:3d}ms >3k {d(h3):6.1f} >6k {d(h6):6.1f} clip {clip}")
