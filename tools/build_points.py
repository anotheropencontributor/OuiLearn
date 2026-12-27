#!/usr/bin/env python3
# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
#
# Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
# the GPL allows.

"""Build app/src/main/assets/deck/points.json from the grammar points in tools/lessons/points.py.

It checks every lesson, mistake, and tense a point names, and that each lesson has one point or is
listed as having none. A point's level is the lowest of its lessons' levels, and the lessons that
touch on it go in the order of the library. Each quote must be in its reading text word for word, and
in one paragraph only, whose place in the text goes in the file so the app can open the text there.
It also notes the lessons whose title and goal already say the point, which the lesson list doesn't name
again: those that hold every word of its name, and those in SAID and SAID_FR.
Run it after build_lessons.py and build_reading.py.

    python3 tools/build_points.py VERSION
"""
import json
import re
import sys
import unicodedata
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DECK_DIR = ROOT / "app/src/main/assets/deck"
sys.path.insert(0, str(Path(__file__).resolve().parent))
from build_lessons import TENSES  # noqa: E402
from lessons.points import GROUPS, NO_POINT, SAID, SAID_FR  # noqa: E402

LEVELS = ["A1", "A2", "B1", "B2", "C1", "C2"]
# A row of the Grammar page on a small phone, at a large text size, has room for this many letters on one line.
LONGEST_NAME = 32
# Words of a name that say nothing by themselves.
SMALL_EN = set("a the and or of to in with for".split())
SMALL_FR = set("le la les l un une de du des d a au aux et ou".split())


def load(name):
    return json.loads((DECK_DIR / name).read_text(encoding="utf-8"))


def quoted(text, quote):
    """The numbers of the paragraphs of [text] that hold [quote], counted from 0 over the whole text."""
    return [i for i, p in enumerate(text["paragraphs"]) if quote in p["fr"]]


def words(text):
    plain = unicodedata.normalize("NFD", text.lower().replace("œ", "oe"))
    return re.findall(r"[a-z0-9]+", "".join(c for c in plain if not unicodedata.combining(c)))


def alike(a, b):
    """Whether two words are the same but for their ending: adding and add, passif and passive."""
    same = next((i for i, (x, y) in enumerate(zip(a, b)) if x != y), min(len(a), len(b)))
    return a == b or same >= max(3, min(len(a), len(b)) - 1, max(len(a), len(b)) - 3)


def says(text, name, small):
    """Whether [text] has every word of [name], leaving out the [small] ones."""
    there = words(text)
    return all(any(alike(word, w) for w in there) for word in words(name) if word not in small)


def main(version):
    entries = load("lessons.json")["lessons"]
    lessons = {x["id"]: x["level"] for x in entries}
    english = {x["id"]: f"{x['title']} {x['goal']}" for x in entries}
    french = {x["id"]: f"{x['title_fr']} {x['goal_fr']}" for x in entries}
    library = list(lessons)
    mistakes = {x["id"] for x in load("mistakes.json")["mistakes"]}
    texts = {x["id"]: x for x in load("reading.json")["texts"]}
    problems, points, taught = [], [], {}
    for group in GROUPS:
        for p in group["points"]:
            pid = p["id"]
            if pid in {q["id"] for q in points}:
                problems.append(f"duplicate point {pid}")
            for name in filter(None, (p["name"], p["name_en"])):
                if len(name) > LONGEST_NAME:
                    problems.append(f"{pid}: « {name} » is longer than {LONGEST_NAME} characters")
            if any(c in text for text in (p["name"], p["name_en"] or "", p["hint"] or "", *p["search"]) for c in "’—"):
                problems.append(f"{pid}: write straight apostrophes and no em dashes")
            if not p["hint"]:
                problems.append(f"{pid}: no hint")
            if not p["lessons"]:
                problems.append(f"{pid}: no lesson teaches it")
            places = [library.index(i) for i in p["lessons"] if i in lessons]
            if places != sorted(places):
                problems.append(f"{pid}: the lesson that comes first in the library goes first")
            for kind, ids, known in (("lesson", p["lessons"] + p["also"], lessons), ("mistake", p["mistakes"], mistakes), ("tense", p["tenses"], TENSES)):
                problems += [f"{pid}: unknown {kind} '{i}'" for i in ids if i not in known]
                problems += [f"{pid}: {kind} '{i}' twice" for i in sorted({i for i in ids if ids.count(i) > 1})]
            for lid in p["lessons"]:
                if lid in taught:
                    problems.append(f"{lid}: the lesson of two points, {taught[lid]} and {pid}")
                taught[lid] = pid
            also = sorted((i for i in p["also"] if i in lessons), key=library.index)
            quotes = []
            for tid, quote in p["texts"]:
                found = quoted(texts[tid], quote) if tid in texts else []
                if len(found) == 1:
                    quotes.append({"id": tid, "quote": quote, "paragraph": found[0]})
                else:
                    problems.append(f"{pid}: « {quote} » is in {len(found)} paragraphs of {tid}, not 1")
            said = {}
            for key, text, name, small, by_hand in (
                ("said", english, p["name_en"] or p["name"], SMALL_EN if p["name_en"] else SMALL_FR, SAID),
                ("said_fr", french, p["name"], SMALL_FR, SAID_FR),
            ):
                found = {i for i in p["lessons"] if i in lessons and says(text[i], name, small)}
                problems += [f"{key.upper()}: '{i}' has every word of « {name} », so it needn't be listed" for i in sorted(found & by_hand)]
                said[key] = [i for i in p["lessons"] if i in found or i in by_hand]
            levels = [LEVELS.index(texts[q["id"]]["level"]) for q in quotes]
            if levels != sorted(levels):
                problems.append(f"{pid}: the easiest text goes first")
            level = min((lessons[i] for i in p["lessons"] if i in lessons), key=LEVELS.index, default=None)
            out = {"id": pid, "group": group["id"], "level": level, **p, "also": also, **said, "texts": quotes}
            points.append({k: v for k, v in out.items() if v})
    for lid in lessons:
        if (lid in taught) == (lid in NO_POINT):
            problems.append(f"{lid}: must be in one point's lessons or in NO_POINT, in lessons/points.py")
    problems += [f"NO_POINT: unknown lesson '{lid}'" for lid in sorted(NO_POINT - lessons.keys())]
    problems += [f"{key}: no point has the lesson '{lid}'" for key, ids in (("SAID", SAID), ("SAID_FR", SAID_FR)) for lid in sorted(ids - taught.keys())]
    if problems:
        sys.exit("\n".join(problems))
    groups = [{k: g[k] for k in ("id", "title", "title_fr")} for g in GROUPS]
    path = DECK_DIR / "points.json"
    path.write_text(json.dumps({"version": version, "groups": groups, "points": points}, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
    print(f"{len(points)} grammar points for {len(taught)} lessons -> {path}", file=sys.stderr)


if __name__ == "__main__":
    main(int(sys.argv[1]) if len(sys.argv) > 1 else 1)
