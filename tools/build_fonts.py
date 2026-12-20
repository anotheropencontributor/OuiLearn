#!/usr/bin/env python3
# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
#
# Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
# the GPL allows.

"""Builds the app's bundled fonts from the variable Literata and Inter fonts.

The interface uses two typefaces, both under the SIL Open Font License 1.1:

- Literata, for French text and headings
- Inter, for the rest of the interface

The sources are the variable fonts from the Google Fonts repository (github.com/google/fonts,
ofl/literata and ofl/inter). Download these four files into one folder:

    Literata[opsz,wght].ttf   Literata-Italic[opsz,wght].ttf
    Inter[opsz,wght].ttf      Inter-Italic[opsz,wght].ttf

Then run, with fontTools installed (python3 -m pip install fonttools):

    python3 tools/build_fonts.py FOLDER

It writes one static font per weight into ui/src/commonMain/composeResources/font, each fixed
at the optical size it is used at and cut down to the characters in CHARACTERS. A character the
fonts leave out still shows, in the system's own font.
"""
import sys
from pathlib import Path

from fontTools import subset
from fontTools.ttLib import TTFont
from fontTools.varLib import instancer

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "ui/src/commonMain/composeResources/font"

# Output file, source file, weight, optical size (in points), style name.
# Literata's optical size follows where each weight is used: 400 for French in running text,
# 500 for large headings and headwords, 600 for section titles. Inter is used at 13 to 15.
FONTS = [
    ("literata_regular.ttf", "Literata[opsz,wght].ttf", 400, 12, "Regular"),
    ("literata_italic.ttf", "Literata-Italic[opsz,wght].ttf", 400, 12, "Italic"),
    ("literata_medium.ttf", "Literata[opsz,wght].ttf", 500, 24, "Medium"),
    ("literata_semibold.ttf", "Literata[opsz,wght].ttf", 600, 18, "SemiBold"),
    ("inter_regular.ttf", "Inter[opsz,wght].ttf", 400, 14, "Regular"),
    ("inter_italic.ttf", "Inter-Italic[opsz,wght].ttf", 400, 14, "Italic"),
    ("inter_medium.ttf", "Inter[opsz,wght].ttf", 500, 14, "Medium"),
    ("inter_semibold.ttf", "Inter[opsz,wght].ttf", 600, 14, "SemiBold"),
]

# Latin with French and other western European letters, combining accents, the punctuation French
# uses (guillemets, curly quotes, no-break and thin spaces), the superscripts in 1re and 2e, the
# euro, and the arrows and maths signs the lessons and screens use.
CHARACTERS = [
    (0x0020, 0x007E),
    (0x00A0, 0x017F),
    (0x0192, 0x0192),
    (0x0218, 0x021B),
    (0x02B0, 0x02FF),
    (0x0300, 0x036F),
    (0x1D49, 0x1D49),
    (0x2000, 0x206F),
    (0x2070, 0x209F),
    (0x20AC, 0x20AC),
    (0x2116, 0x2116),
    (0x2122, 0x2122),
    (0x2190, 0x2193),
    (0x2212, 0x2212),
    (0x2215, 0x2215),
    (0x221E, 0x221E),
    (0x2248, 0x2248),
    (0x2260, 0x2265),
    (0x22EE, 0x22EE),
    (0x2A7D, 0x2A7E),
]

# OpenType features to keep besides the defaults (kerning, ligatures, accents): tabular and lining
# figures, for counts that change in place.
FEATURES = ["tnum", "lnum", "pnum"]


def build(source_dir: Path) -> None:
    OUT.mkdir(parents=True, exist_ok=True)
    unicodes = [u for start, end in CHARACTERS for u in range(start, end + 1)]
    for out_name, source_name, weight, size, style in FONTS:
        font = TTFont(source_dir / source_name)
        font = instancer.instantiateVariableFont(font, {"wght": weight, "opsz": size}, updateFontNames=False)
        set_style_name(font, style)
        options = subset.Options()
        options.layout_features = subset.Options().layout_features + FEATURES
        options.name_IDs = ["*"]
        options.name_languages = ["*"]
        options.notdef_outline = True
        options.glyph_names = False
        subsetter = subset.Subsetter(options)
        subsetter.populate(unicodes=unicodes)
        subsetter.subset(font)
        add_narrow_space(font)
        font.save(OUT / out_name)
        print(f"{out_name}: {(OUT / out_name).stat().st_size // 1024} KB")


def add_narrow_space(font: TTFont) -> None:
    """Gives the font a narrow no-break space if it has none.

    French puts one before ; ! ? and inside guillemets. Literata has no glyph for it, so it would
    come from the system's font, with that font's width. It shares the thin space's glyph instead.
    """
    for table in font["cmap"].tables:
        if table.isUnicode() and 0x202F not in table.cmap and 0x2009 in table.cmap:
            table.cmap[0x202F] = table.cmap[0x2009]


def set_style_name(font: TTFont, style: str) -> None:
    """Names the static font after its weight, so tools that list fonts show the right style."""
    name = font["name"]
    family = name.getDebugName(16) or name.getDebugName(1)
    family = family.split(" ")[0]
    for record in list(name.names):
        if record.nameID in (1, 2, 4, 6, 16, 17, 25):
            name.removeNames(nameID=record.nameID)
    ribbi = style in ("Regular", "Italic")
    name.setName(family if ribbi else f"{family} {style}", 1, 3, 1, 0x409)
    name.setName(style if ribbi else "Regular", 2, 3, 1, 0x409)
    name.setName(family, 16, 3, 1, 0x409)
    name.setName(style, 17, 3, 1, 0x409)
    name.setName(f"{family} {style}", 4, 3, 1, 0x409)
    name.setName(f"{family}-{style}", 6, 3, 1, 0x409)
    if "STAT" in font:
        del font["STAT"]


if __name__ == "__main__":
    if len(sys.argv) != 2:
        print(__doc__)
        sys.exit(2)
    build(Path(sys.argv[1]))
