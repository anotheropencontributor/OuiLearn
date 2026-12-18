# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
#
# Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
# the GPL allows.

"""Turn compiler and Gradle errors from a build log into GitHub annotations."""
import re
import sys

try:
    log = open(sys.argv[1], encoding="utf-8", errors="replace").read().splitlines()
except FileNotFoundError:
    sys.exit(0)
# The iOS UI tests print each screen into the log as base64, which says nothing about an error.
log = [line for line in log if not line.startswith("LAYOUTIMG ")]

picked = []
inside = False
for line in log:
    if line.startswith("* What went wrong"):
        inside = True
    elif line.startswith("* Try") or line.startswith("* Exception is"):
        inside = False
    # xcodebuild puts a test runner that died under "Testing failed:", with no "error:" line.
    if inside or re.match(r"^(e: |w: .*deprecated|.*error:|.*FAILED$|.*encountered an error)", line):
        if not line.startswith("w: "):
            picked.append(line)

seen = set()
lines = [l for l in picked if not (l in seen or seen.add(l))]
text = "\n".join(lines) or "\n".join(log[-60:])

chunks = [text[i:i + 3500] for i in range(0, len(text), 3500)][:10]
for n, chunk in enumerate(chunks, 1):
    body = chunk.replace("%", "%25").replace("\r", "%0D").replace("\n", "%0A")
    print(f"::error title=Build errors {n}/{len(chunks)}::{body}")
