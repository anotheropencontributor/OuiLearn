#!/usr/bin/env python3
# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
#
# Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
# the GPL allows.

"""Writes tools/which_tense/ into app/src/main/assets/deck/which_tense.json, the questions of Which tense?.

The stories are in one file for each level. A story has its id after @, then the French, then the English
after =. A gap in it is {verb | =pc right form | ~imp form that is right too | -pres wrong form | reason | hint}.
The first form is the one the story keeps. After @@ come two or three sentences that are all right, with
what each of them means: letter: tense | French | meaning in English | meaning in French.

reasons.tsv says why a tense is right, by the name in the gap. meanings.tsv says what a form that is right too
would mean, picked.tsv what a wrong one would say, and cues.tsv what a hint word usually goes with. Each gap gets
its lines here, so that the app has nothing to look up. WhichTenseTest checks every form against the conjugator.
compare.tsv and compare_story.txt are the page Compare the tenses.
build_decks.py runs this after build_small_words.py, and check_repo.py reads faults().
"""
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DECK_DIR = ROOT / "app/src/main/assets/deck"
SOURCE = Path(__file__).resolve().parent / "which_tense"
LEVELS = ("A1", "A2", "B1", "B2", "C1", "C2")
GAP = re.compile(r"\{([^{}]*)\}")
CHOICE = re.compile(r"([=~-])(\w+(?::\w+)?) (.+)")

# The tenses by their names in the stories, with the names that WhichTense.kt reads.
TENSES = {
    "pres": "Present", "pc": "PasseCompose", "pce": "PasseComposeEtre", "pca": "PasseComposeAvoir", "imp": "Imparfait",
    "pqp": "PlusQueParfait", "pr": "PasseRecent", "fp": "FuturProche", "fs": "FuturSimple", "fa": "FuturAnterieur",
    "cond": "Conditionnel", "condp": "ConditionnelPasse", "sub": "Subjonctif", "subp": "SubjonctifPasse",
    "subi": "SubjonctifImparfait", "subpp": "SubjonctifPlusQueParfait", "ps": "PasseSimple", "pa": "PasseAnterieur",
    "inf": "Infinitif", "infp": "InfinitifPasse",
}

# The contrasts, and the grammar points that have their rules, the first for most of their questions.
GROUPS = {
    "passe-recent": ["passe-compose"], "imparfait-passe-compose": ["imparfait-passe-compose"], "depuis": ["duree"],
    "etre-avoir": ["passe-compose-etre"], "plus-que-parfait": ["plus-que-parfait"], "passe-simple": ["passe-simple"],
    "futur-proche-simple": ["futur-simple", "futur-proche"], "quand-futur": ["futur-simple"], "futur-conditionnel": ["conditionnel", "discours-indirect", "conditionnel-information"],
    "futur-anterieur": ["futur-anterieur"], "si": ["hypothese-si"], "conditionnel-passe": ["conditionnel-passe"],
    "subjonctif-indicatif": ["subjonctif-indicatif", "subjonctif-present"], "subjonctif-infinitif": ["subjonctif-present"], "subjonctif-sens": ["subjonctif-emplois"],
    "subjonctif-passe": ["subjonctif-passe"],
}

# In a gap, the pronouns and the words of a negative that stand before its verb.
BEFORE_VERB = re.compile(r"^(?:je |ne |pas |plus |jamais |rien |se |s’|me |m’|te |t’|le |la |les |l’|lui |leur |nous |vous |y |en )+", re.I)


def source(name):
    """The file [name] without the notice at its top."""
    return "\n".join(line for line in (SOURCE / name).read_text(encoding="utf-8").split("\n") if not line.startswith("#"))


def table(name):
    lines = [line.split("\t") for line in source(name).splitlines() if line]
    return [dict(zip(lines[0], cells, strict=True)) for cells in lines[1:]]


REASONS = {row["key"]: row for row in table("reasons.tsv")}
MEANINGS = table("meanings.tsv")
PICKED = table("picked.tsv")
CUES = table("cues.tsv")


def names(cell, mark=","):
    return [part.strip() for part in cell.split(mark) if part.strip()]


def meaning(right, also, reason):
    """The row on a form that is right too: the one for the reason when there is one."""
    rows = [row for row in MEANINGS if row["right"] == right and row["also"] == also and row["reason"] in ("", reason)]
    return max(rows, key=lambda row: bool(row["reason"]), default=None)


def note(picked, right, reason, also=()):
    """The row on a wrong tense that says most: for the reason and the right tense, for one of the two, or for any.

    « sub+pres » in a row is a subjonctif where the présent of the indicatif is right [also], so the mood isn't what's wrong."""
    both = {f"{right}+{tense}" for tense in also}
    rows = [row for row in PICKED if row["picked"] == picked and (not row["right"] or (both | {right}) & set(names(row["right"]))) and (not row["reason"] or reason in names(row["reason"]))]
    return max(rows, key=lambda row: 4 * bool(both & set(names(row["right"]))) + 2 * bool(row["reason"]) + bool(row["right"]), default=None)


