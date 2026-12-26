#!/usr/bin/env python3
# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
#
# Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
# the GPL allows.

"""Build app/src/main/assets/deck/lessons.json from the lessons in tools/lessons/.

Each level has its own file (a1.py … c2.py). A lesson's `words` name the deck entries it
practises, by term as in build_topics.py (add :nom, :verbe… to pick a part of speech, or #id).
They are resolved to ids here, so the app can tell how many of them a learner already knows
and offer to add the rest to their new cards. Only the core and frequency decks are used,
because topic cards are only studied when their topic is focused.

    python3 tools/build_lessons.py VERSION
"""
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DECK_DIR = ROOT / "app/src/main/assets/deck"
sys.path.insert(0, str(Path(__file__).resolve().parent / "lessons"))
import a1, a2, b1, b2, c1, c2, grammar  # noqa: E402

LEVELS = (("A1", a1), ("A2", a2), ("B1", b1), ("B2", b2), ("C1", c1), ("C2", c2))
GAP = "___"


def entries():
    by_term, by_id = {}, {}
    for name in ("core.json", "frequency.json"):
        for e in json.loads((DECK_DIR / name).read_text(encoding="utf-8"))["entries"]:
            by_id[e["id"]] = e
            by_term.setdefault(e["term"].lower(), []).append(e)
    return by_term, by_id


def resolve(word, by_term, by_id):
    if word.startswith("#"):
        return word[1:] if word[1:] in by_id else None
    term, _, pos = word.partition(":")
    found = by_term.get(term.lower(), [])
    if pos:
        found = [e for e in found if e.get("pos") == pos]
    # Hand-written entries first, then the most frequent sense.
    found = sorted(found, key=lambda e: (e["id"].startswith("lx-"), e.get("rank", 0)))
    return found[0]["id"] if found else None


def reorders(sentence, other):
    """Whether other is another order of the words of sentence."""
    words, others = (s.rstrip(" ?!.…").split() for s in (sentence, other))
    return words != others and sorted(words) == sorted(others)


def check(lesson, problems):
    lid = lesson["id"]
    for ex in lesson["exercises"]:
        kind = ex["type"]
        if kind in ("gap", "reply"):
            if ex["answer"] not in ex["choices"] or len(set(ex["choices"])) != len(ex["choices"]):
                problems.append(f"{lid}: choices must hold the answer once: {ex}")
            if not ex.get("why"):
                problems.append(f"{lid}: a choice exercise needs a why: {ex}")
        if kind == "gap" and ex["fr"].count(GAP) != 1:
            problems.append(f"{lid}: a gap needs exactly one {GAP}: {ex['fr']}")
        if kind == "build" and len(ex["answer"].split()) < 2:
            problems.append(f"{lid}: a sentence to build needs at least two words: {ex['answer']}")
        for other in ex.get("accept", []):
            if kind == "gap" and other in ex["choices"]:
                problems.append(f"{lid}: « {other} » is a choice, so it can't be accepted too: {ex['fr']}")
            if kind == "build" and not reorders(ex["answer"], other):
                problems.append(f"{lid}: another order must have the same words as « {ex['answer']} »: « {other} »")
    orders = {}
    for line in [*lesson["phrases"], *(e for s in lesson["sections"] for e in s["examples"]), *lesson["dialogue"]]:
        accept = line.get("accept", [])
        for other in accept:
            if not reorders(line["fr"], other):
                problems.append(f"{lid}: another order must have the same words as « {line['fr']} »: « {other} »")
        # Practise again asks for a line once, however often the lesson shows it.
        if orders.setdefault(line["fr"], accept) != accept:
            problems.append(f"{lid}: « {line['fr']} » is there twice, with different orders")
    for text in json.dumps(lesson, ensure_ascii=False).split('"'):
        if "  " in text or " ," in text:
            problems.append(f"{lid}: odd spacing in « {text} »")


TENSES = {"Present", "PasseCompose", "Imparfait", "FuturProche", "FuturSimple", "PlusQueParfait", "Conditionnel", "ConditionnelPasse",
          "FuturAnterieur", "Subjonctif", "SubjonctifPasse", "Imperatif", "PasseRecent", "PasseSimple", "PasseAnterieur", "SubjonctifImparfait",
          "SubjonctifPlusQueParfait"}
# The trainer each phrase card type belongs to, as the app's PhraseKind does it.
TRAINERS = {"expression": "expressions", "idiom": "expressions", "construction": "constructions", "connector": "linking"}


# A lesson leads to a family of expressions when it teaches at least this many of them.
MIN_OF_FAMILY = 2


def practice(lid, phrase_cards, topic_ids, grammar_terms, problems):
    """The lesson's "Practise it" links and the grammar words it teaches, from lessons/practice.py."""
    from lessons import practice as p
    out = {}
    tenses = p.TENSES.get(lid, [])
    for t in tenses:
        if t not in TENSES:
            problems.append(f"{lid}: unknown tense '{t}' in lessons/practice.py")
    if tenses:
        out["tenses"] = list(tenses)
    if lid in p.GENDER:
        out["gender"] = True
    for term in p.PHRASES.get(lid, []):
        found = phrase_cards.get(term)
        if not found:
            problems.append(f"{lid}: '{term}' is not an expression, construction or linking word card in core.json")
        for card in found or []:
            ids = out.setdefault(TRAINERS[card["type"]], [])
            if card["id"] not in ids:
                ids.append(card["id"])
    for trainer in TRAINERS.values():
        if 0 < len(out.get(trainer, [])) < p.MIN_PHRASES:
            problems.append(f"{lid}: only {len(out[trainer])} {trainer} card(s); a trainer link needs {p.MIN_PHRASES}")
    for tid in p.TOPICS.get(lid, []):
        if tid not in topic_ids:
            problems.append(f"{lid}: unknown topic '{tid}'")
    if p.TOPICS.get(lid):
        out["topics"] = list(p.TOPICS[lid])
    teaches = p.TEACHES.get(lid, [])
    for term in teaches:
        if term not in grammar_terms:
            problems.append(f"{lid}: '{term}' is not a word in grammar.json")
    return out, list(teaches)


