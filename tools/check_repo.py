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

"""Repo-wide preventative checks for content, localisation, privacy, and Compose patterns.

Runs fast (< 1 s) in CI before Gradle so regressions fail immediately.
"""
import json
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DECK_DIR = ROOT / "app/src/main/assets/deck"
RES_DIR = ROOT / "app/src/main/res"

FORMAT_SPEC = re.compile(r"%(?:\d+\$)?[-#+ 0,(]*\d*(?:\.\d+)?[a-zA-Z]")
# French singular/plural drift: %d or %1$d followed by a hardcoded plural noun in a <string>.
FR_HARDCODED_PLURAL = re.compile(
    r"%(?:1\$)?d\s+(?:mots|cartes|jours|heures|minutes|leçons|textes|erreurs|questions|éléments|situations|thèmes|rappels|fois\s+par)\b",
    re.IGNORECASE,
)


def parse_strings(path: Path) -> tuple[dict[str, tuple[str, bool]], dict[str, dict[str, str]]]:
    tree = ET.parse(path)
    root = tree.getroot()
    strings: dict[str, tuple[str, bool]] = {}
    plurals: dict[str, dict[str, str]] = {}
    for elem in root:
        name = elem.attrib.get("name", "")
        if elem.tag == "string":
            translatable = elem.attrib.get("translatable", "true").lower() != "false"
            strings[name] = ("".join(elem.itertext()), translatable)
        elif elem.tag == "plurals":
            plurals[name] = {
                item.attrib.get("quantity", ""): "".join(item.itertext())
                for item in elem.findall("item")
            }
    return strings, plurals


def format_placeholders(text: str) -> list[str]:
    # Ignore literal %%
    cleaned = text.replace("%%", "")
    return sorted(FORMAT_SPEC.findall(cleaned))


def check_strings(errors: list[tuple[str, str]]) -> None:
    en_path = RES_DIR / "values/strings.xml"
    fr_path = RES_DIR / "values-fr/strings.xml"
    ca_path = RES_DIR / "values-fr-rCA/strings.xml"

    en_s, en_p = parse_strings(en_path)
    fr_s, fr_p = parse_strings(fr_path)
    ca_s, ca_p = parse_strings(ca_path)

    en_trans = {k for k, (_, t) in en_s.items() if t}
    for label, lang_s, lang_p in [("values-fr", fr_s, fr_p), ("values-fr-rCA", ca_s, ca_p)]:
        missing_s = sorted(en_trans - set(lang_s))
        extra_s = sorted(set(lang_s) - set(en_s))
        if missing_s:
            errors.append(("Strings parity", f"{label}/strings.xml is missing keys: {', '.join(missing_s[:10])}"))
        if extra_s:
            errors.append(("Strings parity", f"{label}/strings.xml has unknown keys: {', '.join(extra_s[:10])}"))

        missing_p = sorted(set(en_p) - set(lang_p))
        extra_p = sorted(set(lang_p) - set(en_p))
        if missing_p:
            errors.append(("Strings parity", f"{label}/strings.xml is missing plurals: {', '.join(missing_p[:10])}"))
        if extra_p:
            errors.append(("Strings parity", f"{label}/strings.xml has unknown plurals: {', '.join(extra_p[:10])}"))

        for key in sorted(en_trans & set(lang_s)):
            en_ph = format_placeholders(en_s[key][0])
            fr_ph = format_placeholders(lang_s[key][0])
            if en_ph != fr_ph:
                errors.append(("Format placeholders", f"{label}/strings.xml:{key} has {fr_ph}, expected {en_ph}"))

        for key in sorted(set(en_p) & set(lang_p)):
            for qty, text in lang_p[key].items():
                ref = en_p[key].get(qty) or en_p[key].get("other", "")
                en_ph = format_placeholders(ref)
                fr_ph = format_placeholders(text)
                if en_ph != fr_ph:
                    errors.append(("Format placeholders", f"{label}/strings.xml:{key}[{qty}] has {fr_ph}, expected {en_ph}"))

    # English XML rules: no em dashes, no unescaped ASCII double quotes (aapt2 strips them).
    for key, (val, _) in en_s.items():
        if "—" in val:
            errors.append(("English style", f"values/strings.xml:{key} contains an em dash (—)"))
        if re.search(r'(?<!\\)"', val):
            errors.append(("English XML quotes", f"values/strings.xml:{key} has unescaped ASCII quote; use curly “…”"))
    for key, items in en_p.items():
        for qty, val in items.items():
            if "—" in val:
                errors.append(("English style", f"values/strings.xml:{key}[{qty}] contains an em dash (—)"))
            if re.search(r'(?<!\\)"', val):
                errors.append(("English XML quotes", f"values/strings.xml:{key}[{qty}] has unescaped ASCII quote; use curly “…”"))

    # French XML rules: curly apostrophes, no hardcoded plural nouns with %d in <string>, and FR vs FR-CA spacing.
    # Strip URLs (https://...) before checking space before ':'.
    url_re = re.compile(r"https?://\S+")
    fr_bad_space = re.compile(r"(?<!\u00A0) [?!;:]|« | »")
    ca_bad_space = re.compile(r"[ \u00A0][?!;]")
    for label, lang_s, lang_p in [("values-fr", fr_s, fr_p), ("values-fr-rCA", ca_s, ca_p)]:
        for key, (val, _) in lang_s.items():
            if "'" in val:
                errors.append(("French typography", f"{label}/strings.xml:{key} uses straight apostrophe; use curly ’"))
            if FR_HARDCODED_PLURAL.search(val):
                errors.append(("French plurals", f"{label}/strings.xml:{key} uses %d with a hardcoded plural noun; use <plurals>"))
            cleaned = url_re.sub("", val)
            if label == "values-fr" and fr_bad_space.search(cleaned):
                errors.append(("French typography", f"{label}/strings.xml:{key} uses regular space before : ; ? ! or inside « »; use non-breaking space"))
            if label == "values-fr-rCA" and ca_bad_space.search(cleaned):
                errors.append(("Québec typography", f"{label}/strings.xml:{key} has space before ? ! ; (Québec French omits it)"))
        for key, items in lang_p.items():
            for qty, val in items.items():
                if "'" in val:
                    errors.append(("French typography", f"{label}/strings.xml:{key}[{qty}] uses straight apostrophe; use curly ’"))
                cleaned = url_re.sub("", val)
                if label == "values-fr" and fr_bad_space.search(cleaned):
                    errors.append(("French typography", f"{label}/strings.xml:{key}[{qty}] uses regular space before : ; ? ! or inside « »; use non-breaking space"))
                if label == "values-fr-rCA" and ca_bad_space.search(cleaned):
                    errors.append(("Québec typography", f"{label}/strings.xml:{key}[{qty}] has space before ? ! ; (Québec French omits it)"))


