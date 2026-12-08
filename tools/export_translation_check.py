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

"""Exports OuiLearn's hand-written French and English text as two PDFs with matching ids.

Run each PDF through a translator and compare item by item: the same id in both files is the
same piece of content. Only text that exists in both languages is included. Explanations,
notes and drill reasons are written in English only, so they aren't here.

    python3 tools/export_translation_check.py OUT_DIR
    python3 tools/export_translation_check.py --lessons OUT_DIR [VERSION]

With --lessons it exports only the Say it lessons (titles, goals, key phrases, section titles and
examples, conversations and exercise sentences) and the interface text that goes with them, to
ouilearn-lessons[-vVERSION]-english.pdf and -french.pdf. The tips and explanations inside lessons
are written in English only, so they aren't included.

    python3 tools/export_translation_check.py --quebec OUT_DIR

With --quebec it exports everything specific to Québec French, for a check with a French (Canada)
translator, to ouilearn-quebec-english.pdf and -french.pdf: Québec cards and the Québec forms of
other cards with their examples, cards whose notes or meanings mention Québec, the Québec lesson,
Québec alternatives in other lessons and in Common mistakes, and the interface text that differs in
Québec French. Notes are in English only, so for a note the French item lists the French words it
quotes, to compare with what the note says about them.
"""
import json
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

from reportlab.lib.pagesizes import A4
from reportlab.lib.styles import ParagraphStyle
from reportlab.lib.units import mm
from reportlab.pdfbase import pdfmetrics
from reportlab.pdfbase.ttfonts import TTFont
from reportlab.platypus import Paragraph, SimpleDocTemplate, Spacer, KeepTogether

ROOT = Path(__file__).resolve().parent.parent
DECK = ROOT / "app/src/main/assets/deck"
RES = ROOT / "app/src/main/res"


def load(name):
    return json.loads((DECK / name).read_text(encoding="utf-8"))


def joined(values):
    return " / ".join(values)


def article(term, gender):
    first = term[:1].lower()
    if first and first in "aeiouyhàâéèêëîïôûü":
        return ("un " if gender == "m" else "une ") + term
    return ("le " if gender == "m" else "la ") + term


def sections():
    """Yields (section title, [(id, french, english)])."""
    # Words, expressions and idioms written for OuiLearn.
    for deck, prefix, title in (("core.json", "C", "Core expressions, idioms and constructions"),
                                ("topics.json", "T", "Topic cards")):
        items = []
        for n, e in enumerate(load(deck)["entries"], 1):
            fr = article(e["term"], e["gender"]) if e.get("gender") in ("m", "f") else e["term"]
            items.append((f"{prefix}{n:03d}", fr, joined(e["en"])))
            for k, ex in enumerate(e.get("examples", []), 1):
                items.append((f"{prefix}{n:03d}.{k}", ex["fr"], ex["en"]))
        yield title, items

    topics = load("topics.json")["topics"]
    items = []
    for n, t in enumerate(topics, 1):
        items.append((f"TP{n:02d}", t.get("title_fr", ""), t["title"]))
        if t.get("summary_fr"):
            items.append((f"TP{n:02d}.s", t["summary_fr"], t["summary"]))
    yield "Topic names", items

    situations = load("situations.json")
    items = [(f"SG{n:02d}", g["title_fr"], g["title"]) for n, g in enumerate(situations["groups"], 1)]
    for n, s in enumerate(situations["situations"], 1):
        items.append((f"S{n:02d}", s["title_fr"], s["title"]))
        items.append((f"S{n:02d}.p", s["prompt_fr"], s["prompt"]))
    yield "Say it situations", items

    items = []
    for n, m in enumerate(load("mistakes.json")["mistakes"], 1):
        for k, ex in enumerate(m.get("examples", []), 1):
            items.append((f"M{n:02d}.e{k}", ex["right"], ex["en"]))
        for k, d in enumerate(m.get("drills", []), 1):
            if d.get("en"):
                items.append((f"M{n:02d}.d{k}", d["prompt"], d["en"]))
    yield "Common mistakes: examples and drills", items

    gender = load("gender.json")
    items = []
    n = 0
    for rule in gender["endings"]:
        for x in rule["exceptions"]:
            n += 1
            items.append((f"G{n:02d}", article(x["term"], x["gender"]), x["en"]))
            items.append((f"G{n:02d}.d", x["fr"], x["en"]))
    for k, d in enumerate(gender["doubles"], 1):
        items.append((f"GD{k:02d}.m", f"le {d['term']}: {d['masculine']['fr']}", d["masculine"]["en"]))
        items.append((f"GD{k:02d}.f", f"la {d['term']}: {d['feminine']['fr']}", d["feminine"]["en"]))
    yield "Le or la: exceptions and words that change meaning", items

    yield "App interface", interface()


