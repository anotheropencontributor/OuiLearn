#!/usr/bin/env python3
# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
#
# Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
# the GPL allows.

"""Writes the cards of the countries, the continents, and their nationalities in tools/countries.tsv
into app/src/main/assets/deck/core.json, and the questions of En or au into places.json there.

docs/CONTENT.md says which countries are in the table and how each gets its level. Every card has
the same plain examples, where a cousin comes from the country, lives there, or has the nationality,
so no card says anything about a country. The table gives the name, the gender, and the preposition,
and the rest follows from them.

A nationality that the frequency deck already teaches keeps its card there: its level is in
cefr_overrides.tsv and its example in own_examples.tsv. The feminine of the others is in feminine.tsv.
build_decks.py runs this after build_idioms.py, and check_repo.py reads faults().
"""
import csv
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DECK_DIR = ROOT / "app/src/main/assets/deck"
TABLE = Path(__file__).resolve().parent / "countries.tsv"
sys.path.insert(0, str(Path(__file__).resolve().parent))
from apply_feminines import read_list as feminines  # noqa: E402

COLUMNS = ("level", "id", "country", "gender", "preposition", "english", "other_names", "note",
           "nationality", "nationality_id", "nationality_english")
LEVELS = ("A1", "A2", "B1", "B2")
VOWELS = tuple("aeiouyàâéèêëîïôöùûüœ")
# What « de » becomes before a country, by the preposition for being there.
FROM = {"au": "du ", "aux": "des ", "à la": "de la "}

# What is said too, beside the preposition in the table, for being there and for coming from there. En or
# au takes these as right. They are the ones the OQLF's list of countries, its pages on Haïti and on
# islands, or the federal Language Portal gives, and those that are common in the press.
ALSO = {
    "andorre": (["à"], []), "antigua-et-barbuda": (["en"], []), "bahrein": (["au"], ["du"]), "barbade": (["en"], ["de"]),
    "brunei": (["à"], ["de"]), "dominique": (["en"], ["de"]), "fidji": (["à"], ["de"]), "grenade": (["en"], ["de"]),
    "haiti": (["à"], ["de"]), "jamaique": (["à la"], ["de la"]), "kiribati": (["aux"], ["des"]), "oman": (["en"], []),
    "palaos": (["à"], ["de"]), "samoa": (["au", "à"], ["du", "de"]), "tonga": (["à", "au"], ["de", "du"]),
    "trinite-et-tobago": (["à la"], ["de la"]), "tuvalu": (["à"], ["d'"]), "vanuatu": (["à"], ["de"]),
}
# Places whose name is a city's too, where « à » is right for the city and wrong for the place asked about.
SHARES_ITS_NAME = {"quebec": "the province", "guatemala": "the country", "koweit": "the country", "luxembourg": "the country", "panama": "the country"}


def rows():
    lines = [line for line in TABLE.read_text(encoding="utf-8").splitlines() if line and not line.startswith("#")]
    return [dict(zip(COLUMNS, cells, strict=True)) for cells in csv.reader(lines, delimiter="\t", quoting=csv.QUOTE_NONE)]


def come_from(row):
    """« du Canada », « des Pays-Bas », « d'Italie », « d'Haïti », « de Hongrie », « de la République dominicaine »."""
    name = row["country"]
    if name.startswith("République "):
        return "de la " + name
    if row["preposition"] in FROM:
        return FROM[row["preposition"]] + name
    elided = name.lower().startswith(VOWELS) or name == "Haïti"
    return ("d'" if elided else "de ") + name


def place(row):
    """What En or au asks about a row: its article, what goes before it, and its name in an English sentence."""
    name, before = row["country"], row["preposition"]
    if before == "à" or name in ("Haïti", "Israël"):
        article = None
    elif before == "aux":
        article = "les"
    elif name.lower().startswith(VOWELS):
        article = "l'"
    else:
        article = "le" if row["gender"] == "m" else "la"
    also_in, also_from = ALSO.get(row["id"], ([], []))
    origin = come_from(row).removesuffix(name).strip()
    if name.startswith("République "):
        also_from = ["de"]
    out = {"id": row["id"], "name": name, "article": article, "gender": row["gender"][0], "level": row["level"], "in": before, "from": origin,
           "also_in": also_in, "also_from": also_from, "en": row["english"].split(";")[0].strip(), "city": row["id"] in SHARES_ITS_NAME}
    if row["id"] in SHARES_ITS_NAME:
        out["en"] += f" ({SHARES_ITS_NAME[row['id']]})"
    return {key: value for key, value in out.items() if value}


