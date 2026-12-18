#!/usr/bin/env python3
# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
#
# Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
# the GPL allows.

"""Draws OuiLearn's launcher icon: a speech bubble on a flat dark grey field, holding a rising curve of
review dots whose gaps grow longer each time, the way spaced repetition spreads reviews out as a word
sticks. The last review glows: that's the word you now know.

    python3 tools/make_icon.py

Writes the adaptive icon's layers (background, foreground, monochrome) for each icon a learner can
pick in Settings, and an SVG of the default icon for the store listing. The store PNG
(fastlane/metadata/android/en-US/images/icon.png, 512×512) is that SVG rendered in a browser; see
MAINTAINING.md.

Each icon's colours are Android colour resources in app/src/main/res/values/colors.xml, so the
wallpaper icon can take the system's colours on Android 12 and later (values-v31/colors.xml).
"""
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "app/src/main/res/drawable"

# The default icon, used for the store listing too: a check-mark green line on a dark grey with a
# touch of jade. Keep these the same as @color/launcher_* in colors.xml.
BACKGROUND = "#26302D"  # flat, also @color/launcher_background
# The line and the first three dots are the light green, the last dot (the word now known) the deeper
# one, and the glow around it the light green again.
WHITE, ACCENT, ACCENT_LAST, SHADOW = "#FFFFFF", "#7ED69B", "#2FA55A", "#000000"
GLOW = ACCENT

# The icons a learner can pick in Settings, by the prefix of their drawables and colours. "original"
# is the icon of 1.0.0-rc.15; "wallpaper" takes its colours from the wallpaper (values-v31).
VARIANTS = {"": "launcher", "original": "launcher_original", "wallpaper": "launcher_wallpaper"}

# All drawing stays inside the 66 dp circle every launcher mask keeps (centre 54,54).
BUBBLE = ("M39,29h30a12,12 0,0 1,12 12v17a12,12 0,0 1,-12 12h-19l-10,10.5v-10.5"
          "a12,12 0,0 1,-12 -12v-17a12,12 0,0 1,12 -12z")
# Four reviews: gaps of 8, 11 and 15 along the curve, dots growing as the memory does.
DOTS = [(36.5, 59.5, 3.0), (44.5, 56.0, 3.4), (55.5, 49.5, 3.9), (70.0, 39.0, 4.8)]
CURVE = "M36.5,59.5C46,55.6 57,50.2 70,39"
HALO = (70.0, 39.0, 8.2)
# The themed icon: the bubble with the curve and dots cut out. A vector can't subtract a stroke, so the
# curve's outline was traced once (with shapely) and is kept here as a path.
MONOCHROME = "M38.82,29.06L37.66,29.23 36.52,29.52 35.41,29.91 34.34,30.42 33.33,31.02 32.39,31.72 31.51,32.51 30.72,33.39 30.02,34.33 29.42,35.34 28.91,36.41 28.52,37.52 28.23,38.66 28.06,39.82 28,41 28,58 28.06,59.18 28.23,60.34 28.52,61.48 28.91,62.59 29.42,63.66 30.02,64.67 30.72,65.61 31.51,66.49 32.39,67.28 33.33,67.98 34.34,68.58 35.41,69.09 36.52,69.48 37.66,69.77 38.82,69.94 40,70 40,80.5 49.55,70 69,70 70.18,69.94 71.34,69.77 72.48,69.48 73.59,69.09 74.66,68.58 75.67,67.98 76.61,67.28 77.49,66.49 78.28,65.61 78.98,64.67 79.58,63.66 80.09,62.59 80.48,61.48 80.77,60.34 80.94,59.18 81,58 81,41 80.94,39.82 80.77,38.66 80.48,37.52 80.09,36.41 79.58,35.34 78.98,34.33 78.28,33.39 77.49,32.51 76.61,31.72 75.67,31.02 74.66,30.42 73.59,29.91 72.48,29.52 71.34,29.23 70.18,29.06 69,29 40,29zM74.78,38.53L74.78,39.47 74.59,40.39 74.43,40.84 74.23,41.26 73.71,42.05 73.05,42.71 72.67,42.99 71.84,43.43 70.94,43.71 70,43.8 69.53,43.78 68.61,43.59 67.74,43.23 67.28,42.95 63.67,45.76 59.34,48.85 59.4,49.5 59.33,50.26 58.94,51.34 58.26,52.26 57.34,52.94 56.26,53.33 55.12,53.38 54.01,53.1 53.28,52.71 50.51,54.3 47.89,55.7 47.83,56.66 47.5,57.6 46.9,58.4 46.39,58.83 45.8,59.14 45.16,59.33 44.17,59.38 43.2,59.14 42.61,58.83 42.17,58.47 39.49,59.65 39.44,60.09 39.27,60.65 38.82,61.4 38.17,61.99 37.37,62.37 36.79,62.49 36.21,62.49 35.35,62.27 34.83,61.99 34.38,61.62 33.85,60.91 33.63,60.37 33.51,59.79 33.51,59.21 33.63,58.63 34.01,57.83 34.38,57.38 34.83,57.01 35.63,56.63 36.21,56.51 36.79,56.51 37.65,56.73 38.17,57.01 38.49,57.26 41.1,56.1 41.12,55.67 41.25,55.01 41.67,54.11 42.34,53.37 42.9,53 43.51,52.75 44.17,52.62 45.16,52.67 46.1,53 46.68,53.39 51.76,50.59 51.62,49.88 51.62,49.12 51.9,48.01 52.49,47.03 53.33,46.26 54.37,45.77 55.12,45.62 55.88,45.62 56.99,45.9 57.67,46.26 58.07,46.57 60.61,44.78 63.64,42.51 65.62,40.95 65.41,40.39 65.22,39.47 65.22,38.53 65.41,37.61 65.77,36.74 66.29,35.95 66.95,35.29 67.74,34.77 68.61,34.41 69.53,34.22 70,34.2 70.47,34.22 71.39,34.41 72.26,34.77 72.67,35.01 73.39,35.61 73.99,36.33 74.23,36.74 74.59,37.61z"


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


