#!/usr/bin/env python3
# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
#
# Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
# the GPL allows.

"""Draws the stores' pictures, in greens and the app's colour palettes.

    python3 tools/make_feature_graphic.py

Needs Pillow. Writes:

- fastlane/metadata/android/<language>/images/featureGraphic.png (1024 × 500), which Google Play and F-Droid
  show at the top of the listing: a French word for each level, A1 to C2, on cards that climb along a
  line of reviews like the icon's. The gaps between the reviews grow, as they do for a word that is
  learned. Play asks for a bright field rather than dark grey, which blends into its own background, and
  for art that extends the icon rather than repeats it.
- desktop/packaging/store/hero.png (3840 × 2160), the Microsoft Store's 16:9 super hero art. The Store
  allows no text in it, so it has the icon's bubble and the same cards with only their pictures. Some Store
  layouts crop the edges and shade the bottom third.
- desktop/packaging/store/ms-poster-1440x2160.png and ms-box-2160x2160.png, the Store's 2:3 poster and 1:1
  box art: the bubble over the name. The Store may lay text over the bottom third.
- desktop/packaging/store/tile.png (300 × 300), the Store's app tile icon: the Windows icon at that size.

The words use Literata, the font the app shows French in.
"""
import math
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter, ImageFont

from make_icon import ACCENT, ACCENT_LAST, HALO, REVIEWS, SHADOW, WHITE

ROOT = Path(__file__).resolve().parent.parent
FONTS = ROOT / "ui/src/commonMain/composeResources/font"
FONT = FONTS / "literata_semibold.ttf"
MEDIUM, REGULAR = FONTS / "inter_medium.ttf", FONTS / "inter_regular.ttf"
# The field: the icon's deeper green to a teal, both bright enough to stand off a dark store page.
FIELD = ("#1E6A44", "#0F4A36")
# The line the cards climb is lighter than the icon's, to show on the field.
CLIMB = "#7ED69B"
# Light colour, ink and main colour of five palettes (primaryContainer, onPrimaryContainer and primary in
# Palettes.kt), and of a plain white card.
LAVENDER = ("#E8DDFF", "#16124C", "#635498")
MAPLE = ("#FFDBCD", "#3A0B00", "#A73A0C")
SUNFLOWER = ("#FFDEA2", "#251A00", "#775A00")
RIVIERA = ("#95F1FF", "#001F24", "#006874")
PISTACHIO = ("#C3EFA4", "#121F00", "#3F6927")
PLAIN = (WHITE, "#1B1C1A", ACCENT_LAST)
CREAM, GOLD = "#F7F1E3", "#E6D3A0"
# A one-line summary of the app, three facts from the short description, and the width the
# summary wraps at, chosen so no line ends on a short word.
LISTING_TEXT = {
    "en-US": ("Learn French words and expressions, and keep them.", "Spaced repetition · A1 to C2 · France and Québec", 410),
    "fr-FR": ("Apprenez des mots et des expressions en français, et retenez-les.", "Répétition espacée · De A1 à C2 · France et Québec", 532),
}


def rgb(hex_colour: str, alpha: int = 255) -> tuple:
    return tuple(int(hex_colour[i:i + 2], 16) for i in (1, 3, 5)) + (alpha,)


def bezier(points, steps: int = 200):
    (x0, y0), (x1, y1), (x2, y2), (x3, y3) = points
    for i in range(steps + 1):
        t = i / steps
        u = 1 - t
        yield (u ** 3 * x0 + 3 * u * u * t * x1 + 3 * u * t * t * x2 + t ** 3 * x3,
               u ** 3 * y0 + 3 * u * u * t * y1 + 3 * u * t * t * y2 + t ** 3 * y3)


def field(width: int, height: int) -> Image.Image:
    """The green field, lighter at the bottom left."""
    small = Image.new("RGB", (64, 36))
    a, b = rgb(FIELD[0]), rgb(FIELD[1])
    for x in range(64):
        for y in range(36):
            t = min(1.0, 0.65 * x / 63 + 0.35 * (1 - y / 35))
            small.putpixel((x, y), tuple(round(a[i] * (1 - t) + b[i] * t) for i in range(3)))
    return small.resize((width, height), Image.BICUBIC).convert("RGBA")


