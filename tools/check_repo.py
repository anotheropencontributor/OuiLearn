#!/usr/bin/env python3
# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
#
# Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
# the GPL allows.

"""Repo-wide preventative checks for content, localisation, privacy, and Compose patterns.

Runs in a few seconds in CI, before Gradle, so regressions fail at once.
"""
import json
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DECK_DIR = ROOT / "app/src/main/assets/deck"
# Every interface string; tools/build_android_strings.py copies the few Android shows into app/src/main/res.
STRINGS_DIR = ROOT / "ui/src/commonMain/composeResources"

# Sexual or crude slang in English, which a listed card only has among its explicit meanings.
SLANG_MEANING = re.compile(
    r"\b(cunnilingu\w*|fellat\w*|pimp(?:s|ing)?|boner|pubes|fornicat\w*|sex (?:position|work\w*)|crap(?:py|piness)?|blow ?jobs?|"
    r"hand ?jobs?|shag(?:s|ged|ging)?|wank\w*|fuck\w*|shit\w*|cunt\w*|pussy|boobs?|whore\w*|slut\w*)\b",
    re.IGNORECASE,
)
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
    en_path = STRINGS_DIR / "values/strings.xml"
    fr_path = STRINGS_DIR / "values-fr/strings.xml"
    ca_path = STRINGS_DIR / "values-fr-rCA/strings.xml"

    en_s, en_p = parse_strings(en_path)
    fr_s, fr_p = parse_strings(fr_path)
    ca_s, ca_p = parse_strings(ca_path)

    en_trans = {k for k, (_, t) in en_s.items() if t}
    # The Québec copy holds only the strings Québec changes; Compose takes the rest from values-fr.
    ca_full_s = {**fr_s, **ca_s}
    ca_full_p = {**fr_p, **ca_p}
    for label, lang_s, lang_p in [("values-fr", fr_s, fr_p), ("values-fr-rCA", ca_full_s, ca_full_p)]:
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

    # Compose Multiplatform fills in only numbered placeholders (%1$s, %2$d) and reads \' as a backslash.
    for label in ("values", "values-fr", "values-fr-rCA"):
        raw = (STRINGS_DIR / label / "strings.xml").read_text(encoding="utf-8")
        for key in re.findall(r'name="(\w+)"[^>]*>[^<]*\*\*', raw):
            errors.append(("Strings", f"{label}/strings.xml:{key} has **, which the app shows as it is: put a button's name in quotation marks"))
        for spec in sorted(set(FORMAT_SPEC.findall(raw.replace("%%", "")))):
            if not re.fullmatch(r"%\d+\$[ds]", spec):
                errors.append(("Placeholders", f"{label}/strings.xml uses {spec}; write numbered placeholders such as %1$s or %1$d"))
        if "\\'" in raw:
            errors.append(("Apostrophes", f"{label}/strings.xml has \\'; write the apostrophe as it is"))

    # English XML rules: no em dashes, no unescaped ASCII double quotes (aapt2 strips them from the Android copies),
    # and curly apostrophes, as in the French files.
    for key, (val, _) in en_s.items():
        if "—" in val:
            errors.append(("English style", f"values/strings.xml:{key} contains an em dash (—)"))
        if re.search(r'(?<!\\)"', val):
            errors.append(("English XML quotes", f"values/strings.xml:{key} has unescaped ASCII quote; use curly “…”"))
        if "'" in val:
            errors.append(("English typography", f"values/strings.xml:{key} uses straight apostrophe; use curly ’"))
    for key, items in en_p.items():
        for qty, val in items.items():
            if "—" in val:
                errors.append(("English style", f"values/strings.xml:{key}[{qty}] contains an em dash (—)"))
            if re.search(r'(?<!\\)"', val):
                errors.append(("English XML quotes", f"values/strings.xml:{key}[{qty}] has unescaped ASCII quote; use curly “…”"))
            if "'" in val:
                errors.append(("English typography", f"values/strings.xml:{key}[{qty}] uses straight apostrophe; use curly ’"))

    # French XML rules: curly apostrophes, no hardcoded plural nouns with %d in <string>, and FR vs FR-CA spacing.
    # Strip URLs (https://...) before checking space before ':'.
    url_re = re.compile(r"https?://\S+")
    fr_bad_space = re.compile(r"(?<!\u00A0) [?!;:]|« | »")
    ca_bad_space = re.compile(r"[ \u00A0][?!;]")
    for label, lang_s, lang_p in [("values-fr", fr_s, fr_p), ("values-fr-rCA", ca_full_s, ca_full_p)]:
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


