#!/usr/bin/env python3
# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
#
# Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
# the GPL allows.

"""Add the idioms and set phrases in tools/idioms/data.py to app/src/main/assets/deck/core.json.

Entries are matched by id: a row already in core.json is replaced, and a new one is added after the
hand-written cards. No card is removed, since the word list only grows. apply_families.py tags the
cards with their families afterwards. build_decks.py runs both. On its own this raises the deck
version in core.json and index.json whenever the entries change.
"""
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DECK_DIR = ROOT / "app/src/main/assets/deck"
sys.path.insert(0, str(Path(__file__).resolve().parent / "idioms"))
from data import FAMILIES  # noqa: E402

KEYS = ("id", "type", "pos", "level", "rank", "term", "en", "register", "examples", "synonyms", "antonyms", "variants", "notes", "region", "uses")

APPLIED = ("place", "tags", "unlisted", "rare", "feminine", "explicit", "explicitWarning", "explicitAnswers", "accept", "frontExample")


def entry(row):
    ident, kind, level, term, meanings, fr, en, extras = row
    if unknown := extras.keys() - set(KEYS):
        sys.exit(f"{ident}: unknown key {', '.join(sorted(unknown))}")
    example = {"fr": fr, "en": en}
    if "region" in extras:
        example["region"] = extras["region"]
    out = {"id": ident, "type": kind, "level": level, "term": term,
           "en": [m.strip() for m in meanings.split(";") if m.strip()],
           "examples": [example], **extras}
    return {k: out[k] for k in KEYS if k in out}


def main():
    path = DECK_DIR / "core.json"
    deck = json.loads(path.read_text(encoding="utf-8"))
    new = [entry(row) for rows in FAMILIES.values() for row in rows]
    taken = {e["id"] for name in ("frequency.json", "topics.json") for e in json.loads((DECK_DIR / name).read_text(encoding="utf-8"))["entries"]}
    clash = sorted(e["id"] for e in new if e["id"] in taken)
    if clash:
        sys.exit(f"ids already used by another deck: {', '.join(clash)}")
    by_id = {e["id"]: e for e in new}
    # What the apply_*.py scripts put on a card stays on it.
    for old in deck["entries"]:
        if old["id"] in by_id:
            by_id[old["id"]].update({key: old[key] for key in APPLIED if key in old})
    entries = [by_id.pop(e["id"], e) for e in deck["entries"]] + list(by_id.values())
    if entries == deck["entries"]:
        print("core.json already up to date")
        return
    deck["entries"] = entries
    deck["version"] += 1
    path.write_text(json.dumps(deck, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
    index_path = DECK_DIR / "index.json"
    index = json.loads(index_path.read_text(encoding="utf-8"))
    for item in index.get("decks", []):
        if item.get("id") == deck["id"]:
            item["version"] = deck["version"]
    index_path.write_text(json.dumps(index, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
    print(f"core.json: {len(entries)} entries, version {deck['version']}")


if __name__ == "__main__":
    main()
