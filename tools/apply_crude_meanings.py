#!/usr/bin/env python3
# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
#
# Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
# the GPL allows.

"""Marks the meanings in tools/crude_meanings.tsv on their cards as "crude", which the sheet a tap
opens leaves out (the card itself still shows them). Run it after every deck build, once the meanings
are final (after apply_frequency_fixes.py), then bump the version of every deck it changes. --check
only reports.
"""
import json
import sys
from collections import defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DECK_DIR = ROOT / "app/src/main/assets/deck"
LIST = Path(__file__).resolve().parent / "crude_meanings.tsv"
DECKS = ("core", "frequency", "topics")


def read_list() -> dict[str, list[str]]:
    rows = defaultdict(list)
    for line in LIST.read_text(encoding="utf-8").splitlines():
        if not line.strip() or line.startswith("#"):
            continue
        entry_id, meaning = line.split("\t")
        rows[entry_id.strip()].append(meaning.strip())
    return dict(rows)


def apply(entry, crude: list[str]) -> bool:
    """Sets the entry's crude meanings, in the card's order; whether that changed it."""
    marked = [m for m in entry.get("en", []) if m in crude]
    if marked == entry.get("crude", []):
        return False
    if marked:
        entry["crude"] = marked
    else:
        entry.pop("crude", None)
    return True


def problems(entries: dict[str, dict], listed: dict[str, list[str]]) -> list[str]:
    found = []
    for entry_id, meanings in listed.items():
        entry = entries.get(entry_id)
        if entry is None:
            found.append(f"tools/crude_meanings.tsv: {entry_id} is not in any deck")
            continue
        for meaning in meanings:
            if meaning not in entry.get("en", []):
                found.append(f"tools/crude_meanings.tsv: {entry_id} has no meaning « {meaning} »")
    return found


def main() -> None:
    check = "--check" in sys.argv[1:]
    listed = read_list()
    entries, stale = {}, []
    for name in DECKS:
        path = DECK_DIR / f"{name}.json"
        data = json.loads(path.read_text(encoding="utf-8"))
        changed = 0
        for entry in data["entries"]:
            entries[entry["id"]] = entry
            if apply(entry, listed.get(entry["id"], [])):
                changed += 1
                stale.append(entry["id"])
        if changed and not check:
            path.write_text(json.dumps(data, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
        print(f"{name}.json: {changed} entries {'to change' if check else 'changed'}")
    found = problems(entries, listed)
    if found:
        raise SystemExit("\n".join(found))
    if check and stale:
        raise SystemExit(f"Crude meanings not applied ({', '.join(stale[:5])}…): run tools/apply_crude_meanings.py")


if __name__ == "__main__":
    main()
