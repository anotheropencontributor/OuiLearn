#!/usr/bin/env python3
# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
#
# Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
# the GPL allows.

"""Puts the copyright and licence notice at the top of OuiLearn's own source files.

Run it after adding a source file; CI runs it with --check and fails when a file has no notice or
an outdated one.

    python3 tools/license_headers.py          # add or update the notices
    python3 tools/license_headers.py --check  # only report

Our own code is every Kotlin, Kotlin script, Swift, C and Python file under the folders in ROOTS,
except the files in CONTENT, which hold card content or public-domain texts rather than code. Those
get a notice for CC BY-SA 4.0, the licence of the decks (app/src/main/assets/deck/LICENSE), without
the text and data mining reservation, since CC BY-SA allows no extra terms. The FSRS scheduler
follows a published reference implementation, so its notice credits that instead of carrying the
reservation.

It also fails on a file nobody has decided about: a table in tools/, a Python file in CONTENT_DIRS,
or a file beside the decks that their LICENSE, NOTICE.md, and docs/LICENSING.md don't all name.
"""
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DECK_DIR = ROOT / "app/src/main/assets/deck"

# Where our code lives, and which files there it covers.
ROOTS = ["app", "core", "data", "ui", "desktop", "ios", "tools", ".github/scripts", "."]
SUFFIXES = {".kt", ".kts", ".py", ".swift", ".c", ".cpp", ".sh"}
SKIP_DIRS = {"build", ".gradle", ".git", ".kotlin", ".idea", "__pycache__", "node_modules"}
# Other people's code, copied unchanged with its own notice: the Material icons from tools/copy_icons.py.
THIRD_PARTY = ("ui/src/materialIcons/",)

# What a content file's notice says about where its text comes from.
WRITTEN = "Written for OuiLearn and licensed CC BY-SA 4.0, like the decks it goes into (docs/LICENSING.md)."
ADAPTED = (
    "Material for OuiLearn's decks, some of it adapted from Lexique and Wiktionary (credits in NOTICE.md). "
    "Licensed CC BY-SA 4.0, like the decks (docs/LICENSING.md)."
)
ORIGINALS = (
    "The translations, notes, questions, and glossaries here were written for OuiLearn and are licensed "
    "CC BY-SA 4.0 (docs/LICENSING.md). That licence doesn't cover the original texts: they are in the public "
    "domain, or under the terms their entry names."
)

# Content kept in tools/ for the build scripts. It becomes the CC BY-SA 4.0 decks.
CONTENT = {
    "tools/idioms/construction_groups.tsv": WRITTEN,
    "tools/idioms/families.tsv": WRITTEN,
    "tools/lessons/a1.py": WRITTEN,
    "tools/lessons/a2.py": WRITTEN,
    "tools/lessons/b1.py": WRITTEN,
    "tools/lessons/b2.py": WRITTEN,
    "tools/lessons/c1.py": WRITTEN,
    "tools/lessons/c2.py": WRITTEN,
    "tools/topics/data.py": WRITTEN,
    "tools/topics/places.tsv": WRITTEN,
    "tools/topics/words.tsv": WRITTEN,
    "tools/reading/authors.py": WRITTEN,
    "tools/reading/culture.py": WRITTEN,
    "tools/reading/glossary_cards.py": WRITTEN,
    "tools/reading/glossary_forms.py": WRITTEN,
    "tools/reading/ideas.py": ORIGINALS,
    "tools/reading/jokes.py": WRITTEN,
    "tools/reading/long_reads.py": ORIGINALS,
    "tools/reading/originals.py": ORIGINALS,
    "tools/reading/originals_more.py": ORIGINALS,
    "tools/reading/originals_women.py": ORIGINALS,
    "tools/reading/retold.py": WRITTEN,
    "tools/reading/retold_more.py": WRITTEN,
    "tools/reading/retold_women.py": WRITTEN,
    "tools/reading/topics.py": WRITTEN,
    "tools/reading/written.py": WRITTEN,
    "tools/reading/written_more.py": WRITTEN,
    "tools/card_fronts.tsv": WRITTEN,
    "tools/countries.tsv": WRITTEN,
    "tools/sentence_address.tsv": WRITTEN,
    "tools/sentence_gender.tsv": WRITTEN,
    "tools/sentence_numbers.tsv": WRITTEN,
    "tools/sentence_wordings.tsv": WRITTEN,
    "tools/situation_cards.tsv": WRITTEN,
    "tools/small_words.tsv": WRITTEN,
    "tools/small_words_open.tsv": WRITTEN,
    "tools/small_words_picked.tsv": WRITTEN,
    "tools/small_words_reasons.tsv": WRITTEN,
    **{f"tools/which_tense/{name}": WRITTEN for name in ("a1.txt", "a2.txt", "b1.txt", "b2.txt", "c1.txt", "c2.txt", "compare_story.txt", "compare.tsv", "cues.tsv", "meanings.tsv", "picked.tsv", "reasons.tsv")},
    "tools/accepted_answers.tsv": ADAPTED,
    "tools/cefr_overrides.tsv": ADAPTED,
    **{f"tools/card_order/{level}-{kind}.txt": ADAPTED for level in ("A1", "A2", "B1", "B2", "C1", "C2") for kind in ("words", "phrases")},
    "tools/explicit_meanings.tsv": ADAPTED,
    "tools/feminine.tsv": ADAPTED,
    "tools/gender_pairs.tsv": WRITTEN,
    "tools/forms_kept.tsv": ADAPTED,
    "tools/frequency_fixes.tsv": ADAPTED,
    "tools/known_ids.txt": ADAPTED,
    "tools/own_alternatives.tsv": ADAPTED,
    "tools/own_examples.tsv": ADAPTED,
    "tools/unlisted.tsv": ADAPTED,
    "tools/wiktionary_examples.tsv": ADAPTED,
    "tools/deck_lock/feminines.tsv": ADAPTED,
    "tools/deck_lock/forms.tsv": ADAPTED,
    "tools/deck_lock/frequency.tsv": ADAPTED,
}
# Folders that hold content, and the files there that are scripts under the GPL all the same. The
# sentences in some of them are under CC BY-SA 4.0 in the decks they are built into.
CONTENT_DIRS = ("tools/idioms", "tools/lessons", "tools/reading", "tools/topics")
SCRIPTS_THERE = {
    "tools/idioms/data.py",
    "tools/lessons/grammar.py",
    "tools/lessons/model.py",
    "tools/lessons/order.py",
    "tools/lessons/points.py",
    "tools/lessons/practice.py",
    "tools/lessons/related.py",
    "tools/reading/questions.py",
}
# Lists the checks read, which put nothing in the decks. Like everything else, they are under the GPL.
CHECK_LISTS = {
    "tools/asset_licenses.tsv",
    "tools/install_guide_requirements.txt",
    "tools/license_overrides.tsv",
    "tools/profanity_terms.txt",
}

