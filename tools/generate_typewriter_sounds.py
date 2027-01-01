#!/usr/bin/env python3
"""Generate typewriter key-press WAV assets for the Typewriter Effect patch.

The WAV files are generated in CI instead of being committed as binaries.
Sounds: 4 clack variants, a deeper spacebar thock, enter clack + margin bell.
"""
import math
import os
import random
import struct
import wave

SR = 44100
OUT = os.path.join(os.path.dirname(__file__), "..",
                   "extensions/extension/src/main/res/raw")


def write_wav(name, samples):
    os.makedirs(OUT, exist_ok=True)
    path = os.path.join(OUT, name)
    frames = b"".join(
        struct.pack("<h", max(-32767, min(32767, int(s * 32767))))
        for s in samples)
    with wave.open(path, "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes(frames)
    print("wrote", path, len(samples), "samples")


def clack(seed, dur=0.11, body_hz=1900, thump_hz=170):
    rnd = random.Random(seed)
    n = int(SR * dur)
    out = []
    for i in range(n):
        t = i / SR
        noise = (rnd.random() * 2 - 1) * math.exp(-t * 260)          # strike transient
        body = math.sin(2 * math.pi * body_hz * t) * math.exp(-t * 90) * 0.55
        thump = math.sin(2 * math.pi * thump_hz * t) * math.exp(-t * 55) * 0.7
        out.append(max(-1.0, min(1.0, noise * 0.9 + body + thump)))
    return out


def space():
    return clack(seed=99, dur=0.14, body_hz=900, thump_hz=110)


def enter():
    base = clack(seed=7, dur=0.5, body_hz=1700, thump_hz=150)
    out = []
    for i, s in enumerate(base):
        t = i / SR
        bell = 0.0
        if t > 0.03:  # margin bell shortly after the clack
            bt = t - 0.03
            bell = (math.sin(2 * math.pi * 2093 * bt) * 0.45
                    + math.sin(2 * math.pi * 3136 * bt) * 0.2) * math.exp(-bt * 14)
        out.append(max(-1.0, min(1.0, s + bell)))
    return out


if __name__ == "__main__":
    for i in range(1, 5):
        write_wav(f"gboard_patches_typewriter_clack_{i}.wav",
                  clack(seed=i * 13, body_hz=1750 + i * 130))
    write_wav("gboard_patches_typewriter_space.wav", space())
    write_wav("gboard_patches_typewriter_enter.wav", enter())
