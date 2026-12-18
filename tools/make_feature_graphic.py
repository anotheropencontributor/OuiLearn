#!/usr/bin/env python3
# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
#
# Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
# the GPL allows.

"""Draws the stores' wide graphics, in the launcher icon's greens and the app's colour palettes.

    python3 tools/make_feature_graphic.py

Needs Pillow. Writes:

- fastlane/metadata/android/en-US/images/featureGraphic.png (1024 × 500), which Google Play and F-Droid
  show at the top of the listing: French word cards in the palettes' light colours, fanned round a white
  card that carries the icon's line of reviews. Play asks for a bright field rather than dark grey, which
  blends into its own background, and for art that extends the icon rather than repeats it. The words are
  French, so one image serves every listing.
- desktop/packaging/store/hero.png (3840 × 2160), the Microsoft Store's 16:9 super hero art. The Store
  allows no text in it, so it has the icon's bubble with its line of reviews, white in the middle and in
  four palettes around it. Some Store layouts crop the edges and shade the bottom third, so the white
  bubble sits a little above the middle.
- desktop/packaging/store/tile.png (300 × 300), the Store's app tile icon: the Windows icon at that size.

The words use Literata, the font the app shows French in.
"""
import math
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter, ImageFont

from make_icon import ACCENT, ACCENT_LAST, DOTS, HALO, SHADOW, WHITE

