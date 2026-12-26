#!/usr/bin/env python3
# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
#
# Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
# the GPL allows.

"""Adds the situations listed in tools/situation_cards.tsv to the « uses » of the cards of the core,
topics, and frequency decks. A situation a card's own row names stays. build_decks.py runs it after the scripts that
write those rows.
"""
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DECK_DIR = ROOT / "app/src/main/assets/deck"
LIST = Path(__file__).resolve().parent / "situation_cards.tsv"
DECKS = ("core", "topics", "frequency")


def read_list() -> dict[str, list[str]]:
    """The situations to add, by card."""
    known = {s["id"] for s in json.loads((DECK_DIR / "situations.json").read_text(encoding="utf-8"))["situations"]}
    wanted = {}
    for line in LIST.read_text(encoding="utf-8").splitlines():
        if not line or line.startswith("#"):
            continue
        situation, entry_id = line.split("\t")[:2]
        if situation not in known:
            raise SystemExit(f"situation_cards.tsv: no situation {situation}")
        wanted.setdefault(entry_id, []).append(situation)
    return wanted


def main() -> None:
    wanted = read_list()
    found = set()
    for name in DECKS:
        path = DECK_DIR / f"{name}.json"
        data = json.loads(path.read_text(encoding="utf-8"))
        changed = 0
        for entry in data["entries"]:
            uses = entry.get("uses", [])
            more = [s for s in wanted.get(entry["id"], []) if s not in uses]
            if entry["id"] in wanted:
                found.add(entry["id"])
            if more:
                entry["uses"] = uses + more
                changed += 1
        if changed:
            path.write_text(json.dumps(data, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
        print(f"{name}.json: {changed} entries changed")
    missing = wanted.keys() - found
    if missing:
        raise SystemExit(f"In no deck: {', '.join(sorted(missing))}")


if __name__ == "__main__":
    main()
