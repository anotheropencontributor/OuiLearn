#!/usr/bin/env python3
# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
#
# Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
# the GPL allows.

"""Builds app/src/main/assets/deck/reading.json from tools/reading/.

    python3 tools/build_reading.py VERSION

Originals are public-domain or openly licensed texts as published: literature in
tools/reading/originals.py and originals_more.py, philosophy, ethics and law in ideas.py, long
texts read a page at a time in long_reads.py, and texts of every kind by women writers in
originals_women.py. Retellings (retold.py, retold_more.py, retold_women.py) are simple versions
written for OuiLearn after public-domain stories; written texts (written.py, written_more.py) are
everyday and press texts and stories written for OuiLearn, and culture.py holds the texts on how people
live in France and Québec and what they grew up with. Every text carries its author, work, year and licence, and the app
shows them with the text. A text's questions sit with it under "questions", or, for the first
texts, in tools/reading/questions.py. tools/reading/glossary_cards.py names the card a glossary
word opens where the reader can't tell it from the meanings, and glossary_forms.py how the text
writes an entry that the reader can't find by its term.

A paragraph is (French, English) or (French, English, page): a page name starts a new page there,
for a long text read a page at a time ("" for a page with no name). A paragraph may end with
{"footnote": ...}, French shown in small type under it, such as the printed edition's own
translation of a line that isn't French. A question may add the page it is asked at the end of,
counted from 0.

An author's record, when a reader would want to know it, is one sentence in
tools/reading/authors.py, added at the end of the note of every text by that author after
"Author controversy:".
"""
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools" / "reading"))
from originals import ORIGINALS  # noqa: E402
from originals_more import MORE_ORIGINALS  # noqa: E402
from originals_women import WOMEN_ORIGINALS  # noqa: E402
from ideas import IDEAS  # noqa: E402
from long_reads import LONG_READS  # noqa: E402
from retold import RETOLD  # noqa: E402
from retold_more import MORE_RETOLD  # noqa: E402
from retold_women import WOMEN_RETOLD  # noqa: E402
from questions import QUESTIONS  # noqa: E402
from authors import CONTROVERSY  # noqa: E402
from glossary_cards import GLOSSARY_CARDS  # noqa: E402
from glossary_forms import GLOSSARY_FORMS  # noqa: E402
from topics import TOPICS  # noqa: E402
from written import WRITTEN  # noqa: E402
from written_more import MORE_WRITTEN  # noqa: E402
from culture import CULTURE_TEXTS  # noqa: E402

DECK_DIR = ROOT / "app/src/main/assets/deck"
LEVELS = ["A1", "A2", "B1", "B2", "C1", "C2"]
FORMS = ["fable", "tale", "story", "novel", "poem", "song", "play", "letter", "speech", "essay", "law", "press", "everyday"]
THEMES = ["literature", "ideas", "rights", "everyday", "culture"]
CULTURE = ["life", "classics"]
LICENCES = ["public-domain", "canada-federal-law", "licence-ouverte-2.0"]
REGIONS = ["fr", "qc"]


def words(text):
    return sum(1 for w in re.split(r"[\s'’]+", text) if any(c.isalpha() for c in w))


