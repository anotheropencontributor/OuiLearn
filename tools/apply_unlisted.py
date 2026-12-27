#!/usr/bin/env python3
# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
#
# Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
# the GPL allows.

"""Marks the entries listed in tools/unlisted.tsv as unlisted in the bundled decks, and clears the
mark from any other entry.

An unlisted entry is never picked for new cards, level progress, topics or Le or la, and Browse
shows it only to someone searching for it. A row with "rare" in its third column is a word that is only
too rare to be studied unasked: a synonym on another card opens it, which no other unlisted entry
allows. Its id and the learner's history are unchanged.
build_decks.py runs it.
"""
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DECK_DIR = ROOT / "app/src/main/assets/deck"
LIST = Path(__file__).resolve().parent / "unlisted.tsv"
DECKS = ("core", "frequency", "topics")


def rows() -> dict[str, bool]:
    """The ID of each unlisted entry, and whether it is only a rare word."""
    found = {}
    for line in LIST.read_text(encoding="utf-8").splitlines():
        cells = [cell.strip() for cell in line.split("\t")]
        if cells[0] and not cells[0].startswith("#"):
            found[cells[0]] = "rare" in cells[2:]
    return found


def read_list() -> set[str]:
    return set(rows())


def main() -> None:
    wanted = rows()
    found = set()
    for name in DECKS:
        path = DECK_DIR / f"{name}.json"
        data = json.loads(path.read_text(encoding="utf-8"))
        changed = 0
        for entry in data["entries"]:
            marks = {"unlisted": entry["id"] in wanted, "rare": wanted.get(entry["id"], False)}
            found.update({entry["id"]} & wanted.keys())
            if any(entry.get(field, False) != mark for field, mark in marks.items()):
                changed += 1
                for field, mark in marks.items():
                    entry.pop(field, None)
                    if mark:
                        entry[field] = True
        if changed:
            path.write_text(json.dumps(data, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
        print(f"{name}.json: {changed} entries changed")
    missing = wanted.keys() - found
    if missing:
        raise SystemExit(f"Not in any deck: {', '.join(sorted(missing))}")


if __name__ == "__main__":
    main()
