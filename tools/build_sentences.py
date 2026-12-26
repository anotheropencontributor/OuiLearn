#!/usr/bin/env python3
# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
#
# Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
# the GPL allows.

"""Build app/src/main/assets/deck/sentences.json from the key phrases of each lesson and the right
examples of each Common mistake.

Each becomes a card of type "sentence", unlisted, so it stays out of new cards, Browse and the word
counts until the learner passes its lesson, or misses a drill of its mistake: the app then moves
those sentences to the front of the new cards (setting "Sentences as cards"). From there they are
reviewed in the one FSRS queue like any other card. The first tag says where a card comes from: the
lesson id, or "mistake:" and the mistake id.

A key phrase that is also the answer of one of its lesson's translate exercises takes that
exercise's accepted answers as synonyms, so a typed card counts them too, and so do the other orders
of its words that the lesson accepts, and the forms in
tools/sentence_address.tsv (the other "you"), tools/sentence_gender.tsv (said by or to a woman),
tools/sentence_numbers.tsv (figures and times said another way), and tools/sentence_wordings.tsv (the
same thing in other words, where no exercise asks for the phrase). A row of tools/accepted_answers.tsv
gives a card another English translation it takes without showing it.
A mistake's card has the wrong version in its note, after the example's own note, if it has one,
or else the mistake's summary.

IDs are "ls-<lesson>-<first words of the French>" and "mk-<mistake>-<first words>", so editing the
start of a sentence changes its ID: record the rename in ids.json.

    python3 tools/build_sentences.py VERSION
    python3 tools/build_sentences.py --check    # fails when sentences.json is out of date
"""
import json
import re
import sys
import unicodedata
from pathlib import Path

import apply_accepted_answers

ROOT = Path(__file__).resolve().parent.parent
DECK_DIR = ROOT / "app/src/main/assets/deck"
OUT = DECK_DIR / "sentences.json"
# The same sentence with the other "you" (tu or vous), where the English doesn't say which is meant,
# said by or to a woman, where it doesn't say who speaks or is spoken to, with its figures or time
# said another way, and in other words.
OTHER_FORMS = (ROOT / "tools/sentence_address.tsv", ROOT / "tools/sentence_gender.tsv", ROOT / "tools/sentence_numbers.tsv",
               ROOT / "tools/sentence_wordings.tsv")
SLUG_WORDS = 6
# The lessons whose phrases belong to one region or register, so the card says so.
REGION = {"b1-quebec": "qc", "b2-quebec-speech": "qc", "c1-slang": "fr"}
REGISTER = {"b1-quebec": "familier", "b2-quebec-speech": "familier", "b2-casual": "familier", "c1-slang": "populaire", "c2-older-french": "littéraire",
            "c2-one-phrase-words": "soutenu"}
