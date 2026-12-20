# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
#
# Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
# the GPL allows.

"""Print the id of a simulator on the newest iOS the runner has: an iPhone, or with `iPad` an iPad."""
import json
import subprocess
import sys

kind = sys.argv[1] if len(sys.argv) > 1 else "iPhone"
listed = subprocess.run(
    ["xcrun", "simctl", "list", "devices", "available", "-j"], check=True, capture_output=True, text=True
).stdout
runtimes = json.loads(listed)["devices"]
ios = sorted(
    (name for name in runtimes if ".iOS-" in name),
    key=lambda name: [int(part) for part in name.rsplit(".iOS-", 1)[1].split("-")],
)
print(next(device["udid"] for name in reversed(ios) for device in runtimes[name] if device["name"].startswith(kind)))