def shadow(shape, size: tuple, blur: float) -> Image.Image:
    """A soft shadow of [shape], blurred at a quarter of the size."""
    layer = Image.new("RGBA", size, (0, 0, 0, 0))
    shape(ImageDraw.Draw(layer))
    small = layer.resize((size[0] // 4, size[1] // 4)).filter(ImageFilter.GaussianBlur(blur / 4))
    return small.resize(size)


def place(image: Image.Image, layer: Image.Image, angle: float, cx: float, cy: float) -> None:
    turned = layer.rotate(-angle, resample=Image.BICUBIC, expand=True)
    image.alpha_composite(turned, (round(cx - turned.width / 2), round(cy - turned.height / 2)))


def wave(draw, x0: float, x1: float, y: float, amplitude: float, colour: tuple, width: float) -> None:
    points = [(x0 + (x1 - x0) * i / 60, y + amplitude * math.sin(i / 60 * 4 * math.pi)) for i in range(61)]
    draw.line(points, fill=colour, width=max(1, round(width)), joint="curve")
    r = width / 2
    for x, yy in (points[0], points[-1]):
        draw.ellipse((x - r, yy - r, x + r, yy + r), fill=colour)


def curve(a, b, c, d) -> list:
    return list(bezier((a, b, c, d), 24))


def coffee(draw, cx: float, cy: float, s: float, colour: tuple, _: tuple) -> None:
    """A cup on its saucer, with steam."""
    draw.chord((cx - 0.7 * s, cy - 0.75 * s, cx + 0.5 * s, cy + 0.65 * s), 0, 180, fill=colour)
    draw.rectangle((cx - 0.7 * s, cy - 0.1 * s, cx + 0.5 * s, cy - 0.05 * s), fill=colour)
    draw.arc((cx + 0.3 * s, cy - 0.12 * s, cx + 0.82 * s, cy + 0.36 * s), 270, 110, fill=colour, width=round(0.12 * s))
    draw.rounded_rectangle((cx - 0.95 * s, cy + 0.68 * s, cx + 0.75 * s, cy + 0.8 * s), radius=0.06 * s, fill=colour)
    for dx in (-0.4, -0.1, 0.2):
        steam = [(cx + dx * s + 0.07 * s * math.sin(i / 20 * 2 * math.pi), cy - 0.3 * s - 0.55 * s * i / 20) for i in range(21)]
        draw.line(steam, fill=colour, width=round(0.07 * s), joint="curve")


def butterfly(draw, cx: float, cy: float, s: float, colour: tuple, _: tuple) -> None:
    for side in (-1, 1):
        def at(points):
            return [(cx + side * x * s, cy + y * s) for x, y in points]
        draw.polygon(at(curve((0.06, -0.02), (0.3, -1.0), (1.15, -0.95), (0.95, -0.3))
                        + curve((0.95, -0.3), (0.8, 0.08), (0.4, 0.08), (0.06, 0.05))), fill=colour)
        draw.polygon(at(curve((0.06, 0.1), (0.5, 0.1), (0.95, 0.2), (0.75, 0.6))
                        + curve((0.75, 0.6), (0.55, 0.95), (0.2, 0.6), (0.06, 0.2))), fill=colour)
        draw.line(at(curve((0.03, -0.35), (0.08, -0.6), (0.18, -0.75), (0.32, -0.82))), fill=colour,
                  width=round(0.06 * s), joint="curve")
    draw.ellipse((cx - 0.07 * s, cy - 0.42 * s, cx + 0.07 * s, cy + 0.62 * s), fill=colour)


def valley(draw, cx: float, cy: float, s: float, colour: tuple, _: tuple) -> None:
    """Two slopes, the sun between them, and a river."""
    draw.ellipse((cx - 0.18 * s, cy - 0.78 * s, cx + 0.22 * s, cy - 0.38 * s), fill=colour)
    draw.polygon([(cx - 1.15 * s, cy + 0.55 * s), (cx - 0.55 * s, cy - 0.5 * s), (cx - 0.02 * s, cy + 0.4 * s),
                  (cx - 0.1 * s, cy + 0.55 * s)], fill=colour)
    draw.polygon([(cx + 0.08 * s, cy + 0.55 * s), (cx + 0.55 * s, cy - 0.35 * s), (cx + 1.1 * s, cy + 0.55 * s)], fill=colour)
    wave(draw, cx - 0.8 * s, cx + 0.8 * s, cy + 0.78 * s, 0.05 * s, colour, 0.09 * s)


def star(x: float, y: float, r: float, waist: float) -> list:
    """The corners of a four-pointed star."""
    k = r * waist
    return [(x, y - r), (x + k, y - k), (x + r, y), (x + k, y + k), (x, y + r), (x - k, y + k), (x - r, y), (x - k, y - k)]


def spark(draw, cx: float, cy: float, s: float, colour: tuple, _: tuple) -> None:
    for x, y, r in ((0, 0.05, 0.85), (0.75, -0.55, 0.34), (-0.7, 0.6, 0.26)):
        draw.polygon(star(cx + x * s, cy + y * s, r * s, 0.24), fill=colour)


def sunset(draw, cx: float, cy: float, s: float, colour: tuple, _: tuple) -> None:
    """The sun on the sea: half a disc, its rays and two waves."""
    r = 0.42 * s
    horizon = cy + 0.1 * s
    draw.pieslice((cx - r, horizon - r, cx + r, horizon + r), 180, 360, fill=colour)
    for angle in (190, 225, 270, 315, 350):
        a = math.radians(angle)
        draw.line((cx + 0.58 * s * math.cos(a), horizon + 0.58 * s * math.sin(a),
                   cx + 0.78 * s * math.cos(a), horizon + 0.78 * s * math.sin(a)), fill=colour, width=round(0.09 * s))
    wave(draw, cx - 0.8 * s, cx + 0.8 * s, horizon + 0.22 * s, 0.06 * s, colour, 0.1 * s)
    wave(draw, cx - 0.65 * s, cx + 0.65 * s, horizon + 0.45 * s, 0.06 * s, colour, 0.1 * s)


def flower(draw, cx: float, cy: float, s: float, colour: tuple, ground: tuple) -> None:
    x0, y0 = cx, cy - 0.25 * s
    for angle in range(-90, 270, 72):
        a = math.radians(angle)
        x, y, r = x0 + 0.36 * s * math.cos(a), y0 + 0.36 * s * math.sin(a), 0.27 * s
        draw.ellipse((x - r, y - r, x + r, y + r), fill=colour)
    draw.ellipse((x0 - 0.17 * s, y0 - 0.17 * s, x0 + 0.17 * s, y0 + 0.17 * s), fill=ground)
    stem = curve((0, 0.3), (0.04, 0.5), (0.04, 0.7), (-0.04, 0.98))
    draw.line([(cx + x * s, cy + y * s) for x, y in stem], fill=colour, width=round(0.09 * s), joint="curve")
    for side, base in ((-1, 0.82), (1, 0.68)):
        blade = curve((0.02, 0.05), (0.1, -0.25), (0.35, -0.3), (0.55, -0.22)) + curve((0.55, -0.22), (0.45, 0.05), (0.2, 0.12), (0.02, 0.05))
        draw.polygon([(cx + side * x * s, cy + (base + y) * s) for x, y in blade], fill=colour)


# A word of each level: colours, size of the word, width and height, turn, middle, picture and its size. Each
# word is at that level in the decks. "bonjour" has a picture only where the words are left out.
CARDS = [
    ("bonjour", "A1", PLAIN, 31, (156, 88), -4, (112, 387), coffee, 25),
    ("le papillon", "A2", PISTACHIO, 26, (168, 116), 3, (286, 373), butterfly, 25),
    ("la vallée", "B1", RIVIERA, 27, (168, 118), -4, (456, 347), valley, 25),
    ("l’étincelle", "B2", SUNFLOWER, 28, (178, 120), 4, (616, 297), spark, 25),
    ("le crépuscule", "C1", MAPLE, 28, (208, 124), -5, (754, 190), sunset, 30),
    ("l’épanouissement", "C2", LAVENDER, 27, (272, 128), 3, (796, 78), flower, 29),
]
# The reviews along the line under them, with gaps that grow: how far along, and the dot's radius.
CLIMB_DOTS = ((34, 7), (78, 7.8), (150, 8.8), (268, 10), (460, 11.5), (738, 13))
CLIMB_END = 968


def card(index: int, k: float, words: bool) -> Image.Image:
    """One of CARDS at [k] pixels per unit, with its level, picture and word, or its picture alone."""
    word, level, (fill, ink, main), size, (w, h), _, _, picture, picture_size = CARDS[index]
    pad = round(40 * k)
    box = (pad, pad, pad + w * k, pad + h * k)
    layer = shadow(lambda d: d.rounded_rectangle((box[0], box[1] + 8 * k, box[2], box[3] + 8 * k), radius=20 * k, fill=rgb(SHADOW, 80)),
                   (round(w * k) + 2 * pad, round(h * k) + 2 * pad), 12 * k)
    draw = ImageDraw.Draw(layer)
    draw.rounded_rectangle(box, radius=20 * k, fill=rgb(fill))
    middle = pad + w * k / 2
    if not words:
        picture(draw, middle, pad + h * k * 0.5, picture_size * 1.35 * k, rgb(main), rgb(fill))
        return layer
    draw.text((pad + 13 * k, pad + 22 * k), level, font=ImageFont.truetype(str(MEDIUM), round(14 * k)), fill=rgb(main), anchor="ls")
    pictured = level != "A1"
    if pictured:
        picture(draw, middle, pad + h * k * 0.33, picture_size * k, rgb(main), rgb(fill))
    draw.text((middle, pad + h * k * (0.72 if pictured else 0.5)), word, font=ImageFont.truetype(str(FONT), round(size * k)),
              fill=rgb(ink), anchor="mm")
    return layer


def climb(image: Image.Image, x0: float, y0: float, k: float, words: bool, start: float = -12) -> None:
    """The line of reviews and the cards on it, laid out for the feature graphic (1024 × 500), at [k] pixels per unit from [x0], [y0]."""
    climb_line(image, x0, y0, k, start)
    for i, (*_, angle, (x, y), _, _) in enumerate(CARDS):
        place(image, card(i, k, words), angle, x0 + x * k, y0 + y * k)


def climb_line(image: Image.Image, x0: float, y0: float, k: float, start: float = -12) -> None:
    def at(x):
        return x0 + x * k, y0 + (474 - 7.5 * math.exp(x / 245)) * k

    layer = Image.new("RGBA", image.size, (0, 0, 0, 0))
    draw = ImageDraw.Draw(layer)
    draw.line([at(start + (CLIMB_END - start) * i / 400) for i in range(401)], fill=rgb(CLIMB), width=round(9 * k), joint="curve")
    for x, r in CLIMB_DOTS:
        disc(draw, *at(x), r * k, rgb(CLIMB))
    small = layer.resize((layer.width // 4, layer.height // 4)).filter(ImageFilter.GaussianBlur(5 * k / 4))
    image.alpha_composite(small.resize(layer.size))
    image.alpha_composite(layer)
    draw = ImageDraw.Draw(image)
    disc(draw, *at(CLIMB_END), 27 * k, rgb(HALO))
    disc(draw, *at(CLIMB_END), 17 * k, rgb(ACCENT_LAST))


def disc(draw, x: float, y: float, r: float, colour: tuple) -> None:
    draw.ellipse((x - r, y - r, x + r, y + r), fill=colour)


def bubble(image: Image.Image, cx: float, cy: float, u: float) -> None:
    """The icon's speech bubble with its line of reviews, its middle at [cx], [cy], at [u] pixels per icon unit."""
    def at(x, y):
        return cx + (x - 54) * u, cy + (y - 54.75) * u

    def shape(draw, colour, down=0.0):
        draw.rounded_rectangle((*at(27, 29 + down), *at(81, 70 + down)), radius=12 * u, fill=colour)
        draw.polygon([at(50, 69 + down), at(40, 80.5 + down), at(40, 69 + down)], fill=colour)

    image.alpha_composite(shadow(lambda d: shape(d, rgb(SHADOW, 90), 2.5), image.size, 1.2 * u))
    draw = ImageDraw.Draw(image)
    shape(draw, rgb(WHITE))
    x, y, r = REVIEWS.halo
    disc(draw, *at(x, y), r * u, rgb(HALO))
    stroke(draw, [at(*p) for p in REVIEWS.curve], REVIEWS.width * u, rgb(ACCENT))
    for x, y, r in REVIEWS.dots[:-1]:
        disc(draw, *at(x, y), r * u, rgb(ACCENT))
    x, y, r = REVIEWS.dots[-1]
    disc(draw, *at(x, y), r * u, rgb(ACCENT_LAST))


def glow(width: int, height: int, cx: float, cy: float, radius: float, colour: str, strength: float) -> Image.Image:
    """A soft round light, worked out at an eighth of the size."""
    w, h = width // 8, height // 8
    small = Image.new("L", (w, h))
    for x in range(w):
        for y in range(h):
            d = ((x * 8 - cx) ** 2 + (y * 8 - cy) ** 2) ** 0.5 / radius
            small.putpixel((x, y), round(255 * strength * max(0.0, 1 - d) ** 2))
    light = Image.new("RGBA", (width, height), rgb(colour))
    light.putalpha(small.resize((width, height), Image.BICUBIC))
    return light


def wrap(draw: ImageDraw.ImageDraw, text: str, font, width: float) -> list:
    lines, line = [], ""
    for word in text.split():
        trial = f"{line} {word}".strip()
        if line and draw.textlength(trial, font=font) > width:
            lines.append(line)
            line = word
        else:
            line = trial
    return lines + [line]


def stroke(draw: ImageDraw.ImageDraw, points, width: float, colour: tuple, steps: int = 400) -> None:
    """A thin line along a cubic curve, as overlapping dots."""
    r = width / 2
    for x, y in bezier(points, steps):
        draw.ellipse((x - r, y - r, x + r, y + r), fill=colour)


def leaf(image: Image.Image, x: float, y: float, length: float, angle: float, colour: tuple, line: float) -> None:
    """A pointed leaf outline with its middle vein, from its base at x, y along [angle] degrees."""
    a = math.radians(angle)
    ca, sa = math.cos(a), math.sin(a)

    def turn(px, py):
        return x + px * ca - py * sa, y + px * sa + py * ca

    half = length * 0.2
    top = [turn(t / 20 * length, -math.sin(math.pi * t / 20) * half) for t in range(21)]
    bottom = [turn(t / 20 * length, math.sin(math.pi * t / 20) * half) for t in range(20, -1, -1)]
    draw = ImageDraw.Draw(image)
    draw.line(top + bottom, fill=colour, width=max(1, round(line)), joint="curve")
    draw.line([turn(0, 0), turn(length * 0.85, 0)], fill=colour, width=max(1, round(line * 0.8)))


def sprig(image: Image.Image, stem, leaves: int, size: float, colour: tuple, line: float) -> None:
    """A stem along [stem] with leaves on alternate sides."""
    stroke(ImageDraw.Draw(image), stem, line, colour)
    points = list(bezier(stem, leaves * 2))
    for i in range(1, leaves + 1):
        (x0, y0), (x1, y1) = points[2 * i - 1], points[min(2 * i, len(points) - 1)]
        heading = math.degrees(math.atan2(y1 - y0, x1 - x0))
        side = 50 if i % 2 else -50
        leaf(image, x0, y0, size * (1 - 0.06 * i), heading + side, colour, line)


def sparkle(image: Image.Image, x: float, y: float, r: float, colour: str) -> None:
    """A four-pointed star with a soft light round it."""
    light = Image.new("RGBA", image.size, (0, 0, 0, 0))
    ImageDraw.Draw(light).ellipse((x - r * 1.6, y - r * 1.6, x + r * 1.6, y + r * 1.6), fill=rgb(colour, 70))
    box = (round(x - r * 3), round(y - r * 3), round(x + r * 3), round(y + r * 3))
    soft = light.crop(box).filter(ImageFilter.GaussianBlur(r))
    image.alpha_composite(soft, box[:2])
    ImageDraw.Draw(image).polygon(star(x, y, r, 0.22), fill=rgb(colour, 230))


def feature_graphic(language: str) -> Image.Image:
    width, height, ss = 1024, 500, 4
    image = field(width * ss, height * ss)
    image.alpha_composite(glow(width * ss, height * ss, 560 * ss, -60 * ss, 540 * ss, "#D9B865", 0.55))

    # Fine gold lines and sprigs at the edges, away from the words.
    def at(*points):
        return [(x * ss, y * ss) for x, y in points]

    line = 1.8 * ss
    draw = ImageDraw.Draw(image)
    stroke(draw, at((-20, 230), (60, 190), (70, 40), (210, -20)), line, rgb(GOLD, 85))
    stroke(draw, at((-20, 120), (30, 110), (50, 50), (90, -20)), line, rgb(GOLD, 55))
    sprig(image, at((1034, 408), (1004, 360), (945, 338), (868, 356)), 6, 26 * ss, rgb(GOLD, 150), line)
    sprig(image, at((640, -6), (630, 16), (608, 28), (574, 24)), 4, 16 * ss, rgb(GOLD, 130), line)
    for x, y, r in ((24, 150, 3), (800, 420, 2.6), (1004, 290, 2.6)):
        disc(draw, x * ss, y * ss, r * ss, rgb(GOLD, 90))

    summary, facts, wrap_at = LISTING_TEXT[language]
    summary_font = ImageFont.truetype(str(MEDIUM), 28 * ss)
    left, y = 64 * ss, 136 * ss
    draw.text((left, y), "OuiLearn", font=ImageFont.truetype(str(FONT), 108 * ss), fill=rgb(CREAM), anchor="ls")
    y += 62 * ss
    for text in wrap(draw, summary, summary_font, wrap_at * ss):
        draw.text((left + 3 * ss, y), text, font=summary_font, fill=rgb(GOLD), anchor="ls")
        y += 39 * ss
    wave(draw, left + 5 * ss, left + 75 * ss, y - 4 * ss, 2.8 * ss, rgb(GOLD, 190), 3.2 * ss)
    draw.text((980 * ss, 466 * ss), facts, font=ImageFont.truetype(str(REGULAR), 18 * ss), fill=rgb(CREAM, 225), anchor="rs")

    for x, y, r in ((1000, 30, 9), (905, 268, 9), (618, 176, 8), (700, 410, 6), (985, 205, 5)):
        sparkle(image, x * ss, y * ss, r * ss, GOLD)
    climb(image, 0, 0, ss, words=True)
    return image.resize((width, height), Image.LANCZOS).convert("RGB")


def hero() -> Image.Image:
    """The icon's bubble where the feature graphic has the name, and its cards with pictures alone. Laid out on a
    1920 × 1080 grid and drawn at four times that."""
    width, height, k = 3840, 2160, 4
    image = field(1920 * k, 1080 * k)
    image.alpha_composite(glow(1920 * k, 1080 * k, 1000 * k, -120 * k, 1000 * k, "#D9B865", 0.55))

    def at(*points):
        return [(x * k, y * k) for x, y in points]

    line = 3.4 * k
    draw = ImageDraw.Draw(image)
    stroke(draw, at((-40, 420), (100, 330), (130, 80), (380, -40)), line, rgb(GOLD, 85))
    stroke(draw, at((-40, 220), (60, 200), (100, 90), (170, -40)), line, rgb(GOLD, 55))
    sprig(image, at((1940, 930), (1880, 830), (1770, 790), (1630, 820)), 6, 48 * k, rgb(GOLD, 150), line)
    sprig(image, at((1200, -12), (1180, 40), (1130, 66), (1060, 56)), 4, 32 * k, rgb(GOLD, 130), line)
    for x, y, r in ((52, 330, 6), (1500, 930, 5), (1880, 680, 5)):
        disc(draw, x * k, y * k, r * k, rgb(GOLD, 90))
    for x, y, r in ((1872, 120, 17), (1700, 650, 17), (1090, 300, 15), (1310, 900, 11), (1845, 520, 9)):
        sparkle(image, x * k, y * k, r * k, GOLD)
    bubble(image, 560 * k, 330 * k, 8.6 * k)
    climb(image, 20 * k, 90 * k, 1.8 * k, words=False, start=-40)
    return image.resize((width, height), Image.LANCZOS).convert("RGB")


def tall_art(width: int, height: int, top: float, unit: float, cards: bool) -> Image.Image:
    """The bubble over the name, with its middle [top] of the way down and [unit] pixels to an icon unit, and the
    line of reviews below, with the cards where there is room."""
    ss = 2
    w, h = width * ss, height * ss
    image = field(w, h)
    image.alpha_composite(glow(w, h, w * 0.55, -0.08 * h, w * 0.75, "#D9B865", 0.55))

    def at(*points):
        return [(x * w, y * h) for x, y in points]

    line = 4 * ss
    draw = ImageDraw.Draw(image)
    stroke(draw, at((-0.04, 0.28), (0.09, 0.24), (0.1, 0.06), (0.3, -0.02)), line, rgb(GOLD, 85))
    stroke(draw, at((-0.04, 0.15), (0.05, 0.13), (0.07, 0.06), (0.14, -0.02)), line, rgb(GOLD, 55))
    sprig(image, at((1.02, 0.02), (0.97, 0.06), (0.9, 0.075), (0.82, 0.06)), 4, 60 * ss, rgb(GOLD, 140), line)
    for x, y, r in ((0.06, 0.36, 6), (0.93, 0.31, 5), (0.12, 0.6, 5)):
        disc(draw, x * w, y * h, r * ss, rgb(GOLD, 90))
    for x, y, r in ((0.88, 0.2, 24), (0.13, 0.45, 18), (0.9, 0.5, 14)):
        sparkle(image, x * w, y * h, r * ss, GOLD)
    k = w / 1024
    if cards:
        climb(image, 0, h - 520 * k, k, words=False)
    else:
        climb_line(image, 0, h - 480 * k, k)
    bubble(image, w / 2, top * h, unit * ss)
    size = round(unit * 15 * ss)
    ImageDraw.Draw(image).text((w / 2, top * h + 45 * unit * ss), "OuiLearn", font=ImageFont.truetype(str(FONT), size),
                               fill=rgb(CREAM), anchor="ms")
    return image.resize((width, height), Image.LANCZOS).convert("RGB")


def main() -> None:
    tile = Image.open(ROOT / "desktop/packaging/ouilearn.png").resize((300, 300), Image.LANCZOS)
    for path, image in (
        ("fastlane/metadata/android/en-US/images/featureGraphic.png", feature_graphic("en-US")),
        ("fastlane/metadata/android/fr-FR/images/featureGraphic.png", feature_graphic("fr-FR")),
        ("desktop/packaging/store/hero.png", hero()),
        ("desktop/packaging/store/ms-poster-1440x2160.png", tall_art(1440, 2160, 0.24, 14, cards=True)),
        ("desktop/packaging/store/ms-box-2160x2160.png", tall_art(2160, 2160, 0.29, 18, cards=False)),
        ("desktop/packaging/store/tile.png", tile),
    ):
        out = ROOT / path
        out.parent.mkdir(parents=True, exist_ok=True)
        image.save(out, optimize=True)
        print("wrote", out)


if __name__ == "__main__":
    main()
