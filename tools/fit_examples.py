#!/usr/bin/env python3
# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
#
# Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
# the GPL allows.

"""Keeps each frequency card's examples to the meanings the card shows.

Wiktionary files its usage examples by sense, and a card shows only its first few senses, so an
example could show another meaning or an idiom: « La mise en bière » (putting a body in a coffin)
under "beer", « une tumeur maligne » under "clever". An example stays only if its English uses a
word from one of the card's first two meanings. Cards from A1 to B1 left without an example get
one from the lessons, where the same check holds and the French is written for learners.

    python3 tools/fit_examples.py            # rewrite frequency.json in place
    python3 tools/fit_examples.py --check    # list what would change and fail if anything would

build_frequency_deck.py applies the same check with fits(), so a rebuild keeps to it.
"""
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DECK_DIR = ROOT / "app/src/main/assets/deck"
FILL_LEVELS = {"A1", "A2", "B1"}
# Lessons whose French is regional or slang on purpose: their lines would put one region's usage
# on a card meant for both.
REGIONAL_LESSONS = {"b1-quebec", "c1-slang", "b2-casual"}
# Examples to keep although their English doesn't repeat the gloss: the meaning is plainly the card's.
KEEP = {
    ("essayer", "J'ai essayé d'apprendre le piano."),
    ("aussi", "Mon fils est devenu aussi grand que moi."),
    ("doter", "L'école accueille 170 élèves dans des salles propres, mais pauvrement dotées."),
    ("charrette", "être charrette"),
    ("guignol", "Quel guignol !"),
    ("guignol", "Vas-tu arrêter de faire le guignol ?"),
    ("mage", "Après une violente dispute avec son mari, elle consulte un mage qui lui prédit un sombre avenir."),
    ("découdre", "Il faut en découdre."),
    ("démêlé", "Il a eu quelques démêlés avec la justice."),
    ("appoint", "Pour faire mille douze francs, il faut un billet de mille francs et un appoint de douze francs."),
    ("guise", "Je l'ai laissé chanter à sa guise."),
    ("empêchement", "avoir un empêchement"),
}
# Examples whose English repeats the gloss although the French shows another word, the noun on a verb's card.
DROP = {
    ("poster", "La banque est en face de la poste."),
    ("poster", "Bonne idée. Et je passe à la poste, comme ça je fais d'une pierre deux coups."),
    ("critiquer", "Cette décision a entraîné de nombreuses critiques."),
}
STOP = set("to a an the of one's oneself someone something sb sth or and in on at for "
           "with from by as up out off into over etc that this it its not no".split())
IRREGULAR = {'go':['went','gone','goes','going'],'take':['took','taken','takes'],'leave':['left','leaves'],'see':['saw','seen','sees'],'make':['made','makes'],'do':['did','done','does'],'have':['had','has','having'],'say':['said','says'],'get':['got','gotten','gets'],'come':['came','comes','coming'],'give':['gave','given','gives'],'know':['knew','known','knows'],'think':['thought'],'find':['found'],'tell':['told'],'become':['became'],'feel':['felt'],'bring':['brought'],'begin':['began','begun'],'keep':['kept'],'hold':['held'],'write':['wrote','written'],'stand':['stood'],'hear':['heard'],'let':['lets'],'mean':['meant'],'meet':['met'],'run':['ran'],'pay':['paid'],'sit':['sat'],'speak':['spoke','spoken'],'lie':['lay','lain','lied'],'lead':['led'],'grow':['grew','grown'],'lose':['lost'],'fall':['fell','fallen'],'send':['sent'],'build':['built'],'understand':['understood'],'draw':['drew','drawn'],'break':['broke','broken'],'spend':['spent'],'rise':['rose','risen'],'drive':['drove','driven'],'buy':['bought'],'wear':['wore','worn'],'choose':['chose','chosen'],'eat':['ate','eaten'],'drink':['drank','drunk'],'sleep':['slept'],'sell':['sold'],'teach':['taught'],'catch':['caught'],'fight':['fought'],'throw':['threw','thrown'],'forget':['forgot','forgotten'],'swim':['swam'],'sing':['sang','sung'],'fly':['flew','flown','flies'],'hide':['hid','hidden'],'shake':['shook'],'steal':['stole','stolen'],'bite':['bit','bitten'],'freeze':['froze','frozen'],'wake':['woke','woken'],'ride':['rode','ridden'],'feed':['fed'],'hang':['hung'],'shoot':['shot'],'dig':['dug'],'bear':['bore','born','borne'],'child':['children'],'man':['men'],'woman':['women'],'person':['people'],'foot':['feet'],'tooth':['teeth'],'mouse':['mice'],'good':['better','best'],'bad':['worse','worst'],'die':['died','dead','death'],'be':['was','were','been','am','is','are']}


