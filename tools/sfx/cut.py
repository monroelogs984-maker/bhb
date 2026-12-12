"""Find each swing/hit in a recording by its loudness peak and cut it out.
Usage: cut.py <audio> <out_prefix> [min_snr_db=25] [min_spacing_ms=400]
Prints one line per cut; writes <out_prefix>_NN.wav (48 kHz mono, raw cut, no processing)."""
import array, math, subprocess, sys, wave

RATE = 48000
WIN = RATE // 100  # 10 ms

def load(path):
    raw = subprocess.run(["ffmpeg", "-v", "error", "-i", path, "-ac", "1", "-ar", str(RATE), "-f", "s16le", "-"],
                         capture_output=True, check=True).stdout
    a = array.array("h"); a.frombytes(raw)
    return a

def db(x):
    return 20 * math.log10(max(x, 1e-9))

def main():
    path, prefix = sys.argv[1], sys.argv[2]
    min_snr = float(sys.argv[3]) if len(sys.argv) > 3 else 25
    spacing = int(sys.argv[4]) if len(sys.argv) > 4 else 400
    a = load(path)
    env = [db(math.sqrt(sum(x * x for x in a[i:i + WIN]) / WIN) / 32768) for i in range(0, len(a) - WIN, WIN)]
    floor = sorted(env)[len(env) // 10]
    order = sorted(range(len(env)), key=lambda i: -env[i])
    peaks = []
    for i in order:
        if env[i] < floor + min_snr: break
        if all(abs(i - p) * 10 >= spacing for p in peaks): peaks.append(i)
    peaks.sort()
    print(f"  floor {floor:.1f} dBFS, {len(peaks)} cuts")
    for n, p in enumerate(peaks):
        lo = p
        while lo > 0 and env[lo - 1] > floor + 8 and (p - lo) < 40: lo -= 1
        hi = p
        while hi < len(env) - 1 and env[hi + 1] > floor + 8 and (hi - p) < 60: hi += 1
        lo = max(0, lo - 3); hi = min(len(env) - 1, hi + 3)  # 30 ms margins
        seg = a[lo * WIN:(hi + 1) * WIN]
        out = f"{prefix}_{n:02d}.wav"
        with wave.open(out, "wb") as w:
            w.setnchannels(1); w.setsampwidth(2); w.setframerate(RATE); w.writeframes(seg.tobytes())
        rise = (p - lo) * 10
        print(f"  {out.split('/')[-1]}: @{lo / 100:6.2f}s len {(hi - lo + 1) * 10:4d}ms peak-rms {env[p]:6.1f} "
              f"snr {env[p] - floor:5.1f}dB rise {rise:3d}ms fall {(hi - p) * 10:3d}ms")

main()
