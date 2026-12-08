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

"""Draws OuiLearn's launcher icon: a speech bubble on a deep blue field, holding a rising curve of
review dots whose gaps grow longer each time, the way spaced repetition spreads reviews out as a word
sticks. The last review glows: that's the word you now know.

    python3 tools/make_icon.py

Writes the adaptive icon's three layers (background, foreground, monochrome) and an SVG of the
whole icon for the store listing. The store PNG (fastlane/metadata/android/en-US/images/icon.png,
512×512) is that SVG rendered in a browser; see MAINTAINING.md.
"""
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "app/src/main/res/drawable"

TOP, BOTTOM_BG = "#3A5FC0", "#13265A"  # background gradient, top left to bottom right
WHITE, ACCENT, SHADOW = "#FFFFFF", "#E8574F", "#0A1638"

# All drawing stays inside the 66 dp circle every launcher mask keeps (centre 54,54).
BUBBLE = ("M39,29h30a12,12 0,0 1,12 12v17a12,12 0,0 1,-12 12h-19l-10,10.5v-10.5"
          "a12,12 0,0 1,-12 -12v-17a12,12 0,0 1,12 -12z")
# Four reviews: gaps of 8, 11 and 15 along the curve, dots growing as the memory does.
DOTS = [(36.5, 59.5, 3.0), (44.5, 56.0, 3.4), (55.5, 49.5, 3.9), (70.0, 39.0, 4.8)]
CURVE = "M36.5,59.5C46,55.6 57,50.2 70,39"
HALO = (70.0, 39.0, 8.2)


def circle(x, y, r, cw=True):
    s = 1 if cw else 0
    return f"M{x - r:g},{y:g}a{r:g},{r:g} 0,1 {s},{2 * r:g},0a{r:g},{r:g} 0,1 {s},{-2 * r:g},0z"


def vector(body, aapt=False):
    ns = ' xmlns:aapt="http://schemas.android.com/aapt"' if aapt else ""
    return ('<?xml version="1.0" encoding="utf-8"?>\n'
            f'<vector xmlns:android="http://schemas.android.com/apk/res/android"{ns}\n'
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


def main():
    dots = "".join(circle(x, y, r) for x, y, r in DOTS)
    background = vector(
        '    <path android:pathData="M0,0h108v108h-108z">\n'
        '        <aapt:attr name="android:fillColor">\n'
        '            <gradient android:type="linear" android:startX="0" android:startY="0" android:endX="108" android:endY="108">\n'
        f'                <item android:offset="0" android:color="#FF{TOP[1:]}" />\n'
        f'                <item android:offset="1" android:color="#FF{BOTTOM_BG[1:]}" />\n'
        '            </gradient>\n'
        '        </aapt:attr>\n'
        '    </path>\n'
        # A soft light from the top left, so the field isn't flat.
        + '    <path android:pathData="M0,0h108v108h-108z">\n'
        '        <aapt:attr name="android:fillColor">\n'
        '            <gradient android:type="radial" android:centerX="30" android:centerY="24" android:gradientRadius="72">\n'
        '                <item android:offset="0" android:color="#24FFFFFF" />\n'
        '                <item android:offset="1" android:color="#00FFFFFF" />\n'
        '            </gradient>\n'
        '        </aapt:attr>\n'
        '    </path>\n',
        aapt=True,
    )
    shadow = BUBBLE.replace("M39,29", "M39,31.5", 1)
    foreground = vector(
        path(shadow, fill=f"#FF{SHADOW[1:]}", alpha="0.30")
        + path(BUBBLE, fill="@color/launcher_foreground")
        + path(circle(*HALO), fill="@color/launcher_accent", alpha="0.18")
        + "    <path\n        android:fillColor=\"#00000000\"\n        android:strokeColor=\"@color/launcher_accent\"\n"
          "        android:strokeWidth=\"2.2\"\n        android:strokeLineCap=\"round\"\n"
          f"        android:pathData=\"{CURVE}\" />\n"
        + path(dots, fill="@color/launcher_accent")
    )
    # Monochrome: the bubble with the dots cut out; a thin cut-out curve would vanish at small sizes.
    holes = "".join(circle(x, y, r, cw=False) for x, y, r in DOTS)
    monochrome = vector(
        '    <path\n        android:fillColor="#FFFFFFFF"\n        android:fillType="evenOdd"\n'
        f'        android:pathData="{BUBBLE}{holes}" />\n'
    )
    (RES / "ic_launcher_background.xml").write_text(background, encoding="utf-8")
    (RES / "ic_launcher_foreground.xml").write_text(foreground, encoding="utf-8")
    (RES / "ic_launcher_monochrome.xml").write_text(monochrome, encoding="utf-8")

    svg = (
        '<svg xmlns="http://www.w3.org/2000/svg" viewBox="18 18 72 72" width="512" height="512">'
        f'<defs><linearGradient id="bg" x1="0" y1="0" x2="108" y2="108" gradientUnits="userSpaceOnUse">'
        f'<stop offset="0" stop-color="{TOP}"/><stop offset="1" stop-color="{BOTTOM_BG}"/></linearGradient></defs>'
        '<rect x="0" y="0" width="108" height="108" fill="url(#bg)"/>'
        '<radialGradient id="light" cx="30" cy="24" r="72" gradientUnits="userSpaceOnUse">'
        '<stop offset="0" stop-color="#FFFFFF" stop-opacity="0.14"/><stop offset="1" stop-color="#FFFFFF" stop-opacity="0"/></radialGradient>'
        '<rect x="0" y="0" width="108" height="108" fill="url(#light)"/>'
        f'<path d="{shadow}" fill="{SHADOW}" fill-opacity="0.30"/>'
        f'<path d="{BUBBLE}" fill="{WHITE}"/>'
        f'<path d="{circle(*HALO)}" fill="{ACCENT}" fill-opacity="0.18"/>'
        f'<path d="{CURVE}" fill="none" stroke="{ACCENT}" stroke-width="2.2" stroke-linecap="round"/>'
        f'<path d="{dots}" fill="{ACCENT}"/></svg>\n'
    )
    out = ROOT / "fastlane/metadata/android/en-US/images"
    out.mkdir(parents=True, exist_ok=True)
    (out / "icon.svg").write_text(svg, encoding="utf-8")
    print("wrote the launcher layers and", out / "icon.svg")


if __name__ == "__main__":
    main()
