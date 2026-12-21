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
(NO_REGISTER, REGISTER_FIXES, NO_REGION, FRANCE_ONLY, QUEBEC_ONLY), the genders in EITHER_GENDER and
USUAL_GENDER, the spellings in SPELLINGS, the notes on cards spelled like a grammar word, and its
synonym rules. Ids, levels and everything else stay. Run it after every build, once the levels,
unlisted marks and feminines are in, since the synonym rules read them (MAINTAINING.md lists the
order).

On A1 to B2 cards a one-word synonym stays only when it is a listed card of its own or a form of
this card (« amie » on « ami », which has no card of its own), and slang
synonyms go from cards that have no label: Wiktionary gathers synonyms from every sense of a word,
so these cards listed rare slang (« artiche » for « argent ») and misspellings (« incrédible »).
Typed answers accept synonyms, so a wrong one marks a wrong answer right. Synonyms from a sense
the card doesn't teach (« falloir » for « prendre ») are dropped by hand in SYNONYM_FIXES, and so
are wrong opposites (« prêter » for « louer »). A word given there instead of None takes the place of
the synonym or opposite.

Usage:
  python3 tools/apply_frequency_fixes.py          # rewrite frequency.json
  python3 tools/apply_frequency_fixes.py --check  # list cards that differ, exit 1 if any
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
    return term


def own_forms():
    """Form -> card ids, from forms.json: « amie » is a form of the card « ami »."""
    forms = json.loads((builder.DECK_DIR / "forms.json").read_text(encoding="utf-8"))["forms"]
    return {form: {i.lstrip("*") for i in ids} for form, ids in forms.items()}


def listed_cards(frequency):
    cards = {}
    others = [json.loads((builder.DECK_DIR / name).read_text(encoding="utf-8"))["entries"] for name in ("core.json", "topics.json")]
    for entry in frequency + [e for deck in others for e in deck]:
        if not entry.get("unlisted") and entry.get("type") != "sentence":
            cards.setdefault(entry["term"].lower(), []).append(entry)
    return cards


def fixed_alternatives(entry, field):
    """The card's synonyms or antonyms once SYNONYM_FIXES has dropped or replaced some. A replacement takes
    the place of the word it replaces, unless the card has it already."""
    fixed, seen = [], {alternative["term"] for alternative in entry[field]} | {entry["term"], lemma(entry)}
    for alternative in entry[field]:
        wanted = builder.SYNONYM_FIXES.get((lemma(entry), alternative["term"]), alternative)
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
    # Labelled by hand as one region's word (« sécheuse » on « sèche-linge »), which the card should name.
    if (builder.SYNONYM_FIXES.get((lemma(entry), synonym["term"])) or {}).get("region"):
        return True
    others = cards.get(synonym["term"].lower(), [])
    if not entry.get("register") and (synonym.get("register") in SLANG or any(o.get("register") in SLANG for o in others)):
        return False
    return bool(others) or " " in synonym["term"] or entry["id"] in forms.get(synonym["term"].lower(), ())


# The notes builder.grammar_note_text writes, each ending the card's note.
HOMOGRAPH_NOTE = re.compile(r"\s*(Also the (grammar word|number) « [^»]+ »: |With a noun or a pronoun after it, « [^»]+ » is the grammar word: ).*?\.$")

# The note build_frequency_deck.other_note writes. A card marked m./f. has both words in its meanings.
OTHER_GENDER_NOTE = re.compile(r"^Also (feminine|masculine): [^.]*”\.\s*")


def differences(entries):
    """(entry, field, wanted value) for every card the fixes would change; None removes the field."""
    found = []
    cards = listed_cards(entries)
    forms = own_forms()
    meanings = builder.grammar_meanings()
    for entry in entries:
        key = (lemma(entry), entry["pos"])
        spelling = builder.SPELLINGS.get(key[0], entry["term"])
        if entry["term"] != spelling:
            found.append((entry, "term", spelling))
        fix = builder.FIXES.get(key)
        if fix and entry["en"] != fix[:4]:
            found.append((entry, "en", fix[:4]))
        register = builder.REGISTER_FIXES.get(key)
        if register and entry.get("register") != register:
            found.append((entry, "register", register))
        elif key in builder.NO_REGISTER and "register" in entry:
            found.append((entry, "register", None))
        if entry["pos"] == "nom" and key[0] in builder.EITHER_GENDER and entry.get("gender") != "mf":
            found.append((entry, "gender", "mf"))
        elif entry["pos"] == "nom" and entry.get("gender") != builder.USUAL_GENDER.get(key[0], entry.get("gender")):
            found.append((entry, "gender", builder.USUAL_GENDER[key[0]]))
        if key in builder.NO_REGION and "region" in entry:
            found.append((entry, "region", None))
        elif key in builder.FRANCE_ONLY and entry.get("region") != "fr":
            found.append((entry, "region", "fr"))
        elif key in builder.QUEBEC_ONLY and entry.get("region") != "qc":
            found.append((entry, "region", "qc"))
        note = builder.grammar_note_text({**entry, "en": fix[:4] if fix else entry["en"]}, meanings)
        # A note written for a grammar word that has become a card of its own (« mille », the number) goes.
        current = entry.get("notes", "")
        notes = current if note and note in current else HOMOGRAPH_NOTE.sub("", current).strip()
        if key[0] in builder.EITHER_GENDER:
            notes = OTHER_GENDER_NOTE.sub("", notes)
        if note and note not in notes:
            notes = f"{notes} {note}" if notes else note
        if notes != current:
            found.append((entry, "notes", notes or None))
        if "synonyms" in entry:
            kept = [s for s in fixed_alternatives(entry, "synonyms") if keeps(entry, s, cards, forms)]
            if kept != entry["synonyms"]:
                found.append((entry, "synonyms", kept or None))
        if "antonyms" in entry:
            kept = fixed_alternatives(entry, "antonyms")
            if kept != entry["antonyms"]:
                found.append((entry, "antonyms", kept or None))
    return found


def main():
    check = "--check" in sys.argv[1:]
    data = json.loads(DECK.read_text(encoding="utf-8"))
    found = differences(data["entries"])
    if check:
        for entry, field, value in found:
            print(f"{entry['id']}: {field} is {entry.get(field)!r}, tools want {value!r}")
        return 1 if found else 0
    for entry, field, value in found:
        if value is None:
            del entry[field]
        else:
            entry[field] = value
    DECK.write_text(json.dumps(data, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
    print(f"Applied {len(found)} fixes to {DECK}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
