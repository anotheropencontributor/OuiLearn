#!/usr/bin/env python3
# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
#
# Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
# the GPL allows.

"""Builds every deck file again from its sources, in the order the steps depend on each other.

A deck file made by a script is never edited by hand: its words, corrections, lessons, and texts
live in tools/, and this puts them all in. A file whose content differs from the last commit gets its
version raised, in index.json as well, so installed apps pick it up. Then it records new ids
(update_ids.py) and lists the reviewed values that changed (lock_deck.py).

    python3 tools/build_decks.py            # everything that needs no download
    python3 tools/build_decks.py --check    # change nothing, fail if a file is out of date

With the downloads MAINTAINING.md describes, it also reads the words again:

    python3 tools/build_decks.py --lexique Lexique4.15.txt
    python3 tools/build_decks.py --lexique Lexique4.15.txt --kaikki kaikki.org-dictionary-French.jsonl --extend --limit 21000

--lexique alone rebuilds forms.json and homophones.json. --kaikki rebuilds the cards of
frequency.json from the downloads, or with --extend only adds the words it doesn't have yet.
"""
import argparse
import json
import re
import shutil
import subprocess
import sys
import tempfile
from collections import defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DECKS = Path("app/src/main/assets/deck")
VERSION = re.compile(r'"version": \d+')


def steps(versions, lexique=None, kaikki=None, words=()):
    """The scripts to run with their arguments. Each reads what the ones before it wrote."""
    yield "build_idioms.py",
    yield "build_countries.py",
    if kaikki:
        yield "build_frequency_deck.py", lexique, kaikki, "--version", versions["frequency.json"], *words
    yield "apply_cefr_overrides.py",
    yield "apply_unlisted.py",
    # The topics and the forms find a card by its title.
    yield "apply_frequency_fixes.py", "--titles"
    # The topics point at core and frequency cards, and only add the words those don't have.
    yield "build_topics.py", versions["topics.json"]
    yield "apply_families.py",
    yield "apply_situations.py",
    if lexique:
        yield "build_forms.py", lexique
    yield "apply_feminines.py",
    # The synonym rules read the levels, the unlisted marks, and the feminines.
    yield "apply_frequency_fixes.py",
    # The regions and the registers have to be final.
    yield "apply_gender_pairs.py",
    # These two name meanings, so the meanings have to be final.
    yield "apply_explicit_meanings.py",
    yield "apply_accepted_answers.py",
    yield "apply_card_fronts.py",
    yield "build_lessons.py", versions["lessons.json"]
    # A card left without an example takes one from the lessons.
    yield "fit_examples.py",
    yield "build_reading.py", versions["reading.json"]
    yield "build_jokes.py", versions["jokes.json"]
    # The grammar points name lessons, common mistakes, and words from the texts.
    yield "build_points.py", versions["points.json"]
    # The questions of Small words name a grammar point, and repeat no sentence of a lesson or a common mistake.
    yield "build_small_words.py",
    # Those of Which tense? name grammar points too.
    yield "build_which_tense.py",
    yield "build_sentences.py", versions["sentences.json"]
    if lexique:
        yield "build_homophones.py", lexique
    # The levels and the unlisted marks have to be final.
    yield "apply_card_order.py",
    yield "build_vocabulary_check.py", versions["vocabulary_check.json"]


def content(text):
    data = json.loads(text)
    data.pop("version", None)
    return data


def rebuilt(**downloads):
    """The deck files whose content changes when they are built again, by name. Built in a copy."""
    before = {path.name: path.read_text(encoding="utf-8") for path in (ROOT / DECKS).glob("*.json")}
    versions = defaultdict(lambda: 1, {name: json.loads(text).get("version") for name, text in before.items()})
    with tempfile.TemporaryDirectory() as folder:
        copy = Path(folder)
        shutil.copytree(ROOT / "tools", copy / "tools", ignore=shutil.ignore_patterns("__pycache__"))
        shutil.copytree(ROOT / DECKS, copy / DECKS)
        for script, *args in steps(versions, **downloads):
            run = subprocess.run([sys.executable, str(copy / "tools" / script), *map(str, args)], cwd=copy, capture_output=True, text=True)
            if run.returncode:
                raise RuntimeError(f"{script} failed: {(run.stderr or run.stdout).strip()}")
        after = {path.name: path.read_text(encoding="utf-8") for path in (copy / DECKS).glob("*.json") if path.name != "index.json"}
    return {name: text for name, text in sorted(after.items()) if name not in before or content(text) != content(before[name])}


def committed(name):
    """The deck file as last committed, or None for a new one or outside a clone."""
    run = subprocess.run(["git", "show", f"HEAD:{(DECKS / name).as_posix()}"], cwd=ROOT, capture_output=True)
    return run.stdout.decode("utf-8") if run.returncode == 0 else None


def write(changed):
    """Writes the [changed] files, and gives every file that differs from its last commit a higher version than it had
    there, one edited by hand or built twice included."""
    index_path = ROOT / DECKS / "index.json"
    index_text = index_path.read_text(encoding="utf-8")
    index = json.loads(index_text)
    for name in sorted({path.name for path in (ROOT / DECKS).glob("*.json")} | changed.keys()):
        path = ROOT / DECKS / name
        now = path.read_text(encoding="utf-8") if path.exists() else changed[name]
        text, last = changed.get(name, now), committed(name) or now
        version = json.loads(now).get("version")
        if version is not None:
            version = max(version, json.loads(last)["version"] + (content(text) != content(last)))
            text = VERSION.sub(f'"version": {version}', text, count=1)
        for deck in index["decks"]:
            if deck["file"] == name:
                deck["version"] = version
        if text != now or not path.exists():
            path.write_text(text, encoding="utf-8")
            print(f"{name}: " + ("rebuilt" if name in changed else "edited by hand") + ("" if version is None else f", version {version}"))
    if index != json.loads(index_text):
        index_path.write_text(json.dumps(index, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--check", action="store_true", help="change nothing, fail if a file is out of date")
    parser.add_argument("--lexique", type=Path)
    parser.add_argument("--kaikki", type=Path)
    parser.add_argument("--extend", action="store_true", help="with --kaikki: keep every card, only add new words")
    parser.add_argument("--limit", type=int, default=20000, help="with --kaikki: how many words the frequency deck has")
    args = parser.parse_args()
    if args.kaikki and not args.lexique:
        parser.error("--kaikki needs --lexique as well")
    for download in filter(None, (args.lexique, args.kaikki)):
        if not download.is_file():
            parser.error(f"no file {download}")
    try:
        changed = rebuilt(
            lexique=args.lexique and args.lexique.resolve(), kaikki=args.kaikki and args.kaikki.resolve(),
            words=("--limit", args.limit, *(["--extend"] if args.extend else [])),
        )
    except RuntimeError as error:
        sys.exit(str(error))
    if args.check:
        for name in changed:
            print(f"{name} is out of date: run python3 tools/build_decks.py")
        sys.exit(1 if changed else 0)
    write(changed)
    if not changed:
        print("Every deck file is what its sources make.")
    ids = subprocess.run([sys.executable, str(ROOT / "tools/update_ids.py")]).returncode
    lock = subprocess.run([sys.executable, str(ROOT / "tools/lock_deck.py")]).returncode
    sys.exit(1 if ids or lock else 0)


if __name__ == "__main__":
    main()
