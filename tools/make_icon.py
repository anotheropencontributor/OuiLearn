#!/usr/bin/env python3
# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
#
# Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
# the GPL allows.

"""Draws OuiLearn's launcher icon: a speech bubble on a flat dark grey field, holding a rising line of
three reviews. The gap between them grows, the way spaced repetition spreads reviews out as a word
sticks. The last review stands on a pale circle: that's the word you now know.

    python3 tools/make_icon.py
    python3 tools/make_icon.py --trace    (prints MONOCHROME for the current line; needs shapely)

Writes the adaptive icon's layers (background, foreground, monochrome) for each icon a learner can
pick in Settings, and an SVG of the default icon for the store listing. The store PNG
(fastlane/metadata/android/en-US/images/icon.png, 512×512) is that SVG rendered in a browser; see
MAINTAINING.md.

Each icon's colours are Android colour resources in app/src/main/res/values/colors.xml, so the
wallpaper icon can take the system's colours on Android 12 and later (values-v31/colors.xml).
"""
import sys
from dataclasses import dataclass
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "app/src/main/res/drawable"

# The default icon, used for the store listing too: a check-mark green line on a dark grey with a
# touch of jade. Keep these the same as @color/launcher_* in colors.xml.
BACKGROUND = "#26302D"  # flat, also @color/launcher_background
# The line and the first two dots, the last dot (the word now known), and the circle behind it.
ACCENT, ACCENT_LAST, HALO = "#2FA55A", "#1E7E43", "#CDEFD8"
WHITE, SHADOW = "#FFFFFF", "#000000"

# The icons a learner can pick in Settings, by the prefix of their drawables and colours. "original"
# is the icon of 1.0.0-rc.15; "wallpaper" takes its colours from the wallpaper (values-v31).
VARIANTS = {"": "launcher", "original": "launcher_original", "wallpaper": "launcher_wallpaper"}

# All drawing stays inside the 66 dp circle every launcher mask keeps (centre 54,54).
BUBBLE = ("M39,29h30a12,12 0,0 1,12 12v17a12,12 0,0 1,-12 12h-19l-10,10.5v-10.5"
          "a12,12 0,0 1,-12 -12v-17a12,12 0,0 1,12 -12z")


@dataclass(frozen=True)
class Line:
    """A line of reviews: its curve and dots, the circle behind the last dot, and the bubble's shadow under it."""
    curve: tuple  # the four points of a cubic curve
    width: float
    dots: tuple  # x, y, radius, from the first review to the last
    halo: tuple
    halo_alpha: str | None  # None for a circle in a colour of its own, else the line's colour at this strength
    shadow_down: float
    shadow_alpha: str

    @property
    def path(self) -> str:
        (x0, y0), *rest = self.curve
        return f"M{x0:g},{y0:g}C" + " ".join(f"{x:g},{y:g}" for x, y in rest)


REVIEWS = Line(
    curve=((37.4, 59.2), (48, 55.4), (58.5, 50), (68.4, 41.8)), width=3.4,
    dots=((37.4, 59.2, 3.9), (50.2, 54.0, 4.7), (68.4, 41.8, 6.0)),
    halo=(68.4, 41.8, 9.4), halo_alpha=None, shadow_down=2, shadow_alpha="0.16",
)
# The Original icon keeps the thinner line of four reviews it has always had.
ORIGINAL_REVIEWS = Line(
    curve=((36.5, 59.5), (46, 55.6), (57, 50.2), (70, 39)), width=2.2,
    dots=((36.5, 59.5, 3.0), (44.5, 56.0, 3.4), (55.5, 49.5, 3.9), (70.0, 39.0, 4.8)),
    halo=(70.0, 39.0, 8.2), halo_alpha="0.18", shadow_down=2.5, shadow_alpha="0.30",
)