# A synonym whose label is meant to differ from the one on its own card, and why.
OTHER_LABELS: dict[tuple[str, str], str] = {
    ("cuisiniere", "poêle"): "Québec's word for the appliance; the card has the frying pan and the stove that heats",
    ("lx-tank-noun", "char"): "said everywhere for the army's char; the card's own label is for the car",
    ("lx-babiller-verb", "jaser"): "said everywhere for babbling; the card's own label is for chatting",
    ("tp-planter", "geler"): "only for a computer; the card is for ice and for being cold",
    ("lx-parking-noun", "stationnement"): "the act of parking has no region, the place is Québec's word",
    ("lx-cabillaud-noun", "morue"): "in France morue is mostly the salted fish, in Québec it is the fresh one too",
    ("lx-hypotheque-noun", "prêt immobilier"): "France's word for the loan, which Québec calls an hypothèque",
    ("stationnement", "parking"): "France's word beside Québec's, though Québec's media use it",
    ("tp-emploi-du-temps", "horaire"): "in France an horaire is for trains and shops, not for school",
    ("tp-pret-immobilier", "hypothèque"): "in France it is the charge on the home, not the loan",
}
WORD_CLASSES = ("nom", "adjectif", "verbe", "adverbe")
MARKS = {"informal": {"familier", "populaire"}, "slang": {"familier", "populaire"}, "vulgar": {"vulgaire"},
         "literary": {"littéraire"}, "formal": {"soutenu"}, "France": {"fr"}, "Québec": {"qc"}}


def check_alternative_labels(entries: dict[str, dict], errors: list[tuple[str, str]]) -> None:
    """A synonym, opposite, or variant has the register and region of its own card. Where that card has none,
    one of its meanings may say it instead: « stop » is « (France, informal) hitchhiking »."""
    app_code = (ROOT / "core/src/commonMain/kotlin/app/ouilearn/core/deck/AlternativeCards.kt").read_text(encoding="utf-8")
    other_senses = {(entry_id, term) for entry_id, terms in re.findall(r'"([\w-]+)" to setOf\((.*?)\)', app_code)
                    for term in re.findall(r'"([^"]+)"', terms)}
    listed = [e for e in entries.values() if e.get("type") != "sentence" and (e.get("rare") or not e.get("unlisted"))]
    by_term: dict[str, list[dict]] = {}
    for entry in listed:
        by_term.setdefault(entry["term"].lower(), []).append(entry)

    def labels(item: dict) -> dict[str, str]:
        found = {"register": item.get("register"), "region": item.get("region")}
        return {k: v for k, v in found.items() if v not in (None, "courant", "all")}

    def agree(entry: dict, alternative: dict, card: dict) -> bool:
        wanted, own = labels(alternative), labels(card)
        in_meanings = {mark for gloss in card["en"] + card.get("explicit", []) for note in re.findall(r"\(([^)]*)\)", gloss)
                       for word, marks in MARKS.items() if re.search(rf"\b{word}\b", note) for mark in marks}
        # Québec's « chandail » calls « pull » France's word, though « pull » has no label: Québec's media use it.
        if entry.get("region") == "qc" and wanted.get("region") == "fr":
            in_meanings.add("fr")
        return all(wanted.get(k) == own.get(k) or (k not in own and wanted[k] in in_meanings) for k in wanted.keys() | own.keys())

    used = set()
    for entry in listed:
        for field in ("synonyms", "antonyms", "variants"):
            for alternative in entry.get(field, []):
                key = (entry["id"], alternative["term"])
                if key in other_senses:
                    continue
                cards = [c for c in by_term.get(alternative["term"].lower(), []) if c["id"] != entry["id"]]
                if entry.get("pos") in WORD_CLASSES:
                    cards = [c for c in cards if c.get("pos") == entry["pos"] or c.get("pos") not in WORD_CLASSES]
                if alternative.get("card"):
                    cards = [c for c in cards if c["id"] == alternative["card"]]
                if not cards or any(agree(entry, alternative, card) for card in cards):
                    continue
                if key in OTHER_LABELS:
                    used.add(key)
                    continue
                shown = [", ".join(labels(x).values()) or "no label" for x in (alternative, cards[0])]
                errors.append(("Labels", f"{entry['id']}: « {alternative['term']} » has {shown[0]}, but {cards[0]['id']} has {shown[1]}"))
    for entry_id, term in sorted(OTHER_LABELS.keys() - used):
        errors.append(("Labels", f"check_repo.py OTHER_LABELS: ({entry_id}, « {term} ») is no longer needed"))


