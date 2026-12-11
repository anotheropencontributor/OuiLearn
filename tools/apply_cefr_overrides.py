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

"""Applies curated CEFR level overrides from tools/cefr_overrides.tsv to frequency.json.

Raw subtitle frequency ranks put crime/profanity words in A1 and everyday essentials
(months, weekdays, tableware, shops, colours) in B2/C1. Overrides preserve every entry ID.
"""
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DECK = ROOT / "app/src/main/assets/deck/frequency.json"
OVERRIDES = Path(__file__).resolve().parent / "cefr_overrides.tsv"
VALID = {"A1", "A2", "B1", "B2", "C1", "C2"}


def main() -> None:
    overrides: dict[str, str] = {}
    for line in OVERRIDES.read_text(encoding="utf-8").splitlines():
        line = line.strip()
        if not line or line.startswith("#"):
            continue
        entry_id, level = line.split("\t")[:2]
        assert level in VALID, f"Invalid level {level!r} for {entry_id}"
        overrides[entry_id] = level

    data = json.loads(DECK.read_text(encoding="utf-8"))
    changed = 0
    for entry in data["entries"]:
        target = overrides.get(entry["id"])
        if target and entry["level"] != target:
            entry["level"] = target
            changed += 1

    DECK.write_text(json.dumps(data, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
    print(f"Applied {changed} CEFR level overrides to {DECK}")


if __name__ == "__main__":
    main()