# The themed icon: the bubble with REVIEWS cut out, without the circle. A vector can't subtract a stroke,
# so its outline is kept here as a path, traced with --trace.
MONOCHROME = "M39,29h30a12,12 0,0 1,12 12v17a12,12 0,0 1,-12 12h-19l-10,10.5v-10.5a12,12 0,0 1,-12 -12v-17a12,12 0,0 1,12 -12zM74.28,40.63L74.14,40.06 73.94,39.5 73.69,38.97 73.39,38.47 73.04,37.99 72.64,37.56 72.21,37.16 71.73,36.81 71.23,36.51 70.7,36.26 70.14,36.06 69.57,35.92 68.99,35.83 68.4,35.8 67.81,35.83 67.23,35.92 66.66,36.06 66.1,36.26 65.57,36.51 65.07,36.81 64.59,37.16 64.16,37.56 63.76,37.99 63.41,38.47 63.11,38.97 62.86,39.5 62.66,40.06 62.52,40.63 62.43,41.21 62.4,41.8 62.43,42.39 62.52,42.97 62.66,43.54 62.82,43.99 61.79,44.74 60.54,45.61 59.29,46.45 58.04,47.27 56.78,48.07 55.52,48.84 54.25,49.58 53.05,50.27 52.81,50.09 52.42,49.85 52,49.66 51.56,49.5 51.12,49.39 50.66,49.32 50.2,49.3 49.74,49.32 49.28,49.39 48.84,49.5 48.4,49.66 47.98,49.85 47.59,50.09 47.22,50.37 46.88,50.68 46.57,51.02 46.29,51.39 46.05,51.78 45.86,52.2 45.7,52.64 45.59,53.08 45.52,53.54 45.5,54.09 43.34,55.04 42.04,55.59 40.09,56.38 39.87,56.19 39.57,55.96 39.24,55.76 38.89,55.6 38.53,55.47 38.16,55.37 37.78,55.32 37.4,55.3 37.02,55.32 36.64,55.37 36.27,55.47 35.91,55.6 35.56,55.76 35.23,55.96 34.93,56.19 34.64,56.44 34.39,56.73 34.16,57.03 33.96,57.36 33.8,57.71 33.67,58.07 33.57,58.44 33.52,58.82 33.5,59.2 33.52,59.58 33.57,59.96 33.67,60.33 33.8,60.69 33.96,61.04 34.16,61.37 34.39,61.67 34.64,61.96 34.93,62.21 35.23,62.44 35.56,62.64 35.91,62.8 36.27,62.93 36.64,63.03 37.02,63.08 37.4,63.1 37.78,63.08 38.16,63.03 38.53,62.93 38.89,62.8 39.24,62.64 39.57,62.44 39.87,62.21 40.16,61.96 40.41,61.67 40.64,61.37 40.84,61.04 41,60.69 41.13,60.33 41.23,59.96 41.28,59.56 44.01,58.45 45.35,57.88 46.8,57.23 47.22,57.63 47.59,57.91 47.98,58.15 48.4,58.34 48.84,58.5 49.28,58.61 49.74,58.68 50.2,58.7 50.66,58.68 51.12,58.61 51.56,58.5 52,58.34 52.42,58.15 52.81,57.91 53.18,57.63 53.52,57.32 53.83,56.98 54.11,56.61 54.35,56.22 54.54,55.8 54.7,55.36 54.81,54.92 54.88,54.46 54.9,54 54.88,53.54 54.82,53.17 55.96,52.52 57.27,51.75 58.58,50.95 59.88,50.13 61.18,49.28 62.46,48.42 63.75,47.51 64.91,46.67 65.07,46.79 65.57,47.09 66.1,47.34 66.66,47.54 67.23,47.68 67.81,47.77 68.4,47.8 68.99,47.77 69.57,47.68 70.14,47.54 70.7,47.34 71.23,47.09 71.73,46.79 72.21,46.44 72.64,46.04 73.04,45.61 73.39,45.13 73.69,44.63 73.94,44.1 74.14,43.54 74.28,42.97 74.37,42.39 74.4,41.8 74.37,41.21z"
# The same with ORIGINAL_REVIEWS, for the Original icon.
ORIGINAL_MONOCHROME = "M38.82,29.06L37.66,29.23 36.52,29.52 35.41,29.91 34.34,30.42 33.33,31.02 32.39,31.72 31.51,32.51 30.72,33.39 30.02,34.33 29.42,35.34 28.91,36.41 28.52,37.52 28.23,38.66 28.06,39.82 28,41 28,58 28.06,59.18 28.23,60.34 28.52,61.48 28.91,62.59 29.42,63.66 30.02,64.67 30.72,65.61 31.51,66.49 32.39,67.28 33.33,67.98 34.34,68.58 35.41,69.09 36.52,69.48 37.66,69.77 38.82,69.94 40,70 40,80.5 49.55,70 69,70 70.18,69.94 71.34,69.77 72.48,69.48 73.59,69.09 74.66,68.58 75.67,67.98 76.61,67.28 77.49,66.49 78.28,65.61 78.98,64.67 79.58,63.66 80.09,62.59 80.48,61.48 80.77,60.34 80.94,59.18 81,58 81,41 80.94,39.82 80.77,38.66 80.48,37.52 80.09,36.41 79.58,35.34 78.98,34.33 78.28,33.39 77.49,32.51 76.61,31.72 75.67,31.02 74.66,30.42 73.59,29.91 72.48,29.52 71.34,29.23 70.18,29.06 69,29 40,29zM74.78,38.53L74.78,39.47 74.59,40.39 74.43,40.84 74.23,41.26 73.71,42.05 73.05,42.71 72.67,42.99 71.84,43.43 70.94,43.71 70,43.8 69.53,43.78 68.61,43.59 67.74,43.23 67.28,42.95 63.67,45.76 59.34,48.85 59.4,49.5 59.33,50.26 58.94,51.34 58.26,52.26 57.34,52.94 56.26,53.33 55.12,53.38 54.01,53.1 53.28,52.71 50.51,54.3 47.89,55.7 47.83,56.66 47.5,57.6 46.9,58.4 46.39,58.83 45.8,59.14 45.16,59.33 44.17,59.38 43.2,59.14 42.61,58.83 42.17,58.47 39.49,59.65 39.44,60.09 39.27,60.65 38.82,61.4 38.17,61.99 37.37,62.37 36.79,62.49 36.21,62.49 35.35,62.27 34.83,61.99 34.38,61.62 33.85,60.91 33.63,60.37 33.51,59.79 33.51,59.21 33.63,58.63 34.01,57.83 34.38,57.38 34.83,57.01 35.63,56.63 36.21,56.51 36.79,56.51 37.65,56.73 38.17,57.01 38.49,57.26 41.1,56.1 41.12,55.67 41.25,55.01 41.67,54.11 42.34,53.37 42.9,53 43.51,52.75 44.17,52.62 45.16,52.67 46.1,53 46.68,53.39 51.76,50.59 51.62,49.88 51.62,49.12 51.9,48.01 52.49,47.03 53.33,46.26 54.37,45.77 55.12,45.62 55.88,45.62 56.99,45.9 57.67,46.26 58.07,46.57 60.61,44.78 63.64,42.51 65.62,40.95 65.41,40.39 65.22,39.47 65.22,38.53 65.41,37.61 65.77,36.74 66.29,35.95 66.95,35.29 67.74,34.77 68.61,34.41 69.53,34.22 70,34.2 70.47,34.22 71.39,34.41 72.26,34.77 72.67,35.01 73.39,35.61 73.99,36.33 74.23,36.74 74.59,37.61z"


