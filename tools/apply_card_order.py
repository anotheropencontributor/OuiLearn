#!/usr/bin/env python3
# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
#
# Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
# the GPL allows.

"""Gives every card its place in the recommended order of new cards.

tools/card_order/ has two lists for each level: LEVEL-words.txt for the cards of frequency.json and
topics.json, and LEVEL-phrases.txt for those of core.json. A list has one card id a line, in the
order the cards come, and a card's `place` is its number in that list. The app draws from both
lists in turn (docs/STUDYING.md), so each has places of its own.

A new card needs a line where it should come, and one that changes level moves to the other level's
list. The script stops when a card has no line, has two, or is in the list of another level.
"""
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DECK_DIR = ROOT / "app/src/main/assets/deck"
ORDER = Path(__file__).resolve().parent / "card_order"
LEVELS = ("A1", "A2", "B1", "B2", "C1", "C2")
LISTS = {"words": ("frequency.json", "topics.json"), "phrases": ("core.json",)}


def placed(entry, place):
    """[entry] with its place written after its level, or without one."""
    out = {}
    for key, value in entry.items():
        if key != "place":
            out[key] = value
        if key == "level" and place is not None:
            out["place"] = place
    return out


def main():
    problems = []
    for kind, files in LISTS.items():
        decks = {name: json.loads((DECK_DIR / name).read_text(encoding="utf-8")) for name in files}
        level_of = {e["id"]: e["level"] for deck in decks.values() for e in deck["entries"] if not e.get("unlisted") and e["type"] != "sentence"}
        places = {}
        for level in LEVELS:
            name = f"{level}-{kind}.txt"
            lines = (ORDER / name).read_text(encoding="utf-8").splitlines()
            for place, ident in enumerate((line for line in lines if line and not line.startswith("#")), 1):
                if ident in places:
                    problems.append(f"{name}: {ident} has a line already")
                elif ident not in level_of:
                    problems.append(f"{name}: {ident} is not a listed card of {' or '.join(files)}")
                elif level_of[ident] != level:
                    problems.append(f"{name}: {ident} is at {level_of[ident]}")
                places[ident] = place
        problems += [f"{level}-{kind}.txt: no line for {ident}" for ident, level in level_of.items() if ident not in places]
        for name, deck in decks.items():
            deck["entries"] = [placed(e, places.get(e["id"])) for e in deck["entries"]]
        if not problems:
            for name, deck in decks.items():
                (DECK_DIR / name).write_text(json.dumps(deck, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
    if problems:
        sys.exit("\n".join(problems))
    print(f"{len(LEVELS) * len(LISTS)} lists of tools/card_order/ applied")


if __name__ == "__main__":
    main()
