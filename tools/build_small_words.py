#!/usr/bin/env python3
# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
#
# Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
# the GPL allows.

"""Writes tools/small_words.tsv into app/src/main/assets/deck/small_words.json, the questions of Small
words apart from those on countries.

A row has its group, its level, the French sentence with ___ for the gap, the right answers with « ; »
between them (- when no word belongs there), the reason, what the reason is about ({x} and {y} in it), and
the English, which settles what the French leaves open. A row of the group `order` is a whole sentence to
put together, with a wrong tile in the column `extra`, and other right orders of its words as the answer.

The choices follow from the reason and from the sound after the gap, so that « me » is offered as « m' »
before a vowel. small_words_open.tsv lists the words beside the choices that could be right in a sentence.
build_decks.py runs this after build_points.py, and check_repo.py reads faults().
"""
import csv
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DECK_DIR = ROOT / "app/src/main/assets/deck"
TABLE = Path(__file__).resolve().parent / "small_words.tsv"
WHY = Path(__file__).resolve().parent / "small_words_reasons.tsv"
PICKED = Path(__file__).resolve().parent / "small_words_picked.tsv"
OPEN = Path(__file__).resolve().parent / "small_words_open.tsv"
COLUMNS = ("group", "level", "fr", "answer", "extra", "reason", "about", "en")
LEVELS = ("A1", "A2", "B1", "B2", "C1")
GAP = "___"
VOWEL_SOUND = re.compile(r"^(?:[aeiouàâéèêëîïôöùûüœ]|y\b|h(?:abi|ésit|eure|omme|ôtel|uile|umour|istoire|iver|ôpital))", re.I)

# The words of each question, by its group and what its reason starts with. The one after the stroke is
# offered in place of the one before it when a vowel sound follows.
SOME = "du, de la, de l', des, de/d'"
SELF = "me/m', te/t', se/s', nous, vous"
CHOICES = {
    "du-de": {"": SOME},
    "me-te-se": {"": SELF},
    "quel": {"": "quel, quelle, quels, quelles"},
    "ce-cet": {
        "this": "ce, cet, cette, ces", "one": "celui, celle, ceux, celles", "that": "ça, cela, ce, celui",
        "noun": "c'est, il est, elle est", "job": "c'est, il est, elle est", "person": "c'est, il est, elle est", "clock": "c'est, il est, elle est",
        "sounds_se": "ce, se", "sounds_ce": "ce, se", "sounds_ses": "ces, ses, c'est, s'est", "sounds_ces": "ces, ses, c'est, s'est", "sounds_s_est": "ces, ses, c'est, s'est", "sounds_c_est": "ces, ses, c'est, s'est",
    },
    "le-lui": {"": "le/l', la/, les, lui, leur"},
    "y-en": {"": "y, en"},
    "a-de": {"": "à, de/d', -"},
    "qui-que": {"": "qui, que/qu', dont, où"},
    "lequel": {
        "ask": "lequel, laquelle, lesquels, lesquelles", "thing": "lequel, laquelle, lesquels, lesquelles, qui", "person": "lequel, laquelle, lesquels, lesquelles, qui",
        "among": "lequel, laquelle, lesquels, lesquelles, qui", "with_a": "auquel, à laquelle, auxquels, auxquelles, à qui",
        "with_de": "duquel, de laquelle, desquels, desquelles, dont",
    },
    "ce-qui": {"": "ce qui, ce que/ce qu', ce dont"},
    "bon-bien": {
        "good": "bon, bonne, bons, bonnes, bien", "well": "bon, bien, meilleur, mieux", "best": "meilleur, meilleure, meilleurs, meilleures, mieux",
        "better": "bon, bien, meilleur, mieux", "bad": "mauvais, mauvaise, mauvaises, mal", "badly": "mauvais, mal, pire", "worse": "mauvais, mal, pire, pires",
        "set": "bon, bien, meilleur, mieux", "set_bad": "mauvais, mauvaise, mal, pire",
    },
    "tout": {"": "tout, toute, tous, toutes"},
    "dans-en": {
        "": "en, dans, à, sur", **dict.fromkeys(("later", "takes", "since", "over", "planned"), "en, dans, depuis, pendant, pour"),
        "since_that": "depuis, pendant, pour, avant", "while": "depuis, pendant, pour, avant",
        **dict.fromkeys(("month", "spring", "decade", "region", "part", "set_en", "set_dans", "set_au"), "en, dans, au, sur"),
    },
    "order": {},
}

