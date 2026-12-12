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

"""Build app/src/main/assets/deck/frequency.json from Lexique and Wiktionary.

Inputs (not stored in the repository):
  Lexique 4.15     http://www.lexique.org/  (CC BY-SA 4.0)  -> Lexique4.15.txt
  Kaikki.org French extract of English Wiktionary (CC BY-SA 4.0 / GFDL)
                   https://kaikki.org/dictionary/French/   -> kaikki.org-dictionary-French.jsonl

Usage:
  python3 tools/build_frequency_deck.py Lexique4.15.txt kaikki.org-dictionary-French.jsonl [--limit 8000]
"""
import argparse
import csv
import json
import re
import sys
import unicodedata
from collections import defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DECK_DIR = ROOT / "app/src/main/assets/deck"

POS = {"NOM": ("noun", "nom"), "VER": ("verb", "verbe"), "ADJ": ("adj", "adjectif"), "ADV": ("adv", "adverbe")}
LEVELS = [(800, "A1"), (2000, "A2"), (3500, "B1"), (5500, "B2"), (8000, "C1")]
OFFENSIVE = {"offensive", "derogatory", "pejorative", "slur", "ethnic", "vulgar"}
SKIP_TAGS = {"form-of", "alt-of", "obsolete", "archaic", "rare", "abbreviation", "misspelling", "nonstandard", "historical"}
# Homographs where Wiktionary's entry order puts the rarer gender first.
MAIN_GENDER = {"mort": "f", "crêpe": "f", "bouffe": "f", "plastique": "m", "cartouche": "f", "tire": "f",
               "juge": "mf", "suspense": "m", "coke": "f"}
# Wiktionary lists both genders, but one is standard today.
USUAL_GENDER = {"amour": "m", "clope": "f", "évêque": "m", "hymne": "m"}
# Wiktionary sense lines that describe usage instead of translating.
NOT_A_GLOSS = re.compile(r"^(used |synonym of|alternative |form of|plural of|feminine of|abbreviation of|"
                         r"initialism of|the most common|clipping of|ellipsis of)", re.IGNORECASE)
MAX_GLOSS = 60
# Verbs only used pronominally, where Wiktionary also lists a rare non-reflexive sense.
PRONOMINAL = {"souvenir", "méfier", "évanouir", "écrouler", "emparer", "suicider", "repentir", "abstenir",
              "attarder", "démener", "affairer", "moquer", "enfuir", "évader"}
# Verbs that start with an aspirated h keep « se » in full.
H_ASPIRE = {"hâter", "heurter", "hisser", "hasarder", "hérisser"}
# The other-gender sense is too obscure to be worth a note.
NO_NOTE = {"espace", "part", "période", "liquide", "pipe", "barbe", "marine", "aigle", "tata", "suspense",
           "foudre", "tire", "pique", "bouffe"}
# Wiktionary's synonyms here are archaic negation words, not alternatives.
NO_SYNONYMS = {"pas"}
# Wiktionary's examples are for a sense the card doesn't show (« moi avec », me too, is regional).
NO_EXAMPLES = {"avec"}
# A few of Wiktionary's examples have the English where the French should be.
ENGLISH_WORDS = re.compile(r"\b(the|with|you|is|was|I)\b")
FRENCH_WORDS = re.compile(r"\b(le|la|les|un|une|de|du|des|et|est|je|tu|il|elle|on|ce|ça|en|à|pas|que|qui)\b", re.IGNORECASE)
# Synonyms that are wrong for the card: from a sense it doesn't show (bécosses is a « lieu » only as
# an outhouse), not French, or from a region the app doesn't cover where France and Québec use the word
# for something else (tapette). None drops the synonym; the others get their usual spelling.
SYNONYM_FIXES = {
    ("lieu", "bécosses"): None,
    ("lieu", "anus mundi"): None,
    ("tong", "slache"): None,
    ("tong", "tapette"): None,
    ("vue", "visionnement"): None,
    ("pétard", "péteux"): None,
    ("beaucoup", "brâment"): None,
    ("exagérer", "charier"): {"term": "charrier", "register": "familier"},
    ("baby-sitter", "gardien m"): {"term": "gardien", "region": "qc"},
    ("tong", "gougonne"): {"term": "gougoune", "register": "familier", "region": "qc"},
}
# Examples are left out when the English swears or the French uses a word from tools/unlisted.tsv,
# so cards a child may see stay clean. The swearing words themselves are unlisted cards.
SWEARING = re.compile(r"\b(fuck\w*|shit\w*|bitch\w*|cunt|dick|cock|pussy|arse\w*|asshole|bastard|whore|slut|piss\w*|"
                      r"bollocks|wank\w*|tits?|boobs?|twat|crap\w*|damn\w*|goddamn|bloody|penis|horny)\b", re.IGNORECASE)