IN_GUILLEMETS = re.compile("«[^»]*»")
BRACKETS = re.compile(r"\([^()]*\)")
VERB_START = re.compile(r"(not )?to\b|(can|could|may|must|shall|should|will)\b", re.IGNORECASE)


def bare_verbs(entry: dict, gloss: str) -> list[str]:
    """What a verb's meaning lists without "to": "end" and "complete" in "to finish, end, complete"."""
    wordings = [w.strip() for w in re.split("[,;]", BRACKETS.sub("", gloss))]
    if not (entry.get("pos") or "").startswith("verb") or not wordings[0].startswith(("to ", "not to ")):
        return []
    return [w for w in wordings if w and not VERB_START.match(w)]


def check_decks(errors: list[tuple[str, str]]) -> None:
    sys.path.insert(0, str(ROOT / "tools"))
    import card_standards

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
                for part in bare_verbs(entry, gloss):
                    errors.append(("Verb meanings", f"{meta['file']}:{entry['id']} « {gloss} » needs \"to\" before \"{part}\", or Conjugation practice refuses it"))
            for fault in card_standards.faults(entry):
                errors.append(("Card standards", f"{meta['file']}:{entry['id']} {fault}"))
            # In a French dialogue, the dash opens an answer.
            if "—" in IN_GUILLEMETS.sub("", entry.get("notes") or ""):
                errors.append(("English style", f"{meta['file']}:{entry['id']} note contains an em dash (—)"))

    # Check grammar.json does not duplicate core.json terms (unless it adds elided forms not in forms.json, e.g. puisqu').
    grammar = json.loads((DECK_DIR / "grammar.json").read_text(encoding="utf-8"))
    # « un » is the article, and the number one has a card of its own. A word with a `card` says which card teaches it.
    also_a_card = {"un"}
    for g in grammar.get("words", []):
        norm = g["term"].strip().lower().replace("’", "'")
        if norm in core_terms and not g.get("forms") and norm not in also_a_card and "card" not in g:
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

    check_alternative_labels(all_entries, errors)

    # The meanings in frequency_fixes.tsv and the builder's label exceptions must be in frequency.json.
    sys.path.insert(0, str(ROOT / "tools"))
    import apply_frequency_fixes

    seen_fixes: set[tuple[str, str]] = set()
    for lineno, line in enumerate((ROOT / "tools/frequency_fixes.tsv").read_text(encoding="utf-8").splitlines(), 1):
        if line.strip() and not line.startswith("#"):
            key = tuple(line.split("\t")[:2])
            if key in seen_fixes:
                errors.append(("Frequency fixes", f"tools/frequency_fixes.tsv:{lineno}: a second row for {key[0]} ({key[1]}); only the last one counts"))
            seen_fixes.add(key)
    frequency = [e for e in all_entries.values() if e["id"].startswith("lx-")]
    for entry, field, value in apply_frequency_fixes.differences(frequency):
        errors.append(("Frequency fixes", f"{entry['id']} {field} is {entry.get(field)!r}, tools want {value!r} (run build_decks.py)"))
    for message in apply_frequency_fixes.problems(frequency):
        errors.append(("Own alternatives", f"tools/own_alternatives.tsv: {message}"))

    import copy
    # Every example shows the card's own word: fit_examples.py has nothing to change in frequency.json, and
    # the hand-written cards don't have « Désolée », the adjective, on a verb card either.
    import fit_examples
    fitted = copy.deepcopy({"entries": frequency})
    dropped, added = fit_examples.fit(fitted)
    if fitted["entries"] != frequency:
        errors.append(("Examples", f"frequency.json: {dropped} examples don't fit their card and {added} could be added (run build_decks.py)"))
    lx_ids = {e["id"]: e for e in frequency}
    for entry_id, examples in fit_examples.OWN_EXAMPLES.items():
        if entry_id not in lx_ids:
            errors.append(("Examples", f"own_examples.tsv has {entry_id}, which is no frequency card"))
            continue
        for example in examples:
            if not fit_examples.fits(lx_ids[entry_id]["en"], example, lx_ids[entry_id]["term"]):
                errors.append(("Examples", f"own_examples.tsv: « {example['fr']} » doesn't use a meaning of {entry_id}"))
    # The list of those Wiktionary has too, which docs/LICENSING.md sends people to, names rows that are still there.
    own_rows = {(entry_id, example["fr"]) for entry_id, examples in fit_examples.OWN_EXAMPLES.items() for example in examples}
    for line in (ROOT / "tools/wiktionary_examples.tsv").read_text(encoding="utf-8").splitlines():
        if line.strip() and not line.startswith("#") and tuple(line.split("\t")) not in own_rows:
            entry_id, _, french = line.partition("\t")
            errors.append(("Examples", f"tools/wiktionary_examples.tsv lists « {french} » for {entry_id}, but own_examples.tsv no longer has it. Copy the new French there if it is still Wiktionary's sentence, corrected, or delete the row if you wrote a new one"))
    readings = fit_examples.Readings()
    for entry in all_entries.values():
        if entry["id"].startswith("lx-"):
            continue
        for example in entry.get("examples", []):
            if (entry["term"], example["fr"]) not in fit_examples.KEEP and not readings.shows(entry, example):
                errors.append(("Examples", f"{entry['id']}: « {example['fr']} » has « {entry['term']} » only as another word"))

    # The feminines from feminine.tsv and forms.json must be on the cards (apply_feminines.py).
    import apply_feminines
    listed, adjective_forms = apply_feminines.read_list(), apply_feminines.adjective_forms()
    for entry_id in sorted(set(listed) - set(all_entries)):
        errors.append(("Feminines", f"tools/feminine.tsv: {entry_id} is not in any deck"))
    for entry in all_entries.values():
        if apply_feminines.apply(copy.deepcopy(entry), *apply_feminines.feminine_of(entry, listed, adjective_forms)):
            errors.append(("Feminines", f"{entry['id']} doesn't have the feminine tools/feminine.tsv or forms.json give it (run build_decks.py)"))

    # Two nouns that are each other's masculine and feminine name each other (apply_gender_pairs.py).
    import apply_gender_pairs
    pairs = apply_gender_pairs.read_list()
    if unfit := apply_gender_pairs.problems(all_entries, pairs):
        errors += [("Feminines", message) for message in unfit]
    else:
        counterparts = apply_gender_pairs.counterparts(all_entries, pairs)
        for entry in all_entries.values():
            if apply_gender_pairs.apply(copy.deepcopy(entry), counterparts):
                errors.append(("Feminines", f"{entry['id']} doesn't name the word tools/gender_pairs.tsv pairs it with (run build_decks.py)"))

    # A verb's infinitive is no form of another verb, and the readings build_forms.py takes out stay out.
    # Lexique has such rows (« passer » under prendre), and a tap on the word then opened the wrong card.
    import build_forms
    readings = json.loads((DECK_DIR / "forms.json").read_text(encoding="utf-8"))["forms"]
    infinitives: dict[str, set[str]] = {}
    for entry in all_entries.values():
        if entry.get("pos") == "verbe" and entry.get("type") == "word":
            infinitives.setdefault(build_forms.REFLEXIVE.sub("", entry["term"]), set()).add(entry["id"])
    for form, ids in readings.items():
        for entry_id in ids:
            other = all_entries.get(entry_id)
            if form in infinitives and other and other.get("pos") == "verbe" and entry_id not in infinitives[form]:
                errors.append(("Word forms", f"forms.json reads the infinitive « {form} » as a form of {entry_id}: add it to NOT_FORMS in build_forms.py"))
    for form, entry_id in [*build_forms.NOT_FORMS.items(), *((form, "*") for form in build_forms.NOT_GRAMMAR)]:
        if entry_id in readings.get(form, []):
            errors.append(("Word forms", f"forms.json still reads « {form} » as {entry_id} (run build_decks.py --lexique)"))
    # A row of tools/forms_kept.tsv names cards that exist, and forms.json reads the form in the row's order.
    renamed = json.loads((DECK_DIR / "ids.json").read_text(encoding="utf-8"))["entries"].get("renamed", {})
    kept_rows = build_forms.kept_readings()
    for form, ids in kept_rows.items():
        for entry_id in ids:
            if entry_id != "*" and entry_id not in all_entries and entry_id not in renamed:
                errors.append(("Word forms", f"tools/forms_kept.tsv: « {form} » goes to {entry_id}, which is no card"))
    for form, ids in build_forms.current_ids(kept_rows, set(all_entries)).items():
        if [i for i in readings.get(form, []) if i in ids] != ids:
            errors.append(("Word forms", f"forms.json doesn't read « {form} » as tools/forms_kept.tsv lists it ({' '.join(ids)}): run build_decks.py --lexique or correct the row"))

    # The reviewed values of the generated decks must match tools/deck_lock/, and every hand fix must
    # still reach a card, so that a rebuild from new Lexique or Wiktionary data changes nothing unseen.
    import lock_deck
    for message in lock_deck.unmatched_fixes():
        errors.append(("Hand fix reaches no card", f"{message}: move it to the card's new word or remove it"))
    changed = lock_deck.differences()
    for name, message in changed[:50]:
        errors.append(("Deck lock", f"tools/deck_lock/{name}: {message}"))
    if changed:
        errors.append(("Deck lock", f"{len(changed)} values differ from tools/deck_lock/ (python3 tools/lock_deck.py lists them all). "
                       "Fix the cards, or if every change is wanted, run python3 tools/lock_deck.py --update and commit the lock (MAINTAINING.md)."))

    # A deck file is what its sources in tools/ make it: an edit to the JSON alone would be lost in the next build.
    # Without the downloads this can't tell for forms.json, homophones.json, and what frequency.json takes from
    # Wiktionary, where the lock above holds the reviewed values.
    import build_decks
    try:
        for name in build_decks.rebuilt():
            errors.append(("Generated file", f"{name} isn't what its sources in tools/ make: change those, then run python3 tools/build_decks.py"))
    except RuntimeError as error:
        errors.append(("Generated file", str(error)))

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
                errors.append(("CEFR overrides", f"tools/cefr_overrides.tsv:{lineno}: {eid} is {entry.get('level')} in deck, expected {level} (run build_decks.py)"))


    # The table of countries agrees with the cards of the nationalities and with the common mistake on their prepositions.
    import build_countries
    errors += [("Countries", f"tools/countries.tsv: {fault}") for fault in build_countries.faults(all_entries)]
    places = next(m for m in json.loads((DECK_DIR / "mistakes.json").read_text(encoding="utf-8"))["mistakes"] if m["id"] == "places")["words"]
    for row in build_countries.rows():
        if row["id"] not in places:
            errors.append(("Countries", f"mistakes.json: {row['id']} is missing from the words of places"))

    # Every question of Small words has one answer among its choices, a reason, and a sentence found nowhere else.
    import build_small_words
    errors += [("Small words", f"tools/small_words.tsv: {fault}") for fault in build_small_words.faults()]

    # Every gap of Which tense? has a usual answer, wrong choices, and a line for each of them.
    import build_which_tense
    errors += [("Which tense?", f"tools/which_tense: {fault}") for fault in build_which_tense.faults()]

    # Unlisted entries (tools/unlisted.tsv) must be marked in the decks and kept out of topics.
    unlisted_path = ROOT / "tools/unlisted.tsv"
    if unlisted_path.exists():
        import apply_unlisted
        listed_ids = apply_unlisted.read_list()
        for eid in sorted(listed_ids):
            if eid not in all_entries:
                errors.append(("Unlisted", f"tools/unlisted.tsv: unknown entry {eid}"))
            elif not all_entries[eid].get("unlisted"):
                errors.append(("Unlisted", f"{eid} is in tools/unlisted.tsv but not marked (run build_decks.py)"))
        rare = {eid for eid, only_rare in apply_unlisted.rows().items() if only_rare}
        for eid in sorted({eid for eid, entry in all_entries.items() if entry.get("rare")} ^ rare):
            errors.append(("Unlisted", f"{eid} is rare in tools/unlisted.tsv or in its deck, but not in both (run build_decks.py)"))
        for eid, entry in all_entries.items():
            # Lesson sentences are unlisted until their lesson is passed (tools/build_sentences.py).
            if entry.get("unlisted") and eid not in listed_ids and entry.get("type") != "sentence":
                errors.append(("Unlisted", f"{eid} is marked unlisted but not in tools/unlisted.tsv"))
        for eid, entry in all_entries.items():
            if entry.get("unlisted"):
                continue
            for field in ("synonyms", "antonyms", "variants"):
                for alt in entry.get(field, []):
                    if alt.get("register") == "vulgaire":
                        errors.append(("Unlisted", f"{eid} lists the vulgar {field[:-1]} « {alt['term']} »; vulgar words only go on unlisted cards"))
        # A sexual or crude slang meaning beside a listed card's everyday ones (brouter is to graze) is kept apart
        # from them, through tools/explicit_meanings.tsv. A word whose plain meaning that is (cunnilingus,
        # proxénète) has it first.
        import apply_explicit_meanings
        explicit_listed = apply_explicit_meanings.read_list()
        for message in apply_explicit_meanings.problems(all_entries, explicit_listed):
            errors.append(("Explicit meanings", message))
        for eid, entry in all_entries.items():
            if apply_explicit_meanings.apply(copy.deepcopy(entry), explicit_listed.get(eid, [])):
                errors.append(("Explicit meanings", f"{eid} doesn't have apart the meanings tools/explicit_meanings.tsv gives it (run build_decks.py)"))
            if entry.get("unlisted"):
                continue
            for gloss in entry.get("en", [])[1:]:
                if SLANG_MEANING.search(gloss):
                    errors.append(("Explicit meanings", f"{eid} has the slang meaning « {gloss} »; move it to tools/explicit_meanings.tsv"))
        # An English answer a typed card takes without showing it (tools/accepted_answers.tsv). It is a fair
        # wording of a meaning on the card, so never crude slang, which has a column in tools/explicit_meanings.tsv.
        import apply_accepted_answers
        accepted = apply_accepted_answers.read_list()
        for message in apply_accepted_answers.problems(all_entries, accepted):
            errors.append(("Accepted answers", message))
        for eid, entry in all_entries.items():
            if apply_accepted_answers.apply(copy.deepcopy(entry), accepted.get(eid, [])):
                errors.append(("Accepted answers", f"{eid} doesn't have the answers tools/accepted_answers.tsv gives it (run build_decks.py)"))
            for answer in entry.get("accept", []):
                if SLANG_MEANING.search(answer):
                    errors.append(("Accepted answers", f"{eid} takes the slang answer « {answer} »; take it out of tools/accepted_answers.tsv"))
        # A card whose front shows its first example (tools/card_fronts.tsv).
        import apply_card_fronts
        fronts = apply_card_fronts.read_list()
        for message in apply_card_fronts.problems(all_entries, fronts):
            errors.append(("Card fronts", message))
        for eid, entry in all_entries.items():
            if apply_card_fronts.apply(copy.deepcopy(entry), fronts):
                errors.append(("Card fronts", f"{eid} doesn't show what tools/card_fronts.tsv says on its front (run build_decks.py)"))
        # Every swear word on tools/profanity_terms.txt has to be unlisted, so a rebuilt or bigger deck
        # can't bring one into new cards, levels or partial searches.
        terms_path = ROOT / "tools/profanity_terms.txt"
        swear = {line.strip().lower() for line in terms_path.read_text(encoding="utf-8").splitlines()
                 if line.strip() and not line.startswith("#")}
        for eid, entry in all_entries.items():
            if entry.get("unlisted"):
                continue
            term = entry.get("term", "").lower().replace("’", "'").strip()
            bare = re.sub(r"^(?:se |s'|le |la |les |l'|un |une )", "", term)
            bare = re.sub(r"\(.*?\)", "", bare).strip()
            if term in swear or bare in swear:
                errors.append(("Unlisted", f"{eid} « {entry['term']} » is on tools/profanity_terms.txt but isn't unlisted (add it to tools/unlisted.tsv)"))
        topics = json.loads((DECK_DIR / "topics.json").read_text(encoding="utf-8"))
        for topic in topics.get("topics", []):
            for eid in topic["entries"]:
                if eid in listed_ids:
                    errors.append(("Unlisted", f"topic {topic['id']} lists the unlisted entry {eid}"))


