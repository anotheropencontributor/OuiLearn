#!/usr/bin/env python3
# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
#
# Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
# the GPL allows.

"""Builds deck/vocabulary_check.json, the word list behind Check your vocabulary in setup.

The check shows single words, one at a time, and asks whether the learner knows each.
Real words come from the frequency deck, twenty a level, evenly spread by rank so a level's easy
and hard ends are both there; the app picks eight a level at random. Left out: words that look
like their English meaning (« important », « téléphone »), also once a French ending is swapped
for the English one (« exactement », « panique »), or are spelled like an English word
(« notice », « water »), which an English speaker would recognise without knowing French; words
marked familiar or slang, which a careful learner may never have met; and a term already taken at
an easier level.

    python3 tools/build_vocabulary_check.py VERSION
    python3 tools/build_vocabulary_check.py --check
"""
import json
import re
import sys
import unicodedata
from difflib import SequenceMatcher
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DECK_DIR = ROOT / "app/src/main/assets/deck"
OUT = DECK_DIR / "vocabulary_check.json"
LEVELS = ("A1", "A2", "B1", "B2", "C1", "C2")
PER_LEVEL = 20
POS = {"nom", "verbe", "adjectif", "adverbe"}
# French endings and the English ones they match, so « exactement » is read as exactly.
ENDINGS = (("iquement", "ically"), ("ement", "ly"), ("ment", "ly"), ("ique", "ic"), ("eux", "ous"), ("ite", "ity"))


def fold(text):
    return "".join(c for c in unicodedata.normalize("NFD", text.lower()) if unicodedata.category(c) != "Mn")


def english_words(entries):
    """Every word used in the decks' English meanings: a French term spelled like one is a loan or a false friend."""
    return {w for e in entries for gloss in e.get("en", []) for w in re.findall(r"[a-z]+", gloss.lower()) if len(w) >= 4}


def looks_english(entry, english):
    term = fold(entry["term"])
    if term in english:
        return True
    spellings = [term] + [term[: -len(fr)] + en for fr, en in ENDINGS if term.endswith(fr)]
    for gloss in entry.get("en", []):
        for word in re.findall(r"[a-z]+", re.sub(r"\(.*?\)", "", gloss.lower())):
            if len(word) >= 3 and any(SequenceMatcher(None, spelling, word).ratio() >= 0.7 for spelling in spellings):
                return True
    return False


def build(version):
    entries = json.loads((DECK_DIR / "frequency.json").read_text(encoding="utf-8"))["entries"]
    english = english_words(entries)
    problems, words, taken = [], [], set()
    for level in LEVELS:
        pool = sorted(
            (e for e in entries
             if e["level"] == level and e["type"] == "word" and e.get("rank") and not e.get("unlisted")
             and e.get("region", "all") == "all" and e.get("pos") in POS and not e.get("register")
             and re.fullmatch(r"[a-zàâçéèêëîïôûùüÿœæ]{4,}", e["term"]) and not looks_english(e, english) and e["term"] not in taken),
            key=lambda e: e["rank"],
        )
        if len(pool) < PER_LEVEL:
            problems.append(f"{level}: only {len(pool)} words to choose from")
            continue
        step = len(pool) / PER_LEVEL
        chosen = [pool[int(i * step + step / 2)] for i in range(PER_LEVEL)]
        taken |= {e["term"] for e in chosen}
        words += [{"id": e["id"], "term": e["term"], "level": level} for e in chosen]
    if problems:
        sys.exit("\n".join(problems))
    return {"version": version, "words": words}


def main():
    if sys.argv[1:] == ["--check"]:
        current = json.loads(OUT.read_text(encoding="utf-8"))
        if build(current["version"]) != current:
            sys.exit(f"{OUT.relative_to(ROOT)} is out of date: run python3 tools/build_vocabulary_check.py {current['version'] + 1}")
        return
    data = build(int(sys.argv[1]) if len(sys.argv) > 1 else 1)
    OUT.write_text(json.dumps(data, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
    print(f"{len(data['words'])} words -> {OUT.relative_to(ROOT)}", file=sys.stderr)


if __name__ == "__main__":
    main()