# The grammar point a wrong answer leads to, by what the reason starts with, like CHOICES. The lessons and the
# common mistakes of a group are those whose practice names it: lessons/practice.py and mistakes.json. A group
# on countries has its rule in a common mistake.
POINTS = {
    "du-de": {"": "articles", "amount": "quantite", "negative": "negation", "most": "quantite"},
    "me-te-se": {"": "pronominaux"},
    "quel": {"": "interrogation"},
    "ce-cet": {"": "demonstratifs", "one": "pronoms-demonstratifs", "noun": "cest-il-est", "job": "cest-il-est", "person": "cest-il-est", "clock": "cest-il-est",
               "sounds_se": "pronominaux", "sounds_s_est": "pronominaux", "sounds_ses": "possessifs"},
    "le-lui": {"": "cod", "to": "coi"},
    "y-en": {"": "y-en"},
    "a-de": {"": "verbes-a-de"},
    "qui-que": {"": "relatifs", "verb_de": "dont-lequel", "whose": "dont-lequel", "the_way": "dont-lequel", "including": "dont-lequel"},
    "order": {"": "cod", "command": "imperatif", "not_command": "imperatif", "go_away": "imperatif", "me_first": "ordre-pronoms", "se_first": "ordre-pronoms", "le_first": "ordre-pronoms", "toi_en": "ordre-pronoms", "en_last": "ordre-pronoms",
              "y": "ordre-pronoms", "two": "ordre-pronoms", "moi_en": "ordre-pronoms", "command_en": "ordre-pronoms"},
    "lequel": {"": "dont-lequel", "ask": "pronoms-demonstratifs"},
    "ce-qui": {"": "interrogation-indirecte"},
    "bon-bien": {"": "adverbes", "best": "comparatif", "better": "comparatif", "worse": "comparatif"},
    "tout": {"": "tout"},
    "dans-en": {"": "lieu", **dict.fromkeys(("later", "takes", "since", "over", "planned", "while"), "duree"), **dict.fromkeys(("month", "spring", "decade"), "dates"), "region": "pays"},
}


def table(path, columns):
    lines = [line for line in path.read_text(encoding="utf-8").splitlines() if line and not line.startswith("#")]
    return [dict(zip(columns, cells, strict=True)) for cells in csv.reader(lines, delimiter="\t", quoting=csv.QUOTE_NONE)]


def reasons():
    """Why an answer is right, in English and in French, by group and then by name."""
    out = {}
    for row in table(WHY, ("group", "reason", "en", "fr")):
        out.setdefault(row["group"], {})[row["reason"]] = (row["en"], row["fr"])
    return out


REASONS = reasons()
WHOLE = {"m'": "me", "t'": "te", "s'": "se", "d'": "de", "l'": "le", "qu'": "que", "ce qu'": "ce que", "qu'est-ce qu'": "qu'est-ce que"}


def notes_on_words(known=()):
    """Why a word is wrong, shown to a learner who picked it. A sentence in the column for can have commas of its own when it is there alone."""
    out = table(PICKED, ("group", "word", "for", "en", "fr"))
    for row in out:
        row["for"] = [row["for"]] if row["for"] in known else [name.strip() for name in row["for"].split(",") if name.strip()]
    return out


def notes(row, word, answer):
    """The notes for a learner who picked [word] in the question of [row], or put that wrong tile in its sentence. Those for the sentence
    come first, then those for what it is about, for its reason, for the right answer, and for any question. SmallWords.kt does the same."""
    those = [n for n in NOTES if n["group"] == row["group"] and n["word"] in (word, WHOLE.get(word))]
    about = row["about"].split(";")[0].strip()
    for fits in (
        lambda n: row["fr"] in n["for"], lambda n: about and about in n["for"], lambda n: row["reason"] in n["for"],
        lambda n: {answer, WHOLE.get(answer)} & set(n["for"]), lambda n: not n["for"],
    ):
        found = [n for n in those if fits(n)]
        if found:
            return [n for n in found if n["word"] == word] or found
    return []


def note(row, word, answer):
    """The one note on [word] as the learner reads it, in English and in French, or None where the reason says it all."""
    found = notes(row, word, answer)[0]
    about = [part.strip() for part in row["about"].split(";")] + ["", ""]

    def put(text):
        return text.replace("{x}", about[0]).replace("{y}", about[1]).replace("{a}", answer)
    return None if found["en"] == NOTHING else (put(found["en"]), put(found["fr"]))


# In place of a note, where the reason says already why the word is wrong.
NOTHING = "-"


def rows():
    return table(TABLE, COLUMNS)


NOTES = notes_on_words({row["fr"] for row in rows()})
# The words beside the choices that could be right, by group and sentence.
POSSIBLE = {(row["group"], row["fr"]): [word.strip() for word in row["words"].split(",")] for row in table(OPEN, ("group", "fr", "words"))}


