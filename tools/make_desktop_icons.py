#!/usr/bin/env python3
# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
#
# Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
# the GPL allows.

"""Draws the desktop app's and the iPhone's icons from the phone icon's shapes in make_icon.py, and renders
the store icon.

    python3 tools/make_desktop_icons.py

Windows and Linux show apps as free-standing shapes, so there the icon is the phone icon's white
bubble alone, with its green line and dots, outlined in the phone icon's dark grey so it holds on
light and dark taskbars. Up to 32 px the middle dot is left out and the line and outline are thicker,
so they still read. macOS icons sit on a rounded square of Apple's proportions (824 of 1024,
corner 185) with a soft shadow, so the Mac keeps the phone's dark tile and white bubble in that shape.

Writes the SVGs to desktop/packaging/icons, then renders them with rsvg-convert (librsvg) and packs
them with Pillow into desktop/packaging/ouilearn.png (512 px, Linux packages and the Flatpak),
ouilearn.ico (Windows), ouilearn.icns (macOS), the Windows package's tiles and list icons in
desktop/packaging/msix/Assets, and the window and tray icons in desktop/src/jvmMain/resources.

The iPhone and iPad icon is the phone's own square (fastlane/metadata/android/en-US/images/icon.svg,
from make_icon.py) at 1024 px without transparency, which iOS rounds itself; it goes to
ios/App/Assets.xcassets/AppIcon.appiconset. Beside it go the two other appearances iOS 18 asks for:
the bubble alone on a clear ground for dark Home Screens, where iOS puts its own dark behind it, and
a grey one for tinted Home Screens, which iOS colours by how light each part is. The icon a learner
can pick in Settings, Original, gets the same three in AppIconOriginal.appiconset.

The store icon, icon.png (512 px) beside that SVG, is the SVG rendered as it is.
"""
import io
import json
import subprocess
from dataclasses import replace
from pathlib import Path

from PIL import Image

from make_icon import (ACCENT, ACCENT_LAST, BACKGROUND, BUBBLE, HALO, ORIGINAL_REVIEWS, REVIEWS, WHITE, bubble_svg,
                       reviews_svg)

ROOT = Path(__file__).resolve().parent.parent
PACKAGING = ROOT / "desktop/packaging"
SOURCES = PACKAGING / "icons"
RESOURCES = ROOT / "desktop/src/jvmMain/resources"
STORE_ICON = ROOT / "fastlane/metadata/android/en-US/images/icon.svg"
# Kept the same as TRAY_SIZES in desktop/src/jvmMain/kotlin/app/ouilearn/desktop/DesktopTray.kt.
TRAY_SIZES = (16, 20, 22, 24, 32, 40, 44, 48, 64)

# The outline round the free-standing bubble, in icon units, and both the outline and the line of reviews
# up to SMALL pixels, where thin ones would vanish.
SMALL = 32
OUTLINE, OUTLINE_SMALL = 2.6, 3.6
REVIEWS_SMALL = replace(REVIEWS, width=4.6, dots=((37.4, 59.2, 5), (68.4, 41.8, 6.4)), halo=(68.4, 41.8, 9.6))
TILE_TOP = "#34413C"

# The Original icon's colours, @color/launcher_original_* in the Android app.
ORIGINAL_BACKGROUND, ORIGINAL_ACCENT = "#2B2D31", "#E8574F"
# The tinted appearance is read by its lightness alone: the bubble takes the tint in full, the line
# and dots less of it. Its ground is the dark grey Apple's own template has.
TINTED_TOP, TINTED_BOTTOM = "#313131", "#141414"
TINTED_LINE, TINTED_HALO = "#1E1E1E", "#C4C4C4"
ORIGINAL_TINTED_LINE, ORIGINAL_TINTED_LAST = "#6E6E6E", "#3A3A3A"

# Around the bubble, which runs from 27 to 81 across and 29 to 80.5 down in the phone icon's units.
BUBBLE_VIEW = 'viewBox="25 25.5 58 58"'