UNLISTED_TERMS = {line.split("#", 1)[1].split("(")[0].strip()
                  for line in (Path(__file__).with_name("unlisted.tsv")).read_text(encoding="utf-8").splitlines()
                  if line.strip() and not line.startswith("#") and "#" in line} - {"a", "baiser", "cochon", "monté"}
# (Those four have a listed homograph: a, avoir; un baiser, a kiss; un cochon, a pig; monté, climbed.)
WORD = re.compile(r"[a-zàâäçéèêëîïôöùûüÿœæ]+")


def swears(fr, en):
    return bool(SWEARING.search(en)) or any(w in UNLISTED_TERMS for w in WORD.findall(fr.lower()))


# Synonyms no longer in use, such as « aéroplane » for « avion ».
OLD_TAGS = {"obsolete", "archaic"}
RARE_TAGS = {"slang", "colloquial", "dated", "regional", "dialectal", "Quebec", "Louisiana", "Belgium", "Switzerland", "Africa"}
REGISTERS = [
    ({"vulgar"}, "vulgaire"),
    ({"slang"}, "populaire"),
    ({"colloquial", "informal", "familiar"}, "familier"),
    ({"literary", "poetic"}, "littéraire"),
    ({"formal"}, "soutenu"),
]
QUEBEC = {"Quebec", "Canada", "North-America", "Canadian"}
FRANCE = {"France", "Europe", "European"}
# Places the app doesn't teach: in Louisiana « espoir » is also a boyfriend and « drapeau » a nappy.
OTHER_REGIONS = {"Louisiana", "Cajun", "Acadia", "Missouri", "Belgium", "Switzerland", "Luxembourg", "Africa",
                 "Southern-Africa", "Morocco", "Algeria", "Tunisia", "Maghreb", "Congo", "Rwanda", "Burundi",
                 "Cameroon", "Senegal", "Ivory-Coast", "Haiti", "Antilles", "Réunion", "New-Caledonia", "Lebanon",
                 "Vietnam", "Lyon", "Marseille", "Toulouse", "Alsace", "Lorraine", "Normandy", "Picardy",
                 "Brittany", "Provence"}
DIALECT = {"dialectal", "regional"}


def elsewhere(tags):
    return bool(tags & (OTHER_REGIONS | DIALECT)) and not tags & (QUEBEC | FRANCE)


def other_region(sense):
    """A sense only used where the app doesn't teach. Wiktionary's region tags also spread from the
    headword line (« poison m or (Louisiana) f ») to every sense, so the sense's own label decides."""
    if not elsewhere(set(sense.get("tags", []))):
        return False
    label = re.match(r"\(([^)]*)\)", (sense.get("raw_glosses") or [""])[0])
    if not label or "also" in label.group(1) or "especially" in label.group(1):
        return False
    label = label.group(1).replace("-", " ")
    return (any(r.replace("-", " ") in label for r in OTHER_REGIONS)
            or (any(d in label for d in DIALECT) and " or " not in label))


def slug(text):
    text = unicodedata.normalize("NFD", text.lower())
    text = "".join(c for c in text if unicodedata.category(c) != "Mn").replace("œ", "oe").replace("æ", "ae")
    return re.sub(r"[^a-z0-9]+", "-", text).strip("-")


def level_for(rank):
    for limit, level in LEVELS:
        if rank <= limit:
            return level
    return "C2"


def register_for(tags):
    for keys, label in REGISTERS:
        if keys & tags:
            return label
    return None


def region_for(tags):
    if tags & QUEBEC:
        return "qc"
    if tags & FRANCE:
        return "fr"
    return None


def read_lexique(path):
    lemmas = {}
    genders = defaultdict(set)
    with open(path, encoding="utf-8") as f:
        rows = csv.reader(f, delimiter="\t")
        next(rows)
        for row in rows:
            lemma, cgram, genre, freq_lemma = row[3], row[4], row[6], row[11]
            if cgram not in POS or not lemma.isalpha() and "-" not in lemma and "'" not in lemma:
                continue
            if lemma[0].isupper() or any(ch.isdigit() for ch in lemma):
                continue
            key = (lemma, cgram)
            freq = float(freq_lemma or 0)
            lemmas[key] = max(lemmas.get(key, 0.0), freq)
            if cgram == "NOM" and row[0] == lemma and genre:
                genders[lemma].add(genre)
    ranked = sorted(lemmas.items(), key=lambda kv: -kv[1])
    return [(lemma, cgram) for (lemma, cgram), _ in ranked], genders