def _stem(word):
    w = word.lower()
    if len(w) > 4 and w[-3:] in ("ies", "ied"):
        w = w[:-3] + "y"
    for suffix in ("ing", "ed", "es", "s", "e"):
        if len(w) > (3 if suffix == "s" else 4) and w.endswith(suffix):
            return w[: -len(suffix)]
    return w


def _keys(gloss):
    words = [w for w in re.findall(r"[a-zA-Z]+", re.sub(r"\([^)]*\)", "", gloss)) if w.lower() not in STOP and len(w) > 1]
    out = set()
    for w in words:
        out.add(_stem(w))
        out.update(_stem(x) for x in IRREGULAR.get(w.lower(), []))
    return out


def fits(glosses, example, term=None):
    """True when the example's English uses a word from one of the first two glosses."""
    if term is not None and (term, example["fr"]) in KEEP:
        return True
    if term is not None and (term, example["fr"]) in DROP:
        return False
    if not glosses or not _keys(glosses[0]):
        # A gloss made only of small words ("not", "as") can't be checked this way.
        return True
    keys = set().union(*(_keys(g) for g in glosses[:2]))
    words = {_stem(w) for w in re.findall(r"[a-zA-Z]+", example["en"])}
    # A longer key also counts at the start of a compound: "head" in "headache".
    return bool(keys & words) or any(w.startswith(k) for k in keys if len(k) >= 4 for w in words)


DETERMINERS = set("le la les l un une des du de d au aux mon ma mes ton ta tes son sa ses notre nos votre vos "
                  "leur leurs ce cet cette ces quel quelle quels quelles".split())
LEVELS = ["A1", "A2", "B1", "B2", "C1", "C2"]


def lesson_lines():
    """Short lesson sentences by the entry each of their words most often belongs to, with the lesson's level.
    A noun counts only after a determiner, so « il se brosse les dents » isn't an example for « une brosse »."""
    forms = json.loads((DECK_DIR / "forms.json").read_text(encoding="utf-8"))["forms"]
    nouns = {e["id"] for e in json.loads((DECK_DIR / "frequency.json").read_text(encoding="utf-8"))["entries"] if e.get("pos") == "nom"}
    by_entry = {}
    for lesson in json.loads((DECK_DIR / "lessons.json").read_text(encoding="utf-8"))["lessons"]:
        if lesson["id"] in REGIONAL_LESSONS:
            continue
        lines = lesson.get("phrases", []) + [x for s in lesson.get("sections", []) for x in s["examples"]] + lesson.get("dialogue", [])
        for line in lines:
            fr, en = line["fr"], line["en"]
            if len(fr) > 90 or "—" in fr:
                continue
            # « S'il vous plaît » is a set phrase, not an example of « plaire ».
            plain = re.sub(r"s'il (vous|te) pla[iî]t", " ", fr.lower().replace("’", "'"))
            tokens = re.findall(r"[a-zàâçéèêëîïôûùüÿœæ-]+", plain)
            for i, token in enumerate(tokens):
                ids = forms.get(token)
                if not ids or ids[0] == "*":
                    continue
                if ids[0] in nouns and (i == 0 or tokens[i - 1] not in DETERMINERS):
                    continue
                by_entry.setdefault(ids[0], []).append({"fr": fr, "en": en, "level": lesson["level"]})
    return by_entry


def fit(deck):
    """Fits the deck's examples in place; returns the (dropped, added) counts."""
    lines = lesson_lines()
    dropped = added = 0
    for e in deck["entries"]:
        old = e.get("examples", [])
        kept = [x for x in old if fits(e["en"], x, e["term"])]
        dropped += len(old) - len(kept)
        if not kept and e["level"] in FILL_LEVELS:
            seen = set()
            # From lessons up to one level above the card, so an A1 word isn't shown in the passé simple.
            near = [x for x in lines.get(e["id"], []) if LEVELS.index(x["level"]) <= LEVELS.index(e["level"]) + 1]
            for x in sorted(near, key=lambda x: (len(x["fr"]), x["fr"])):
                if x["fr"] not in seen and fits(e["en"], x):
                    seen.add(x["fr"])
                    kept.append({"fr": x["fr"], "en": x["en"]})
                if len(kept) == 2:
                    break
            added += len(kept)
        if kept:
            e["examples"] = kept
        else:
            e.pop("examples", None)
    return dropped, added


def main():
    path = DECK_DIR / "frequency.json"
    text = path.read_text(encoding="utf-8")
    deck = json.loads(text)
    dropped, added = fit(deck)
    out = json.dumps(deck, ensure_ascii=False, indent=1) + "\n"
    if "--check" in sys.argv:
        if out != text:
            sys.exit(f"fit_examples.py: {dropped} examples don't fit their card and {added} could be added; run it without --check")
        return
    path.write_text(out, encoding="utf-8")
    print(f"{dropped} examples dropped, {added} added from lessons", file=sys.stderr)


if __name__ == "__main__":
    main()