def by_reason(entries, row):
    """What [entries] has for the reason of the row: the entry with the longest name that the reason starts with."""
    fits = [k for k in entries if k == "" or row["reason"] == k or row["reason"].startswith(k + "_")]
    return entries[max(fits, key=len)] if fits else ""


def choices(row):
    after = row["fr"].partition(GAP)[2].lstrip(" ")
    out = []
    for word in by_reason(CHOICES[row["group"]], row).split(", "):
        plain, stroke, elided = word.partition("/")
        out.append(elided if stroke and VOWEL_SOUND.match(after) else plain)
    return [w for w in out if w]


def question(row):
    about = [part.strip() for part in row["about"].split(";")] if row["about"] else []
    out = {"group": row["group"], "level": row["level"], "fr": row["fr"], "en": row["en"], "reason": row["group"] + ":" + row["reason"], "point": by_reason(POINTS[row["group"]], row)}
    if about:
        out["about"] = about
    if row["group"] == "order":
        out["extra"] = row["extra"]
        if row["answer"]:
            out["also"] = [a.strip() for a in row["answer"].split(";")]
    else:
        out["answer"], *also = [a.strip() for a in row["answer"].split(";")]
        if also:
            out["also"] = also
        out["choices"] = choices(row)
        if (row["group"], row["fr"]) in POSSIBLE:
            out["open"] = POSSIBLE[row["group"], row["fr"]]
    return out


def filled(row):
    """The sentence with its answer."""
    answer = row["answer"].split(";")[0].strip()
    if answer == "-":
        return row["fr"].replace(GAP + " ", "")
    return (row["fr"].replace(GAP + " ", answer) if answer.endswith("'") else row["fr"]).replace(GAP, answer)


def plain(text):
    return re.sub(r"[^\w]+", " ", text.lower()).strip()


def sentences_elsewhere():
    """Every French sentence of a lesson or a common mistake, plain, with where it is."""
    found = {}

    def walk(value, where):
        if isinstance(value, dict):
            for v in value.values():
                walk(v, where)
        elif isinstance(value, list):
            for v in value:
                walk(v, where)
        elif isinstance(value, str):
            found.setdefault(plain(value), where)

    for deck in ("lessons", "mistakes"):
        for item in json.loads((DECK_DIR / f"{deck}.json").read_text(encoding="utf-8"))[deck]:
            walk(item, item["id"])
    return found


def unexplained(row, word, answer):
    """What is wrong with the note on a wrong word of [row], if anything."""
    found = notes(row, word, answer)
    if len(found) != 1:
        return [f"{row['fr']}: {word} has {len(found)} notes in {PICKED.name}"]
    lacks = [name for name, there in (("{x}", row["about"]), ("{y}", ";" in row["about"])) if name in found[0]["en"] + found[0]["fr"] and not there]
    return [f"{row['fr']}: the note on {word} needs {name}" for name in lacks]


