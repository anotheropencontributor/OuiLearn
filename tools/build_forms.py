#!/usr/bin/env python3
# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
#
# Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
# the GPL allows.

"""Build app/src/main/assets/deck/forms.json: every inflected form of the word list's entries.

The app uses it to know that « va » is « aller », « yeux » is « œil » and « belle » is « beau » when a
learner taps a word in a lesson or a story. For a form that belongs to several words, the entries are
listed most frequent first, so « suis » is « être » before « suivre ». "*" in a list stands for the
grammar word of the same spelling (deck/grammar.json), where Lexique counts that reading as the more
common one: « pendant » is the preposition before the adjective.

Input (not stored in the repository):
  Lexique 4.15   http://www.lexique.org/  (CC BY-SA 4.0)   Lexique4.15.txt, tab-separated, one row per form

Usage:
  python3 tools/build_forms.py Lexique4.15.txt

tools/forms_kept.tsv holds the reviewed order of the words whose readings Lexique's counts would put
the other way round, and a few second readings it doesn't give. A row there wins over Lexique.

Lexique 4.15 counts film subtitles only, so it lacks most literary verb forms (« confiât »,
« égarèrent »). Those are not in forms.json: the app conjugates the verbs of the decks itself
(FrenchConjugator.wordForms, read by WordMarker).

The same file and table always give the same forms.json, and a word added to the decks gets its forms
without changing how the others are read. With a newer Lexique, run tools/lock_deck.py afterwards and
add a row to the table for each reading that should stay as it was.

The output is CC BY-SA 4.0, like the decks, and lists Lexique as its source.
"""
import argparse
import csv
import json
import re
import sys
from collections import defaultdict
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from build_frequency_deck import PLURAL_TITLES, SINGULARS  # noqa: E402

ROOT = Path(__file__).resolve().parent.parent
DECK_DIR = ROOT / "app/src/main/assets/deck"
OUT = DECK_DIR / "forms.json"
FEMININE_LIST = Path(__file__).resolve().parent / "feminine.tsv"
KEPT_LIST = Path(__file__).resolve().parent / "forms_kept.tsv"

# Lexique's parts of speech for each kind of word-list entry.
DECK_POS = {"nom": {"NOM"}, "verbe": {"VER", "AUX"}, "adjectif": {"ADJ"}, "adverbe": {"ADV"}, "numéral": {"ADJ:num"}}
# Readings that belong to the grammar words: articles, prepositions, conjunctions, pronouns, and
# determiners. An adverb counts too when the word list doesn't have it (« ne », « comment »).
GRAMMAR_POS = re.compile(r"^(ART|PRE|CON|PRO|ADJ:(dem|ind|int|num|pos)|ADV)")
FORM = re.compile(r"^[a-zàâäçéèêëîïôöùûüÿœæ]+(?:-[a-zàâäçéèêëîïôöùûüÿœæ]+)*$")
REFLEXIVE = re.compile(r"^(se |s['’])")


def headword(entry):
    """The word Lexique files a card's forms under: « moquer » for « se moquer », « vacance » for « vacances »."""
    word = REFLEXIVE.sub("", entry["term"])
    return SINGULARS.get(word, word) if entry["pos"] == "nom" else word


def open_text(path):
    """Lexique 4 is UTF-8; the older Lexique 3 was Latin-1 in some copies."""
    raw = Path(path).read_bytes()
    try:
        return raw.decode("utf-8")
    except UnicodeDecodeError:
        return raw.decode("latin-1")


def columns(header):
    """Finds the columns by name, so a Lexique with its columns in another order still works."""
    names = [h.split("_", 1)[-1].lower() for h in header]

    def find(*wanted, avoid=()):
        for i, n in enumerate(names):
            if any(w == n or n.startswith(w) for w in wanted) and not any(a in n for a in avoid):
                return i
        return None

    cols = {
        "ortho": find("ortho", "word", "mot", avoid=("syll", "renv", "cgram")),
        "lemma": find("lemme", "lemma"),
        "cgram": find("cgram", avoid=("ortho",)),
        # Lexique 4 has one count for each reading of a form (FreqMot); Lexique 3 had film and book counts.
        "films": find("freqfilms", avoid=("lem",)) if find("freqfilms", avoid=("lem",)) is not None else find("freqmot"),
        "books": find("freqlivres", "freqbooks", avoid=("lem",)),
    }
    missing = [k for k in ("ortho", "lemma", "cgram") if cols[k] is None]
    if missing:
        sys.exit(f"Lexique file: no column for {', '.join(missing)} in {header}")
    return cols


