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

Input (not stored in the repository): Lexique 4.15 (http://www.lexique.org/, CC BY-SA 4.0), the file
Lexique4.15.txt of its download.

    python3 tools/build_homophones.py Lexique4.15.txt

For each single-word entry of the frequency deck, and each number of the core deck (« vingt »),
"like" holds up to four other deck words that sound the same, most frequent first, and "forms" the
other spellings with that sound (inflected forms such as « verts » or « sent »), which dictation
also accepts. A deck word is named in "like" only when its own card is said that way (« sens » the
noun isn't « sang », though « je sens » is, so it is a spelling), and never when its card is
unlisted. An entry whose sound-alike deck words can't be named has only "forms" (« vie », for
« vis » and « vit »). Forms of the entry itself are left out, those of its own part of speech: « cours »
the noun isn't a form of courir, so « court » sounds like it, and « marcher » like « marché ». Rare
spellings are left out too: a form of a deck word under 0.05 occurrences per million words with that
pronunciation (« ils ardent » beside « hard »), and any other spelling under one per million. A deck
word said that way as a headword always counts (« tare » beside « tard »), and a spelling said that
way less than one time in ten never does (« content » beside « compte »). The output is CC BY-SA
4.0, like the decks, and lists Lexique as its source.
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
# Occurrences per million words in Lexique's film subtitles, for one spelling with one pronunciation.
MIN_FREQ = 1.0
# A form of a deck word is a word the learner meets, so it counts from far lower. The cut still drops a
# rare reading that is said another way (« il rhume », from rhumer, beside « rhum »).
KNOWN_FREQ = 0.05
LIKE = 4
# A spelling said this way less than one time in ten is first of all another word: « content », far
# more often the adjective than « ils content », is no spelling of « compte ».
SHARE = 0.1
# Spellings that Lexique 4.15 gives a pronunciation they don't have, with the one Wiktionary gives, in
# Lexique's letters: « comics » keeps its s and « truck » isn't said like « truc », « designer » is the
# English word, « gaieté » is said like « guetter », « khan » like « camp », the beaker « bécher » ends
# like « fer », the snare « lacs » is said like « las », and the verb « dealer » like « dealé ». The beer
# « ale » is said like « aile », the board « ais » like « haie » and « il est ». The TLFi gives as
# homophones « hockey » and « hoquet », « cession » and « session », « hospice » and « auspice »,
# « quantique » and « cantique », « quadrant » and « cadran », « coke » and « coq », and Wiktionary adds
# « raisonner » and « résonner ». « coter », « botter » and « papoter » have the open o of « cote », so they
# aren't said like « côté », « beauté » and « papauté ». The English words in the subtitles (« let », « can »)
# aren't said like « lait » and « camp ». A key with a part of speech corrects only that reading of the
# spelling.
SAID = {
    "comics": "komiks",
    "truck": "tROk",
    "designer": "dizajn9R",
    "gaieté": "gEte",
    "gaietés": "gEte",
    "gaîté": "gEte",
    "gaîtés": "gEte",
    "khan": "k@",
    "khans": "k@",
    "bécher": "beSER",
    "lacs": "la",
    ("dealer", "VER"): "dile",
    "ale": "El",
    "ales": "El",
    "ais": "E",
    ("est", "VER"): "E",
    ("est", "AUX"): "E",
    "hockey": "okE",
    "cession": "sesj§",
    "cessions": "sesj§",
    "auspice": "Ospis",
    "auspices": "Ospis",
    "quantique": "k@tik",
    "quantiques": "k@tik",
    "quadrant": "kadR@",
    "quadrants": "kadR@",
    "coke": "kOk",
    "cokes": "kOk",
    "maure": "mOR",
    "maures": "mOR",
    "let": "lEt",
    "lei": "lEj",
    "can": "kan",
    "call": "kOl",
}
for start, said in {"cot": "kOt", "bott": "bOt", "papot": "papOt", "raisonn": "Rezon", "résonn": "Rezon"}.items():
    SAID |= {start + ending: said + "e" for ending in ("er", "ez", "é", "ée", "és", "ées")}


def main(path):
    deck = json.loads((DECK_DIR / "frequency.json").read_text(encoding="utf-8"))["entries"]
    # The numbers of core.json too: « vingt » sounds like « vin », and « cent » like « sang ».
    deck += [e for e in json.loads((DECK_DIR / "core.json").read_text(encoding="utf-8"))["entries"] if e.get("pos") == "numéral"]
    own_forms = defaultdict(set)
    # The spellings of SAID were read by hand, so the older « gaîté » counts like a deck word.
    known = {e["term"] for e in deck} | {k if isinstance(k, str) else k[0] for k in SAID}
    for form, ids in json.loads((DECK_DIR / "forms.json").read_text(encoding="utf-8"))["forms"].items():
        known.add(form)
        for i in ids:
            own_forms[i].add(form)
    # The grammar words are the commonest words of all, whatever a row of Lexique counts for them.
    grammar = set()
    for word in json.loads((DECK_DIR / "grammar.json").read_text(encoding="utf-8"))["words"]:
        grammar.update([word["term"], *word.get("forms", [])])

    rows = csv.reader(open_text(path).splitlines(), delimiter="\t", quoting=csv.QUOTE_NONE)
    header = next(rows)
    cols = columns(header)
    phon_col = next(i for i, h in enumerate(header) if h.split("_", 1)[-1].lower() in ("phon", "phono"))
    islem_col = next(i for i, h in enumerate(header) if h.split("_", 1)[-1].lower() == "islem")
    sounds = defaultdict(lambda: defaultdict(float))  # pronunciation -> spelling -> frequency
    written = defaultdict(float)  # spelling -> frequency, however it is said
    reading = defaultdict(set)  # (spelling, Lexique part of speech) -> pronunciations
    lemma_of = defaultdict(set)  # (spelling, Lexique part of speech) -> the headwords it is a form of
    said_as = defaultdict(set)  # (headword, Lexique part of speech) -> its pronunciations as a headword
    for row in rows:
        form = row[cols["ortho"]].lower().replace("oe", "œ") if "oe" in row[cols["ortho"]] else row[cols["ortho"]].lower()
        if not WORD.match(form):
            continue
        cgram = row[cols["cgram"]]
        phon = SAID.get((form, cgram), SAID.get(form, row[phon_col]))
        sounds[phon][form] += number(row[cols["films"]])
        written[form] += number(row[cols["films"]])
        reading[(form, cgram)].add(phon)
        lemma_of[(form, cgram)].add(row[cols["lemma"]].lower().replace("oe", "œ"))
        if row[islem_col] == "1" and form == row[cols["lemma"]].lower().replace("oe", "œ"):
            said_as[(form, cgram)].add(phon)

    # Unlisted cards (crude words among them) are never named, only accepted in dictation.
    terms = defaultdict(set)  # term -> the Lexique parts of speech of its cards
    for e in deck:
        if not e.get("unlisted"):
            terms[e["term"]] |= DECK_POS.get(e.get("pos"), set())
    deck_terms = {e["term"] for e in deck}
    headwords = {form for form, _ in said_as}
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
        # A form of the same word, in its own part of speech, isn't another word. « exposer » is one for
        # the noun « exposé »: a learner who writes it heard right.
        family = set().union({term}, *(lemma_of.get((term, c), ()) for c in cgrams))
        related = lambda f: any(family & lemma_of.get((f, c), set()) for c in cgrams)  # noqa: E731
        # A word is named only when its card, in its own part of speech, sounds so: « violent »
        # the adjective isn't « viol », though « ils violent » is.
        card = lambda f: any(phon in said_as.get((f, c), ()) for c in terms.get(f, ()))  # noqa: E731
        common = lambda f, w: (f in grammar or card(f)  # noqa: E731
                               or (w >= (KNOWN_FREQ if f in known else MIN_FREQ) and w >= SHARE * written[f]))
        same = sorted(
            ((f, w) for f, w in sounds[phon].items() if f not in mine and common(f, w) and not related(f)),
            key=lambda fw: (-fw[1], fw[0]),
        )
        if not same:
            continue
        like = [f for f, _ in same if card(f)][:LIKE]
        # A deck word that can't be named (an unlisted card, or « vis » the screw for « vie ») still
        # counts: the entry keeps its forms, so « vit » typed on hearing « vie » is heard right.
        if not like and not any(f in deck_terms and f in headwords for f, _ in same):
            continue
        forms = [f for f, _ in same if f not in like]
        out[e["id"]] = {**({"like": like} if like else {}), **({"forms": forms} if forms else {})}

    data = {
        "format": 1,
        "source": "Lexique 4.15 (www.lexique.org), CC BY-SA 4.0: pronunciations",
        "words": dict(sorted(out.items())),
    }
    OUT.write_text(json.dumps(data, ensure_ascii=False, separators=(",", ":")) + "\n", encoding="utf-8")
    print(f"{len(out)} words with homophones -> {OUT.relative_to(ROOT)}", file=sys.stderr)


if __name__ == "__main__":
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    main(sys.argv[1])