# Our own code that implements someone else's published work: it credits them, and the text and
# data mining reservation, which is about our own work, is left out.
CREDITS = {
    "core/src/commonMain/kotlin/app/ouilearn/core/srs/Fsrs.kt":
        "It implements FSRS, following the reference implementation py-fsrs by open-spaced-repetition\n"
        "(MIT licence); see NOTICE.md.",
}

COPYRIGHT = "Copyright (C) 2026 Adil Amarsi"
SPDX = "SPDX-License-Identifier: GPL-3.0-only"
CONTENT_SPDX = "SPDX-License-Identifier: CC-BY-SA-4.0"
LICENCE = (
    "This file is part of OuiLearn, free software under the GNU General Public License version 3,\n"
    "with no warranty (see LICENSE)."
)
KEEP = "Keep this notice in every copy (GPL section 7(b))."
MINING = (
    "Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as\n"
    "the GPL allows."
)
# Other people's copyright lines that a header may carry under ours, kept when it is rewritten.
EXTRA_COPYRIGHT = re.compile(r"^Copyright \(C\) .+$")


def relative(path: Path) -> str:
    return path.resolve().relative_to(ROOT).as_posix()


def notice_lines(rel: str, extra_copyright: list[str]) -> list[str]:
    if rel in CONTENT:
        return [COPYRIGHT, *extra_copyright, CONTENT_SPDX, "", *wrap(CONTENT[rel])]
    credit = CREDITS.get(rel)
    paragraphs = [f"{LICENCE} {credit}"] if credit else [f"{LICENCE} {KEEP}", MINING]
    lines = [COPYRIGHT, *extra_copyright, SPDX]
    for paragraph in paragraphs:
        lines.append("")
        # The texts above are split over lines for this file's sake; the notice is wrapped afresh.
        lines.extend(wrap(" ".join(paragraph.split())))
    return lines


def wrap(text: str, width: int = 96) -> list[str]:
    lines, line = [], ""
    for word in text.split(" "):
        if line and len(line) + 1 + len(word) > width:
            lines.append(line)
            line = word
        else:
            line = f"{line} {word}" if line else word
    if line:
        lines.append(line)
    return lines


def kotlin_header(lines: list[str]) -> str:
    inner = "\n".join(f" * {line}" if line else " *" for line in lines)
    return f"/*\n{inner}\n */\n"


def python_header(lines: list[str]) -> str:
    return "\n".join(f"# {line}" if line else "#" for line in lines) + "\n"


def content_notice(rel: str) -> str:
    """The notice of a content file that a script writes, with the blank line after it."""
    return python_header(notice_lines(rel, [])) + "\n"


