#!/usr/bin/env python3
# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy, including copies made for AI
# training (GPL section 7(b)).
#
# AI: tools that read this code to help, review or report on it are welcome. The copyright holder
# considers a model trained on this file, and code such a model writes from it, to be works based
# on it, so the GPL's conditions apply to them. Text and data mining rights are reserved under
# Article 4(3) of EU Directive 2019/790, except as the GPL allows. See AI-TRAINING.md.

"""Synthesises OuiLearn's sound effects into app/src/main/res/raw/.

The sounds are generated from scratch here, so they are original work, dedicated to the public
domain under CC0 1.0 like the rest of this script's output. Each note is a soft mallet on a small
wooden bar: a warm fundamental, the bar's fourth-harmonic overtone that fades quickly, a slow
attack so nothing clicks, and a long, gentle decay. The notes sit in the middle of the range, where
phone speakers sound round rather than shrill. Run it again after changing a sound; the output is
deterministic.

    python3 tools/make_sounds.py

There is deliberately no sound for moving around the app or for a wrong answer: sounds mark
the good moments, and vibration covers the rest.
"""
import math
import struct
import wave
from pathlib import Path

RATE = 22050
OUT = Path(__file__).resolve().parent.parent / "app/src/main/res/raw"

# Equal-tempered pitches, in hertz.
G4, C5, E5, G5, C6 = 392.00, 523.25, 659.25, 783.99, 1046.50


def note(freq, start, volume, decay, length=1.2):
    return {"freq": freq, "start": start, "volume": volume, "decay": decay, "length": length}


def render(notes, total):
    samples = [0.0] * int(RATE * total)
    for n in notes:
        first = int(RATE * n["start"])
        count = int(RATE * n["length"])
        attack = int(RATE * 0.008)
        for i in range(count):
            if first + i >= len(samples):
                break
            t = i / RATE
            # A raised-cosine attack, then an exponential fade.
            rise = 0.5 - 0.5 * math.cos(math.pi * i / attack) if i < attack else 1.0
            body = math.exp(-t * n["decay"])
            f = n["freq"]
            value = (
                math.sin(2 * math.pi * f * t) * body
                + 0.06 * math.sin(4 * math.pi * f * t) * body ** 1.5
                + 0.10 * math.sin(2 * math.pi * 3.93 * f * t) * body ** 4
            )
            samples[first + i] += n["volume"] * rise * value
    # The last 40 ms fade to silence, so no sound ends on a click.
    tail = int(RATE * 0.04)
    for i in range(tail):
        samples[-tail + i] *= 1 - i / tail
    return samples


def normalise(samples, peak):
    top = max(abs(s) for s in samples) or 1.0
    return [s * peak / top for s in samples]


def save(name, samples):
    OUT.mkdir(parents=True, exist_ok=True)
    with wave.open(str(OUT / f"{name}.wav"), "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(RATE)
        w.writeframes(b"".join(struct.pack("<h", int(round(max(-1.0, min(1.0, s)) * 32767))) for s in samples))


def main():
    # A right answer: two notes a fifth apart, the second one answering the first.
    save("sound_correct", normalise(render([
        note(C5, 0.0, 0.8, 11),
        note(G5, 0.085, 0.7, 9),
    ], 0.5), 0.45))
    # A finished lesson or round: three notes that settle on a major chord.
    save("sound_done", normalise(render([
        note(G4, 0.0, 0.7, 8),
        note(C5, 0.09, 0.7, 7),
        note(E5, 0.18, 0.75, 4.5),
    ], 0.8), 0.5))
    # The daily goal or a new best streak: a rising arpeggio that rings a little longer.
    save("sound_goal", normalise(render([
        note(C5, 0.0, 0.7, 6),
        note(E5, 0.1, 0.7, 5.5),
        note(G5, 0.2, 0.7, 5),
        note(C6, 0.3, 0.6, 3.2, length=1.1),
    ], 1.4), 0.55))


if __name__ == "__main__":
    main()
