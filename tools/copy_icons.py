#!/usr/bin/env python3
# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
#
# Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
# the GPL allows.

"""Copies the Material icons the app uses into ui/src/materialIcons.

The app takes most icons from material-icons-core. The rest come from material-icons-extended,
which holds thousands of icons in a 37 MB library that the desktop packages would otherwise carry
whole (Android's R8 drops the unused ones, the desktop build has nothing that does). So the icons
the app uses from it are copied from its published sources, unchanged and under their own licence
(Apache 2.0), in the same packages, so code uses them as before.

Run it after using an icon that isn't in material-icons-core; the build fails on such an icon until
then. It reads every Icons.<style>.<Name> in app, ui and desktop, downloads the sources of the
version in gradle/libs.versions.toml, and rewrites the folder.

    python3 tools/copy_icons.py
"""
import io
import re
import shutil
import sys
import urllib.request
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "ui/src/materialIcons/kotlin"
MAVEN = "https://repo1.maven.org/maven2/org/jetbrains/compose/material"
USE = re.compile(r"\bIcons\.((?:AutoMirrored\.)?(?:Default|Filled|Outlined|Rounded|Sharp|TwoTone))\.(\w+)")


def sources(artifact: str, version: str) -> zipfile.ZipFile:
    url = f"{MAVEN}/{artifact}/{version}/{artifact}-{version}-sources.jar"
    with urllib.request.urlopen(url) as response:
        return zipfile.ZipFile(io.BytesIO(response.read()))


def main() -> int:
    catalog = (ROOT / "gradle/libs.versions.toml").read_text(encoding="utf-8")
    version = re.search(r'^composeMultiplatformIcons = "([^"]+)"', catalog, re.M).group(1)
    used = set()
    for top in ("app", "ui", "desktop"):
        for kt in (ROOT / top / "src").rglob("*.kt"):
            if OUT in kt.parents:
                continue
            for style, name in USE.findall(kt.read_text(encoding="utf-8")):
                folder = style.replace("Default", "Filled").replace(".", "/").lower()
                used.add(f"commonMain/androidx/compose/material/icons/{folder}/{name}.kt")

    core = set(sources("material-icons-core", version).namelist())
    extended = sources("material-icons-extended", version)
    wanted = sorted(path for path in used if path not in core)
    unknown = [path for path in wanted if path not in extended.namelist()]
    if unknown:
        print("Not in material-icons " + version + ":\n  " + "\n  ".join(unknown), file=sys.stderr)
        return 1

    shutil.rmtree(OUT, ignore_errors=True)
    for path in wanted:
        target = OUT / path.removeprefix("commonMain/")
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_bytes(extended.read(path))
    print(f"{len(wanted)} icons from material-icons-extended {version} in {OUT.relative_to(ROOT)}, "
          f"{len(used) - len(wanted)} from material-icons-core.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