def faults():
    """What is wrong with the table, one line each."""
    out, seen, elsewhere = [], set(), sentences_elsewhere()
    found = {deck: json.loads((DECK_DIR / f"{deck}.json").read_text(encoding="utf-8"))[deck] for deck in ("lessons", "points", "mistakes")}
    ids = {deck: {x["id"] for x in items} for deck, items in found.items()}
    for row in rows():
        name, order = row["fr"], row["group"] == "order"
        if row["group"] not in CHOICES or row["level"] not in LEVELS or row["reason"] not in REASONS.get(row["group"], {}):
            out.append(f"{name}: unknown group, level, or reason")
            continue
        if filled(row) in seen:
            out.append(f"{name}: there twice")
        seen.add(filled(row))
        for text in {plain(filled(row)), plain(name)} & elsewhere.keys():
            out.append(f"{name}: {elsewhere[text]} has it already")
        if not row["en"].strip() or re.search(r"\s{2}|[’«]", row["fr"]):
            out.append(f"{name}: no English, or a space or an apostrophe of the wrong kind")
        needs = {n for n in "xy" if "{" + n + "}" in "".join(REASONS[row["group"]][row["reason"]])}
        if len(needs) > len([a for a in row["about"].split(";") if a.strip()]):
            out.append(f"{name}: the reason needs more in the column about")
        if order:
            if GAP in name or not row["extra"]:
                out.append(f"{name}: a sentence to put together has a wrong tile and no gap")
            for other in filter(None, row["answer"].split(";")):
                if sorted(plain(other).split()) != sorted(plain(name).split()) or other.count("-") != name.count("-"):
                    out.append(f"{name}: {other.strip()} has other words")
            out += unexplained(row, row["extra"], "")
            continue
        answers = [a.strip() for a in row["answer"].split(";")]
        if name.count(GAP) != 1 or row["extra"] or any(a not in choices(row) for a in answers) or len(answers) >= len(choices(row)):
            out.append(f"{name}: {answers} among {choices(row)}")
        for word in choices(row):
            if word not in answers:
                out += unexplained(row, word, answers[0])
        if name.startswith(GAP):
            out.append(f"{name}: a gap at the start would show a capital letter")
    every = rows()
    called = {}
    for row in every:
        called.setdefault(row["group"], set()).update((row["fr"], row["about"].split(";")[0].strip(), row["reason"], *(a.strip() for a in row["answer"].split(";"))))
    out += [f"{PICKED.name}: {n['group']} has nothing called {name}, for {n['word']}" for n in NOTES if n["group"] in called for name in n["for"] if name not in called[n["group"]]]
    gaps = {(row["group"], row["fr"]): row for row in every if row["group"] != "order"}
    noted = {(n["group"], n["word"]) for n in NOTES}
    for (group, fr), words in POSSIBLE.items():
        if (group, fr) not in gaps:
            out.append(f"{OPEN.name}: {group} has no question {fr}")
            continue
        out += [f"{OPEN.name}: {word} is offered in {fr}" for word in words if word in choices(gaps[group, fr])]
        out += [f"{OPEN.name}: {group} has no note on {word}, so it isn't counted anyway" for word in words if not {(group, word), (group, WHOLE.get(word))} & noted]
    # A note that no wrong word leads to, picked or typed. A word that is never offered can have one for any question.
    wrong = [(row, word) for row in every for word in ([row["extra"]] if row["group"] == "order" else choices(row))]
    typed = [(row, n["word"]) for row in every if row["group"] != "order" for n in NOTES if n["group"] == row["group"] and (n["for"] or "{" in n["en"]) and WHOLE.get(n["word"], n["word"]) not in {WHOLE.get(w, w) for w in choices(row)}]
    shown = {id(n) for row, word in wrong + typed for n in notes(row, word, row["answer"].split(";")[0].strip())}
    offered = {(row["group"], WHOLE.get(word, word)) for row, word in wrong}
    for n in NOTES:
        if n["group"] in CHOICES and id(n) not in shown and ((n["group"], WHOLE.get(n["word"], n["word"])) in offered or n["for"] or "{" in n["en"]):
            out.append(f"{PICKED.name}: nobody sees the note of {n['group']} on {n['word']} for {', '.join(n['for']) or 'the rest'}")
    for group, points in POINTS.items():
        out += [f"{group}: no {i} in points.json" for i in points.values() if i not in ids["points"]]
    # What a lesson or a mistake asks for has to be there, and leave something to choose.
    asked = [(x["id"], choice) for deck in ("lessons", "mistakes") for x in found[deck] for choice in x.get("practice", {}).get("small_words", [])]
    for where, choice in asked:
        group, *only = choice.split("/")
        there = [row for row in rows() if row["group"] == group]
        for word in only:
            if any(word in row["answer"].split("; ") for row in there) and word in REASONS.get(group, {}):
                out.append(f"{where}: {word} is an answer and a reason of {group}")
            if not any(row["reason"] == word or row["reason"].startswith(word + "_") or word in row["answer"].split("; ") for row in there):
                out.append(f"{where}: {group} has nothing for {word}")
        if group not in CHOICES and group not in ("countries-in", "countries-from"):
            out.append(f"{where}: no group {group}")
    for group in ["countries-in", "countries-from", *CHOICES]:
        if not any(choice.split("/")[0] == group for _, choice in asked):
            out.append(f"{group}: no lesson and no common mistake leads to it")
    return out


def main():
    problems = faults()
    if problems:
        sys.exit("\n".join(problems))
    path = DECK_DIR / "small_words.json"
    data = {
        "version": 1, "license": "CC BY-SA 4.0",
        "reasons": {f"{g}:{key}": {"en": en, "fr": fr} for g, reasons in REASONS.items() for key, (en, fr) in reasons.items()},
        "picked": [{key: row[key] for key in ("group", "word", "for", "en", "fr") if row[key] and not (key in ("en", "fr") and row[key] == NOTHING)} for row in NOTES],
        "questions": [question(row) for row in rows()],
    }
    before = json.loads(path.read_text(encoding="utf-8")) if path.exists() else data
    data["version"] = before["version"] + (before != dict(data, version=before["version"]))
    path.write_text(json.dumps(data, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
    print(f"{len(data['questions'])} questions of Small words -> {path}", file=sys.stderr)


if __name__ == "__main__":
    main()
