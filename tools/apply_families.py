#!/usr/bin/env python3
# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
#
# Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
# the GPL allows.

"""Tags every expression and construction of the bundled decks with its families, from the TABLES in tools/idioms.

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
TABLES = {"expression": "families.tsv", "construction": "construction_groups.tsv"}
DECKS = ("core", "frequency", "topics")

FAMILIES = {"expression": (
    # What an expression mentions.
    "animal idioms", "body idioms", "food idioms", "weather and colour idioms", "clothes idioms",
    "object idioms", "number idioms", "coup de",
    # What it is about.
    "greetings", "reactions", "feelings", "love and quarrels", "looks and character", "talking and lies",
    "effort and trouble", "health and sleep", "time phrases", "work and money", "daily life", "news and society",
    # The rest.
    "adverb phrases", "proverbs", "formal phrases", "everyday idioms",
), "construction": (
    # What a construction does.
    "must and should", "can and may", "wanting and feeling", "trying and habits", "making things happen", "time and stages",
    "if and although", "cause and result", "comparing", "no and only", "opinion and doubt", "stress and questions", "everyday basics",
)}
EVERY_FAMILY = [name for names in FAMILIES.values() for name in names]


def read_table(kind):
    """The term and the families of each card of the type [kind], by id, and what is wrong with its table."""
    rows, problems = {}, []
    path = Path(__file__).resolve().parent / "idioms" / TABLES[kind]
    for number, line in enumerate(path.read_text(encoding="utf-8").splitlines(), 1):
        if not line.strip() or line.startswith("#"):
            continue
        parts = line.split("\t")
        if len(parts) != 3:
            problems.append(f"{TABLES[kind]}, line {number}: needs an id, a term, and families, with tabs between them")
            continue
        ident, term, names = parts
        families = names.split(", ")
        if ident in rows:
            problems.append(f"{ident}: two rows")
        problems += [f"{ident}: unknown family '{name}'" for name in families if name not in FAMILIES[kind]]
        if len(set(families)) != len(families):
            problems.append(f"{ident}: a family twice")
        rows[ident] = (term, families)
    return rows, problems


def main():
    rows, problems = {}, []
    for kind in FAMILIES:
        found, wrong = read_table(kind)
        problems += wrong + [f"{ident}: in two tables" for ident in found if ident in rows]
        rows |= found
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
        sys.exit("tools/idioms: " + "\n".join(problems))
    for path, data, changed in files:
        if changed:
            path.write_text(json.dumps(data, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
        print(f"{path.name}: {changed} entries changed")


if __name__ == "__main__":
    main()
