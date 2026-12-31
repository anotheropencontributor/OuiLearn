#!/usr/bin/env python3
# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
#
# Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
# the GPL allows.

"""Keeps the reviewed values of the generated word data in tools/deck_lock/, so that rebuilding it
from a newer Lexique or Wiktionary can't change them unnoticed.

frequency.json and forms.json are built from those downloads, and every card of frequency.json has
been reviewed and corrected by hand: its level, gender, labels and meanings, which synonyms a typed
answer accepts, whether it is unlisted. Most corrections live in the tools (frequency_fixes.tsv,
cefr_overrides.tsv, unlisted.tsv, feminine.tsv, the tables in build_frequency_deck.py and
build_forms.py), but a value that was checked and found right has no row anywhere, and a fix stops
applying when a new download files the word under another lemma. The lock holds the result:

  frequency.tsv  every frequency card's term, part of speech, level, gender, feminine, labels,
                 meanings, synonyms, antonyms, notes and whether it is unlisted
  feminines.tsv  the feminine of the core and topic cards, which apply_feminines.py takes from forms.json
  forms.tsv      what a tap opens for each word in the lessons, reading texts, lesson sentences,
                 situations and common mistakes, in the order forms.json lists the readings

tools/check_repo.py, and so CI, fails on any difference, on a frequency card the lock doesn't have
and on a hand fix that no card takes any more. A word new to the texts is not reported. After
changing a card on purpose, or after a rebuild whose differences have all been read and accepted,
run this with --update and commit the lock with the decks: its diff is the list of reviewed values
that changed.

Usage:
  python3 tools/lock_deck.py           # list every difference, exit 1 if any
  python3 tools/lock_deck.py --update  # write the lock from the decks as they are
"""
import json
import re
import sys
from pathlib import Path

from license_headers import content_notice

ROOT = Path(__file__).resolve().parent.parent
DECK_DIR = ROOT / "app/src/main/assets/deck"
LOCK_DIR = Path(__file__).resolve().parent / "deck_lock"

CARD_FIELDS = ["term", "pos", "level", "gender", "feminine", "register", "region", "unlisted",
               "en", "synonyms", "antonyms", "notes"]
# The texts whose words open a card when tapped.
TEXT_FILES = ["lessons.json", "reading.json", "sentences.json", "situations.json", "mistakes.json"]
WORD = re.compile(r"[^\W\d_]+(?:-[^\W\d_]+)*")


def escape(text: str) -> str:
    return text.replace("\\", "\\\\").replace("\t", "\\t").replace("\n", "\\n")


def show(value) -> str:
    """One field as the lock writes it: lists joined by " | ", a synonym's label in brackets."""
    if value is None or value is False:
        return ""
    if value is True:
        return "yes"
    if isinstance(value, list):
        parts = []
        for item in value:
            if isinstance(item, dict):
                extra = "; ".join(f"{k}: {item[k]}" for k in sorted(item) if k != "term")
                parts.append(f"{item['term']} ({extra})" if extra else item["term"])
            else:
                parts.append(str(item))
        return escape(" | ".join(parts))
    return escape(str(value))


def load(name: str):
    return json.loads((DECK_DIR / name).read_text(encoding="utf-8"))


def card_rows() -> dict[str, list[str]]:
    return {e["id"]: [show(e.get(f)) for f in CARD_FIELDS] for e in load("frequency.json")["entries"]}


def feminine_rows() -> dict[str, list[str]]:
    rows = {}
    for name in ("core.json", "topics.json"):
        for e in load(name)["entries"]:
            if e.get("feminine"):
                rows[e["id"]] = [show(e["term"]), show(e["feminine"])]
    return rows


def text_words() -> set[str]:
    def strings(value):
        if isinstance(value, str):
            yield value
        elif isinstance(value, dict):
            # A glossary item's card is an id, not words of the text.
            for k, v in value.items():
                if k != "card":
                    yield from strings(v)
        elif isinstance(value, list):
            for v in value:
                yield from strings(v)

    words = set()
    for name in TEXT_FILES:
        for text in strings(load(name)):
            for word in WORD.findall(text.lower()):
                words.add(word)
                words.update(word.split("-"))
    return words


def form_rows() -> dict[str, list[str]]:
    """A word forms.json doesn't list opens the card spelled like it, written as an empty reading."""
    forms = load("forms.json")["forms"]
    terms = {e["term"].lower() for name in ("core.json", "frequency.json", "topics.json") for e in load(name)["entries"]}
    return {w: [" ".join(forms.get(w, []))] for w in sorted(text_words()) if w in forms or w in terms}


LOCKS = {
    # file: (rows, column names, what a row is)
    "frequency.tsv": (card_rows, CARD_FIELDS, "card"),
    "feminines.tsv": (feminine_rows, ["term", "feminine"], "card"),
    "forms.tsv": (form_rows, ["readings"], "tapped word"),
}
HEADERS = {
    "frequency.tsv": "Every card of frequency.json as it was last reviewed.",
    "feminines.tsv": "The feminine shown on core and topic cards, which apply_feminines.py takes from forms.json.",
    "forms.tsv": "The cards a tap opens, most likely first, for each word of the lessons, texts, sentences, situations and mistakes.",
}


