"""Split a recording into takes and describe each: start, length, peak dBFS, RMS dBFS, zero-crossing
brightness (Hz), attack time (ms to peak). Usage: takes.py <audio> [min_gap_ms] [thresh_db]"""
import array, math, subprocess, sys

RATE = 48000

def load(path):
    raw = subprocess.run(["ffmpeg", "-v", "error", "-i", path, "-ac", "1", "-ar", str(RATE), "-f", "s16le", "-"],
                         capture_output=True, check=True).stdout
    a = array.array("h"); a.frombytes(raw)
    return a

def db(x):
    return 20 * math.log10(max(x, 1e-9))

FLOOR = [0.0]

def takes(a, gap_ms=150, thresh_db=12):
    """thresh_db: how far above the noise floor (10th percentile of 5 ms RMS) counts as sound."""
    win = RATE // 200  # 5 ms
    env = []
    for i in range(0, len(a) - win, win):
        seg = a[i:i + win]
        env.append(math.sqrt(sum(x * x for x in seg) / win) / 32768)
    floor = sorted(env)[len(env) // 10]
    FLOOR[0] = floor
    th = floor * 10 ** (thresh_db / 20)
    gap = gap_ms // 5
    out, start, quiet = [], None, 0
    for i, e in enumerate(env):
        if e > th:
            if start is None: start = i
            quiet = 0
        elif start is not None:
            quiet += 1
            if quiet > gap:
                out.append((start, i - quiet)); start = None; quiet = 0
    if start is not None: out.append((start, len(env) - 1))
    return [(s * win, (e + 1) * win) for s, e in out if (e - s) * 5 >= 40]

def describe(a, s, e):
    seg = a[s:e]
    pk = max(abs(x) for x in seg) / 32768
    rms = math.sqrt(sum(x * x for x in seg) / len(seg)) / 32768
    zc = sum(1 for i in range(1, len(seg)) if (seg[i - 1] < 0) != (seg[i] < 0))
    bright = zc / 2 / (len(seg) / RATE)
    ipk = max(range(len(seg)), key=lambda i: abs(seg[i]))
    clip = sum(1 for x in seg if abs(x) >= 32700)
    return pk, rms, bright, ipk / RATE * 1000, clip

if __name__ == "__main__":
    path = sys.argv[1]
    gap = int(sys.argv[2]) if len(sys.argv) > 2 else 150
    th = float(sys.argv[3]) if len(sys.argv) > 3 else 12
    a = load(path)
    tk = takes(a, gap, th)
    print(f"  noise floor {db(FLOOR[0]):.1f} dBFS")
    for n, (s, e) in enumerate(tk):
        pk, rms, br, att, clip = describe(a, s, e)
        print(f"  take {n:2d} @{s / RATE:6.2f}s len {(e - s) / RATE * 1000:5.0f}ms peak {db(pk):6.1f} rms {db(rms):6.1f} "
              f"snr {db(rms) - db(FLOOR[0]):5.1f}dB bright {br:6.0f}Hz attack {att:4.0f}ms clip {clip}")