def read_fixes(path):
    fixes = {}
    if path.exists():
        for line in path.read_text(encoding="utf-8").splitlines():
            if line.strip() and not line.startswith("#"):
                lemma, pos, glosses = line.split("\t")
                fixes[(lemma, pos)] = [g.strip() for g in glosses.split(";")]
    return fixes


FIXES = read_fixes(Path(__file__).with_name("frequency_fixes.tsv"))


def read_kaikki(path, wanted):
    """Wiktionary entries for the wanted (lemma, pos) pairs, and the œ spellings of lemmas Lexique writes with "oe"."""
    entries = defaultdict(list)
    spelled = {}
    with open(path, encoding="utf-8") as f:
        for line in f:
            d = json.loads(line)
            word, pos = d.get("word") or "", d.get("pos")
            key = (word, pos)
            if key in wanted:
                entries[key].append(d)
            elif "œ" in word and (word.replace("œ", "oe"), pos) in wanted:
                # Lexique spells sœur, cœur and œil as soeur, coeur and oeil: without this they never match.
                entries[(word, pos)].append(d)
                spelled[word.replace("œ", "oe")] = word
    return entries, spelled


def clean_gloss(gloss):
    """Drop Wiktionary's long bracketed explanations: « error (the condition of one who…) » -> « error »."""
    gloss = re.sub(r"\s*\([^()]{25,}\)", "", gloss).strip(" ;,")
    if len(gloss) > MAX_GLOSS:
        cut = max(gloss.rfind(",", 0, MAX_GLOSS), gloss.rfind(";", 0, MAX_GLOSS))
        if cut > 0:
            gloss = gloss[:cut]
    # A cut inside a bracket leaves it open: « subtitle (textual versions of the dialogue in films ».
    while gloss.count("(") > gloss.count(")"):
        gloss = gloss[: gloss.rfind("(")].strip(" ;,")
    return gloss


def pronominal(lemma, entries):
    """« absenter » -> « s'absenter » when Wiktionary has no non-reflexive sense at all."""
    senses = [s for d in entries for s in d.get("senses", []) if s.get("glosses")]
    if lemma not in PRONOMINAL and (not senses or not all("reflexive" in s.get("tags", []) for s in senses)):
        return lemma
    if lemma[0] in "aeiouéèêâîôûy" or (lemma[0] == "h" and lemma not in H_ASPIRE):
        return "s'" + lemma
    return "se " + lemma


def usable(sense):
    tags = set(sense.get("tags", []))
    return (sense.get("glosses") and not (tags & SKIP_TAGS) and not other_region(sense)
            and not sense.get("form_of") and not sense.get("alt_of"))


def alternatives(items, term, limit):
    out, seen = [], {term}
    for item in items:
        word = item.get("word", "").strip()
        if not word or word in seen or len(word) > 40:
            continue
        seen.add(word)
        tags = set(item.get("tags", []))
        if tags & OLD_TAGS or "vulgar" in tags or word in UNLISTED_TERMS or elsewhere(tags) \
                or SYNONYM_FIXES.get((term, word), word) is None:
            continue
        if (term, word) in SYNONYM_FIXES:
            fixed = SYNONYM_FIXES[(term, word)]
            if fixed["term"] not in seen:
                seen.add(fixed["term"])
                out.append(dict(fixed))
            if len(out) == limit:
                break
            continue
        alt = {"term": word}
        register = register_for(tags)
        region = region_for(tags)
        if register:
            alt["register"] = register
        if region:
            alt["region"] = region
        out.append(alt)
        if len(out) == limit:
            break
    return out


def head_gender(entry, lemma):
    for head in entry.get("head_templates", []):
        text = head.get("expansion", "")
        if not text.startswith(lemma):
            continue
        rest = text[len(lemma):].strip()
        if rest.startswith("by sense") or re.match(r"^m or f\b", rest) or re.match(r"^f or m\b", rest):
            return "mf"
        m = re.match(r"^(m|f)( pl)?\b", rest)
        if m:
            return m.group(1) + ("pl" if m.group(2) else "")
    return None


