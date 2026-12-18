#!/usr/bin/env python3
# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
#
# Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
# the GPL allows.

"""Copies the strings that Android itself shows into the app's Android resources.

Every interface string lives in ui/src/commonMain/composeResources, where the shared screens read
it. A few are shown by Android rather than by a screen: the app's name, the notification texts,
the launcher shortcuts and the home screen widget. Those need Android resources, so this script
copies them, in every language, into app/src/main/res/values*/strings.xml.

It finds them by looking for R.string.x and R.plurals.x in app/src/main/kotlin and @string/x in
the app's other resource files and its manifest. Edit the strings in composeResources, never in
app/src/main/res.

    python3 tools/build_android_strings.py          # rewrite the Android copies
    python3 tools/build_android_strings.py --check  # fail if they are out of date (CI)
"""
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SOURCE = ROOT / "ui/src/commonMain/composeResources"
APP = ROOT / "app/src/main"
TARGET = APP / "res"
HEADER = (
    "<!-- Copied by tools/build_android_strings.py from ui/src/commonMain/composeResources."
    " Do not edit by hand. -->\n"
)

ENTRY = re.compile(
    r'<(string|plurals) name="([a-z0-9_]+)"[^>]*>.*?</\1>', re.DOTALL
)
TEXT = re.compile(r"(<(?:string|item)\b[^>]*>)(.*?)(</(?:string|item)>)", re.DOTALL)


def used_keys() -> set[str]:
    keys: set[str] = set()
    for path in (APP / "kotlin").rglob("*.kt"):
        keys.update(re.findall(r"\bR\.(?:string|plurals)\.([a-z0-9_]+)", path.read_text("utf-8")))
    others = [APP / "AndroidManifest.xml"] + [
        p for p in TARGET.rglob("*.xml") if p.name != "strings.xml"
    ]
    for path in others:
        keys.update(re.findall(r"@string/([a-z0-9_]+)", path.read_text("utf-8")))
    return keys


def android_text(text: str) -> str:
    # Compose resources take ' and " as they are; Android needs them escaped.
    return text.replace("'", "\\'").replace('"', '\\"')


def build(folder: str, keys: set[str]) -> str | None:
    source = SOURCE / folder / "strings.xml"
    entries = {m.group(2): m.group(0) for m in ENTRY.finditer(source.read_text("utf-8"))}
    picked = [entries[k] for k in sorted(keys) if k in entries]
    if not picked:
        return None
    body = "\n".join(
        "    " + TEXT.sub(lambda m: m.group(1) + android_text(m.group(2)) + m.group(3), e)
        for e in picked
    )
    return '<?xml version="1.0" encoding="utf-8"?>\n' + HEADER + "<resources>\n" + body + "\n</resources>\n"


def main() -> int:
    check = "--check" in sys.argv[1:]
    keys = used_keys()
    missing = sorted(k for k in keys if f'name="{k}"' not in (SOURCE / "values/strings.xml").read_text("utf-8"))
    if missing:
        print("Not in composeResources/values/strings.xml: " + ", ".join(missing))
        return 1
    stale = []
    folders = sorted(d.name for d in SOURCE.iterdir() if d.name.startswith("values"))
    for folder in folders:
        wanted = build(folder, keys)
        target = TARGET / folder / "strings.xml"
        current = target.read_text("utf-8") if target.exists() else None
        if wanted == current:
            continue
        if check:
            stale.append(str(target.relative_to(ROOT)))
        elif wanted is None:
            target.unlink()
        else:
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_text(wanted, "utf-8")
    if stale:
        print("Out of date, run python3 tools/build_android_strings.py: " + ", ".join(stale))
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