# Phrases of those lessons that are less marked than the rest, and the familiar ones of other lessons.
PHRASE_REGISTER = {"ls-b1-quebec-on-va-magasiner-samedi": None, "ls-b1-quebec-bonne-fin-de-semaine": None,
                   "ls-c1-slang-c-est-ouf": "familier", "ls-c1-slang-il-est-relou-lui": "familier",
                   "ls-c1-slang-c-est-chelou-ce-truc": "familier", "ls-c1-slang-ca-me-saoule": "familier",
                   "ls-b2-body-idioms-arrete-tu-me-casses-les-pieds": "familier",
                   "ls-b2-food-idioms-monter-ce-meuble-ce-n-est": "familier",
                   "ls-b2-food-idioms-n-en-fais-pas-tout-un": "familier",
                   "ls-b2-food-idioms-il-ne-reste-qu-une-minute": "familier",
                   "ls-b2-food-idioms-il-faut-toujours-qu-elle-mette": "familier",
                   "ls-b2-weather-colour-idioms-prends-ton-temps-il-n-y": "familier",
                   "ls-b2-mood-idioms-j-ai-toujours-le-trac-avant": "familier",
                   "ls-b2-mood-idioms-j-en-ai-par-dessus-la": "familier",
                   "ls-b2-mood-idioms-il-a-pete-les-plombs-en": "familier",
                   "ls-b2-character-idioms-leur-fils-a-la-langue-bien": "familier",
                   "ls-b2-character-idioms-notre-voisin-c-est-une-bonne": "familier",
                   "ls-b2-work-money-idioms-pendant-que-je-travaille-il-se": "familier",
                   "ls-c1-adverb-phrases-ils-ont-debarque-chez-nous-a": "familier",
                   "ls-b2-work-money-idioms-ce-mois-ci-on-doit-se": "familier",
                   "ls-c1-news-idioms-on-l-accuse-d-avoir-retourne": "familier",
                   "ls-c1-number-idioms-on-se-voit-tous-les-trente": "familier",
                   "ls-c1-news-idioms-le-maire-a-voulu-remettre-les": "familier",
                   "ls-b1-coup-c-est-dur-mais-je-tiens": "familier",
                   "ls-b2-sound-native-le-golf-ce-n-est-pas": "familier",
                   "ls-b2-body-idioms-j-ai-pris-mon-courage-a": "familier",
                   "ls-c1-number-idioms-je-n-ai-fait-ni-une": "familier",
                   "ls-a1-messages-je-peux-pas-ce-soir": "familier",
                   "ls-b2-react-c-est-pas-vrai": "familier",
                   "ls-b2-anecdote-je-te-raconte-pas-la-tete": "familier",
                   "ls-b2-anecdote-il-m-est-arrive-un-truc": "familier",
                   "ls-b2-sound-native-ce-matin-j-ai-la-peche": "familier",
                   "ls-b2-sound-native-on-va-au-cine-ce-soir": "familier",
                   "ls-c1-irony-c-est-pas-faux": "familier",
                   "ls-c1-irony-c-est-pas-gagne": "familier",
                   "ls-c1-register-tu-me-reponds-hein": "familier",
                   "ls-c1-register-on-se-grouille-on-va-rater": "familier",
                   "ls-c1-register-j-ai-pas-un-rond": "familier",
                   "ls-c1-register-je-vous-saurais-gre-de-bien": "soutenu",
                   "ls-c1-register-il-est-decede-l-an-dernier": "soutenu"}
# Phrases built on a word of one region, in lessons that are for both.
PHRASE_REGION = {"ls-a2-celebrations-bonne-fete-julie": "qc",
                 "ls-b2-casual-on-bosse-demain": "fr", "ls-b2-casual-il-est-sympa-ton-pote": "fr",
                 "ls-b2-sound-native-ce-matin-j-ai-la-peche": "fr"}


def slug(text):
    plain = unicodedata.normalize("NFKD", text.lower()).encode("ascii", "ignore").decode()
    words = re.findall(r"[a-z0-9]+", plain)
    return "-".join(words[:SLUG_WORDS])


def unique(base, seen):
    eid, n = base, 2
    while eid in seen:
        eid, n = f"{base}-{n}", n + 1
    seen.add(eid)
    return eid


def other_forms():
    """Card id to the card's other forms: the other "you", the other gender, figures said another way, then other wordings (OTHER_FORMS)."""
    out = {}
    for path in OTHER_FORMS:
        for line in path.read_text(encoding="utf-8").splitlines():
            if line.strip() and not line.startswith("#"):
                eid, other = line.split("\t")
                out.setdefault(eid, []).append(other)
    return out


def with_other_forms(entry, forms):
    """Adds the card's other forms to its right answers, after the lesson's own."""
    others = [s["term"] for s in entry.get("synonyms", [])]
    others += [a for a in forms.get(entry["id"], []) if a != entry["term"] and a not in others]
    if not others:
        return entry
    # In the place the lesson's own synonyms take, before the notes and tags.
    out = {k: v for k, v in entry.items() if k != "synonyms"}
    keys = list(out)
    at = next(i for i, k in enumerate(keys) if k in ("notes", "tags"))
    items = list(out.items())
    items.insert(at, ("synonyms", [{"term": a} for a in others]))
    return dict(items)