def noun_gender(lemma, kaikki, lexique):
    """Pick the main gender and the dictionary entries that go with it.

    Homographs such as le poêle / la poêle get one card for the main word and
    a note about the other. Wiktionary lists homographs in no particular order,
    so the entry with the most senses is taken as the main one.
    """
    single = next(iter(lexique)) if len(lexique) == 1 and lexique <= {"m", "f"} else None
    tagged = [(head_gender(d, lemma), d) for d in kaikki]
    if lemma in MAIN_GENDER:
        main = MAIN_GENDER[lemma]
        tagged.sort(key=lambda t: t[0] != main)
        ranked = [t for t in tagged if t[0]]
        return main, other_note(lemma, main, ranked), [d for g, d in tagged if not g or g == main or main == "mf"]
    if not any(g for g, _ in tagged):
        return single or ("mf" if lexique else None), None, kaikki
    first = next((x for d in kaikki for x in d.get("senses", []) if usable(x)), None)
    if first and "by-personal-gender" in first.get("tags", []):
        return "mf", None, kaikki
    if single:
        return single, None, [d for g, d in tagged if not g or g[0] == single] or kaikki
    def weight(item):
        return len([x for x in item[1].get("senses", []) if usable(x)])
    ranked = sorted([t for t in tagged if t[0]], key=weight, reverse=True)
    main = ranked[0][0]
    same = [d for g, d in tagged if not g or g == main or main == "mf"]
    return main, other_note(lemma, main, ranked), same


def other_note(lemma, main, ranked):
    if lemma in NO_NOTE:
        return None
    note = None
    other = next(((g, d) for g, d in ranked if g != main and g != "mf" and main != "mf" and g[0] != main[0]), None)
    if other:
        gloss = next((x["glosses"][-1] for x in other[1].get("senses", [])
                      if usable(x) and not set(x.get("tags", [])) & (OFFENSIVE | RARE_TAGS)), None)
        if gloss and len(gloss) <= 60:
            article = "la" if other[0].startswith("f") else "le"
            if lemma[0] in "aeiouéèêhâîôû":
                article = "l’"
            note = f"Also {'feminine' if other[0].startswith('f') else 'masculine'}: {article}{'' if article.endswith('’') else ' '}{lemma} means “{gloss}”."
    return note


def dialogue(en):
    """English has no dialogue dash: « A. — B. » becomes 'A.' 'B.'. Any other dash: None, skip it."""
    if "—" not in en:
        return en
    turns = [t.strip() for t in re.split(r"\s*—\s*", en) if t.strip()]
    if len(turns) == 2 and all(t[-1] in ".!?…" for t in turns):
        return " ".join(f"'{t}'" for t in turns)
    return None


def examples_for(senses):
    """Wiktionary's own usage examples, two at most. Quotations from books and songs are left out:
    they aren't Wiktionary's to license, they lose their source here, and many use old spelling."""
    examples = []
    for s in senses:
        for ex in s.get("examples", []):
            fr, en = ex.get("text", "").strip(), (ex.get("english") or ex.get("translation") or "").strip()
            if ex.get("type") == "quotation" or not fr or not en or "\n" in fr + en or "please add" in en:
                continue
            # Brackets are Wiktionary's notes: « 45 [quarante-cinq] », « […] ».
            if "[" in fr or (ENGLISH_WORDS.search(fr) and not FRENCH_WORDS.search(fr)):
                continue
            en = dialogue(en)
            if not en:
                continue
            if len(fr) <= 140 and len(en) <= 160 and not swears(fr, en):
                examples.append({"fr": fr, "en": en})
            if len(examples) == 2:
                return examples
    return examples


# Notes for nouns whose everyday meaning is the plural one, kept with the gloss fixes in frequency_fixes.tsv.
PLURAL_NOTES = {
    "lunette": "For glasses, French uses the plural: des lunettes, mes lunettes de soleil.",
    "économie": "Faire des économies: to save money.",
}


def grammar_meanings():
    """The first meaning of each word in grammar.json: « neuf » is nine before it is brand new."""
    words = json.loads((DECK_DIR / "grammar.json").read_text(encoding="utf-8")).get("words", [])
    return {w["term"].lower(): re.sub(r"\s*\([^)]*\)", "", w["en"]).split(";")[0].strip() for w in words if w.get("term") and w.get("en")}


# Cards for a rarer word spelled like a grammar word: the card says so, or a learner who looks up
# « mille » meets only "mile". Adverbs and prepositions with the same meaning need no note.
GRAMMAR_HOMOGRAPH_POS = {"nom", "adjectif"}


def grammar_note(entry, meanings):
    meaning = meanings.get(entry["term"].lower())
    if not meaning or entry.get("pos") not in GRAMMAR_HOMOGRAPH_POS or meaning in entry["en"][0]:
        return
    note = f"Also the grammar word « {entry['term']} »: {meaning}."
    entry["notes"] = f"{entry['notes']} {note}" if entry.get("notes") else note


