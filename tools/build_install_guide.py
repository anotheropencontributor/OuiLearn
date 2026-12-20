#!/usr/bin/env python3
# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
#
# Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
# the GPL allows.

"""Turns docs/INSTALL.md or docs/INSTALL.fr.md into one HTML file for a release's downloads.

The pictures are put inside the file, and links to other files in the repository point to them on
GitHub at the release's tag, so the page reads the same once downloaded. File names in the guide
are written with vX.Y.Z for the version, which becomes the release's tag, so its commands name the
files of that release. Needs Python-Markdown:

    python3 tools/build_install_guide.py docs/INSTALL.md v1.0.0 OuiLearn-Install-Guide-en-v1.0.0.html
"""
import argparse
import base64
import html
import mimetypes
import posixpath
import re
import sys
from pathlib import Path

import markdown
from markdown.extensions.toc import slugify_unicode

ROOT = Path(__file__).resolve().parent.parent
# Stands for the version in the guide's file names (OuiLearn-Windows-vX.Y.Z.msi).
VERSION = "vX.Y.Z"
REPOSITORY = "anotheropencontributor/OuiLearn"

STYLE = """
:root { color-scheme: light dark; --text: #1b1c1f; --muted: #5d5e66; --line: #d8d9e0; --code: #f1f1f5; --link: #2f5597; }
@media (prefers-color-scheme: dark) {
  :root { --text: #e4e4ea; --muted: #a8a9b3; --line: #3a3b42; --code: #24252b; --link: #9db8f2; }
  body { background: #17181c; }
}
body { font: 16px/1.6 system-ui, -apple-system, "Segoe UI", Roboto, sans-serif; color: var(--text); max-width: 46rem; margin: 2.5rem auto; padding: 0 1.25rem; }
h1 { font-size: 2rem; line-height: 1.2; }
h2 { margin-top: 2.5rem; padding-bottom: .3rem; border-bottom: 1px solid var(--line); }
a { color: var(--link); }
code { font: .9em ui-monospace, Menlo, Consolas, monospace; background: var(--code); padding: .1em .3em; border-radius: 4px; }
pre { background: var(--code); padding: .8rem 1rem; border-radius: 8px; overflow-x: auto; }
pre code { padding: 0; }
table { border-collapse: collapse; width: 100%; }
th, td { text-align: left; vertical-align: top; padding: .45rem .6rem; border-bottom: 1px solid var(--line); }
img { max-width: 100%; height: auto; }
"""


def rewrite_links(text: str, source: Path, tag: str) -> str:
    """Points relative links at the file on GitHub, and puts relative pictures inside the page."""
    folder = source.parent

    def target(path: str) -> str | None:
        if re.match(r"[a-z]+:|#|/", path):
            return None
        return posixpath.normpath(posixpath.join(folder.relative_to(ROOT).as_posix(), path))

    def picture(path: str) -> str:
        file = ROOT / target(path)
        kind = mimetypes.guess_type(file.name)[0] or "application/octet-stream"
        return f"data:{kind};base64,{base64.b64encode(file.read_bytes()).decode('ascii')}"

    def markdown_link(match: re.Match) -> str:
        bang, label, path = match.group(1), match.group(2), match.group(3)
        resolved = target(path.split("#")[0]) if path.split("#")[0] else None
        if resolved is None:
            return match.group(0)
        if bang:
            return f"![{label}]({picture(path)})"
        anchor = "#" + path.split("#", 1)[1] if "#" in path else ""
        return f"[{label}](https://github.com/{REPOSITORY}/blob/{tag}/{resolved}{anchor})"

    def html_picture(match: re.Match) -> str:
        path = match.group(1)
        return match.group(0) if target(path) is None else f'src="{picture(path)}"'

    # Notes to whoever edits the guide stay in the Markdown file.
    text = re.sub(r"\n?<!--.*?-->\n?", "\n", text, flags=re.DOTALL)
    text = re.sub(r"(!?)\[([^\]]*)\]\(([^)\s]+)\)", markdown_link, text)
    return re.sub(r'src="([^"]+)"', html_picture, text)


def build(source: Path, tag: str) -> str:
    text = source.read_text(encoding="utf-8").replace(VERSION, tag)
    title = re.search(r"^# (.+)$", text, re.MULTILINE).group(1)
    language = "fr" if source.name.endswith(".fr.md") else "en"
    body = markdown.markdown(
        rewrite_links(text, source, tag),
        extensions=["tables", "fenced_code", "toc"],
        # GitHub keeps accented letters in heading anchors, so links like #vérifier-… work in both.
        extension_configs={"toc": {"slugify": slugify_unicode}},
        output_format="html",
    )
    heading = f"OuiLearn {tag}"
    return (
        f'<!DOCTYPE html>\n<html lang="{language}">\n<head>\n<meta charset="utf-8">\n'
        f'<meta name="viewport" content="width=device-width, initial-scale=1">\n'
        f"<title>{html.escape(title)} · {html.escape(heading)}</title>\n<style>{STYLE}</style>\n</head>\n"
        f"<body>\n{body}\n</body>\n</html>\n"
    )


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("source", type=Path, help="docs/INSTALL.md or docs/INSTALL.fr.md")
    parser.add_argument("tag", help="the release's tag, such as v1.0.0")
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    args.output.write_text(build(args.source.resolve(), args.tag), encoding="utf-8")
    return 0


if __name__ == "__main__":
    sys.exit(main())