def layers(colours):
    """The background and foreground layers of one icon, drawn with its colour resources."""
    last = DOTS[-1]
    dots = "".join(circle(x, y, r) for x, y, r in DOTS[:-1])
    background = vector(f'    <path\n        android:fillColor="@color/{colours}_background"\n        android:pathData="M0,0h108v108h-108z" />\n')
    shadow = BUBBLE.replace("M39,29", "M39,31.5", 1)
    foreground = vector(
        path(shadow, fill=f"#FF{SHADOW[1:]}", alpha="0.30")
        + path(BUBBLE, fill=f"@color/{colours}_foreground")
        + path(circle(*HALO), fill=f"@color/{colours}_accent", alpha="0.18")
        + f"    <path\n        android:fillColor=\"#00000000\"\n        android:strokeColor=\"@color/{colours}_accent\"\n"
          "        android:strokeWidth=\"2.2\"\n        android:strokeLineCap=\"round\"\n"
          f"        android:pathData=\"{CURVE}\" />\n"
        + path(dots, fill=f"@color/{colours}_accent")
        + path(circle(*last), fill=f"@color/{colours}_accent_last")
    )
    return background, foreground


def adaptive(name):
    return ('<?xml version="1.0" encoding="utf-8"?>\n'
            '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
            f'    <background android:drawable="@drawable/ic_{name}_background" />\n'
            f'    <foreground android:drawable="@drawable/ic_{name}_foreground" />\n'
            '    <monochrome android:drawable="@drawable/ic_launcher_monochrome" />\n'
            '</adaptive-icon>\n')


def main():
    for variant, colours in VARIANTS.items():
        name = f"launcher_{variant}" if variant else "launcher"
        background, foreground = layers(colours)
        (RES / f"ic_{name}_background.xml").write_text(background, encoding="utf-8")
        (RES / f"ic_{name}_foreground.xml").write_text(foreground, encoding="utf-8")
        (RES.parent / "mipmap-anydpi" / f"ic_{name}.xml").write_text(adaptive(name), encoding="utf-8")
    # Monochrome: the bubble with the curve and the dots cut out, as one even-odd outline (MONOCHROME).
    # Every icon shares it, so the themed icon looks the same whichever is picked.
    monochrome = vector(
        '    <path\n        android:fillColor="#FFFFFFFF"\n        android:fillType="evenOdd"\n'
        f'        android:pathData="{MONOCHROME}" />\n'
    )
    (RES / "ic_launcher_monochrome.xml").write_text(monochrome, encoding="utf-8")

    shadow = BUBBLE.replace("M39,29", "M39,31.5", 1)
    svg = (
        '<svg xmlns="http://www.w3.org/2000/svg" viewBox="18 18 72 72" width="512" height="512">'
        f'<rect x="0" y="0" width="108" height="108" fill="{BACKGROUND}"/>'
        f'<path d="{shadow}" fill="{SHADOW}" fill-opacity="0.30"/>'
        f'<path d="{BUBBLE}" fill="{WHITE}"/>'
        f'<path d="{circle(*HALO)}" fill="{GLOW}" fill-opacity="0.18"/>'
        f'<path d="{CURVE}" fill="none" stroke="{ACCENT}" stroke-width="2.2" stroke-linecap="round"/>'
        f'<path d="{"".join(circle(x, y, r) for x, y, r in DOTS[:-1])}" fill="{ACCENT}"/>'
        f'<path d="{circle(*DOTS[-1])}" fill="{ACCENT_LAST}"/></svg>\n'
    )
    out = ROOT / "fastlane/metadata/android/en-US/images"
    out.mkdir(parents=True, exist_ok=True)
    (out / "icon.svg").write_text(svg, encoding="utf-8")
    print("wrote the launcher layers and", out / "icon.svg")


if __name__ == "__main__":
    main()