def minutes(n):
    return max(1, (n + 40) // 80)


def in_text(form, text):
    """Whether [form] stands in [text] as the reader finds it: whole words, a last « e » elided or not."""
    pattern = r"\s+".join(map(re.escape, form.replace("’", "'").split()))
    if pattern.endswith("e"):
        pattern = f"{pattern[:-1]}(e|(?='))"
    return re.search(rf"(?<!\w){pattern}(?!\w)", text.replace("’", "'"), re.IGNORECASE) is not None


def main(version):
    lesson_ids = {l["id"] for l in json.loads((DECK_DIR / "lessons.json").read_text(encoding="utf-8"))["lessons"]}
    card_ids = {
        e["id"]
        for name in ("core.json", "frequency.json", "topics.json")
        for e in json.loads((DECK_DIR / name).read_text(encoding="utf-8"))["entries"]
    }
    texts, problems, seen = [], [], set()
    sources = (
        ("retold", RETOLD + MORE_RETOLD + WOMEN_RETOLD),
        ("original", ORIGINALS + MORE_ORIGINALS + IDEAS + LONG_READS + WOMEN_ORIGINALS),
        ("written", WRITTEN + MORE_WRITTEN + CULTURE_TEXTS),
    )
    for kind, source in sources:
        for t in source:
            tid = t["id"]
            if tid in seen:
                problems.append(f"duplicate id {tid}")
            seen.add(tid)
            if t["level"] not in LEVELS:
                problems.append(f"{tid}: bad level")
            for key in ("title", "title_en", "author", "work", "year", "paragraphs"):
                if not t.get(key):
                    problems.append(f"{tid}: missing {key}")
            for lid in t.get("lessons", []):
                if lid not in lesson_ids:
                    problems.append(f"{tid}: unknown lesson {lid}")
            paragraphs = []
            for p in t["paragraphs"]:
                fr, en = p[0], p[1]
                extra = p[-1] if len(p) > 2 and isinstance(p[-1], dict) else {}
                page = p[2] if len(p) > 2 and isinstance(p[2], str) else None
                footnote = extra.get("footnote")
                if not fr.strip() or not en.strip() or set(extra) - {"footnote"} or footnote == "":
                    problems.append(f"{tid}: empty paragraph, or an unknown or empty extra in « {fr[:30]}… »")
                if fr.count("\n") != en.count("\n"):
                    problems.append(f"{tid}: French and English line counts differ in « {fr[:30]}… »")
                paragraphs.append({
                    "fr": fr, "en": en,
                    **({"page": page} if page is not None else {}),
                    **({"footnote": footnote} if footnote else {}),
                })
            starts = [i for i, p in enumerate(paragraphs) if i == 0 or "page" in p] + [len(paragraphs)]
            page_words = [sum(words(p["fr"]) for p in paragraphs[a:b]) for a, b in zip(starts, starts[1:])]
            if any(minutes(n) > 10 for n in page_words):
                problems.append(f"{tid}: a page takes more than 10 minutes; cut it into pages")
            questions = t.get("questions") or QUESTIONS.get(tid, [])
            pages = len(starts) - 1
            if not (t.get("culture") and not questions) and not 2 <= len(questions) <= max(3, 2 * pages):
                problems.append(f"{tid}: needs two or three questions (two a page for a long read)")
            if t.get("questions") and tid in QUESTIONS:
                problems.append(f"{tid}: questions both with the text and in tools/reading/questions.py")
            for q, q_en, choices, answer, why, *at in questions:
                if answer not in choices or len(set(choices)) != len(choices) or len(choices) < 3:
                    problems.append(f"{tid}: « {q} » needs three different choices, the answer among them")
                if not q_en.strip() or not why.strip():
                    problems.append(f"{tid}: « {q} » needs its English and a why")
                if at and not 0 <= at[0] < pages:
                    problems.append(f"{tid}: « {q} » is set at a page the text doesn't have")
            if kind == "original" and not t.get("edition") and not t.get("source"):
                problems.append(f"{tid}: an original needs the edition its text was checked against, or its source")
            form, theme = t.get("form", "story"), t.get("theme", "literature")
            licence, region = t.get("licence", "public-domain"), t.get("region")
            if form not in FORMS or theme not in THEMES or licence not in LICENCES or region not in REGIONS + [None]:
                problems.append(f"{tid}: unknown form, theme, licence or region")
            culture = t.get("culture")
            if (culture is not None) != (theme == "culture") or culture not in CULTURE + [None] or bool(culture) != bool(t.get("hook")):
                problems.append(f"{tid}: a culture text has the theme, a group, and a hook")
            cards = GLOSSARY_CARDS.get(tid, {})
            in_this_text = GLOSSARY_FORMS.get(tid, {})
            glossary = []
            for term, en in t.get("glossary", []):
                card = cards.get(term)
                if card and card not in card_ids:
                    problems.append(f"tools/reading/glossary_cards.py: {tid} « {term} » names {card}, which no deck has")
                for written in in_this_text.get(term, []):
                    if not any(in_text(written, line) for p in paragraphs for line in (p["fr"], p.get("footnote", ""))):
                        problems.append(f"tools/reading/glossary_forms.py: {tid} doesn't have « {written} » for « {term} »")
                glossary.append({
                    "term": term, "en": en,
                    **({"card": card} if card is not None else {}),
                    **({"forms": in_this_text[term]} if term in in_this_text else {}),
                })
            terms = {g["term"] for g in glossary}
            problems += [f"tools/reading/glossary_cards.py: {tid} has no glossary word « {term} »" for term in cards if term not in terms]
            problems += [f"tools/reading/glossary_forms.py: {tid} has no glossary word « {term} »" for term in in_this_text if term not in terms]
            note = t.get("note", "")
            controversy = CONTROVERSY.get(t["author"])
            if controversy:
                if "Author controversy" in note or controversy in note:
                    problems.append(f"{tid}: the author's record is in tools/reading/authors.py; take it out of the note")
                note = f"{note} Author controversy: {controversy}".strip()
            if licence == "licence-ouverte-2.0" and not t.get("source"):
                problems.append(f"{tid}: Licence Ouverte asks for the source and the date of its version")
            texts.append({
                "id": tid,
                "level": t["level"],
                "kind": kind,
                "title": t["title"],
                "title_en": t["title_en"],
                "author": t["author"],
                "work": t["work"],
                "year": t["year"],
                "form": form,
                "theme": theme,
                **({"region": region} if region else {}),
                **({"culture": culture, "hook": t["hook"]} if culture else {}),
                **({"licence": licence} if licence != "public-domain" else {}),
                **({"source": t["source"]} if t.get("source") else {}),
                **({"note": note} if note else {}),
                **({"edition": t["edition"]} if t.get("edition") else {}),
                "paragraphs": paragraphs,
                "glossary": glossary,
                "lessons": t.get("lessons", []),
                # Most texts are literature, so one with nothing else said of it links to arts and culture.
                "topics": TOPICS.get(t["id"], t.get("topics", ["culture"])),
                "questions": [
                    {"question": q, "question_en": q_en, "choices": choices, "answer": answer, "why": why,
                     **({"page": at[0]} if at else {})}
                    for q, q_en, choices, answer, why, *at in questions
                ],
            })
    problems += [f"tools/reading/topics.py: unknown text {tid}" for tid in TOPICS if tid not in seen]
    problems += [f"tools/reading/questions.py: unknown text {tid}" for tid in QUESTIONS if tid not in seen]
    problems += [f"tools/reading/glossary_cards.py: unknown text {tid}" for tid in GLOSSARY_CARDS if tid not in seen]
    problems += [f"tools/reading/glossary_forms.py: unknown text {tid}" for tid in GLOSSARY_FORMS if tid not in seen]
    authors = {t["author"] for t in texts}
    problems += [f"tools/reading/authors.py: no text by {a}" for a in CONTROVERSY if a not in authors]
    if problems:
        sys.exit("\n".join(problems))
    # The suggested path through a level: texts written or retold for learners first, then the
    # originals, each group shortest first, and long reads at the end, once the level is familiar.
    def path(t):
        paged = any("page" in p for p in t["paragraphs"][1:])
        return (LEVELS.index(t["level"]), paged, t["kind"] == "original", sum(words(p["fr"]) for p in t["paragraphs"]))
    texts.sort(key=path)
    path = DECK_DIR / "reading.json"
    path.write_text(json.dumps({"version": version, "texts": texts}, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
    print(f"{len(texts)} texts -> {path}", file=sys.stderr)


if __name__ == "__main__":
    main(int(sys.argv[1]) if len(sys.argv) > 1 else 1)