def number(value):
    try:
        return float((value or "0").replace(",", "."))
    except ValueError:
        return 0.0


def drop_prefixed(forms, entries):
    """Lexique files some prefixed words under the plain one: « ultraconfidentielle » under confidentiel,
    « relectrice » under lecteur. A noun, adjective or adverb keeps only its own forms, so the card
    doesn't list them as its feminine and a tap on them doesn't open it."""
    pos = {e["id"]: e["pos"] for e in entries}
    own = defaultdict(set)
    for e in entries:
        own[e["id"]] |= {REFLEXIVE.sub("", e["term"]), headword(e)}
    for form, ids in forms.items():
        for i in ids:
            own[i].add(form)
    out = {}
    for form, ids in forms.items():
        kept = [i for i in ids if pos.get(i) not in ("nom", "adjectif", "adverbe")
                or not any(len(form) > len(g) + 1 and form.endswith(g) for g in own[i])]
        if kept:
            out[form] = kept
    return out


# Plurals Lexique files as words of their own or under another word, or doesn't list, so they would not
# open the card of their singular. « Porte-manteau » is the older spelling of « portemanteau », « plates-formes »
# of « plateformes », « audio-visuelle » of « audiovisuelle »; « tierce » and « grande-duchesse » are feminines, « sévice » a singular.
# « Flippant » is a card of its own besides the verb. « Chuis » is « je suis » as it is said, « min » is short for « minute »,
# and « deg » is « dég » without its accent.
PLURALS = {
    "adjudants-chefs": "lx-adjudant-chef-noun",
    "aigres-douces": "lx-aigre-doux-adj",
    "amours-propres": "lx-amour-propre-noun",
    "audio-visuelle": "lx-audiovisuel-adj",
    "audio-visuelles": "lx-audiovisuel-adj",
    "bagout": "bagou",
    "balayeuses": "lx-balayeur-noun",
    "beaux-fils": "lx-beau-fils-noun",
    "bornes-fontaines": "qc-borne-fontaine",
    "contre-productif": "contreproductif",
    "contre-productifs": "contreproductif",
    "contre-productive": "contreproductif",
    "contre-productives": "contreproductif",
    "crèmerie": "cremerie",
    "crèmeries": "cremerie",
    "crocs-en-jambe": "croc-en-jambe",
    "culs-de-sac": "lx-cul-de-sac-noun",
    "curricula": "lx-curriculum-noun",
    "derniers-nés": "dernier-ne",
    "eaux-de-vie": "eau-de-vie",
    "flippant": "flippant",
    "grande-duchesse": "lx-grand-duc-noun",
    "grandes-duchesses": "lx-grand-duc-noun",
    "hauts-de-forme": "lx-haut-de-forme-noun",
    "longs-métrages": "long-metrage",
    "loups-marins": "qc-loup-marin",
    "mots-dièse": "fr-mot-diese",
    "nids-de-poule": "nid-de-poule",
    "oiseaux-mouches": "oiseau-mouche",
    "perpète": "perpette",
    "petits-déj": "fr-petit-dej",
    "petits-enfants": "lx-petit-enfant-noun",
    "petits-fils": "lx-petit-fils-noun",
    "pieds-de-biche": "lx-pied-de-biche-noun",
    "plates-formes": "lx-plateforme-noun",
    "suissesse": "lx-suisse-adj",
    "suissesses": "lx-suisse-adj",
    "sévice": "lx-sevices-noun",
    "tierce": "lx-tiers-noun",
    "tierces": "lx-tiers-noun",
    "toutes-puissantes": "lx-tout-puissant-adj",
    "cieux": "lx-ciel-noun",
    "mesdemoiselles": "lx-mademoiselle-noun",
    "baux": "lx-bail-noun",
    "belles-mères": "lx-belle-mere-noun",
    "porte-bonheurs": "lx-porte-bonheur-noun",
    "porte-paroles": "lx-porte-parole-noun",
    "porte-manteau": "lx-portemanteau-noun",
    "porte-manteaux": "lx-portemanteau-noun",
    "porte-jarretelle": "lx-porte-jarretelles-noun",
    "belles-sœurs": "tp-belle-soeur",
    "grand-mamans": "tp-grand-maman",
    "grands-mamans": "tp-grand-maman",
    "caporaux-chefs": "lx-caporal-chef-noun",
    "arrière-grand-mères": "lx-arriere-grand-mere-noun",
    "chauffe-eaux": "lx-chauffe-eau-noun",
    "choux-fleurs": "lx-chou-fleur-noun",
    "chuis": "lx-etre-verb",
    "min": "lx-minute-noun",
    "deg": "tp-deg",
    "codes-barres": "lx-code-barres-noun",
    "coupe-feux": "lx-coupe-feu-noun",
    "couvre-feux": "lx-couvre-feu-noun",
    "émetteurs-récepteurs": "lx-emetteur-recepteur-noun",
    "francs-jeux": "lx-franc-jeu-noun",
    "francs-parlers": "lx-franc-parler-noun",
    "guets-apens": "lx-guet-apens-noun",
    "hirondeaux": "lx-hirondeau-noun",
    "hors-jeux": "lx-hors-jeu-noun",
    "littoraux": "lx-littoral-noun",
    "maîtres-chanteurs": "lx-maitre-chanteur-noun",
    "maîtres-nageurs": "lx-maitre-nageur-noun",
    "maréchaux-ferrants": "lx-marechal-ferrant-noun",
    "marteaux-piqueurs": "lx-marteau-piqueur-noun",
    "mères-grand": "lx-mere-grand-noun",
    "messeigneurs": "lx-monseigneur-noun",
    "monts-de-piété": "lx-mont-de-piete-noun",
    "mots-clics": "qc-mot-clic",
    "pare-feux": "lx-pare-feu-noun",
    "petits-déjeuners": "breakfast",
    "ponts-levis": "lx-pont-levis-noun",
    "pots-de-vin": "lx-pot-de-vin-noun",
    "tzigane": "tsigane",
    "tziganes": "tsigane",
    "ventes-débarras": "qc-vente-debarras",
    "wagons-lits": "wagon-lit",
    "walkies-talkies": "qc-walkie-talkie",
    # Adjectives in -al: Lexique has the feminine alone, or one of two plurals that are both right.
    "boréals": "lx-boreal-adj",
    "choraux": "lx-choral-adj",
    "discaux": "lx-discal-adj",
    "épiduraux": "lx-epidural-adj",
    "facials": "lx-facial-adj",
    "finals": "lx-final-adj",
    "mitraux": "lx-mitral-adj",
    "néonataux": "lx-neonatal-adj",
    "pascaux": "lx-pascal-adj",
    "préfrontaux": "lx-prefrontal-adj",
    "régionaux": "lx-regional-adj",
    "séminaux": "lx-seminal-adj",
    "tombals": "lx-tombal-adj",
    "tombaux": "lx-tombal-adj",
    "tribals": "lx-tribal-adj",
    "triomphaux": "lx-triomphal-adj",
}