def check_decks(errors: list[tuple[str, str]]) -> None:
    index = json.loads((DECK_DIR / "index.json").read_text(encoding="utf-8"))
    all_entries: dict[str, dict] = {}
    core_terms: set[str] = set()

    for meta in index["decks"]:
        deck_path = DECK_DIR / meta["file"]
        deck = json.loads(deck_path.read_text(encoding="utf-8"))
        if deck["id"] != meta["id"] or deck["version"] != meta["version"]:
            errors.append(("Deck version", f"index.json has {meta['id']} v{meta['version']}, but {meta['file']} is {deck['id']} v{deck['version']}"))
        for entry in deck["entries"]:
            all_entries[entry["id"]] = entry
            if deck["id"] == "core":
                core_terms.add(entry["term"].strip().lower().replace("’", "'"))
            for gloss in entry.get("en", []):
                if "—" in gloss:
                    errors.append(("English style", f"{meta['file']}:{entry['id']} English gloss contains an em dash (—)"))
            note = entry.get("note") or ""
            if "—" in note:
                errors.append(("English style", f"{meta['file']}:{entry['id']} note contains an em dash (—)"))

    # Check grammar.json does not duplicate core.json terms (unless it adds elided forms not in forms.json, e.g. puisqu').
    grammar = json.loads((DECK_DIR / "grammar.json").read_text(encoding="utf-8"))
    for g in grammar.get("words", []):
        norm = g["term"].strip().lower().replace("’", "'")
        if norm in core_terms and not g.get("forms"):
            errors.append(("Grammar duplicate", f"grammar.json duplicates core.json entry « {g['term']} »"))

    # Check reading.json English text has no em dashes.
    reading = json.loads((DECK_DIR / "reading.json").read_text(encoding="utf-8"))
    for text in reading.get("texts", []):
        tid = text["id"]
        if "—" in (text.get("note") or ""):
            errors.append(("English style", f"reading.json:{tid} note contains an em dash (—)"))
        for i, p in enumerate(text.get("paragraphs", [])):
            if "—" in (p.get("en") or ""):
                errors.append(("English style", f"reading.json:{tid} paragraph {i + 1} English translation contains an em dash (—)"))
        for g in text.get("glossary", []):
            if "—" in (g.get("en") or ""):
                errors.append(("English style", f"reading.json:{tid} glossary « {g['term']} » contains an em dash (—)"))

    # Check cefr_overrides.tsv integrity and that all overrides are applied.
    overrides_path = ROOT / "tools/cefr_overrides.tsv"
    if overrides_path.exists():
        seen: set[str] = set()
        for lineno, line in enumerate(overrides_path.read_text(encoding="utf-8").splitlines(), 1):
            stripped = line.strip()
            if not stripped or stripped.startswith("#"):
                continue
            parts = stripped.split("\t")
            if len(parts) < 2:
                errors.append(("CEFR overrides", f"tools/cefr_overrides.tsv:{lineno}: malformed line"))
                continue
            eid, level = parts[0].strip(), parts[1].strip()
            if eid in seen:
                errors.append(("CEFR overrides", f"tools/cefr_overrides.tsv:{lineno}: duplicate entry {eid}"))
            seen.add(eid)
            entry = all_entries.get(eid)
            if entry is None:
                errors.append(("CEFR overrides", f"tools/cefr_overrides.tsv:{lineno}: unknown entry {eid}"))
            elif entry.get("level") != level:
                errors.append(("CEFR overrides", f"tools/cefr_overrides.tsv:{lineno}: {eid} is {entry.get('level')} in deck, expected {level} (run apply_cefr_overrides.py)"))


    # Unlisted entries (tools/unlisted.tsv) must be marked in the decks and kept out of topics.
    unlisted_path = ROOT / "tools/unlisted.tsv"
    if unlisted_path.exists():
        listed_ids = {line.split("\t")[0].strip() for line in unlisted_path.read_text(encoding="utf-8").splitlines()
                      if line.strip() and not line.startswith("#")}
        for eid in sorted(listed_ids):
            if eid not in all_entries:
                errors.append(("Unlisted", f"tools/unlisted.tsv: unknown entry {eid}"))
            elif not all_entries[eid].get("unlisted"):
                errors.append(("Unlisted", f"{eid} is in tools/unlisted.tsv but not marked (run apply_unlisted.py)"))
        for eid, entry in all_entries.items():
            if entry.get("unlisted") and eid not in listed_ids:
                errors.append(("Unlisted", f"{eid} is marked unlisted but not in tools/unlisted.tsv"))
        for eid, entry in all_entries.items():
            if entry.get("unlisted"):
                continue
            for field in ("synonyms", "antonyms", "variants"):
                for alt in entry.get(field, []):
                    if alt.get("register") == "vulgaire":
                        errors.append(("Unlisted", f"{eid} lists the vulgar {field[:-1]} « {alt['term']} »; vulgar words only go on unlisted cards"))
        topics = json.loads((DECK_DIR / "topics.json").read_text(encoding="utf-8"))
        for topic in topics.get("topics", []):
            for eid in topic["entries"]:
                if eid in listed_ids:
                    errors.append(("Unlisted", f"topic {topic['id']} lists the unlisted entry {eid}"))


