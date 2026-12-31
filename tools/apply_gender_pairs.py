# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
#
# Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
# the GPL allows.

"""Writes the pairs of tools/gender_pairs.tsv on their cards, as the "counterparts" of each: « une rousse » on
the card « un roux », and the other way round. It copies the region and the register of the card it names, so
build_decks.py runs it once those are final. --check only reports.
"""
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DECK_DIR = ROOT / "app/src/main/assets/deck"
LIST = Path(__file__).resolve().parent / "gender_pairs.tsv"
DECKS = ("core", "frequency", "topics")


def read_list() -> list[list[str]]:
    """Each pair: the masculine's id, the feminine's, the note on the feminine, and the note on the masculine."""
    lines = LIST.read_text(encoding="utf-8").splitlines()
    return [[cell.strip() for cell in line.split("\t")[:4]] for line in lines if line.strip() and not line.startswith("#")]


def named(card: dict, gender: str, note: str) -> dict:
    """The word of [card] in [gender], as the page of its partner names it."""
    own = card.get("gender") == gender
    word = {"term": card["feminine"][0] if gender == "f" and not own else card["term"]}
    if card.get("register", "courant") != "courant":
        word["register"] = card["register"]
    if card.get("region", "all") != "all":
        word["region"] = card["region"]
    if note:
        word["note"] = note
    if not own:
        word["gender"] = gender
    return word | {"card": card["id"]}


def counterparts(entries: dict[str, dict], pairs: list[list[str]]) -> dict[str, list[dict]]:
    found: dict[str, list[dict]] = {}
    for masculine, feminine, on_feminine, on_masculine in pairs:
        he, she = entries[masculine], entries[feminine]
        if he.get("pos") == "nom" and not he.get("feminine"):
            found.setdefault(masculine, []).append(named(she, "f", on_feminine))
        if she.get("pos") == "nom":
            found.setdefault(feminine, []).append(named(he, "m", on_masculine))
    return found


def problems(entries: dict[str, dict], pairs: list[list[str]]) -> list[str]:
    found = []
    if len({tuple(pair[:2]) for pair in pairs}) != len(pairs):
        found.append("tools/gender_pairs.tsv has a pair twice")
    for masculine, feminine, *_ in pairs:
        for entry_id, gender in ((masculine, "m"), (feminine, "f")):
            card = entries.get(entry_id)
            if card is None:
                found.append(f"tools/gender_pairs.tsv: {entry_id} is not in any deck")
            elif card.get("unlisted"):
                found.append(f"tools/gender_pairs.tsv: {entry_id} is unlisted, so nothing should open it")
            elif card.get("gender") != gender and not card.get("feminine"):
                found.append(f"tools/gender_pairs.tsv: « {card['term']} » ({entry_id}) isn't {gender}.")
    return found


def apply(entry: dict, wanted: dict[str, list[dict]]) -> bool:
    """Writes the entry's counterparts, or takes them off; whether that changed it."""
    if wanted.get(entry["id"]) == entry.get("counterparts"):
        return False
    entry.pop("counterparts", None)
    if entry["id"] in wanted:
        entry["counterparts"] = wanted[entry["id"]]
    return True


def main() -> None:
    check = "--check" in sys.argv[1:]
    pairs = read_list()
    decks = {name: json.loads((DECK_DIR / f"{name}.json").read_text(encoding="utf-8")) for name in DECKS}
    entries = {entry["id"]: entry for data in decks.values() for entry in data["entries"]}
    if found := problems(entries, pairs):
        sys.exit("\n".join(found))
    wanted = counterparts(entries, pairs)
    stale = 0
    for name, data in decks.items():
        changed = sum(apply(entry, wanted) for entry in data["entries"])
        stale += changed
        if changed and not check:
            (DECK_DIR / f"{name}.json").write_text(json.dumps(data, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
        print(f"{name}.json: {changed} entries {'to change' if check else 'changed'}")
    if check and stale:
        sys.exit("Run python3 tools/build_decks.py")


if __name__ == "__main__":
    main()