def build_entry(lemma, cgram, rank, kaikki, genders):
    gender, note = None, None
    if cgram == "NOM":
        gender, note, kaikki = noun_gender(lemma, kaikki, genders.get(lemma, set()))
        gender = USUAL_GENDER.get(lemma, gender)
    senses = [s for d in kaikki for s in d.get("senses", []) if usable(s)]
    if not senses:
        return None
    if set(senses[0].get("tags", [])) & (OFFENSIVE - {"vulgar"}):
        return None
    senses = senses[:1] + [s for s in senses[1:] if not set(s.get("tags", [])) & OFFENSIVE]
    glosses = []
    for s in senses:
        gloss = clean_gloss(s["glosses"][-1].strip())
        if gloss and len(gloss) <= MAX_GLOSS and not NOT_A_GLOSS.match(gloss) and gloss not in glosses:
            glosses.append(gloss)
        if len(glosses) == 3:
            break
    fix = FIXES.get((lemma, POS[cgram][1]))
    if fix:
        glosses = fix[:4]
    if not glosses:
        return None

    first_tags = set(senses[0].get("tags", []))
    entry = {
        "id": f"lx-{slug(lemma)}-{POS[cgram][0]}",
        "type": "word",
        "level": level_for(rank),
        "term": pronominal(lemma, kaikki) if cgram == "VER" else lemma,
        "en": glosses,
        "pos": POS[cgram][1],
        "rank": rank,
    }
    if cgram == "NOM":
        if gender:
            entry["gender"] = gender
        if note:
            entry["notes"] = note
        if lemma in PLURAL_NOTES:
            entry["notes"] = f"{entry['notes']} {PLURAL_NOTES[lemma]}" if entry.get("notes") else PLURAL_NOTES[lemma]
    register = register_for(first_tags)
    if register:
        entry["register"] = register
    regions = {region_for(set(s.get("tags", []))) for s in senses[:3]}
    if regions == {"qc"}:
        entry["region"] = "qc"

    # Examples for the meanings on the card come first.
    shown = [s for s in senses if clean_gloss(s["glosses"][-1].strip()) in glosses]
    examples = examples_for(shown + [s for s in senses if s not in shown]) if lemma not in NO_EXAMPLES else []
    if examples:
        entry["examples"] = examples

    syn = alternatives([x for s in senses for x in s.get("synonyms", [])] + [x for d in kaikki for x in d.get("synonyms", [])], lemma, 4)
    ant = alternatives([x for s in senses for x in s.get("antonyms", [])] + [x for d in kaikki for x in d.get("antonyms", [])], lemma, 3)
    if syn and lemma not in NO_SYNONYMS:
        entry["synonyms"] = syn
    if ant:
        entry["antonyms"] = ant
    entry["tags"] = ["fréquence"]
    return entry


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("lexique")
    parser.add_argument("kaikki")
    parser.add_argument("--limit", type=int, default=8000)
    parser.add_argument("--version", type=int, default=1)
    args = parser.parse_args()

    ranked, genders = read_lexique(args.lexique)
    core = json.loads((DECK_DIR / "core.json").read_text(encoding="utf-8"))
    core_terms = {e["term"] for e in core["entries"]}

    candidates = [(l, c) for l, c in ranked if l not in core_terms][: args.limit * 2]
    wanted = {(l, POS[c][0]) for l, c in candidates}
    kaikki, spelled = read_kaikki(args.kaikki, wanted)
    for plain, proper in spelled.items():
        genders[proper] = genders.get(plain, set())
    candidates = [(spelled.get(l, l), c) for l, c in candidates]

    entries, ids = [], set()
    meanings = grammar_meanings()
    for lemma, cgram in candidates:
        found = kaikki.get((lemma, POS[cgram][0]))
        if not found:
            continue
        entry = build_entry(lemma, cgram, len(entries) + 1, found, genders)
        if not entry or entry["id"] in ids:
            continue
        ids.add(entry["id"])
        grammar_note(entry, meanings)
        entries.append(entry)
        if len(entries) == args.limit:
            break

    deck = {
        "id": "frequency",
        "version": args.version,
        "name": "Most frequent words",
        "license": "CC BY-SA 4.0. Frequencies and genders from Lexique 4.15 (New, Pallier et al.); "
        "glosses, examples and synonyms from English Wiktionary via Kaikki.org (wiktextract, Tatu Ylonen).",
        "entries": entries,
    }
    out = DECK_DIR / "frequency.json"
    out.write_text(json.dumps(deck, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
    print(f"{len(entries)} entries -> {out} ({out.stat().st_size // 1024} KiB)", file=sys.stderr)


if __name__ == "__main__":
    main()