def write_places():
    path = DECK_DIR / "places.json"
    version = json.loads(path.read_text(encoding="utf-8"))["version"] if path.exists() else 1
    data = {"version": version, "license": "CC BY-SA 4.0", "places": [place(row) for row in rows()]}
    path.write_text(json.dumps(data, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")


def country_card(row):
    names = [name.strip() for name in row["english"].split(";")]
    sentence = names[0]
    where = f"{row['preposition']} {row['country']}"
    notes = [f"« {where[0].upper()}{where[1:]} » is both in and to {sentence}."]
    if row["preposition"] == "à" or row["country"] in ("Haïti", "Israël"):
        notes.append("This name has no article.")
    if row["nationality"]:
        notes.append(f"The adjective is « {row['nationality']} ».")
    if row["gender"].endswith("pl"):
        notes.append("Always plural.")
    if row["note"]:
        notes.append(row["note"])
    card = {
        "id": row["id"], "type": "word", "level": row["level"], "term": row["country"], "pos": "nom", "gender": row["gender"],
        "en": [name.removeprefix("the ") for name in names],
        "examples": [
            {"fr": f"Mon cousin vient {come_from(row)}.", "en": f"My cousin is from {sentence}."},
            {"fr": f"Ma cousine habite {where}.", "en": f"My cousin lives in {sentence}."},
        ],
        "notes": " ".join(notes),
    }
    if row["other_names"]:
        card["variants"] = [{"term": term, "gender": gender} for term, gender in
                            (name.strip().rsplit(":", 1) for name in row["other_names"].split(";"))]
    return card


def nationality_example(row, feminine):
    english = row["nationality_english"].split(";")[0].split(",")[0].split(" (")[0].strip()
    return {"fr": f"Ma cousine est {feminine}.", "en": f"My cousin is {english}."}


# A nationality that is a language too shows both. The others with a language are cards of the frequency deck (own_examples.tsv).
LANGUAGE_EXAMPLES = {
    "luxembourgeois": [{"fr": "Le luxembourgeois est proche de l'allemand.", "en": "Luxembourgish is close to German."}],
}


def main():
    from build_idioms import APPLIED

    write_places()
    path = DECK_DIR / "core.json"
    deck = json.loads(path.read_text(encoding="utf-8"))
    by_id = {entry["id"]: entry for entry in deck["entries"]}
    taken = {e["id"] for name in ("frequency.json", "topics.json") for e in json.loads((DECK_DIR / name).read_text(encoding="utf-8"))["entries"]}
    feminine = feminines()
    done, before = set(), json.dumps(deck["entries"], ensure_ascii=False)

    def put(card, keep):
        ident = card["id"]
        if ident in taken:
            sys.exit(f"{ident} is already used by another deck")
        old = by_id.get(ident, {})
        card.update({key: old[key] for key in keep if key in old})
        if ident in by_id:
            old.clear()
            old.update(card)
        else:
            by_id[ident] = card
            deck["entries"].append(card)

    for row in rows():
        put(country_card(row), APPLIED)
        ident = row["nationality_id"]
        # « Congolais » is one card for two countries, at the level of the one learned first.
        if not row["nationality_english"] or ident in done:
            continue
        done.add(ident)
        put({
            "id": ident, "type": "word", "level": row["level"], "term": row["nationality"], "pos": "adjectif",
            "en": [meaning.strip() for meaning in row["nationality_english"].split(";")],
            "examples": [nationality_example(row, feminine.get(ident, [row["nationality"]])[0]), *LANGUAGE_EXAMPLES.get(ident, [])],
        }, (*APPLIED, "synonyms", "notes"))

    if json.dumps(deck["entries"], ensure_ascii=False) == before:
        print("core.json already up to date")
        return
    path.write_text(json.dumps(deck, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
    print(f"core.json: {len(deck['entries'])} entries")


def faults(entries):
    """What is wrong with the table, given the [entries] of every deck by id."""
    found, seen, levels = [], set(), {}
    order = {level: i for i, level in enumerate(LEVELS)}
    for row in rows():
        name = row["id"]
        if name in seen:
            found.append(f"{name} is listed twice")
        seen.add(name)
        if row["level"] not in LEVELS:
            found.append(f"{name}: no level {row['level']}")
            continue
        fits = {"en": ("f", "m"), "au": ("m",), "aux": ("mpl", "fpl"), "à la": ("f",), "à": ("f", "m")}
        if row["gender"] not in fits.get(row["preposition"], ()):
            found.append(f"{name}: « {row['preposition']} » doesn't go with {row['gender']}")
        if row["nationality_id"]:
            other = levels.get(row["nationality_id"], row["level"])
            levels[row["nationality_id"]] = min(other, row["level"], key=order.get)
            if entries.get(row["nationality_id"], {}).get("term") != row["nationality"]:
                found.append(f"{name}: {row['nationality_id']} is not the card of « {row['nationality']} »")
    for name in (ALSO.keys() | SHARES_ITS_NAME.keys()) - seen:
        found.append(f"{name} is in build_countries.py and not in the table")
    for ident, level in levels.items():
        if entries.get(ident, {}).get("level") != level:
            found.append(f"{ident} is {entries.get(ident, {}).get('level')}, and its country is {level}")
    return found


if __name__ == "__main__":
    main()
