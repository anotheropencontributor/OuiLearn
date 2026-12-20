# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
#
# Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
# the GPL allows.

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