def entries():
    forms = other_forms()
    lessons = json.loads((DECK_DIR / "lessons.json").read_text(encoding="utf-8"))["lessons"]
    mistakes = json.loads((DECK_DIR / "mistakes.json").read_text(encoding="utf-8"))["mistakes"]
    out, seen = [], set()
    for lesson in lessons:
        lid = lesson["id"]
        # A phrase may be a translate exercise's answer or one of the answers it accepts
        # (« remboursée » where the exercise asks for « remboursé »): either way the others count too.
        accepted = {}
        for ex in lesson.get("exercises", []):
            if ex["type"] == "translate":
                answers = [ex["answer"], *ex.get("accept", [])]
                for a in answers:
                    accepted.setdefault(a, []).extend(x for x in answers if x not in accepted[a])
        for phrase in lesson.get("phrases", []):
            eid = unique(f"ls-{lid}-{slug(phrase['fr'])}", seen)
            entry = {"id": eid, "type": "sentence", "level": lesson["level"], "term": phrase["fr"], "en": [phrase["en"]]}
            register = PHRASE_REGISTER.get(eid, REGISTER.get(lid))
            if register:
                entry["register"] = register
            region = PHRASE_REGION.get(eid, REGION.get(lid))
            if region:
                entry["region"] = region
            others = [a for a in accepted.get(phrase["fr"], []) if a != phrase["fr"]]
            others += [a for a in phrase.get("accept", []) if a not in others]
            if others:
                entry["synonyms"] = [{"term": a} for a in others]
            if phrase.get("note"):
                entry["notes"] = phrase["note"]
            entry["tags"] = [lid]
            entry["unlisted"] = True
            out.append(with_other_forms(entry, forms))
    for mistake in mistakes:
        mid = mistake["id"]
        for example in mistake.get("examples", []):
            eid = unique(f"mk-{mid}-{slug(example['right'])}", seen)
            out.append(with_other_forms({
                "id": eid,
                "type": "sentence",
                "level": mistake["level"],
                "term": example["right"],
                "en": [example["en"]],
                "notes": f"{example.get('note') or mistake['summary']} Not « {example['wrong']} »",
                "tags": [f"mistake:{mid}"],
                "unlisted": True,
            }, forms))
    unknown = set(forms) - {e["id"] for e in out}
    if unknown:
        sys.exit(f"tools/sentence_address.tsv, sentence_gender.tsv, or sentence_numbers.tsv names cards that don't exist: {', '.join(sorted(unknown))}")
    answers = {eid: listed for eid, listed in apply_accepted_answers.read_list().items() if eid.startswith(apply_accepted_answers.SENTENCES)}
    for entry in out:
        apply_accepted_answers.apply(entry, answers.get(entry["id"], []))
    if found := apply_accepted_answers.problems({e["id"]: e for e in out}, answers):
        sys.exit("\n".join(found))
    return out


def main(arg):
    current = json.loads(OUT.read_text(encoding="utf-8")) if OUT.exists() else None
    built = entries()
    if arg == "--check":
        if current is None or current["entries"] != built:
            sys.exit("sentences.json is out of date: run python3 tools/build_decks.py")
        return
    deck = {
        "id": "sentences",
        "version": int(arg),
        "name": "OuiLearn sentences from lessons and Common mistakes",
        "license": "CC BY-SA 4.0",
        "entries": built,
    }
    OUT.write_text(json.dumps(deck, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
    index_path = DECK_DIR / "index.json"
    index = json.loads(index_path.read_text(encoding="utf-8"))
    decks = [d for d in index["decks"] if d["id"] != "sentences"]
    decks.append({"id": "sentences", "file": "sentences.json", "version": int(arg)})
    index["decks"] = decks
    index_path.write_text(json.dumps(index, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
    print(f"{len(built)} sentences")


if __name__ == "__main__":
    main(sys.argv[1] if len(sys.argv) > 1 else "--check")
