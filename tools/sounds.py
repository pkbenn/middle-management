#!/usr/bin/env python3
"""Synthesizes the mod's sounds (no samples, no licenses) and encodes them as Ogg Vorbis.

Run from the repo root: python3 tools/sounds.py
Writes src/main/resources/assets/middlemanagement/sounds/*.ogg and sounds.json. Needs numpy and ffmpeg.
"""
import json
import os
import subprocess
import tempfile
import wave

import numpy as np

RATE = 44100
OUT = "src/main/resources/assets/middlemanagement/sounds"
rng = np.random.default_rng(1414)


def t(seconds):
    return np.arange(int(RATE * seconds)) / RATE


def env(n, attack=0.005, release=0.05):
    """Linear attack, linear release, flat in between (avoids clicks)."""
    e = np.ones(n)
    a = max(1, int(attack * RATE))
    r = max(1, int(release * RATE))
    e[:a] = np.linspace(0, 1, a)
    e[-r:] *= np.linspace(1, 0, r)
    return e


def decay(n, seconds):
    return np.exp(-np.arange(n) / (seconds * RATE))


def lowpass(x, cutoff):
    """One-pole low-pass; cutoff may be a number or an array (a sweep)."""
    cut = np.broadcast_to(np.asarray(cutoff, dtype=float), x.shape)
    a = np.exp(-2 * np.pi * cut / RATE)
    y = np.zeros_like(x)
    prev = 0.0
    for i in range(len(x)):
        prev = (1 - a[i]) * x[i] + a[i] * prev
        y[i] = prev
    return y


def highpass(x, cutoff):
    return x - lowpass(x, cutoff)


def bell(freq, seconds, partials=((1, 1.0), (2.0, 0.5), (2.76, 0.35), (5.4, 0.15)), ring=0.6):
    tt = t(seconds)
    out = np.zeros_like(tt)
    for ratio, amp in partials:
        out += amp * np.sin(2 * np.pi * freq * ratio * tt) * decay(len(tt), ring / ratio ** 0.5)
    return out * env(len(tt), 0.002, 0.05)


def square(freq, seconds, softness=6):
    tt = t(seconds)
    s = np.zeros_like(tt)
    for k in range(1, softness * 2, 2):
        s += np.sin(2 * np.pi * freq * k * tt) / k
    return s


def place(*parts):
    """Mixes (start_seconds, samples) pairs into one track."""
    end = max(int(start * RATE) + len(x) for start, x in parts)
    out = np.zeros(end)
    for start, x in parts:
        i = int(start * RATE)
        out[i:i + len(x)] += x
    return out


def normalize(x, peak):
    m = np.max(np.abs(x))
    return x if m == 0 else x / m * peak


# ---------------------------------------------------------------------------------------------------- the sounds

def terminal_click():
    n = int(0.035 * RATE)
    noise = highpass(rng.standard_normal(n), 1800) * decay(n, 0.006)
    tick = np.sin(2 * np.pi * 2400 * t(0.035)) * decay(n, 0.004)
    return normalize(noise * 0.7 + tick * 0.5, 0.6)


def terminal_boot():
    tt = t(0.32)
    f = np.linspace(380, 1150, len(tt))
    chirp = np.sin(2 * np.pi * np.cumsum(f) / RATE) * env(len(tt), 0.01, 0.08) * 0.35
    hum = np.sin(2 * np.pi * 60 * tt) * 0.15 * env(len(tt), 0.02, 0.1)
    beep1 = square(1320, 0.06, 3) * env(int(0.06 * RATE), 0.003, 0.02) * 0.25
    beep2 = square(1760, 0.08, 3) * env(int(0.08 * RATE), 0.003, 0.03) * 0.25
    return normalize(place((0, chirp + hum), (0.33, beep1), (0.42, beep2)), 0.55)


def elevator_ding():
    return normalize(bell(1046.5, 1.6, ring=0.9), 0.7)