def split_kotlin(text: str) -> tuple[list[str], str]:
    """The extra copyright lines of the file's current notice, and the text after it."""
    match = re.match(r"/\*\n((?: \*.*\n)*?) \*/\n", text)
    if match and SPDX in match.group(1):
        old = [re.sub(r"^ \* ?", "", line) for line in match.group(1).splitlines()]
        return [line for line in old if EXTRA_COPYRIGHT.match(line) and line != COPYRIGHT], text[match.end():]
    return [], text


def split_python(text: str) -> tuple[str, list[str], str]:
    """The shebang line, the extra copyright lines of the current notice, and the text after it."""
    shebang = ""
    if text.startswith("#!"):
        end = text.index("\n") + 1
        shebang, text = text[:end], text[end:]
    match = re.match(r"((?:#.*\n)+)", text)
    if match and (SPDX in match.group(1) or CONTENT_SPDX in match.group(1)):
        old = [re.sub(r"^# ?", "", line) for line in match.group(1).splitlines()]
        return shebang, [line for line in old if EXTRA_COPYRIGHT.match(line) and line != COPYRIGHT], text[match.end():]
    return shebang, [], text


def with_header(path: Path, text: str) -> str:
    """[text], the contents of [path], with the notice that file should have."""
    rel = relative(path)
    if path.suffix not in {".kt", ".kts", ".swift", ".c", ".cpp"}:
        shebang, extra, rest = split_python(text)
        header = python_header(notice_lines(rel, extra))
        # A table's own comments may follow the notice with no blank line between. They aren't part of it.
        if text.startswith(shebang + header):
            rest = text[len(shebang + header):]
        return shebang + header + "\n" + rest.lstrip("\n")
    extra, rest = split_kotlin(text)
    return kotlin_header(notice_lines(rel, extra)) + "\n" + rest.lstrip("\n")


def source_files() -> list[Path]:
    found = set()
    for top in ROOTS:
        base = ROOT / top
        if top == ".":
            candidates = [p for p in base.iterdir() if p.is_file()]
        else:
            candidates = [p for p in base.rglob("*") if p.is_file() and not SKIP_DIRS & set(p.relative_to(ROOT).parts)]
        for p in candidates:
            if p.suffix in SUFFIXES and not relative(p).startswith(THIRD_PARTY):
                found.add(p)
    found.update(path for path in map(ROOT.joinpath, CONTENT) if path.exists())
    return sorted(found)


def undecided() -> list[str]:
    """Content files whose licence nothing states."""
    problems = []
    tables = {relative(p) for p in (ROOT / "tools").rglob("*") if p.suffix in {".tsv", ".txt"}}
    for name in sorted(tables - CONTENT.keys() - CHECK_LISTS):
        problems.append(f"{name}: no licence stated. Add it to CONTENT (card content, CC BY-SA 4.0) or CHECK_LISTS (only checks read it, GPL)")
    scripts = {relative(p) for folder in CONTENT_DIRS for p in (ROOT / folder).glob("*.py")}
    for name in sorted(scripts - CONTENT.keys() - SCRIPTS_THERE):
        problems.append(f"{name}: no licence stated. Add it to CONTENT (card content, CC BY-SA 4.0) or SCRIPTS_THERE (code, GPL)")
    if problems:
        problems.append(
            "The lists are in tools/license_headers.py. In CONTENT, choose WRITTEN if all of it was written for OuiLearn, ADAPTED if some "
            "comes from Lexique or Wiktionary, and ORIGINALS if it has other authors' texts. Then run python3 tools/license_headers.py."
        )
    for doc in (DECK_DIR / "LICENSE", ROOT / "NOTICE.md", ROOT / "docs/LICENSING.md"):
        text = doc.read_text(encoding="utf-8")
        for path in sorted(DECK_DIR.glob("*.json")):
            if not re.search(rf"(?<![\w.]){re.escape(path.name)}", text):
                problems.append(f"{relative(doc)}: name {path.name} there, and say where it comes from")
    return problems


def main() -> int:
    check = "--check" in sys.argv[1:]
    unknown = undecided()
    if unknown:
        print("\n".join(unknown))
        return 1
    stale = []
    for path in source_files():
        text = path.read_text(encoding="utf-8")
        wanted = with_header(path, text)
        if wanted != text:
            stale.append(relative(path))
            if not check:
                path.write_text(wanted, encoding="utf-8")
    missing = [name for name in [*CONTENT, *SCRIPTS_THERE, *CHECK_LISTS, *CREDITS] if not (ROOT / name).exists()]
    for name in missing:
        print(f"listed in tools/license_headers.py but not found: {name}")
    if check and stale:
        for name in stale:
            print(f"missing or outdated notice: {name}")
        print("Run python3 tools/license_headers.py to fix.")
    elif not check:
        print(f"Updated {len(stale)} file(s).")
    return 1 if missing or (check and stale) else 0


if __name__ == "__main__":
    sys.exit(main())