# Plurals of the feminines in tools/feminine.tsv that take more than a final s.
FEMININE_PLURALS = {
    "adjudante-cheffe": "adjudantes-cheffes",
    "aide-soignante": "aides-soignantes",
    "businesswoman": "businesswomen",
    "caporale-cheffe": "caporales-cheffes",
    "dernière-née": "dernières-nées",
    "experte-comptable": "expertes-comptables",
    "lieutenante-colonelle": "lieutenantes-colonelles",
    "maréchale-ferrante": "maréchales-ferrantes",
    "morte-vivante": "mortes-vivantes",
    "première-née": "premières-nées",
    "sourde-muette": "sourdes-muettes",
}

# Lexique rows filed under a word they are no form of: the infinitive « passer » under prendre,
# « restent » under ruer, compounds under the verb they start with, the feminine of a pair under the
# masculine card that doesn't show it. A tap on one of these opened the wrong card.
NOT_FORMS = {
    "allier": "lx-aller-verb",
    "contrôler": "lx-chuter-verb",
    "emmener": "lx-expliquer-verb",
    "engraisser": "lx-entrer-verb",
    "passer": "lx-prendre-verb",
    "pincer": "lx-pouvoir-verb",
    "présenter": "lx-poster-verb",
    "regretter": "lx-rester-verb",
    "soigner": "lx-saler-verb",
    "restent": "lx-ruer-verb",
    "s": "lx-avoir-verb",
    "soulais": "lx-vouloir-verb",
    "spas": "lx-pas-adv",
    "lit-divan": "lx-lire-verb",
    "montre-la-moi": "lx-montrer-verb",
    "contre-intuitif": "lx-contrer-verb",
    "porte-bonheurs": "lx-porter-verb",
    "porte-conteneur": "lx-porter-verb",
    "porte-jarretelle": "lx-porter-verb",
    "porte-manteau": "lx-porter-verb",
    "porte-manteaux": "lx-porter-verb",
    "porte-paroles": "lx-porter-verb",
    "belle-mère": "lx-beau-pere-noun",
    "belles-mères": "lx-beau-pere-noun",
    "belle-soeur": "lx-beau-frere-noun",
    "belles-soeurs": "lx-beau-frere-noun",
    "grand-maman": "lx-grand-papa-noun",
    "grand-mamans": "lx-grand-papa-noun",
    # « une fausse note » is the adjective; the noun « un faux » (a forgery) has no feminine.
    "fausse": "lx-faux-noun",
    "bleue": "lx-bleu-noun",
    # « une laveuse » is a washing machine in Québec, with a card of its own, before it is a woman who washes.
    "laveuse": "lx-laveur-noun",
    "laveuses": "lx-laveur-noun",
    "marie": "lx-mari-noun",
    "scoute": "lx-ecouter-verb",
    "pétasses": "lx-peter-verb",
    # « Fours banaux » belong to feudal law; the card's banal has « banals ». « Le moral » has no plural.
    "banaux": "lx-banal-adj",
    "cérémoniaux": "lx-ceremonial-adj",
    "moraux": "lx-moral-noun",
    # Feminines that are other words, or no words: « une fourmilière » is an anthill, not an anteater.
    "ase": "lx-as-noun",
    "bales": "lx-bal-noun",
    "chiffonne": "lx-chiffon-noun",
    "demi-tonne": "lx-demi-ton-noun",
    "fère": "lx-fer-noun",
    "fourmilière": "lx-fourmilier-noun",
    "hirondelle": "lx-hirondeau-noun",
    "jeanne": "lx-jean-noun",
    "motelle": "lx-motel-noun",
    "nivelle": "lx-niveau-noun",
    "oublies": "lx-oubli-noun",
    "parasole": "lx-parasol-noun",
    "pleureux": "lx-pleureur-adj",
    "plum": "lx-plume-noun",
    "postère": "lx-poster-noun",
    "surelle": "lx-sureau-noun",
    "tronce": "lx-tronc-noun",
    "ute": "lx-ut-noun",
}

