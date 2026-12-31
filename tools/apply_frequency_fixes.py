#!/usr/bin/env python3
# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
#
# Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
# the GPL allows.

"""Apply the hand-kept corrections of build_frequency_deck.py to frequency.json without a rebuild.

A full rebuild needs the Lexique and Wiktionary downloads. This applies only the parts kept in the
repository: the meanings in tools/frequency_fixes.tsv, the builder's register and region exceptions
(NO_REGISTER, REGISTER_FIXES, NO_REGION, FRANCE_ONLY, QUEBEC_ONLY), the ranks in RANKS, the genders in
EITHER_GENDER and USUAL_GENDER, the spellings in SPELLINGS, the « se » of the verbs in PRONOMINAL, the plural titles and
genders in PLURAL_TITLES, the forms in VARIANTS, the notes in
PLURAL_NOTES, WARNING_NOTES, and CARD_NOTES and those on cards spelled like a grammar word, and its
synonym rules. Ids, levels and everything else stay.
build_decks.py runs it once the levels, unlisted marks and feminines are in, since the synonym rules read
them.

On A1 to B2 cards a one-word synonym stays only when it is a listed card of its own or a form of
this card (« amie » on « ami », which has no card of its own), and slang
synonyms go from cards that have no label: Wiktionary gathers synonyms from every sense of a word,
so these cards listed rare slang (« artiche » for « argent ») and misspellings (« incrédible »).
Typed answers accept synonyms, so a wrong one marks a wrong answer right. Synonyms from a sense
the card doesn't teach (« falloir » for « prendre ») are dropped by hand in SYNONYM_FIXES, and so
are wrong opposites (« prêter » for « louer »). A word given there instead of None takes the place of
the synonym or opposite. One without a label takes the label of its own card, so a card never offers a slang or
a region-specific word as if it were neutral.

Usage:
  python3 tools/apply_frequency_fixes.py          # rewrite frequency.json
  python3 tools/apply_frequency_fixes.py --check  # list cards that differ, exit 1 if any
  python3 tools/apply_frequency_fixes.py --titles # rewrite only the titles, which other scripts of build_decks.py read
"""
import json
import re
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import build_frequency_deck as builder  # noqa: E402

DECK = builder.DECK_DIR / "frequency.json"
SLANG = {"populaire", "vulgaire"}
LEMMAS = {spelling: word for word, spelling in builder.SPELLINGS.items()}


def lemma(entry):
    term = entry["term"]
    if term in LEMMAS:
        return LEMMAS[term]
    if entry["pos"] == "verbe":
        for prefix in ("se ", "s'"):
            if term.startswith(prefix):
                return term[len(prefix):]
    if entry["pos"] == "nom":
        return builder.SINGULARS.get(term, term)
    return term


def own_forms():
    """Form -> card ids, from forms.json: « amie » is a form of the card « ami »."""
    forms = json.loads((builder.DECK_DIR / "forms.json").read_text(encoding="utf-8"))["forms"]
    return {form: {i.lstrip("*") for i in ids} for form, ids in forms.items()}


def listed_cards(frequency):
    cards = {}
    others = [json.loads((builder.DECK_DIR / name).read_text(encoding="utf-8"))["entries"] for name in ("core.json", "topics.json")]
    for entry in frequency + [e for deck in others for e in deck]:
        if (entry.get("rare") or not entry.get("unlisted")) and entry.get("type") != "sentence":
            cards.setdefault(entry["term"].lower(), []).append(entry)
    return cards


def read_own_alternatives():
    """Card id -> {"synonyms": [...], "antonyms": [...]}, from own_alternatives.tsv."""
    own = {}
    for line in Path(__file__).with_name("own_alternatives.tsv").read_text(encoding="utf-8").splitlines():
        if line.strip() and not line.startswith("#"):
            entry_id, synonyms, antonyms = line.split("\t")
            own[entry_id] = {"synonyms": [t for t in synonyms.split(" | ") if t],
                             "antonyms": [t for t in antonyms.split(" | ") if t]}
    return own


OWN_ALTERNATIVES = read_own_alternatives()


