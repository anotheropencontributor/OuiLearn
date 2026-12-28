#!/usr/bin/env python3
# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
#
# Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
# the GPL allows.

"""Writes each card's feminine into the bundled decks, so a card shows « ami/amie » or « vieux/vieille »,
a search for the feminine finds it and a typed answer may give either form.

Nouns get theirs from tools/feminine.tsv, checked by hand, and the gender mf: Lexique files the
feminine of a person noun under the masculine, so the deck has one card for both. Adjectives get the
singular forms forms.json files under them other than the word itself (petite, belle, vieille), or the
one tools/feminine.tsv gives where forms.json has none. A card for a language that has the adjective
as a meaning (anglais) gets the adjective's in the same way, and stays masculine. A synonym that is the card's own feminine is
dropped, since the card shows it already. build_decks.py runs it after the
frequency and topics decks are built. --check only reports.
"""
import json
import sys
from collections import defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DECK_DIR = ROOT / "app/src/main/assets/deck"
LIST = Path(__file__).resolve().parent / "feminine.tsv"
DECKS = ("core", "frequency", "topics")
# Masculine before a vowel (« un bel homme »), filed under the adjective so a tap opens it.
BEFORE_VOWEL = {"bel", "nouvel", "vieil", "fol", "mol"}


def read_list() -> dict[str, list[str]]:
    rows = {}
    for line in LIST.read_text(encoding="utf-8").splitlines():
        if not line.strip() or line.startswith("#"):
            continue
        entry_id, feminine = line.split("\t")[:2]
        rows[entry_id.strip()] = [f.strip() for f in feminine.split(",") if f.strip()]
    return rows


def adjective_forms() -> dict[str, list[str]]:
    forms = json.loads((DECK_DIR / "forms.json").read_text(encoding="utf-8"))["forms"]
    by_id = defaultdict(list)
    for form, ids in forms.items():
        for entry_id in ids:
            by_id[entry_id].append(form)
    return by_id


def is_language(entry) -> bool:
    """Whether the card is a language, and the adjective of its people as well: « l'anglais », « une amie anglaise »."""
    return entry.get("pos") == "nom" and any("(language)" in m for m in entry["en"]) and any("(as an adjective)" in m for m in entry["en"])


def feminine_of(entry, listed, forms) -> tuple[list[str], bool]:
    """The entry's feminine forms, and whether it is a noun that takes either gender."""
    if entry["id"] in listed:
        return listed[entry["id"]], entry.get("pos") == "nom"
    term = entry["term"]
    if not (entry.get("pos") == "adjectif" or is_language(entry)) or entry.get("unlisted") or " " in term:
        return [], False
    found = [f for f in forms.get(entry["id"], [])
             if f != term and f not in BEFORE_VOWEL and not f.endswith(("s", "x")) and ("-" in f) == ("-" in term)]
    return sorted(found), False


def apply(entry, feminine, either) -> bool:
    before = json.dumps(entry, ensure_ascii=False, sort_keys=True)
    if feminine:
        entry["feminine"] = feminine
        lower = {f.lower() for f in feminine}
        if entry.get("synonyms"):
            entry["synonyms"] = [s for s in entry["synonyms"] if s["term"].lower() not in lower]
            if not entry["synonyms"]:
                del entry["synonyms"]
    else:
        entry.pop("feminine", None)
    if either:
        entry["gender"] = "mf"
    return json.dumps(entry, ensure_ascii=False, sort_keys=True) != before


def main() -> None:
    check = "--check" in sys.argv[1:]
    listed = read_list()
    forms = adjective_forms()
    found, stale = set(), []
    for name in DECKS:
        path = DECK_DIR / f"{name}.json"
        data = json.loads(path.read_text(encoding="utf-8"))
        changed = 0
        for entry in data["entries"]:
            feminine, either = feminine_of(entry, listed, forms)
            if entry["id"] in listed:
                found.add(entry["id"])
            if apply(entry, feminine, either):
                changed += 1
                stale.append(entry["id"])
        if changed and not check:
            path.write_text(json.dumps(data, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
        print(f"{name}.json: {changed} entries {'to change' if check else 'changed'}")
    missing = set(listed) - found
    if missing:
        raise SystemExit(f"Not in any deck: {', '.join(sorted(missing))}")
    if check and stale:
        raise SystemExit(f"Feminines not applied ({', '.join(stale[:5])}…): run tools/build_decks.py")


if __name__ == "__main__":
    main()