LESSON_UI = ("sayit_tab_", "lessons_", "lesson_", "settings_lesson_rewards", "today_lesson", "today_easier",
             "pick_", "tour_more_body", "settings_folder_study", "nav_phrasebook", "settings_mark_words", "word_",
             "links_", "info_", "reading_")


def lesson_sections():
    """Yields (section title, [(id, french, english)]) for lessons.json, one section per level."""
    lessons = load("lessons.json")["lessons"]
    for level in ("A1", "A2", "B1", "B2", "C1"):
        items = []
        for les in (x for x in lessons if x["level"] == level):
            lid = les["id"]
            items.append((f"{lid}", les["title_fr"], les["title"]))
            items.append((f"{lid}.goal", les["goal_fr"], les["goal"]))
            for k, ph in enumerate(les["phrases"], 1):
                items.append((f"{lid}.p{k}", ph["fr"], ph["en"]))
            for k, sec in enumerate(les["sections"], 1):
                items.append((f"{lid}.s{k}", sec["title_fr"], sec["title"]))
                for j, ex in enumerate(sec["examples"], 1):
                    items.append((f"{lid}.s{k}.{j}", ex["fr"], ex["en"]))
            for k, line in enumerate(les["dialogue"], 1):
                items.append((f"{lid}.c{k}", line["fr"], line["en"]))
            for k, ex in enumerate(les["exercises"], 1):
                if ex["type"] == "gap":
                    items.append((f"{lid}.x{k}", ex["fr"].replace("___", ex["answer"]), ex["en"]))
                elif ex["type"] == "reply":
                    items.append((f"{lid}.x{k}a", ex["line"], ex["line_en"]))
                    items.append((f"{lid}.x{k}b", ex["answer"], ex["en"]))
                else:
                    items.append((f"{lid}.x{k}", ex["answer"], ex["en"]))
        yield f"Lessons, level {level}", items
    items = []
    for t in load("reading.json")["texts"]:
        tid = f"R-{t['id']}"
        items.append((tid, t["title"], t["title_en"]))
        for k, p in enumerate(t["paragraphs"], 1):
            items.append((f"{tid}.{k}", p["fr"], p["en"]))
        for k, g in enumerate(t["glossary"], 1):
            items.append((f"{tid}.g{k}", g["term"], g["en"]))
    yield "Reading: stories and poems", items
    topic = next(t for t in load("topics.json")["topics"] if t["id"] == "culture")
    entries = {e["id"]: e for e in load("topics.json")["entries"]}
    items = []
    for n, eid in enumerate((e for e in topic["entries"] if e in entries), 1):
        e = entries[eid]
        items.append((f"TC{n:02d}", e["term"], joined(e["en"])))
        for k, ex in enumerate(e.get("examples", []), 1):
            items.append((f"TC{n:02d}.{k}", ex["fr"], ex["en"]))
    yield "Topic: Arts and culture (new cards)", items
    yield "App interface: lessons, reading, words and easier words", [
        item for item in interface() if item[0][3:].startswith(LESSON_UI)]


# A mention of Québec French or of Canada, not just of the city or the country after à, au or le.
QUEBEC = re.compile(r"(?<!à )(?<!au )Québec|Quebec|[Qq]uébécois|(?<!au )(?<![Ll]e )Canad")
QUOTED = re.compile(r"«\s*(.+?)\s*»")
SENTENCE_END = re.compile(r"(?<=[.!?])\s+(?=[A-Z«])")


def about_quebec(text):
    """The sentences of an English note that are about Québec, joined back together."""
    return " ".join(s for s in SENTENCE_END.split(text or "") if QUEBEC.search(s))


def quoted(text):
    """The French words a note quotes in « », each once."""
    words = {}
    for word in QUOTED.findall(text):
        words.setdefault(word.lower(), word)
    return " / ".join(words.values())


def headword(term, gender):
    return article(term, gender) if gender in ("m", "f") else term


def is_quebec(entry):
    """A card that is Québec French, has a Québec form or example, or says something about Québec."""
    forms = (v for kind in ("variants", "synonyms", "antonyms") for v in entry.get(kind, []))
    return (entry.get("region") == "qc" or any(v.get("region") == "qc" for v in forms)
            or any(x.get("region") == "qc" for x in entry.get("examples", []))
            or QUEBEC.search(" ".join(entry["en"]) + " " + (entry.get("notes") or "")))


