#!/usr/bin/env python3
# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
#
# Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
# the GPL allows.

"""Records new content IDs in tools/known_ids.txt and lists IDs that left without a decision.

Progress (cards, reviews, notes and the pages they are linked to, lesson scores, focused topics,
chosen decks, finished readings) points at content by ID, so an ID must never change meaning once it has been in the content. Run this after changing
the decks, lessons, topics or readings:

    python3 tools/update_ids.py

It adds every ID it finds to tools/known_ids.txt (lines are never removed), then lists any known
ID that is no longer in the content and isn't in app/src/main/assets/deck/ids.json yet. For each,
add it to ids.json under its kind, either in "renamed" (old ID to the ID that replaces it, so
learners keep their progress) or in "retired" (nothing replaces it). docs/DATA.md has the rules.
IdRegistryTest in core runs the same checks in CI.
"""
import json
import sys
from pathlib import Path

from license_headers import content_notice

ROOT = Path(__file__).resolve().parent.parent
DECKS = ROOT / "app/src/main/assets/deck"
KNOWN = ROOT / "tools/known_ids.txt"
KINDS = {"deck": "decks", "entry": "entries", "lesson": "lessons", "point": "points", "topic": "topics", "reading": "readings", "situation": "situations", "mistake": "mistakes"}
HEADER = """\
# Every ID that has been in OuiLearn's content, as "<kind> <id>", sorted. Learners' progress
# points at these, so none may ever mean something else. Lines are only ever added, by
# tools/update_ids.py. An ID that leaves the content goes in app/src/main/assets/deck/ids.json,
# renamed or retired; see docs/DATA.md.
"""


def load(path: Path):
    return json.loads(path.read_text(encoding="utf-8"))


def current_ids() -> set[tuple[str, str]]:
    found = set()
    for deck_file in load(DECKS / "index.json")["decks"]:
        found.add(("deck", deck_file["id"]))
        deck = load(DECKS / deck_file["file"])
        found.update(("entry", e["id"]) for e in deck.get("entries", []))
        found.update(("topic", t["id"]) for t in deck.get("topics", []))
    found.update(("lesson", lesson["id"]) for lesson in load(DECKS / "lessons.json")["lessons"])
    found.update(("point", point["id"]) for point in load(DECKS / "points.json")["points"])
    found.update(("reading", text["id"]) for text in load(DECKS / "reading.json")["texts"])
    found.update(("situation", situation["id"]) for situation in load(DECKS / "situations.json")["situations"])
    found.update(("mistake", mistake["id"]) for mistake in load(DECKS / "mistakes.json")["mistakes"])
    return found


def known_ids() -> set[tuple[str, str]]:
    if not KNOWN.exists():
        return set()
    lines = KNOWN.read_text(encoding="utf-8").splitlines()
    return {tuple(line.split(" ", 1)) for line in lines if line.strip() and not line.startswith("#")}


def main() -> int:
    current = current_ids()
    known = known_ids()
    added = current - known
    if added or not KNOWN.exists():
        lines = sorted(f"{kind} {id_}" for kind, id_ in known | current)
        KNOWN.write_text(content_notice("tools/known_ids.txt") + HEADER + "\n".join(lines) + "\n", encoding="utf-8")
        print(f"Added {len(added)} new IDs to {KNOWN.relative_to(ROOT)}.")
    changes = load(DECKS / "ids.json")
    undecided = []
    for kind, id_ in sorted(known - current):
        table = changes.get(KINDS[kind], {})
        if id_ not in table.get("renamed", {}) and id_ not in table.get("retired", []):
            undecided.append(f"{kind} {id_}")
    if undecided:
        print("These IDs left the content. Add each to ids.json, renamed or retired:")
        print("\n".join(f"  {line}" for line in undecided))
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