# Lexique counts some readings wrong, so a rare word would come first: it files « vous saurez » under
# « saurer » (to smoke fish) alone. These forms are read as the everyday word first.
USUAL_FIRST = {
    "parfait": "lx-parfait-adj",
    "suivant": "lx-suivant-adj",
    "saurez": "lx-savoir-verb",
    "sauriez": "lx-savoir-verb",
    "saurions": "lx-savoir-verb",
    "saurons": "lx-savoir-verb",
    "nouvelle": "lx-nouveau-adj",
    "nouvelles": "lx-nouveau-adj",
    # The heroine of a story, before the drug.
    "héroïne": "lx-heros-noun",
    "héroïnes": "lx-heros-noun",
    # « je vis à Paris » is vivre far more often than the passé simple of voir.
    "vis": "lx-vivre-verb",
    "déçu": "lx-decu-adj",
    "déçue": "lx-decu-adj",
    "déçus": "lx-decu-adj",
    "déçues": "lx-decu-adj",
    # « Une intervention salvatrice »: the adjective, far more often than a woman who saves.
    "salvatrice": "lx-salvateur-adj",
}


# Spellings read as the grammar word of deck/grammar.json first: « hélas » (alas) is Lexique's passé simple
# of « héler » (to hail) as well, and « un » and « une » are the article far more often than the number.
GRAMMAR_FIRST = {"hélas", "un", "une"}
# Spellings Lexique 4.15 also files as a number or under « ne », and that are never a grammar word.
NOT_GRAMMAR = {"centres", "civil", "né"}


