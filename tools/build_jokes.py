#!/usr/bin/env python3
# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
#
# Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
# the GPL allows.

"""Builds app/src/main/assets/deck/jokes.json from tools/reading/jokes.py.

    python3 tools/build_jokes.py VERSION
"""
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools" / "reading"))
from jokes import JOKES, TWISTERS  # noqa: E402

TARGET = ROOT / "app/src/main/assets/deck/jokes.json"
LEVELS = ["A1", "A2", "B1", "B2"]


def main(version):
    jokes = [
        {"id": id, "level": level, "ask": ask, "ask_en": ask_en, "answer": answer, "answer_en": answer_en, "why": why}
        for id, level, ask, ask_en, answer, answer_en, why in JOKES
    ]
    twisters = [{"id": id, "kind": "twister", "level": level, "ask": ask, "ask_en": ask_en} for id, level, ask, ask_en in TWISTERS]
    # A tongue twister comes after every few jokes, so that a week has one.
    every = len(jokes) // len(twisters)
    mixed = []
    for i, twister in enumerate(twisters):
        mixed += jokes[i * every:(i + 1) * every] + [twister]
    mixed += jokes[len(twisters) * every:]
    problems = []
    if len({j["id"] for j in mixed}) != len(mixed):
        problems.append("two jokes have one id")
    for joke in mixed:
        if joke["level"] not in LEVELS or not all(joke.values()) or not re.fullmatch(r"[a-z0-9-]+", joke["id"]):
            problems.append(f"{joke['id']}: a bad level or id, or an empty field")
    if problems:
        sys.exit("\n".join(problems))
    TARGET.write_text(json.dumps({"version": version, "jokes": mixed}, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
    print(f"{len(mixed)} jokes -> {TARGET}", file=sys.stderr)


if __name__ == "__main__":
    main(int(sys.argv[1]) if len(sys.argv) > 1 else 1)