def cue(word, tense):
    """The row on a hint word before or after a verb in [tense]. The first that names both counts."""
    return next((row for row in CUES if word in row["words"].split(" ; ") and tense in row["tenses"].split()), None)


def gap(text):
    """The parts of a gap: the verb as shown, the choices, the reason, and the hint word."""
    parts = [part.strip() for part in text.split(" | ")]
    choices = [CHOICE.fullmatch(part) for part in parts[1:]]
    count = next((i for i, choice in enumerate(choices) if choice is None), len(choices))
    rest = parts[1 + count:]
    return parts[0], [choice.groups() for choice in choices[:count]], rest[0] if rest else "", rest[1] if len(rest) > 1 else ""


def stories():
    """Every story and set of sentences, as (level, id, kind, lines)."""
    for level in LEVELS:
        for block in source(f"{level.lower()}.txt").strip().split("\n\n"):
            head, *lines = block.split("\n")
            kind, _, name = head.partition(" ")
            yield level, name, kind, lines


def group_of(name, level):
    return re.sub(rf"-{level.lower()}-\d+$", "", name)


def filled(text, at=-1, form=None):
    """The story with the form of every gap, and [form] in the gap [at]."""
    turn = iter(range(1000))
    return GAP.sub(lambda m: form if next(turn) == at else gap(m[1])[1][0][2], text)


def subject(shown):
    """« je » when the gap takes it in, since it may become « j’ », and the rest."""
    match = re.match(r"(je) (.+)", shown, re.I)
    return match.groups() if match else ("", shown)


def infinitive(shown):
    """The verb alone, with the se of a reflexive one: « s’apercevoir » for « ne pas s’en apercevoir »."""
    verb = BEFORE_VERB.sub("", shown).removesuffix(" compte")
    # « M’en souvenir » is « se souvenir » too.
    if re.search(r"(^| )(se |s’)", shown) or verb == "souvenir":
        return ("s’" if verb[0] in "aeéêiouyh" else "se ") + verb
    return verb


def lines_of(row, **words):
    return {lang: re.sub(r"\{(\w+)\}", lambda m: words[m[1]], row[lang]) for lang in ("en", "fr")}


def built():
    texts, out = {}, []

    def text(kind, key, row):
        texts[f"{kind}:{key}"] = lines_of(row) if "{x}" not in row["en"] else {"en": row["en"], "fr": row["fr"]}
        return f"{kind}:{key}"

    for level, name, kind, lines in stories():
        group = group_of(name, level)
        entry = {"id": name, "group": group, "level": level}
        if kind == "@@":
            entry["which"] = []
            for line in lines:
                tense, french, en, fr = [cell.strip() for cell in line.split(": ", 1)[1].split(" | ")]
                entry["which"].append({"tense": TENSES[tense], "fr": french, "en": en, "means": fr})
        else:
            # The dash of a dialogue stays with the words it opens.
            entry["fr"] = GAP.sub("___", lines[0]).replace("— ", "—\u00a0")
            entry["en"] = lines[1].removeprefix("= ").replace("— ", "—\u00a0")
            entry["gaps"] = []
            for match in GAP.finditer(lines[0]):
                shown, choices, reason, word = gap(match[1])
                right = choices[0][1]
                before, verb = subject(shown)
                item = {"verb": verb, "infinitive": infinitive(shown), "reason": text("why", reason, REASONS[reason]), "choices": []}
                if before:
                    item["subject"] = before
                if word:
                    row = cue(word, right)
                    item["hint"] = word
                    item["about"] = text("hint", row["kind"], row)
                for mark, tense, form in choices:
                    choice = {"tense": TENSES[tense.split(":")[0]], "form": form}
                    if mark == "~":
                        row = meaning(right, tense, reason)
                        choice["also"] = True
                        choice["note"] = text("also", "-".join(filter(None, (right, tense.replace(":", "-"), row["reason"]))), row)
                    elif mark == "-":
                        row = note(tense, right, reason, [other for sign, other, _ in choices if sign == "~"])
                        choice["note"] = text("picked", "-".join(filter(None, (tense.replace(":", "-"), row["right"].split(",")[0], row["reason"].split(",")[0]))), row)
                    item["choices"].append(choice)
                entry["gaps"].append(item)
        out.append(entry)
    return texts, out


def comparison():
    """What the page Compare the tenses shows: its story, with a * around each verb, and a line for each tense."""
    french, english = source("compare_story.txt").strip().split("\n")
    rows = [{**{key: row[key] for key in ("part", "fr", "english", "en", "means")}, "tense": TENSES[row["tense"]], "words": names(row["words"], ";"), **({"shape": row["shape"]} if row["shape"] else {})} for row in table("compare.tsv")]
    return {"fr": french, "en": english.removeprefix("= "), "rows": rows}


