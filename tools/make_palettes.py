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

"""Writes the colour palettes in app/src/main/kotlin/app/ouilearn/ui/theme/Palettes.kt.

Each palette is a full Material 3 colour scheme, light and dark, worked out from a seed colour. Every
role uses the tone Material 3 gives it (primary is tone 40 in light mode and 80 in dark, the text on
it 100 and 20, surfaces 98 and 6, and so on). A tone is a CIELAB lightness, so the contrast between
any two roles is the same as in Material's own schemes, whatever the colour: text stays readable on
its background in both modes. Hue and colourfulness come from the seed (CIELAB LCh), and where a
colour falls outside what a screen can show (sRGB), only its colourfulness is reduced, never its tone.

Classic, the app's original blue, is written out in Theme.kt and is not touched here. After changing a
seed, run

    python3 tools/make_palettes.py

and commit the new Palettes.kt. It uses only the standard library, and the output is deterministic.
"""
import math
from pathlib import Path

from license_headers import with_header

OUT = Path(__file__).resolve().parent.parent / "app/src/main/kotlin/app/ouilearn/ui/theme/Palettes.kt"

# Settings.Palette name, seed, how colourful (calm or playful), and an optional second seed whose hue
# becomes the accent (tertiary) colour instead of the seed's hue turned by TERTIARY_TURN.
PALETTES = [
    ("Lavender", 0x8E7CC3, "calm", None),
    # Maple red with a lake-blue accent.
    ("Maple", 0xC1440E, "playful", 0x2A7F8F),
    ("Riviera", 0x0097A7, "playful", None),
    ("Pistachio", 0x93C572, "calm", None),
    ("Raspberry", 0xE30B5C, "playful", None),
    ("CafeAuLait", 0xA67B5B, "calm", 0x4F7C82),
    # Golden petals, green leaves.
    ("Sunflower", 0xFFC512, "playful", None),
    # Bleu de France, with the flag's red as the accent.
    ("Tricolore", 0x0055A4, "playful", 0xEF4135),
]

# CIELAB chroma of each tonal palette: primary, secondary, tertiary, neutral, neutral variant.
CHROMA = {
    "calm": (42, 14, 26, 4, 8),
    "playful": (64, 22, 40, 5, 10),
}
# How far the tertiary hue turns from the primary one, in degrees, when there is no second seed.
TERTIARY_TURN = 60
# The error colours are the same in every palette, as in Material's baseline: red, hue 25 in CAM16.
ERROR = 0xBA1A1A

# Compose role, palette, light tone, dark tone. P primary, S secondary, T tertiary, N neutral,
# V neutral variant, E error.
ROLES = [
    ("primary", "P", 40, 80),
    ("onPrimary", "P", 100, 20),
    ("primaryContainer", "P", 90, 30),
    ("onPrimaryContainer", "P", 10, 90),
    ("inversePrimary", "P", 80, 40),
    ("secondary", "S", 40, 80),
    ("onSecondary", "S", 100, 20),
    ("secondaryContainer", "S", 90, 30),
    ("onSecondaryContainer", "S", 10, 90),
    ("tertiary", "T", 40, 80),
    ("onTertiary", "T", 100, 20),
    ("tertiaryContainer", "T", 90, 30),
    ("onTertiaryContainer", "T", 10, 90),
    ("background", "N", 98, 6),
    ("onBackground", "N", 10, 90),
    ("surface", "N", 98, 6),
    ("onSurface", "N", 10, 90),
    ("surfaceVariant", "V", 90, 30),
    ("onSurfaceVariant", "V", 30, 80),
    ("surfaceTint", "P", 40, 80),
    ("inverseSurface", "N", 20, 90),
    ("inverseOnSurface", "N", 95, 20),
    ("error", "E", 40, 80),
    ("onError", "E", 100, 20),
    ("errorContainer", "E", 90, 30),
    ("onErrorContainer", "E", 10, 90),
    ("outline", "V", 50, 60),
    ("outlineVariant", "V", 80, 30),
    ("scrim", "N", 0, 0),
    ("surfaceBright", "N", 98, 24),
    ("surfaceDim", "N", 87, 6),
    ("surfaceContainerLowest", "N", 100, 4),
    ("surfaceContainerLow", "N", 96, 10),
    ("surfaceContainer", "N", 94, 12),
    ("surfaceContainerHigh", "N", 92, 17),
    ("surfaceContainerHighest", "N", 90, 22),
]

WHITE = (0.95047, 1.0, 1.08883)  # D65


def to_linear(c):
    return c / 12.92 if c <= 0.04045 else ((c + 0.055) / 1.055) ** 2.4


def from_linear(c):
    return 12.92 * c if c <= 0.0031308 else 1.055 * c ** (1 / 2.4) - 0.055


def rgb_to_lab(rgb):
    r, g, b = (to_linear(((rgb >> s) & 0xFF) / 255) for s in (16, 8, 0))
    xyz = (
        0.4124564 * r + 0.3575761 * g + 0.1804375 * b,
        0.2126729 * r + 0.7151522 * g + 0.0721750 * b,
        0.0193339 * r + 0.1191920 * g + 0.9503041 * b,
    )
    f = [t ** (1 / 3) if t > 216 / 24389 else (24389 / 27 * t + 16) / 116 for t in (v / w for v, w in zip(xyz, WHITE))]
    return 116 * f[1] - 16, 500 * (f[0] - f[1]), 200 * (f[1] - f[2])