# Lexique files the forms of beau, nouveau and vieux used before a vowel as words of their own
# (lemma « bel »), so they would open nothing: « un bel homme », « le Nouvel An », « un vieil ami ».
OWN_LEMMA_FORMS = {
    "bel": ["lx-beau-adj"],
    "nouvel": ["lx-nouveau-adj"],
    "vieil": ["lx-vieux-adj"],
    # The same goes for the numbers that take an s, and for « quatre-vingt » before another number:
    # « deux cents », « quatre-vingts », « quatre-vingt-trois ».
    "cents": ["cent-hundred", "lx-cent-noun"],
    "vingts": ["vingt"],
    "quatre-vingt": ["quatre-vingts"],
}


def feminine_readings(out, headwords, numbers=()):
    """The feminines tools/feminine.tsv gives a card where Lexique files them under no card of the decks
    (« autrice », « élue », « piétonne »), and their plurals, so that a tap on them in a text opens the card
    that shows them (« auteur/autrice »). A feminine with a card of its own keeps it, and a reading that
    is already listed keeps its place. A number has no plural: « les unes » is no form of « un »."""
    for line in FEMININE_LIST.read_text(encoding="utf-8").splitlines():
        if not line.strip() or line.startswith("#"):
            continue
        entry_id, feminine = line.split("\t")[:2]
        for word in (f.strip().lower() for f in feminine.split(",")):
            if not word or " " in word or word in headwords:
                continue
            plural = word if word.endswith(("s", "x", "z")) or entry_id.strip() in numbers else FEMININE_PLURALS.get(word, word + "s")
            for form in dict.fromkeys((word, plural)):
                if entry_id not in out.get(form, []):
                    out[form] = out.get(form, []) + [entry_id.strip()]


def usual_readings(forms, entries):
    """Lexique files some feminine nouns under the masculine one (« princesse » under prince, « veuve »
    under veuf). Where the decks have the feminine noun as a word of its own, its spelling and plural
    are read as that noun before any other noun. Then USUAL_FIRST goes first."""
    own = defaultdict(list)
    for e in entries:
        term = headword(e)
        if e["pos"] == "nom" and " " not in term:
            plural = term + "x" if term.endswith(("au", "eu")) else term if term.endswith(("s", "x", "z")) else term + "s"
            plural = PLURAL_TITLES.get(term, plural)
            for spelling in dict.fromkeys([term, plural]):
                own[spelling].append(e["id"])
    # A noun merged into its adjective's card (« noir ») still counts as a noun here, behind the adjective.
    merged = {e["id"] for e, pos in merged_readings(entries) if pos == "nom"}
    nouns = {e["id"] for e in entries if e["pos"] == "nom"} | merged
    out = {}
    for form, ids in forms.items():
        mine = own.get(form, [])
        others = [i for i in ids if i in nouns and i not in mine]
        if mine and others:
            rest = [i for i in ids if i not in mine]
            first_noun = min(rest.index(i) for i in others)
            if rest[first_noun] in merged:
                first_noun += 1
            ids = rest[:first_noun] + mine + rest[first_noun:]
        first = USUAL_FIRST.get(form)
        if first is not None:
            ids = [first] + [i for i in ids if i != first]
        out[form] = ids
    return out


ID_POS = {"noun": "nom", "adj": "adjectif", "verb": "verbe", "adv": "adverbe"}


def merged_readings(entries):
    """The card that stayed, with the part of speech of the card that left, for each noun and adjective
    of one word merged into one card (ids.json, "renamed"): « érudite », the adjective's feminine, is
    then read as the noun card « érudit »."""
    renamed = json.loads((DECK_DIR / "ids.json").read_text(encoding="utf-8"))["entries"].get("renamed", {})
    by_id = {e["id"]: e for e in entries}
    found = []
    for old, new in renamed.items():
        word, _, kind = old.rpartition("-")
        kept = by_id.get(new)
        if kept and new.rpartition("-")[0] == word and ID_POS.get(kind, kept["pos"]) != kept["pos"]:
            found.append((kept, ID_POS[kind]))
    return found


def write(out, source):
    lines = [f"{json.dumps(k, ensure_ascii=False)}:{json.dumps(v, ensure_ascii=False, separators=(',', ':'))}" for k, v in out.items()]
    body = ",\n".join(lines)
    OUT.write_text(
        '{"format":1,\n"source":' + json.dumps(source, ensure_ascii=False) + ',\n"forms":{\n' + body + "\n}}\n",
        encoding="utf-8",
    )


