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

"""Draws the store's feature graphic (1024×500): the launcher icon's speech bubble and review curve,
large, on the same blue field, with a faint trail of earlier reviews behind it whose gaps keep growing.

    python3 tools/make_feature_graphic.py

Needs Pillow. Writes fastlane/metadata/android/en-US/images/featureGraphic.png, which Google Play and
F-Droid both show at the top of the listing. It has no text, since both stores print the app's name
next to it and the graphic would otherwise need a version per language.
"""
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter

from make_icon import ACCENT, BOTTOM_BG, DOTS, HALO, SHADOW, TOP, WHITE

ROOT = Path(__file__).resolve().parent.parent
W, H = 1024, 500
SS = 4  # drawn four times larger, then scaled down, for smooth edges
UNIT = 5.6 * SS  # icon units (108 per launcher icon) to pixels
ORIGIN = ((W / 2 - 54 * 5.6) * SS, (H / 2 - 55 * 5.6) * SS)  # puts the bubble's middle at the centre
CURVE = ((36.5, 59.5), (46, 55.6), (57, 50.2), (70, 39))


def rgb(hex_colour: str, alpha: int = 255) -> tuple:
    return tuple(int(hex_colour[i:i + 2], 16) for i in (1, 3, 5)) + (alpha,)


def at(x: float, y: float, dy: float = 0) -> tuple:
    return ORIGIN[0] + x * UNIT, ORIGIN[1] + (y + dy) * UNIT


def bezier(points, steps: int = 200):
    (x0, y0), (x1, y1), (x2, y2), (x3, y3) = points
    for i in range(steps + 1):
        t = i / steps
        u = 1 - t
        yield (u ** 3 * x0 + 3 * u * u * t * x1 + 3 * u * t * t * x2 + t ** 3 * x3,
               u ** 3 * y0 + 3 * u * u * t * y1 + 3 * u * t * t * y2 + t ** 3 * y3)


def field() -> Image.Image:
    small = Image.new("RGBA", (W, H))
    top, bottom = rgb(TOP), rgb(BOTTOM_BG)
    px = small.load()
    for y in range(H):
        for x in range(W):
            t = (x / W * 0.55 + y / H * 0.45)
            px[x, y] = tuple(round(a + (b - a) * t) for a, b in zip(top, bottom))
    glow = Image.new("L", (W, H), 0)
    ImageDraw.Draw(glow).ellipse((-260, -420, 620, 380), fill=36)
    glow = glow.filter(ImageFilter.GaussianBlur(120))
    small.paste(Image.new("RGBA", (W, H), (255, 255, 255, 255)), (0, 0), glow)
    return small.resize((W * SS, H * SS), Image.BICUBIC)


def bubble(draw: ImageDraw.ImageDraw, colour: tuple, dy: float = 0) -> None:
    left, top = at(27, 29, dy)
    right, bottom = at(81, 70, dy)
    draw.rounded_rectangle((left, top, right, bottom), radius=12 * UNIT, fill=colour)
    draw.polygon([at(52, 69, dy), at(40, 80.5, dy), at(40, 69, dy)], fill=colour)


def trail(draw: ImageDraw.ImageDraw) -> None:
    # Earlier reviews, behind the bubble: a rising line of dots whose gaps grow by about a third each time.
    x, gap, step = 40.0, 18.0, 0
    while x < W - 30:
        y = 430 - (x / W) ** 1.15 * 360
        r = 4 + step * 0.9
        draw.ellipse(((x - r) * SS, (y - r) * SS, (x + r) * SS, (y + r) * SS), fill=(255, 255, 255, 46))
        x += gap
        gap *= 1.33
        step += 1


def main() -> None:
    image = field()
    overlay = Image.new("RGBA", image.size, (0, 0, 0, 0))
    draw = ImageDraw.Draw(overlay)
    trail(draw)
    image = Image.alpha_composite(image, overlay)

    overlay = Image.new("RGBA", image.size, (0, 0, 0, 0))
    draw = ImageDraw.Draw(overlay)
    bubble(draw, rgb(SHADOW, 77), dy=2.5)
    image = Image.alpha_composite(image, overlay)

    overlay = Image.new("RGBA", image.size, (0, 0, 0, 0))
    draw = ImageDraw.Draw(overlay)
    bubble(draw, rgb(WHITE))
    image = Image.alpha_composite(image, overlay)

    overlay = Image.new("RGBA", image.size, (0, 0, 0, 0))
    hx, hy, hr = HALO
    ImageDraw.Draw(overlay).ellipse((*at(hx - hr, hy - hr), *at(hx + hr, hy + hr)), fill=rgb(ACCENT, 46))
    image = Image.alpha_composite(image, overlay)

    draw = ImageDraw.Draw(image)
    half = 1.1 * UNIT
    for x, y in (at(px, py) for px, py in bezier(CURVE, steps=600)):
        draw.ellipse((x - half, y - half, x + half, y + half), fill=rgb(ACCENT))
    for x, y, r in DOTS:
        draw.ellipse((*at(x - r, y - r), *at(x + r, y + r)), fill=rgb(ACCENT))

    out = ROOT / "fastlane/metadata/android/en-US/images/featureGraphic.png"
    image.resize((W, H), Image.LANCZOS).convert("RGB").save(out, optimize=True)
    print("wrote", out)


if __name__ == "__main__":
    main()