def check_settings_and_docs(errors: list[tuple[str, str]]) -> None:
    # 1. Every DataStore key in SettingsRepository.Keys must be both read() and write() so backups never drop a setting.
    sr_text = (ROOT / "data/src/commonMain/kotlin/app/ouilearn/data/SettingsRepository.kt").read_text(encoding="utf-8")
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

    # 2. README.md and English full_description.txt lesson, reading and common mistake counts must match lessons.json,
    # reading.json and mistakes.json. A rounded count written with a plus ("100+ lessons") only has to be reached.
    lesson_count = len(json.loads((DECK_DIR / "lessons.json").read_text(encoding="utf-8")).get("lessons", []))
    reading_count = len(json.loads((DECK_DIR / "reading.json").read_text(encoding="utf-8")).get("texts", []))
    mistake_count = len(json.loads((DECK_DIR / "mistakes.json").read_text(encoding="utf-8")).get("mistakes", []))
    for doc_rel in ("README.md", "fastlane/metadata/android/en-US/full_description.txt"):
        doc = (ROOT / doc_rel).read_text(encoding="utf-8")
        for m in re.finditer(r"\b(\d+)(\+?)\s+lessons\b", doc):
            if (lesson_count < int(m.group(1))) if m.group(2) else (int(m.group(1)) != lesson_count):
                errors.append(("Doc counts", f"{doc_rel}: says '{m.group(0)}', but lessons.json has {lesson_count}"))
        for m in re.finditer(r"\b(\d+)(\+?)\s+(?:stories|texts)\b", doc):
            if (reading_count < int(m.group(1))) if m.group(2) else (int(m.group(1)) != reading_count):
                errors.append(("Doc counts", f"{doc_rel}: says '{m.group(0)}', but reading.json has {reading_count}"))
        for m in re.finditer(r"\b(\d+)(\+?)\s+common mistakes\b", doc, re.IGNORECASE):
            if (mistake_count < int(m.group(1))) if m.group(2) else (int(m.group(1)) != mistake_count):
                errors.append(("Doc counts", f"{doc_rel}: says '{m.group(0)}', but mistakes.json has {mistake_count}"))

    # 3. The App Store permission at the end of LICENSE (which ships with the packages) must match the one quoted in
    # APP-STORE-PERMISSION.md word for word.
    quoted = "\n".join(
        line[1:].strip() for line in (ROOT / "APP-STORE-PERMISSION.md").read_text(encoding="utf-8").splitlines()
        if line.startswith(">")
    ).replace("**", "")
    licence = (ROOT / "LICENSE").read_text(encoding="utf-8")
    heading = "Additional permission under GNU GPL version 3 section 7"
    if heading not in quoted or heading not in licence:
        errors.append(("App Store permission", f"LICENSE and APP-STORE-PERMISSION.md must both contain '{heading}'"))
    elif " ".join(quoted[quoted.index(heading):].split()) != " ".join(licence[licence.index(heading):].split()):
        errors.append(("App Store permission", "the permission at the end of LICENSE differs from APP-STORE-PERMISSION.md"))

    # 4. The iOS UI tests find what they tap by its label, and only run on a Mac, long after a string was reworded.
    shown: list[str] = []
    for path in (ROOT / "ui/src/commonMain/composeResources").glob("values*/strings.xml"):
        strings, plurals = parse_strings(path)
        shown += [text for text, _ in strings.values()] + [text for forms in plurals.values() for text in forms.values()]
    screens = (ROOT / "ios/Screens/ScreensTests.swift").read_text(encoding="utf-8")
    for m in re.finditer(r'(press\(|button\(|labelStartingWith: |navigationBars\[)"([^"\\]+)"', screens):
        whole = m.group(1) != "labelStartingWith: "
        if not any(text == m.group(2) if whole else text.startswith(m.group(2)) for text in shown):
            errors.append(("iOS tests", f"ScreensTests.swift looks for “{m.group(2)}”, which no string says"))


