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

"""Build app/src/main/assets/deck/lessons.json from the lessons in tools/lessons/.

Each level has its own file (a1.py … c1.py). A lesson's `words` name the deck entries it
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
import a1, a2, b1, b2, c1  # noqa: E402

LEVELS = (("A1", a1), ("A2", a2), ("B1", b1), ("B2", b2), ("C1", c1))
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
    for text in json.dumps(lesson, ensure_ascii=False).split('"'):
        if "  " in text or " ," in text:
            problems.append(f"{lid}: odd spacing in « {text} »")


def main(version):
    from lessons.related import RELATED
    situation_ids = {x["id"] for x in json.loads((DECK_DIR / "situations.json").read_text(encoding="utf-8"))["situations"]}
    mistake_ids = {x["id"] for x in json.loads((DECK_DIR / "mistakes.json").read_text(encoding="utf-8"))["mistakes"]}
    by_term, by_id = entries()
    lessons, problems, seen = [], [], set()
    for level, module in LEVELS:
        for lesson in module.LESSONS:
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
            check(lesson, problems)
            lessons.append(lesson)
    if problems:
        sys.exit("\n".join(problems))
    keys = ["id", "level", "title", "title_fr", "goal", "goal_fr", "tip", "words", "phrases", "sections", "dialogue", "exercises",
            "situations", "mistakes"]
    out = {"version": version, "lessons": [{k: l[k] for k in keys if l.get(k)} for l in lessons]}
    path = DECK_DIR / "lessons.json"
    path.write_text(json.dumps(out, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
    exercises = sum(len(l["exercises"]) for l in lessons)
    examples = sum(len(l["phrases"]) + len(l["dialogue"]) + sum(len(s["examples"]) for s in l["sections"]) for l in lessons)
    print(f"{len(lessons)} lessons, {examples} example sentences, {exercises} exercises -> {path}", file=sys.stderr)


if __name__ == "__main__":
    main(int(sys.argv[1]) if len(sys.argv) > 1 else 1)