def check_settings_and_docs(errors: list[tuple[str, str]]) -> None:
    # 1. Every DataStore key in SettingsRepository.Keys must be both read() and write() so backups never drop a setting.
    sr_text = (ROOT / "app/src/main/kotlin/app/ouilearn/data/SettingsRepository.kt").read_text(encoding="utf-8")
    read_match = re.search(r"private fun read\(.*?\n    \}", sr_text, re.DOTALL)
    write_match = re.search(r"private fun write\(.*?\n    \}", sr_text, re.DOTALL)
    keys_match = re.search(r"private object Keys \{.*?\n    \}", sr_text, re.DOTALL)
    if read_match and write_match and keys_match:
        read_body = read_match.group(0)
        write_body = write_match.group(0)
        for m in re.finditer(r"val\s+(\w+)\s*=\s*\w+PreferencesKey\(\"([^\"]+)\"\)", keys_match.group(0)):
            prop, _key = m.group(1), m.group(2)
            ref = f"Keys.{prop}"
            if ref not in read_body:
                errors.append(("Settings backup", f"SettingsRepository.kt: {ref} is never read in read()"))
            if ref not in write_body:
                errors.append(("Settings backup", f"SettingsRepository.kt: {ref} is never written in write()"))

    # 2. README.md and English full_description.txt lesson/reading counts must match lessons.json and reading.json.
    lesson_count = len(json.loads((DECK_DIR / "lessons.json").read_text(encoding="utf-8")).get("lessons", []))
    reading_count = len(json.loads((DECK_DIR / "reading.json").read_text(encoding="utf-8")).get("texts", []))
    for doc_rel in ("README.md", "fastlane/metadata/android/en-US/full_description.txt"):
        doc = (ROOT / doc_rel).read_text(encoding="utf-8")
        for m in re.finditer(r"\b(\d+)\s+lessons\b", doc):
            if int(m.group(1)) != lesson_count:
                errors.append(("Doc counts", f"{doc_rel}: says '{m.group(0)}', but lessons.json has {lesson_count}"))
        for m in re.finditer(r"\b(\d+)\s+stories\b", doc):
            if int(m.group(1)) != reading_count:
                errors.append(("Doc counts", f"{doc_rel}: says '{m.group(0)}', but reading.json has {reading_count}"))


