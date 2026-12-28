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
card takes besides the meanings it shows. build_decks.py runs it once the meanings are final. The
sentence cards get theirs from build_sentences.py, which writes that deck anew. --check only reports.
"""
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DECK_DIR = ROOT / "app/src/main/assets/deck"
LIST = Path(__file__).resolve().parent / "accepted_answers.tsv"
DECKS = ("core", "frequency", "topics")
# How the ids of the sentence cards start.
SENTENCES = ("ls-", "mk-")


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
            # In a phrase both are part of the answer: "a while ago", "come rain or shine".
            phrase = entry["type"] != "word"
            if "/" in answer or (" or " in answer and not phrase and not answer.endswith(" or so")):
                found.append(f"tools/accepted_answers.tsv: {entry_id} « {answer} » is two answers; give each its own row")
            if not phrase and answer.lower().startswith(("a ", "an ", "the ")):
                found.append(f"tools/accepted_answers.tsv: {entry_id} « {answer} » starts with an article")
            # « Il s'avère que » is "it turns out", with no infinitive in English.
            if entry.get("pos") == "verbe" and not answer.startswith(("to ", "it ")):
                found.append(f"tools/accepted_answers.tsv: {entry_id} « {answer} » is a verb's answer without \"to\"")
    return found


def main() -> None:
    check = "--check" in sys.argv[1:]
    listed = {entry_id: answers for entry_id, answers in read_list().items() if not entry_id.startswith(SENTENCES)}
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
        raise SystemExit(f"Accepted answers not applied ({', '.join(stale[:5])}…): run tools/build_decks.py")


if __name__ == "__main__":
    main()
