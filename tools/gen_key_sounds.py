#!/usr/bin/env python3
"""Synthesize the two extra Zuto key-sound styles (qingci / muyu) as short WAV files.

Only numpy + the standard library are used. The sounds are original modal/click
synthesis (no samples, no third-party assets), 44.1 kHz / mono / 16-bit PCM.

Usage:  python tools/gen_key_sounds.py [output_dir]
Default output_dir: app/src/main/res/raw
"""
import os
import sys
import wave

import numpy as np

SR = 44100


def _env(n, attack_ms=0.25):
    t = np.arange(n) / SR
    return 1.0 - np.exp(-t / (attack_ms * 1e-3))


def noise_burst(duration_s, center_hz, width_oct, tau_ms, amp, seed, attack_ms=0.15):
    """Band-limited noise click shaped by a fast attack + exponential decay."""
    n = max(8, int(round(duration_s * SR)))
    t = np.arange(n) / SR
    rng = np.random.default_rng(seed)
    noise = rng.standard_normal(n)
    env = (1.0 - np.exp(-t / (attack_ms * 1e-3))) * np.exp(-t / (tau_ms * 1e-3))
    sig = noise * env
    spec = np.fft.rfft(sig)
    freqs = np.fft.rfftfreq(n, 1.0 / SR)
    logs = np.log2(np.maximum(freqs, 1.0) / center_hz)
    mask = np.exp(-0.5 * (logs / width_oct) ** 2)
    mask[freqs < 60.0] = 0.0
    return np.fft.irfft(spec * mask, n) * amp


def modal(duration_s, freqs, amps, decays_ms, bend=0.0, bend_tau_ms=6.0,
          attack_ms=0.35, phase_random=True, seed=0):
    """Sum of exponentially damped sinusoids with an optional fast pitch glide."""
    n = int(round(duration_s * SR))
    t = np.arange(n) / SR
    out = np.zeros(n)
    rng = np.random.default_rng(seed)
    for i, (f, a, d) in enumerate(zip(freqs, amps, decays_ms)):
        # integral of f * (1 + bend * exp(-t / bend_tau))
        tau = bend_tau_ms * 1e-3
        phase = 2.0 * np.pi * f * (t + bend * tau * (1.0 - np.exp(-t / tau)))
        if phase_random:
            phase = phase + rng.uniform(0.0, 2.0 * np.pi)
        out += a * np.sin(phase) * np.exp(-t / (d * 1e-3))
    return out * _env(n, attack_ms)