def circle(x, y, r):
    return f"M{x - r:g},{y:g}a{r:g},{r:g} 0,1 1,{2 * r:g},0a{r:g},{r:g} 0,1 1,{-2 * r:g},0z"


def vector(body):
    return ('<?xml version="1.0" encoding="utf-8"?>\n'
            '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
            '    android:width="108dp"\n    android:height="108dp"\n'
            '    android:viewportWidth="108"\n    android:viewportHeight="108">\n' + body + '</vector>\n')


def path(data, fill=None, alpha=None, stroke=None, width=None, extra=""):
    attrs = [f'android:pathData="{data}"']
    if fill:
        attrs.insert(0, f'android:fillColor="{fill}"')
    if alpha is not None:
        attrs.insert(1, f'android:fillAlpha="{alpha}"')
    if stroke:
        attrs += [f'android:strokeColor="{stroke}"', f'android:strokeWidth="{width}"', 'android:strokeLineCap="round"']
    return "    <path\n        " + "\n        ".join(attrs) + f" />{extra}\n"


def layers(colours, line):
    """The background and foreground layers of one icon, drawn with its colour resources."""
    background = vector(f'    <path\n        android:fillColor="@color/{colours}_background"\n        android:pathData="M0,0h108v108h-108z" />\n')
    halo = "halo" if line.halo_alpha is None else "accent"
    foreground = vector(
        path(lowered(line), fill=f"#FF{SHADOW[1:]}", alpha=line.shadow_alpha)
        + path(BUBBLE, fill=f"@color/{colours}_foreground")
        + path(circle(*line.halo), fill=f"@color/{colours}_{halo}", alpha=line.halo_alpha)
        + f"    <path\n        android:fillColor=\"#00000000\"\n        android:strokeColor=\"@color/{colours}_accent\"\n"
          f"        android:strokeWidth=\"{line.width}\"\n        android:strokeLineCap=\"round\"\n"
          f"        android:pathData=\"{line.path}\" />\n"
        + path("".join(circle(*dot) for dot in line.dots[:-1]), fill=f"@color/{colours}_accent")
        + path(circle(*line.dots[-1]), fill=f"@color/{colours}_accent_last")
    )
    return background, foreground


def lowered(line) -> str:
    """The bubble's outline, moved down to where [line]'s icon has its shadow."""
    return BUBBLE.replace("M39,29", f"M39,{29 + line.shadow_down:g}", 1)