def free_bubble_svg(small):
    return f'''<svg xmlns="http://www.w3.org/2000/svg" {BUBBLE_VIEW}>
<path d="{BUBBLE}" fill="{WHITE}" stroke="{BACKGROUND}" stroke-width="{OUTLINE_SMALL if small else OUTLINE}" stroke-linejoin="round"/>
{reviews_svg(REVIEWS_SMALL if small else REVIEWS, ACCENT, ACCENT_LAST, HALO)}
</svg>
'''


def macos_svg():
    scale = 824 / 72
    return f'''<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 1024 1024">
<defs>
<linearGradient id="tile" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="{TILE_TOP}"/><stop offset="1" stop-color="{BACKGROUND}"/></linearGradient>
<filter id="shadow" x="-20%" y="-20%" width="140%" height="140%"><feDropShadow dx="0" dy="12" stdDeviation="14" flood-color="#000000" flood-opacity="0.32"/></filter>
<clipPath id="shape"><rect x="100" y="100" width="824" height="824" rx="185"/></clipPath>
</defs>
<rect x="100" y="100" width="824" height="824" rx="185" fill="url(#tile)" filter="url(#shadow)"/>
<g clip-path="url(#shape)"><g transform="translate(100,100) scale({scale:.4f}) translate(-18,-18)">
{bubble_svg(REVIEWS, ACCENT, ACCENT_LAST, HALO)}
</g></g>
<rect x="100.5" y="100.5" width="823" height="823" rx="184.5" fill="none" stroke="#FFFFFF" stroke-opacity="0.08"/>
</svg>
'''


def render(svg: Path, size: int) -> Image.Image:
    png = subprocess.run(["rsvg-convert", "-w", str(size), "-h", str(size), str(svg)], check=True, capture_output=True).stdout
    return Image.open(io.BytesIO(png)).convert("RGBA")


def bubble(size):
    return render(SOURCES / ("ouilearn-small.svg" if size <= SMALL else "ouilearn.svg"), size)


