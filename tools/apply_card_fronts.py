#!/usr/bin/env python3
# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
#
# Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
# the GPL allows.

"""Marks the cards of tools/card_fronts.tsv with "frontExample": the front of their French to English
card shows the first example under the word. build_decks.py runs it once the topics are built, since that
writes their cards anew. --check only reports.
"""
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DECK_DIR = ROOT / "app/src/main/assets/deck"
LIST = Path(__file__).resolve().parent / "card_fronts.tsv"
DECKS = ("core", "frequency", "topics")


def read_list() -> dict[str, str]:
    rows = [line.split("\t") for line in LIST.read_text(encoding="utf-8").splitlines() if line.strip() and not line.startswith("#")]
    return {entry_id.strip(): word.strip() for entry_id, word in rows}


def apply(entry, listed: dict[str, str]) -> bool:
    """Marks the entry, or takes the mark off; whether that changed it."""
    wanted = entry["id"] in listed
    if wanted == entry.get("frontExample", False):
        return False
    if wanted:
        entry["frontExample"] = True
    else:
        del entry["frontExample"]
    return True


def problems(entries: dict[str, dict], listed: dict[str, str]) -> list[str]:
    found = []
    if list(listed) != sorted(listed):
        found.append("tools/card_fronts.tsv: keep the rows sorted by id")
    for entry_id, word in listed.items():
        entry = entries.get(entry_id)
        if entry is None:
            found.append(f"tools/card_fronts.tsv: {entry_id} is not in any deck")
        elif entry["term"] != word:
            found.append(f"tools/card_fronts.tsv: {entry_id} is « {entry['term']} », not « {word} »")
        elif not entry.get("examples"):
            found.append(f"tools/card_fronts.tsv: {entry_id} has no example to show")
    return found


def main() -> None:
    check = "--check" in sys.argv[1:]
    listed = read_list()
    entries, stale = {}, 0
    for name in DECKS:
        path = DECK_DIR / f"{name}.json"
        data = json.loads(path.read_text(encoding="utf-8"))
        changed = sum(apply(entry, listed) for entry in data["entries"])
        entries.update((entry["id"], entry) for entry in data["entries"])
        stale += changed
        if changed and not check:
            path.write_text(json.dumps(data, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
        print(f"{name}.json: {changed} entries {'to change' if check else 'changed'}")
    if found := problems(entries, listed):
        sys.exit("\n".join(found))
    if check and stale:
        sys.exit("Run python3 tools/build_decks.py")


if __name__ == "__main__":
    main()