def lab_to_linear_rgb(lab):
    l, a, b = lab
    fy = (l + 16) / 116
    fx = fy + a / 500
    fz = fy - b / 200

    def inv(t):
        return t ** 3 if t ** 3 > 216 / 24389 else (116 * t - 16) / (24389 / 27)

    x, y, z = (inv(t) * w for t, w in zip((fx, fy, fz), WHITE))
    return (
        3.2404542 * x - 1.5371385 * y - 0.4985314 * z,
        -0.9692660 * x + 1.8760108 * y + 0.0415560 * z,
        0.0556434 * x - 0.2040259 * y + 1.0572252 * z,
    )


def in_gamut(linear):
    return all(-1e-6 <= c <= 1 + 1e-6 for c in linear)


def tone(hue, chroma, lightness):
    """The colour of [lightness] at [hue], as colourful as sRGB allows up to [chroma]."""
    if lightness <= 0:
        return 0x000000
    if lightness >= 100:
        return 0xFFFFFF

    def at(c):
        h = math.radians(hue)
        return lab_to_linear_rgb((lightness, c * math.cos(h), c * math.sin(h)))

    low, high = 0.0, float(chroma)
    if not in_gamut(at(high)):
        for _ in range(40):
            mid = (low + high) / 2
            if in_gamut(at(mid)):
                low = mid
            else:
                high = mid
        high = low
    r, g, b = (round(max(0.0, min(1.0, from_linear(max(0.0, c)))) * 255) for c in at(high))
    return (r << 16) | (g << 8) | b


def hue_of(rgb):
    _, a, b = rgb_to_lab(rgb)
    return math.degrees(math.atan2(b, a)) % 360


def chroma_of(rgb):
    _, a, b = rgb_to_lab(rgb)
    return math.hypot(a, b)


def palettes(seed, mood, accent):
    p, s, t, n, v = CHROMA[mood]
    hue = hue_of(seed)
    if accent is None:
        tertiary = ((hue + TERTIARY_TURN) % 360, t)
    else:
        # An accent seed keeps its own colourfulness, up to the mood's limit.
        tertiary = (hue_of(accent), min(t, chroma_of(accent)))
    error_hue = hue_of(ERROR)
    return {
        "P": (hue, p),
        "S": (hue, s),
        "T": tertiary,
        "N": (hue, n),
        "V": (hue, v),
        "E": (error_hue, 70),
    }


def relative_luminance(rgb):
    r, g, b = (to_linear(((rgb >> s) & 0xFF) / 255) for s in (16, 8, 0))
    return 0.2126 * r + 0.7152 * g + 0.0722 * b


def contrast(a, b):
    la, lb = sorted((relative_luminance(a), relative_luminance(b)), reverse=True)
    return (la + 0.05) / (lb + 0.05)


# Text roles and what they sit on; each pair must reach 4.5:1, the WCAG level for body text.
PAIRS = [
    ("onPrimary", "primary"), ("onPrimaryContainer", "primaryContainer"),
    ("onSecondary", "secondary"), ("onSecondaryContainer", "secondaryContainer"),
    ("onTertiary", "tertiary"), ("onTertiaryContainer", "tertiaryContainer"),
    ("onSurface", "surface"), ("onSurfaceVariant", "surface"), ("onSurfaceVariant", "surfaceContainerHighest"),
    ("onBackground", "background"), ("primary", "surface"), ("primary", "surfaceContainerHigh"),
    ("onError", "error"), ("onErrorContainer", "errorContainer"), ("inverseOnSurface", "inverseSurface"),
]


def scheme(seed, mood, accent, dark):
    pal = palettes(seed, mood, accent)
    out = {}
    for role, key, light_tone, dark_tone in ROLES:
        hue, chroma = pal[key]
        out[role] = tone(hue, chroma, dark_tone if dark else light_tone)
    for text, back in PAIRS:
        ratio = contrast(out[text], out[back])
        assert ratio >= 4.5, f"{seed:06X} {'dark' if dark else 'light'}: {text} on {back} is {ratio:.2f}:1"
    return out


def kotlin():
    lines = [
        "// Generated by tools/make_palettes.py. Change the seeds there and run it again.",
        "package app.ouilearn.ui.theme",
        "",
        "import androidx.compose.material3.ColorScheme",
        "import androidx.compose.material3.darkColorScheme",
        "import androidx.compose.material3.lightColorScheme",
        "import androidx.compose.ui.graphics.Color",
        "import app.ouilearn.data.Palette",
        "",
        "/** The light and dark scheme of every palette but Classic, which is in Theme.kt. */",
        "internal val GeneratedSchemes: Map<Palette, Pair<ColorScheme, ColorScheme>> by lazy {",
        "    mapOf(",
    ]
    for name, seed, mood, accent in PALETTES:
        lines.append(f"        Palette.{name} to Pair(")
        for dark in (False, True):
            lines.append(f"            {'darkColorScheme' if dark else 'lightColorScheme'}(")
            for role, rgb in scheme(seed, mood, accent, dark).items():
                lines.append(f"                {role} = Color(0xFF{rgb:06X}),")
            lines.append("            ),")
        lines.append("        ),")
    lines += ["    )", "}", ""]
    return "\n".join(lines)


def main():
    # The copyright and licence notice every source file starts with; see tools/license_headers.py.
    OUT.write_text(with_header(OUT, kotlin()), encoding="utf-8")
    print(f"Wrote {OUT}")


if __name__ == "__main__":
    main()
