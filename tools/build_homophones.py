#!/usr/bin/env python3
# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
#
# Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
# the GPL allows.

"""Build app/src/main/assets/deck/homophones.json: words of the decks that sound like other words.

A listening card plays a word and asks what it means, or what was heard. « vert » could as well be
« verre », « ver » or « vers », so for each such word the app says another word sounds the same,
shows the common ones with the answer, and in dictation counts any of them as heard right. The
pronunciations come from Lexique's phonetic column, so the list is exact rather than guessed: two
spellings are homophones when Lexique gives them the same pronunciation.

Input (not stored in the repository): Lexique 3.83 (http://www.lexique.org/, CC BY-SA 4.0), also
inside the pylexique package on PyPI (pylexique/Lexique383/Lexique383.txt).

    python3 tools/build_homophones.py Lexique383.txt

For each single-word entry of the frequency deck, "like" holds up to four other headwords that
sound the same, most frequent first, and "forms" the other spellings with that sound (inflected
forms such as « verts » or « sent »), which dictation also accepts. Forms of the entry itself and
rare spellings (under one occurrence per million words) are left out. The output is CC BY-SA 4.0,
like the decks, and lists Lexique as its source.
"""
import csv
import json
import re
import sys
from collections import defaultdict
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from build_forms import DECK_POS, columns, number, open_text  # noqa: E402

ROOT = Path(__file__).resolve().parent.parent
DECK_DIR = ROOT / "app/src/main/assets/deck"
OUT = DECK_DIR / "homophones.json"
WORD = re.compile(r"^[a-zàâäçéèêëîïôöùûüÿœæ]+(?:-[a-zàâäçéèêëîïôöùûüÿœæ]+)*$")
MIN_FREQ = 1.0
LIKE = 4


def main(path):
    deck = json.loads((DECK_DIR / "frequency.json").read_text(encoding="utf-8"))["entries"]
    own_forms = defaultdict(set)
    for form, ids in json.loads((DECK_DIR / "forms.json").read_text(encoding="utf-8"))["forms"].items():
        for i in ids:
            own_forms[i].add(form)

    rows = csv.reader(open_text(path).splitlines(), delimiter="\t", quoting=csv.QUOTE_NONE)
    header = next(rows)
    cols = columns(header)
    phon_col = next(i for i, h in enumerate(header) if h.split("_", 1)[-1].lower() == "phon")
    islem_col = next(i for i, h in enumerate(header) if h.split("_", 1)[-1].lower() == "islem")
    sounds = defaultdict(lambda: defaultdict(float))  # pronunciation -> spelling -> frequency
    lemmas = set()  # spellings that are a headword somewhere in Lexique
    reading = defaultdict(set)  # (spelling, Lexique part of speech) -> pronunciations
    lemma_of = defaultdict(set)  # spelling -> the headwords it is a form of
    for row in rows:
        form = row[cols["ortho"]].lower().replace("oe", "œ") if "oe" in row[cols["ortho"]] else row[cols["ortho"]].lower()
        if not WORD.match(form):
            continue
        phon, cgram = row[phon_col], row[cols["cgram"]]
        weight = max(number(row[cols[k]]) for k in ("films", "books") if cols[k] is not None)
        sounds[phon][form] = max(sounds[phon][form], weight)
        reading[(form, cgram)].add(phon)
        lemma_of[form].add(row[cols["lemma"]].lower().replace("oe", "œ"))
        if row[islem_col] == "1" and form == row[cols["lemma"]].lower().replace("oe", "œ"):
            lemmas.add(form)

    terms = {e["term"] for e in deck}
    out = {}
    for e in deck:
        term = e["term"]
        if not WORD.match(term):
            continue
        cgrams = DECK_POS.get(e.get("pos"), set())
        phons = set().union(*(reading.get((term, c), set()) for c in cgrams)) if cgrams else set()
        if len(phons) != 1:
            # No reading for this part of speech, or two (« est » the east and « est » the verb):
            # better to say nothing than the wrong thing.
            continue
        phon = phons.pop()
        mine = own_forms[e["id"]] | {term}
        # The same word in another part of speech isn't another word: « exposé » and « exposer ».
        family = lemma_of[term] | {term}
        related = lambda f: bool(lemma_of[f] & family)  # noqa: E731
        same = sorted(
            ((f, w) for f, w in sounds[phon].items() if f not in mine and w >= MIN_FREQ and not related(f)),
            key=lambda fw: (-fw[1], fw[0]),
        )
        if not same:
            continue
        like = [f for f, _ in same if f in terms and f in lemmas][:LIKE]
        if not like:
            continue
        forms = [f for f, _ in same if f not in like]
        out[e["id"]] = {"like": like, **({"forms": forms} if forms else {})}

    data = {
        "format": 1,
        "source": "Lexique 3.83 (www.lexique.org), CC BY-SA 4.0: pronunciations",
        "words": dict(sorted(out.items())),
    }
    OUT.write_text(json.dumps(data, ensure_ascii=False, separators=(",", ":")) + "\n", encoding="utf-8")
    print(f"{len(out)} words with homophones -> {OUT.relative_to(ROOT)}", file=sys.stderr)


if __name__ == "__main__":
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    main(sys.argv[1])
