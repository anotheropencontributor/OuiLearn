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

"""Check that everything shipped in the app can be distributed under GPL v3.

Usage:
    ./gradlew -q :app:dependencies --configuration releaseRuntimeClasspath > build/runtime-deps.txt
    python3 tools/check_licenses.py build/runtime-deps.txt

What it checks:
  1. LICENSE is the GNU GPL v3.
  2. Every library in the release APK (the release runtime classpath, which includes :core) declares
     a licence that is compatible with GPL v3 in its Maven POM, following parent POMs. Libraries that
     declare several licences pass if any one of them is compatible.
  3. Every bundled deck says it is CC BY-SA 4.0 (one-way compatible with GPL v3) and the deck folder
     has its LICENSE file.
  4. NOTICE.md names every library licence that is not Apache 2.0, so the credits stay complete.

Test-only libraries (JUnit, Robolectric) are not shipped and are not checked.

POMs are read from the Gradle cache when present, otherwise downloaded from Google's Maven
repository or Maven Central and kept in build/license-poms. A library whose POM declares no licence,
or a licence this script does not recognise, fails the check until someone looks at it and records a
decision in tools/license_overrides.tsv.
"""

import json
import re
import sys
import urllib.request
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
CACHE = ROOT / "build" / "license-poms"
GRADLE_CACHE = Path.home() / ".gradle" / "caches" / "modules-2" / "files-2.1"
REPOS = [
    "https://dl.google.com/dl/android/maven2",
    "https://maven-central.storage-download.googleapis.com/maven2",
    "https://repo.maven.apache.org/maven2",
]
OVERRIDES = ROOT / "tools" / "license_overrides.tsv"

# Licences that can be combined with GPL v3 (https://www.gnu.org/licenses/license-list.html).
COMPATIBLE = {
    "Apache-2.0", "MIT", "BSD-2-Clause", "BSD-3-Clause", "ISC", "Zlib", "MPL-2.0",
    "LGPL-2.1-or-later", "LGPL-3.0", "GPL-3.0", "CC0-1.0", "Unlicense", "Public-Domain",
}

# (pattern matched against the licence name and URL, SPDX id). The first match wins.
PATTERNS = [
    (r"apache.*2|apache-2\.0|licenses/license-2\.0", "Apache-2.0"),
    (r"\bmit\b|opensource\.org/licenses/mit", "MIT"),
    (r"bsd.?2|simplified bsd|freebsd", "BSD-2-Clause"),
    (r"bsd.?3|new bsd|revised bsd|\bbsd\b", "BSD-3-Clause"),
    (r"\bisc\b", "ISC"),
    (r"zlib", "Zlib"),
    (r"mozilla public license.*2|mpl.?2", "MPL-2.0"),
    (r"lesser general public license.*2\.1|lgpl.?2\.1", "LGPL-2.1-or-later"),
    (r"lesser general public license.*3|lgpl.?3", "LGPL-3.0"),
    (r"general public license.*3|gpl.?3", "GPL-3.0"),
    (r"eclipse public license|\bepl\b", "EPL"),
    (r"common development and distribution|cddl", "CDDL"),
    (r"general public license.*2|gpl.?2", "GPL-2.0"),
    (r"cc0|creative commons zero", "CC0-1.0"),
    (r"unlicense", "Unlicense"),
    (r"public domain", "Public-Domain"),
]

DEP_LINE = re.compile(
    r"--- (?P<g>[\w.\-]+):(?P<a>[\w.\-]+)(?::(?P<v>[^\s]+))?(?: -> (?P<r>[^\s]+))?(?: \((?P<f>[*cn])\))?\s*$"
)


def spdx(name, url):
    text = f"{name or ''} {url or ''}".lower()
    for pattern, ident in PATTERNS:
        if re.search(pattern, text):
            return ident
    return None


def parse_dependencies(path):
    modules = set()
    for line in Path(path).read_text().splitlines():
        m = DEP_LINE.search(line)
        if not m or m.group("f") in ("c", "n"):
            continue
        version = m.group("r") or m.group("v")
        if version and not version.startswith("project"):
            modules.add((m.group("g"), m.group("a"), version))
    return sorted(modules)


def fetch_pom(group, artifact, version):
    name = f"{artifact}-{version}.pom"
    for found in (GRADLE_CACHE / group / artifact / version).glob(f"*/{name}"):
        return found.read_bytes()
    cached = CACHE / group / name
    if cached.exists():
        return cached.read_bytes()
    path = f"{group.replace('.', '/')}/{artifact}/{version}/{name}"
    for repo in REPOS:
        try:
            with urllib.request.urlopen(f"{repo}/{path}", timeout=30) as response:
                data = response.read()
        except Exception:
            continue
        cached.parent.mkdir(parents=True, exist_ok=True)
        cached.write_bytes(data)
        return data
    return None