def reviews_svg(line, accent, last, halo) -> str:
    """A line of reviews as SVG shapes. Without a colour for [halo] the last dot has no circle behind it."""
    def dot(shape, colour, extra=""):
        x, y, r = shape
        return f'<circle cx="{x}" cy="{y}" r="{r}" fill="{colour}"{extra}/>'

    *dots, final = line.dots
    return (
        (dot(line.halo, halo, f' fill-opacity="{line.halo_alpha}"' if line.halo_alpha else "") if halo else "")
        + f'<path d="{line.path}" fill="none" stroke="{accent}" stroke-width="{line.width}" stroke-linecap="round"/>'
        + "".join(dot(shape, accent) for shape in dots) + dot(final, last)
    )


def bubble_svg(line, accent, last, halo) -> str:
    """The bubble, its shadow, and a line of reviews, for an icon with a ground of its own."""
    return (
        f'<path d="{lowered(line)}" fill="{SHADOW}" fill-opacity="{line.shadow_alpha}"/>'
        f'<path d="{BUBBLE}" fill="{WHITE}"/>' + reviews_svg(line, accent, last, halo)
    )


def trace() -> str:
    """MONOCHROME for the current shapes: the bubble's outline, then the outline of the line and dots."""
    from shapely import LineString, Point, Polygon, unary_union

    def bezier(steps=48):
        (x0, y0), (x1, y1), (x2, y2), (x3, y3) = REVIEWS.curve
        for i in range(steps + 1):
            t = i / steps
            u = 1 - t
            yield (u ** 3 * x0 + 3 * u * u * t * x1 + 3 * u * t * t * x2 + t ** 3 * x3,
                   u ** 3 * y0 + 3 * u * u * t * y1 + 3 * u * t * t * y2 + t ** 3 * y3)

    line = unary_union([LineString(bezier()).buffer(REVIEWS.width / 2)]
                       + [Point(x, y).buffer(r, quad_segs=16) for x, y, r in REVIEWS.dots]).simplify(0.01)
    assert isinstance(line, Polygon) and not line.interiors, "the line and its dots must be one shape"
    points = [f"{x:.2f}".rstrip("0").rstrip(".") + "," + f"{y:.2f}".rstrip("0").rstrip(".") for x, y in line.exterior.coords[:-1]]
    return f"{BUBBLE}M{points[0]}L{' '.join(points[1:])}z"


def adaptive(name, monochrome):
    return ('<?xml version="1.0" encoding="utf-8"?>\n'
            '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
            f'    <background android:drawable="@drawable/ic_{name}_background" />\n'
            f'    <foreground android:drawable="@drawable/ic_{name}_foreground" />\n'
            f'    <monochrome android:drawable="@drawable/ic_{monochrome}_monochrome" />\n'
            '</adaptive-icon>\n')


def main():
    for variant, colours in VARIANTS.items():
        name = f"launcher_{variant}" if variant else "launcher"
        original = variant == "original"
        background, foreground = layers(colours, ORIGINAL_REVIEWS if original else REVIEWS)
        (RES / f"ic_{name}_background.xml").write_text(background, encoding="utf-8")
        (RES / f"ic_{name}_foreground.xml").write_text(foreground, encoding="utf-8")
        (RES.parent / "mipmap-anydpi" / f"ic_{name}.xml").write_text(adaptive(name, name if original else "launcher"), encoding="utf-8")
    # Monochrome: the bubble with the line and its dots cut out, as one even-odd outline. The wallpaper
    # icon shares the default's, since the system colours both the same.
    for name, outline in (("launcher", MONOCHROME), ("launcher_original", ORIGINAL_MONOCHROME)):
        monochrome = vector(
            '    <path\n        android:fillColor="#FFFFFFFF"\n        android:fillType="evenOdd"\n'
            f'        android:pathData="{outline}" />\n'
        )
        (RES / f"ic_{name}_monochrome.xml").write_text(monochrome, encoding="utf-8")

    svg = (
        '<svg xmlns="http://www.w3.org/2000/svg" viewBox="18 18 72 72" width="512" height="512">'
        f'<rect x="0" y="0" width="108" height="108" fill="{BACKGROUND}"/>'
        f'{bubble_svg(REVIEWS, ACCENT, ACCENT_LAST, HALO)}</svg>\n'
    )
    out = ROOT / "fastlane/metadata/android/en-US/images"
    out.mkdir(parents=True, exist_ok=True)
    (out / "icon.svg").write_text(svg, encoding="utf-8")
    print("wrote the launcher layers and", out / "icon.svg")


if __name__ == "__main__":
    if "--trace" in sys.argv[1:]:
        print(trace())
    else:
        main()