def padded(size, share):
    """The bubble at a share of a transparent square, for tiles that frame the icon."""
    inner = round(size * share)
    canvas = Image.new("RGBA", (size, size))
    canvas.paste(bubble(inner), ((size - inner) // 2, (size - inner) // 2))
    return canvas


def msix_assets():
    """The files AppxManifest.xml names, at the sizes and in the names Windows looks up.

    Square44x44Logo is the Start menu list, taskbar and Settings icon; the targetsize files are drawn
    for each size, and the altform ones tell Windows to show them without a coloured plate,
    -unplated on a dark taskbar and -lightunplated on a light one. The sizes are those of Microsoft's list
    (App icon construction), so no icon is stretched at any scale of the screen.
    Square150x150Logo is the Start tile, which leaves space around the icon. StoreLogo is the
    package's own logo, shown by the installer and in Settings.
    """
    assets = PACKAGING / "msix/Assets"
    assets.mkdir(parents=True, exist_ok=True)
    for old in assets.glob("*.png"):
        old.unlink()
    for scale in (100, 200):
        bubble(44 * scale // 100).save(assets / f"Square44x44Logo.scale-{scale}.png")
        padded(150 * scale // 100, 0.6).save(assets / f"Square150x150Logo.scale-{scale}.png")
        padded(50 * scale // 100, 0.9).save(assets / f"StoreLogo.scale-{scale}.png")
    for size in (16, 20, 24, 30, 32, 36, 40, 48, 60, 64, 72, 80, 96, 256):
        image = bubble(size)
        image.save(assets / f"Square44x44Logo.targetsize-{size}.png")
        image.save(assets / f"Square44x44Logo.targetsize-{size}_altform-unplated.png")
        image.save(assets / f"Square44x44Logo.targetsize-{size}_altform-lightunplated.png")


def ios_svg(ground, line, accent, last, halo):
    """The phone icon's square: its 72 units across the middle of the 108, as the store icon is cut."""
    return f'''<svg xmlns="http://www.w3.org/2000/svg" viewBox="18 18 72 72" width="1024" height="1024">
<defs><linearGradient id="tinted" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="{TINTED_TOP}"/><stop offset="1" stop-color="{TINTED_BOTTOM}"/></linearGradient></defs>
{ground}
{bubble_svg(line, accent, last, halo)}
</svg>
'''


def ios_icons():
    """Each icon in iOS's three appearances, with the list (Contents.json) that tells Xcode which is which."""
    catalog = ROOT / "ios/App/Assets.xcassets"
    for name, background, line, (accent, last, halo), tinted in (
        ("AppIcon", BACKGROUND, REVIEWS, (ACCENT, ACCENT_LAST, HALO), (TINTED_LINE, TINTED_LINE, TINTED_HALO)),
        ("AppIconOriginal", ORIGINAL_BACKGROUND, ORIGINAL_REVIEWS, (ORIGINAL_ACCENT, ORIGINAL_ACCENT, ORIGINAL_ACCENT),
         (ORIGINAL_TINTED_LINE, ORIGINAL_TINTED_LAST, None)),
    ):
        folder = catalog / f"{name}.appiconset"
        folder.mkdir(parents=True, exist_ok=True)
        looks = {
            "": ios_svg(f'<rect x="0" y="0" width="108" height="108" fill="{background}"/>', line, accent, last, halo),
            "dark": ios_svg("", line, accent, last, halo),
            "tinted": ios_svg('<rect x="0" y="0" width="108" height="108" fill="url(#tinted)"/>', line, *tinted),
        }
        images = []
        for look, svg in looks.items():
            file = f"{name}-{look}.png" if look else f"{name}.png"
            png = subprocess.run(["rsvg-convert", "-w", "1024", "-h", "1024"], input=svg.encode(), check=True, capture_output=True).stdout
            image = Image.open(io.BytesIO(png)).convert("RGBA")
            # Only the dark appearance may be see-through; iOS refuses it in the others.
            (image if look == "dark" else image.convert("RGB")).save(folder / file)
            entry = {"filename": file, "idiom": "universal", "platform": "ios", "size": "1024x1024"}
            if look:
                entry["appearances"] = [{"appearance": "luminosity", "value": look}]
            images.append(entry)
        contents = {"images": images, "info": {"author": "xcode", "version": 1}}
        (folder / "Contents.json").write_text(json.dumps(contents, indent=2, separators=(",", " : ")) + "\n")


def main():
    SOURCES.mkdir(parents=True, exist_ok=True)
    (SOURCES / "ouilearn.svg").write_text(free_bubble_svg(small=False))
    (SOURCES / "ouilearn-small.svg").write_text(free_bubble_svg(small=True))
    (SOURCES / "ouilearn-macos.svg").write_text(macos_svg())

    bubble(512).save(PACKAGING / "ouilearn.png")
    sizes = [16, 20, 24, 32, 40, 48, 64, 128, 256]
    images = [bubble(s) for s in sizes]
    images[-1].save(PACKAGING / "ouilearn.ico", sizes=[(s, s) for s in sizes], append_images=images[:-1])
    mac = [render(SOURCES / "ouilearn-macos.svg", s) for s in (16, 32, 64, 128, 256, 512, 1024)]
    mac[-1].save(PACKAGING / "ouilearn.icns", append_images=mac[:-1])

    msix_assets()

    # The window icon, which taskbars scale down, and the tray icon at each size a tray asks for
    # (16, 22 or 24 px, times the screen's scale), so none is scaled down from a bigger one.
    bubble(256).save(RESOURCES / "ouilearn.png")
    (RESOURCES / "tray").mkdir(exist_ok=True)
    for size in TRAY_SIZES:
        bubble(size).save(RESOURCES / "tray" / f"ouilearn-{size}.png")

    ios_icons()
    render(STORE_ICON, 512).convert("RGB").save(STORE_ICON.with_suffix(".png"))


if __name__ == "__main__":
    main()