def strip_ns(root):
    for el in root.iter():
        if isinstance(el.tag, str) and "}" in el.tag:
            el.tag = el.tag.split("}", 1)[1]
    return root


def pom_licenses(group, artifact, version, depth=0):
    """Returns (licences, where they were found), following parent POMs."""
    data = fetch_pom(group, artifact, version)
    if data is None:
        return None, f"no POM found for {group}:{artifact}:{version}"
    root = strip_ns(ET.fromstring(data))
    found = [
        (lic.findtext("name"), lic.findtext("url"))
        for lic in root.findall("./licenses/license")
    ]
    if found:
        return found, f"{group}:{artifact}:{version}"
    parent = root.find("./parent")
    if parent is not None and depth < 6:
        return pom_licenses(parent.findtext("groupId"), parent.findtext("artifactId"), parent.findtext("version"), depth + 1)
    return [], f"{group}:{artifact}:{version}"


def load_overrides():
    overrides = {}
    if OVERRIDES.exists():
        for line in OVERRIDES.read_text().splitlines():
            if not line.strip() or line.startswith("#"):
                continue
            module, ident, _reason = (line.split("\t") + ["", ""])[:3]
            overrides[module.strip()] = ident.strip()
    return overrides


def main(deps_file):
    problems = []

    if "GNU GENERAL PUBLIC LICENSE" not in (ROOT / "LICENSE").read_text()[:200] or \
            "Version 3" not in (ROOT / "LICENSE").read_text()[:200]:
        problems.append("LICENSE is not the GNU GPL v3 text")

    modules = parse_dependencies(deps_file)
    if not modules:
        problems.append(f"no dependencies found in {deps_file}; did the Gradle command change?")
    overrides = load_overrides()
    seen_licenses = {}
    rows = []
    for group, artifact, version in modules:
        key = f"{group}:{artifact}"
        if key in overrides:
            idents, source = {overrides[key]}, "tools/license_overrides.tsv"
        else:
            licenses, source = pom_licenses(group, artifact, version)
            if licenses is None:
                problems.append(f"{key}:{version}: {source}")
                continue
            idents = {spdx(name, url) or f"unrecognised ({name or url})" for name, url in licenses}
            if not idents:
                problems.append(f"{key}:{version}: the POM declares no licence; check it and add it to {OVERRIDES.name}")
                continue
        rows.append((key, version, ", ".join(sorted(idents))))
        if not idents & COMPATIBLE:
            problems.append(f"{key}:{version}: {', '.join(sorted(idents))} is not known to be compatible with GPL v3 (from {source})")
        for ident in idents & COMPATIBLE:
            seen_licenses.setdefault(ident, []).append(key)

    notice = (ROOT / "NOTICE.md").read_text()
    names = {
        "MIT": "MIT", "BSD-2-Clause": "BSD", "BSD-3-Clause": "BSD", "ISC": "ISC", "Zlib": "zlib",
        "MPL-2.0": "Mozilla Public License", "LGPL-2.1-or-later": "LGPL", "LGPL-3.0": "LGPL",
        "GPL-3.0": "GPL", "CC0-1.0": "CC0", "Unlicense": "Unlicense", "Public-Domain": "public domain",
    }
    for ident, users in sorted(seen_licenses.items()):
        if ident == "Apache-2.0":
            continue
        # A library licensed under Apache 2.0 as well needs no extra credit.
        only = [u for u in users if not any(r[0] == u and "Apache-2.0" in r[2] for r in rows)]
        if only and names[ident].lower() not in notice.lower():
            problems.append(f"NOTICE.md does not mention the {ident} licence used by {', '.join(only)}")

    deck_dir = ROOT / "app" / "src" / "main" / "assets" / "deck"
    if not (deck_dir / "LICENSE").exists():
        problems.append("app/src/main/assets/deck/LICENSE is missing")
    for deck in sorted(deck_dir.glob("*.json")):
        data = json.loads(deck.read_text())
        license_text = data.get("license") if isinstance(data, dict) else None
        if license_text is not None and not license_text.startswith("CC BY-SA 4.0"):
            problems.append(f"{deck.name}: licence is '{license_text}', expected CC BY-SA 4.0")

    width = max((len(r[0]) for r in rows), default=0)
    print(f"Release runtime libraries ({len(rows)}):")
    for key, version, idents in rows:
        print(f"  {key.ljust(width)}  {version:<14} {idents}")
    if problems:
        print("\nLicence check failed:")
        for p in problems:
            print(f"  - {p}")
            print(f"::error title=Licence check::{p}")
        sys.exit(1)
    print("\nAll shipped libraries and content are compatible with GPL v3.")


if __name__ == "__main__":
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    main(sys.argv[1])