def quebec_card(code, entry):
    """The card, its Québec forms, its Québec examples (every example of a Québec card) and its note."""
    items = [(code, headword(entry["term"], entry.get("gender")), joined(entry["en"]))]
    for kind in ("variants", "synonyms", "antonyms"):
        forms = [v for v in entry.get(kind, []) if v.get("region") == "qc"]
        for k, v in enumerate(forms, 1):
            meaning = joined(entry["en"])
            items.append((f"{code}.{kind[0]}{k}", headword(v["term"], v.get("gender")),
                          f"the opposite of: {meaning}" if kind == "antonyms" else meaning))
    ours = entry.get("region") == "qc"
    examples = [x for x in entry.get("examples", []) if (x.get("region") != "fr" if ours else x.get("region") == "qc")]
    for k, ex in enumerate(examples, 1):
        items.append((f"{code}.{k}", ex["fr"], ex["en"]))
    note = entry.get("notes") or ""
    if QUEBEC.search(note):
        items.append((f"{code}.n", quoted(note), note))
    return items


def quebec_ui():
    """Interface strings whose Québec French words differ from France French, not just the spacing."""
    def plain(text):
        return re.sub(r"(?<=«)\s+|\s+(?=[?!;:»])", "", text)
    en = strings(RES / "values/strings.xml")
    fr = strings(RES / "values-fr/strings.xml")
    ca = strings(RES / "values-fr-rCA/strings.xml")
    return [(f"UIQ-{name}", ca[name], en[name]) for name in en
            if name in ca and name in fr and plain(ca[name]) != plain(fr[name])]


def quebec_sections():
    """Yields (section title, [(id, french, english)]) for everything specific to Québec French."""
    decks = {name: load(name)["entries"] for name in ("core.json", "topics.json", "frequency.json")}
    entries = {e["id"]: e for deck in decks.values() for e in deck}
    done = set()

    def cards(prefix, ids):
        items, n = [], 0
        for eid in ids:
            if eid in done or eid not in entries or not is_quebec(entries[eid]):
                continue
            done.add(eid)
            n += 1
            items += quebec_card(f"{prefix}{n:03d}", entries[eid])
        return items

    topics = load("topics.json")["topics"]
    named = [t for t in topics if QUEBEC.search(t.get("summary", ""))]
    yield "Topic names", [(f"QT{n:02d}", t.get("summary_fr", ""), t["summary"]) for n, t in enumerate(named, 1)]

    order = {s["id"]: n for n, s in enumerate(load("situations.json")["situations"])}
    in_situations = sorted((e for e in decks["core.json"] if e.get("uses")),
                           key=lambda e: min(order.get(u, len(order)) for u in e["uses"]))
    yield "Say it situations: expressions", cards("QS", [e["id"] for e in in_situations])
    yield "Other expressions and idioms", cards("QC", [e["id"] for e in decks["core.json"]])
    for t in topics:
        items = cards(f"Q{t['id'][:3].upper()}", t["entries"])
        if items:
            yield f"Topic: {t['title']}", items
    yield "Other cards", cards("QW", [e["id"] for deck in decks.values() for e in deck])

    lessons = load("lessons.json")["lessons"]
    items = []
    for les in lessons:
        lid = les["id"]
        if lid.endswith("quebec"):
            items.append((lid, les["title_fr"], les["title"]))
            items.append((f"{lid}.goal", les["goal_fr"], les["goal"]))
            for k, ph in enumerate(les["phrases"], 1):
                items.append((f"{lid}.p{k}", ph["fr"], ph["en"]))
            for k, sec in enumerate(les["sections"], 1):
                items.append((f"{lid}.s{k}", sec["title_fr"], sec["title"]))
                items.append((f"{lid}.s{k}.n", quoted(sec.get("text", "")), sec.get("text", "")))
                for j, ex in enumerate(sec["examples"], 1):
                    items.append((f"{lid}.s{k}.{j}", ex["fr"], ex["en"]))
            for k, line in enumerate(les["dialogue"], 1):
                items.append((f"{lid}.c{k}", line["fr"], line["en"]))
            for k, ex in enumerate(les["exercises"], 1):
                if ex["type"] == "gap":
                    items.append((f"{lid}.x{k}", ex["fr"].replace("___", ex["answer"]), ex["en"]))
                elif ex["type"] == "reply":
                    items.append((f"{lid}.x{k}a", ex["line"], ex["line_en"]))
                    items.append((f"{lid}.x{k}b", ex["answer"], ex["en"]))
                else:
                    items.append((f"{lid}.x{k}", ex["answer"], ex["en"]))
                items.append((f"{lid}.x{k}.n", quoted(ex.get("why", "")), ex.get("why", "")))
            items.append((f"{lid}.tip", quoted(les.get("tip", "")), les.get("tip", "")))
            continue
        for k, sec in enumerate(les["sections"], 1):
            note = about_quebec(sec.get("text", ""))
            items.append((f"{lid}.s{k}.n", quoted(note), note))
            for j, ex in enumerate(sec["examples"], 1):
                if QUEBEC.search(ex.get("note", "")):
                    items.append((f"{lid}.s{k}.{j}.q", quoted(ex["note"]), ex["en"]))
        note = about_quebec(les.get("tip", ""))
        items.append((f"{lid}.tip", quoted(note), note))
        for k, ex in enumerate(les["exercises"], 1):
            note = about_quebec(ex.get("why", ""))
            items.append((f"{lid}.x{k}.n", quoted(note), note))
    yield "Lessons: the Québec lesson, and Québec notes in other lessons", items

    items = []
    for n, m in enumerate(load("mistakes.json")["mistakes"], 1):
        note = about_quebec(m.get("explanation", ""))
        items.append((f"M{n:02d}.n", quoted(note), note))
        for k, d in enumerate(m.get("drills", []), 1):
            note = about_quebec(d.get("why", ""))
            items.append((f"M{n:02d}.d{k}.n", quoted(note), note))
    yield "Common mistakes: notes about Québec", items

    yield "App interface: Québec French wording", quebec_ui()


