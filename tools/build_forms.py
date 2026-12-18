#!/usr/bin/env python3
# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
#
# Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
# the GPL allows.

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

To add the forms of new deck words without changing how the words already in forms.json are read:
  python3 tools/build_forms.py Lexique4.15.txt --keep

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
FEMININE_LIST = Path(__file__).resolve().parent / "feminine.tsv"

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
        "ortho": find("ortho", "word", "mot", avoid=("syll", "renv", "cgram")),
        "lemma": find("lemme", "lemma"),
        "cgram": find("cgram", avoid=("ortho",)),
        # Lexique 4 has one count for each form (FreqMot) in place of separate film and book counts.
        "films": find("freqfilms", avoid=("lem",)) if find("freqfilms", avoid=("lem",)) is not None else find("freqmot"),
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


def drop_prefixed(forms, entries):
    """Lexique files some prefixed words under the plain one: « ultraconfidentielle » under confidentiel,
    « relectrice » under lecteur. A noun, adjective or adverb keeps only its own forms, so the card
    doesn't list them as its feminine and a tap on them doesn't open it."""
    pos = {e["id"]: e["pos"] for e in entries}
    own = defaultdict(set)
    for e in entries:
        own[e["id"]].add(REFLEXIVE.sub("", e["term"]))
    for form, ids in forms.items():
        for i in ids:
            own[i].add(form)
    out = {}
    for form, ids in forms.items():
        kept = [i for i in ids if pos.get(i) not in ("nom", "adjectif", "adverbe")
                or not any(len(form) > len(g) + 1 and form.endswith(g) for g in own[i])]
        if kept:
            out[form] = kept
    return out


# Plurals Lexique files as words of their own, so they would not open the card of their singular.
PLURALS = {
    "cieux": "lx-ciel-noun",
    "mesdemoiselles": "lx-mademoiselle-noun",
    "baux": "lx-bail-noun",
}

# Lexique gives every reading of a spelling the same form count, so a tie falls to the entry id and a
# rare word can come first: « vous saurez » would be « saurer » (to smoke fish). These forms are read
# as the everyday word first.
USUAL_FIRST = {
    "parfait": "lx-parfait-adj",
    "suivant": "lx-suivant-adj",
    "saurez": "lx-savoir-verb",
    "sauriez": "lx-savoir-verb",
    "saurions": "lx-savoir-verb",
    "saurons": "lx-savoir-verb",
    "nouvelle": "lx-nouveau-adj",
    "nouvelles": "lx-nouveau-adj",
    # « je vis à Paris » is vivre far more often than the passé simple of voir.
    "vis": "lx-vivre-verb",
    "déçu": "lx-decu-adj",
    "déçue": "lx-decu-adj",
    "déçus": "lx-decu-adj",
    "déçues": "lx-decu-adj",
}


# Spellings read as the grammar word of deck/grammar.json first: « hélas » (alas) is Lexique's passé simple
# of « héler » (to hail) as well.
GRAMMAR_FIRST = {"hélas"}


# Lexique files the forms of beau, nouveau and vieux used before a vowel as words of their own
# (lemma « bel »), so they would open nothing: « un bel homme », « le Nouvel An », « un vieil ami ».
OWN_LEMMA_FORMS = {
    "bel": ["lx-beau-adj"],
    "nouvel": ["lx-nouveau-adj"],
    "vieil": ["lx-vieux-adj"],
}


def feminine_readings(out, headwords):
    """The feminines tools/feminine.tsv gives a card where Lexique files them under no card of the decks
    (« autrice », « élue », « piétonne »), and their plurals, so that a tap on them in a text opens the card
    that shows them (« auteur/autrice »). A feminine with a card of its own keeps it, and a reading that
    is already listed keeps its place."""
    for line in FEMININE_LIST.read_text(encoding="utf-8").splitlines():
        if not line.strip() or line.startswith("#"):
            continue
        entry_id, feminine = line.split("\t")[:2]
        for word in (f.strip().lower() for f in feminine.split(",")):
            if not word or " " in word or word in headwords:
                continue
            for form in (word, word if word.endswith(("s", "x", "z")) else word + "s"):
                if entry_id not in out.get(form, []):
                    out[form] = out.get(form, []) + [entry_id.strip()]


