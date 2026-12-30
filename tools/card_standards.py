# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
#
# Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
# the GPL allows.

"""The habits every card follows, as far as a script can tell (docs/CONTENT.md, "One way to write a card").

check_repo.py runs this on every deck. Each function gets one card and says what departs from the rule,
so that the next thousand cards read like the first.
"""
import re

REGIONS = ("France", "Québec", "regional")
TONES = ("informal", "very informal", "slang", "coarse", "vulgar", "child's word", "humorous", "pejorative", "offensive", "literary", "formal", "rare")
LABELS = (*REGIONS, *TONES, "dated")
# What the card's own tag says, so that a meaning needn't.
SAID_BY_TAG = {"familier": {"informal", "slang"}, "populaire": {"informal", "slang"}, "vulgaire": {"vulgar"},
               "littéraire": {"literary"}, "soutenu": {"formal"}, "fr": {"France"}, "qc": {"Québec"}}
# A label that is written one way only.
ONE_LABEL = {"old": "dated", "old-fashioned": "dated", "archaic": "dated", "childish": "child's word", "UK only": "UK", "British": "UK", "American": "US", "law": "in law",
             "legal": "in law", "sport": "in sport", "computing": "in computing", "grammar": "in grammar", "music": "in music",
             "in France": "France", "in Québec": "Québec", "nom": "as a noun", "somebody": "someone"}
# The British word and the American one for the same thing. Side by side, each says whose it is, but for one that
# both use, marked with "=".
BRITISH_AMERICAN = {
    ("lorry", "truck"), ("nappy", "diaper"), ("pushchair", "stroller"), ("pram", "baby carriage"), ("car park", "parking lot"),
    ("dustbin", "trash can"), ("dustbin", "garbage can"), ("rubbish", "trash"), ("rubbish", "garbage"), ("courgette", "zucchini"),
    ("aubergine", "eggplant"), ("petrol", "gas"), ("petrol", "gasoline"), ("petrol station", "gas station"), ("windscreen", "windshield"),
    ("pavement", "sidewalk"), ("torch", "flashlight"), ("tights", "pantyhose"), ("dressing gown", "=bathrobe"), ("drawing pin", "thumbtack"),
    ("cooker", "=stove"), ("estate agent", "realtor"), ("crisps", "potato chips"), ("ladybird", "ladybug"), ("spanner", "wrench"),
    ("mobile phone", "cell phone"), ("railway", "railroad"), ("zebra crossing", "crosswalk"), ("tram", "streetcar"),
    ("trainers", "sneakers"), ("trousers", "pants"), ("aeroplane", "airplane"), ("candyfloss", "cotton candy"), ("ice lolly", "popsicle"),
    ("number plate", "license plate"), ("indicator", "turn signal"), ("handbag", "purse"), ("off-licence", "liquor store"),
    ("to tick", "to check off"), ("to post", "to mail"), ("nail varnish", "=nail polish"), ("rucksack", "=backpack"),
    ("estate car", "station wagon"), ("beetroot", "beet"), ("broad bean", "fava bean"), ("sledge", "sled"), ("gherkin", "pickle"),
    ("telly", "=TV"), ("plait", "=braid"), ("to plait", "=to braid"), ("to do the washing-up", "=to do the dishes"),
    ("set square", "triangle"), ("cot", "crib"), ("hypermarket", "supercentre"), ("bonnet", "hood"), ("waistcoat", "vest"),
    ("resit", "makeup exam"), ("standard lamp", "=floor lamp"), ("Stanley knife", "=box cutter"),
}
# Letters said one by one with no French words behind them, or none that anyone would know.
NO_FULL_FORM = {"dm", "wc"}
# Texting is written as people type it, with no capital and no full stop.
TEXTING = "slang and texting"

BRACKET = re.compile(r"\(([^()]*)\)")
LEADING = re.compile(r"^\(([^()]*)\)\s*")
# "To the right" and "to death" have no verb (WordKind.kt).
INFINITIVE = re.compile(r"(?:not )?to (?!the |such |death\b|distraction\b)")
WISH = re.compile(r"(bon|bonne|bons|bonnes|joyeux|joyeuses?) ")


def wordings(meaning: str) -> list[str]:
    """The parts of a meaning between its commas, those inside brackets left alone."""
    parts, depth, start = [], 0, 0
    for i, char in enumerate(meaning):
        depth += (char == "(") - (char == ")")
        if char == "," and depth == 0:
            parts.append(meaning[start:i].strip())
            start = i + 1
    return [*parts, meaning[start:].strip()]