def kept_readings():
    """tools/forms_kept.tsv: form -> its readings, in order."""
    kept = {}
    for line in KEPT_LIST.read_text(encoding="utf-8").splitlines():
        if line.strip() and not line.startswith("#"):
            form, ids = line.split("\t")
            kept[form] = ids.split()
    return kept


def current_ids(forms, known):
    """The forms kept from the last build, with each reading under the ID its card has now.

    Two cards merged into one leave a renamed ID in ids.json; a reading that has no card any more goes.
    """
    renamed = json.loads((DECK_DIR / "ids.json").read_text(encoding="utf-8"))["entries"].get("renamed", {})

    def now(i):
        while i in renamed:
            i = renamed[i]
        return i

    out = {}
    for form, ids in forms.items():
        readings = []
        for i in map(now, ids):
            if (i == "*" or i in known) and i not in readings:
                readings.append(i)
        if readings:
            out[form] = readings
    return out


def regional_variants(core, headwords):
    """The other region's word on a regional card, where no card has that word as its own.

    « cell » is only a line on the Québec card « cellulaire », so a tap on the word opens that card.
    """
    found = {}
    for e in core:
        if e.get("region", "all") == "all":
            continue
        for v in e.get("variants", []):
            term = v["term"].lower()
            if v.get("region", "all") != "all" and FORM.match(term) and term not in headwords:
                found.setdefault(term, []).append(e["id"])
    return found


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("lexique")
    args = parser.parse_args()

    deck = json.loads((DECK_DIR / "frequency.json").read_text(encoding="utf-8"))
    # The hand-written words of core.json that Lexique knows too (« livre », « bête », « marche »), so
    # that a spelling they share with a verb form lists them. Regional words keep the finder's guesses.
    core = json.loads((DECK_DIR / "core.json").read_text(encoding="utf-8"))
    # The topic nouns and adjectives too, so « clochers » opens « clocher » the bell tower. Not the topic
    # verbs: Lexique has only a few forms of most of them (bachoter: three), and a card listed here no
    # longer gets the regular forms the app makes itself (« elle bachote »).
    topics = json.loads((DECK_DIR / "topics.json").read_text(encoding="utf-8"))
    # A text finds « où » as a word of grammar.json, which leads to its card.
    small = {w.get("card") for w in json.loads((DECK_DIR / "grammar.json").read_text(encoding="utf-8"))["words"]}
    # « s'avérer » is written "verbe pronominal" in core.json; its forms are a verb's.
    hand = [dict(e, pos="verbe") if e.get("pos") == "verbe pronominal" else e for e in core["entries"]]
    deck["entries"] = deck["entries"] + [
        e for e in hand + [t for t in topics["entries"] if t.get("pos") != "verbe"]
        if e["type"] == "word" and e.get("pos") in DECK_POS and "region" not in e and " " not in e["term"] and e["id"] not in small
    ]
    wanted = defaultdict(list)
    oe = {}
    for e, pos in [(e, e["pos"]) for e in deck["entries"]] + merged_readings(deck["entries"]):
        lemma = headword(e)
        wanted[(lemma, pos)].append(e["id"])
        if "œ" in lemma:
            # Lexique writes « oeil », « coeur »: find those, and give their forms back the ligature.
            wanted[(lemma.replace("œ", "oe"), pos)].append(e["id"])
            oe[e["id"]] = True

    rows = csv.reader(open_text(args.lexique).splitlines(), delimiter="\t", quoting=csv.QUOTE_NONE)
    cols = columns(next(rows))
    freq = defaultdict(lambda: defaultdict(float))
    for row in rows:
        form, lemma, cgram = row[cols["ortho"]].lower(), row[cols["lemma"]].lower(), row[cols["cgram"]]
        if not FORM.match(form):
            continue
        weight = sum(number(row[cols[k]]) for k in ("films", "books") if cols[k] is not None)
        ids = [i for pos, cgrams in DECK_POS.items() if cgram in cgrams for i in wanted.get((lemma, pos), [])]
        if ids:
            for i in ids:
                spelled = form.replace("oe", "œ") if i in oe else form
                freq[spelled][i] += weight
        elif GRAMMAR_POS.match(cgram):
            freq[form]["*"] += weight

    terms = {e["id"]: REFLEXIVE.sub("", e["term"]).lower() for e in deck["entries"]}
    out = {}
    for form in sorted(freq):
        readings = freq[form]
        ids = sorted(readings, key=lambda i: (-readings[i], i))
        if ids == ["*"]:
            continue
        # A word's own spelling, with nothing else to choose from, is already known to the app.
        if len(ids) == 1 and terms.get(ids[0]) == form:
            continue
        out[form] = ids

    def merge(kept):
        """A form of [kept] keeps its readings in their order. A reading Lexique adds goes before the
        first of them that Lexique counts as rarer: « un livre » before « il livre »."""
        for form, ids in out.items():
            if form in kept:
                readings = list(kept[form])
                for i in ids:
                    if i in readings:
                        continue
                    rarer = [n for n, k in enumerate(readings) if freq[form].get(k, 0.0) < freq[form][i]]
                    readings.insert(rarer[0] if rarer else len(readings), i)
                kept[form] = readings
            else:
                kept[form] = ids
        return dict(sorted(kept.items()))

    known = {e["id"] for e in deck["entries"] + core["entries"] + topics["entries"]}
    out = merge(current_ids(kept_readings(), known))
    source = "Lexique (B. New, C. Pallier et al., http://www.lexique.org), CC BY-SA 4.0: " + Path(args.lexique).name
    headwords = {e["term"].lower() for e in deck["entries"] + core["entries"]}
    headwords |= {e["term"].lower() for e in json.loads((DECK_DIR / "topics.json").read_text(encoding="utf-8"))["entries"]}
    headwords |= {headword(e) for e in deck["entries"]}
    for form, ids in regional_variants(core["entries"], headwords).items():
        out.setdefault(form, ids)
    for form, ids in OWN_LEMMA_FORMS.items():
        out.setdefault(form, ids)
    out = usual_readings(drop_prefixed(dict(sorted(out.items())), deck["entries"]), deck["entries"])
    # The singular opens the card too, after a card of its own: « un ébat », and « environ » the adverb.
    for e in deck["entries"]:
        if e["pos"] == "nom" and e["term"] in SINGULARS:
            singular = headword(e)
            readings = out.get(singular) or [other["id"] for other in deck["entries"] if other["term"] == singular]
            out[singular] = readings if e["id"] in readings else readings + [e["id"]]
    for form, entry_id in PLURALS.items():
        out[form] = [entry_id] + [i for i in out.get(form, []) if i != entry_id]
    for form, entry_id in [*NOT_FORMS.items(), *((form, "*") for form in NOT_GRAMMAR)]:
        left = [i for i in out.get(form, []) if i != entry_id]
        # As above, a spelling left with only its own card, or only the grammar word, isn't listed.
        if left and left != ["*"] and not (len(left) == 1 and terms.get(left[0]) == form):
            out[form] = left
        else:
            out.pop(form, None)
    feminine_readings(out, headwords, {e["id"] for e in deck["entries"] if e.get("pos") == "numéral"})
    for form in GRAMMAR_FIRST:
        out[form] = ["*"] + [i for i in out.get(form, []) if i != "*"]
    # Lexique misses some forms of rare topic words (polyvalentes); the app makes no forms of its own
    # for a card listed here, so the regular plurals are added.
    for e in topics["entries"]:
        if e["type"] != "word" or e.get("pos") not in ("nom", "adjectif") or not any(e["id"] in v for v in out.values()):
            continue
        singulars = [e["term"]] + [f for f, v in out.items() if e["id"] in v and f.endswith("e") and f != e["term"]][:1]
        for word in singulars if e["pos"] == "adjectif" else singulars[:1]:
            if not word.endswith(("s", "x", "z")) and " " not in word and "-" not in word:
                out.setdefault(word + ("x" if word.endswith(("eau", "eu")) else "s"), [e["id"]])
    out = dict(sorted(out.items()))
    write(out, source)
    entries = {i for v in out.values() for i in v} - {"*"}
    print(f"{len(out)} forms for {len(entries)} of {len(deck['entries'])} entries -> {OUT.relative_to(ROOT)}")


if __name__ == "__main__":
    main()