def fade_edges(sig, fade_in_ms=0.15, fade_out_ms=6.0):
    n = len(sig)
    a = min(n // 2, int(SR * fade_in_ms / 1000))
    b = min(n // 2, int(SR * fade_out_ms / 1000))
    if a > 0:
        sig[:a] *= np.linspace(0.0, 1.0, a) ** 2
    if b > 0:
        sig[-b:] *= np.linspace(1.0, 0.0, b) ** 2
    return sig


def finish(sig, duration_s, peak_target=0.74, rms_target=None):
    n = int(round(duration_s * SR))
    if len(sig) < n:
        sig = np.pad(sig, (0, n - len(sig)))
    sig = sig[:n].copy()
    sig = fade_edges(sig, 0.15, 8.0)
    # remove any DC left by the modal sum
    sig -= sig.mean()
    peak = np.max(np.abs(sig))
    if peak > 0:
        sig *= peak_target / peak
    if rms_target is not None:
        rms = np.sqrt(np.mean(sig ** 2))
        if rms > 0:
            gain = rms_target / rms
            if np.max(np.abs(sig * gain)) <= 0.92:
                sig *= gain
    return sig


# ----------------------------------------------------------------------------
# 青瓷 (qingci): a crisp, bright porcelain "tink".
# ----------------------------------------------------------------------------

def qingci(kind):
    standard = dict(
        duration=0.110,
        pitch=1.0,
        decay=1.0,
        click=1.0,
        body=1.0,
        low=0.16,
    )
    params = {
        "standard": standard,
        "space": dict(duration=0.160, pitch=0.78, decay=1.35, click=0.72, body=1.18, low=0.24),
        "enter": dict(duration=0.175, pitch=1.12, decay=1.55, click=0.9, body=1.05, low=0.12),
        "delete": dict(duration=0.075, pitch=0.92, decay=0.55, click=1.05, body=0.9, low=0.18),
    }[kind]

    p = params["pitch"]
    d = params["decay"]
    # Porcelain cup partials: body, two dominant ring modes, and two airy ones.
    freqs = np.array([1080.0, 2260.0, 3380.0, 4980.0, 6550.0]) * p
    amps = np.array([0.34, 0.62, 0.44, 0.26, 0.11]) * np.array([params["body"], 1.0, 1.0, 1.0, 1.0])
    decays = np.array([13.0, 22.0, 17.0, 11.5, 7.5]) * d

    total = params["duration"]
    sig = modal(total, freqs, amps, decays, bend=0.012, bend_tau_ms=3.0,
                attack_ms=0.30, seed=11)
    # A small low "body" tick keeps the tink from sounding thin on a phone speaker.
    sig += modal(total, np.array([238.0 * p]), np.array([params["low"]]),
                 np.array([19.0 * d]), bend=0.05, bend_tau_ms=5.0,
                 attack_ms=0.7, seed=12)
    # Contact noise: one bright ceramic tick plus a softer mid tick.
    n_total = int(round(total * SR))
    click_hi = noise_burst(total, 4200.0 * p, 0.95, 1.15 * (0.8 + 0.2 * d), 0.52 * params["click"], seed=21)
    click_mid = noise_burst(total, 1900.0 * p, 1.15, 2.0 * (0.8 + 0.2 * d), 0.26 * params["click"], seed=22)
    sig[:len(click_hi)] += click_hi
    sig[:len(click_mid)] += click_mid

    # Enter gets a tiny sparkling echo (same pitch, 55 ms later, quiet) to feel like a confirmation.
    if kind == "enter":
        echo_at = int(0.058 * SR)
        tail = sig[:n_total - echo_at].copy() * 0.22
        sig[echo_at:] += tail

    return finish(sig, total, peak_target=0.72, rms_target={"standard": 0.040, "space": 0.037,
                                                             "enter": 0.040, "delete": 0.038}[kind])


# ----------------------------------------------------------------------------
# 木鱼 (muyu): a warm, hollow wooden knock.
# ----------------------------------------------------------------------------

def muyu(kind):
    base = dict(
        duration=0.170,
        pitch=1.0,
        decay=1.0,
        click=1.0,
        body=1.0,
        low=1.0,
    )
    params = {
        "standard": base,
        "space": dict(duration=0.205, pitch=0.82, decay=1.22, click=0.72, body=1.15, low=1.25),
        "enter": dict(duration=0.215, pitch=1.14, decay=1.30, click=0.88, body=1.05, low=0.9),
        "delete": dict(duration=0.100, pitch=1.04, decay=0.52, click=1.12, body=0.92, low=0.95),
    }[kind]

    f0 = 486.0 * params["pitch"]
    ratios = np.array([1.0, 1.57, 2.34, 3.03, 4.08])
    amps = np.array([1.0, 0.52, 0.30, 0.16, 0.075]) * params["body"]
    decays = np.array([40.0, 26.0, 17.0, 11.0, 8.0]) * params["decay"]

    total = params["duration"]
    sig = modal(total, f0 * ratios, amps, decays, bend=0.075, bend_tau_ms=5.5,
                attack_ms=0.55, seed=31)
    # Hollow-body low thump.
    sig += modal(total, np.array([132.0 * params["pitch"]]), np.array([0.18 * params["low"]]),
                 np.array([24.0 * params["decay"]]), bend=0.10, bend_tau_ms=7.0,
                 attack_ms=1.2, seed=32)
    # Soft wooden mallet contact.
    mallet = noise_burst(total, 1750.0 * params["pitch"], 1.25, 1.6 * (0.8 + 0.2 * params["decay"]),
                         0.28 * params["click"], seed=41)
    sig[:len(mallet)] += mallet

    # Enter: let the block ring a little brighter with a quiet upper harmonic.
    if kind == "enter":
        sig += modal(total, np.array([f0 * 1.5]), np.array([0.16]), np.array([34.0 * params["decay"]]),
                     attack_ms=1.0, seed=33)

    return finish(sig, total, peak_target=0.76, rms_target={"standard": 0.040, "space": 0.040,
                                                             "enter": 0.040, "delete": 0.042}[kind])


# ----------------------------------------------------------------------------
# 红轴 / 茶轴 / 静电容：和 Rain75 一样适合长时间打字的短促敲击（线性 / 微段落 / 厚实）。
# ----------------------------------------------------------------------------

def _switch_click(kind, base_freq, ratios, amps, decays, bend, click_hz, click_amp, durations, rms, seed):
    params = {
        "standard": dict(duration=durations[0], pitch=1.0, decay=1.0, click=1.0, body=1.0, low=1.0),
        "space": dict(duration=durations[1], pitch=0.84, decay=1.25, click=0.74, body=1.13, low=1.18),
        "enter": dict(duration=durations[2], pitch=1.10, decay=1.38, click=0.87, body=1.02, low=0.9),
        "delete": dict(duration=durations[3], pitch=1.05, decay=0.56, click=1.08, body=0.9, low=0.95),
    }[kind]
    p, d, total = params["pitch"], params["decay"], params["duration"]
    freqs = np.array([base_freq * p * r for r in ratios])
    a = np.array(amps) * np.array([params["body"]] + [1.0] * (len(amps) - 1))
    dec = np.array(decays) * d
    sig = modal(total, freqs, a, dec, bend=bend, bend_tau_ms=5.5, attack_ms=0.5, seed=seed)
    sig += modal(total, np.array([base_freq * 0.49 * p]), np.array([0.2 * params["low"]]),
                 np.array([30.0 * d]), bend=0.08, bend_tau_ms=7.0, attack_ms=1.1, seed=seed + 1)
    click = noise_burst(total, click_hz * p, 0.85, 1.5 * (0.8 + 0.2 * d), click_amp * params["click"], seed=seed + 2)
    sig[:len(click)] += click
    return finish(sig, total, peak_target=0.74, rms_target=rms[kind])


def hongzhou(kind):
    return _switch_click(kind, 196.0, [1.0, 2.0, 4.33, 6.73, 10.1], [0.95, 0.55, 0.30, 0.14, 0.06],
                         [36.0, 23.0, 14.0, 9.0, 6.0], 0.05, 2600.0, 0.34,
                         (0.105, 0.150, 0.165, 0.078),
                         {"standard": 0.040, "space": 0.039, "enter": 0.040, "delete": 0.042}, 101)


def chazhou(kind):
    params = {
        "standard": (0.112, 1.0, 1.0), "space": (0.158, 0.85, 1.24),
        "enter": (0.172, 1.10, 1.38), "delete": (0.082, 1.05, 0.56),
    }[kind]
    total, p, d = params
    t = np.arange(int(round(total * SR))) / SR
    sig = modal(total, np.array([232.0 * p * r for r in [1.0, 2.01, 4.05, 6.29, 9.66]]),
                np.array([0.90, 0.58, 0.34, 0.16, 0.08]), np.array([30.0, 20.0, 13.0, 9.0, 6.0]) * d,
                bend=0.06, bend_tau_ms=5.0, attack_ms=0.45, seed=201)
    hi = noise_burst(total, 3300.0 * p, 0.9, 1.25 * (0.8 + 0.2 * d), 0.48, seed=202)
    mid = noise_burst(total, 1400.0 * p, 1.0, 2.4 * (0.8 + 0.2 * d), 0.22, seed=203)
    sig[:len(hi)] += hi
    sig[:len(mid)] += mid
    return finish(sig, total, peak_target=0.74,
                  rms_target={"standard": 0.040, "space": 0.039, "enter": 0.040, "delete": 0.042}[kind])


def jingdianrong(kind):
    return _switch_click(kind, 158.0, [1.0, 2.0, 3.95, 5.9], [1.0, 0.66, 0.34, 0.16],
                         [44.0, 29.0, 18.0, 11.0], 0.07, 1900.0, 0.28,
                         (0.125, 0.175, 0.190, 0.090),
                         {"standard": 0.040, "space": 0.039, "enter": 0.040, "delete": 0.042}, 301)


def write_wav(path, sig):
    data = np.clip(np.round(sig * 32767.0), -32768, 32767).astype("<i2")
    with wave.open(path, "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes(data.tobytes())


def main():
    out_dir = sys.argv[1] if len(sys.argv) > 1 else os.path.join(
        os.path.dirname(os.path.abspath(__file__)), "..", "app", "src", "main", "res", "raw")
    os.makedirs(out_dir, exist_ok=True)
    for family, fn in (("qingci", qingci), ("muyu", muyu),
                       ("hongzhou", hongzhou), ("chazhou", chazhou), ("jingdianrong", jingdianrong)):
        for kind in ("standard", "space", "enter", "delete"):
            sig = fn(kind)
            name = f"kb_{family}_{kind}.wav"
            path = os.path.join(out_dir, name)
            write_wav(path, sig)
            peak = float(np.max(np.abs(sig)))
            rms = float(np.sqrt(np.mean(sig ** 2)))
            print(f"{name}: {len(sig) / SR * 1000:.0f} ms, peak {peak:.3f}, rms {rms:.3f}, {os.path.getsize(path)} bytes")


if __name__ == "__main__":
    main()