def check_architecture_and_compose(errors: list[tuple[str, str]]) -> None:
    # 1. The commonMain source sets of core, data and ui must stay platform-free.
    common_mains = [ROOT / "core/src/commonMain", ROOT / "data/src/commonMain", ROOT / "ui/src/commonMain"]
    for kt in sorted(f for d in common_mains for f in d.rglob("*.kt")):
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

    # 4. Every scrolling area shows the shared scroll cue (a fade and a chevron when more is below),
    # so nothing is missed below the fold. ScrollCueBox and LazyScrollCueBox hide themselves when the
    # content fits or nearly fits. An area that never needs one (a dialog, a sheet, a list inside a
    # screen that already has a cue, a screen that always fits) says why in a comment just above:
    # // scroll-cue: <reason>
    scroll_call = re.compile(r"\.verticalScroll\(|\bLazyColumn\(|\bLazyVerticalGrid\(")
    # The screens: the app's ui package and the shared ui module.
    ui_files = sorted(f for d in (app_kt / "app/ouilearn/ui", ROOT / "ui/src") for f in d.rglob("*.kt"))
    for kt in ui_files:
        if kt.name == "ScrollCue.kt":
            continue
        rel = kt.relative_to(ROOT)
        lines = kt.read_text(encoding="utf-8").splitlines()
        for i, line in enumerate(lines):
            stripped = line.strip()
            if stripped.startswith("//") or stripped.startswith("*") or not scroll_call.search(stripped):
                continue
            before = lines[max(0, i - 14):i + 1]
            if any("ScrollCueBox(" in b for b in before) or any("// scroll-cue:" in b for b in lines[max(0, i - 4):i + 1]):
                continue
            errors.append(("Scroll cue", f"{rel}:{i + 1}: wrap this scrolling area in ScrollCueBox or LazyScrollCueBox, or say why it needs none with a « // scroll-cue: reason » comment just above"))

    # 5. Compose UI & accessibility checks on the screens.
    for kt in ui_files:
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
            if re.search(r"\bDropdownMenu\(", stripped) and "shape =" not in "\n".join(lines[lineno - 1 : lineno + 5]):
                errors.append(("Compose UI", f"{rel}:{lineno}: give DropdownMenu shape = MaterialTheme.shapes.large, as every other menu has"))
            if "LinearProgressIndicator(" in stripped:
                # Look ahead up to 12 lines for the matching call block to see if it's determinate and sets drawStopIndicator.
                window = "\n".join(lines[lineno - 1 : min(len(lines), lineno + 12)])
                if "progress =" in window and "drawStopIndicator" not in window:
                    errors.append(("Compose UI", f"{rel}:{lineno}: determinate LinearProgressIndicator must set drawStopIndicator = {{}}"))

    # 6. Release builds stay byte-identical for F-Droid. Without this keep rule, R8 narrowed a
    # coroutines helper's parameter in some runs and not others (MAINTAINING.md, F-Droid). Change or
    # drop it only after rerunning R8 ten times or more and comparing the dex each time.
    rules = (ROOT / "app/proguard-rules.pro").read_text(encoding="utf-8")
    if not re.search(r"-keep,allowobfuscation class kotlinx\.coroutines\.flow\.FlowKt__LimitKt \{\s*\*\*\* \*emitAbort\*\(\.\.\.\);\s*\}", rules):
        errors.append(("Reproducible build", "app/proguard-rules.pro must keep FlowKt__LimitKt's emitAbort methods, or R8 output differs between runs; see MAINTAINING.md before changing it"))

    # 7. The desktop tests on the packages' Java take the classes whose names end in Test, and each job of
    # the CI and the Desktop packages workflows takes one part of them. Anything else would be left out
    # without a word.
    sources = {kt: kt.read_text(encoding="utf-8") for kt in sorted((ROOT / "desktop/src/jvmTest").rglob("*.kt"))}
    declared = re.compile(r"^((?:@[\w.]+(?:\(.*?\))? +|\w+ )*)class (\w+)", re.MULTILINE)
    shared = [m[2] for text in sources.values() for m in declared.finditer(text) if "abstract" in m[1].split()]
    for kt, text in sources.items():
        classes = list(declared.finditer(text))
        for m, following in zip(classes, classes[1:] + [None]):
            if "abstract" in m[1].split() or m[2].endswith("Test"):
                continue
            body = text[m.start():following.start() if following else len(text)]
            if re.search(r"^\s+@Test\b", body, re.MULTILINE) or any(re.search(rf"[:,]\s*{name}\(", body.split("{")[0]) for name in shared):
                errors.append(("Desktop tests", f"{kt.relative_to(ROOT)}: name {m[2]} so that it ends in Test, or every part leaves it out"))
    for name in ("ci.yml", "desktop.yml"):
        workflow = (ROOT / ".github/workflows" / name).read_text(encoding="utf-8")
        listed = re.search(r"^ +part: \[(.*)\]$", workflow, re.MULTILINE)
        parts = listed[1].split(", ") if listed else []
        if not parts or parts != [f"{n}/{len(parts)}" for n in range(1, len(parts) + 1)]:
            errors.append(("Desktop tests", f"{name} must run every part of the desktop tests once, such as [1/2, 2/2], not {parts}"))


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
