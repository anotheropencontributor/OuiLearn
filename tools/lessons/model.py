# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
#
# Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
# the GPL allows.

"""Small helpers so lessons read like a script rather than nested JSON. See build_lessons.py."""


def lesson(id, title, title_fr, goal, goal_fr, tip, words, phrases, dialogue, exercises, more=()):
    return {
        "id": id,
        "title": title,
        "title_fr": title_fr,
        "goal": goal,
        "goal_fr": goal_fr,
        "tip": tip,
        "words": words,
        "phrases": [_line(p) for p in phrases],
        "dialogue": [{"speaker": speaker, **_line(line)} for speaker, *line in dialogue],
        "sections": list(more),
        "exercises": exercises,
    }


def section(title, title_fr, text, examples):
    """A further point of the lesson: a short explanation in English and its examples."""
    return {"title": title, "title_fr": title_fr, "text": text, "examples": [_line(e) for e in examples]}


def extend(lessons, extra):
    """Adds sections and exercises kept apart from the lesson they belong to, by lesson id."""
    by_id = {l["id"]: l for l in lessons}
    for lesson_id, (more, exercises) in extra.items():
        by_id[lesson_id]["sections"].extend(more)
        by_id[lesson_id]["exercises"].extend(exercises)
    return lessons


def _line(p):
    """French, English, then a note or a list of the other right orders of the French words, or both."""
    fr, en, *rest = p
    out = {"fr": fr, "en": en}
    for extra in rest:
        out["note" if isinstance(extra, str) else "accept"] = extra
    return out


def gap(fr, en, choices, answer, why, accept=()):
    """A French sentence with ___ where the answer goes; en is the whole sentence in English.

    accept lists other words that fit, for a learner who types the gap. None of them is a choice.
    """
    out = {"type": "gap", "fr": fr, "en": en, "choices": choices, "answer": answer, "why": why}
    if accept:
        out["accept"] = list(accept)
    return out


def reply(line, line_en, choices, answer, en, why):
    """Someone says line; pick the best answer. en is the answer in English."""
    return {"type": "reply", "line": line, "line_en": line_en, "choices": choices, "answer": answer, "en": en, "why": why}


def build(answer, en, extra=(), why=None, accept=()):
    """Put the words of answer in order. extra are words that don't belong, accept other right orders."""
    out = {"type": "build", "en": en, "answer": answer}
    if accept:
        out["accept"] = list(accept)
    if extra:
        out["extra"] = list(extra)
    if why:
        out["why"] = why
    return out


def translate(en, answer, accept=(), why=None):
    """Type the French for en."""
    out = {"type": "translate", "en": en, "answer": answer}
    if accept:
        out["accept"] = list(accept)
    if why:
        out["why"] = why
    return out