def problems(entries):
    """What is wrong with the rows of own_alternatives.tsv: a card that isn't there, or a word no card teaches."""
    cards, by_id = listed_cards(entries), {entry["id"]: entry for entry in entries}
    forms = own_forms()
    for entry_id, own in OWN_ALTERNATIVES.items():
        entry = by_id.get(entry_id)
        if entry is None:
            yield f"{entry_id} is no frequency card"
            continue
        for term in own["synonyms"]:
            if builder.SYNONYM_FIXES.get((lemma(entry), term), term) is None:
                yield f"{entry_id}: SYNONYM_FIXES drops the synonym « {term} »"
            elif not keeps(entry, {"term": term}, cards, forms):
                yield f"{entry_id}: the synonym « {term} » has no card, or is slang on a card without a label"
        for term in own["antonyms"]:
            if term.lower() not in cards:
                yield f"{entry_id}: the opposite « {term} » has no card"
        for term in set(own["synonyms"]) & set(own["antonyms"]):
            yield f"{entry_id} has « {term} » as a synonym and as an opposite"


def with_own(entry, field, fixed):
    """The alternatives left by SYNONYM_FIXES, then the card's own ones from own_alternatives.tsv."""
    terms = {alternative["term"] for alternative in fixed}
    return fixed + [{"term": t} for t in OWN_ALTERNATIVES.get(entry["id"], {}).get(field, ()) if t not in terms]


def fixed_alternatives(entry, field):
    """The card's synonyms or antonyms once SYNONYM_FIXES has dropped or replaced some. A replacement takes
    the place of the word it replaces, unless the card has it already."""
    fixed, seen = [], {alternative["term"] for alternative in entry.get(field, ())} | {entry["term"], lemma(entry)}
    for alternative in entry.get(field, ()):
        wanted = alternative
        # « Ordures » on « déchet », as its card's title has it.
        if entry["pos"] == "nom" and alternative["term"] in builder.PLURAL_TITLES:
            wanted = {**alternative, "term": builder.PLURAL_TITLES[alternative["term"]]}
        wanted = builder.SYNONYM_FIXES.get((lemma(entry), alternative["term"]), wanted)
        if wanted is None:
            continue
        if wanted["term"] != alternative["term"]:
            if wanted["term"] in seen:
                continue
            seen.add(wanted["term"])
        fixed.append(dict(wanted))
    return fixed


def keeps(entry, synonym, cards, forms):
    # The card shows its feminine itself (apply_feminines.py).
    if synonym["term"].lower() in {f.lower() for f in entry.get("feminine", ())}:
        return False
    if entry["level"] in ("C1", "C2"):
        return True
    # Checked by hand (« sécheuse » on « sèche-linge », « globalisation » on « mondialisation »).
    if builder.SYNONYM_FIXES.get((lemma(entry), synonym["term"])):
        return True
    others = cards.get(synonym["term"].lower(), [])
    if not entry.get("register") and (synonym.get("register") in SLANG or any(o.get("register") in SLANG for o in others)):
        return False
    return bool(others) or " " in synonym["term"] or entry["id"] in forms.get(synonym["term"].lower(), ())


def labelled(entry, alternative, cards):
    """The alternative with the register and region of its own card, where it names none itself (« toubib » on
    « docteur »). A word with several cards of the same part of speech gets a label only if all of them have it.
    One kept by hand in SYNONYM_FIXES stays as written there: « char » on « tank » isn't the car of its card."""
    if builder.SYNONYM_FIXES.get((lemma(entry), alternative["term"])):
        return alternative
    own = [c for c in cards.get(alternative["term"].lower(), []) if c.get("pos") == entry["pos"]]
    labels = {}
    for label in ("register", "region"):
        values = {c.get(label) for c in own}
        if label not in alternative and len(values) == 1 and None not in values:
            labels[label] = values.pop()
    return {**alternative, **labels}


# The notes builder.grammar_note_text writes, each ending the card's note.
HOMOGRAPH_NOTE = re.compile(r"\s*(Also the (grammar word|number) « [^»]+ »: |With a noun or a pronoun after it, « [^»]+ » is the grammar word: ).*?\.$")

# The note build_frequency_deck.other_note writes. A card marked m./f. has both words in its meanings.
OTHER_GENDER_NOTE = re.compile(r"^Also (feminine|masculine): [^.]*'\.\s*")
# The same note as it was first written, without guillemets around the noun.
BARE_GENDER_NOTE = re.compile(r"^(Also (?:feminine|masculine): )(l[ea] |l’)([^«»]+?) means '")


