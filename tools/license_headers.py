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

Our own code is every Kotlin, Kotlin script, Swift and Python file under the folders in ROOTS,
except the files in NOT_CODE, which hold card content or public-domain texts rather than code: card
content is licensed CC BY-SA 4.0 (app/src/main/assets/deck/LICENSE), and neither licence allows
extra terms on it. The FSRS scheduler follows a published reference implementation, so its notice
credits that instead of carrying the text and data mining reservation.
"""
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent

# Where our code lives, and which files there it covers.
ROOTS = ["app", "core", "data", "ui", "desktop", "ios", "tools", ".github/scripts", "."]
SUFFIXES = {".kt", ".kts", ".py", ".swift"}
SKIP_DIRS = {"build", ".gradle", ".git", ".kotlin", ".idea", "__pycache__", "node_modules"}
# Other people's code, copied unchanged with its own notice: the Material icons from tools/copy_icons.py.
THIRD_PARTY = ("ui/src/materialIcons/",)

# Content kept in Python for the build scripts: lessons, topic word lists and reading texts. They
# become the CC BY-SA 4.0 decks, and the originals are in the public domain or openly licensed.
NOT_CODE = {
    "tools/lessons/a1.py",
    "tools/lessons/a2.py",
    "tools/lessons/b1.py",
    "tools/lessons/b2.py",
    "tools/lessons/c1.py",
    "tools/lessons/c2.py",
    "tools/topics/data.py",
    "tools/reading/authors.py",
    "tools/reading/glossary_cards.py",
    "tools/reading/glossary_forms.py",
    "tools/reading/ideas.py",
    "tools/reading/long_reads.py",
    "tools/reading/originals.py",
    "tools/reading/originals_more.py",
    "tools/reading/originals_women.py",
    "tools/reading/retold.py",
    "tools/reading/retold_more.py",
    "tools/reading/retold_women.py",
    "tools/reading/written.py",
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
    if match and SPDX in match.group(1):
        old = [re.sub(r"^# ?", "", line) for line in match.group(1).splitlines()]
        return shebang, [line for line in old if EXTRA_COPYRIGHT.match(line) and line != COPYRIGHT], text[match.end():]
    return shebang, [], text


def with_header(path: Path, text: str) -> str:
    """[text], the contents of [path], with the notice that file should have."""
    rel = relative(path)
    if path.suffix == ".py":
        shebang, extra, rest = split_python(text)
        return shebang + python_header(notice_lines(rel, extra)) + "\n" + rest.lstrip("\n")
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
            if p.suffix in SUFFIXES and relative(p) not in NOT_CODE and not relative(p).startswith(THIRD_PARTY):
                found.add(p)
    return sorted(found)


def main() -> int:
    check = "--check" in sys.argv[1:]
    stale = []
    for path in source_files():
        text = path.read_text(encoding="utf-8")
        wanted = with_header(path, text)
        if wanted != text:
            stale.append(relative(path))
            if not check:
                path.write_text(wanted, encoding="utf-8")
    missing = [name for name in [*NOT_CODE, *CREDITS] if not (ROOT / name).exists()]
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
