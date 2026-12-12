"""Describe single-event files: length, peak, rms(peak 10ms window), tail(ms above -40 dB re peak), brightness."""
import sys, math
sys.path.insert(0, sys.argv[0].rsplit('/', 1)[0])
from takes import load, db, RATE
for path in sys.argv[1:]:
    a = load(path)
    W = RATE // 100
    env = [math.sqrt(sum(x * x for x in a[i:i + W]) / W) / 32768 for i in range(0, len(a) - W, W)]
    if not env: continue
    p = max(range(len(env)), key=lambda i: env[i])
    pk = env[p]
    start = next(i for i, e in enumerate(env) if e > pk * 0.01)
    end = max(i for i, e in enumerate(env) if e > pk * 0.01)
    seg = a[start * W:(end + 1) * W]
    zc = sum(1 for i in range(1, len(seg)) if (seg[i - 1] < 0) != (seg[i] < 0))
    floor = sorted(env)[len(env) // 10]
    samp = max(abs(x) for x in a) / 32768
    print(f"{path.split('/')[-1]:28s} file {len(a)/RATE*1000:5.0f}ms event {(end-start+1)*10:4d}ms attack {(p-start)*10:3d}ms "
          f"peak {db(samp):5.1f} rms {db(pk):6.1f} floor {db(floor):6.1f} bright {zc/2/(len(seg)/RATE):5.0f}Hz")
