#!/usr/bin/env python3
# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
#
# Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
# the GPL allows.

"""Build app/src/main/assets/deck/topics.json from tools/topics/data.py, words.tsv, and places.tsv.

Topic words that already exist in the core or frequency decks are referenced by
id, so a word is never learned twice. Everything else becomes a card in the
topics deck, which is only studied for the topics a learner has picked.

Run build_frequency_deck.py first if the frequency deck changed.
"""
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DECK_DIR = ROOT / "app/src/main/assets/deck"
WORDS = ROOT / "tools/topics/words.tsv"
PLACES = ROOT / "tools/topics/places.tsv"
PLACE_COLUMNS = ("region", "kind", "id", "term", "level", "gender", "where", "from", "also", "english", "note", "example",
                 "example_english")
sys.path.insert(0, str(Path(__file__).resolve().parent / "topics"))
from apply_unlisted import read_list  # noqa: E402
from build_countries import rows as countries  # noqa: E402
from data import TOPICS, W, X  # noqa: E402


ARTICLES = ("un ", "une ", "le ", "la ", "les ", "des ", "l'", "l’")


def bare(term):
    """Nouns are stored without their article, like the other decks; the gender tag carries it."""
    for article in ARTICLES:
        if term.lower().startswith(article):
            return term[len(article):]
    return term


def without_articles(entry):
    if not entry.get("gender"):
        return entry
    entry = dict(entry, term=bare(entry["term"]))
    for key in ("variants", "synonyms", "antonyms"):
        if key in entry:
            entry[key] = [dict(alt, term=bare(alt["term"])) for alt in entry[key]]
    return entry


LEVELS = {level: i for i, level in enumerate(("A1", "A2", "B1", "B2", "C1", "C2"))}


def load(name):
    return json.loads((DECK_DIR / name).read_text(encoding="utf-8"))["entries"]


def same_expression(term):
    """The parts of a term without brackets, a trailing preposition or qqn, or end punctuation, so
    « en avoir marre (de) », « poser un lapin à quelqu'un » and « bon appétit ! » are each found twice."""
    keys = set()
    for part in re.split(r"\s*/\s*", term.lower().replace("’", "'")):
        part = re.sub(r"\(.*?\)|\+.*$|[!?.…]", " ", part)
        part = re.sub(r"\b(qqn|qqch|quelqu'un|quelque chose)\b", " ", part)
        part = re.sub(r"\s+", " ", part).strip()
        part = re.sub(r" (de|d'|à|avec|que|qu'|pour)$", "", part)
        if part:
            keys.add(part)
    return keys


def places():
    lines = [line for line in PLACES.read_text(encoding="utf-8").splitlines() if line and not line.startswith("#")]
    return [dict(zip(PLACE_COLUMNS, line.split("\t"), strict=True)) for line in lines]


def place_card(row):
    """A place's card. The table gives how French says "in" and "from" it, and the rest follows."""
    names = [name.strip() for name in row["english"].split(";")]
    sentence = names[0].split(" (")[0]
    notes = [row["note"]] if row["note"] else []
    if row["where"]:
        examples = [X(f"Mon cousin vient {row['from']}.", f"My cousin is from {sentence}."),
                    X(f"Ma cousine habite {row['where']}.", f"My cousin lives {'on' if row['where'].startswith('sur ') else 'in'} {sentence}.")]
        notes.insert(0, f"« {row['where'][0].upper()}{row['where'][1:]} » is both {'on' if row['where'].startswith('sur ') else 'in'} and to {sentence}.")
    else:
        examples = [X(row["example"], row["example_english"])]
    return W(row["id"], row["term"], row["level"], [name.removeprefix("the ") for name in names], row["gender"] or None, "nom",
             examples, notes=" ".join(notes))


def is_name(term):
    return term[0].isupper()


def read_words(problems):
    """The ids each topic has besides those in data.py: the rows of words.tsv and countries.tsv."""
    more = {topic["id"]: [] for topic in TOPICS}
    for line in WORDS.read_text(encoding="utf-8").splitlines():
        if not line or line.startswith("#"):
            continue
        topic, entry_id = line.split("\t")[:2]
        if topic in more:
            more[topic].append(entry_id)
        else:
            problems.append(f"words.tsv: no topic {topic}")
    # Each country with its nationality after it, unless the nationality is only found by a search.
    unlisted = read_list()
    cards = dict.fromkeys(i for row in countries() for i in (row["id"], row["nationality_id"]) if i and i not in unlisted)
    more["countries"] += cards
    return more


