#!/usr/bin/env python3
# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
#
# Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
# the GPL allows.

"""Tags every expression of the bundled decks with its families from tools/idioms/families.tsv.

Browse and the phrase trainers list cards by family, so every card of a type in FAMILIES needs at
least one. The script stops on such a card without a row, on an unknown family, and on a row whose card is gone or
was renamed. Its FAMILIES are the tags of PhraseFamily in core, in the same order (BundledDeckTest).
build_decks.py runs it.
"""
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DECK_DIR = ROOT / "app/src/main/assets/deck"
TABLE = Path(__file__).resolve().parent / "idioms/families.tsv"
DECKS = ("core", "frequency", "topics")

FAMILIES = {"expression": (
    # What an expression mentions.
    "animal idioms", "body idioms", "food idioms", "weather and colour idioms", "clothes idioms",
    "object idioms", "number idioms", "coup de",
    # What it is about.
    "greetings", "reactions", "feelings", "love and quarrels", "looks and character", "talking and lies",
    "effort and trouble", "health and sleep", "time phrases", "adverb phrases", "work and money", "daily life",
    "news and society",
    # The rest.
    "proverbs", "formal phrases", "everyday idioms",
)}
EVERY_FAMILY = [name for names in FAMILIES.values() for name in names]


def read_table():
    """The term and the families of each card, by id, and what is wrong with the table."""
    rows, problems = {}, []
    for number, line in enumerate(TABLE.read_text(encoding="utf-8").splitlines(), 1):
        if not line.strip() or line.startswith("#"):
            continue
        parts = line.split("\t")
        if len(parts) != 3:
            problems.append(f"line {number}: needs an id, a term, and families, with tabs between them")
            continue
        ident, term, names = parts
        families = names.split(", ")
        if ident in rows:
            problems.append(f"{ident}: two rows")
        problems += [f"{ident}: unknown family '{name}'" for name in families if name not in EVERY_FAMILY]
        if len(set(families)) != len(families):
            problems.append(f"{ident}: a family twice")
        rows[ident] = (term, families)
    return rows, problems


def main():
    rows, problems = read_table()
    seen, files = set(), []
    for name in DECKS:
        path = DECK_DIR / f"{name}.json"
        data = json.loads(path.read_text(encoding="utf-8"))
        changed = 0
        for entry in data["entries"]:
            term, families = rows.get(entry["id"], (None, []))
            if term is None:
                if entry["type"] in FAMILIES:
                    problems.append(f"{entry['id']}: « {entry['term']} » has no family")
            elif entry["type"] == "word":
                problems.append(f"{entry['id']}: a word has no family")
            elif term != entry["term"]:
                problems.append(f"{entry['id']}: the card is « {entry['term']} », not « {term} »")
            seen.add(entry["id"])
            old = entry.get("tags", [])
            tags = [tag for tag in old if tag not in EVERY_FAMILY] + sorted(families, key=lambda f: EVERY_FAMILY.index(f) if f in EVERY_FAMILY else 0)
            if tags != old:
                if tags:
                    entry["tags"] = tags
                else:
                    del entry["tags"]
                changed += 1
        files.append((path, data, changed))
    problems += [f"{ident}: not in any deck" for ident in rows if ident not in seen]
    if problems:
        sys.exit("idioms/families.tsv: " + "\n".join(problems))
    for path, data, changed in files:
        if changed:
            path.write_text(json.dumps(data, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
        print(f"{path.name}: {changed} entries changed")


if __name__ == "__main__":
    main()