def read_lock(name: str) -> dict[str, list[str]]:
    rows = {}
    path = LOCK_DIR / name
    if not path.exists():
        return rows
    for line in path.read_text(encoding="utf-8").splitlines():
        if line and not line.startswith("#"):
            key, *values = line.split("\t")
            rows[key] = values
    return rows


def write_lock(name: str, rows: dict[str, list[str]], columns: list[str]) -> None:
    LOCK_DIR.mkdir(exist_ok=True)
    lines = [f"# {HEADERS[name]} Written by tools/lock_deck.py --update; don't edit by hand.",
             "# " + "\t".join(["key"] + columns)]
    lines += ["\t".join([key] + values) for key, values in sorted(rows.items())]
    (LOCK_DIR / name).write_text(content_notice(f"tools/deck_lock/{name}") + "\n".join(lines) + "\n", encoding="utf-8")


def differences() -> list[tuple[str, str]]:
    """(lock file, message) for every value the decks no longer have as locked."""
    renamed = load("ids.json")["entries"].get("renamed", {})
    found = []
    for name, (make, columns, what) in LOCKS.items():
        locked, now = read_lock(name), make()
        if not locked:
            found.append((name, f"tools/deck_lock/{name} is missing (run tools/lock_deck.py --update)"))
            continue
        for key, values in locked.items():
            if key not in now:
                where = f", renamed to {renamed[key]} in ids.json" if key in renamed else ""
                found.append((name, f"{key}: the {what} is gone{where}"))
                continue
            for column, old, new in zip(columns, values, now[key]):
                if old != new:
                    found.append((name, f"{key} {column}: locked « {old or '(none)'} », now « {new or '(none)'} »"))
        retired = set(load("ids.json")["entries"].get("retired", []))
        for key in sorted(now.keys() - locked.keys()):
            if key in renamed or key in retired:
                found.append((name, f"{key}: back as a card, though ids.json has it as {'renamed' if key in renamed else 'retired'}"))
            elif name != "forms.tsv":
                found.append((name, f"{key}: a new {what}, not in the lock yet"))
    return found


# Tables in build_frequency_deck.py keyed by a card's word, and by its word and part of speech.
LEMMA_TABLES = ["MAIN_GENDER", "EITHER_GENDER", "USUAL_GENDER", "PLURAL_TITLES", "VARIANTS", "PRONOMINAL",
                "H_ASPIRE", "NO_NOTE", "NO_SYNONYMS", "NO_EXAMPLES", "PLURAL_NOTES", "WARNING_NOTES"]
LEMMA_POS_TABLES = ["NO_REGISTER", "REGISTER_FIXES", "NO_REGION", "FRANCE_ONLY", "QUEBEC_ONLY", "CARD_NOTES", "RANKS"]
# Tables in build_forms.py that send a form to a card, or keep it from one.
FORM_TABLES = ["PLURALS", "USUAL_FIRST", "OWN_LEMMA_FORMS", "NOT_FORMS"]


def unmatched_fixes() -> list[str]:
    """Hand fixes that no card takes any more: after a rebuild that files a word under another lemma
    or part of speech, or drops it, the fix stops applying without an error."""
    sys.path.insert(0, str(Path(__file__).resolve().parent))
    import apply_frequency_fixes
    import build_forms
    builder = apply_frequency_fixes.builder

    entries = load("frequency.json")["entries"]
    words = {apply_frequency_fixes.lemma(e) for e in entries}
    keys = {(apply_frequency_fixes.lemma(e), e["pos"]) for e in entries}
    found = [f"tools/frequency_fixes.tsv: no card {lemma} ({pos})" for lemma, pos in builder.FIXES if (lemma, pos) not in keys]
    for table in LEMMA_POS_TABLES:
        found += [f"build_frequency_deck.py {table}: no card {lemma} ({pos})"
                  for lemma, pos in getattr(builder, table) if (lemma, pos) not in keys]
    for table in LEMMA_TABLES:
        found += [f"build_frequency_deck.py {table}: no card {lemma}" for lemma in getattr(builder, table) if lemma not in words]
    found += [f"build_frequency_deck.py SYNONYM_FIXES: no card {lemma} (for « {synonym} »)"
              for lemma, synonym in builder.SYNONYM_FIXES if lemma not in words]
    ids = {e["id"] for name in ("core.json", "frequency.json", "topics.json") for e in load(name)["entries"]}
    for table in FORM_TABLES:
        for form, targets in getattr(build_forms, table, {}).items():
            for entry_id in [targets] if isinstance(targets, str) else targets:
                if entry_id not in ids:
                    found.append(f"build_forms.py {table}: « {form} » goes to {entry_id}, which is no card")
    return found


def main() -> int:
    if "--update" in sys.argv[1:]:
        for name, (make, columns, _) in LOCKS.items():
            write_lock(name, make(), columns)
        print(f"Wrote {', '.join(LOCKS)} in {LOCK_DIR.relative_to(ROOT)}")
        return 0
    found = differences()
    for name, message in found:
        print(f"{name}: {message}")
    unmatched = unmatched_fixes()
    for message in unmatched:
        print(message)
    if unmatched:
        print(f"\n{len(unmatched)} hand fixes reach no card: move each to the card's new word or remove it.")
    if found:
        print(f"\n{len(found)} differences. Fix the cards, or if every change is wanted, run "
              "python3 tools/lock_deck.py --update and commit the lock.")
    return 1 if found or unmatched else 0


if __name__ == "__main__":
    sys.exit(main())