def check_architecture_and_compose(errors: list[tuple[str, str]]) -> None:
    # 1. core/src/commonMain must stay platform-free.
    common_main = ROOT / "core/src/commonMain"
    for kt in sorted(common_main.rglob("*.kt")):
        for lineno, line in enumerate(kt.read_text(encoding="utf-8").splitlines(), 1):
            s = line.strip()
            if s.startswith("import android.") or s.startswith("import java.") or s.startswith("import javax."):
                errors.append(("Core purity", f"{kt.relative_to(ROOT)}:{lineno}: platform import in commonMain ({s})"))

    # 2. No INTERNET permission in AndroidManifest.xml.
    manifest = (ROOT / "app/src/main/AndroidManifest.xml").read_text(encoding="utf-8")
    if "android.permission.INTERNET" in manifest:
        errors.append(("Privacy", "AndroidManifest.xml must not declare android.permission.INTERNET"))

    # 3. No Activity.recreate() outside AppLanguage.kt (Android 12 locale-switch fallback).
    app_kt = ROOT / "app/src/main/kotlin"
    for kt in sorted(app_kt.rglob("*.kt")):
        if kt.name == "AppLanguage.kt":
            continue
        rel = kt.relative_to(ROOT)
        text = kt.read_text(encoding="utf-8")
        for lineno, line in enumerate(text.splitlines(), 1):
            stripped = line.strip()
            if stripped.startswith("//") or stripped.startswith("*"):
                continue
            if ".recreate()" in stripped or "recreate()" in stripped and "Activity" in text:
                errors.append(("Navigation", f"{rel}:{lineno}: avoid Activity.recreate(); navigate cleanly instead"))

    # 4. Compose UI & accessibility checks under app/src/main/kotlin/app/ouilearn/ui/.
    ui_dir = app_kt / "app/ouilearn/ui"
    for kt in sorted(ui_dir.rglob("*.kt")):
        rel = kt.relative_to(ROOT)
        text = kt.read_text(encoding="utf-8")
        lines = text.splitlines()
        for lineno, line in enumerate(lines, 1):
            stripped = line.strip()
            if stripped.startswith("//") or stripped.startswith("*"):
                continue
            if "Locale.getDefault(" in stripped:
                errors.append(("Compose lint", f"{rel}:{lineno}: use LocalLocale.current instead of Locale.getDefault()"))
            if "context.getString(" in stripped:
                errors.append(("Compose lint", f"{rel}:{lineno}: use stringResource() instead of context.getString()"))
            if "IconButton(" in stripped:
                window = "\n".join(lines[lineno - 1 : min(len(lines), lineno + 5)])
                if "contentDescription = null" in window:
                    errors.append(("Accessibility", f"{rel}:{lineno}: IconButton icon must have a localised contentDescription"))
            if "LinearProgressIndicator(" in stripped:
                # Look ahead up to 12 lines for the matching call block to see if it's determinate and sets drawStopIndicator.
                window = "\n".join(lines[lineno - 1 : min(len(lines), lineno + 12)])
                if "progress =" in window and "drawStopIndicator" not in window:
                    errors.append(("Compose UI", f"{rel}:{lineno}: determinate LinearProgressIndicator must set drawStopIndicator = {{}}"))


def main() -> int:
    errors: list[tuple[str, str]] = []
    check_strings(errors)
    check_decks(errors)
    check_settings_and_docs(errors)
    check_architecture_and_compose(errors)
    for title, msg in errors:
        print(f"::error title={title}::{msg}")
    if not errors:
        print("check_repo.py: all checks passed.")
    return 1 if errors else 0


if __name__ == "__main__":
    sys.exit(main())