def strings(path):
    out = {}
    for el in ET.parse(path).getroot():
        if el.get("translatable") == "false":
            continue
        if el.tag == "string":
            out[el.get("name")] = "".join(el.itertext())
        elif el.tag == "plurals":
            items = {i.get("quantity"): "".join(i.itertext()) for i in el}
            out[el.get("name")] = items.get("other") or next(iter(items.values()))
    return {k: v.replace("\\'", "'").replace('\\"', '"').replace("\\n", " ").strip() for k, v in out.items()}


def interface():
    en = strings(RES / "values/strings.xml")
    fr = strings(RES / "values-fr/strings.xml")
    return [(f"UI-{name}", fr[name], text) for name, text in en.items() if name in fr]


def build(out_dir, language, mode="content", version=None):
    fonts = Path("/usr/share/fonts/truetype/dejavu")
    pdfmetrics.registerFont(TTFont("Body", str(fonts / "DejaVuSans.ttf")))
    pdfmetrics.registerFont(TTFont("Bold", str(fonts / "DejaVuSans-Bold.ttf")))
    h1 = ParagraphStyle("h1", fontName="Bold", fontSize=16, leading=20, spaceAfter=6)
    h2 = ParagraphStyle("h2", fontName="Bold", fontSize=12.5, leading=16, spaceBefore=12, spaceAfter=6)
    body = ParagraphStyle("body", fontName="Body", fontSize=10, leading=13.5)
    ident = ParagraphStyle("id", fontName="Bold", fontSize=8, leading=10, textColor="#555555")

    def esc(text):
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

    name = "French" if language == "fr" else "English"
    heading = {"content": "hand-written content", "lessons": "lessons" + (f" v{version}" if version else ""),
               "quebec": "Québec French"}[mode]
    intro = ("Each item has an id. The same id in the French and English files is the same piece of "
             "content, so translations can be compared item by item. French is written in France style "
             "(a space before ? ! : ;); the app adapts punctuation for Québec on screen.")
    if mode == "quebec":
        intro += (" Every French item here is Québec French, or a French word that a note about Québec "
                  "talks about. Notes are written in English only: for a note, the French item lists the "
                  "French words it quotes, so the translation can be compared with what the note says.")
    story = [Paragraph(f"OuiLearn {heading}: {name} only", h1), Paragraph(intro, body)]
    total = 0
    for title, items in {"content": sections, "lessons": lesson_sections, "quebec": quebec_sections}[mode]():
        items = [(item_id, fr, en) for item_id, fr, en in items if fr and en]
        if not items:
            continue
        story.append(Paragraph(esc(title), h2))
        for item_id, fr, en in items:
            text = fr if language == "fr" else en
            total += 1
            story.append(KeepTogether([Paragraph(esc(item_id), ident), Paragraph(esc(text), body), Spacer(1, 4)]))
    stem = {"content": "ouilearn-content", "quebec": "ouilearn-quebec",
            "lessons": f"ouilearn-lessons-v{version}" if version else "ouilearn-lessons"}[mode]
    path = Path(out_dir) / f"{stem}-{name.lower()}.pdf"
    SimpleDocTemplate(str(path), pagesize=A4, leftMargin=18 * mm, rightMargin=18 * mm, topMargin=16 * mm,
                      bottomMargin=16 * mm, title=f"OuiLearn content ({name})", author="OuiLearn").build(story)
    return path, total


if __name__ == "__main__":
    args = sys.argv[1:]
    mode = "lessons" if "--lessons" in args else "quebec" if "--quebec" in args else "content"
    args = [a for a in args if a not in ("--lessons", "--quebec")]
    out = Path(args[0] if args else ".")
    version = args[1] if mode == "lessons" and len(args) > 1 else None
    out.mkdir(parents=True, exist_ok=True)
    for lang in ("fr", "en"):
        path, total = build(out, lang, mode, version)
        print(f"{path}: {total} items")
