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
before a vowel. build_decks.py runs this after build_points.py, and check_repo.py reads faults().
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
    "lequel": {"": "dont-lequel"},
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
WHOLE = {"m'": "me", "t'": "te", "s'": "se", "d'": "de", "l'": "le", "qu'": "que", "ce qu'": "ce que"}


def notes_on_words():
    """What a word is for, shown to a learner who picked it where another was right."""
    out = table(PICKED, ("group", "word", "for", "en", "fr"))
    for row in out:
        row["for"] = [name.strip() for name in row["for"].split(",") if name.strip()]
    return out


NOTES = notes_on_words()


def notes(row, word, answer):
    """The notes for a learner who picked [word] in the question of [row]. An elided word has that of the whole one, unless it has its own."""
    def those(name):
        return [n for n in NOTES if n["group"] == row["group"] and n["word"] == name and (not n["for"] or answer in n["for"] or row["reason"] in n["for"])]
    return those(word) or those(WHOLE.get(word, word))


# The wrong tile of these is « me » for « moi » or « va » for « vas », and the reason says so already.
TOLD = ("command_moi", "command_s", "moi_en", "toi_en", "go_away")


def notes_on_tile(row):
    """The notes for a learner who put the wrong tile of [row] in the sentence: those for the sentence itself, or else those for its reason."""
    those = [n for n in NOTES if n["group"] == row["group"] and n["word"] == row["extra"]]
    return [n for n in those if row["fr"] in n["for"]] or [n for n in those if row["reason"] in n["for"]] or [n for n in those if not n["for"]]


def rows():
    return table(TABLE, COLUMNS)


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
            if len(notes_on_tile(row)) != (0 if row["reason"] in TOLD else 1):
                out.append(f"{name}: {row['extra']} has {len(notes_on_tile(row))} notes in {PICKED.name}")
            continue
        answers = [a.strip() for a in row["answer"].split(";")]
        if name.count(GAP) != 1 or row["extra"] or any(a not in choices(row) for a in answers) or len(answers) >= len(choices(row)):
            out.append(f"{name}: {answers} among {choices(row)}")
        for word in choices(row):
            # After « pas » or a quantity the reason says it all.
            if word not in answers and len(notes(row, word, answers[0])) != (0 if row["group"] == "du-de" and answers[0] in ("de", "d'") else 1):
                out.append(f"{name}: {word} has {len(notes(row, word, answers[0]))} notes in {PICKED.name}")
        if name.startswith(GAP):
            out.append(f"{name}: a gap at the start would show a capital letter")
    known = {row["fr"] for row in rows()} | {name for reasons in REASONS.values() for name in reasons}
    out += [f"{PICKED.name}: no sentence or reason {name}" for n in NOTES if n["group"] == "order" for name in n["for"] if name not in known]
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
        "picked": [{key: row[key] for key in ("group", "word", "for", "en", "fr") if row[key]} for row in NOTES],
        "questions": [question(row) for row in rows()],
    }
    before = json.loads(path.read_text(encoding="utf-8")) if path.exists() else data
    data["version"] = before["version"] + (before != dict(data, version=before["version"]))
    path.write_text(json.dumps(data, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
    print(f"{len(data['questions'])} questions of Small words -> {path}", file=sys.stderr)


if __name__ == "__main__":
    main()
