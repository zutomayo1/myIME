#!/usr/bin/env python3
"""Process CC0 sample picks for the four new Zuto key-sound styles.

Sources (all CC0 1.0):
  cherry  : Unicae Games "Keyboard Soundpack #1" (OpenGameArt) single keypresses
  qinxian : Kenney Interface Sounds pluck_001/002, with resample pitch variants
  muqin   : VCSL marimba (sgossner/VCSL) C4/F3/F5/B4 medium hits
  qipao   : rubberduck "40 CC0 water / splash / slime SFX" bubble_01/02/03
"""
import os
import sys
import wave

import numpy as np

SR = 44100

# style, kind -> (file in wav dir, max seconds, pitch factor, fade out ms, rms target)
PICKS = {
    ("cherry", "standard"): ("k_keypress-006.wav", 0.150, 1.0, 22.0, 0.044),
    ("cherry", "space"): ("k_keypress-030.wav", 0.180, 1.0, 24.0, 0.044),
    ("cherry", "enter"): ("k_keypress-017.wav", 0.180, 1.0, 24.0, 0.046),
    ("cherry", "delete"): ("k_keypress-004.wav", 0.120, 1.0, 18.0, 0.042),
    ("qinxian", "standard"): ("pluck_001.ogg.wav", None, 1.0, 3.0, 0.042),
    ("qinxian", "space"): ("pluck_001.ogg.wav", None, 0.75, 3.0, 0.042),
    ("qinxian", "enter"): ("pluck_002.ogg.wav", None, 1.0, 3.0, 0.042),
    ("qinxian", "delete"): ("pluck_001.ogg.wav", None, 1.30, 3.0, 0.040),
    ("muqin", "standard"): ("mm_Marimba_hit_Outrigger_C4_med_01.wav", 0.260, 1.0, 60.0, 0.036),
    ("muqin", "space"): ("mm_Marimba_hit_Outrigger_F3_med_01.wav", 0.330, 1.0, 70.0, 0.036),
    ("muqin", "enter"): ("mm_Marimba_hit_Outrigger_F5_med_01.wav", 0.360, 1.0, 80.0, 0.036),
    ("muqin", "delete"): ("mm_Marimba_hit_Outrigger_B4_med_01.wav", 0.160, 1.0, 45.0, 0.034),
    ("qipao", "standard"): ("bubble_02.ogg.wav", 0.250, 1.0, 35.0, 0.040),
    ("qipao", "space"): ("bubble_01.ogg.wav", 0.360, 1.0, 50.0, 0.040),
    ("qipao", "enter"): ("bubble_03.ogg.wav", 0.400, 1.0, 50.0, 0.040),
    ("qipao", "delete"): ("bubble_02.ogg.wav", 0.210, 1.30, 30.0, 0.040),
}


def read_wav(path):
    with wave.open(path, "rb") as w:
        assert w.getnchannels() == 1 and w.getsampwidth() == 2 and w.getframerate() == SR, path
        return np.frombuffer(w.readframes(w.getnframes()), dtype="<i2").astype(np.float64) / 32768.0


def write_wav(path, d):
    pcm = np.clip(np.round(d * 32767.0), -32768, 32767).astype("<i2")
    with wave.open(path, "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes(pcm.tobytes())


def pitch_resample(x, factor):
    if abs(factor - 1.0) < 1e-6:
        return x
    n = int(round(len(x) / factor))
    return np.interp(np.arange(n) * factor, np.arange(len(x)), x)


def trim(x, max_s, fade_out_ms):
    a = np.abs(x)
    peak = a.max()
    if peak <= 0:
        return x
    start = max(0, int(np.argmax(a > peak * 0.02)) - int(0.001 * SR))
    end = min(len(x), len(x) - int(np.argmax(a[::-1] > peak * 0.004)) + int(0.006 * SR))
    if max_s is not None:
        end = min(end, start + int(max_s * SR))
    x = x[start:end].copy()
    x -= x.mean()
    n = len(x)
    fin = min(n // 4, int(0.0015 * SR))
    fout = min(n // 2, int(fade_out_ms / 1000.0 * SR))
    if fin > 0:
        x[:fin] *= np.linspace(0.0, 1.0, fin) ** 2
    if fout > 0:
        x[-fout:] *= np.linspace(1.0, 0.0, fout) ** 2
    return x


def main():
    src_dir, out_dir = sys.argv[1], sys.argv[2]
    os.makedirs(out_dir, exist_ok=True)
    for (style, kind), (name, max_s, factor, fade_ms, rms_target) in PICKS.items():
        x = read_wav(os.path.join(src_dir, name))
        x = pitch_resample(x, factor)
        x = trim(x, max_s, fade_ms)
        rms = float(np.sqrt(np.mean(x * x)))
        gain = rms_target / rms
        peak = float(np.max(np.abs(x)))
        if peak * gain > 0.88:
            gain = 0.88 / peak
        y = x * gain
        out = f"kb_{style}_{kind}.wav"
        write_wav(os.path.join(out_dir, out), y)
        sp = np.abs(np.fft.rfft(y[: min(len(y), int(0.08 * SR))] * np.hanning(min(len(y), int(0.08 * SR)))))
        fr = np.fft.rfftfreq(min(len(y), int(0.08 * SR)), 1.0 / SR)
        centroid = float((sp * fr).sum() / max(sp.sum(), 1e-9))
        print(f"{out:28s} <- {name:44s} {len(y) / SR * 1000:4.0f} ms  peak={np.max(np.abs(y)):.3f} rms={np.sqrt(np.mean(y * y)):.3f} centroid={centroid:.0f}Hz")


if __name__ == "__main__":
    main()
