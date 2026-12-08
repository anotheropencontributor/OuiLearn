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

"""Turn compiler and Gradle errors from a build log into GitHub annotations."""
import re
import sys

try:
    log = open(sys.argv[1], encoding="utf-8", errors="replace").read().splitlines()
except FileNotFoundError:
    sys.exit(0)

picked = []
inside = False
for line in log:
    if line.startswith("* What went wrong"):
        inside = True
    elif line.startswith("* Try") or line.startswith("* Exception is"):
        inside = False
    if inside or re.match(r"^(e: |w: .*deprecated|.*error:|.*FAILED$)", line):
        if not line.startswith("w: "):
            picked.append(line)

seen = set()
lines = [l for l in picked if not (l in seen or seen.add(l))]
text = "\n".join(lines) or "\n".join(log[-60:])

chunks = [text[i:i + 3500] for i in range(0, len(text), 3500)][:10]
for n, chunk in enumerate(chunks, 1):
    body = chunk.replace("%", "%25").replace("\r", "%0D").replace("\n", "%0A")
    print(f"::error title=Build errors {n}/{len(chunks)}::{body}")
