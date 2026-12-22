#!/usr/bin/env python3
# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
#
# Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
# the GPL allows.

"""Copies the strings that iOS itself shows into the iPhone and iPad app's bundle.

Every interface string lives in ui/src/commonMain/composeResources, where the shared screens read
it. A few are shown by iOS rather than by a screen, from files in the app's bundle: the names of
the actions in the Shortcuts app, the phrases Siri and Spotlight know them by, and the name of the
backup file type. This script writes those files, in English, French and Québec French, into
ios/App/<language>.lproj:

    Localizable.strings   every quoted word in ios/App/*.swift that is the name of a string
    AppShortcuts.strings  the spoken phrases (siri_*), which ios/App/Intents.swift has in English
    InfoPlist.strings     the app's name, the backup file type, and why the app may add a picture to
                          Photos, which Info.plist has in English

The Today widget is a program of its own with its own bundle, so the few strings it shows before
the app has written anything for it go into ios/Widget/<language>.lproj/Localizable.strings, found
in ios/Widget/*.swift the same way. ios/Shared is compiled into both and read for both.

The reminders, the actions under the app's icon and what the widget shows of a day are not here:
the app writes them while it runs, from the strings the screens use. Edit the strings in
composeResources, never in ios/App or ios/Widget.

    python3 tools/build_ios_strings.py          # rewrite the iOS copies
    python3 tools/build_ios_strings.py --check  # fail if they are out of date (CI)
"""
import html
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SOURCE = ROOT / "ui/src/commonMain/composeResources"
APP = ROOT / "ios/App"
WIDGET = ROOT / "ios/Widget"
SHARED = ROOT / "ios/Shared"
HEADER = "/* Written by tools/build_ios_strings.py from ui/src/commonMain/composeResources. Do not edit by hand. */\n"

# iOS's name for each language, and the folder its strings come from.
LANGUAGES = {"en": "values", "fr": "values-fr", "fr-CA": "values-fr-rCA"}
# English is one language to iOS here, so a string iOS shows must read the same in every spelling.
SPELLINGS = ["values-en-rUS", "values-en-rCA"]

STRING = re.compile(r'<string name="([a-z0-9_]+)"[^>]*>(.*?)</string>', re.DOTALL)
QUOTED = re.compile(r'"([a-z0-9]+(?:_[a-z0-9]+)+)"')
PHRASES = ["siri_study", "siri_lookup"]
FILE_KIND = "backup_file_kind"
PHOTOS_REASON = "photos_reason"
APP_NAME = "app_name"


# The Québec copy holds only the strings Québec changes; the rest are France French.
FALLBACK = {"values-fr-rCA": "values-fr"}


def strings(folder: str) -> dict[str, str]:
    text = (SOURCE / folder / "strings.xml").read_text("utf-8")
    own = {name: plain(value) for name, value in STRING.findall(text)}
    return strings(FALLBACK[folder]) | own if folder in FALLBACK else own


def plain(value: str) -> str:
    """A string as it is shown: XML entities and the escapes Compose resources take, resolved."""
    value = html.unescape(value)
    value = re.sub(r"\\u([0-9a-fA-F]{4})", lambda m: chr(int(m.group(1), 16)), value)
    return value.replace("\\n", "\n").replace('\\"', '"')


def quoted(value: str) -> str:
    return '"' + value.replace("\\", "\\\\").replace('"', '\\"').replace("\n", "\\n") + '"'


def table(pairs: list[tuple[str, str]]) -> str:
    return HEADER + "".join(f"{quoted(key)} = {quoted(value)};\n" for key, value in pairs)


def named_in_swift(folder: Path, names: set[str]) -> list[str]:
    found: set[str] = set()
    for path in sorted(folder.glob("*.swift")) + sorted(SHARED.glob("*.swift")):
        found.update(QUOTED.findall(path.read_text("utf-8")))
    return sorted(found & names)


def main() -> int:
    check = "--check" in sys.argv[1:]
    english = strings("values")
    keys = named_in_swift(APP, set(english))
    widget_keys = named_in_swift(WIDGET, set(english))
    errors: list[str] = []

    for key in keys + widget_keys:
        if "%" in english[key]:
            errors.append(f"{key} takes a value, which the Swift that names it doesn't give")
    for folder in SPELLINGS:
        other = strings(folder)
        for key in sorted(set(keys + widget_keys)) + PHRASES + [FILE_KIND, PHOTOS_REASON]:
            if other.get(key, english[key]) != english[key]:
                errors.append(f"{key} is spelt differently in {folder}; iOS has one English for these")

    intents = (APP / "Intents.swift").read_text("utf-8")
    for key in PHRASES:
        phrase = english[key]
        if phrase.count("%1$s") != 1:
            errors.append(f"{key} must name the app once, as %1$s")
        elif quoted(phrase.replace("%1$s", "\\(.applicationName)")).replace("\\\\(", "\\(") not in intents:
            errors.append(f"ios/App/Intents.swift doesn't have the phrase of {key}: {phrase}")
    if f"<string>{english[FILE_KIND]}</string>" not in (APP / "Info.plist").read_text("utf-8"):
        errors.append(f"ios/App/Info.plist doesn't name the backup file type as {FILE_KIND} does: {english[FILE_KIND]}")
    if f"<key>NSPhotoLibraryAddUsageDescription</key>\n\t<string>{english[PHOTOS_REASON]}</string>" not in (APP / "Info.plist").read_text("utf-8"):
        errors.append(f"ios/App/Info.plist doesn't say why the app adds to Photos as {PHOTOS_REASON} does: {english[PHOTOS_REASON]}")
    if errors:
        print("\n".join(errors))
        return 1

    stale = []
    for language, folder in LANGUAGES.items():
        local = strings(folder)
        missing = [key for key in keys + widget_keys + PHRASES + [FILE_KIND, PHOTOS_REASON] if key not in local]
        if missing:
            print(f"Not in {folder}/strings.xml: " + ", ".join(missing))
            return 1
        app = "${applicationName}"
        files = {
            APP / f"{language}.lproj/Localizable.strings": table([(key, local[key]) for key in keys]),
            APP / f"{language}.lproj/AppShortcuts.strings": table(
                [(english[key].replace("%1$s", app), local[key].replace("%1$s", app)) for key in PHRASES]
            ),
            APP / f"{language}.lproj/InfoPlist.strings": table(
                [
                    ("CFBundleDisplayName", english[APP_NAME]),
                    ("NSPhotoLibraryAddUsageDescription", local[PHOTOS_REASON]),
                    (english[FILE_KIND], local[FILE_KIND]),
                ]
            ),
            WIDGET / f"{language}.lproj/Localizable.strings": table([(key, local[key]) for key in widget_keys]),
        }
        for target, wanted in files.items():
            if target.exists() and target.read_text("utf-8") == wanted:
                continue
            if check:
                stale.append(str(target.relative_to(ROOT)))
            else:
                target.parent.mkdir(parents=True, exist_ok=True)
                target.write_text(wanted, "utf-8")
    if stale:
        print("Out of date, run python3 tools/build_ios_strings.py: " + ", ".join(stale))
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
