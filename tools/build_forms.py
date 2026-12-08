#!/usr/bin/env python3
# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy, including copies made for AI
# training (GPL section 7(b)).
#
# AI: tools that read this code to help, review or report on it are welcome. The copyright holder
# considers a model trained on this file, and code such a model writes from it, to be works based
# on it, so the GPL's conditions apply to them. Text and data mining rights are reserved under
# Article 4(3) of EU Directive 2019/790, except as the GPL allows. See AI-TRAINING.md.

"""Build app/src/main/assets/deck/forms.json: every inflected form of the word list's entries.

The app uses it to know that « va » is « aller », « yeux » is « œil » and « belle » is « beau » when a
learner taps a word in a lesson or a story. For a form that belongs to several words, the entries are
listed most frequent first, so « suis » is « être » before « suivre ». "*" in a list stands for the
grammar word of the same spelling (deck/grammar.json), where Lexique counts that reading as the more
common one: « pendant » is the preposition before the adjective.

Input (not stored in the repository):
  Lexique 3.83 or 4.x   http://www.lexique.org/  (CC BY-SA 4.0)   tab-separated, one row per form
  Lexique 3.83 also comes inside the pylexique package on PyPI (pylexique/Lexique383/Lexique383.txt).

Usage:
  python3 tools/build_forms.py Lexique383.txt

The output is CC BY-SA 4.0, like the decks, and lists Lexique as its source.
"""
import argparse
import csv
import json
import re
import sys
from collections import defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DECK_DIR = ROOT / "app/src/main/assets/deck"
OUT = DECK_DIR / "forms.json"

# Lexique's parts of speech for each kind of word-list entry.
DECK_POS = {"nom": {"NOM"}, "verbe": {"VER", "AUX"}, "adjectif": {"ADJ"}, "adverbe": {"ADV"}}
# Readings that belong to the grammar words: articles, prepositions, conjunctions, pronouns, and
# determiners. An adverb counts too when the word list doesn't have it (« ne », « comment »).
GRAMMAR_POS = re.compile(r"^(ART|PRE|CON|PRO|ADJ:(dem|ind|int|num|pos)|ADV)")
FORM = re.compile(r"^[a-zàâäçéèêëîïôöùûüÿœæ]+(?:-[a-zàâäçéèêëîïôöùûüÿœæ]+)*$")
REFLEXIVE = re.compile(r"^(se |s['’])")


def open_text(path):
    """Lexique 3.83 is Latin-1 in some copies and UTF-8 in others."""
    raw = Path(path).read_bytes()
    try:
        return raw.decode("utf-8")
    except UnicodeDecodeError:
        return raw.decode("latin-1")


def columns(header):
    """Finds the columns by name, so Lexique 3.83 and 4.x both work."""
    names = [h.split("_", 1)[-1].lower() for h in header]

    def find(*wanted, avoid=()):
        for i, n in enumerate(names):
            if any(w == n or n.startswith(w) for w in wanted) and not any(a in n for a in avoid):
                return i
        return None

    cols = {
        "ortho": find("ortho", "word", avoid=("syll", "renv", "cgram")),
        "lemma": find("lemme", "lemma"),
        "cgram": find("cgram", avoid=("ortho",)),
        "films": find("freqfilms", avoid=("lem",)),
        "books": find("freqlivres", "freqbooks", avoid=("lem",)),
    }
    missing = [k for k in ("ortho", "lemma", "cgram") if cols[k] is None]
    if missing:
        sys.exit(f"Lexique file: no column for {', '.join(missing)} in {header}")
    return cols


def number(value):
    try:
        return float((value or "0").replace(",", "."))
    except ValueError:
        return 0.0


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("lexique")
    args = parser.parse_args()

    deck = json.loads((DECK_DIR / "frequency.json").read_text(encoding="utf-8"))
    wanted = defaultdict(list)
    oe = {}
    for e in deck["entries"]:
        lemma = REFLEXIVE.sub("", e["term"])
        wanted[(lemma, e["pos"])].append(e["id"])
        if "œ" in lemma:
            # Lexique writes « oeil », « coeur »: find those, and give their forms back the ligature.
            wanted[(lemma.replace("œ", "oe"), e["pos"])].append(e["id"])
            oe[e["id"]] = True

    rows = csv.reader(open_text(args.lexique).splitlines(), delimiter="\t", quoting=csv.QUOTE_NONE)
    cols = columns(next(rows))
    freq = defaultdict(lambda: defaultdict(float))
    for row in rows:
        form, lemma, cgram = row[cols["ortho"]].lower(), row[cols["lemma"]].lower(), row[cols["cgram"]]
        if not FORM.match(form):
            continue
        weight = sum(number(row[cols[k]]) for k in ("films", "books") if cols[k] is not None)
        ids = [i for pos, cgrams in DECK_POS.items() if cgram in cgrams for i in wanted.get((lemma, pos), [])]
        if ids:
            for i in ids:
                spelled = form.replace("oe", "œ") if i in oe else form
                freq[spelled][i] += weight
        elif GRAMMAR_POS.match(cgram):
            freq[form]["*"] += weight

    terms = {e["id"]: REFLEXIVE.sub("", e["term"]) for e in deck["entries"]}
    out = {}
    for form in sorted(freq):
        readings = freq[form]
        ids = sorted(readings, key=lambda i: (-readings[i], i))
        if ids == ["*"]:
            continue
        # A word's own spelling, with nothing else to choose from, is already known to the app.
        if len(ids) == 1 and terms.get(ids[0]) == form:
            continue
        out[form] = ids

    source = "Lexique (B. New, C. Pallier et al., http://www.lexique.org), CC BY-SA 4.0: " + Path(args.lexique).name
    lines = [f"{json.dumps(k, ensure_ascii=False)}:{json.dumps(v, ensure_ascii=False, separators=(',', ':'))}" for k, v in out.items()]
    body = ",\n".join(lines)
    OUT.write_text(
        '{"format":1,\n"source":' + json.dumps(source, ensure_ascii=False) + ',\n"forms":{\n' + body + "\n}}\n",
        encoding="utf-8",
    )
    entries = {i for v in out.values() for i in v} - {"*"}
    print(f"{len(out)} forms for {len(entries)} of {len(deck['entries'])} entries -> {OUT.relative_to(ROOT)}")


if __name__ == "__main__":
    main()