def usual_readings(forms, entries):
    """Lexique files some feminine nouns under the masculine one (« princesse » under prince, « veuve »
    under veuf). Where the decks have the feminine noun as a word of its own, its spelling and plural
    are read as that noun before any other noun. Then USUAL_FIRST goes first."""
    own = defaultdict(list)
    terms = {}
    for e in entries:
        term = REFLEXIVE.sub("", e["term"])
        terms[e["id"]] = term
        if e["pos"] == "nom" and " " not in term:
            plural = term + "x" if term.endswith(("au", "eu")) else term if term.endswith(("s", "x", "z")) else term + "s"
            for spelling in dict.fromkeys([term, plural]):
                own[spelling].append(e["id"])
    # A noun merged into its adjective's card (« noir ») still counts as a noun here, behind the adjective.
    merged = {e["id"] for e, pos in merged_readings(entries) if pos == "nom"}
    nouns = {e["id"] for e in entries if e["pos"] == "nom"} | merged
    out = {}
    for form, ids in forms.items():
        mine = own.get(form, [])
        others = [i for i in ids if i in nouns and i not in mine]
        if mine and others:
            rest = [i for i in ids if i not in mine]
            first_noun = min(rest.index(i) for i in others)
            if rest[first_noun] in merged:
                first_noun += 1
            ids = rest[:first_noun] + mine + rest[first_noun:]
        first = USUAL_FIRST.get(form)
        if first is not None:
            ids = [first] + [i for i in ids if i != first]
        out[form] = ids
    return out


ID_POS = {"noun": "nom", "adj": "adjectif", "verb": "verbe", "adv": "adverbe"}


def merged_readings(entries):
    """The card that stayed, with the part of speech of the card that left, for each noun and adjective
    of one word merged into one card (ids.json, "renamed"): « ennemie », the adjective's feminine, is
    then read as the noun card « ennemi »."""
    renamed = json.loads((DECK_DIR / "ids.json").read_text(encoding="utf-8"))["entries"].get("renamed", {})
    by_id = {e["id"]: e for e in entries}
    found = []
    for old, new in renamed.items():
        word, _, kind = old.rpartition("-")
        kept = by_id.get(new)
        if kept and new.rpartition("-")[0] == word and ID_POS.get(kind, kept["pos"]) != kept["pos"]:
            found.append((kept, ID_POS[kind]))
    return found


def write(out, source):
    lines = [f"{json.dumps(k, ensure_ascii=False)}:{json.dumps(v, ensure_ascii=False, separators=(',', ':'))}" for k, v in out.items()]
    body = ",\n".join(lines)
    OUT.write_text(
        '{"format":1,\n"source":' + json.dumps(source, ensure_ascii=False) + ',\n"forms":{\n' + body + "\n}}\n",
        encoding="utf-8",
    )


def current_ids(forms, known):
    """The forms kept from the last build, with each reading under the ID its card has now.

    Two cards merged into one leave a renamed ID in ids.json; a reading that has no card any more goes.
    """
    renamed = json.loads((DECK_DIR / "ids.json").read_text(encoding="utf-8"))["entries"].get("renamed", {})

    def now(i):
        while i in renamed:
            i = renamed[i]
        return i

    out = {}
    for form, ids in forms.items():
        readings = []
        for i in map(now, ids):
            if (i == "*" or i in known) and i not in readings:
                readings.append(i)
        if readings:
            out[form] = readings
    return out