ROOT = Path(__file__).resolve().parent.parent
FONTS = ROOT / "ui/src/commonMain/composeResources/font"
FONT = FONTS / "literata_semibold.ttf"
CURVE = ((36.5, 59.5), (46, 55.6), (57, 50.2), (70, 39))
# The field: the icon's deeper green to a teal, both bright enough to stand off a dark store page.
FIELD = ("#1F8A4C", "#0F6E5A")
# Light colour, ink and main colour of four palettes (primaryContainer, onPrimaryContainer and primary in
# Palettes.kt): Lavender, Maple, Sunflower and Riviera.
LAVENDER = ("#E8DDFF", "#16124C", "#635498")
MAPLE = ("#FFDBCD", "#3A0B00", "#A73A0C")
SUNFLOWER = ("#FFDEA2", "#251A00", "#775A00")
RIVIERA = ("#95F1FF", "#001F24", "#006874")
PISTACHIO = ("#C3EFA4", "#121F00", "#3F6927")
CREAM, GOLD = "#F7F1E3", "#E6D3A0"
# The app's own one-line summary (onboarding_body), three facts from the short description, and the width the
# summary wraps at, chosen so no line ends on a short word.
LISTING_TEXT = {
    "en-US": ("Learn French words and expressions, and keep them.", "Spaced repetition · A1 to C2 · France and Québec", 360),
    "fr-FR": ("Apprenez des mots et des expressions en français, et retenez-les.", "Répétition espacée · De A1 à C2 · France et Québec", 315),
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


def field(width: int, height: int, colours: tuple = FIELD) -> Image.Image:
    """The green field, lighter at the bottom left."""
    small = Image.new("RGB", (64, 36))
    a, b = rgb(colours[0]), rgb(colours[1])
    for x in range(64):
        for y in range(36):
            t = min(1.0, 0.65 * x / 63 + 0.35 * (1 - y / 35))
            small.putpixel((x, y), tuple(round(a[i] * (1 - t) + b[i] * t) for i in range(3)))
    return small.resize((width, height), Image.BICUBIC).convert("RGBA")


def reviews(image: Image.Image, at, unit: float, line: str, last: str, faint: bool = False) -> Image.Image:
    """The icon's line of four reviews with the glow round the last, placed by [at] in icon units."""
    def dot(draw, x, y, r, colour):
        cx, cy = at(x, y)
        draw.ellipse((cx - r * unit, cy - r * unit, cx + r * unit, cy + r * unit), fill=colour)

    overlay = Image.new("RGBA", image.size, (0, 0, 0, 0))
    draw = ImageDraw.Draw(overlay)
    hx, hy, hr = HALO
    dot(draw, hx, hy, hr, rgb(line, 46))
    image = Image.alpha_composite(image, overlay)
    overlay = Image.new("RGBA", image.size, (0, 0, 0, 0))
    draw = ImageDraw.Draw(overlay)
    colour = rgb(line, 120 if faint else 255)
    for x, y in bezier(CURVE, steps=600):
        dot(draw, x, y, 1.1, colour)
    for x, y, r in DOTS[:-1]:
        dot(draw, x, y, r, colour)
    image = Image.alpha_composite(image, overlay)
    x, y, r = DOTS[-1]
    dot(ImageDraw.Draw(image), x, y, r, rgb(last))
    return image


def shadow(shape, size: tuple, blur: float) -> Image.Image:
    """A soft shadow of [shape], blurred at a quarter of the size."""
    layer = Image.new("RGBA", size, (0, 0, 0, 0))
    shape(ImageDraw.Draw(layer))
    small = layer.resize((size[0] // 4, size[1] // 4)).filter(ImageFilter.GaussianBlur(blur / 4))
    return small.resize(size)


def place(image: Image.Image, layer: Image.Image, angle: float, cx: float, cy: float) -> None:
    turned = layer.rotate(-angle, resample=Image.BICUBIC, expand=True)
    image.alpha_composite(turned, (round(cx - turned.width / 2), round(cy - turned.height / 2)))


def outline(w: float, h: float, r: float, grow: float = 0.0, steps: int = 6) -> list:
    """The corners of a [w] × [h] rounded rectangle about its middle, [grow] larger all round, as a polygon."""
    hw, hh, rr = w / 2 + grow, h / 2 + grow, max(r + grow, 0.0)
    points = []
    for cx, cy, start in ((hw - rr, -hh + rr, -90), (hw - rr, hh - rr, 0), (-hw + rr, hh - rr, 90), (-hw + rr, -hh + rr, 180)):
        for i in range(steps + 1):
            a = math.radians(start + 90 * i / steps)
            points.append((cx + rr * math.cos(a), cy + rr * math.sin(a)))
    return points


def turn(point, angle: float) -> tuple:
    """[point] turned clockwise on screen by [angle] degrees, as place() turns a card."""
    a = math.radians(angle)
    return (point[0] * math.cos(a) - point[1] * math.sin(a), point[0] * math.sin(a) + point[1] * math.cos(a))


def clear_middle(cards: list, index: int, size: tuple, inset: float, gap: float) -> tuple:
    """Where to centre a word or picture [size] wide and high on card [index] so it sits in the middle of the part
    of the card left in view: [cards] are (width, height, corner radius, turn, centre x, centre y), back to front,
    with the white card last. Keeps [inset] from the card's own edge and [gap] from the cards in front of it.
    Returns the spot as shares of the card's width and height."""
    w, h, r, angle, x, y = cards[index]
    scale = 4
    mask = Image.new("L", (round(w * scale), round(h * scale)), 0)
    draw = ImageDraw.Draw(mask)
    draw.polygon([((px + w / 2) * scale, (py + h / 2) * scale) for px, py in outline(w, h, r, -inset)], fill=255)
    for fw, fh, fr, fangle, fx, fy in cards[index + 1:]:
        corners = []
        for point in outline(fw, fh, fr, gap):
            sx, sy = turn(point, fangle)
            lx, ly = turn((fx + sx - x, fy + sy - y), -angle)
            corners.append(((lx + w / 2) * scale, (ly + h / 2) * scale))
        draw.polygon(corners, fill=0)
    # The largest copy of [size] that fits in view, then the middle of every place it fits at nearly that size.
    step = 2 * scale

    def fits(k: float) -> list:
        bw, bh = size[0] * k * scale, size[1] * k * scale
        found = []
        for cy in range(0, mask.height, step):
            for cx in range(0, mask.width, step):
                box = (round(cx - bw / 2), round(cy - bh / 2), round(cx + bw / 2), round(cy + bh / 2))
                if box[0] >= 0 and box[1] >= 0 and box[2] <= mask.width and box[3] <= mask.height \
                        and mask.crop(box).getextrema()[0] == 255:
                    found.append((cx, cy))
        return found

    low, high = 0.0, 3.0
    for _ in range(12):
        middle = (low + high) / 2
        if fits(middle):
            low = middle
        else:
            high = middle
    found = fits(low * 0.97)
    mx = sum(p[0] for p in found) / len(found) / scale
    my = sum(p[1] for p in found) / len(found) / scale
    return mx / w, my / h


def ink_box(draw_at, width: int, height: int) -> tuple:
    """Size of what [draw_at](draw, x, y) draws round the middle of a blank [width] × [height] layer, and how far
    its middle sits from the point it was drawn at."""
    layer = Image.new("RGBA", (width, height), (0, 0, 0, 0))
    draw_at(ImageDraw.Draw(layer), width / 2, height / 2)
    left, top, right, bottom = layer.getchannel("A").getbbox()
    return (right - left, bottom - top), ((left + right) / 2 - width / 2, (top + bottom) / 2 - height / 2)


def card(word: str | None, fill: str, ink: str, main: str, width: int, height: int, size: int, ss: float, line: bool,
         spot: tuple = (0.5, 0.5), picture=None) -> Image.Image:
    """A card [width] × [height], drawn [ss] times larger, with [word] in [ink]. [line] adds the icon's line of
    reviews under the word, in the icon's greens on a white card and in [main] on a palette's colour. A card
    without a word has the line alone, larger, in its middle. [spot] places the word's middle, as shares of
    the card's width and height, so a card half hidden behind another still shows its word (see
    clear_middle). [picture] draws a small picture there instead, in [main]."""
    pad = round(40 * ss)
    w, h = round(width * ss), round(height * ss)
    box = (pad, pad, pad + w, pad + h)
    size_px = (w + 2 * pad, h + 2 * pad)
    layer = shadow(lambda d: d.rounded_rectangle((box[0], box[1] + 8 * ss, box[2], box[3] + 8 * ss), radius=20 * ss,
                                                 fill=rgb(SHADOW, 80)), size_px, 12 * ss)
    draw = ImageDraw.Draw(layer)
    draw.rounded_rectangle(box, radius=20 * ss, fill=rgb(fill))
    if word:
        font = ImageFont.truetype(str(FONT), round(size * ss))
        draw.text((pad + w * spot[0], pad + h * spot[1] - (26 * ss if line else 0)), word, font=font, fill=rgb(ink), anchor="mm")
    if picture:
        picture(draw, pad + w * spot[0], pad + h * spot[1], h * 0.36, rgb(main))
    if line:
        white = fill == WHITE
        unit = (1.9 if word else h / ss / 44) * ss
        # The line spans x 31.5 to 74.8 and y 34.2 to 62.5 in icon units, with the glow.
        ox = pad + w / 2 - 53.15 * unit
        oy = pad + h - 30 * ss - 59.5 * unit if word else pad + h / 2 - 48.35 * unit
        layer = reviews(layer, lambda x, y: (ox + x * unit, oy + y * unit), unit,
                        ACCENT if white else main, ACCENT_LAST if white else main, faint=not white)
    return layer


def arc_line(draw, box, start, end, colour, width) -> None:
    draw.arc(box, start, end, fill=colour, width=max(1, round(width)))


def wave(draw, x0: float, x1: float, y: float, amplitude: float, colour: tuple, width: float) -> None:
    import math
    points = [(x0 + (x1 - x0) * i / 60, y + amplitude * math.sin(i / 60 * 4 * math.pi)) for i in range(61)]
    draw.line(points, fill=colour, width=max(1, round(width)), joint="curve")
    r = width / 2
    for x, yy in (points[0], points[-1]):
        draw.ellipse((x - r, yy - r, x + r, yy + r), fill=colour)


def coffee(draw, cx: float, cy: float, s: float, colour: tuple) -> None:
    """A cup on its saucer, with steam."""
    draw.chord((cx - 0.7 * s, cy - 0.75 * s, cx + 0.5 * s, cy + 0.65 * s), 0, 180, fill=colour)
    draw.rectangle((cx - 0.7 * s, cy - 0.1 * s, cx + 0.5 * s, cy - 0.05 * s), fill=colour)
    arc_line(draw, (cx + 0.3 * s, cy - 0.12 * s, cx + 0.82 * s, cy + 0.36 * s), 270, 110, colour, 0.12 * s)
    draw.rounded_rectangle((cx - 0.95 * s, cy + 0.68 * s, cx + 0.75 * s, cy + 0.8 * s), radius=0.06 * s, fill=colour)
    for dx in (-0.4, -0.1, 0.2):
        import math
        points = [(cx + dx * s + 0.07 * s * math.sin(i / 20 * 2 * math.pi), cy - 0.3 * s - 0.55 * s * i / 20) for i in range(21)]
        draw.line(points, fill=colour, width=max(1, round(0.07 * s)), joint="curve")


def croissant(draw, cx: float, cy: float, s: float, colour: tuple) -> None:
    """A crescent with tapered horns, cut into five rolls by curved gaps."""
    import math
    size = (round(2.4 * s), round(2.0 * s))
    ox, oy = cx - size[0] / 2, cy - size[1] / 2
    mask = Image.new("L", size, 0)
    m = ImageDraw.Draw(mask)
    m.ellipse((0.2 * s, 0.3 * s, 2.2 * s, 1.7 * s), fill=255)
    m.ellipse((0.42 * s, 0.98 * s, 1.98 * s, 2.3 * s), fill=0)
    # The gaps between the rolls, fanning out from below the middle.
    hub = (1.2 * s, 1.6 * s)
    for angle in (220, 252, 288, 320):
        a = math.radians(angle)
        m.line((hub, (hub[0] + 1.6 * s * math.cos(a), hub[1] + 1.6 * s * math.sin(a))), fill=0, width=max(1, round(0.08 * s)))
    draw.bitmap((round(ox), round(oy)), mask, fill=colour)


def sunset(draw, cx: float, cy: float, s: float, colour: tuple) -> None:
    """The sun on the sea: half a disc, its rays and two waves."""
    import math
    r = 0.42 * s
    horizon = cy + 0.1 * s
    draw.pieslice((cx - r, horizon - r, cx + r, horizon + r), 180, 360, fill=colour)
    for angle in (190, 225, 270, 315, 350):
        a = math.radians(angle)
        x0, y0 = cx + 0.58 * s * math.cos(a), horizon + 0.58 * s * math.sin(a)
        x1, y1 = cx + 0.78 * s * math.cos(a), horizon + 0.78 * s * math.sin(a)
        draw.line((x0, y0, x1, y1), fill=colour, width=max(1, round(0.09 * s)))
    wave(draw, cx - 0.8 * s, cx + 0.8 * s, horizon + 0.22 * s, 0.06 * s, colour, 0.1 * s)
    wave(draw, cx - 0.65 * s, cx + 0.65 * s, horizon + 0.45 * s, 0.06 * s, colour, 0.1 * s)


def book(draw, cx: float, cy: float, s: float, colour: tuple) -> None:
    """An open book seen from the front, its two pages bowing up from the spine."""
    for side in (-1, 1):
        outer = cx + side * 0.9 * s
        page = [(cx, cy - 0.45 * s), (cx + side * 0.3 * s, cy - 0.62 * s), (outer, cy - 0.55 * s), (outer, cy + 0.5 * s),
                (cx + side * 0.3 * s, cy + 0.42 * s), (cx, cy + 0.58 * s)]
        draw.polygon(page, fill=colour)
        for k in (0.0, 0.25, 0.5):
            y = cy - 0.3 * s + k * s
            draw.line((cx + side * 0.2 * s, y - 0.06 * s, cx + side * 0.72 * s, y), fill=(255, 255, 255, 150), width=max(1, round(0.05 * s)))


def bubble(fill: str, line: str, last: str, unit: float, tail_right: bool, faint: bool, ss: int = 2) -> Image.Image:
    """The icon's speech bubble at [unit] pixels per icon unit, drawn [ss] times larger, with its line of reviews."""
    u = unit * ss
    pad = 8 * u
    size = (round(54 * u + 2 * pad), round(60 * u + 2 * pad))

    def at(x, y, dy=0.0, flip=False):
        dx = (x - 27) * u
        return pad + (54 * u - dx if flip else dx), pad + (y - 29 + dy) * u

    def shape(draw, colour, dy=0.0):
        draw.rounded_rectangle((*at(27, 29, dy), *at(81, 70, dy)), radius=12 * u, fill=colour)
        draw.polygon([at(52, 69, dy, tail_right), at(40, 80.5, dy, tail_right), at(40, 69, dy, tail_right)], fill=colour)

    layer = shadow(lambda d: shape(d, rgb(SHADOW, 90), dy=2.5), size, 1.2 * u)
    shape(ImageDraw.Draw(layer), rgb(fill))
    layer = reviews(layer, at, u, line, last, faint)
    return layer.resize((size[0] // ss, size[1] // ss), Image.LANCZOS)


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
    import math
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
        import math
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
    k = r * 0.22
    ImageDraw.Draw(image).polygon(
        [(x, y - r), (x + k, y - k), (x + r, y), (x + k, y + k), (x, y + r), (x - k, y + k), (x - r, y), (x - k, y - k)],
        fill=rgb(colour, 230))


def trail(image: Image.Image, points, dots: int, ss: float, colour: str) -> None:
    """A glowing line of reviews along a curve, its dots growing towards the end."""
    layer = Image.new("RGBA", image.size, (0, 0, 0, 0))
    draw = ImageDraw.Draw(layer)
    stroke(draw, points, 2.2 * ss, rgb(colour, 170))
    for i, (x, y) in enumerate(list(bezier(points, dots - 1))):
        r = (3.2 + 1.6 * i / max(1, dots - 1)) * ss
        draw.ellipse((x - r, y - r, x + r, y + r), fill=rgb(colour))
    glow_layer = layer.resize((layer.width // 4, layer.height // 4)).filter(ImageFilter.GaussianBlur(2 * ss / 4))
    image.alpha_composite(glow_layer.resize(layer.size))
    image.alpha_composite(layer)


def feature_graphic(language: str) -> Image.Image:
    width, height, ss = 1024, 500, 4
    image = field(width * ss, height * ss, ("#1E6A44", "#0F4A36"))
    image.alpha_composite(glow(width * ss, height * ss, 540 * ss, -60 * ss, 520 * ss, "#D9B865", 0.55))

    # Fine gold lines and sprigs at the edges, away from the words.
    def at(*points):
        return [(x * ss, y * ss) for x, y in points]

    faint, line = rgb(GOLD, 85), 1.8 * ss
    draw = ImageDraw.Draw(image)
    stroke(draw, at((-20, 230), (70, 190), (110, 40), (250, -20)), line, faint)
    stroke(draw, at((-20, 120), (40, 110), (80, 50), (120, -20)), line, rgb(GOLD, 55))
    stroke(draw, at((1044, 30), (960, 150), (1040, 330), (990, 520)), line, faint)
    stroke(draw, at((420, 520), (520, 470), (600, 500), (700, 520)), line, rgb(GOLD, 55))
    sprig(image, at((20, 505), (40, 465), (100, 440), (175, 448)), 5, 24 * ss, rgb(GOLD, 120), line)
    sprig(image, at((1010, -5), (1000, 40), (965, 66), (925, 66)), 4, 20 * ss, rgb(GOLD, 120), line)
    for x, y, r in ((38, 120, 3), (190, 470, 2.4), (1000, 250, 3.2), (560, 60, 2.2)):
        draw.ellipse(((x - r) * ss, (y - r) * ss, (x + r) * ss, (y + r) * ss), fill=rgb(GOLD, 90))

    # The name, the summary and the facts, as one block centred on the left half.
    summary, facts, wrap_at = LISTING_TEXT[language]
    draw = ImageDraw.Draw(image)
    name_font = ImageFont.truetype(str(FONT), 100 * ss)
    summary_font = ImageFont.truetype(str(FONTS / "inter_medium.ttf"), 25 * ss)
    facts_font = ImageFont.truetype(str(FONTS / "inter_regular.ttf"), 17 * ss)
    left, text_width = 66 * ss, wrap_at * ss
    lines = wrap(draw, summary, summary_font, text_width)
    block = 100 + 18 + 33 * len(lines) + 22 + 24
    top = (height / 2 - block / 2) * ss
    draw.text((left, top + 84 * ss), "OuiLearn", font=name_font, fill=rgb(CREAM), anchor="ls")
    y = top + (100 + 18 + 22) * ss
    for line in lines:
        draw.text((left, y), line, font=summary_font, fill=rgb(GOLD), anchor="ls")
        y += 33 * ss
    y += 10 * ss
    draw.rounded_rectangle((left, y - 3 * ss, left + 44 * ss, y), radius=2 * ss, fill=rgb(GOLD, 150))
    draw.text((left, y + 30 * ss), facts, font=facts_font, fill=rgb(CREAM, 210), anchor="ls")

    # Lines of reviews running behind the cards, as on the icon.
    trail(image, at((600, 470), (690, 480), (780, 450), (850, 405)), 5, ss, ACCENT)
    trail(image, at((720, 92), (770, 70), (800, 40), (880, 34)), 4, ss, GOLD)
    for x, y, r in ((905, 32, 11), (560, 250, 8), (950, 450, 7), (612, 76, 5)):
        sparkle(image, x * ss, y * ss, r * ss, GOLD)

    # Word cards round the white one, back to front: word, colours, size, turn, centre.
    cards = [
        ("oui", PISTACHIO, (170, 100, 29), 5, (900, 258)),
        ("merci", LAVENDER, (180, 106, 29), -6, (642, 166)),
        ("l’école", SUNFLOWER, (180, 106, 29), 6, (858, 152)),
        ("le café", MAPLE, (180, 106, 29), 5, (640, 352)),
        ("la plage", RIVIERA, (180, 106, 29), -6, (866, 362)),
    ]
    shapes = [(w, h, 20, angle, x, y) for _, _, (w, h, _), angle, (x, y) in cards] + [(236, 156, 20, 0, 752, 258)]
    for i, (word, (fill, ink, main), (w, h, size), angle, (x, y)) in enumerate(cards):
        font = ImageFont.truetype(str(FONT), round(size * ss))
        (iw, ih), (ox, oy) = ink_box(lambda d, px, py: d.text((px, py), word, font=font, fill=(0, 0, 0, 255), anchor="mm"),
                                     w * ss, h * ss)
        # The word's ink, not its line box, goes in the middle of what the cards in front leave in view.
        fx, fy = clear_middle(shapes, i, (iw / ss, ih / ss), inset=12, gap=8)
        spot = (fx - ox / ss / w, fy - oy / ss / h)
        place(image, card(word, fill, ink, main, w, h, size, ss, line=False, spot=spot), angle, x * ss, y * ss)
    place(image, card("bonjour", WHITE, "#1B1C1A", ACCENT, 236, 156, 40, ss, line=True), 0, 752 * ss, 258 * ss)
    return image.resize((width, height), Image.LANCZOS).convert("RGB")


def hero() -> Image.Image:
    """The icon's bubble, large, beside the feature graphic's cards with pictures in place of words, since the
    Microsoft Store allows no text here. Laid out on a 1920 × 1080 grid and drawn at twice that."""
    width, height, ss = 3840, 2160, 2
    k = ss * 2

    def at(*points):
        return [(x * k, y * k) for x, y in points]

    image = field(width * ss, height * ss, ("#1E6A44", "#0F4A36"))
    image.alpha_composite(glow(width * ss, height * ss, 1000 * k, -120 * k, 1000 * k, "#D9B865", 0.55))

    faint, line = rgb(GOLD, 85), 3.4 * k
    draw = ImageDraw.Draw(image)
    stroke(draw, at((-40, 420), (140, 330), (200, 90), (420, -40)), line, faint)
    stroke(draw, at((-40, 220), (80, 200), (150, 90), (220, -40)), line, rgb(GOLD, 55))
    stroke(draw, at((1960, 60), (1820, 280), (1960, 620), (1880, 1120)), line, faint)
    stroke(draw, at((-40, 830), (60, 860), (110, 960), (90, 1120)), line, rgb(GOLD, 55))
    sprig(image, at((40, 1110), (70, 1010), (160, 960), (300, 980)), 5, 44 * k, rgb(GOLD, 120), line)
    sprig(image, at((1900, -10), (1880, 80), (1810, 120), (1720, 118)), 4, 38 * k, rgb(GOLD, 120), line)
    for x, y, r in ((75, 160, 6), (125, 1010, 5), (1880, 470, 6), (1050, 120, 4.5), (1180, 1040, 4)):
        draw.ellipse(((x - r) * k, (y - r) * k, (x + r) * k, (y + r) * k), fill=rgb(GOLD, 90))

    place(image, bubble(WHITE, ACCENT, ACCENT_LAST, 11.5 * k, False, faint=False, ss=1), 0, 520 * k, 500 * k)

    trail(image, at((1150, 930), (1320, 960), (1480, 900), (1560, 830)), 5, 2 * k, ACCENT)
    trail(image, at((1330, 230), (1420, 190), (1480, 120), (1640, 100)), 4, 2 * k, GOLD)
    for x, y, r in ((1690, 95, 22), (1120, 580, 15), (1730, 980, 13), (1250, 170, 10)):
        sparkle(image, x * k, y * k, r * k, GOLD)

    cards = [
        (book, LAVENDER, (380, 228), -8, (1180, 380)),
        (croissant, SUNFLOWER, (380, 228), 8, (1600, 360)),
        (coffee, MAPLE, (380, 228), 6, (1175, 760)),
        (sunset, RIVIERA, (380, 228), -6, (1610, 780)),
    ]
    # Card sizes are the feature graphic's, doubled, so the corners and shadows keep its proportions.
    shapes = [(w, h, 40, angle, x, y) for _, _, (w, h), angle, (x, y) in cards] + [(450, 290, 40, 0, 1395, 570)]
    for i, (picture, (fill, ink, main), (w, h), angle, (x, y)) in enumerate(cards):
        (iw, ih), (ox, oy) = ink_box(lambda d, px, py: picture(d, px, py, h * 0.36, (0, 0, 0, 255)), w, h)
        fx, fy = clear_middle(shapes, i, (iw, ih), inset=24, gap=16)
        spot = (fx - ox / w, fy - oy / h)
        place(image, card(None, fill, ink, main, w / 2, h / 2, 0, 2 * k, line=False, spot=spot, picture=picture), angle, x * k, y * k)
    place(image, card(None, WHITE, "#1B1C1A", ACCENT, 225, 145, 0, 2 * k, line=True), 0, 1395 * k, 570 * k)
    return image.resize((width, height), Image.LANCZOS).convert("RGB")


def main() -> None:
    tile = Image.open(ROOT / "desktop/packaging/ouilearn.png").resize((300, 300), Image.LANCZOS)
    for path, image in (
        ("fastlane/metadata/android/en-US/images/featureGraphic.png", feature_graphic("en-US")),
        ("fastlane/metadata/android/fr-FR/images/featureGraphic.png", feature_graphic("fr-FR")),
        ("desktop/packaging/store/hero.png", hero()),
        ("desktop/packaging/store/tile.png", tile),
    ):
        out = ROOT / path
        out.parent.mkdir(parents=True, exist_ok=True)
        image.save(out, optimize=True)
        print("wrote", out)


if __name__ == "__main__":
    main()
