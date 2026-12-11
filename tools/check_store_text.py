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

"""Fails if the store text in fastlane/metadata is longer than F-Droid and app stores accept.

F-Droid reads the title, the short and full descriptions and the changelog for each versionCode
from fastlane/metadata/android/<language>/. Text over these limits is cut off or rejected:

    title.txt              50 characters
    short_description.txt  80 characters
    full_description.txt   4,000 characters
    changelogs/<n>.txt     500 characters
"""
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
LIMITS = {"title.txt": 50, "short_description.txt": 80, "full_description.txt": 4000}
CHANGELOG_LIMIT = 500


def current_version_code() -> int | None:
    gradle = (ROOT / "app/build.gradle.kts").read_text(encoding="utf-8")
    m = re.search(r"\bversionCode\s*=\s*(\d+)", gradle)
    return int(m.group(1)) if m else None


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
            if lang.name.startswith("en") and "—" in text:
                problems.append(f"{path.relative_to(ROOT)} contains an em dash (—)")
    for p in problems:
        print(f"::error title=Store text::{p}")
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