def meaning_faults(entry: dict) -> list[str]:
    faults = []
    meanings = entry.get("en", [])
    register, region = entry.get("register"), entry.get("region")
    said = SAID_BY_TAG.get(register, set()) | SAID_BY_TAG.get(region, set())
    leading = []
    pos = entry.get("pos") or "verbe"
    for meaning in meanings:
        if ";" in meaning:
            faults.append(f"« {meaning} » has a semicolon: a comma parts two wordings, and another sense is a meaning of its own")
        if ") (" in meaning:
            faults.append(f"« {meaning} » has two brackets in a row: a note goes inside the last (UK) or (US), and a French form is a meaning of its own")
        for bracket in BRACKET.finditer(meaning):
            items = [x.strip() for x in bracket[1].split(",")]
            for item in items:
                if item in ONE_LABEL and (bracket.start() == 0 or item in ("old-fashioned", "British", "American", "archaic")):
                    faults.append(f"« {meaning} »: write ({ONE_LABEL[item]}), not ({item})")
            # "You (informal) / you (formal or plural)": the labels tell the two apart.
            if bracket.start() > 0 and " / " not in meaning and all(x in LABELS for x in items) and not opens_a_wording(meaning, bracket.start()):
                faults.append(f"« {meaning} »: the label ({bracket[1]}) comes first")
        bare = [BRACKET.sub("", w).strip() for w in wordings(meaning)]
        if not pos.startswith(("verbe", "loc. verbale", "structure")) and len({bool(INFINITIVE.match(w)) for w in bare}) > 1:
            faults.append(f"« {meaning} »: on a card that is no verb, an infinitive is a meaning of its own")
        first = LEADING.match(meaning)
        items = [x.strip() for x in first[1].split(",")] if first else []
        leading.append(set(items))
        ranks = [0 if x in REGIONS else 1 if x in TONES else 2 if x == "dated" else 3 for x in items]
        if ranks != sorted(ranks):
            faults.append(f"« {meaning} »: a bracket gives the region, the tone, dated, and then the French form")
        named = {BRACKET.sub("", w).strip(): w for w in wordings(meaning)}
        for british, american in BRITISH_AMERICAN:
            shared, american = american.startswith("="), american.removeprefix("=")
            if british in named and american in named and ("(UK" not in named[british] or not (shared or "(US" in named[american])):
                faults.append(f"« {meaning} »: write {british} (UK), {american}{'' if shared else ' (US)'}")
    repeated = set.intersection(*leading) & said if leading else set()
    if repeated:
        faults.append(f"every meaning says ({', '.join(sorted(repeated))}), as the card's own tag does")
    everywhere = set.intersection(*leading) & {"informal", "slang", "literary", "formal", "vulgar"} if leading else set()
    if everywhere and register in (None, "courant"):
        faults.append(f"every meaning says ({', '.join(sorted(everywhere))}): give the card a register instead")
    return faults


def opens_a_wording(meaning: str, at: int) -> bool:
    """"To lift, (informal) to pinch": the label is first in its own wording."""
    return meaning[:at].rstrip().endswith(",")


def title_faults(entry: dict) -> list[str]:
    faults = []
    term = entry["term"]
    if entry["type"] == "expression" and any(re.search(r" (de|à|que|avec|sur|pour|par)$", side.strip()) for side in term.split(" / ")):
        faults.append("the title ends where something has to follow, so this is a construction (or the last word goes in brackets: « tomber amoureux (de qqn) »)")
    # "Have a good evening!" is called out in both languages.
    if any(re.match(r"(have a|enjoy) .*", m) for m in entry["en"]) and WISH.match(term) and not term.rstrip().endswith("!"):
        faults.append("a wish ends with an exclamation mark")
    if term.rstrip().endswith("!") != any("!" in m for m in entry["en"]) and WISH.match(term):
        faults.append("a wish has its exclamation mark in French and in English")
    if entry.get("pos") == "abréviation" and not entry.get("definition") and entry["id"] not in NO_FULL_FORM and TEXTING not in entry.get("tags", []):
        faults.append("an abbreviation gives its full form in definition")
    return faults


def note_faults(entry: dict) -> list[str]:
    faults = []
    note = entry.get("notes") or ""
    if re.search("[“”\"]", note):
        faults.append("a note puts an English meaning in 'single' quotes and French in « guillemets »")
    if any(re.search(rf"Feminine: {re.escape(form)}\.", note) for form in entry.get("feminine", [])):
        faults.append("the title shows the feminine, so the note doesn't give it again")
    for wrong, right in ((r"\bAlso written(?! with a capital)", "Also spelt"), (r"Not the English '", "False friend: '…' is …"), (r"\bA false friend", "False friend: '…' is …"),
                         (r"\b[Tt]he plural is ", "Plural: des …"), (r"\bVerlan (?:for|of (?!«))", "Verlan of « … »"), (r"(?:doesn't change|(?<!often )stays the same) in the plural", "The plural doesn't change: des …"),
                         (r"The plural doesn't change\.", "The plural doesn't change: des …"), (r"\bLiterally\b", "Word for word, '…'")):
        if re.search(wrong, note):
            faults.append(f"the note words this as the others do: {right}")
    return faults


def example_faults(entry: dict) -> list[str]:
    faults = []
    for example in entry.get("examples", []):
        french, english = example["fr"], example["en"]
        if re.search("[\u00a0\u202f’“”]", french):
            faults.append(f"« {french} » has a no-break space or a curly mark; the app puts them in")
        if re.search("[«»“”‘’]", english):
            faults.append(f"“{english}”: a word talked about goes in \"double\" quotes")
        if "—" in french and '"' in english and "«" not in french:
            faults.append(f"“{english}”: what someone says goes in 'single' quotes")
        if entry["id"].startswith("lx-") and re.match(r"[a-zà-öø-ÿœ]", french) and not re.search(r"[.!?…»]$", french):
            faults.append(f"« {french} » is no sentence")
    return faults


def faults(entry: dict) -> list[str]:
    if entry.get("type") == "sentence":
        return []
    return meaning_faults(entry) + title_faults(entry) + note_faults(entry) + example_faults(entry)
