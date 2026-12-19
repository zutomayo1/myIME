#!/usr/bin/env python3
"""Turn the CC0 Kenney Interface Sounds picks into Zuto's short key-sound WAVs.

Sources (Kenney Interface Sounds, CC0 1.0, https://kenney.nl/assets/interface-sounds):
  shuidi  : drop_001 / drop_002 / drop_004 / drop_003
  fengling: glass_005 / glass_006 / glass_001 / glass_002
Modifications: trim silence, fade in/out, DC removal, loudness normalize to 44.1kHz mono 16-bit.
"""
import os
import sys
import wave

import numpy as np

SR = 44100

# value -> (source stem, max duration seconds, target rms)
PICKS = {
    ("shuidi", "standard"): ("drop_001", None, 0.042),
    ("shuidi", "space"): ("drop_002", None, 0.042),
    ("shuidi", "enter"): ("drop_004", None, 0.042),
    ("shuidi", "delete"): ("drop_003", 0.115, 0.040),
    ("fengling", "standard"): ("glass_005", None, 0.042),
    ("fengling", "space"): ("glass_006", None, 0.042),
    ("fengling", "enter"): ("glass_001", 0.240, 0.040),
    ("fengling", "delete"): ("glass_002", None, 0.040),
}


def read_wav(path):
    with wave.open(path, "rb") as w:
        assert w.getnchannels() == 1 and w.getsampwidth() == 2 and w.getframerate() == SR, path
        d = np.frombuffer(w.readframes(w.getnframes()), dtype="<i2").astype(np.float64) / 32768.0
    return d


def write_wav(path, d):
    pcm = np.clip(np.round(d * 32767.0), -32768, 32767).astype("<i2")
    with wave.open(path, "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes(pcm.tobytes())


def trim_and_shape(x, max_s):
    a = np.abs(x)
    start = max(0, int(np.argmax(a > 0.006)) - int(0.001 * SR))
    end = min(len(x), len(x) - int(np.argmax(a[::-1] > 0.002)) + int(0.006 * SR))
    if max_s is not None:
        end = min(end, start + int(max_s * SR))
    x = x[start:end].copy()
    x -= x.mean()
    n = len(x)
    fin = min(n // 4, int(0.001 * SR))
    fout = min(n // 3, int(0.010 * SR))
    if fin > 0:
        x[:fin] *= np.linspace(0.0, 1.0, fin) ** 2
    if fout > 0:
        x[-fout:] *= np.linspace(1.0, 0.0, fout) ** 2
    return x


def main():
    src_dir = sys.argv[1]
    out_dir = sys.argv[2]
    os.makedirs(out_dir, exist_ok=True)
    for (style, kind), (stem, max_s, rms_target) in PICKS.items():
        x = trim_and_shape(read_wav(os.path.join(src_dir, stem + ".ogg.wav")), max_s)
        rms = float(np.sqrt(np.mean(x * x)))
        gain = rms_target / rms
        peak = float(np.max(np.abs(x)))
        if peak * gain > 0.88:
            gain = 0.88 / peak
        y = x * gain
        name = f"kb_{style}_{kind}.wav"
        write_wav(os.path.join(out_dir, name), y)
        print(f"{name}: from {stem}.ogg  {len(y) / SR * 1000:.0f} ms  peak={np.max(np.abs(y)):.3f} rms={np.sqrt(np.mean(y * y)):.3f}  {os.path.getsize(os.path.join(out_dir, name))} bytes")


if __name__ == "__main__":
    main()
