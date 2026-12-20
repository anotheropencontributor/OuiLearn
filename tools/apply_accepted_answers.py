#!/usr/bin/env python3
# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
#
# Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
# the GPL allows.

"""Sets the answers in tools/accepted_answers.tsv on their cards as "accept": English answers a typed
card takes besides the meanings it shows. Run it after every deck build, once the meanings are final
(after apply_frequency_fixes.py), then bump the version of every deck it changes. --check only
reports.
"""
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DECK_DIR = ROOT / "app/src/main/assets/deck"
LIST = Path(__file__).resolve().parent / "accepted_answers.tsv"
DECKS = ("core", "frequency", "topics")


def read_list() -> dict[str, list[str]]:
    rows: dict[str, list[str]] = {}
    for line in LIST.read_text(encoding="utf-8").splitlines():
        if not line.strip() or line.startswith("#"):
            continue
        entry_id, answer = line.split("\t")
        rows.setdefault(entry_id.strip(), []).append(answer.strip())
    return rows


def apply(entry, answers: list[str]) -> bool:
    """Sets the entry's extra answers, in the table's order; whether that changed it."""
    if answers == entry.get("accept", []):
        return False
    if answers:
        entry["accept"] = answers
    else:
        entry.pop("accept", None)
    return True


def problems(entries: dict[str, dict], listed: dict[str, list[str]]) -> list[str]:
    found = []
    if list(listed) != sorted(listed):
        found.append("tools/accepted_answers.tsv: keep the rows sorted by id")
    for entry_id, answers in listed.items():
        entry = entries.get(entry_id)
        if entry is None:
            found.append(f"tools/accepted_answers.tsv: {entry_id} is not in any deck")
            continue
        shown = {meaning.lower() for meaning in entry.get("en", [])}
        for answer in answers:
            if answer.lower() in shown:
                found.append(f"tools/accepted_answers.tsv: {entry_id} already shows « {answer} »")
            if answers.count(answer) > 1:
                found.append(f"tools/accepted_answers.tsv: {entry_id} has « {answer} » twice")
            if "/" in answer or " or " in answer:
                found.append(f"tools/accepted_answers.tsv: {entry_id} « {answer} » is two answers; give each its own row")
            if answer.lower().startswith(("a ", "an ", "the ")):
                found.append(f"tools/accepted_answers.tsv: {entry_id} « {answer} » starts with an article")
            if entry.get("pos") == "verbe" and not answer.startswith("to "):
                found.append(f"tools/accepted_answers.tsv: {entry_id} « {answer} » is a verb's answer without \"to\"")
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
        raise SystemExit(f"Accepted answers not applied ({', '.join(stale[:5])}…): run tools/apply_accepted_answers.py")


if __name__ == "__main__":
    main()
