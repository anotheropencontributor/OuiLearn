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

"""Prints the layout check's reports, and its small screenshots as base64 chunks, into the CI log."""
import base64
import sys
from pathlib import Path

root = Path(sys.argv[1])
if not root.exists():
    sys.exit(0)
for report in sorted(root.glob("*/report.txt")):
    print(report.read_text())
CHUNK = 60000
for image in sorted(root.glob("*/small/*.jpg")):
    data = base64.b64encode(image.read_bytes()).decode()
    parts = [data[i:i + CHUNK] for i in range(0, len(data), CHUNK)]
    name = f"{image.parent.parent.name}/{image.name}"
    for i, part in enumerate(parts):
        print(f"LAYOUTIMG {name} {i} {len(parts)} {part}")
