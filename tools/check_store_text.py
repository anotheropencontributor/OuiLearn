#!/usr/bin/env python3
# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
#
# Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
# the GPL allows.

"""Fails if the store text is longer than F-Droid and the app stores accept.

F-Droid reads the title, the short and full descriptions and the changelog for each versionCode
from fastlane/metadata/android/<language>/, and the same text is pasted into Google Play. Text over
these limits is cut off or rejected. The title's is Google Play's; F-Droid takes 50 characters.

    title.txt              30 characters
    short_description.txt  80 characters
    full_description.txt   4,000 characters
    changelogs/<n>.txt     500 characters

The Microsoft Store listings are in desktop/packaging/store/listing/<language>/ and are pasted into
Partner Center by hand. The description is plain text with no HTML or links. The short description
can be 1,000 characters, but some views show only the first 270, so 270 is the limit here. The
package declares English and French with no region, so en and fr must each have every file.

    description.txt          10,000 characters
    short_description.txt    270 characters
    features.txt             20 lines of 200 characters
    keywords.txt             7 lines of 40 characters, 21 words in all
    system_requirements.txt  11 lines of 200 characters
    copyright.txt            200 characters
    license_terms.txt        10,000 characters

English text has no em dash, and French text, apart from changelogs already published, has its
no-break spaces before : ; ? ! » and after «.
"""
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
LIMITS = {"title.txt": 30, "short_description.txt": 80, "full_description.txt": 4000}
CHANGELOG_LIMIT = 500
STORE_LISTINGS = ROOT / "desktop/packaging/store/listing"
STORE_LIMITS = {"description.txt": 10000, "short_description.txt": 270, "copyright.txt": 200,
                "license_terms.txt": 10000}
STORE_LINES = {"features.txt": (20, 200), "keywords.txt": (7, 40), "system_requirements.txt": (11, 200)}
STORE_KEYWORD_WORDS = 21
STORE_LANGUAGES = ("en", "fr")


def current_version_code() -> int | None:
    gradle = (ROOT / "app/build.gradle.kts").read_text(encoding="utf-8")
    m = re.search(r"\bversionCode\s*=\s*(\d+)", gradle)
    return int(m.group(1)) if m else None


def check_style(path: Path, lang: str, text: str, problems: list[str]) -> None:
    if lang.startswith("en") and "—" in text:
        problems.append(f"{path.relative_to(ROOT)} contains an em dash (—)")
    if lang.startswith("fr") and re.search(r" [:;?!»]|« ", text):
        problems.append(f"{path.relative_to(ROOT)} has a plain space where French takes a no-break space (before : ; ? ! » and after «)")


def check_store_listings(problems: list[str]) -> None:
    found = {p.name for p in STORE_LISTINGS.iterdir() if p.is_dir()} if STORE_LISTINGS.is_dir() else set()
    for lang in sorted(STORE_LISTINGS / name for name in found | set(STORE_LANGUAGES)):
        for name in [*STORE_LIMITS, *STORE_LINES]:
            path = lang / name
            if not path.exists():
                problems.append(f"{path.relative_to(ROOT)} is missing")
                continue
            text = path.read_text(encoding="utf-8").strip()
            if name in STORE_LIMITS and len(text) > STORE_LIMITS[name]:
                problems.append(f"{path.relative_to(ROOT)} has {len(text)} characters, over the limit of {STORE_LIMITS[name]}")
            if name in STORE_LINES:
                most, width = STORE_LINES[name]
                lines = [line for line in text.splitlines() if line.strip()]
                if len(lines) > most:
                    problems.append(f"{path.relative_to(ROOT)} has {len(lines)} lines, over the limit of {most}")
                for line in lines:
                    if len(line) > width:
                        problems.append(f"{path.relative_to(ROOT)} has a line over {width} characters: {line[:40]}…")
            if name == "keywords.txt" and len(text.split()) > STORE_KEYWORD_WORDS:
                problems.append(f"{path.relative_to(ROOT)} has {len(text.split())} words, over the limit of {STORE_KEYWORD_WORDS}")
            if name == "description.txt" and re.search(r"<[a-z/]|https?://|www\.", text):
                problems.append(f"{path.relative_to(ROOT)} has HTML or a link, which the Store doesn't allow in a description")
            check_style(path, lang.name, text, problems)


def main() -> int:
    problems = []
    version_code = current_version_code()
    languages = sorted(p for p in (ROOT / "fastlane/metadata/android").iterdir() if p.is_dir())
    for lang in languages:
        files = [(lang / name, limit) for name, limit in LIMITS.items()]
        files += [(f, CHANGELOG_LIMIT) for f in sorted((lang / "changelogs").glob("*.txt"))]
        if version_code is not None:
            current_log = lang / "changelogs" / f"{version_code}.txt"
            if not current_log.exists():
                problems.append(f"{current_log.relative_to(ROOT)} is missing for versionCode {version_code}")
        for path, limit in files:
            if not path.exists():
                problems.append(f"{path.relative_to(ROOT)} is missing")
                continue
            text = path.read_text(encoding="utf-8").strip()
            length = len(text)
            if length > limit:
                problems.append(f"{path.relative_to(ROOT)} has {length} characters, over the limit of {limit}")
            # Older changelogs are left as they were published.
            current = path.parent.name != "changelogs" or path.stem == str(version_code)
            if current or lang.name.startswith("en"):
                check_style(path, lang.name, text, problems)
    check_store_listings(problems)
    for p in problems:
        print(f"::error title=Store text::{p}")
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