def library(level, module, before, problems):
    """A level's lessons in library order: its own, then the grammar lessons, except those order.py places."""
    lessons = list(module.LESSONS)
    for lesson in grammar.LESSONS[level]:
        target = before.get(lesson["id"])
        at = next((i for i, l in enumerate(lessons) if l["id"] == target), None) if target else len(lessons)
        if at is None:
            problems.append(f"lessons/order.py: {lesson['id']} goes before '{target}', which is not a lesson of {level}")
            at = len(lessons)
        lessons.insert(at, lesson)
    return lessons


def main(version):
    from lessons import practice as p
    from lessons.order import AFTER, BEFORE
    from lessons.related import FAMILIES, RELATED
    situation_ids = {x["id"] for x in json.loads((DECK_DIR / "situations.json").read_text(encoding="utf-8"))["situations"]}
    mistake_ids = {x["id"] for x in json.loads((DECK_DIR / "mistakes.json").read_text(encoding="utf-8"))["mistakes"]}
    by_term, by_id = entries()
    phrase_cards = {}
    for e in json.loads((DECK_DIR / "core.json").read_text(encoding="utf-8"))["entries"]:
        if e.get("type") in TRAINERS:
            phrase_cards.setdefault(e["term"], []).append(e)
    topic_ids = {t["id"] for t in json.loads((DECK_DIR / "topics.json").read_text(encoding="utf-8"))["topics"]}
    grammar_terms = {w["term"] for w in json.loads((DECK_DIR / "grammar.json").read_text(encoding="utf-8"))["words"]}
    families = {}
    for deck in ("core", "topics"):
        for e in json.loads((DECK_DIR / f"{deck}.json").read_text(encoding="utf-8"))["entries"]:
            for tag in e.get("tags", []):
                families.setdefault(tag, set()).add(e["id"])
    lessons, problems, seen = [], [], set()
    for level, module in LEVELS:
        for lesson in library(level, module, BEFORE, problems):
            lesson = dict(lesson, level=level)
            if lesson["id"] in seen:
                problems.append(f"duplicate lesson id {lesson['id']}")
            seen.add(lesson["id"])
            ids = []
            for word in lesson["words"].split():
                found = resolve(word, by_term, by_id)
                if found is None:
                    problems.append(f"{lesson['id']}: '{word}' is not in the core or frequency deck")
                elif found not in ids:
                    ids.append(found)
            lesson["words"] = ids
            situations, mistakes = RELATED.get(lesson["id"], ([], []))
            if lesson["id"] not in RELATED:
                problems.append(f"{lesson['id']}: missing from lessons/related.py")
            for sid in situations:
                if sid not in situation_ids:
                    problems.append(f"{lesson['id']}: unknown situation '{sid}'")
            for mid in mistakes:
                if mid not in mistake_ids:
                    problems.append(f"{lesson['id']}: unknown mistake '{mid}'")
            lesson["situations"], lesson["mistakes"] = list(situations), list(mistakes)
            lesson["families"] = list(FAMILIES.get(lesson["id"], []))
            lesson["after"] = list(AFTER.get(lesson["id"], []))
            for before in lesson["after"]:
                if before not in seen or before == lesson["id"]:
                    problems.append(f"{lesson['id']}: '{before}' must be a lesson earlier in the library")
            lesson["practice"], lesson["teaches"] = practice(lesson["id"], phrase_cards, topic_ids, grammar_terms, problems)
            taught = set(lesson["words"]) | {card for cards in lesson["practice"].values() if isinstance(cards, list) for card in cards}
            for family in lesson["families"]:
                if len(taught & families.get(family, set())) < MIN_OF_FAMILY:
                    problems.append(f"{lesson['id']}: teaches fewer than {MIN_OF_FAMILY} of the family '{family}'")
            check(lesson, problems)
            lessons.append(lesson)
    grammar_ids = {l["id"] for level in grammar.LESSONS.values() for l in level}
    for lid in BEFORE:
        if lid in seen and lid not in grammar_ids:
            problems.append(f"lessons/order.py: BEFORE only places grammar lessons, and {lid} is not one")
    for name, table in (("order.py", {**AFTER, **BEFORE}), ("related.py", FAMILIES), ("practice.py", {**p.TENSES, **p.PHRASES, **p.TOPICS, **p.TEACHES, **dict.fromkeys(p.GENDER)})):
        for lid in table:
            if lid not in seen:
                problems.append(f"lessons/{name}: unknown lesson '{lid}'")
    if problems:
        sys.exit("\n".join(problems))
    keys = ["id", "level", "title", "title_fr", "goal", "goal_fr", "tip", "words", "phrases", "sections", "dialogue", "exercises",
            "situations", "mistakes", "families", "after", "practice", "teaches"]
    out = {"version": version, "lessons": [{k: l[k] for k in keys if l.get(k)} for l in lessons]}
    path = DECK_DIR / "lessons.json"
    path.write_text(json.dumps(out, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
    exercises = sum(len(l["exercises"]) for l in lessons)
    examples = sum(len(l["phrases"]) + len(l["dialogue"]) + sum(len(s["examples"]) for s in l["sections"]) for l in lessons)
    print(f"{len(lessons)} lessons, {examples} example sentences, {exercises} exercises -> {path}", file=sys.stderr)


if __name__ == "__main__":
    main(int(sys.argv[1]) if len(sys.argv) > 1 else 1)
