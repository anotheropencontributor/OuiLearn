#!/usr/bin/env python3
# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
#
# Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
# the GPL allows.

"""Puts the meanings in tools/explicit_meanings.tsv on their cards as "explicit", which the app shows
only with **Show explicit meanings** on, and takes them out of "en" where a build from Wiktionary puts
them. build_decks.py runs it once the meanings are final. --check only reports.
"""
import json
import sys
from collections import defaultdict
from pathlib import Path
from typing import NamedTuple

import apply_accepted_answers

ROOT = Path(__file__).resolve().parent.parent
DECK_DIR = ROOT / "app/src/main/assets/deck"
LIST = Path(__file__).resolve().parent / "explicit_meanings.tsv"
DECKS = ("core", "frequency", "topics")
KEYS = ("explicit", "explicitWarning", "explicitAnswers")


class Row(NamedTuple):
    meaning: str
    marks: list[str]
    slang: list[str]


def read_list() -> dict[str, list[Row]]:
    rows = defaultdict(list)
    for line in LIST.read_text(encoding="utf-8").splitlines():
        if not line.strip() or line.startswith("#"):
            continue
        entry_id, meaning, marks, slang = ([cell.strip() for cell in line.split("\t")] + ["", ""])[:4]
        rows[entry_id].append(Row(meaning, marks.split(), [answer.strip() for answer in slang.split(";") if answer.strip()]))
    return dict(rows)


def values(rows: list[Row]) -> dict:
    """What the rows of a card put on it. A meaning that belongs to a set phrase is no answer for the word."""
    answers = [a for row in rows if "phrase" not in row.marks for a in (row.meaning, *row.slang)]
    found = {
        "explicit": [row.meaning for row in rows],
        "explicitWarning": any("warn" in row.marks for row in rows),
        "explicitAnswers": answers,
    }
    return {key: value for key, value in found.items() if value}


def apply(entry, rows: list[Row]) -> bool:
    """Sets the entry's explicit meanings and leaves the others in "en"; whether that changed it."""
    wanted = values(rows)
    kept = [m for m in entry.get("en", []) if m not in wanted.get("explicit", [])]
    if kept == entry.get("en", []) and wanted == {key: entry[key] for key in KEYS if key in entry}:
        return False
    entry["en"] = kept
    for key in KEYS:
        entry.pop(key, None)
    entry.update(wanted)
    return True


def problems(entries: dict[str, dict], listed: dict[str, list[Row]]) -> list[str]:
    found = []

    def wrong(message: str) -> None:
        found.append(f"tools/explicit_meanings.tsv: {message}")

    accepted = apply_accepted_answers.read_list()
    if list(listed) != sorted(listed):
        wrong("keep the rows sorted by id")
    for entry_id, rows in listed.items():
        entry = entries.get(entry_id)
        meanings = [row.meaning for row in rows]
        slang = [answer for row in rows for answer in row.slang]
        if entry is None:
            wrong(f"{entry_id} is not in any deck")
            continue
        if not [m for m in entry.get("en", []) if m not in meanings]:
            wrong(f"{entry_id} has no other meaning, so it belongs in tools/unlisted.tsv")
        if len(set(meanings)) != len(meanings) or len(set(slang)) != len(slang):
            wrong(f"{entry_id} lists a meaning or an answer twice")
        for number, row in enumerate(rows):
            if set(row.marks) - {"warn", "phrase"}:
                wrong(f"{entry_id} has something other than « warn » and « phrase » in the third column")
            if number and "warn" in row.marks:
                wrong(f"{entry_id} has « warn » on another row than its first")
            if row.slang and "phrase" in row.marks:
                wrong(f"{entry_id} gives answers for a meaning that belongs to a phrase")
        for answer in slang:
            if answer in accepted.get(entry_id, []):
                wrong(f"{entry_id} has « {answer} » in tools/accepted_answers.tsv too")
            if entry.get("pos") == "verbe" and not answer.startswith("to "):
                wrong(f"{entry_id} « {answer} » is a verb's answer without \"to\"")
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
        raise SystemExit(f"Explicit meanings not applied ({', '.join(stale[:5])}…): run tools/build_decks.py")


if __name__ == "__main__":
    main()
