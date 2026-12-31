#!/usr/bin/env python3
# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
#
# Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
# the GPL allows.

"""Writes docs/COURSE-ROUTINES.md, the file a teacher gives to an AI assistant with a course outline.

It has the instructions in tools/course_routines/instructions.md, then everything a routine can name:
the grammar points with their lessons and tenses, the tenses, the groups of small words and of tenses
to tell apart, topics, lessons, and texts, each by the name the app reads. They come from the app's own
content, so run this again when that changes.

    python3 tools/build_course_routines.py          # rewrite the file
    python3 tools/build_course_routines.py --check  # fail if it is out of date (CI)
"""
import html
import json
import re
import sys
import unicodedata
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DECK_DIR = ROOT / "app/src/main/assets/deck"
STRINGS = ROOT / "ui/src/commonMain/composeResources/values/strings.xml"
WORD_GROUPS = ROOT / "core/src/commonMain/kotlin/app/ouilearn/core/smallwords/SmallWords.kt"
TENSE_GROUPS = ROOT / "core/src/commonMain/kotlin/app/ouilearn/core/whichtense/WhichTense.kt"
CONJUGATOR = ROOT / "core/src/commonMain/kotlin/app/ouilearn/core/text/FrenchConjugator.kt"
INSTRUCTIONS = ROOT / "tools/course_routines/instructions.md"
OUTPUT = ROOT / "docs/COURSE-ROUTINES.md"

LEVELS = ["A1", "A2", "B1", "B2", "C1", "C2"]
REGIONS = {"qc": "Québec", "fr": "France"}
# Nearly every text would have this topic, so it says nothing.
COMMON_TOPIC = "culture"


def load(name):
    return json.loads((DECK_DIR / f"{name}.json").read_text(encoding="utf-8"))


def line(*parts):
    return "- " + " | ".join(part for part in parts if part)


def folded(text):
    return "".join(c for c in unicodedata.normalize("NFD", text.lower()) if not unicodedata.combining(c))


def points():
    data = load("points")
    out = [
        "## Grammar, and where it is taught",
        "",
        "Look here first for a point of grammar in the outline. Each line has the point, what it means, "
        "other names for it, its lessons, and its tenses.",
        "",
    ]
    for group in data["groups"]:
        out += [f"### {group['title']}", ""]
        for point in data["points"]:
            if point["group"] != group["id"]:
                continue
            name = point["name"] + (f" ({point['name_en']})" if point.get("name_en") else "")
            known = folded(f"{name} {point['hint']}")
            also = [word for word in point["search"] if folded(word) not in known]
            out.append(line(
                point["level"], name, point["hint"],
                "also: " + ", ".join(also) if also else "",
                "lesson " + ", ".join(point["lessons"]),
                "conjugation " + ", ".join(point["tenses"]) if point.get("tenses") else "",
            ))
        out.append("")
    return out


def said(name):
    """The English text of the string [name]."""
    strings = STRINGS.read_text(encoding="utf-8")
    return html.unescape(re.search(rf'<string name="{name}"[^>]*>([^<]*)<', strings).group(1))


def tenses():
    names = re.findall(r"^    ([A-Z]\w+),$", CONJUGATOR.read_text(encoding="utf-8").split("enum class VerbTense {")[1].split("}")[0], re.M)
    out = ["## Tenses, for `conjugation`", ""]
    for name in names:
        key = "tense_" + re.sub(r"(?<!^)([A-Z])", r"_\1", name).lower()
        out.append(line(f"`{name}`", said(key).lower(), said(key + "_hint")))
    return out + [""]


def small_words():
    groups = re.findall(r'^    [A-Z]\w+\("([a-z-]+)", Level\.(\w\d),', WORD_GROUPS.read_text(encoding="utf-8"), re.M)
    out = ["## Groups of small words, for `small words`", "", "Each has the level it starts at.", ""]
    for name, level in groups:
        key = "words_" + name.replace("-", "_")
        out.append(line(f"`{name}`", level, said(key), said(key + "_help")))
    return out + [""]


def tense_groups():
    source = TENSE_GROUPS.read_text(encoding="utf-8")
    groups = re.findall(r'^    (\w+)\("([a-z-]+)", Level\.(\w\d), TenseKind', source, re.M)
    examples = {name: f"*{fr}* ({en})" for name, fr, en in re.findall(r'^            (\w+) -> "([^"]+)" to "([^"]+)"', source, re.M)}
    out = ["## Groups of tenses to tell apart, for `which tense`", "", "Each has the level it starts at.", ""]
    for kotlin, name, level in groups:
        key = "which_tense_" + name.replace("-", "_").removeprefix("futur_" if kotlin == "ProcheSimple" else "")
        out.append(line(f"`{name}`", level, said(key), examples[kotlin]))
    return out + [""]


def topics():
    return ["## Topics, for `topic`", ""] + [line(f"`{t['id']}`", t["title"], t["summary"]) for t in load("topics")["topics"]] + [""]


def lessons():
    out = ["## Lessons, for `lesson`", "", "Each has its title and what it teaches. A lesson can hold more than its line says.", ""]
    for level in LEVELS:
        out += [f"### {level} lessons", ""]
        out += [line(f"`{x['id']}`", x["title"], x["goal"]) for x in load("lessons")["lessons"] if x["level"] == level]
        out.append("")
    return out


def words(text):
    """How many words [text] has, to the nearest ten."""
    count = sum(len(re.findall(r"[^\W\d_]+", p["fr"])) for p in text["paragraphs"])
    return round(count, -1)


def texts():
    out = [
        "## Texts, for `text`",
        "",
        "Each has its title, its author, and its number of words. Some name the topics they go with. "
        "“Retold” means a story told again in easier French.",
        "",
    ]
    for level in LEVELS:
        out += [f"### {level} texts", ""]
        for text in load("reading")["texts"]:
            if text["level"] != level:
                continue
            goes = [topic for topic in text.get("topics", []) if topic != COMMON_TOPIC]
            out.append(line(
                f"`{text['id']}`", text["title"],
                text["author"] + (", retold" if text["kind"] == "retold" else ""),
                str(words(text)), REGIONS.get(text.get("region"), ""), "about culture" if text.get("culture") else "",
                "goes with " + ", ".join(goes) if goes else "",
            ))
        out.append("")
    return out


def main() -> int:
    instructions = INSTRUCTIONS.read_text(encoding="utf-8").rstrip()
    made = "\n".join([instructions, "", *points(), *tenses(), *small_words(), *tense_groups(), *topics(), *lessons(), *texts()]).rstrip() + "\n"
    name = OUTPUT.relative_to(ROOT)
    if "--check" in sys.argv[1:]:
        if not OUTPUT.exists() or OUTPUT.read_text(encoding="utf-8") != made:
            print(f"::error title=Course routines::{name} is out of date. Run: python3 tools/build_course_routines.py")
            return 1
        print(f"{name} is up to date.")
        return 0
    OUTPUT.write_text(made, encoding="utf-8")
    print(f"Wrote {name}, {len(made):,} characters.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