def regional_variants(core, headwords):
    """The other region's word on a regional card, where no card has that word as its own.

    « week-end » is how France says the Québec card « fin de semaine », and the app shows that card as
    « week-end » to a learner of France's French, so a tap on the word opens it.
    """
    found = {}
    for e in core:
        if e.get("region", "all") == "all":
            continue
        for v in e.get("variants", []):
            term = v["term"].lower()
            if v.get("region", "all") != "all" and FORM.match(term) and term not in headwords:
                found.setdefault(term, []).append(e["id"])
    return found


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("lexique")
    parser.add_argument("--keep", action="store_true",
                        help="keep every form already in forms.json and add only the readings of entries it does not list yet")
    args = parser.parse_args()

    deck = json.loads((DECK_DIR / "frequency.json").read_text(encoding="utf-8"))
    # The hand-written words of core.json that Lexique knows too (« livre », « bête », « marche »), so
    # that a spelling they share with a verb form lists them. Regional words keep the finder's guesses.
    core = json.loads((DECK_DIR / "core.json").read_text(encoding="utf-8"))
    # The topic nouns and adjectives too, so « clochers » opens « clocher » the bell tower. Not the topic
    # verbs: Lexique has only a few forms of most of them (bachoter: three), and a card listed here no
    # longer gets the regular forms the app makes itself (« elle bachote »).
    topics = json.loads((DECK_DIR / "topics.json").read_text(encoding="utf-8"))
    deck["entries"] = deck["entries"] + [
        e for e in core["entries"] + [t for t in topics["entries"] if t.get("pos") != "verbe"]
        if e["type"] == "word" and e.get("pos") in DECK_POS and "region" not in e and " " not in e["term"]
    ]
    wanted = defaultdict(list)
    oe = {}
    for e, pos in [(e, e["pos"]) for e in deck["entries"]] + merged_readings(deck["entries"]):
        lemma = REFLEXIVE.sub("", e["term"])
        wanted[(lemma, pos)].append(e["id"])
        if "œ" in lemma:
            # Lexique writes « oeil », « coeur »: find those, and give their forms back the ligature.
            wanted[(lemma.replace("œ", "oe"), pos)].append(e["id"])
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
    if args.keep:
        old = json.loads(OUT.read_text(encoding="utf-8"))
        kept = current_ids(old["forms"], {e["id"] for e in deck["entries"] + core["entries"] + topics["entries"]})
        listed = {i for v in kept.values() for i in v}
        # A form already known keeps its readings in their order. A word added since goes before the
        # first of them that this Lexique counts as rarer: « un livre » before « il livre ».
        for form, ids in out.items():
            if form in kept:
                readings = list(kept[form])
                for i in ids:
                    if i in listed or i in readings:
                        continue
                    rarer = [n for n, k in enumerate(readings) if freq[form].get(k, 0.0) < freq[form][i]]
                    readings.insert(rarer[0] if rarer else len(readings), i)
                kept[form] = readings
            else:
                kept[form] = ids
        out = dict(sorted(kept.items()))
        if Path(args.lexique).name not in old["source"]:
            source = old["source"] + "; " + Path(args.lexique).name + " for words added later"
        else:
            source = old["source"]
    headwords = {e["term"].lower() for e in deck["entries"] + core["entries"]}
    headwords |= {e["term"].lower() for e in json.loads((DECK_DIR / "topics.json").read_text(encoding="utf-8"))["entries"]}
    for form, ids in regional_variants(core["entries"], headwords).items():
        out.setdefault(form, ids)
    for form, ids in OWN_LEMMA_FORMS.items():
        out.setdefault(form, ids)
    out = usual_readings(drop_prefixed(dict(sorted(out.items())), deck["entries"]), deck["entries"])
    for form, entry_id in PLURALS.items():
        out[form] = [entry_id] + [i for i in out.get(form, []) if i != entry_id]
    feminine_readings(out, headwords)
    for form in GRAMMAR_FIRST:
        out[form] = ["*"] + [i for i in out.get(form, []) if i != "*"]
    # Lexique misses some forms of rare topic words (polyvalentes); the app makes no forms of its own
    # for a card listed here, so the regular plurals are added.
    for e in topics["entries"]:
        if e["type"] != "word" or e.get("pos") not in ("nom", "adjectif") or not any(e["id"] in v for v in out.values()):
            continue
        singulars = [e["term"]] + [f for f, v in out.items() if e["id"] in v and f.endswith("e") and f != e["term"]][:1]
        for word in singulars if e["pos"] == "adjectif" else singulars[:1]:
            if not word.endswith(("s", "x", "z")) and " " not in word and "-" not in word:
                out.setdefault(word + ("x" if word.endswith(("eau", "eu")) else "s"), [e["id"]])
    out = dict(sorted(out.items()))
    write(out, source)
    entries = {i for v in out.values() for i in v} - {"*"}
    print(f"{len(out)} forms for {len(entries)} of {len(deck['entries'])} entries -> {OUT.relative_to(ROOT)}")


if __name__ == "__main__":
    main()
