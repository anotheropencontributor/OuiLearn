#!/usr/bin/env python3
# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
#
# Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
# the GPL allows.

"""Fails if a sound in app/src/main/res/raw or a font in the shared resources has no GPL-compatible
licence in tools/asset_licenses.tsv."""
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
ALLOWED = {"OFL-1.1", "CC0-1.0", "CC-BY-4.0", "CC-BY-SA-4.0", "GPL-3.0-or-later", "MIT", "Apache-2.0", "BSD-3-Clause"}


def main() -> int:
    listed = {}
    for line in (ROOT / "tools/asset_licenses.tsv").read_text(encoding="utf-8").splitlines():
        if not line.strip() or line.startswith("#"):
            continue
        name, licence, _source = line.split("\t", 2)
        listed[name] = licence
    problems = []
    files = sorted((ROOT / "app/src/main/res/raw").iterdir()) + sorted((ROOT / "ui/src/commonMain/composeResources/font").iterdir())
    for f in files:
        if f.name not in listed:
            problems.append(f"{f.name}: not listed in tools/asset_licenses.tsv")
        elif listed[f.name] not in ALLOWED:
            problems.append(f"{f.name}: licence {listed[f.name]} is not on the GPL v3 compatible list")
    for p in problems:
        print(f"::error title=Asset licence::{p}")
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
