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

"""Builds app/src/main/assets/deck/reading.json from tools/reading/.

    python3 tools/build_reading.py VERSION

Originals (tools/reading/originals.py) are public-domain texts; retellings (tools/reading/retold.py)
are simple versions written for OuiLearn after public-domain stories. Every text carries its author,
work and year, and the app shows them with the text.
"""
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools" / "reading"))
from originals import ORIGINALS  # noqa: E402
from retold import RETOLD  # noqa: E402

DECK_DIR = ROOT / "app/src/main/assets/deck"
LEVELS = ["A1", "A2", "B1", "B2", "C1", "C2"]


def main(version):
    lesson_ids = {l["id"] for l in json.loads((DECK_DIR / "lessons.json").read_text(encoding="utf-8"))["lessons"]}
    texts, problems, seen = [], [], set()
    for kind, source in (("retold", RETOLD), ("original", ORIGINALS)):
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
            for fr, en in t["paragraphs"]:
                if not fr.strip() or not en.strip():
                    problems.append(f"{tid}: empty paragraph")
                if fr.count("\n") != en.count("\n"):
                    problems.append(f"{tid}: French and English line counts differ in « {fr[:30]}… »")
            if kind == "original" and not t.get("edition"):
                problems.append(f"{tid}: an original needs the edition its text was checked against")
            texts.append({
                "id": tid,
                "level": t["level"],
                "kind": kind,
                "title": t["title"],
                "title_en": t["title_en"],
                "author": t["author"],
                "work": t["work"],
                "year": t["year"],
                **({"note": t["note"]} if t.get("note") else {}),
                **({"edition": t["edition"]} if t.get("edition") else {}),
                **({"law": True} if t.get("law") else {}),
                "paragraphs": [{"fr": fr, "en": en} for fr, en in t["paragraphs"]],
                "glossary": [{"term": a, "en": b} for a, b in t.get("glossary", [])],
                "lessons": t.get("lessons", []),
                # Every text is literature, so it links to the arts and culture words; a text can add more.
                "topics": t.get("topics", ["culture"]),
            })
    if problems:
        sys.exit("\n".join(problems))
    texts.sort(key=lambda t: (LEVELS.index(t["level"]), t["kind"] != "retold"))
    path = DECK_DIR / "reading.json"
    path.write_text(json.dumps({"version": version, "texts": texts}, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
    print(f"{len(texts)} texts -> {path}", file=sys.stderr)


if __name__ == "__main__":
    main(int(sys.argv[1]) if len(sys.argv) > 1 else 1)