def keycard_accept():
    b = lambda f: square(f, 0.07, 3) * env(int(0.07 * RATE), 0.003, 0.02)
    return normalize(place((0, b(1318.5)), (0.085, b(1760))), 0.5)


def keycard_deny():
    tt = t(0.32)
    buzz = square(196, 0.32, 8) * (0.75 + 0.25 * np.sin(2 * np.pi * 30 * tt)) * env(len(tt), 0.005, 0.04)
    return normalize(lowpass(buzz, 2500), 0.5)


def transit_whoosh():
    n = int(0.9 * RATE)
    sweep = np.concatenate([np.linspace(300, 6000, n // 2), np.linspace(6000, 600, n - n // 2)])
    noise = lowpass(rng.standard_normal(n), sweep) * np.sin(np.linspace(0, np.pi, n)) ** 1.5
    tt = t(0.9)
    tone = np.sin(2 * np.pi * np.cumsum(np.linspace(220, 880, n)) / RATE) * 0.15 * np.sin(np.linspace(0, np.pi, n))
    return normalize(noise + tone, 0.6)


def task_filed():
    n = int(0.25 * RATE)
    thump = np.sin(2 * np.pi * np.cumsum(np.linspace(140, 55, n)) / RATE) * decay(n, 0.05)
    slap = lowpass(rng.standard_normal(n), 2500) * decay(n, 0.012)
    paper = highpass(rng.standard_normal(n), 3000) * decay(n, 0.03) * 0.25
    return normalize(thump + slap * 0.6 + paper, 0.7)


def promotion_chime():
    notes = [(0.0, 1046.5), (0.14, 1318.5), (0.28, 1568.0), (0.42, 2093.0)]
    parts = [(s, bell(f, 1.4 if i == 3 else 0.7, ring=0.7 if i == 3 else 0.35) * (1.0 if i == 3 else 0.7))
             for i, (s, f) in enumerate(notes)]
    return normalize(place(*parts), 0.65)


def vending_dispense():
    tt = t(0.55)
    motor = sum(np.sin(2 * np.pi * 95 * k * tt) / k for k in range(1, 8)) * (0.8 + 0.2 * np.sin(2 * np.pi * 7 * tt))
    motor = lowpass(motor, 900) * env(len(tt), 0.04, 0.08) * 0.35
    n = int(0.3 * RATE)
    clunk = np.sin(2 * np.pi * np.cumsum(np.linspace(180, 70, n)) / RATE) * decay(n, 0.04)
    rattle = lowpass(rng.standard_normal(n), 3000) * decay(n, 0.05) * 0.5
    return normalize(place((0, motor), (0.5, clunk + rattle)), 0.65)


def synthesizer_run():
    tt = t(1.1)
    f = np.linspace(90, 260, len(tt))
    phase = 2 * np.pi * np.cumsum(f) / RATE
    hum = sum(np.sin(phase * k) / k ** 1.3 for k in range(1, 9))
    shimmer = np.sin(2 * np.pi * np.cumsum(f * 9) / RATE) * 0.12 * (0.5 + 0.5 * np.sin(2 * np.pi * 11 * tt))
    return normalize((hum * 0.5 + shimmer) * env(len(tt), 0.08, 0.3), 0.55)


def office_hum():
    """Three seconds of computer fan and fluorescent hum, faded at both ends. Played quietly and often by desks."""
    tt = t(3.0)
    hum = (np.sin(2 * np.pi * 120 * tt) + 0.5 * np.sin(2 * np.pi * 240 * tt) + 0.2 * np.sin(2 * np.pi * 360 * tt))
    fan = lowpass(rng.standard_normal(len(tt)), 700) * 3.0
    whine = np.sin(2 * np.pi * 7800 * tt) * 0.02
    fade = np.sin(np.linspace(0, np.pi, len(tt))) ** 0.8
    return normalize((hum * 0.35 + fan * 0.6 + whine) * fade, 0.45)


def laser_shot():
    """A bright blaster zap: a fast falling chirp with a little crackle, under a fifth of a second."""
    tt = t(0.2)
    f = 3200 * np.exp(-tt * 18) + 260
    phase = 2 * np.pi * np.cumsum(f) / RATE
    zap = np.sin(phase) + 0.35 * np.sign(np.sin(phase * 2.01))
    crackle = highpass(rng.standard_normal(len(tt)), 3000) * 0.25 * decay(len(tt), 0.03)
    return normalize((zap * decay(len(tt), 0.07) + crackle) * env(len(tt), 0.002, 0.04), 0.6)


def shield_buzz():
    """A personal shield taking a hit: a low electric buzz that warbles and sags, with a bright shimmer on top."""
    tt = t(0.5)
    f = 140 * np.exp(-tt * 1.2)
    phase = 2 * np.pi * np.cumsum(f) / RATE
    saw = 2 * ((phase / (2 * np.pi)) % 1.0) - 1
    buzz = lowpass(saw, 1800) * (0.6 + 0.4 * np.sin(2 * np.pi * 32 * tt))
    shimmer = np.sin(2 * np.pi * (900 + 120 * np.sin(2 * np.pi * 9 * tt)) * tt) * 0.25 * decay(len(tt), 0.15)
    crackle = highpass(rng.standard_normal(len(tt)), 2500) * 0.12 * decay(len(tt), 0.05)
    return normalize((buzz + shimmer + crackle) * env(len(tt), 0.004, 0.18), 0.6)


SOUNDS = {
    "terminal_click": (terminal_click, "Terminal key clacks"),
    "terminal_boot": (terminal_boot, "Terminal starts up"),
    "elevator_ding": (elevator_ding, "Elevator dings"),
    "keycard_accept": (keycard_accept, "Keycard accepted"),
    "keycard_deny": (keycard_deny, "Keycard denied"),
    "transit_whoosh": (transit_whoosh, "Transit pad whooshes"),
    "task_filed": (task_filed, "Assignment stamped"),
    "promotion_chime": (promotion_chime, "Promotion chimes"),
    "vending_dispense": (vending_dispense, "Vending machine dispenses"),
    "synthesizer_run": (synthesizer_run, "Synthesizer hums"),
    "office_hum": (office_hum, "Office computers hum"),
    "laser_shot": (laser_shot, "Laser fires"),
    "shield_buzz": (shield_buzz, "Shield buzzes"),
}


def write_ogg(name, samples):
    pcm = (np.clip(samples, -1, 1) * 32767).astype(np.int16)
    with tempfile.NamedTemporaryFile(suffix=".wav", delete=False) as tmp:
        path = tmp.name
    with wave.open(path, "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(RATE)
        w.writeframes(pcm.tobytes())
    out = os.path.join(OUT, name + ".ogg")
    subprocess.run(["ffmpeg", "-loglevel", "error", "-y", "-i", path, "-c:a", "libvorbis", "-q:a", "4", out], check=True)
    os.remove(path)


def main():
    os.makedirs(OUT, exist_ok=True)
    manifest = {}
    for name, (make, subtitle) in SOUNDS.items():
        write_ogg(name, make())
        manifest[name] = {"sounds": ["middlemanagement:" + name], "subtitle": "middlemanagement.subtitle." + name}
    with open("src/main/resources/assets/middlemanagement/sounds.json", "w") as f:
        json.dump(manifest, f, indent=2)
        f.write("\n")
    lang_path = "src/main/resources/assets/middlemanagement/lang/en_us.json"
    with open(lang_path) as f:
        lang = json.load(f)
    for name, (_, subtitle) in SOUNDS.items():
        lang["middlemanagement.subtitle." + name] = subtitle
    with open(lang_path, "w") as f:
        json.dump(lang, f, indent=2, ensure_ascii=False)
        f.write("\n")
    print(len(SOUNDS), "sounds written to", OUT)


if __name__ == "__main__":
    main()