def differences(entries):
    """(entry, field, wanted value) for every card the fixes would change; None removes the field."""
    found = []
    cards = listed_cards(entries)
    forms = own_forms()
    meanings = builder.grammar_meanings()
    for entry in entries:
        key = (lemma(entry), entry["pos"])
        spelling = builder.SPELLINGS.get(key[0], entry["term"])
        gender = builder.USUAL_GENDER.get(key[0], entry.get("gender"))
        if entry["pos"] == "verbe" and key[0] in builder.PRONOMINAL:
            spelling = builder.with_pronoun(key[0])
        if entry["pos"] == "nom" and key[0] in builder.PLURAL_TITLES:
            spelling, gender = builder.PLURAL_TITLES[key[0]], builder.plural_gender(key[0])
        if entry["term"] != spelling:
            found.append((entry, "term", spelling))
        fix = builder.FIXES.get(key)
        if fix and len(fix) > 4:
            sys.exit(f"tools/frequency_fixes.tsv: {key[0]} has {len(fix)} meanings, and a card shows four. Join two, or leave one out.")
        if fix and entry["en"] != fix[:4]:
            found.append((entry, "en", fix[:4]))
        rank = builder.RANKS.get(key, entry["rank"])
        if entry["rank"] != rank:
            found.append((entry, "rank", rank))
        register = builder.REGISTER_FIXES.get(key)
        if register and entry.get("register") != register:
            found.append((entry, "register", register))
        elif key in builder.NO_REGISTER and "register" in entry:
            found.append((entry, "register", None))
        if entry["pos"] == "nom" and key[0] in builder.EITHER_GENDER and entry.get("gender") != "mf":
            found.append((entry, "gender", "mf"))
        elif entry["pos"] == "nom" and entry.get("gender") != gender:
            found.append((entry, "gender", gender))
        if key in builder.NO_REGION and "region" in entry:
            found.append((entry, "region", None))
        elif key in builder.FRANCE_ONLY and entry.get("region") != "fr":
            found.append((entry, "region", "fr"))
        elif key in builder.QUEBEC_ONLY and entry.get("region") != "qc":
            found.append((entry, "region", "qc"))
        if entry["pos"] == "nom" and entry.get("variants", []) != builder.VARIANTS.get(key[0], []):
            found.append((entry, "variants", builder.VARIANTS.get(key[0])))
        note = builder.grammar_note_text({**entry, "en": fix[:4] if fix else entry["en"]}, meanings)
        # A note written for a grammar word that has become a card of its own (« mille », the number) goes.
        current = entry.get("notes", "")
        notes = current if note and note in current else HOMOGRAPH_NOTE.sub("", current).strip()
        # A note from these tables is all the card says, but for a grammar word's: it takes the place of an older one.
        own_note = builder.CARD_NOTES.get(key) or builder.PLURAL_NOTES.get(key[0]) or builder.WARNING_NOTES.get(key[0])
        # A gloss stands in single quotes in every note.
        notes = re.sub("“([^”]*)”", r"'\1'", notes)
        notes = BARE_GENDER_NOTE.sub(lambda m: f"{m[1]}« {m[2].replace('’', chr(39))}{m[3]} » means '", notes)
        if own_note and own_note not in notes:
            notes = own_note
        # « For glasses, French uses the plural » is what the title says by itself.
        if not own_note and entry["pos"] == "nom" and key[0] in builder.PLURAL_TITLES:
            notes = ""
        if key[0] in builder.EITHER_GENDER:
            notes = OTHER_GENDER_NOTE.sub("", notes)
        if note and note not in notes:
            notes = f"{notes} {note}" if notes else note
        if notes != current:
            found.append((entry, "notes", notes or None))
        kept = [s for s in fixed_alternatives(entry, "synonyms") if keeps(entry, s, cards, forms)]
        kept = [labelled(entry, s, cards) for s in with_own(entry, "synonyms", kept)]
        if kept != entry.get("synonyms", []):
            found.append((entry, "synonyms", kept or None))
        kept = [labelled(entry, a, cards) for a in with_own(entry, "antonyms", fixed_alternatives(entry, "antonyms"))]
        if kept != entry.get("antonyms", []):
            found.append((entry, "antonyms", kept or None))
    return found


def main():
    check = "--check" in sys.argv[1:]
    data = json.loads(DECK.read_text(encoding="utf-8"))
    titles = "--titles" in sys.argv[1:]

    def wanted():
        return [f for f in differences(data["entries"]) if not titles or f[1] == "term"]

    found = wanted()
    if check:
        for entry, field, value in found:
            print(f"{entry['id']}: {field} is {entry.get(field)!r}, tools want {value!r}")
        return 1 if found else 0
    # The cards' own fields first, since a synonym takes its label from a card and keeps it. Then again until
    # nothing is left.
    applied = 0
    while found:
        found = [f for f in found if f[1] not in ("synonyms", "antonyms")] or found
        for entry, field, value in found:
            if value is None:
                del entry[field]
            else:
                entry[field] = value
        applied += len(found)
        found = wanted()
    data["license"] = builder.LICENSE
    DECK.write_text(json.dumps(data, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
    print(f"Applied {applied} fixes to {DECK}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