def main(version):
    existing, by_id, expressions = {}, {}, {}
    for entry in load("core.json") + load("frequency.json"):
        by_id[entry["id"]] = entry
        existing.setdefault(entry["term"].lower(), []).append(entry)
    # The hand-written expressions are compared more loosely: the frequency deck has single words,
    # where « gauche (politique) » rightly stands apart from « gauche ».
    for entry in load("core.json"):
        for key in same_expression(entry["term"]):
            expressions.setdefault(key, entry["id"])

    next(topic for topic in TOPICS if topic["id"] == "places")["entries"][:0] = map(place_card, places())
    entries, topics, problems = [], [], []
    seen, unlisted = set(), read_list()
    # A topic can also list a card that another topic defines, by its tp- id.
    topic_entries = {entry["id"] for topic in TOPICS for entry in topic["entries"]}
    more = read_words(problems)
    for topic in TOPICS:
        ids = []
        for word in topic["words"].split():
            if word.startswith("#"):
                if word[1:] not in by_id and word[1:] not in topic_entries:
                    problems.append(f"{topic['id']}: no entry with id {word[1:]}")
                ids.append(word[1:])
                continue
            term, _, pos = word.partition(":")
            found = existing.get(term.lower(), [])
            if pos:
                found = [e for e in found if e.get("pos") == pos]
            # The easiest card wins, so heureux is happy and not "a happy person", and lire is to
            # read, not the lira. On a tie the noun wins. Add :nom, :verbe or :adjectif to choose.
            found.sort(key=lambda e: (e["id"].startswith("lx-"), LEVELS.get(e.get("level"), len(LEVELS)),
                                      e.get("pos") != "nom"))
            if not found:
                problems.append(f"{topic['id']}: '{word}' is not in core or frequency; add it to entries")
                continue
            ids.append(found[0]["id"])
        for entry in topic["entries"]:
            entry = without_articles(entry)
            if entry["id"] in seen:
                problems.append(f"duplicate id {entry['id']}")
            # Another part of speech is another word: the noun clocher beside the verb. So is a name: la Manche beside la manche.
            twins = [e for e in existing.get(entry["term"].lower(), []) if (not entry.get("pos") or e.get("pos") in (None, entry.get("pos")))
                     and is_name(e["term"]) == is_name(entry["term"])]
            if twins:
                problems.append(f"{topic['id']}: '{entry['term']}' already exists as {twins[0]['id']}; "
                                f"list it under words instead")
            for key in same_expression(entry["term"]) & expressions.keys():
                if entry.get("pos") and by_id[expressions[key]].get("pos") not in (None, entry["pos"]):
                    continue
                if is_name(entry["term"]) != is_name(by_id[expressions[key]]["term"]):
                    continue
                problems.append(f"{topic['id']}: '{entry['term']}' is already the core entry {expressions[key]}; "
                                f"list it under words as #{expressions[key]} instead")
            seen.add(entry["id"])
            entries.append(entry)
            ids.append(entry["id"])
        for word_id in more[topic["id"]]:
            if word_id not in by_id and word_id not in topic_entries:
                problems.append(f"{topic['id']}: no entry with id {word_id}")
            ids.append(word_id)
        for word_id in ids:
            if word_id in unlisted:
                problems.append(f"{topic['id']}: {word_id} is unlisted (tools/unlisted.tsv), so it can't be in a topic")
        for word_id in sorted({i for i in ids if ids.count(i) > 1}):
            problems.append(f"{topic['id']}: lists {word_id} twice")
        out = {"id": topic["id"], "title": topic["title"], "summary": topic["summary"], "entries": ids}
        for key in ("title_fr", "summary_fr"):
            if key in topic:
                out[key] = topic[key].replace(" :", "\u00a0:").replace(" ?", "\u00a0?")
        topics.append(out)

    if problems:
        sys.exit("\n".join(problems))

    deck = {
        "id": "topics",
        "version": version,
        "name": "Topics",
        "license": "CC BY-SA 4.0",
        "entries": entries,
        "topics": topics,
    }
    out = DECK_DIR / "topics.json"
    out.write_text(json.dumps(deck, ensure_ascii=False, indent=1), encoding="utf-8")
    print(f"{len(topics)} topics, {len(entries)} new entries, "
          f"{sum(len(t['entries']) for t in topics)} cards in total -> {out}", file=sys.stderr)


if __name__ == "__main__":
    main(int(sys.argv[1]) if len(sys.argv) > 1 else 1)