def plain(text):
    return text.replace("\u00a0", " ").lower()


def has_hint(word, text):
    """Whether the story has the hint word, with its last e dropped before a vowel or not."""
    word, text = plain(word), plain(text)
    return word in text or (word.endswith("e") and word[:-1] + "’" in text)


def faults():
    """What is wrong with the stories and their tables, one line each."""
    out, seen, used = [], set(), set()
    points = {point["id"] for point in json.loads((DECK_DIR / "points.json").read_text(encoding="utf-8"))["points"]}
    for group, ids in GROUPS.items():
        out += [f"{group}: no {i} in points.json" for i in ids if i not in points]
    for level, name, kind, lines in stories():
        group = group_of(name, level)
        if group not in GROUPS or name == group:
            out.append(f"{name}: not the name of a contrast, its level, and a number")
        if name in seen:
            out.append(f"{name}: there twice")
        seen.add(name)
        if any(re.search(r"['\"]|\s{2}|\.\.\.", line) for line in lines):
            out.append(f"{name}: a straight apostrophe or quotation mark, two spaces, or three dots")
        for line in lines:
            french = line if kind == "@" and line is lines[0] else line.split(" | ")[1] if kind == "@@" else ""
            french = filled(french) if kind == "@" and french else french
            if re.search(r"[^\u00a0?!…](?<!\d)[:;?!»]|«[^\u00a0]", french):
                out.append(f"{name}: a no-break space is missing in « {french[:60]} »")
        if kind == "@@":
            cells = [line.split(": ", 1)[-1].split(" | ") for line in lines]
            if len(cells) not in (2, 3) or any(len(row) != 4 or row[0] not in TENSES for row in cells):
                out.append(f"{name}: two or three sentences, each with a tense, the French, and what it means in both languages")
            continue
        if kind != "@" or len(lines) != 2 or not lines[1].startswith("= ") or not GAP.search(lines[0]):
            out.append(f"{name}: a story has its French with gaps, and its English after =")
            continue
        for match in GAP.finditer(lines[0]):
            shown, choices, reason, word = gap(match[1])
            where = f"{name}, {shown}"
            if len(choices) < 2 or choices[0][0] != "=" or [c[0] for c in choices].count("=") != 1 or choices[-1][0] != "-":
                out.append(f"{where}: one right form first, then those that are right too, then a wrong one")
                continue
            if len({plain(form) for _, _, form in choices}) < len(choices):
                out.append(f"{where}: the same form twice")
            right = choices[0][1]
            if any(tense.split(":")[0] not in TENSES for _, tense, _ in choices) or reason not in REASONS:
                out.append(f"{where}: unknown tense or reason")
                continue
            used.add(("why", reason))
            for mark, tense, _ in choices[1:]:
                row = meaning(right, tense, reason) if mark == "~" else note(tense, right, reason, [other for sign, other, _ in choices if sign == "~"])
                if row is None:
                    out.append(f"{where}: nothing says what {tense} would mean")
                else:
                    used.add(id(row))
            if word:
                row = cue(word, right)
                if row is None or not has_hint(word, filled(lines[0])):
                    out.append(f"{where}: « {word} » isn't in the story, or not in cues.tsv for {right}")
                else:
                    used.add(id(row))
    # Every contrast has a lesson or a common mistake that leads to it, and none leads to one that isn't there.
    asked = [(x["id"], group) for deck in ("lessons", "mistakes") for x in json.loads((DECK_DIR / f"{deck}.json").read_text(encoding="utf-8"))[deck] for group in x.get("practice", {}).get("which_tense", [])]
    out += [f"{where}: no contrast {group}" for where, group in asked if group not in GROUPS]
    out += [f"{group}: no lesson and no common mistake leads to it" for group in GROUPS if group not in {group for _, group in asked}]
    out += [f"reasons.tsv: no question has {key}" for key in REASONS if ("why", key) not in used]
    for name, rows in (("meanings.tsv", MEANINGS), ("picked.tsv", PICKED), ("cues.tsv", CUES)):
        out += [f"{name}: nobody sees « {row['en']} »" for row in rows if id(row) not in used]
    return out


def main():
    problems = faults()
    if problems:
        sys.exit("\n".join(problems))
    texts, questions = built()
    path = DECK_DIR / "which_tense.json"
    data = {"version": 1, "license": "CC BY-SA 4.0", "points": GROUPS, "texts": dict(sorted(texts.items())), "questions": questions, "compare": comparison()}
    before = json.loads(path.read_text(encoding="utf-8")) if path.exists() else data
    data["version"] = before["version"] + (before != dict(data, version=before["version"]))
    path.write_text(json.dumps(data, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
    count = sum(len(entry.get("gaps", [0])) for entry in questions)
    print(f"{count} questions of Which tense? -> {path}", file=sys.stderr)


if __name__ == "__main__":
    main()
