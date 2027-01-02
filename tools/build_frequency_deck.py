#!/usr/bin/env python3
# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
#
# Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
# the GPL allows.

"""Build app/src/main/assets/deck/frequency.json from Lexique and Wiktionary.

Inputs (not stored in the repository):
  Lexique 4.15     http://www.lexique.org/  (CC BY-SA 4.0)  -> Lexique4.15.txt
  Kaikki.org French extract of English Wiktionary (CC BY-SA 4.0 / GFDL)
                   https://kaikki.org/dictionary/French/   -> kaikki.org-dictionary-French.jsonl

Usage:
  python3 tools/build_frequency_deck.py Lexique4.15.txt kaikki.org-dictionary-French.jsonl [--limit 20000]

To add words past the shipped ones without touching them (their ids, levels and fixes stay as
they are, since learners' progress points at them):

  python3 tools/build_frequency_deck.py Lexique4.15.txt kaikki.org-dictionary-French.jsonl --extend --limit 20000 --version N
"""
import argparse
import csv
import json
import re
import sys
import unicodedata
from collections import defaultdict
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import fit_examples  # noqa: E402

ROOT = Path(__file__).resolve().parent.parent
DECK_DIR = ROOT / "app/src/main/assets/deck"
# apply_frequency_fixes.py writes this line too, so a change to it needs no downloads.
LICENSE = (
    "CC BY-SA 4.0. Adapted from Lexique 4.15 (New, Pallier et al.; frequencies and genders) and from English and "
    "French Wiktionary via Kaikki.org (wiktextract, Tatu Ylonen; glosses, examples, synonyms, and opposites), "
    "with corrections and additions by OuiLearn, among them many examples. See docs/LICENSING.md."
)

POS = {"NOM": ("noun", "nom"), "VER": ("verb", "verbe"), "ADJ": ("adj", "adjectif"), "ADV": ("adv", "adverbe")}
# Ranks up to 8,000 were the whole deck until rc.12; the words added past it are C1 up to 12,000
# and C2 after that, the rare and literary words a learner meets in books (*scintillant*).
LEVELS = [(800, "A1"), (2000, "A2"), (3500, "B1"), (5500, "B2"), (12000, "C1")]
OFFENSIVE = {"offensive", "derogatory", "pejorative", "slur", "ethnic", "vulgar"}
SKIP_TAGS = {"form-of", "alt-of", "obsolete", "archaic", "rare", "abbreviation", "misspelling", "nonstandard", "historical"}
# Homographs where Wiktionary's entry order puts the rarer gender first.
MAIN_GENDER = {"mort": "f", "crêpe": "f", "bouffe": "f", "plastique": "m", "cartouche": "f", "tire": "f",
               "juge": "mf", "suspense": "m", "coke": "f"}
# A man or a woman: « un pilote », « une pilote ». Lexique and Wiktionary's headword give the masculine only.
EITHER_GENDER = {"pilote", "notaire", "bureaucrate", "toxicomane", "réserviste", "protagoniste", "oncologue",
                 "gréviste", "syndicaliste", "bagagiste", "métallurgiste", "impérialiste",
                 "fidèle", "juste", "incendiaire", "retardataire", "prolétaire", "mandataire", "commanditaire",
                 "sous-secrétaire", "naze", "addict", "senior", "disciple", "alchimiste",
                 # Older dictionaries give these as masculine; a woman is « une gendarme », « une coach ».
                 "gendarme", "stratège", "coach", "manager", "leader", "vigile", "mercenaire", "oligarque",
                 "mécano", "mono",
                 # The person; the thing is masculine, and its meaning says « (le) ».
                 "guide", "mime", "médium",
                 # Usito and Wiktionnaire give both: « un jockey », « une jockey ».
                 "jockey", "coroner", "toubib", "proprio", "major", "souillon", "soprano",
                 "designer", "souffre-douleur", "précurseur", "véto", "trader", "pickpocket",
                 "dignitaire", "monarque",
                 # Usito: usually feminine in Québec, masculine in France.
                 "doudou",
                 # « un cop », « une cop » (a friend).
                 "cop",
                 # The person deceives, whoever it is: « un fourbe », « une fourbe ».
                 "fourbe",
                 # Said of a person of either sex: « un rabat-joie », « une rabat-joie ».
                 "rabat-joie", "casse-cou", "grippe-sou",
                 # Wiktionnaire gives both: « un sitcom », « une sitcom ».
                 "sitcom", "météorite", "baston",
                 # Usito gives both: « la semaine de relâche », « le relâche ».
                 "relâche",
                 # Two words of about the same weight on one card: « le physique » and « la physique ».
                 "physique",
                 # « La poêle » is the pan, « le poêle » the stove.
                 "poêle",
                 # « Un beigne » is a doughnut in Québec, « une beigne » a slap in France.
                 "beigne",
                 # Usito gives one form for a man or a woman.
                 "saltimbanque", "dirlo", "barjot",
                 "drag",
                 # Usito and the TLFi or Wiktionnaire give both.
                 "skipper", "chaman", "trampoline"}
# The rank of a word that Lexique counts under another one, so that its own count says it is rare: « quand » is a
# conjunction there, « princesse » a form of « prince », « ravi » a form of « ravir », and « t-shirt » a word of its
# own beside « tee-shirt ». Each is the rank of the cards whose word is as frequent as all its forms together.
RANKS = {
    ("quand", "adverbe"): 23, ("ravi", "adjectif"): 614,
    ("princesse", "nom"): 1175, ("belle", "nom"): 1618, ("serveuse", "nom"): 2866, ("veuve", "nom"): 3138,
    ("portière", "nom"): 6051, ("rousse", "nom"): 6943, ("tondeuse", "nom"): 8477,
    ("tee-shirt", "nom"): 2036, ("bœuf", "nom"): 2890, ("cacahouète", "nom"): 3419, ("petit-enfant", "nom"): 4915,
    ("shampooing", "nom"): 5589, ("milkshake", "nom"): 6370,
}
# Wiktionary lists both genders, but one is standard today.
USUAL_GENDER = {"amour": "m", "clope": "f", "évêque": "m", "hymne": "m",
                # The gender Wiktionary or Lexique gives here is not the one the dictionaries give.
                "arc-en-ciel": "m", "nord-est": "m", "acétylène": "m", "félon": "m", "patch": "m", "croco": "m",
                "postiche": "m", "mycose": "f", "insatisfaction": "f", "mégatonne": "f", "mob": "f", "asse": "f",
                "samba": "f", "superbe": "f", "réa": "f", "quadrille": "m",
                "rocket": "f",
                # Plural only, so « les » or « des » and never « un » or « une ».
                "fiançailles": "fpl", "ténèbres": "fpl", "mœurs": "fpl", "entrailles": "fpl", "obsèques": "fpl",
                "prémices": "fpl", "vêpres": "fpl", "annales": "fpl", "arrhes": "fpl",
                "dépens": "mpl", "badlands": "mpl", "pourparlers": "mpl", "beaux-parents": "mpl", "confins": "mpl", "gravats": "mpl",
                # One gender in use, though Lexique or Wiktionary gives both or the other.
                "graphique": "m", "pseudonyme": "m", "brownie": "m", "récup": "f", "caniche": "m",
                "doberman": "m", "hybride": "m", "quinoa": "m", "synopsis": "m", "miso": "m", "typhoïde": "f",
                "party": "m", "sévices": "mpl", "das": "m", "abdos": "mpl", "affres": "fpl",
                "disco": "m",
                # The person is « un » or « une extra », and the meaning says so.
                "extra": "m",
                "pickles": "mpl",
                "silicone": "f"}
# Wiktionary labels its first sense, and the card shows other meanings (tools/frequency_fixes.tsv) or
# the label is wrong for them: « chef » is literary as "head" of a body, not as "boss".
NO_REGISTER = {("chef", "nom"), ("moquer", "verbe"), ("méchant", "adjectif"), ("cependant", "adverbe"),
               ("couche", "nom"), ("industrie", "nom"), ("autrefois", "adverbe"), ("depuis", "adverbe"),
               ("pire", "adjectif"), ("vélo", "nom"), ("maman", "nom"), ("bio", "adjectif"), ("email", "nom"),
               ("raté", "adjectif"), ("appât", "nom"), ("flot", "nom"), ("lointain", "adjectif"), ("non", "nom"),
               ("ivre", "adjectif"), ("défoncé", "adjectif"), ("rétro", "adjectif"), ("walkman", "nom"),
               # One meaning is informal, and says so.
               ("éclaté", "adjectif"), ("gonflé", "adjectif"),
               # Neutral today, or labelled for a sense the card does not show first.
               ("tournure", "nom"), ("relaxe", "nom"), ("puéril", "adjectif"), ("incessamment", "adverbe"),
               ("pâtir", "verbe"), ("abject", "adjectif"), ("reddition", "nom"), ("faner", "verbe"),
               ("raffoler", "verbe"), ("converser", "verbe"), ("lustre", "nom"), ("nacelle", "nom"),
               ("rougeur", "nom"), ("fortuné", "adjectif"), ("abreuver", "verbe"), ("fronde", "nom"),
               ("poilu", "adjectif"), ("impair", "nom"), ("trempe", "nom"), ("fourbe", "nom"), ("démordre", "verbe"),
               ("sombrer", "verbe"), ("pernicieux", "adjectif"), ("habitacle", "nom"), ("dandiner", "verbe"),
               ("glisse", "nom"), ("rechigner", "verbe"), ("bouché", "adjectif"), ("volley", "nom"), ("milord", "nom"),
               ("nuée", "nom"), ("nonne", "nom"), ("mère-grand", "nom"), ("mobylette", "nom"),
               ("craquant", "adjectif"), ("loque", "nom"),
               # One meaning is informal, and says so.
               ("refait", "adjectif"),
               # Usito or the TLFi gives the word itself no label; « caca d'oie » is a plain colour name.
               ("gibet", "nom"), ("caca", "adjectif"),
               ("parfaire", "verbe"),
               # « Voire » is literary only in its old senses, and Usito gives « tracasser » no label.
               ("voire", "adverbe"), ("tracasser", "verbe"),
               # Each of its two meanings has its own region, and only the slap is informal.
               ("beigne", "nom"),
               # Neutral as "to sober up", like « dessoûler ».
               ("dessaouler", "verbe"),
               # One meaning is informal, and says so.
               ("polar", "nom"),
               # Only its sexual meaning is informal, and explicit_meanings.tsv says so.
               ("monté", "adjectif"),
               ("dépanner", "verbe"), ("incollable", "adjectif"), ("courante", "nom"), ("fourrer", "verbe"),
               ("sape", "nom"), ("piger", "verbe"), ("sou", "nom"), ("toutou", "nom"), ("kawa", "nom"),
               ("filou", "nom"),
               # One meaning is informal or literary, and says so.
               ("raffut", "nom"), ("gonflant", "adjectif"), ("buller", "verbe"), ("retaper", "verbe"),
               ("dépourvoir", "verbe")}
# Wiktionary has no label, or a stronger one than the word carries today.
REGISTER_FIXES = {("truc", "nom"): "familier", ("goal", "nom"): "familier", ("pécore", "nom"): "familier",
                  ("allant", "adjectif"): "littéraire", ("logis", "nom"): "littéraire", ("présente", "nom"): "soutenu",
                  ("dépuceler", "verbe"): "familier", ("grognasse", "nom"): "vulgaire",
                  ("crevure", "nom"): "populaire", ("engrosser", "verbe"): "populaire",
                  ("tapin", "nom"): "populaire",
                  ("mailer", "verbe"): "familier",
                  ("époustouflant", "adjectif"): "familier", ("saloperie", "nom"): "familier",
                  ("bouquin", "nom"): "familier", ("gratis", "adverbe"): "familier",
                  ("pipi", "nom"): "familier", ("mamie", "nom"): "familier", ("papi", "nom"): "familier",
                  ("tonton", "nom"): "familier", ("cool", "adjectif"): "familier",
                  ("meuf", "nom"): "familier", ("clope", "nom"): "familier", ("pareil", "adverbe"): "familier",
                  # Familiar in the dictionaries; Wiktionary has no label, or calls it slang.
                  ("foutaise", "nom"): "familier", ("videur", "nom"): "familier", ("bambin", "nom"): "familier",
                  ("rabâcher", "verbe"): "familier", ("jérémiade", "nom"): "familier",
                  ("ragot", "nom"): "familier", ("manger", "nom"): "familier", ("pseudo", "nom"): "familier",
                  ("fuguer", "verbe"): "familier", ("démo", "nom"): "familier", ("décamper", "verbe"): "familier",
                  ("fêtard", "nom"): "familier", ("farfelu", "adjectif"): "familier", ("malfrat", "nom"): "familier",
                  ("moussaillon", "nom"): "familier", ("souillon", "nom"): "familier",
                  ("cocu", "nom"): "familier", ("magnéto", "nom"): "familier", ("para", "nom"): "familier",
                  ("baise", "nom"): "vulgaire", ("baiseur", "nom"): "vulgaire", ("pétasse", "nom"): "vulgaire",
                  ("caca", "nom"): "familier", ("frérot", "nom"): "familier", ("mauviette", "nom"): "familier",
                  ("tabasser", "verbe"): "familier", ("râler", "verbe"): "familier", ("épater", "verbe"): "familier",
                  ("caser", "verbe"): "familier", ("tripoter", "verbe"): "familier",
                  ("béguin", "nom"): "familier", ("niaiseux", "adjectif"): "familier",
                  ("costaud", "adjectif"): "familier", ("salaud", "adjectif"): "familier",
                  ("rogne", "nom"): "familier", ("cuistot", "nom"): "familier", ("dingo", "adjectif"): "familier",
                  ("balade", "nom"): "familier", ("balader", "verbe"): "familier",
                  ("ripou", "adjectif"): "familier", ("beauf", "nom"): "familier", ("bicoque", "nom"): "familier",
                  ("enquiquiner", "verbe"): "familier", ("keum", "nom"): "familier", ("télé", "nom"): "familier",
                  ("prof", "nom"): "familier", ("copain", "nom"): "familier", ("super", "adjectif"): "familier",
                  ("gars", "nom"): "familier", ("fiston", "nom"): "familier", ("louper", "verbe"): "familier",
                  ("machin", "nom"): "familier", ("cramer", "verbe"): "familier", ("camer", "verbe"): "familier",
                  ("magner", "verbe"): "familier", ("vomi", "nom"): "familier", ("relax", "adjectif"): "familier",
                  ("deal", "nom"): "familier", ("gamin", "nom"): "familier", ("gamin", "adjectif"): "familier",
                  ("embêter", "verbe"): "familier", ("pub", "nom"): "familier", ("business", "nom"): "familier",
                  ("blaguer", "verbe"): "familier", ("épatant", "adjectif"): "familier",
                  ("ringard", "adjectif"): "familier", ("baratin", "nom"): "familier", ("bide", "nom"): "familier",
                  ("stone", "adjectif"): "familier", ("sœurette", "nom"): "familier", ("siroter", "verbe"): "familier",
                  ("reluquer", "verbe"): "familier", ("hand", "nom"): "familier", ("trique", "nom"): "familier",
                  ("fourguer", "verbe"): "familier", ("goinfrer", "verbe"): "familier",
                  ("balèze", "adjectif"): "familier", ("empiffrer", "verbe"): "familier", ("apéro", "nom"): "familier",
                  ("renversant", "adjectif"): "familier", ("lâcheur", "nom"): "familier",
                  ("mouise", "nom"): "familier", ("grassouillet", "adjectif"): "familier",
                  ("assommant", "adjectif"): "familier", ("largué", "adjectif"): "familier",
                  ("binoclard", "adjectif"): "familier", ("requinquer", "verbe"): "familier",
                  ("farfouiller", "verbe"): "familier", ("mitard", "nom"): "familier",
                  ("cachotterie", "nom"): "familier", ("foufoune", "nom"): "familier",
                  ("rouspéter", "verbe"): "familier", ("regardant", "adjectif"): "familier",
                  ("zig", "nom"): "familier", ("instit", "nom"): "familier", ("lèche-bottes", "nom"): "familier",
                  ("débrouillard", "adjectif"): "familier", ("bazarder", "verbe"): "familier",
                  ("nympho", "nom"): "familier", ("mocheté", "nom"): "familier", ("rancart", "nom"): "familier",
                  ("turlupiner", "verbe"): "familier", ("râleur", "nom"): "familier", ("blagueur", "nom"): "familier",
                  ("feignant", "nom"): "familier", ("bedaine", "nom"): "familier",
                  ("baragouiner", "verbe"): "familier", ("pleurnicherie", "nom"): "familier",
                  ("chiqué", "nom"): "familier", ("relooker", "verbe"): "familier", ("asticoter", "verbe"): "familier",
                  ("luné", "adjectif"): "familier", ("désaper", "verbe"): "familier",
                  ("chaparder", "verbe"): "familier", ("papotage", "nom"): "familier", ("racontar", "nom"): "familier",
                  ("bébête", "adjectif"): "familier", ("ronchonner", "verbe"): "familier",
                  ("esbroufe", "nom"): "familier", ("dermato", "nom"): "familier", ("crâneur", "nom"): "familier",
                  ("blablater", "verbe"): "familier", ("turbin", "nom"): "familier", ("bath", "adjectif"): "familier",
                  ("petiot", "adjectif"): "familier", ("sainte-nitouche", "nom"): "familier",
                  ("fichtrement", "adverbe"): "familier", ("parlote", "nom"): "familier",
                  ("antisèche", "nom"): "familier", ("tintouin", "nom"): "familier", ("fourbi", "nom"): "familier",
                  ("bosseur", "nom"): "familier", ("bosseur", "adjectif"): "familier",
                  ("cafarder", "verbe"): "familier", ("nécro", "nom"): "familier",
                  ("couillonner", "verbe"): "familier", ("troquet", "nom"): "familier",
                  ("cachottier", "adjectif"): "familier", ("mollasson", "adjectif"): "familier",
                  ("binz", "nom"): "familier", ("calva", "nom"): "familier", ("peinturlurer", "verbe"): "familier",
                  ("dadais", "nom"): "familier", ("couci-couça", "adverbe"): "familier", ("sana", "nom"): "familier",
                  ("tripotage", "nom"): "familier", ("déveine", "nom"): "familier",
                  ("tristounet", "adjectif"): "familier", ("fifty-fifty", "adverbe"): "familier",
                  ("zozoter", "verbe"): "familier", ("pauvret", "nom"): "familier", ("sniffer", "verbe"): "familier",
                  ("bizut", "nom"): "familier", ("minet", "nom"): "familier", ("camelote", "nom"): "familier",
                  ("rigolade", "nom"): "familier", ("gogo", "nom"): "familier", ("batifoler", "verbe"): "familier",
                  ("moucharder", "verbe"): "familier", ("ampli", "nom"): "familier",
                  ("dégouliner", "verbe"): "familier", ("femmelette", "nom"): "familier",
                  ("paf", "adjectif"): "familier", ("rafistoler", "verbe"): "familier", ("prépa", "nom"): "familier",
                  ("rager", "verbe"): "familier", ("sonné", "adjectif"): "familier", ("causette", "nom"): "familier",
                  ("bavasser", "verbe"): "familier", ("mâchouiller", "verbe"): "familier",
                  ("culotté", "adjectif"): "familier", ("boui-boui", "nom"): "familier",
                  ("goinfre", "nom"): "familier", ("cafouiller", "verbe"): "familier",
                  ("rondelet", "adjectif"): "familier", ("grippe-sou", "nom"): "familier",
                  ("roublard", "nom"): "familier", ("lino", "nom"): "familier", ("papouille", "nom"): "familier",
                  ("lèche-vitrine", "nom"): "familier", ("maigrelet", "adjectif"): "familier",
                  ("ramdam", "nom"): "familier", ("micmac", "nom"): "familier", ("noceur", "nom"): "familier",
                  ("haute", "nom"): "familier",
                  ("puceau", "adjectif"): "familier", ("der", "nom"): "familier", ("gourer", "verbe"): "familier",
                  ("joke", "nom"): "familier", ("fauché", "adjectif"): "familier", ("nickel", "adjectif"): "familier",
                  ("check", "nom"): "familier", ("bouille", "nom"): "familier", ("taffe", "nom"): "familier",
                  ("déglinguer", "verbe"): "familier", ("came", "nom"): "familier", ("boum", "nom"): "familier",
                  ("bonniche", "nom"): "familier",
                  # C1 and C2 words whose meaning says informal or literary, and that the dictionaries label.
                  ("baby", "nom"): "familier", ("torcher", "verbe"): "familier", ("topo", "nom"): "familier",
                  ("cartonner", "verbe"): "familier", ("bobo", "nom"): "familier", ("dégommer", "verbe"): "familier",
                  ("hic", "nom"): "familier", ("potin", "nom"): "familier", ("magouille", "nom"): "familier",
                  ("speech", "nom"): "familier", ("magot", "nom"): "familier", ("barge", "adjectif"): "familier",
                  ("débiner", "verbe"): "familier", ("fouineur", "nom"): "familier",
                  ("cogiter", "verbe"): "familier", ("bibine", "nom"): "familier", ("exclu", "nom"): "familier",
                  ("bull", "nom"): "familier", ("cuite", "nom"): "familier", ("sono", "nom"): "familier",
                  ("british", "adjectif"): "familier", ("galipette", "nom"): "familier",
                  ("jugeote", "nom"): "familier", ("self", "nom"): "familier", ("tacot", "nom"): "familier",
                  ("carburer", "verbe"): "familier", ("coltiner", "verbe"): "familier",
                  ("casquer", "verbe"): "familier", ("esquinter", "verbe"): "familier", ("jeunot", "nom"): "familier",
                  ("patraque", "adjectif"): "familier", ("bringue", "nom"): "familier",
                  ("flambeur", "nom"): "familier", ("frisquet", "adjectif"): "familier", ("kiki", "nom"): "familier",
                  ("frime", "nom"): "familier", ("clash", "nom"): "familier", ("empoté", "nom"): "familier",
                  ("saquer", "verbe"): "familier", ("carter", "verbe"): "familier", ("camé", "adjectif"): "familier",
                  ("crado", "adjectif"): "familier", ("mémère", "nom"): "familier", ("barjot", "nom"): "familier",
                  ("coquard", "nom"): "familier", ("pelotage", "nom"): "familier", ("loubard", "nom"): "familier",
                  ("vadrouiller", "verbe"): "familier", ("décarcasser", "verbe"): "familier",
                  ("shop", "nom"): "familier", ("bourlinguer", "verbe"): "familier",
                  ("bouquiner", "verbe"): "familier", ("zozo", "nom"): "familier",
                  ("bizarroïde", "adjectif"): "familier", ("nouba", "nom"): "familier",
                  ("fignoler", "verbe"): "familier", ("édito", "nom"): "familier", ("raseur", "nom"): "familier",
                  ("gringue", "nom"): "familier", ("tchatcher", "verbe"): "familier", ("lécheur", "nom"): "familier",
                  ("dézinguer", "verbe"): "familier", ("casse-pipe", "nom"): "familier",
                  ("synthé", "nom"): "familier", ("renoi", "nom"): "familier", ("planant", "adjectif"): "familier",
                  ("crapahuter", "verbe"): "familier", ("bêcheur", "nom"): "familier",
                  ("flingueur", "nom"): "familier", ("banquer", "verbe"): "familier",
                  ("magouilleur", "nom"): "familier", ("fagoté", "adjectif"): "familier",
                  ("grouillot", "nom"): "familier", ("compo", "nom"): "familier", ("caillasse", "nom"): "familier",
                  ("tartarin", "nom"): "familier", ("bédé", "nom"): "familier", ("loustic", "nom"): "familier",
                  ("mordicus", "adverbe"): "familier", ("discutailler", "verbe"): "familier",
                  ("tampax", "nom"): "familier", ("zizi", "nom"): "familier", ("blablabla", "nom"): "familier",
                  ("rosser", "verbe"): "familier", ("pimbêche", "nom"): "familier", ("trucmuche", "nom"): "familier",
                  ("touiller", "verbe"): "familier", ("truander", "verbe"): "familier",
                  ("resquiller", "verbe"): "familier", ("vacherie", "nom"): "familier",
                  ("potasser", "verbe"): "familier", ("pépère", "nom"): "familier", ("pipelet", "nom"): "familier",
                  ("abdos", "nom"): "familier",
                  # Familiar in Usito, Le Robert, or Larousse; Wiktionary calls them slang or has no label.
                  ("mec", "nom"): "familier", ("nana", "nom"): "familier", ("fric", "nom"): "familier",
                  ("cinglé", "nom"): "familier", ("charlot", "nom"): "familier", ("cinoche", "nom"): "familier",
                  ("gonzesse", "nom"): "familier", ("nénette", "nom"): "familier", ("pogne", "nom"): "familier",
                  ("lèche", "nom"): "familier", ("pif", "nom"): "familier", ("tambouille", "nom"): "familier",
                  ("bouffeur", "nom"): "familier", ("culot", "nom"): "familier", ("boss", "nom"): "familier",
                  ("expo", "nom"): "familier", ("couillon", "nom"): "populaire",
                  ("pépé", "nom"): "familier", ("tronche", "nom"): "familier", ("santiag", "nom"): "familier",
                  ("dingue", "adjectif"): "familier", ("bidon", "adjectif"): "familier",
                  ("accro", "adjectif"): "familier", ("homo", "adjectif"): "familier",
                  ("ronchon", "adjectif"): "familier", ("vachement", "adverbe"): "familier",
                  ("foutrement", "adverbe"): "familier",
                  ("flipper", "verbe"): "familier", ("glander", "verbe"): "familier",
                  ("pioncer", "verbe"): "familier", ("abouler", "verbe"): "familier",
                  ("blairer", "verbe"): "familier", ("zigouiller", "verbe"): "familier",
                  ("lambiner", "verbe"): "familier", ("briquer", "verbe"): "familier", ("biter", "verbe"): "populaire",
                  ("recru", "adjectif"): "littéraire", ("muser", "verbe"): "littéraire",
                  ("geôle", "nom"): "littéraire", ("preux", "adjectif"): "littéraire",
                  ("courroucer", "verbe"): "littéraire", ("laurer", "verbe"): "littéraire",
                  ("fleurer", "verbe"): "littéraire",
                  ("lacs", "nom"): "littéraire", ("amène", "adjectif"): "littéraire",
                  ("loufoque", "adjectif"): "familier", ("époustoufler", "verbe"): "familier",
                  ("chouchouter", "verbe"): "familier", ("rabibocher", "verbe"): "familier",
                  ("baratineur", "nom"): "familier", ("chipoter", "verbe"): "familier",
                  ("minette", "nom"): "familier", ("copiner", "verbe"): "familier",
                  ("bichonner", "verbe"): "familier", ("chenapan", "nom"): "familier",
                  ("fifille", "nom"): "familier", ("lascar", "nom"): "familier",
                  ("rembarrer", "verbe"): "familier",
                  ("pendouiller", "verbe"): "familier", ("bougeotte", "nom"): "familier",
                  ("faiblard", "adjectif"): "familier", ("éméché", "adjectif"): "familier",
                  ("casse-cou", "nom"): "familier", ("demi-portion", "nom"): "familier",
                  ("trépasser", "verbe"): "littéraire",
                  ("bidonner", "verbe"): "familier",
                  ("pékin", "nom"): "familier", ("bastringue", "nom"): "familier",
                  ("arnaqueur", "nom"): "familier", ("bâcler", "verbe"): "familier",
                  ("geek", "nom"): "familier", ("latino", "nom"): "familier", ("jacques", "nom"): "familier",
                  ("recaler", "verbe"): "familier", ("tatie", "nom"): "familier",
                  ("charcuter", "verbe"): "familier",
                  ("barda", "nom"): "familier", ("tournis", "nom"): "familier",
                  ("diablement", "adverbe"): "familier", ("bagarreur", "nom"): "familier",
                  ("bagarreur", "adjectif"): "familier", ("fauter", "verbe"): "familier",
                  ("chamaillerie", "nom"): "familier", ("bastonner", "verbe"): "familier",
                  ("baluchon", "nom"): "familier",
                  ("barbichette", "nom"): "familier", ("bedon", "nom"): "familier",
                  ("galopin", "nom"): "familier", ("jouissif", "adjectif"): "familier",
                  ("pouponner", "verbe"): "familier", ("déstresser", "verbe"): "familier",
                  ("resquilleur", "nom"): "familier", ("geignard", "adjectif"): "familier",
                  ("docu", "nom"): "familier", ("marrer", "verbe"): "familier",
                  ("crétin", "nom"): "familier", ("bagarrer", "verbe"): "familier",
                  ("coke", "nom"): "familier", ("black", "nom"): "familier", ("condo", "nom"): "familier",
                  ("bla-bla", "nom"): "familier", ("gratos", "adverbe"): "familier",
                  ("relaxe", "adjectif"): "familier", ("gigoter", "verbe"): "familier",
                  ("bougon", "adjectif"): "familier", ("daron", "nom"): "familier",
                  ("pétage", "nom"): "familier", ("braillard", "adjectif"): "familier",
                  ("labeur", "nom"): "littéraire", ("homicide", "adjectif"): "littéraire",
                  ("châtier", "verbe"): "littéraire", ("souiller", "verbe"): "littéraire",
                  ("fat", "adjectif"): "littéraire", ("opprobre", "nom"): "littéraire",
                  ("turpitude", "nom"): "littéraire", ("suaire", "nom"): "littéraire",
                  ("bouter", "verbe"): "littéraire", ("couard", "nom"): "littéraire",
                  ("déité", "nom"): "littéraire", ("feu", "adjectif"): "soutenu",
                  ("magnifier", "verbe"): "soutenu",
                  # As on the cards that name them (« syphilis », « nourrice », « détester »).
                  ("vérole", "nom"): "familier", ("nounou", "nom"): "familier", ("dealeur", "nom"): "populaire",
                  ("frigidaire", "nom"): "familier", ("abhorrer", "verbe"): "littéraire",
                  # Usito, Wiktionary, or the TLFi marks them so.
                  ("tiquer", "verbe"): "familier", ("bafouiller", "verbe"): "familier", ("infortune", "nom"): "littéraire",
                  ("infortuné", "adjectif"): "littéraire", ("firmament", "nom"): "littéraire",
                  # Everyday speech in Québec, like « char » and « truckeur »; camion is the neutral word.
                  ("truck", "nom"): "familier",
                  # Every meaning says so: Usito, the TLFi, or Larousse.
                  ("partant", "adjectif"): "familier", ("crasher", "verbe"): "familier",
                  ("dinguer", "verbe"): "familier", ("superbe", "nom"): "littéraire"}
# Said in France too.
NO_REGION = {("gratte", "nom"), ("gérant", "nom"), ("caribou", "nom"), ("emplette", "nom"), ("ravoir", "verbe"),
             # Said in France: « le running », « un drugstore ».
             ("drugstore", "nom"), ("running", "nom"),
             # The doughnut is said in Québec and the slap in France.
             ("beigne", "nom"),
             # Only the auntie is France's, and that meaning says so.
             ("tata", "nom")}
# Said in France, not in Québec: Usito or the OQLF marks them as French and European usage (F/E), in
# every meaning the card shows, and no Québec source uses them so. Neither marks « mail » and « meuf »,
# which rest on other descriptions of Québec French. Wiktionary's labels give no region, so without
# this they would be listed for both. A word with the mark on only some of its meanings stays out
# (« basket », « moufle »), and so does one Québec's own media use (« parking », « pull », « shopping »).
FRANCE_ONLY = {("pécore", "nom"), ("grognasse", "nom"), ("mec", "nom"), ("pote", "nom"), ("frangin", "nom"), ("clope", "nom"),
               ("toubib", "nom"), ("nana", "nom"), ("bosser", "verbe"), ("môme", "nom"), ("mouflet", "nom"),
               ("flingue", "nom"), ("enfoiré", "nom"), ("salopard", "nom"), ("nichon", "nom"),
               ("gonzesse", "nom"), ("kiné", "nom"), ("tonton", "nom"), ("branleur", "nom"), ("emmerde", "nom"), ("keum", "nom"),
               ("costard", "nom"), ("pépé", "nom"), ("tong", "nom"), ("bide", "nom"), ("jules", "nom"),
               ("gnôle", "nom"), ("lèche", "nom"), ("mixeur", "nom"), ("bibine", "nom"),
               ("mioche", "nom"), ("mouise", "nom"), ("tantine", "nom"), ("godasse", "nom"),
               ("piaf", "nom"), ("titi", "nom"), ("plumard", "nom"), ("fayot", "nom"), ("beauf", "nom"),
               ("pogne", "nom"), ("flemmard", "nom"), ("nem", "nom"), ("bosseur", "nom"),
               ("pépée", "nom"), ("monospace", "nom"), ("footing", "nom"), ("feignant", "nom"),
               ("coquard", "nom"), ("chiqué", "nom"), ("tif", "nom"),
               ("malabar", "nom"), ("nénette", "nom"), ("dérouillée", "nom"), ("fixette", "nom"),
               ("taulier", "nom"), ("charlot", "nom"), ("santiag", "nom"), ("placeur", "nom"),
               ("moutard", "nom"), ("rouste", "nom"), ("troquet", "nom"), ("bidasse", "nom"),
               ("caillasse", "nom"), ("gazole", "nom"), ("citronnade", "nom"), ("dancing", "nom"),
               ("nurse", "nom"), ("groom", "nom"), ("gosse", "nom"), ("planton", "nom"),
               ("mile", "nom"), ("yard", "nom"), ("came", "nom"),
               ("baraka", "nom"), ("loubard", "nom"), ("bonniche", "nom"), ("serpillière", "nom"),
               ("sèche-linge", "nom"), ("lave-linge", "nom"), ("croche-pied", "nom"),
               ("pressing", "nom"), ("pull-over", "nom"), ("camping-car", "nom"), ("roller", "nom"),
               ("rocking-chair", "nom"), ("sponsor", "nom"), ("flyer", "nom"), ("chewing-gum", "nom"),
               ("choper", "verbe"), ("cramer", "verbe"), ("camer", "verbe"), ("paumer", "verbe"),
               ("rencarder", "verbe"), ("cafter", "verbe"), ("biler", "verbe"), ("pioncer", "verbe"),
               ("popotin", "nom"), ("taulard", "nom"), ("cinoche", "nom"),
               ("tintouin", "nom"), ("tambouille", "nom"), ("roublard", "nom"), ("tripotée", "nom"),
               ("ramdam", "nom"), ("guibole", "nom"), ("calva", "nom"), ("mariole", "nom"),
               ("casse-pipe", "nom"), ("glander", "verbe"), ("crécher", "verbe"), ("zoner", "verbe"),
               ("touiller", "verbe"), ("truander", "verbe"), ("bouquiner", "verbe"), ("furax", "adjectif"),
               ("paumé", "adjectif"), ("tocard", "adjectif"), ("riquiqui", "adjectif"),
               ("baba", "adjectif"), ("zinzin", "adjectif"),
               ("tronche", "nom"), ("boum", "nom"), ("poisse", "nom"), ("flemme", "nom"),
               ("rencard", "nom"), ("louper", "verbe"),
               ("fringuer", "verbe"), ("briquer", "verbe"), ("cafarder", "verbe"), ("boumer", "verbe"),
               ("sponsoriser", "verbe"), ("réglo", "adjectif"), ("bosseur", "adjectif"),
               ("camé", "adjectif"), ("ronchon", "adjectif"), ("lourdingue", "adjectif"),
               ("fichtrement", "adverbe"), ("car", "nom"), ("nickel", "adjectif"), ("mail", "nom"),
               ("meuf", "nom"),
               ("abouler", "verbe"), ("audimat", "nom"), ("bizutage", "nom"), ("catcheur", "nom"),
               ("para", "nom"), ("supérette", "nom"), ("urgentiste", "nom"),
               ("vide-grenier", "nom"), ("garde-meuble", "nom"), ("autoradio", "nom"),
               ("cabillaud", "nom"), ("petiot", "adjectif"), ("parcmètre", "nom"),
               ("catch", "nom"), ("grill", "nom"), ("hand", "nom"), ("ringard", "adjectif"), ("canoë", "nom"),
               ("cutter", "nom"), ("tourte", "nom"), ("blanchisserie", "nom"), ("porridge", "nom"),
               ("réa", "nom"), ("sécu", "nom"), ("sensass", "adjectif"), ("shoot", "nom"),
               ("talkie-walkie", "nom"), ("courser", "verbe"), ("clap", "nom"), ("speaker", "nom"),
               ("cross", "nom"), ("coltiner", "verbe"), ("aérobic", "nom"), ("instit", "nom"), ("mixer", "nom"),
               ("acter", "verbe"), ("parpaing", "nom"), ("visionnage", "nom"), ("muser", "verbe"),
               ("nouba", "nom"), ("dînette", "nom"), ("pichenette", "nom"), ("intox", "nom"),
               ("maréchaussée", "nom"), ("scanneur", "nom"),
               ("crève", "nom"), ("yaourt", "nom"), ("soja", "nom"),
               ("proviseur", "nom"), ("mont-de-piété", "nom"), ("crumble", "nom"), ("cocard", "nom"),
               ("daron", "nom"), ("mailer", "verbe"),
               # Slang and verlan of France, like « bosser » and « meuf ».
               ("tchatcher", "verbe"), ("magner", "verbe"), ("keum", "nom"), ("ripou", "adjectif"), ("renoi", "nom")}
# Said in Québec only, though Wiktionary gives no region.
QUEBEC_ONLY = {("carter", "verbe"), ("caller", "verbe"),
               # Only the taffy is on the card.
               ("tire", "nom"),
               # Usito and the OQLF: « yogourt » in Québec, « yaourt » in France.
               ("yogourt", "nom"),
               # France says « kinésithérapie », a card of its own in core.json.
               ("physiothérapie", "nom")}
# Lexique writes every lemma in lower case. These cards show their capital; ids and fixes keep the
# lower-case lemma.
CAPITALISED = {"noël": "Noël", "das": "DAS"}
# Lexique writes these in the 1990 spelling only, while the deck keeps to the traditional one
# (« chaîne », « boîte »). Typed answers take both.
RESPELLED = {"traine": "traîne", "boitier": "boîtier"}
# Adjectives said of one feminine noun only: « bouche bée », « croix gammée », « partie intégrante »,
# « pierre philosophale ». Like « moelle épinière », the card has the feminine as its title.
FEMININE_ADJECTIVES = {"bé": "bée", "gammé": "gammée", "intégrant": "intégrante", "philosophal": "philosophale"}
SPELLINGS = CAPITALISED | RESPELLED | FEMININE_ADJECTIVES
# Nouns that name what their card teaches first in the plural: « les vacances », « des lunettes ». The card has
# the plural as its title. A singular in real use for something else has its own card in core.json, and
# differences.json links the two (« une vacance », a vacancy). A rarer meaning stays: « (un tourtereau) young turtle dove ».
# A noun whose singular is ordinary French in the same sense keeps it (« un déchet », « une instruction »).
FEMININE_PLURAL_TITLES = {
    "toilette": "toilettes", "vacance": "vacances", "lunette": "lunettes", "pâte": "pâtes",
    "félicitation": "félicitations", "fringue": "fringues", "ordure": "ordures", "coordonnée": "coordonnées",
    "noce": "noces", "condoléance": "condoléances", "menotte": "menottes", "tripe": "tripes",
    "chiotte": "chiottes", "crudité": "crudités", "coulisse": "coulisses", "munition": "munitions",
    "provision": "provisions", "retrouvaille": "retrouvailles", "claquette": "claquettes",
    "festivité": "festivités", "retombée": "retombées", "sornette": "sornettes", "baliverne": "balivernes",
    "catacombe": "catacombes", "chatouille": "chatouilles", "sucrerie": "sucreries", "jérémiade": "jérémiades",
    "oubliette": "oubliettes", "babine": "babines", "huée": "huées", "simagrée": "simagrées",
    "ouaille": "ouailles", "fadaise": "fadaises", "intempérie": "intempéries", "déjection": "déjections",
    "victuaille": "victuailles", "immondice": "immondices", "fripe": "fripes", "palabre": "palabres",
    "étrenne": "étrennes", "papouille": "papouilles", "cachotterie": "cachotteries", "singerie": "singeries",
    "sape": "sapes", "divagation": "divagations", "foufoune": "foufounes", "méninge": "méninges",
    "broussaille": "broussailles", "doléance": "doléances",
}
MASCULINE_PLURAL_TITLES = {
    "épinard": "épinards", "frais": "frais", "habit": "habits", "ciseau": "ciseaux", "environ": "environs",
    "parage": "parages", "pleur": "pleurs", "applaudissement": "applaudissements", "antécédent": "antécédents",
    "water": "waters", "préparatif": "préparatifs", "ravage": "ravages", "tourtereau": "tourtereaux",
    "abysse": "abysses", "chichi": "chichis", "limbe": "limbes", "potin": "potins", "ébat": "ébats",
    "abat": "abats", "pectoral": "pectoraux", "cotillon": "cotillons", "tif": "tifs", "déboire": "déboires",
    "atour": "atours", "arcane": "arcanes", "rudiment": "rudiments", "auspice": "auspices", "embrun": "embruns",
    "aboutissant": "aboutissants", "racontar": "racontars", "haillon": "haillons",
}
PLURAL_TITLES = FEMININE_PLURAL_TITLES | MASCULINE_PLURAL_TITLES
# Another form of the card's own word, right where its region says it.
VARIANTS = {
    "toilette": [{"term": "toilette", "region": "qc", "note": "« Où est la toilette ? », in the singular.", "gender": "f"}],
}
SINGULARS = {plural: lemma for lemma, plural in PLURAL_TITLES.items()}
# Wiktionary usage examples with a mistake in the French: the fixed sentence and its English, or None
# to leave the example out (book quotations that came in untagged, garbled or old dictionary text).
EXAMPLE_FIXES = {
    "Elle est parti de ce côté !": ("Elle est partie de ce côté !", "She went that way!"),
    "Le meurtre, la trahison, ces sont les crimes punissable par la loi d'une peine lourde.":
        ("Le meurtre, la trahison : ce sont des crimes que la loi punit d'une peine lourde.",
         "Murder, treason: these are crimes the law punishes with a heavy sentence."),
    "C'est lequel le plus pire ?": ("C'est lequel, le pire ?", "Which one is the worst?"),
    "Il les a tués! Il a tué tous!": ("Il les a tous tués !", "He killed them all!"),
    "Je vivais autrefois dans un duplex, puis je suis déménagé dans un immeuble.":
        ("Je vivais autrefois dans un duplex, puis j'ai déménagé dans un immeuble.",
         "I used to live in a duplex, then I moved into an apartment building."),
    "Tenez votre tête droit.": ("Tenez-vous droit.", "Sit up straight."),
    "Mon blouson a éte chopé par un voleur.": ("Mon blouson a été chopé par un voleur.", "My jacket was stolen by a thief."),
    "A cet instant précis, il a décidé de doubler la mise.":
        ("À cet instant précis, il a décidé de doubler la mise.", "At that precise instant, he decided to double the bet."),
    "Nous avons été doublé ce coup-ci.": ("Nous avons été doublés ce coup-ci.", "We've been double-crossed this time."),
    "Il mesure 1,81 mètres": ("Il mesure 1,81 mètre.", "He measures 1.81 metres."),
    "Sa bêtise nous a énormément retardé.": ("Sa bêtise nous a énormément retardés.", None),
    "Qu'est ce qui te tracasse tant ?": ("Qu'est-ce qui te tracasse tant ?", "What's bothering you so much?"),
    "Ca n'a strictement rien avoir avec toi. Tu t'occupes de tes fesses!":
        ("Ça n'a strictement rien à voir avec toi. Tu t'occupes de tes fesses !",
         "This has absolutely nothing to do with you. Go mind your own business!"),
    "Mais surtout n'va pas dépenser plus qu'il ne faut. N'achète pas un tas de rubans et de babioles qui ne servent à rien.":
        ("Mais surtout ne va pas dépenser plus qu'il ne faut. N'achète pas un tas de rubans et de babioles qui ne servent à rien.",
         "But whatever you do, don't spend more than you need to. Don't buy a pile of ribbons and useless trinkets."),
    "En français, le pluriel des mots finissant en al finissent en aux à part quelques exceptions comme carnaval et chacal.":
        ("En français, les mots en -al font leur pluriel en -aux, à part quelques exceptions comme carnaval et chacal.",
         "In French, words ending in -al form their plural in -aux, apart from a few exceptions like carnaval and chacal."),
    "Le Tibet, anciennement Thibet, est situ située au l'ouest du Chine.": None,
    "A la fontaine je m'abreuve, j'étanche ma soif.":
        ("À la fontaine je m'abreuve, j'étanche ma soif.", "From the fountain I drink, I quench my thirst."),
    "Les maisons de cette rue sont numérotés de 1 à 100":
        ("Les maisons de cette rue sont numérotées de 1 à 100.", "The houses in this street are numbered from 1 to 100."),
    "Plusieurs mots de la langue française tel que bijou sont issus du breton.":
        ("Plusieurs mots de la langue française, tels que bijou, sont issus du breton.",
         "Several French words, such as bijou, come from Breton."),
    "Vous avez eu les prémices de son coeur.": ("Vous avez eu les prémices de son cœur.", "You were the first to win over her heart."),
    "Ca m'a pris une plombe de venir jusqu'ici.": ("Ça m'a pris une plombe de venir jusqu'ici.", None),
    "quelle déception!": ("Quelle déception !", "What a disappointment!"),
    "Citronata, limonade. Item, saulse faite avec du jus de citron.": None,
    "Limonea, limonnade.": None,
    "― Allons voir le vieux singe ! soupira Maigret, qui n'avait jamais pu sentir le juge Coméliau.": None,
    "Tu causes le céfran, mec ?": None,
    "Tu causes le céfran, mec?": None,
    "Une puissante voiture de marque étrangère stoppa au bout de l’avenue Ruysdaël, tout près de l’entrée du parc Monceau.": None,
    # C1 and C2 examples with a wrong translation, a slip in the French or a wrong fact; None for a sentence
    # that is no use to a learner or not for children.
    "C’est une affaire qui ne lui a donné que des déboires.":
        ("C’est une affaire qui ne lui a donné que des déboires.", "That business brought him nothing but setbacks."),
    "spécialiste émérite en réseautique": ("spécialiste émérite en réseautique", "highly skilled network specialist"),
    "On le voit tantôt.": ("On le voit tantôt.", "We're seeing him in a little while."),
    "bouge d'un mur": ("bouge d'un mur", "bulge in a wall"),
    "bouge de tonneau": ("bouge de tonneau", "bulge of a barrel"),
    "J'ai hâte d'aller souper !": ("J'ai hâte d'aller souper !", "I can't wait to have dinner!"),
    "C'est un homme battu.": ("C'est un homme battu.", "He's a battered man."),
    "Le cœur possède la puissance première d’élaborer le sang.": None,
    "J'appréhende beaucoup les évènements à venir.":
        ("J'appréhende beaucoup les évènements à venir.", "I'm dreading the events to come."),
    "Ils s'effondrent quand après leur première rencontre une attirance mutuelle les pousse dans les bras l'un de l'autre.":
        None,
    "parler chiffons, causer chiffons": ("parler chiffons, causer chiffons", "to talk about clothes"),
    "Je te kiffe grave.": ("Je te kiffe grave.", "I'm really into you."),
    "Libéré des charges qu’il avait contractées.": None,
    "Plein d'admiration pour son adversaire, chacun lève sa propre visière : \"Elsseneur ! ...\", \"Réginald ! ...\"":
        None,
    "Les symptômes de la démence peuvent être classifiés réversibles ou irréversibles, aux dépens de l’étiologie de la maladie.":
        None,
    "Je ne peux être qu'indifférent à votre détresse, de même que vous étiez à la mienne.": None,
    "Je lui suis indifférent.": ("Je lui suis indifférent.", "He's indifferent to me."),
    "Il est en la protection et sauvegarde du roi.": None,
    "Dans tous les cas, on accorde à l'assuré une seule prestation par mutilation.": None,
    "Les phéromones émanent de glandes endocrines.":
        ("Les phéromones émanent de glandes exocrines.", "Pheromones emanate from exocrine glands."),
    "Le visionnement de pornographie peut influencer la vision d'une femme sur ses parties génitales.": None,
    "c'est un pan à part": ("tout un pan de mur", "a whole section of wall"),
    "entourer de barbelés": ("entourer de barbelés", "to surround with barbed wire"),
    "Le grillage n'est pas assez serré.": ("Le grillage n'est pas assez serré.", "The wire mesh isn't fine enough."),
    "Le grillage des saucisses est à point.": None,
    "Ce vin m'entête.": None,
    "Sous cette chapelle était le caveau de telle famille.":
        ("Sous cette chapelle était le caveau de telle famille.", "Under this chapel was the vault of a certain family."),
    "Les préparations de ciguë, d'opium, etc., sont des remèdes anodins.": None,
    "Sevrer son tout-petit, c'est grandir et devenir mère dans la réalité quotidienne.": None,
    "Je veux caresser ses cuisses velues.": ("des bras velus", "hairy arms"),
    "Faire des haltères": ("faire des haltères", "to lift weights"),
    "retrancher sur l'alcool": None,
    "je suis bredouille, rentrer bredouille": ("rentrer bredouille", "to come back empty-handed"),
    "Avant l’examen, elle était fébrile et ne pouvait pas se concentrer.":
        ("Avant l’examen, elle était fébrile et ne pouvait pas se concentrer.", "Before the exam, she was jittery and couldn't concentrate."),
    "retourner sur le gril d'école": None,
    "J’habite dans la cité, moi, mais mon ami-ci habite dans le hameau.":
        ("un hameau de quelques maisons", "a hamlet of a few houses"),
    "Veuillez agréer l'expression de mes sentiments respectueux.":
        ("Veuillez agréer l'expression de mes sentiments respectueux.", "Yours faithfully (literally: please accept the expression of my respectful feelings)."),
    "L'équipe adverse a repris l'ascendant du match.":
        ("L'équipe adverse a repris l'ascendant dans le match.", "The other team regained the upper hand in the match."),
    "Il n’y a jamais lieu, en matière criminelle, à départager les juges, l’avis le plus doux étant toujours celui qui prévaut.":
        None,
    "Il manque de savoir-vivre": ("Il manque de savoir-vivre.", "He has no manners."),
    "Je, soussignée Barbe-Nicole Ponsardin, Veuve Clicquot, vous mandons dix caisses de notre champagne.":
        ("Je soussignée, Marie Dupont, déclare avoir reçu la somme de cent euros.", "I, the undersigned Marie Dupont, declare that I have received the sum of one hundred euros."),
    "Moi, j'aime la levrette.": None,
    "L'idéologie islamiste radicale a causé vingt millions de morts dans le nord du Nigéria.": None,
    "Elle habite une maison modeste dans un quartier méconnu de son amant.": None,
    "Jésus est né dans une mangeoire.": ("Jésus a été couché dans une mangeoire.", "Jesus was laid in a manger."),
    "L'emplacement standard pour la confection d'une fistule A-V est l'avant-bras non-dominant des patients.": None,
    "Il a eu quelques démêlés avec la justice.":
        ("Il a eu quelques démêlés avec la justice.", "He has had a few brushes with the law."),
    "Il ne se rend pas compte qu’il est complètement tocard.":
        ("Il ne se rend pas compte qu’il est complètement tocard.", "He doesn't realise he's completely useless."),
    "Israël a levé mercredi son bouclage de la Cisjordanie et rouvert l'esplanade des Mosquées de Jérusalem au public.":
        None,
    "Ils sont entrés dans l'histoire du patinage artistique en exécutant un quadruple salto, une première en couple.":
        None,
    "C'est comparatif à un autre.": None,
    "J'aimerais trop de zinzin apprendre cette langue.": None,
    "J'ai envie de caner.": None,
    "Elle est une véritable lèche-vitrine.": None,
    "On donne de l’altesse sérénissime à tel prince.": None,
    "Jean va organiser une surprise-partie pour son anniversaire de mariage avec Elisabeth.":
        ("Jean va organiser une surprise-partie pour son anniversaire de mariage avec Elisabeth.", "Jean is going to throw a party for his and Elisabeth's wedding anniversary."),
    "Et que veux-tu pour tes étrennes ?":
        ("Et que veux-tu pour tes étrennes ?", "And what would you like as a New Year's present?"),
    "J'ai demandé à la lune et le soleil ne le sait pas.": None,
    "Beaucoup sont appelés mais peu sont élus.":
        ("Beaucoup sont appelés mais peu sont élus.", "Many are called, but few are chosen."),
    "Il est incontestable que je suis assez bouché de croire ça.": None,
    "Cette meuf est chaude !": None,
    "Cette meuf est chaude!": None,
    "Quel mec a volé mon pantalon ?": ("Quel mec a volé mon pantalon ?", "Which guy stole my trousers?"),
    "Quel mec a volé mon pantalon?": ("Quel mec a volé mon pantalon ?", "Which guy stole my trousers?"),
    "Des pluies torrentielles se sont abattues la semaine dernière.":
        ("Des pluies torrentielles se sont abattues la semaine dernière.", "Torrential rain fell last week."),
    "Professeur de français, professeur de mathématiques.":
        ("Professeur de français, professeur de mathématiques.", "French teacher, maths teacher."),
    "Donne-moi une raison de t’aimer.": ("Donne-moi une raison de t’aimer.", "Give me a reason to love you."),
    "Il y a des fortes chances que vos neurones fonctionnent bien":
        ("Il y a de fortes chances que vos neurones fonctionnent bien.", "There's every chance your neurons are working well."),
    "Il a choisi la mauvaise réponse.": ("Il a choisi la mauvaise réponse.", "He chose the wrong answer."),
    "elle prend un café": ("elle prend un café", "she's drinking a coffee, she's having a coffee"),
    "Ils ont parlé plusieurs heures avant d’aller se coucher.":
        ("Ils ont parlé plusieurs heures avant d’aller se coucher.", "They talked for several hours before going to bed."),
    "Il reste un peu de riz dans le frigo, si tu veux.":
        ("Il reste un peu de riz dans le frigo, si tu veux.", "There's a bit of rice left in the fridge, if you want."),
    "Dire qu'on fait des cookies, c'est bien, mais il faut ensuite les partager.":
        ("Dire qu'on fait des cookies, c'est bien, mais il faut ensuite les partager.", "Saying you're making cookies is all very well, but then you have to share them."),
    "Les premiers TGV atlantiques étaient orange.":
        ("Les premiers TGV étaient orange.", "The first TGV trains were orange."),
    "Il a bu une pinte de beurre fondu.": None,
    "Zidane est un des meilleurs joueurs de foot du monde.":
        ("Zidane a été un des meilleurs joueurs de foot du monde.", "Zidane was one of the best football players in the world."),
    "faire soif": ("faire soif", "to make you thirsty"),
    "Qui a volé mon pantalon ?": ("Qui a volé mon pantalon ?", "Who stole my trousers?"),
    "Qui a volé mon pantalon?": ("Qui a volé mon pantalon ?", "Who stole my trousers?"),
    "Il est nécessaire qu'on fasse l'amour.": None,
    "le haut Moyen-Âge": None,
    "Ils ont retrouvé le trésor qu'ils avaient enterré.":
        ("Ils ont retrouvé le trésor qu'ils avaient enterré.", "They found the treasure they had buried."),
    "faire partie de": ("faire partie de", "to be part of, to belong to"),
    "Il ne faut pas douter de la bonne foi de son interlocuteur.":
        ("Il ne faut pas douter de la bonne foi de son interlocuteur.", "One must not doubt the good faith of the person one is talking to."),
    "C'est la faute à pas de chance.": ("C'est la faute à pas de chance.", "It's nobody's fault, just bad luck."),
    "mariage pluvieux, mariage heureux":
        ("mariage pluvieux, mariage heureux", "rainy wedding, happy marriage (proverb)"),
    "Sonner à la porte.": ("Sonner à la porte.", "To ring the doorbell."),
    "Est-ce que tu avales ?": None,
    "Est-ce que tu avales?": None,
    "Il va fêter son quarantième anniversaire demain.":
        ("Il va fêter son quarantième anniversaire demain.", "He is going to celebrate his 40th birthday tomorrow."),
    "Il s'agit d'une phrase à double sens.":
        ("Il s'agit d'une phrase à double sens.", "It's a sentence with a double meaning."),
    "Mettez ce livre là-dessus.": ("Mettez ce livre là-dessus.", "Put this book on top of that."),
    "Il craint la chaleur.": ("Il craint la chaleur.", "He can't stand the heat."),
    "Elle m'a dit d'aller siffler là-haut sur la colline.": None,
    "Le Québec est une province du Canada dont les frontières correspondent au territoire de la nation québécoise.":
        None,
    "Le médecin va le guérir.": ("Le médecin va le guérir.", "The doctor is going to cure him."),
    "Les agriculteurs souhaitent bloquer le prix de leur blé.": None,
    "Ils n'ont pas fait le moindre effort pour être polis avec lui.":
        ("Ils n'ont pas fait le moindre effort pour être polis avec lui.", "They didn't make the slightest effort to be polite to him."),
    "moteur Diesel": ("moteur Diesel", "diesel engine"),
    "pot d’eau": ("pot d’eau", "pot of water, jug of water"),
    "La réduction des coûts a permis à l’entreprise de rester compétitive.":
        ("La réduction des coûts a permis à l’entreprise de rester compétitive.", "The reduction in costs has allowed the company to stay competitive."),
    "Elle adore jouer au bowling.": ("Elle adore jouer au bowling.", "She loves going bowling."),
    "laid comme un pou": ("laid comme un pou", "as ugly as sin (word for word: ugly as a louse)"),
    "Un chasseur sachant chasser doit savoir chasser sans son chien.":
        ("Un chasseur sachant chasser doit savoir chasser sans son chien.", "A hunter who knows how to hunt must know how to hunt without his dog. (a French tongue-twister)"),
    "déclarer la guerre à quelqu'un": ("déclarer la guerre à quelqu'un", "to declare war on someone"),
    "Sur votre jeune sein laissez rouler ma tête.": None,
    "Elle a de gros seins.": None,
    "éjaculation interne": ("médecine interne", "internal medicine"),
    "J'ai noyé mon chien dans le fleuve.": None,
    "Est-ce qu'il s'adressait à la table?": ("Est-ce qu'il s'adressait à la table ?", "Was he addressing the table?"),
    "La hauteur du Mont Everest est de 8.848 mètres.":
        ("La hauteur du mont Everest est de 8 849 mètres.", "The height of Mount Everest is 8,849 metres."),
    "Je suis gynécologue de formation.": ("Je suis gynécologue de formation.", "I'm a gynaecologist by training."),
    "Avec toute cette glace, la conduite d'eau a éclaté.":
        ("Avec toute cette glace, la conduite d'eau a éclaté.", "With all this ice, the water pipe (duct) burst."),
    "compagnie aérienne": ("compagnie aérienne", "airline, air carrier"),
    "Cela n’est pas à portée de vue.": ("Cela n’est pas à portée de vue.", "It isn't within range of sight."),
    "Mec, t'abuses, ça fait au moins trente minutes que je t'attends !":
        ("Mec, t'abuses, ça fait au moins trente minutes que je t'attends !", "Mate, you're going too far, I've been waiting for you for at least thirty minutes!"),
    "Mec, t'abuses, ça fait au moins trente minutes que je t'attends!":
        ("Mec, t'abuses, ça fait au moins trente minutes que je t'attends !", "Mate, you're going too far, I've been waiting for you for at least thirty minutes!"),
    "Les forces américaines ont envahi le territoire iraquien.":
        ("Les forces américaines ont envahi le territoire irakien.", "The American forces invaded Iraqi territory."),
    "Vous êtes le bienvenu": ("Vous êtes le bienvenu.", "You're welcome here."),
    "Je ne plaisante pas avec lui - c'est mon supérieur":
        ("Je ne plaisante pas avec lui : c'est mon supérieur.", "I don't joke around with him: he's my superior."),
    "évoluer en 2ème division": ("évoluer en 2e division", "to play in the second division"),
    "Il a tranché ses jours.": None,
    "Nid d'espions": ("nid d'espions", "nest of spies"),
    "Les Nations Unies sont une organisation internationale.":
        ("Les Nations unies sont une organisation internationale.", "The United Nations is an international organisation."),
    "L'avoir une «intello» comme copine de classe, ça dépannait bien quand on n'avait pas compris un truc.":
        ("Avoir une « intello » comme copine de classe, ça dépannait bien quand on n'avait pas compris un truc.", "Having a swot as a classmate helped out when you hadn't understood something."),
    "Le voile est transparent.": ("Le voile est transparent.", "The veil is see-through."),
    "Lance Armstrong a affirmé sa suprématie sur le Tour de France durant sept années.":
        ("Lance Armstrong a affirmé sa suprématie sur le Tour de France durant sept années, avant d'être déchu de ses titres pour dopage.", "Lance Armstrong asserted his supremacy over the Tour de France for seven years, before being stripped of his titles for doping."),
    "Le système de justice pénal en France est inquisitoire, alors que celui du Canada est contradictoire.":
        ("Le système de justice pénale en France est inquisitoire, alors que celui du Canada est contradictoire.", "The French criminal justice system is inquisitorial, whereas the Canadian system is adversarial."),
    "En Europe continentale, la virgule permet de noter la partie décimale; pi vaut environ 3,1415.":
        ("En Europe continentale, la virgule permet de noter la partie décimale ; pi vaut environ 3,1416.", "In continental Europe, the comma is used to mark the decimal part; pi is about 3.1416."),
    "Et que veux-tu pour tes étrennes?":
        ("Et que veux-tu pour tes étrennes ?", "And what would you like as a New Year's present?"),
    "Le Muséum d'Histoire naturelle":
        ("le Muséum national d'histoire naturelle", "the National Museum of Natural History (in Paris)"),
    "Ce serait du gâchis pour moi.": ("Ce serait du gâchis pour moi.", "That would be a waste for me."),
    "Sors tes habits de la malle et range-les dans l'armoire !":
        ("Sors tes habits de la malle et range-les dans l'armoire !", "Take your clothes out of the trunk and put them away in the wardrobe!"),
    "Sors tes habits de la malle et range-les dans l'armoire!":
        ("Sors tes habits de la malle et range-les dans l'armoire !", "Take your clothes out of the trunk and put them away in the wardrobe!"),
    "Dumont a une grande trappe et est démagogue.": None,
    "Le rapport émane du groupe de travail mis en place il y a deux ans à Bali sous l'égide de la Convention des Nations Unies.":
        "Le rapport émane du groupe de travail mis en place il y a deux ans à Bali sous l'égide de la Convention des Nations unies.",
    "des fructueuses collaborations économiques":
        ("de fructueuses collaborations économiques", "fruitful economic collaborations"),
    "Qu’est-ce que vous portez donc là, mon petit fieu ? — Des crapauds qui t’ont vue au sabbat, vieille sorcière, répondit celui-ci.":
        None,
    "Qu’est-ce que vous portez donc là, mon petit fieu? — Des crapauds qui t’ont vue au sabbat, vieille sorcière, répondit celui-ci.":
        None,
    "L'espace est franchi qui sépare la fantaisie à laquelle on ne croit pas de la poésie qui envoûte.": None,
    "Plein d'admiration pour son adversaire, chacun lève sa propre visière: \"Elsseneur! ...\", \"Réginald! ...\"":
        None,
    "un regard farouche": ("un regard farouche", "a wild, fierce look"),
    "Bon, il est temps que j'aille me pioncer !": "Bon, il est temps que j'aille pioncer !",
    "Bon, il est temps que j'aille me pioncer!": "Bon, il est temps que j'aille pioncer !",
    "Lac Titicaca a une profondeur moyenne de 284 m":
        ("Le lac Titicaca a une profondeur moyenne d'environ 107 m.", "Lake Titicaca has an average depth of about 107 m."),
    "La libération du prisonnier a lieu avant-hier.":
        ("La libération du prisonnier a eu lieu avant-hier.", "The release of the prisoner took place the day before yesterday."),
    "On ne saurait soutenir l’éclat du soleil.":
        ("On ne saurait soutenir l’éclat du soleil.", "One cannot bear the brilliance of the sun."),
    "Il vivait dans l'extrême pauvreté à l'époque.":
        ("Il vivait dans l'extrême pauvreté à l'époque.", "He was living in extreme poverty at the time."),
    "il faut encore du temps": ("il faut encore du temps", "more time is needed"),
    "le xxiᵉ siècle": ("le XXIᵉ siècle", "the 21st century"),
    "La chaîne est trop courte, nous n'y arriverons pas.":
        ("La chaîne est trop courte, nous n'y arriverons pas.", "The chain is too short, we won't manage."),
    "Il convient de la tenir à une certaine distance.":
        ("Il convient de la tenir à une certaine distance.", "It is advisable to keep her at a certain distance."),
    "Il s'agit d'une motion de censure.": ("Il s'agit d'une motion de censure.", "It is a motion of no confidence."),
    "Il n'aime pas s'exprimer ouvertement. Il parle d'habitude avec ambiguïté.":
        ("Il n'aime pas s'exprimer ouvertement. Il parle d'habitude avec ambiguïté.", "He doesn't like to express himself openly. He usually speaks with ambiguity."),
    "une grande part de tarte": ("une grande part de tarte", "a large portion (slice) of tart"),
    "Il y a deux parties principales de ce truc.":
        ("Ce truc a deux parties principales.", "This thing has two main parts."),
    "avec bien de plaisir": None,
    "Le bus va nous mener au château.": ("Le bus va nous mener au château.", "The bus will take us to the castle."),
    "Nous allons partager les bénéfices": ("Nous allons partager les bénéfices.", "We are going to share the profits."),
    "Ils partagèrent la succession en deux":
        ("Ils partagèrent la succession en deux.", "They divided the estate in two."),
    "Je me dépêche.": ("Je me dépêche.", "I'm hurrying."),
    "Dépêche-toi, là. Faut qu'on arrive à l'heure de temps en temps.":
        ("Dépêche-toi, là. Faut qu'on arrive à l'heure de temps en temps.", "Come on, hurry up. We have to be on time once in a while."),
    "Elle m'a filé des classes d'anglais.": None,
    "Sonner la cloche.": ("Sonner la cloche.", "To ring the bell."),
    "tirer à la cible.": ("tirer à la cible", "to shoot at the target"),
    "Notre cible de l'année sera le consommateur de 14-16 ans.":
        ("Notre cible de l'année sera le consommateur de 14-16 ans.", "Our target for the year will be consumers aged 14 to 16."),
    "Il se guérira peu à peu.": ("Il guérira peu à peu.", "He will recover little by little."),
    "Faire sa fuite.": ("prendre la fuite", "to make one's escape, to run away"),
    "Il jette la boule.": ("Il lance la boule.", "He throws the ball."),
    "Le poisson se mange avec du blanc.": ("Le poisson se mange avec du blanc.", "Fish is eaten with white wine."),
    "enseigner des enfants et des adolescents":
        ("enseigner à des enfants et à des adolescents", "to teach children and teenagers"),
    "Une bande de Goths a été signalée dans la région.":
        ("Une bande de Goths a été signalée dans la région.", "A band of Goths has been reported (identified) in the area."),
    "Il faut vider la poubelle.": ("Il faut vider la poubelle.", "The bin needs emptying."),
    "Le bleu ressemble au roquefort.": ("Le roquefort est un bleu.", "Roquefort is a blue cheese."),
    "Est-ce qu'il s'adressait à la table ?": ("Est-ce qu'il s'adressait à la table ?", "Was he addressing the table?"),
    "Je m'aperçois de mon erreur.": ("Je m'aperçois de mon erreur.", "I notice my mistake."),
    "Il est carrément stupide.": ("Il est carrément stupide.", "He is completely stupid."),
    "On assiste également à une haine réciproque entre les supporters des deux clubs.":
        ("On assiste également à une haine réciproque entre les supporters des deux clubs.", "We are also seeing mutual hatred between the supporters of the two clubs."),
    "Un aspirateur a pour fonction de nettoyer le sol en aspirant la poussière qui s'y trouve.":
        ("Un aspirateur a pour fonction de nettoyer le sol en aspirant la poussière qui s'y trouve.", "The function of a vacuum cleaner is to clean the floor by sucking up the dust on it."),
    "Le hurling est un sport inconnu en dehors de l'Irlande.": None,
    "manquer à sa promesse": ("manquer à sa promesse", "to break one's promise"),
    "J'attends ma retraite avec impatience.":
        ("J'attends ma retraite avec impatience.", "I can't wait for my retirement."),
    "Il fait suffisamment chaud.": ("Il fait suffisamment chaud.", "It is warm enough."),
    "Je fais cuire le repas.": ("Je fais cuire le repas.", "I'm cooking the meal."),
    "lutter contre la discrimination": ("lutter contre la discrimination", "to fight against discrimination"),
    "faire le tour du propriétaire": ("faire le tour du propriétaire", "to look round the property, to be shown round"),
    "l'homme est un animal social.": ("L'homme est un animal social.", "Man is a social animal."),
    "langue franche": ("parler d'une manière franche", "to speak frankly"),
    "Ça te botterait d'aller au ciné ?": ("Ça te botterait d'aller au ciné ?", "Would you like to go to the cinema?"),
    "Ça te botterait d'aller au ciné?": ("Ça te botterait d'aller au ciné ?", "Would you like to go to the cinema?"),
    "Le régime s'est fait très impopulaire en imposant le vin.":
        ("Le régime s'est rendu très impopulaire en imposant le vin.", "The regime made itself very unpopular by taxing wine."),
    "la formation juridique": ("la formation juridique", "legal training"),
    "intoxication saturnine par le plomb": ("intoxication au plomb", "lead poisoning"),
    "Sois silencieux. / Sois silencieuse. / Soyez silencieux. / Soyez silencieuses.":
        ("Soyez silencieux.", "Be quiet."),
    "nom d'instrument": None,
    "Quelqu'un doit corriger son erreur.":
        ("Quelqu'un doit corriger son erreur.", "Someone must correct their mistake."),
    "Sa santé me tracasse.": ("Sa santé me tracasse.", "Her health worries me."),
    "précipiter quelqu'un d'un bâtiment": ("précipiter quelqu'un d'un bâtiment", "to throw someone off a building"),
    "coup de foudre": ("coup de foudre", "love at first sight (word for word: lightning strike)"),
    "à plusieurs reprises": ("à plusieurs reprises", "several times"),
    "des champignons hallucinogènes": ("des champignons hallucinogènes", "magic mushrooms"),
    "bon an, mal an": ("bon an, mal an", "taking the good years with the bad"),
    "À colombe saoule les cerises sont amères.": None,
    "Nid de mitrailleuses": ("nid de mitrailleuses", "machine gun nest"),
    "un parc à thèmes": ("un parc à thème", "a theme park"),
    "Au clair de la lune, mon ami Pierrot, Donnez-moi une plume pour écrire un mot...":
        ("Au clair de la lune, mon ami Pierrot, prête-moi ta plume pour écrire un mot.", "By the light of the moon, my friend Pierrot, lend me your pen to write a note."),
    "L'Inquisition espagnole s'appelle ainsi parce qu'elle était la contribution -ardente- de l'état espagnol à la lutte contre l'hérésie":
        None,
    "Les pantalons sont en promotion, profitez-en !":
        ("Les pantalons sont en promotion, profitez-en !", "Trousers are on special offer, make the most of it!"),
    "Les pantalons sont en promotion, profitez-en!":
        ("Les pantalons sont en promotion, profitez-en !", "Trousers are on special offer, make the most of it!"),
    "Pour se prémunir des cambriolages, rien ne vaut l'alarme anti-intrusion, qui repère une présence humaine indésirable.":
        ("Pour se prémunir des cambriolages, rien ne vaut l'alarme anti-intrusion, qui repère une présence humaine indésirable.", "To guard against burglary, nothing beats a burglar alarm, which detects an unwanted human presence."),
    "Le restaurant se situe à 200m de l'hôtel.":
        ("Le restaurant se situe à 200 m de l'hôtel.", "The restaurant is 200 m from the hotel."),
    "comédie musicale": ("comédie musicale", "musical (show or film)"),
    "Il a une barbe bien fournie.": ("Il a une barbe bien fournie.", "He has a thick beard."),
    "ligne directrice": ("ligne directrice", "guideline"),
    "Il s’était embrouillé dans ses calculs en vérifiant les stocks.":
        ("Il s’était embrouillé dans ses calculs en vérifiant les stocks.", "He had got muddled in his sums while checking the stock."),
    "Au sortir du printemps": ("au sortir du printemps", "at the end of spring"),
    "Je l'ai laissé chanter à sa guise.": ("Je l'ai laissé chanter à sa guise.", "I let him sing as he pleased."),
    "gravement blessé": ("gravement blessé", "seriously injured"),
    "les excès de drogue.": ("un excès de vitesse", "speeding (word for word: an excess of speed)"),
    "Je ne parle jamais avec elle car elle chuchote toujours à quiconque l'écoute sur tout le monde.": None,
    "entamer un pain, un melon, un pâté":
        ("entamer un pain, un melon, un pâté", "to cut into a loaf, a melon, a pâté (to start it)"),
    "On s'est régalés.": ("On s'est régalés.", "We had a great meal."),
    "une bonne résolution": ("une bonne résolution", "a good resolution"),
    "immunité diplomatique": ("immunité diplomatique", "diplomatic immunity"),
    "Le revers a blessé son orgueil.": ("Le revers a blessé son orgueil.", "The setback hurt his pride."),
    "Des pyromanes ont incendié le bâtiment la nuit dernière.":
        ("Des pyromanes ont incendié le bâtiment la nuit dernière.", "Arsonists burned down the building last night."),
    "la plupart de nos difficultés réside dans la perte de nos marchandises":
        ("La plupart de nos difficultés résident dans la perte de nos marchandises.", "Most of our difficulties lie in the loss of our goods."),
    "Ces jeunots n'ont pas l'air du genre bavards.":
        ("Ces jeunots n'ont pas l'air du genre bavard.", "These young people do not seem to be the talkative type."),
    "feindre de dormir": ("feindre de dormir", "to feign sleep, to pretend to be asleep"),
    "famille ouvrière": ("famille ouvrière", "working-class family"),
    "le réveillon du jour de l'an / le réveillon du Nouvel An / le réveillon de Saint-Sylvestre":
        ("le réveillon du Nouvel An", "New Year's Eve"),
    "Il était tantôt adulé, tantôt critiqué.":
        ("Il était tantôt adulé, tantôt critiqué.", "He was sometimes adored, sometimes criticised."),
    "La sauce est trop salée ; je vais l'adoucir un peu.":
        ("La sauce est trop salée ; je vais l'adoucir un peu.", "The sauce is too salty; I'll make it a bit milder."),
    "La sauce est trop salée; je vais l'adoucir un peu.":
        ("La sauce est trop salée ; je vais l'adoucir un peu.", "The sauce is too salty; I'll make it a bit milder."),
    "Le vent ridait la surface du lac.":
        ("Le vent ridait la surface du lac.", "The wind rippled the surface of the lake."),
    "un caractère bien trempé": ("un caractère bien trempé", "a strong character (word for word: well tempered)"),
    "Le jeune homme s'est moqué de son ami à cause de sa lâcheté.":
        ("Le jeune homme s'est moqué de son ami à cause de sa lâcheté.", "The young man mocked his friend for his cowardice."),
    "taux de pénétration": ("taux de pénétration", "penetration rate"),
    "Ton t-shirt s'assortit à ton pantalon.":
        ("Ton tee-shirt est assorti à ton pantalon.", "Your T-shirt matches your trousers."),
    "En Europe continentale, la virgule permet de noter la partie décimale ; pi vaut environ 3,1415.":
        ("En Europe continentale, la virgule permet de noter la partie décimale ; pi vaut environ 3,1416.", "In continental Europe, the comma is used to mark the decimal part; pi is about 3.1416."),
    "Le gouvernement a haussé le prix du pétrole.":
        ("Le gouvernement a haussé le prix du pétrole.", "The government has raised the price of oil."),
    "une retombée nucléaire": ("des retombées radioactives", "radioactive fallout"),
    "bar laitier": ("bar laitier", "dairy bar (an ice cream stand, in Québec)"),
    "taper un squat": ("taper un squat", "to squat somewhere"),
    "un contrôle d'alcoolémie": ("un contrôle d'alcoolémie", "a breath test (for blood alcohol)"),
    "se frayer un chemin à travers quelque chose":
        ("se frayer un chemin à travers quelque chose", "to force one's way through something"),
    "Le verdict en réalité était attendu.":
        ("Le verdict en réalité était attendu.", "In fact, the verdict was expected."),
    "Je suis le titulaire d'abonnement haut débit avec un forfait illimité.":
        ("Je suis titulaire d'un abonnement haut débit avec un forfait illimité.", "I have a broadband subscription with an unlimited plan."),
    "Quelle pointure faites-vous ?": ("Quelle pointure faites-vous ?", "What shoe size are you?"),
    "Quelle pointure faites-vous?": ("Quelle pointure faites-vous ?", "What shoe size are you?"),
    "château gonflable": ("château gonflable", "bouncy castle, inflatable castle"),
    "petite vie bien rangée, mener une vie bien rangée":
        ("mener une vie bien rangée", "to lead a quiet, well-ordered life"),
    "avoir un empêchement": ("avoir un empêchement", "to be held up (something has come up)"),
    "Les douaniers lui ont infligé une fouille rectale": None,
    "une noire pointée": ("une noire pointée", "a dotted crotchet (a dotted quarter note)"),
    "S’immoler par le feu.": ("s'immoler par le feu", "to set oneself on fire (as a sacrifice)"),
    "plaque à induction": ("plaque à induction", "induction hob"),
    "valeur vénale": ("valeur vénale", "market value"),
    "bien famé ; mal famé": ("un quartier mal famé", "a disreputable neighbourhood"),
    "bien famé; mal famé": ("un quartier mal famé", "a disreputable neighbourhood"),
    "Ça m'insupporte.": ("Ça m'insupporte.", "It gets on my nerves."),
    "Le flegme de cet homme me met au désespoir.":
        ("Le flegme de cet homme me met au désespoir.", "This man's composure drives me to despair."),
    "la langue a fourché": ("Ma langue a fourché.", "It was a slip of the tongue."),
    "le terroir de vallée du Rhône": ("le terroir de la vallée du Rhône", "the land of the Rhône Valley"),
    "Ça bouchonne sur l'autoroute.": ("Ça bouchonne sur l'autoroute.", "There's a traffic jam on the motorway."),
    "La taille des haies au sécateur donne un aspect beaucoup plus naturel à la végétation qu'en utilisant un taille-haie.":
        ("La taille des haies au sécateur donne un aspect beaucoup plus naturel à la végétation qu'en utilisant un taille-haie.", "Trimming a hedge with secateurs gives the vegetation a much more natural look than using a hedge trimmer."),
    "Il était richement vêtu.": ("Il était richement vêtu.", "He was richly dressed."),
    "croquant aux amandes": ("croquant aux amandes", "crunchy almond biscuit"),
    "des efforts soutenus": ("des efforts soutenus", "sustained efforts"),
    "pocher un œil à quelqu'un, donner un œil au beurre noir à quelqu'un":
        ("pocher un œil à quelqu'un", "to give someone a black eye"),
    "L'école accueille 170 élèves dans des salles propres, mais pauvrement dotées.":
        ("L'école accueille 170 élèves dans des salles propres, mais pauvrement dotées.", "The school takes 170 pupils in clean but poorly equipped classrooms."),
}
FRENCH_SPACE = re.compile(r"(?<=[^\s?!])(?=[?!;])|(?<=[^\s\d])(?=:(?:\s|$))")


def fix_example(example):
    """[example] with its French fixed and spaced the French way (« vrai ? »), or None to leave it out."""
    fix = EXAMPLE_FIXES.get(example["fr"], example["fr"])
    if fix is None:
        return None
    fr, en = (fix, None) if isinstance(fix, str) else fix
    return {"fr": FRENCH_SPACE.sub(" ", fr), "en": en or example["en"]}


# Wiktionary sense lines that describe usage instead of translating.
NOT_A_GLOSS = re.compile(r"^(used |synonym of|alternative |form of|plural of|feminine of|abbreviation of|"
                         r"initialism of|the most common|clipping of|ellipsis of)", re.IGNORECASE)
MAX_GLOSS = 60
ALL_SENSES = re.compile(r"\s*\((?:all (?:senses|meanings|forms)|see [^()]*)\)")
# Verbs only used pronominally, where Wiktionary also lists a rare non-reflexive sense, and verbs that
# their card teaches only with « se » (« se conformer à », not the formal « conformer sa conduite à »).
PRONOMINAL = {
    "souvenir", "méfier", "évanouir", "écrouler", "emparer", "suicider", "repentir", "abstenir", "attarder",
    "démener", "affairer", "moquer", "enfuir", "évader", "accroupir", "acharner", "affaisser", "aliter", "apparenter",
    "approprier", "autodétruire", "autoproclamer", "bagarrer", "blottir", "coltiner", "conformer", "crasher",
    "cuiter", "dandiner", "décarcasser", "délecter", "départir", "désister", "dévergonder", "dévouer", "ébattre",
    "échiner", "écrier", "empiffrer", "empresser", "encroûter", "enliser", "enquérir", "ensuivre", "enticher",
    "esclaffer", "étioler", "évaporer", "évertuer", "exclamer", "goinfrer", "gourer", "immiscer", "magner", "maquer",
    "marrer", "méprendre", "miter", "morfondre", "mutiner", "parjurer", "radiner", "rebiffer", "recroqueviller",
    "réfugier", "remarier", "remémorer", "repaître", "soucier", "sustenter", "terrer", "trémousser", "vautrer",
}
# Verbs that start with an aspirated h keep « se » in full.
H_ASPIRE = {"hâter", "heurter", "hisser", "hasarder", "hérisser"}
# The other-gender sense is too obscure to be worth a note.
NO_NOTE = {"espace", "part", "période", "liquide", "pipe", "barbe", "marine", "aigle", "tata", "suspense",
           "foudre", "tire", "pique", "bouffe", "bamboula"}
# Wiktionary's synonyms here are archaic negation words, not alternatives.
NO_SYNONYMS = {"pas"}
# Wiktionary's examples are for a sense the card doesn't show (« moi avec », me too, is regional);
# fit_examples.py gives the card its own.
NO_EXAMPLES = {"avec"}
# A few of Wiktionary's examples have the English where the French should be.
ENGLISH_WORDS = re.compile(r"\b(the|with|you|is|was|I)\b")
FRENCH_WORDS = re.compile(r"\b(le|la|les|un|une|de|du|des|et|est|je|tu|il|elle|on|ce|ça|en|à|pas|que|qui)\b", re.IGNORECASE)
# Synonyms that are wrong for the card: from a sense it doesn't show (bécosses is a « lieu » only as
# an outhouse), not French, or from a region the app doesn't cover where France and Québec use the word
# for something else (tapette). None drops the synonym; the others get their usual spelling.
SYNONYM_FIXES = {
    # Too narrow, too strong, or another thing than what the everyday word means.
    ("traduire", "interpréter"): None,
    ("travail", "turbin"): None,
    ("ventre", "dos"): None,
    ("dos", "ventre"): None,
    ("déçu", "enchanté"): None,
    ("enchanté", "déçu"): None,
    ("juge", "arbitre"): None,
    ("ouvrier", "opérateur"): None,
    ("célibataire", "fiancé"): None,
    ("pirate", "corsaire"): None,
    ("pirate", "boucanier"): None,
    ("pays", "patrie"): None,
    ("fou", "loufoque"): None,
    ("lieu", "place"): None,
    ("aujourd'hui", "actuellement"): None,
    ("aujourd'hui", "en ce moment"): None,
    ("cerveau", "cervelle"): None,
    ("vraiment", "extrêmement"): None,
    ("ensemble", "en commun"): None,
    ("réponse", "réplique"): None,
    ("mot", "parole"): None,
    ("ville", "cité"): None,
    ("manger", "consommer"): None,
    ("ramasser", "cueillir"): None,
    ("gilet", "tricot"): None,
    ("chat", "chat domestique"): None,
    # The word people say, its usual spelling, or the label Usito gives it.
    ("coccinelle", "bête à Bon Dieu"): {"term": "bête à bon Dieu"},
    ("serveur", "garçon de salle"): {"term": "garçon de café"},
    ("chanceux", "heureux"): {"term": "veinard", "register": "familier"},
    ("gratuitement", "gratis"): {"term": "gratis", "register": "familier"},
    ("impressionner", "époustoufler"): {"term": "époustoufler", "register": "familier"},
    ("impressionnant", "époustouflant"): {"term": "époustouflant", "register": "familier"},
    ("détester", "abhorrer"): {"term": "abhorrer", "register": "littéraire"},
    ("grand-père", "aïeul"): {"term": "aïeul", "register": "littéraire"},
    # The card of bisaïeul teaches both.
    ("arrière-grand-mère", "bisaïeule"): {"term": "bisaïeule", "register": "littéraire", "card": "bisaieul"},
    # Taught in the plural, on the card of grands-parents.
    ("aïeul", "grand-parent"): None,
    ("adjuger", "s'arroger"): {"term": "s'arroger", "register": "soutenu"},
    # The adjective, as in « signe précurseur ».
    ("précurseur", "annonciateur"): {"term": "annonciateur", "card": "annonciateur"},
    # Another spelling of tsigane, named in the note of its card.
    ("gitan", "tzigane"): None,
    ("lieu", "bécosses"): None,
    ("baiser", "patin, pelle"): None,
    ("gland", "balane, balanus"): None,
    ("lieu", "anus mundi"): None,
    ("tong", "slache"): None,
    ("papi", "grand-père"): {"term": "grand-père"},
    # The card is about a boyfriend or girlfriend.
    ("amoureux", "amant"): None,
    ("tong", "tapette"): None,
    ("vue", "visionnement"): None,
    ("pétard", "péteux"): None,
    ("beaucoup", "brâment"): None,
    # Synonyms of a sense the card no longer lists (tools/frequency_fixes.tsv).
    ("tourte", "tourte voyageuse"): None,
    ("tourte", "colombe voyageuse"): None,
    ("tourte", "pigeon migrateur"): None,
    ("lambda", "noctuelle gamma"): None,
    ("harpe", "pierre d'attente"): None,
    ("bouillotte", "bouilloire"): None,
    ("amérindien", "indien"): None,
    ("protestant", "parpaillot"): None,
    ("laideron", "boudin"): None,
    ("laideron", "cageot"): None,
    ("laideron", "guenon"): None,
    ("fraise", "mamelon"): None,
    ("fraise", "tétin"): None,
    ("fraise", "téton"): None,
    # Synonyms from a sense the card doesn't teach, or a near miss a learner would take as the same word.
    ("prendre", "falloir"): None,
    ("falloir", "prendre"): None,
    ("passer", "réussir"): None,
    ("oublier", "laisser"): None,
    ("marcher", "déplacer"): None,
    ("marcher", "mouvoir"): None,
    ("garçon", "homme"): None,
    ("vrai", "honnête"): None,
    ("vrai", "sincère"): None,
    ("mot", "message"): None,
    ("écrire", "correspondre"): None,
    ("poser", "reposer"): None,
    ("quatrième", "quart"): None,
    ("cinquième", "quint"): None,
    ("gilet", "chandail"): None,
    ("buffet", "ventre"): None,
    ("doucher", "décevoir"): None,
    ("étui", "douille"): None,
    ("brioche", "bévue"): None,
    ("brioche", "boulette"): None,
    ("brioche", "bide"): None,
    ("incorrect", "défectueux"): None,
    ("locataire", "preneur"): None,
    ("séduisant", "séducteur"): None,
    ("retard", "demeure"): None,
    ("blesser", "offenser"): None,
    ("malade", "taré"): None,
    ("malade", "fou"): None,
    ("passé", "dernier"): None,
    ("sale", "méprisable"): None,
    ("sale", "vil"): None,
    ("impossible", "insupportable"): None,
    ("boîte", "entreprise"): None,
    ("marché", "contrat"): None,
    ("société", "fréquentation"): None,
    ("glace", "verre"): None,
    ("allumer", "démarrer"): None,
    ("démarrer", "allumer"): None,
    ("montre", "étalage"): None,
    ("os", "hic"): None,
    ("déchirer", "gérer"): None,
    ("chanceux", "fortuné"): None,
    ("malheureux", "insignifiant"): None,
    ("cruel", "pénible"): None,
    ("amant", "amateur"): None,
    ("décoller", "partir"): None,
    ("désastre", "faillite"): None,
    ("cabane", "cabine"): None,
    ("jurer", "détonner"): None,
    ("chaud", "partant"): None,
    ("produire", "arriver"): None,
    ("capter", "entraver"): None,
    ("tailler", "décamper"): None,
    ("épais", "imbécile"): None,
    ("tranche", "dos"): None,
    ("si", "aussi"): None,
    ("si", "tout"): None,
    ("bien", "alors"): None,
    ("regarder", "concerner"): None,
    ("aider", "obliger"): None,
    ("entendre", "exiger"): None,
    ("fleur", "aide"): None,
    ("fleur", "faveur"): None,
    ("fleur", "service"): None,
    ("chaud", "canon"): None,
    ("chaud", "tendu"): None,
    ("chaud", "prêt"): None,
    ("magasin", "chargeur"): None,
    ("verre", "lentille"): None,
    ("long", "épais"): None,
    ("long", "grand"): None,
    ("long", "haut"): None,
    ("long", "large"): None,
    ("crayon", "plume"): None,
    ("crayon", "stylo"): None,
    ("cousin", "moustique"): None,
    ("déjà", "de un"): None,
    ("juste", "ne que"): None,
    ("faire", "s'adapter à"): None,
    ("mal", "problème"): None,
    ("mal", "misère"): None,
    ("mal", "difficulté"): None,
    ("faire", "s'habituer à"): None,
    ("savoir", "pouvoir"): None,
    ("bon", "exact"): None,
    ("passer", "se produire"): None,
    ("passer", "arriver"): None,
    ("pourquoi", "pourquoi que"): None,
    ("maintenant", "à cette heure"): None,
    ("maintenant", "aujourd'hui"): None,
    ("aujourd'hui", "à cette heure"): None,
    ("temps", "le temps qui passe"): None,
    ("temps", "le temps qu'il fait"): None,
    ("toujours", "encore"): None,
    ("déjà", "encore"): None,
    ("encore", "davantage"): None,
    ("sûr", "sécuritaire"): None,
    ("arrêter", "serrer"): None,
    ("comment", "comment c’est que"): None,
    ("trop", "fin"): None,
    ("entendre", "vouloir dire"): None,
    ("entendre", "savoir"): None,
    ("mieux", "plus"): None,
    ("fille", "fille des rues"): None,
    ("jouer", "ne tenir qu’à un fil"): None,
    ("main", "louche"): None,
    ("main", "pince"): None,
    ("peur", "souci"): None,
    ("marcher", "aller"): None,
    ("mot", "note"): None,
    ("heureux", "bon"): None,
    ("enfin", "du moins"): None,
    ("enfin", "néanmoins"): None,
    ("enfin", "plutôt"): None,
    ("enfin", "toutefois"): None,
    ("fête", "partie"): None,
    ("tourner", "orbiter"): None,
    ("gentil", "joli"): None,
    ("envie", "tache de naissance"): None,
    ("envie", "tache de vin"): None,
    ("envie", "petite peau"): None,
    ("attention", "curiosité"): None,
    ("attention", "intérêt"): None,
    ("depuis", "entre-temps"): None,
    ("fort", "ferme"): None,
    ("fort", "grand"): None,
    ("fort", "gros"): None,
    ("important", "grand"): None,
    ("important", "gros"): None,
    ("triste", "déçu"): None,
    ("soleil", "tournesol"): None,
    ("animal", "bestial"): None,
    ("fenêtre", "châssis"): None,
    ("adresse", "entrée"): None,
    ("ordinateur", "calculateur"): None,
    ("dîner", "manger"): None,
    ("dîner", "déjeuner"): None,
    ("couleur", "enseigne"): None,
    ("couleur", "flush"): None,
    ("oreille", "feuille"): None,
    ("vent", "pet"): None,
    ("vent", "paroles en l'air"): None,
    ("vent", "instrument à vent"): None,
    ("voisin", "similaire"): None,
    ("anglais", "langue de Shakespeare"): None,
    ("français", "langue de Molière//langue de Voltaire"): None,
    ("allemand", "langue de Goethe"): None,
    ("allemand", "langue de Schiller"): None,
    ("allemand", "langue de Charlemagne"): None,
    ("allemand", "langue des Francs"): None,
    ("espagnol", "langue de Cervantes"): None,
    ("russe", "langue de Tolstoï"): None,
    ("blanc", "blanc d'œuf"): None,
    ("blanc", "glaire"): None,
    ("droit", "juste"): None,
    ("pomme", "pommeau"): None,
    ("bleu", "craie"): None,
    ("jus", "café"): None,
    ("jus", "noir"): None,
    ("jus", "petit noir"): None,
    ("boisson", "consommation d'alcool"): None,
    ("exercice", "année fiscale"): None,
    ("serviette", "mallette"): None,
    ("football", "pelote au pied"): None,
    ("football", "football canadien"): None,
    ("légume", "jardinage"): None,
    ("légume", "verdure"): None,
    ("mouton", "moumoute"): None,
    ("euro", "balle"): None,
    ("tomate", "pomme d'amour"): None,
    ("supermarché", "moyenne surface"): None,
    ("marron", "noir marron"): None,
    ("tenir", "se comporter"): None,
    ("conduire", "se comporter"): None,
    ("coup", "fois"): None,
    ("espérer", "attendre"): None,
    ("espérer", "patienter"): None,
    ("sauver", "économiser"): None,
    ("retourner", "remuer"): None,
    ("poser", "rester"): None,
    ("ramener", "débarquer"): None,
    ("protéger", "favoriser"): None,
    ("prison", "enclos"): None,
    ("bizarre", "baroque"): None,
    ("vérifier", "prouver"): None,
    ("permettre", "consentir"): None,
    ("permettre", "habiliter"): None,
    ("erreur", "mauvaise évaluation"): None,
    ("avocat", "poire d'avocat"): None,
    ("président", "animateur"): None,
    ("force", "violence"): None,
    ("patron", "proxénète"): None,
    ("lumière", "feu de circulation"): None,
    ("lumière", "feu tricolore"): None,
    ("lumière", "phare"): None,
    ("pire", "mauvais"): None,
    ("pire", "grave"): None,
    ("règle", "menstruation"): None,
    ("club", "bâton"): None,
    ("fier", "hautain"): None,
    ("avancer", "dépanner"): None,
    ("dépêcher", "envoyer"): None,
    ("but", "point"): None,
    ("bruit", "ouï-dire"): None,
    ("membre", "arbalète"): None,
    ("membre", "article"): None,
    ("membre", "asperge"): None,
    ("caméra", "appareil photo"): None,
    ("image", "vision"): None,
    ("machine", "voiture"): None,
    ("machine", "char"): None,
    ("résultat", "résultat financier"): None,
    ("sortie", "prise"): None,
    ("pierre", "immobilier"): None,
    ("taille", "coupe"): None,
    ("public", "commun"): None,
    ("pont", "bridge"): None,
    ("appareil", "système"): None,
    ("campagne", "paysage"): None,
    ("bâtiment", "navire"): None,
    ("bâtiment", "bateau"): None,
    ("bâtiment", "vaisseau"): None,
    ("son", "musique"): None,
    ("son", "morceau"): None,
    ("os", "accroc"): None,
    ("fabriquer", "ficher"): None,
    ("déménager", "déchirer"): None,
    ("déménager", "envoyer du pâté"): None,
    ("déménager", "casser la baraque"): None,
    ("univers", "domaine"): None,
    ("ramasser", "se pelotonner"): None,
    ("style", "aiguille"): None,
    ("gaz", "essence"): None,
    ("sourire", "souris"): None,
    ("malin", "méchant"): None,
    ("caisse", "voiture"): None,
    ("singe", "macaque"): None,
    ("clown", "macaque"): None,
    ("peinture", "troisième art"): None,
    ("embêter", "avoir son compte"): None,
    ("gardien", "baby-sitter"): None,
    ("aveugle", "miro"): None,
    ("vomir", "débecter"): None,
    ("supérieur", "supérieur ou égal"): None,
    ("inférieur", "inférieur ou égal"): None,
    ("malheur", "tristesse"): None,
    ("fini", "complet"): None,
    ("huile", "gros bonnet"): None,
    ("huile", "ponte"): None,
    ("sécher", "brosser"): None,
    ("sécher", "faire bleu"): None,
    ("moderne", "avancé"): None,
    ("collège", "académie"): None,
    ("collège", "cycle"): None,
    ("indien", "amérindien"): None,
    ("indien", "Amérindien"): None,
    ("pratique", "commun"): None,
    ("pratique", "quotidien"): None,
    ("cuisinier", "coq"): None,
    ("oreiller", "coussin"): None,
    ("coussin", "oreiller"): None,
    ("champignon", "maison de crapaud"): None,
    ("gras", "grossier"): None,
    ("premièrement", "de un"): None,
    ("gilet", "pull"): None,
    ("violon", "violoniste"): None,
    ("pareil", "quand même"): None,
    ("doucher", "décourager"): None,
    ("cafétéria", "café"): None,
    ("poire", "pigeon"): None,
    ("poire", "gogo"): None,
    ("mécanicien", "agent de conduite"): None,
    ("poêle", "détecteur de métaux"): None,
    ("embouteillage", "mise en bouteille"): None,
    ("boucherie", "carnage"): None,
    ("pastèque", "sein"): None,
    ("pastèque", "lolo"): None,
    ("pollution", "profanation"): None,
    ("pollution", "souillure"): None,
    ("peureux", "anxieux"): None,
    ("programmeur", "programmateur"): None,
    ("gars", "bougre"): None,
    ("mec", "bougre"): None,
    ("tromper", "faire une erreur"): None,
    ("empêcher", "se retenir de"): None,
    ("jurer", "faire tache"): None,
    ("attaquer", "ronger"): None,
    ("attaquer", "détériorer"): None,
    ("attaquer", "entreprendre"): None,
    ("tueur", "bourreau"): None,
    ("bosser", "entraîner"): None,
    ("bombe", "avion de chasse"): None,
    ("bombe", "canon"): None,
    ("filer", "passer"): None,
    ("produire", "se passer"): None,
    ("faillir", "In the sense expressing failure"): None,
    ("piquer", "poindre"): None,
    ("imbécile", "ariane limoge"): None,
    ("viser", "regarder"): None,
    ("violence", "ardeur"): None,
    ("violence", "fougue"): None,
    ("déchirer", "assurer"): None,
    ("repérer", "trouver son chemin"): None,
    ("plaque", "jeton"): None,
    ("plaque", "brique"): None,
    ("plaque", "bâton"): None,
    ("cependant", "pendant ce temps-là"): None,
    ("cependant", "tandis que"): None,
    ("communauté", "Union européenne"): None,
    ("communauté", "communautés européennes"): None,
    ("amant", "passionné"): None,
    ("amant", "friand"): None,
    ("sauvage", "des champs"): None,
    ("sauvage", "des prés"): None,
    ("sauvage", "des bois"): None,
    ("sauvage", "marron"): None,
    ("canon", "bombe"): None,
    ("canon", "avion de chasse"): None,
    ("bourse", "scrotum"): None,
    ("poumon", "éponge"): None,
    ("franc", "entier"): None,
    ("franc", "complet"): None,
    ("pompe", "godasse"): None,
    ("pompe", "chaussure"): None,
    ("palais", "goût"): None,
    ("vilain", "cruel"): None,
    ("cimetière", "cime"): None,
    ("maîtriser", "asservir"): None,
    ("maîtriser", "assujettir"): None,
    ("chauffer", "allumer"): None,
    ("chauffer", "aguicher"): None,
    ("définitivement", "assurément"): None,
    ("définitivement", "certainement"): None,
    ("assumer", "présumer"): None,
    ("composer", "transiger"): None,
    ("compagnon", "mari"): None,
    ("compagnon", "femme"): None,
    ("connexion", "identifiant"): None,
    ("flèche", "tête"): None,
    ("accoucher", "balancer"): None,
    ("accoucher", "cracher le morceau"): None,
    ("surmonter", "couvrir"): None,
    ("frappe", "bombe"): None,
    ("frappe", "avion de chasse"): None,
    ("frappe", "missile"): None,
    ("gonfler", "saouler"): None,
    ("gonfler", "peler"): None,
    ("gonfler", "taper sur le système"): None,
    ("gonfler", "casser les pieds"): None,
    ("escroc", "fourbe"): None,
    ("dominer", "être roi"): None,
    ("dépôt", "abcès"): None,
    ("thème", "radical"): None,
    ("filet", "frein"): None,
    ("frein", "filet"): None,
    ("concept", "connaissance"): None,
    ("brique", "pavé"): None,
    ("brique", "plaque"): None,
    ("brique", "bâton"): None,
    ("brique", "patate"): None,
    ("conquérir", "surmonter"): None,
    ("historique", "à marquer d'une pierre blanche"): None,
    ("gentiment", "en douceur"): None,
    ("immobilier", "immeuble"): None,
    ("épais", "lent"): None,
    ("matelas", "tacos français"): None,
    ("glaçon", "iceberg"): None,
    ("veau", "chiot"): None,
    ("chiot", "veau"): None,
    ("évier", "lavabo"): None,
    ("réveillon", "la veille"): None,
    ("patin", "pantoufle"): None,
    ("patin", "pelle"): None,
    ("phoque", "loup de mer"): None,
    ("incorrect", "vicieux"): None,
    ("incorrect", "abusif"): None,
    ("raquette", "palette"): None,
    ("tartine", "pavé"): None,
    ("pavé", "tartine"): None,
    ("rabe", "reste"): None,
    ("agriculteur", "habitant"): None,
    ("climatisation", "air climatisation"): None,
    ("bouilloire", "bouillotte"): None,
    ("infusion", "décoction"): None,
    ("surpoids", "obésité"): None,
    ("échalote", "oignon vert"): None,
    ("ficher", "faire"): None,
    ("ficher", "fabriquer"): None,
    ("piger", "entraver"): None,
    ("péter", "lâcher une caisse"): None,
    ("péter", "lâcher une perle"): None,
    ("péter", "lâcher Médor"): None,
    ("péter", "lâcher une ruine"): None,
    ("navrer", "agacer"): None,
    ("navrer", "contrarier"): None,
    ("navrer", "fâcher"): None,
    ("kidnapper", "voler"): None,
    ("cap", "cible"): None,
    ("missile", "avion de chasse"): None,
    ("missile", "bombe"): None,
    ("missile", "frappe"): None,
    ("pervers", "porc"): None,
    ("mal", "laid"): None,
    ("surprenant", "épatant"): None,
    ("surprenant", "choquant"): None,
    ("jalousie", "amarante tricolore"): None,
    ("jalousie", "fleur de jalousie"): None,
    ("jalousie", "bouquet parfait"): None,
    ("jalousie", "bouquet tout fait"): None,
    ("grange", "magasin"): None,
    ("vagin", "abricot"): None,
    ("vagin", "affaire"): None,
    ("vagin", "amande"): None,
    ("col", "cou"): None,
    ("original", "autographe"): None,
    ("vapeur", "gaz"): None,
    ("aviser", "voir"): None,
    ("aviser", "décider"): None,
    ("recueillir", "gagner"): None,
    ("résolu", "audacieux"): None,
    ("résolu", "énergique"): None,
    ("banal", "communal"): None,
    ("demeure", "retard"): None,
    ("apparition", "apparition au bâton"): None,
    ("apparition", "présence"): None,
    ("apparition", "présence au bâton"): None,
    ("artifice", "appareil"): None,
    ("artifice", "dispositif"): None,
    ("coco", "carburant"): None,
    ("coco", "œuf"): None,
    ("principal", "préfet"): None,
    ("remords", "j'aurais dû"): None,
    ("réconcilier", "rajuster"): None,
    ("alcoolique", "alcoolisé"): None,
    ("accidentellement", "au hasard"): None,
    ("préservatif", "bottine"): None,
    ("spectateur", "regardant"): None,
    ("global", "globulaire"): None,
    ("global", "sphérique"): None,
    ("enseigne", "couleur"): None,
    ("chauve-souris", "souris chaude"): None,
    ("claque", "shoe claque"): None,
    ("bourreau", "taule"): None,
    ("pétard", "bombe"): None,
    ("sentier", "route"): None,
    ("coquille", "bourdon"): None,
    ("coquille", "mastic"): None,
    ("recherché", "fréquenté"): None,
    ("recherché", "suivi"): None,
    ("camer", "se gbaner"): None,
    ("renouveler", "se réinventer"): None,
    ("contravention", "fait de contrevenir à quelque chose"): None,
    ("exagérer", "charier"): {"term": "charrier", "register": "familier"},
    ("baby-sitter", "gardien m"): {"term": "gardien", "region": "qc"},
    ("tong", "gougonne"): {"term": "gougoune", "register": "familier", "region": "qc"},
    # 1.0.2 review. Synonyms from a sense the card doesn't show (« bise » on « bec », a beak), other
    # things (« étable » for « écurie ») and a slur (« newfie »).
    ("débrouiller", "se démerder"): None,
    ("débrouiller", "tirer son plan"): None,
    ("obliger", "devoir"): None,
    ("élargir", "grandir"): None,
    ("caoutchouc", "gomme"): None,
    ("caoutchouc", "imperméable"): None,
    ("niaiseux", "newfie"): None,
    ("baraque", "armoire à glace"): None,
    ("cafard", "bigot"): None,
    ("cafard", "hypocrite"): None,
    ("bec", "bise"): None,
    ("bec", "bisou"): None,
    ("station-service", "poste à gaz"): None,
    ("veille", "le réveillon"): None,
    ("débile", "débile mental"): None,
    ("téton", "mamelle"): None,
    ("écurie", "étable"): None,
    ("limousine", "berline"): None,
    ("vibrer", "faire vibrer"): None,
    ("menacer", "proférer des menaces à l'encontre de"): None,
    ("bridge", "pont"): None,
    ("ridicule", "absurde"): None,
    ("maîtriser", "commander"): None,
    ("pétard", "flingue"): None,
    # Opposites that are no word in use (« inimportance », « télédécharger »), belong to a technical
    # sense (« coda » for « attaque », « vivace » for « annuel ») or are no opposite (« prêter » for « louer »).
    ("là", "ici"): None,
    ("ami", "antagoniste"): None,
    ("ami", "contradicteur"): None,
    ("droit", "non-droit"): None,
    ("probablement", "improbablement"): None,
    ("lumière", "ténèbre"): None,
    ("attaque", "coda"): None,
    ("attaque", "noyau"): None,
    ("noyau", "attaque"): None,
    ("noyau", "coda"): None,
    ("silence", "cacophonie"): None,
    ("silence", "mélodie"): None,
    ("espoir", "désespérance"): None,
    ("importance", "inimportance"): None,
    ("calme", "agitation"): None,
    ("calme", "turbulence"): None,
    ("supérieur", "strictement inférieur"): None,
    ("inférieur", "strictement supérieur"): None,
    ("sauvage", "anthropisé"): None,
    ("limiter", "illimiter"): None,
    ("télécharger", "télédécharger"): None,
    ("casse", "non-casse"): None,
    ("belle-mère", "parâtre"): None,
    ("aîné", "puîné"): None,
    ("annuel", "pérenne"): None,
    ("annuel", "vivace"): None,
    ("maladroit", "dextre"): None,
    ("tactique", "atactique"): None,
    ("générosité", "ingénérosité"): None,
    ("inonder", "exonder"): None,
    ("transparent", "faux-ami"): None,
    ("embarquement", "désembarquement"): None,
    ("lettre", "esprit"): None,
    ("dos", "tranchant"): None,
    ("louer", "prêter"): None,
    ("immeuble", "meuble"): None,
    ("doux", "raide"): None,
    ("raide", "doux"): None,
    ("policier", "criminel"): None,
    ("policier", "prisonnier"): None,
    ("malin", "bénin"): None,
    ("guerre", "non-violence"): None,
    ("mêler", "purifier"): None,
    ("féroce", "humain"): None,
    ("utilisé", "inusité"): None,
    ("crédible", "incroyable"): None,
    ("break", "berline"): None,
    ("finale", "initiale"): None,
    ("triste", "béat"): None,
    ("triste", "bienheureux"): None,
    ("triste", "comblé"): None,
    ("long", "bas"): None,
    ("long", "étroit"): None,
    # Synonyms from another sense of the word, crude ones, and words from regions the app does not cover.
    ("accordeur", "accordoir"): None,
    ("accoster", "juxtaposer"): None,
    ("albanais", "skypétare"): None,
    ("anus", "antre"): None,
    ("avancement", "avant-toit"): None,
    ("boute-en-train", "agaceur"): None,
    ("boute-en-train", "souffleur"): None,
    ("candeur", "franchise"): None,
    ("candeur", "honnêteté"): None,
    ("candide", "franc"): None,
    ("candide", "honnête"): None,
    ("chapon", "rascasse rouge"): None,
    ("charbonnier", "morue charbonnière"): None,
    ("charpentier", "menuisier"): None,
    ("chouchou", "chayote"): None,
    ("clebs", "SDF"): None,
    ("consul", "échevin"): None,
    ("conversion", "dérivation zéro"): None,
    ("copuler", "baiser"): None,
    ("daiquiri", "ti-punch"): None,
    ("demi-dieu", "héros"): None,
    ("doudou", "doudoune"): None,
    ("dressé", "en érection"): None,
    ("droitier", "droitiste"): None,
    ("débardeur", "chemisette"): None,
    ("débardeur", "finette"): None,
    ("décalage", "timeshifting"): None,
    ("décarcasser", "se casser le cul"): None,
    ("déceler", "se montrer"): None,
    ("déguerpir", "embêter"): None,
    ("démocratique", "républicain"): None,
    ("dénoter", "détonner"): None,
    ("dénoter", "faire tache"): None,
    ("dénoter", "jurer"): None,
    ("détonner", "dénoter"): None,
    ("enjouer", "mettre en joue"): None,
    ("enjouer", "viser"): None,
    ("fellation", "gâterie"): None,
    ("fellation", "pipe"): None,
    ("fellation", "plume"): None,
    ("fellation", "pompier"): None,
    ("flaque", "gouille"): None,
    ("frivole", "vain"): None,
    ("glouglou", "gloussement"): None,
    ("gourer", "douter"): None,
    ("gourer", "méfier"): None,
    ("gousse", "légume"): None,
    ("grenadier", "migrainier"): None,
    ("guimbarde", "campurgne"): None,
    ("imprégner", "féconder"): None,
    ("imprégner", "inséminer"): None,
    ("inaudible", "audible"): None,
    ("incessamment", "sans cesse"): None,
    ("inséminer", "enspermer"): None,
    ("inversion", "déviance"): None,
    ("inévitablement", "certainement"): None,
    ("jalon", "bornoyer"): None,
    ("limier", "tayau"): None,
    ("lombric", "lèche"): None,
    ("loucher", "avoir un œil qui dit merde à l'autre"): None,
    ("loupe", "flemme"): None,
    ("lèche-bottes", "lèche-cul"): None,
    ("lécheur", "lèche-cul"): None,
    ("mah-jong", "tuile"): None,
    ("mangeable", "that can be eaten without harm"): None,
    ("massue", "quille"): None,
    ("masturbation", "manualisation"): None,
    ("merlan", "coiffeur"): None,
    ("merlan", "perruquier"): None,
    ("merle", "estorneau"): None,
    ("motte", "mont de Vénus"): None,
    ("muer", "dumer"): None,
    ("mule", "bouletteux"): None,
    ("nord-américain", "canado-américain"): None,
    ("nougat", "fusil"): None,
    ("obsolète", "redondant"): None,
    ("obsolète", "superflu"): None,
    ("perdrix", "caille"): None,
    ("petiot", "menuet"): None,
    ("pinot", "açaï"): None,
    ("pinot", "palmier pinot"): None,
    ("piquant", "froid"): None,
    ("piquant", "glacé"): None,
    ("piton", "clou"): None,
    ("polystyrène", "frigolite"): None,
    ("polystyrène", "sagex"): None,
    ("pommeau", "pommette"): None,
    ("prospérité", "pérennité"): None,
    ("pâture", "savanne"): None,
    ("quiche", "gifle"): None,
    ("quiche", "ouiche"): None,
    ("rajuster", "réconcilier"): None,
    ("recroqueviller", "racrapoter"): None,
    ("regardant", "à cheval"): None,
    ("retracer", "se rappeler"): None,
    ("roc", "tour"): None,
    ("rogne", "gale"): None,
    ("roseau", "sagne"): None,
    ("rouspéter", "disputer"): None,
    ("rouspéter", "gronder"): None,
    ("réclame", "avertissement"): None,
    ("résignation", "démission"): None,
    ("réticence", "aposiopèse"): None,
    ("sauterelle", "fausse équerre"): None,
    ("selle", "chaise percée"): None,
    ("selle", "soutadaire"): None,
    ("socialisme", "phase inférieure du communisme"): None,
    ("socialisme", "première phase du communisme"): None,
    ("softball", "balle de balle de molle"): None,
    ("softball", "balle de balle-molle"): None,
    ("sultan", "soudan"): None,
    ("svelte", "dégagé"): None,
    ("synthèse", "analyse"): None,
    ("sécrétion", "-rrhée"): None,
    ("toque", "scutellaire"): None,
    ("ultérieurement", "finalement"): None,
    ("ultérieurement", "à la fin"): None,
    ("ultérieurement", "à terme"): None,
    ("vanner", "déconner"): None,
    ("velours", "héliotrope argenté"): None,
    ("vieillesse", "ancienneté"): None,
    ("zizi", "zouzou"): None,
    ("écrevisse", "cancre"): None,
    ("édit", "oukase/ukase"): None,
    ("épiler", "dépiler"): None,
    ("étoffer", "confectionner"): None,
    ("étoffer", "farcir"): None,
    ("vitre", "verre"): {"term": "verre"},
    # C1 and C2 cards: synonyms of a sense the card doesn't list, of another word, or that no
    # dictionary gives.
    ("aléatoire", "probable"): None,
    ("amérindien", "précolombien"): None,
    ("anus", "trou de balle"): None,
    ("appréhension", "compréhension"): None,
    ("asthmatique", "poussif"): None,
    ("asthmatique", "faiblard"): None,
    ("attarder", "retarder"): None,
    ("arbalète", "balestrille"): None,
    ("albanais", "albanien"): None,
    ("acajou", "mahogani"): None,
    ("basilique", "basilica"): None,
    ("bavette", "bavette de bas de surlonge"): None,
    ("beau-fils", "fillâtre"): None,
    ("beau-fils", "filsâtre"): None,
    ("belle-fille", "fillâtre"): None,
    ("bistro", "bistrotier"): None,
    ("bouclage", "blocage"): None,
    ("bouder", "râler"): None,
    ("braguette", "brayette"): None,
    ("blennorragie", "chaude-pisse"): None,
    ("bulgare", "langue de Botev"): None,
    ("cador", "tombeur"): None,
    ("cajou", "anacardier"): None,
    ("cancre", "écrevisse"): None,
    ("canette", "canardeau"): None,
    ("canette", "canet"): None,
    ("canette", "caneton"): None,
    ("canette", "canetonne"): None,
    ("canner", "joncer"): None,
    ("canner", "mourir"): None,
    ("canner", "rempailler"): None,
    ("canapé-lit", "lit pliant"): None,
    ("chalumeau", "paille"): None,
    ("chevalière", "signet"): None,
    ("chihuahua", "terrier mexicain"): None,
    ("clergé", "cléricaille"): None,
    ("climatiseur", "air climatiseur"): None,
    ("clocher", "boiter"): None,
    ("clocher", "claudiquer"): None,
    ("clochette", "campanule"): None,
    ("commodore", "cmdre"): None,
    ("communal", "banal"): None,
    ("consumer", "consommer"): None,
    ("contention", "débat"): None,
    ("contention", "dispute"): None,
    ("coquetterie", "coquetisme"): None,
    ("crapaud", "crapeau"): None,
    ("crade", "gore"): None,
    ("crème", "cool"): None,
    ("crème", "bien"): None,
    ("crème", "classe"): None,
    ("crépuscule", "heure du mystère"): None,
    ("crépuscule", "entre chien et loup"): None,
    ("crevure", "coupure"): None,
    ("crevure", "entaille"): None,
    ("croassement", "coassement"): None,
    ("cuite", "fournée"): None,
    ("découdre", "battre"): None,
    ("découdre", "lutte"): None,
    ("décourager", "perdre espoir"): None,
    ("défendeur", "inculpé"): None,
    ("dégénérer", "partir en couille"): None,
    ("démocrate", "démocratique"): None,
    ("denier", "argent"): None,
    ("différentiel", "plus-moins"): None,
    ("différentiel", "différentiel plus-moins"): None,
    ("disquette", "phrase d'accroche"): None,
    ("disquette", "phrase d'approche"): None,
    ("échappement", "silencieux"): None,
    ("disproportionné", "difforme"): None,
    ("écorcher", "rudoyer"): None,
    ("égaré", "sauvage"): None,
    ("éjaculer", "spermer"): None,
    ("embarcation", "embarquement"): None,
    ("émetteur", "émisseur"): None,
    ("encadrement", "encadrage"): None,
    ("enivrer", "se bourrer la gueule"): None,
    ("enrouler", "emballer"): None,
    ("entêter", "monter à la tête"): None,
    ("étain", "potin"): None,
    ("figuier", "ficus"): None,
    ("embarras", "débarras"): None,
    ("frigidaire", "four"): None,
    ("frigidaire", "glacière"): None,
    ("fronde", "critique"): None,
    ("frelon", "hornette"): None,
    ("gaga", "Stéphanois"): None,
    ("gaga", "parler gaga"): None,
    ("funérarium", "crématorium"): None,
    ("fongique", "champignonneux"): None,
    ("gaulois", "grivois"): None,
    ("gaulois", "licencieux"): None,
    ("fourbe", "fourberie"): None,
    ("fourbe", "perfidie"): None,
    ("girofle", "giroflier"): None,
    ("glander", "fabriquer"): None,
    ("hallucinant", "hallucinogène"): None,
    ("hallucinant", "hallucinatoire"): None,
    ("hallucinogène", "hallucinant"): None,
    ("immonde", "impur"): None,
    ("indéterminé", "indét."): None,
    ("installateur", "programme d’installation"): None,
    ("initiale", "attaque"): None,
    ("initiale", "finale"): None,
    ("immatriculer", "matriculer"): None,
    ("kiki", "zizi"): None,
    ("inepte", "adepte"): None,
    ("longue-vue", "lunette de pointage"): None,
    ("manger", "mange"): None,
    ("manchot", "pingouin"): None,
    ("mammouth", "mastodonte"): None,
    ("mauve", "mouette"): None,
    ("mauve", "goéland"): None,
    ("médication", "médecine"): None,
    ("moulant", "serrant"): None,
    ("naze", "nul à chier"): None,
    ("naze", "looseur"): None,
    ("néerlandais", "langue de Vondel"): None,
    ("nigaud", "nigaudinos"): None,
    ("niais", "inexpérimenté"): None,
    ("niais", "novice"): None,
    ("omission", "prétérition"): None,
    ("patent", "patenté"): None,
    ("patenté", "patent"): None,
    ("patenté", "évident"): None,
    ("pâturage", "savanne"): None,
    ("peignoir", "robe de nuit"): None,
    ("pelote", "éteuf"): None,
    ("perpétuité", "perp"): None,
    ("persan", "farsi"): None,
    ("pluvial", "ombrique"): None,
    ("pluvial", "ombro-"): None,
    ("pluvial", "pluvaire"): None,
    ("pluvial", "pluvio-"): None,
    ("poilu", "courageux"): None,
    ("pommette", "pommeau"): None,
    ("porte-parole", "truchement"): None,
    ("rapide", "lent"): None,
    ("pseudonyme", "aléthonyme"): None,
    ("raffiné", "urbain"): None,
    ("pulpe", "pâte à papier"): None,
    ("râtelier", "dentition"): None,
    ("regrettable", "dommage"): None,
    ("sémantique", "signification"): None,
    ("sémantique", "sens"): None,
    ("sieur", "sʳ"): None,
    ("signataire", "signer"): None,
    ("signataire", "signatory"): None,
    ("sommier", "bête de somme"): None,
    ("steward", "hôtesse de l'air"): None,
    ("syndicaliste", "syndical"): None,
    ("sauge", "sauge écarlate"): None,
    ("syncope", "aphérèse"): None,
    ("syncope", "apocope"): None,
    ("syncope", "procope"): None,
    ("témérité", "courage"): None,
    ("témérité", "bravoure"): None,
    ("tranquillité", "bonace"): None,
    ("trapèze", "os trapèze"): None,
    ("tréfonds", "sous-sol"): None,
    ("ultérieur", "citérieur"): None,
    ("marketing", "démarketing"): None,
    ("tropical", "caniculaire"): None,
    ("vêtir", "fringuer"): None,
    ("gaver", "souler"): {"term": "soûler", "register": "familier"},
    ("blaireau", "branque"): None,
    ("blaireau", "brêle"): None,
    ("blaireau", "clampin"): None,
    ("miséricorde", "merci"): None,
    ("leurre", "esche"): None,
    ("leurre", "esque"): None,
    ("prostituer", "tapiner"): None,
    ("prostituer", "faire le tapin"): None,
    ("guet", "aguet"): None,
    ("déterminé", "déter"): None,
    ("bourgeois", "bourge"): None,
    ("méchanceté", "méchanterie"): None,
    ("excentrique", "excentré"): None,
    ("gifle", "talmouse"): None,
    ("gladiateur", "belluaire"): None,
    ("idem", "id."): None,
    ("mamelon", "tette"): None,
    ("anonymat", "anonymie"): None,
    ("anonymat", "anonymité"): None,
    ("orthodoxe", "déviationniste"): None,
    ("hareng", "mac"): None,
    ("maquereau", "mac"): None,
    # They would give away a meaning that shows only with the explicit ones (tools/explicit_meanings.tsv).
    ("maquereau", "proxénète"): None,
    ("jules", "proxénète"): None,
    ("émeraude", "smaragdin"): None,
    ("morpion", "morbaque"): None,
    ("toxicomane", "tox"): None,
    ("porte-avions", "PA"): None,
    ("taser", "PIE"): None,
    ("taser", "PIÉ"): None,
    ("laxatif", "styptique"): None,
    ("laxatif", "astrictif"): None,
    ("laxatif", "astringent"): None,
    ("dépeindre", "portraire"): None,
    ("tweet", "twit"): None,
    ("randonneur", "routard"): None,
    ("circoncire", "déprépucer"): None,
    ("bactérien", "bactérique"): None,
    ("inéluctable", "inempêchable"): None,
    ("inéluctable", "éluctable"): None,
    ("dénommer", "dénominer"): None,
    ("émasculer", "abâtardir"): None,
    ("en-tête", "header"): None,
    ("alunissage", "alunage"): None,
    ("snowboard", "snowboarding"): None,
    ("snowboard", "planche à neige"): {"term": "planche à neige", "region": "qc"},
    ("flyer", "affichette"): None,
    ("développeur", "dev"): None,
    ("singerie", "macaquerie"): None,
    ("maître-chanteur", "meistersinger"): None,
    ("motoneige", "Skidoo"): None,
    ("motoneige", "Ski-doo"): None,
    ("motoneige", "SkiDoo"): None,
    ("flétan", "elbot"): None,
    ("barde", "bardelle"): None,
    ("diapason", "accordoir"): None,
    ("métayer", "méger"): None,
    ("ésotérique", "acroatique"): None,
    ("équipée", "fredaine"): None,
    ("imbuvable", "endurable"): None,
    ("malware", "pourriciel"): None,
    ("paludisme", "palud"): None,
    ("inodore", "inodorant"): None,
    ("libyen", "libyque"): None,
    ("hypersensible", "hyposensible"): None,
    ("décérébrer", "écerveler"): None,
    ("matérialisme", "antispiritualisme"): None,
    ("espadrille", "espade"): None,
    ("espadrille", "spardègne"): None,
    ("espadrille", "spartille"): None,
    ("centré", "acentré"): None,
    ("gaélique", "goïdélique"): None,
    ("butane", "n-butane"): None,
    ("cafteur", "poucave"): None,
    ("chlinguer", "schmouter"): None,
    ("benzodiazépine", "BZD"): None,
    ("ivraie", "ray-grass"): None,
    ("kawa", "kava"): None,
    ("indiscutablement", "discutablement"): None,
    ("tatou", "cachicame"): None,
    ("must", "essentiel"): None,
    ("must", "impératif"): None,
    ("paillasson", "mou"): None,
    ("hébreu", "chinois"): None,
    ("dressé", "debout"): None,
    ("abominable", "sacrilège"): None,
    ("petiot", "menu"): None,
    ("petiot", "miniature"): None,
    ("branché", "chébran"): None,
    ("ponte", "pondaison"): None,
    ("nitrate", "azotate"): None,
    ("astrologie", "astromancie"): None,
    ("kiwi", "groseille de Chine"): None,
    ("canneberge", "pomme de pré"): None,
    ("piailler", "piotter"): None,
    ("playback", "surjeu"): None,
    ("bourdonner", "zonzonner"): None,
    ("bourdonnement", "zonzonnement"): None,
    ("subventionner", "subsidier"): None,
    ("baby-foot", "kicker"): None,
    ("légaliser", "illégaliser"): None,
    ("zoner", "pieuter"): None,
    ("zoner", "pioncer"): None,
    ("zoner", "se pieuter"): None,
    ("dégueuler", "débequeter"): None,
    ("mouffette", "skunks"): None,
    ("fayot", "binne"): None,
    ("fourgonnette", "minifourgon"): None,
    ("fourgonnette", "minifourgonnette"): None,
    ("fourgonnette", "mini-fourgonnette"): None,
    ("bayard", "bar"): None,
    ("séducteur", "débaucheur"): None,
    # C1 and C2 cards: a slip in the spelling, or a missing label.
    ("évaporer", "disparaitre"): {"term": "disparaître"},
    ("apéro", "digeo"): {"term": "digestif"},
    ("amouracher", "enamourer"): {"term": "s'enamourer"},
    ("amouracher", "enticher"): {"term": "s'enticher"},
    ("gourer", "planter"): {"term": "se planter"},
    ("gourer", "tromper"): {"term": "se tromper"},
    ("geindre", "lamenter"): {"term": "se lamenter"},
    ("frisbee", "disque-volant"): {"term": "disque volant"},
    ("tape-à-l'œil", "kitch"): {"term": "kitsch"},
    ("lécheur", "lèche-botte"): {"term": "lèche-bottes"},
    ("détendu", "enervé"): {"term": "énervé"},
    ("régularité", "irréguilarité"): {"term": "irrégularité"},
    ("calepin", "bloc-note"): {"term": "bloc-notes"},
    ("dancing", "boite de nuit"): None,
    ("cloud", "le nuage"): {"term": "nuage"},
    ("labeur", "travail"): {"term": "travail"},
    ("automobile", "auto"): {"term": "auto"},
    ("automobile", "bagnole"): {"term": "bagnole", "register": "familier"},
    ("automobile", "caisse"): {"term": "caisse", "register": "familier", "region": "fr"},
    ("voiture", "bagnole"): {"term": "bagnole", "register": "familier"},
    ("voiture", "caisse"): {"term": "caisse", "register": "familier", "region": "fr"},
    ("divan", "canapé"): {"term": "canapé"},
    ("poubelle", "boite à ordures"): {"term": "boîte à ordures"},
    ("aussitôt", "sur le champ"): {"term": "sur-le-champ"},
    ("enivrer", "se souler"): {"term": "soûler"},
    ("automobile", "char"): {"term": "char", "register": "familier", "region": "qc"},
    ("mouffette", "bête-puante"): {"term": "bête puante", "region": "qc"},
    ("chariot", "caddie"): {"term": "caddie", "region": "fr"},
    ("immonde", "dégueulasse"): {"term": "dégueulasse", "register": "populaire"},
    ("infect", "dégueulasse"): {"term": "dégueulasse", "register": "populaire"},
    ("gerber", "dégueuler"): {"term": "dégueuler", "register": "populaire"},
    ("gerber", "dégobiller"): {"term": "dégobiller", "register": "familier"},
    ("méchamment", "vachement"): None,
    ("manger", "bouffe"): {"term": "bouffe", "register": "familier"},
    ("virginité", "pucelage"): {"term": "pucelage", "register": "familier"},
    ("dénicher", "dégoter"): {"term": "dégoter", "register": "familier"},
    ("gadget", "machin"): None,
    ("renvoi", "rot"): None,
    ("importuner", "embêter"): {"term": "embêter", "register": "familier"},
    ("importuner", "casser les pieds"): {"term": "casser les pieds", "register": "familier"},
    ("détendu", "relax"): {"term": "relax", "register": "familier"},
    ("canular", "intox"): None,
    ("gonflé", "culotté"): {"term": "culotté", "register": "familier"},
    ("désintoxication", "désintox"): {"term": "désintox", "register": "familier"},
    ("réanimation", "réa"): {"term": "réa", "register": "familier", "region": "fr"},
    ("fixation", "fixette"): {"term": "fixette", "register": "familier", "region": "fr"},
    ("désorienter", "déboussoler"): {"term": "déboussoler", "register": "familier"},
    ("bla-bla", "baratin"): {"term": "baratin", "register": "familier"},
    ("poseur", "crâneur"): {"term": "crâneur", "register": "familier"},
    ("poseur", "frimeur"): {"term": "frimeur", "register": "familier"},
    ("guignol", "charlot"): {"term": "charlot", "register": "familier", "region": "fr"},
    ("indicateur", "indic"): None,
    ("toxicomane", "toxico"): {"term": "toxico", "register": "familier"},
    ("rétroviseur", "rétro"): {"term": "rétro", "register": "familier"},
    ("trempe", "raclée"): {"term": "raclée", "register": "familier"},
    ("époustouflant", "épatant"): {"term": "épatant", "register": "familier"},
    ("impressionnant", "épatant"): None,
    ("pruneau", "bastos"): None,
    ("givré", "taré"): {"term": "taré", "register": "familier"},
    ("givré", "cinglé"): {"term": "cinglé", "register": "familier"},
    ("fêlé", "taré"): {"term": "taré", "register": "familier"},
    ("fêlé", "cinglé"): {"term": "cinglé", "register": "familier"},
    ("fêlé", "déjanté"): {"term": "déjanté", "register": "familier"},
    ("chiche", "radin"): {"term": "radin", "register": "familier"},
    ("minois", "frimousse"): {"term": "frimousse", "register": "familier"},
    ("frigidaire", "frigo"): {"term": "frigo", "register": "familier"},
    ("réclame", "pub"): {"term": "pub", "register": "familier"},
    ("hypocrite", "faux cul"): None,
    ("hypocrite", "faux-cul"): None,
    ("hypocrite", "faux jeton"): {"term": "faux jeton", "register": "familier"},
    ("gazer", "mettre les gaz"): None,
    ("bouder", "faire la tête"): {"term": "faire la tête", "register": "familier"},
    ("comptabilité", "compta"): {"term": "compta", "register": "familier"},
    ("perpétuité", "perpette"): {"term": "perpette", "register": "familier"},
    ("gifle", "torgnole"): {"term": "torgnole", "register": "familier", "region": "fr"},
    ("rabat-joie", "pisse-froid"): {"term": "pisse-froid", "register": "familier", "region": "fr"},
    ("pronostic", "prono"): {"term": "prono", "register": "familier"},
    ("loucher", "bigler"): {"term": "bigler", "register": "familier", "region": "fr"},
    ("catéchisme", "caté"): {"term": "caté", "register": "familier"},
    ("rustre", "plouc"): {"term": "plouc", "register": "familier"},
    ("secundo", "deuxio"): {"term": "deuxio", "register": "familier"},
    ("astronomique", "mirobolant"): {"term": "mirobolant", "register": "familier"},
    ("aisselle", "dessous de bras"): {"term": "dessous de bras", "register": "familier"},
    ("aphrodisiaque", "tue-l'amour"): {"term": "tue-l'amour", "register": "familier"},
    ("gaule", "trique"): None,
    ("remue-ménage", "chambard"): {"term": "chambard", "register": "familier"},
    ("irascible", "soupe au lait"): {"term": "soupe au lait", "register": "familier", "card": "etre-soupe-au-lait"},
    ("pastis", "pastaga"): {"term": "pastaga", "register": "familier", "region": "fr"},
    ("pastis", "jaune"): {"term": "jaune", "register": "familier"},
    ("traînard", "lambin"): {"term": "lambin", "register": "familier"},
    ("trigonométrie", "trigo"): {"term": "trigo", "register": "familier"},
    ("mammographie", "mammo"): {"term": "mammo", "register": "familier"},
    ("hebdomadaire", "hebdo"): {"term": "hebdo", "register": "familier"},
    ("tarauder", "turlupiner"): {"term": "turlupiner", "register": "familier"},
    ("webcam", "cam"): {"term": "cam", "register": "familier"},
    ("alcootest", "balloune"): {"term": "balloune", "register": "familier", "region": "qc"},
    ("steward", "agent de bord"): {"term": "agent de bord", "region": "qc"},
    ("vadrouille", "serpillière"): {"term": "serpillière", "region": "fr"},
    # Said in one region only, as their own cards say.
    ("travail", "taf"): {"term": "taf", "register": "familier", "region": "fr"},
    ("docteur", "toubib"): {"term": "toubib", "register": "familier", "region": "fr"},
    ("boulot", "taf"): {"term": "taf", "register": "familier", "region": "fr"},
    ("fête", "teuf"): {"term": "teuf", "register": "familier", "region": "fr"},
    ("bizarre", "chelou"): {"term": "chelou", "register": "familier", "region": "fr"},
    ("lit", "plumard"): {"term": "plumard", "register": "familier", "region": "fr"},
    ("visage", "tronche"): {"term": "tronche", "register": "familier", "region": "fr"},
    ("cheveu", "tif"): {"term": "tifs", "register": "familier", "region": "fr"},
    ("rendez-vous", "rencard"): {"term": "rencard", "register": "familier", "region": "fr"},
    ("gamin", "gosse"): {"term": "gosse", "register": "familier", "region": "fr"},
    ("chaussure", "godasse"): {"term": "godasse", "register": "familier", "region": "fr"},
    ("tante", "tata"): {"term": "tata", "register": "familier", "region": "fr"},
    ("glace", "crème glacée"): {"term": "crème glacée", "region": "qc"},
    ("cigarette", "clope"): {"term": "clope", "register": "familier", "region": "fr"},
    ("pistolet", "flingue"): {"term": "flingue", "register": "familier", "region": "fr"},
    ("nana", "meuf"): {"term": "meuf", "register": "familier", "region": "fr"},
    ("football", "soccer"): {"term": "soccer", "region": "qc"},
    ("e-mail", "mail"): {"term": "mail", "region": "fr"},
    ("mobile", "cellulaire"): {"term": "cellulaire", "region": "qc"},
    ("pull", "chandail"): {"term": "chandail", "region": "qc"},
    ("pétrin", "mouise"): {"term": "mouise", "register": "familier", "region": "fr"},
    ("meuf", "nana"): {"term": "nana", "register": "familier", "region": "fr"},
    ("kid", "gosse"): {"term": "gosse", "register": "familier", "region": "fr"},
    ("raclée", "dérouillée"): {"term": "dérouillée", "register": "familier", "region": "fr"},
    ("raclée", "tripotée"): {"term": "tripotée", "register": "familier", "region": "fr"},
    ("email", "mail"): {"term": "mail", "region": "fr"},
    ("boum", "teuf"): {"term": "teuf", "register": "familier", "region": "fr"},
    ("pieu", "plumard"): {"term": "plumard", "register": "familier", "region": "fr"},
    ("limonade", "citronnade"): {"term": "citronnade", "region": "fr"},
    ("soulier", "godasse"): {"term": "godasse", "register": "familier", "region": "fr"},
    ("jogging", "footing"): {"term": "footing", "region": "fr"},
    ("gomme", "chewing-gum"): {"term": "chewing-gum", "region": "fr"},
    ("myrtille", "bleuet"): {"term": "bleuet", "region": "qc"},
    ("bougre", "mec"): {"term": "mec", "register": "familier", "region": "fr"},
    ("moineau", "piaf"): {"term": "piaf", "register": "familier", "region": "fr"},
    ("boucan", "ramdam"): {"term": "ramdam", "register": "familier", "region": "fr"},
    ("grognon", "ronchon"): {"term": "ronchon", "register": "familier", "region": "fr"},
    ("branlée", "tripotée"): {"term": "tripotée", "register": "familier", "region": "fr"},
    ("autocar", "car"): {"term": "car", "region": "fr"},
    ("dérouillée", "tripotée"): {"term": "tripotée", "register": "familier", "region": "fr"},
    ("lécheur", "fayot"): {"term": "fayot", "register": "familier", "region": "fr"},
    ("rouste", "dérouillée"): {"term": "dérouillée", "register": "familier", "region": "fr"},
    ("partir", "se barrer"): {"term": "se barrer", "register": "familier", "region": "fr"},
    ("essuie-tout", "sopalin"): {"term": "sopalin", "region": "fr"},
    ("maillot", "tricot de peau"): None,
    ("mazout", "fioul"): {"term": "fioul", "region": "fr"},
    ("mendier", "faire la manche"): {"term": "faire la manche", "register": "familier", "region": "fr"},
    ("orteil", "doigt de pied"): {"term": "doigt de pied", "region": "fr"},
    ("pif", "blair"): {"term": "blair", "register": "familier", "region": "fr"},
    ("rageant", "râlant"): {"term": "râlant", "register": "familier", "region": "fr"},
    ("sarrasin", "blé noir"): {"term": "blé noir", "region": "fr"},
    ("secourisme", "premiers secours"): {"term": "premiers secours", "region": "fr"},
    ("tabac", "bureau de tabac"): {"term": "bureau de tabac", "region": "fr"},
    ("tabac", "débit de tabac"): {"term": "débit de tabac", "region": "fr"},
    ("vadrouille", "balai à franges"): {"term": "balai à franges", "region": "fr"},
    ("bette", "blette"): {"term": "blette", "region": "fr"},
    ("radar", "radar automatique"): {"term": "radar automatique", "region": "fr"},
    ("aubaine", "pain bénit"): {"term": "pain bénit", "register": "familier", "region": "fr", "card": "c-est-pain-benit"},
    ("lave-auto", "station de lavage"): {"term": "station de lavage", "region": "fr"},
    ("softball", "balle molle"): {"term": "balle molle", "region": "qc"},
    ("tourte", "pâté à la viande"): None,
    ("jacuzzi", "bain tourbillon"): {"term": "bain tourbillon", "region": "qc"},
    ("arrière-plan", "avant-plan"): {"term": "avant-plan", "region": "qc"},
    ("téléchargement", "téléversement"): {"term": "téléversement", "region": "qc"},
    ("télécharger", "téléverser"): {"term": "téléverser", "region": "qc"},
    # Informal, as their own cards say, which are of another word class.
    ("fou", "taré"): {"term": "taré", "register": "familier"},
    ("dingue", "cinglé"): {"term": "cinglé", "register": "familier"},
    ("cinglé", "taré"): {"term": "taré", "register": "familier"},
    ("cinglé", "dingue"): {"term": "dingue", "register": "familier"},
    ("cloche", "empoté"): {"term": "empoté", "register": "familier"},
    ("trouillard", "froussard"): {"term": "froussard", "register": "familier"},
    ("froussard", "trouillard"): {"term": "trouillard", "register": "familier"},
    ("déjanté", "cinglé"): {"term": "cinglé", "register": "familier"},
    ("glouton", "goinfre"): {"term": "goinfre", "register": "familier"},
    ("addict", "accro"): {"term": "accro", "register": "familier"},
    ("sèche-linge", "sécheuse"): {"term": "sécheuse", "region": "qc"},
    ("lave-linge", "laveuse"): {"term": "laveuse", "region": "qc"},
    ("basket-ball", "ballon-panier"): {"term": "ballon-panier", "region": "qc"},
    ("volley-ball", "ballon-volant"): {"term": "ballon-volant", "region": "qc"},
    ("mondialisation", "globalisation"): {"term": "globalisation"},
    ("écologiste", "environnementaliste"): {"term": "environnementaliste"},
    ("écologiste", "écologue"): {"term": "écologue"},
    ("généraliste", "omnipraticien"): {"term": "omnipraticien"},
    ("marketing", "mercatique"): {"term": "mercatique"},
    ("quotidiennement", "journellement"): {"term": "journellement"},
    ("belle-fille", "bru"): {"term": "bru"},
    ("saoudien", "saoudite"): {"term": "saoudite"},
    ("webcam", "webcaméra"): {"term": "webcaméra", "region": "qc"},
    ("milkshake", "lait frappé"): {"term": "lait frappé", "region": "qc"},
    ("polystyrène", "styromousse"): {"term": "styromousse", "region": "qc"},
    ("baby-foot", "soccer de table"): {"term": "soccer de table", "region": "qc"},
    ("visionnage", "visionnement"): {"term": "visionnement", "region": "qc"},
    ("taille-crayon", "aiguise-crayon"): {"term": "aiguise-crayon", "region": "qc"},
    ("luciole", "mouche à feu"): {"term": "mouche à feu", "region": "qc"},
    ("camionneur", "truckeur"): {"term": "truckeur", "register": "familier", "region": "qc"},
    ("pin's", "épinglette"): {"term": "épinglette", "region": "qc"},
    ("urgentiste", "urgentologue"): {"term": "urgentologue", "region": "qc"},
    ("crumble", "croustade"): {"term": "croustade", "region": "qc"},
    ("spam", "pourriel"): {"term": "pourriel", "region": "qc"},
    ("blatte", "coquerelle"): {"term": "coquerelle", "region": "qc"},
    ("poisson-chat", "barbue"): {"term": "barbue", "region": "qc"},
    ("rouge-gorge", "merle d'Amérique"): {"term": "merle d'Amérique", "region": "qc"},
    ("motoneige", "Ski-Doo"): {"term": "Ski-Doo", "register": "familier", "region": "qc"},
    # A1 to B2 cards: near misses a typed answer would pass (« policier » for « police »), other parts of
    # speech, and words only Québec uses, which get their label.
    ("savoir", "connaître"): None,
    ("police", "flic"): None,
    ("police", "gendarme"): None,
    ("police", "keuf"): None,
    ("police", "policier"): None,
    ("déjeuner", "grand déjeuner"): None,
    ("dame", "lady"): None,
    ("madame", "lady"): None,
    ("souvenir", "rappeler"): {"term": "se rappeler"},
    ("tee-shirt", "chandail"): None,
    ("pigeon", "colombe"): None,
    ("haricot", "fève"): {"term": "fève", "region": "qc"},
    ("timide", "gêné"): {"term": "gêné", "region": "qc"},
    ("voiture", "char"): {"term": "char", "register": "familier", "region": "qc"},
    ("réveil", "cadran"): {"term": "cadran", "register": "familier", "region": "qc"},
    ("maïs", "blé d'Inde"): {"term": "blé d'Inde", "region": "qc"},
    ("dentifrice", "pâte à dents"): {"term": "pâte à dents", "region": "qc"},
    ("traiter", "qualifier"): None,
    ("traiter", "taxer"): None,
    ("livrer", "emmener"): None,
    ("livrer", "transporter"): None,
    ("livrer", "déposer"): None,
    ("balancer", "dénoncer"): None,
    ("dénoncer", "balancer"): None,
    ("serrer", "appréhender"): None,
    ("serrer", "arrêter"): None,
    ("audience", "attention"): None,
    ("audience", "entretien"): None,
    ("audience", "séance"): None,
    ("pitié", "merci"): None,
    ("prononcer", "dire"): None,
    ("rang", "caste"): None,
    ("rang", "classe"): None,
    ("rang", "place"): None,
    ("ivre", "parti"): None,
    ("cible", "mouche"): None,
    ("remuer", "retourner"): None,
    ("remuer", "émouvoir"): None,
    ("franc", "libre"): None,
    ("religion", "dévotion"): None,
    ("civil", "courtois"): None,
    ("civil", "poli"): None,
    ("structure", "ordre"): None,
    ("structure", "anarchie"): None,
    ("structure", "chaos"): None,
    ("asile", "retraite"): None,
    ("pénis", "membre"): None,
    ("interpréter", "traduire"): None,
    ("cité", "citoyenneté"): None,
    ("frangin", "camarade"): None,
    ("frangin", "copain"): None,
    ("seau", "chaudière"): {"term": "chaudière", "region": "qc"},
    ("paysage", "campagne"): None,
    ("gêné", "timide"): None,
    ("gel", "givre"): None,
    ("comique", "comédie"): None,
    ("glacier", "bar laitier"): None,
    ("incorrect", "impropre"): None,
    ("laverie", "buanderie"): {"term": "buanderie", "region": "qc"},
    ("élémentaire", "trivial"): None,
    ("épais", "stupide"): None,
    ("épais", "gros"): None,
    ("jument", "cavale"): None,
    ("conquérir", "capturer"): None,
    ("conquérir", "prendre"): None,
    ("concept", "idée"): None,
    ("bon", "billet"): None,
    ("mets", "plat"): None,
    ("troupe", "bande"): None,
    ("torturer", "tourmenter"): None,
    ("tourmenter", "torturer"): None,
    ("taule", "emprisonnement"): None,
    ("taule", "geôle"): None,
    ("mal", "méchant"): None,
    ("mal", "vilain"): None,
    ("observation", "respect"): None,
    ("bazar", "foire"): None,
    ("bazar", "marché"): None,
    ("appât", "leurre"): None,
    ("partant", "chaud"): None,
    ("requérir", "avoir besoin"): None,
    ("requérir", "demander"): None,
    ("pelle", "patin"): None,
    ("écrit", "écriture"): None,
    ("crack", "as"): None,
    ("franc", "balle"): None,
    ("patrie", "pays"): None,
    ("reprise", "fois"): None,
    ("reprise", "relance"): None,
    ("lointain", "absent"): None,
    ("lointain", "détaché"): None,
    ("banquier", "financier"): None,
    ("démontrer", "témoigner"): None,
    ("casse", "grabuge"): None,
    ("transaction", "compromis"): None,
    ("transaction", "concession"): None,
    ("bannir", "exiler"): None,
    ("large", "largeur"): None,
    ("parcours", "trajet"): None,
    ("principal", "directeur"): None,
    ("diversion", "passe-temps"): None,
    ("diversion", "divertissement"): None,
    ("divertissement", "diversion"): None,
    ("remords", "regret"): None,
    ("avatar", "aléa"): None,
    ("avatar", "bouleversement"): None,
    ("terrestre", "mondain"): None,
    ("terrestre", "terrien"): None,
    ("gifler", "claquer"): None,
    ("préciser", "éclairer"): None,
    ("tank", "réservoir"): None,
    ("arbitre", "juge"): None,
    ("pousse", "jet"): None,
    ("cerner", "appréhender"): None,
    ("exploit", "performance"): None,
    ("signification", "définition"): None,
    ("contexte", "environnement"): None,
    ("pitoyable", "minable"): None,
    ("gamme", "échelle"): None,
    ("échelle", "gamme"): None,
    ("soccer", "football"): {"term": "football", "region": "fr"},
    ("choper", "aller chercher"): None,
    ("race", "espèce"): None,
    ("réfrigérateur", "frigidaire"): {"term": "frigidaire", "register": "familier"},
    ("porno", "film de cul"): None,
    ("porno", "film de boules"): None,
    ("porno", "film cochon"): {"term": "film cochon", "register": "familier"},
    ("naze", "nul de chez nul"): None,
    ("frayeur", "crainte"): None,
    ("compréhension", "entendement"): None,
    ("écurie", "porcherie"): None,
    ("tampon", "timbre"): None,
    ("tampon", "bouchon"): None,
    ("tampon", "tape"): None,
    ("satisfaction", "plaisir"): None,
    ("standard", "normal"): None,
    ("halluciner", "tomber des nues"): None,
    ("sommer", "convoquer"): None,
    ("sélection", "choix"): None,
    ("aire", "superficie"): None,
    ("rival", "adverse"): None,
    ("insensible", "imperceptible"): None,
    ("grade", "degré"): None,
    ("malchance", "manque de bol"): None,
    ("composition", "dissertation"): None,
    ("composition", "œuvre"): None,
    ("composition", "essai"): None,
    ("porteur", "florissant"): None,
    ("notamment", "entre autres"): None,
    ("caca", "matière fécale"): None,
    ("utérus", "matrice"): None,
    ("pointu", "piquant"): None,
    ("pointu", "tranchant"): None,
    ("batteur", "fouet"): None,
    ("garderie", "centre de la petite enfance"): {"term": "centre de la petite enfance", "region": "qc"},
    ("dévouer", "consacrer"): None,
    ("costaud", "puissant"): None,
    ("costaud", "solide"): None,
    ("vraiment", "absolument"): None,
    ("vraiment", "totalement"): None,
    ("arrêter", "appréhender"): None,
    ("mourir", "clamser"): None,
    ("manger", "engloutir"): None,
    ("manger", "avaler"): None,
    ("aujourd'hui", "maintenant"): None,
    ("continuer", "prolonger"): None,
    ("sauver", "préserver"): None,
    ("écrire", "composer"): None,
    ("écrire", "griffonner"): None,
    ("toucher", "gagner"): None,
    ("propre", "spécifique"): None,
    ("prison", "emprisonnement"): None,
    ("prison", "geôle"): None,
    ("drôle", "désopilant"): None,
    ("force", "pouvoir"): None,
    ("café", "noir"): None,
    ("attraper", "piéger"): None,
    ("attraper", "prendre"): None,
    ("sens", "perception"): None,
    ("sens", "sensation"): None,
    ("scène", "plateau"): None,
    ("magnifique", "extraordinaire"): None,
    ("magnifique", "formidable"): None,
    ("est", "levant"): None,
    ("signifier", "indiquer"): None,
    ("faim", "appétit"): None,
    ("tenter", "entreprendre"): None,
    ("souffrir", "tolérer"): None,
    ("rêver", "songer"): None,
    ("songer", "rêver"): None,
    ("parole", "assurance"): None,
    ("but", "dessein"): None,
    ("signe", "trace"): None,
    ("signe", "indice"): None,
    ("bosser", "réviser"): None,
    ("image", "métaphore"): None,
    ("image", "reflet"): None,
    ("image", "symbole"): None,
    ("peau", "épiderme"): None,
    ("mer", "océan"): None,
    ("océan", "mer"): None,
    ("conversation", "bavardage"): None,
    ("conversation", "causerie"): None,
    ("mensonge", "tromperie"): None,
    ("glace", "vitre"): None,
    ("réalité", "vérité"): None,
    ("sortie", "édition"): None,
    ("finalement", "à la longue"): None,
    ("méchant", "mauvais"): None,
    ("enregistrer", "filmer"): None,
    ("joie", "entrain"): None,
    ("également", "en plus"): None,
    ("criminel", "contrevenant"): None,
    ("criminel", "escroc"): None,
    ("fesse", "arrière-train"): None,
    ("effrayer", "horrifier"): None,
    ("univers", "monde"): None,
    ("style", "façon"): None,
    ("pointer", "arriver"): None,
    ("violence", "force"): None,
    ("discussion", "chamaillerie"): None,
    ("peinture", "couleur"): None,
    ("témoigner", "démontrer"): None,
    ("désir", "aspiration"): None,
    ("manteau", "pardessus"): None,
    ("vomir", "rejeter"): None,
    ("brave", "bon"): None,
    ("épuiser", "tarir"): None,
    ("religion", "foi"): None,
    ("amoureux", "conjoint"): None,
    ("immense", "incommensurable"): None,
    ("invisible", "caché"): None,
    ("caché", "invisible"): None,
    ("regret", "repentir"): None,
    ("pratique", "appliqué"): None,
    ("pratique", "concret"): None,
    ("structure", "agencement"): None,
    ("structure", "disposition"): None,
    ("salir", "ternir"): None,
    ("splendide", "formidable"): None,
    ("dominer", "supplanter"): None,
    ("dominer", "assujettir"): None,
    ("achat", "course"): None,
    ("sobre", "modeste"): None,
    ("maillot", "tricot"): None,
    ("cow-boy", "vacher"): None,
    ("doux", "doucement"): None,
    ("boxe", "pugilat"): None,
    ("mâle", "viril"): None,
    ("diabolique", "satané"): None,
    ("honnêteté", "candeur"): None,
    ("vainqueur", "conquérant"): None,
    ("égarer", "tromper"): None,
    ("alimenter", "sustenter"): None,
    ("réglo", "réglementaire"): None,
    ("nécessiter", "avoir besoin de"): None,
    ("autorisé", "fondé"): None,
    ("autorisé", "légitime"): None,
    ("fatigue", "épuisement"): None,
    ("politesse", "gentillesse"): None,
    ("redémarrer", "réinitialiser"): None,
    ("dépanner", "avancer"): None,
    ("sauvegarder", "conserver"): None,
    ("anniversaire", "fête"): {"term": "fête", "region": "qc"},
    ("meuble", "immeuble"): None,
    ("entier", "brisé"): None,
    ("entier", "rompu"): None,
    ("conducteur", "isolant"): None,
    ("pratique", "spéculatif"): None,
    ("sourd", "sonore"): None,
    ("sonore", "sourd"): None,
    ("abaisser", "glorifier"): None,
    ("vif", "en vie"): None,
    # Near misses and words from another sense on everyday cards.
    ("bon", "bien"): None,
    ("troisième", "tiers"): None,
    ("grand", "gros"): None,
    ("gentil", "mignon"): None,
    ("manger", "dévorer"): None,
    ("réponse", "riposte"): None,
    ("animal", "bestiole"): None,
    ("pièce", "part"): None,
    ("sauver", "sauvegarder"): None,
    ("vieux", "mon vieux"): None,
    ("dame", "madame"): None,
    ("madame", "dame"): None,
    ("lady", "madame"): None,
    ("propriété", "attribut"): None,
    ("propriété", "trait"): None,
    ("lourd", "pénible"): None,
    ("lourd", "relou"): None,
    ("courrier", "poste"): None,
    ("classique", "musique classique"): None,
    ("grec", "grec ancien"): None,
    ("grec", "grec moderne"): None,
    ("vanille", "gousse de vanille"): None,
    ("boxe", "le noble art"): None,
    ("menuisier", "charpentier"): None,
    ("abeille", "mouche à miel"): None,
    ("parking", "aire de parcage"): None,
    ("bouche", "clapet"): None,
    ("prêt", "emprunt"): None,
    ("emprunt", "prêt"): None,
    ("amant", "amoureux"): None,
    ("parti", "ivre"): None,
    ("parti", "saoul"): None,
    ("équilibre", "balance"): None,
    ("mécontent", "malheureux"): None,
    ("numérique", "digital"): None,
    ("père", "fils"): None,
    ("fils", "père"): None,
    ("beau-fils", "beau-père"): None,
    ("chance", "adversité"): None,
    ("entier", "décimal"): None,
    ("lever", "s'abaisser"): None,
    ("allumer", "s'éteindre"): None,
    ("encourager", "se décourager"): None,
    ("taire", "répliquer"): None,
    ("communauté", "individu"): None,
    ("portrait", "paysage"): None,
    ("paysage", "portrait"): None,
    ("moderne", "passé"): None,
    ("malchanceux", "fortuné"): None,
    ("vraiment", "carrément"): {"term": "réellement"},
    ("gentil", "beau"): {"term": "aimable"},
    ("envie", "convoitise"): {"term": "désir"},
    ("part", "partie"): {"term": "portion"},
    ("vérifier", "confirmer"): {"term": "contrôler"},
    ("dépêcher", "hâter"): {"term": "se hâter"},
    ("dépêcher", "presser"): {"term": "se presser"},
    ("ressentir", "se sentir"): {"term": "éprouver"},
    ("pourrir", "décomposer"): {"term": "se décomposer"},
    ("chausson", "savate"): {"term": "pantoufle"},
    ("ami", "adversaire"): {"term": "ennemi"},
    ("continuer", "terminer"): {"term": "arrêter"},
    ("terminer", "continuer"): {"term": "commencer"},
    ("affaire", "scandale"): None,
    ("juste", "rien de plus"): None,
    ("suivre", "mener"): {"term": "précéder"},
    ("droit", "interdiction"): {"term": "devoir"},
    ("doucement", "durement"): {"term": "brusquement"},
    # Said in Québec, where the card gives the word of both regions or of France.
    ("déjeuner", "dîner"): {"term": "dîner", "region": "qc"},
    ("chaussette", "bas"): {"term": "bas", "region": "qc"},
    ("pastèque", "melon d'eau"): {"term": "melon d'eau", "region": "qc"},
    ("parking", "stationnement"): {"term": "stationnement", "region": "qc"},
    # Informal, though the word has no card or one that shows another sense first.
    ("mourir", "casser sa pipe"): {"term": "casser sa pipe", "register": "familier", "region": "fr"},
    ("mourir", "crever"): {"term": "crever", "register": "familier"},
    ("café", "petit noir"): {"term": "petit noir", "register": "familier"},
    ("coucher", "se pieuter"): None,
    ("filer", "se tailler"): {"term": "se tailler", "register": "familier", "region": "fr"},
    ("filer", "se barrer"): {"term": "se barrer", "register": "familier", "region": "fr"},
    ("filer", "se casser"): {"term": "se casser", "register": "familier"},
    ("impressionner", "en boucher un coin"): {"term": "en boucher un coin", "register": "familier"},
    ("débrouiller", "se dépatouiller"): {"term": "se dépatouiller", "register": "familier"},
    ("sourd", "dur de la feuille"): {"term": "dur de la feuille", "register": "familier", "region": "fr"},
    ("rougir", "piquer un fard"): {"term": "piquer un fard", "register": "familier", "region": "fr"},
    ("agacer", "casser les pieds"): {"term": "casser les pieds", "register": "familier"},
    ("embrouiller", "se prendre les pieds dans le tapis"): None,
    ("embrouiller", "s'emmêler les crayons"): None,
    ("embrouiller", "s'emmêler les pinceaux"): None,
    ("original", "drôle d'oiseau"): {"term": "drôle d'oiseau", "register": "familier"},
    ("fauché", "sans le sou"): {"term": "sans le sou"},
    ("chaussure", "pompe"): {"term": "pompe", "register": "familier", "region": "fr"},
    ("préservatif", "capote"): {"term": "capote", "register": "familier"},
    ("préservatif", "capote anglaise"): {"term": "capote anglaise", "register": "familier"},
    ("rigoler", "se marrer"): {"term": "se marrer", "register": "familier"},
    ("mobile", "téléphone cellulaire"): {"term": "téléphone cellulaire", "region": "qc"},
    # « Gomme » alone opens the eraser, so the card of the gum is named.
    ("chewing-gum", "gomme"): {"term": "gomme à mâcher", "region": "qc", "card": "gomme"},
    ("chewing-gum", "gomme à mâcher"): {"term": "gomme à mâcher", "region": "qc", "card": "gomme"},
    # The other region's word is one meaning of a card without a region.
    ("bâtiment", "bâtisse"): {"term": "bâtisse", "region": "qc"},
    ("bobine", "trombine"): {"term": "trombine", "register": "familier", "region": "fr"},
    ("sans-abri", "SDF"): {"term": "SDF", "region": "fr"},
    ("sursauter", "faire le saut"): {"term": "faire le saut", "register": "familier", "region": "qc", "card": "qc-faire-le-saut"},
    ("trébucher", "s'enfarger"): {"term": "s'enfarger", "register": "familier", "region": "qc", "card": "qc-s-enfarger"},
    ("portemanteau", "patère"): {"term": "patère", "region": "qc"},
    ("camisole", "débardeur"): {"term": "débardeur", "region": "fr"},
    ("camping-car", "motorisé"): {"term": "motorisé", "region": "qc", "card": "lx-motorise-adj"},
    ("motorisé", "camping-car"): {"term": "camping-car", "region": "fr", "card": "lx-camping-car-noun"},
    ("cabillaud", "morue"): {"term": "morue", "region": "qc"},
    ("catch", "lutte"): {"term": "lutte", "region": "qc"},
    ("citronnade", "limonade"): {"term": "limonade", "region": "qc"},
    ("crèche", "garderie"): {"term": "garderie", "region": "qc"},
    ("garderie", "crèche"): {"term": "crèche", "region": "fr"},
    ("hypothèque", "prêt immobilier"): {"term": "prêt immobilier", "region": "fr"},
    ("mixeur", "mélangeur"): {"term": "mélangeur", "region": "qc"},
    ("monospace", "fourgonnette"): {"term": "fourgonnette", "region": "qc"},
    ("porridge", "gruau"): {"term": "gruau", "region": "qc"},
    ("pressing", "nettoyeur"): {"term": "nettoyeur", "region": "qc"},
    ("serpillière", "vadrouille"): {"term": "vadrouille", "region": "qc"},
    ("suçon", "sucette"): {"term": "sucette", "region": "fr"},
    ("yard", "verge"): {"term": "verge", "region": "qc"},
    ("puzzle", "casse-tête"): {"term": "casse-tête", "region": "qc"},
    ("peluche", "toutou"): {"term": "toutou", "region": "qc"},
    ("chasse-neige", "charrue"): {"term": "charrue", "region": "qc"},
    ("cache-cache", "cachette"): {"term": "cachette", "region": "qc"},
    ("semestre", "session"): {"term": "session", "region": "qc"},
    ("télécommande", "manette"): {"term": "manette", "region": "qc"},
    ("redoubler", "doubler"): {"term": "doubler", "region": "qc"},
    ("verrouiller", "barrer"): {"term": "barrer", "register": "familier", "region": "qc"},
    ("ordure", "vidanges"): {"term": "vidanges", "card": "lx-vidange-noun", "register": "familier", "region": "qc"},
    ("betterave", "bette"): {"term": "bette", "region": "qc"},
    ("landau", "carrosse"): {"term": "carrosse", "register": "familier", "region": "qc"},
    ("poussette", "carrosse"): {"term": "carrosse", "register": "familier", "region": "qc"},
    ("casier", "case"): {"term": "case", "region": "qc"},
    ("toboggan", "glissade"): {"term": "glissade", "region": "qc"},
    ("caravane", "roulotte"): {"term": "roulotte", "region": "qc"},
    ("palet", "rondelle"): {"term": "rondelle", "region": "qc"},
    ("autocollant", "collant"): {"term": "collant", "region": "qc"},
    ("cintre", "support"): {"term": "support", "region": "qc"},
    ("pierre", "roche"): {"term": "roche", "region": "qc"},
    ("placard", "garde-robe"): {"term": "garde-robe", "region": "qc"},
    ("poivron", "piment"): {"term": "piment", "region": "qc"},
    ("batte", "bâton"): {"term": "bâton", "region": "qc"},
    # The card's own word, as its title has it.
    ("ciseau", "ciseaux"): None,
    ("water", "waters"): None,
    # One of these is singular: « un habit », « un ciseau » (a chisel).
    ("burin", "ciseau"): {"term": "ciseau"},
    ("costume", "habit"): {"term": "habit", "region": "qc"},
    ("plateau", "cabaret"): {"term": "cabaret", "region": "qc"},
    ("profond", "creux"): {"term": "creux", "region": "qc"},
    ("sans-abri", "itinérant"): {"term": "itinérant", "card": "lx-itinerant-adj", "region": "qc"},
    ("grillon", "criquet"): {"term": "criquet", "region": "qc"},
    ("cerf", "chevreuil"): {"term": "chevreuil", "region": "qc"},
    ("pagaie", "aviron"): {"term": "aviron", "region": "qc"},
    ("clairière", "éclaircie"): {"term": "éclaircie", "region": "qc"},
    ("déballer", "développer"): {"term": "développer", "region": "qc"},
    ("vomir", "renvoyer"): {"term": "renvoyer", "register": "familier", "region": "qc"},
    ("vêtement", "linge"): {"term": "linge", "region": "qc"},
    ("distrait", "lunatique"): {"term": "lunatique", "region": "qc"},
    ("dispute", "chicane"): {"term": "chicane", "region": "qc"},
    ("match", "joute"): {"term": "joute", "region": "qc"},
    ("strike", "abat"): {"term": "abat", "region": "qc"},
    ("fête", "party"): {"term": "party", "region": "qc"},
    ("teinturier", "nettoyeur"): {"term": "nettoyeur", "region": "qc"},
    ("donut", "beigne"): {"term": "beigne", "region": "qc"},
    ("master", "maîtrise"): {"term": "maîtrise", "region": "qc"},
    ("agrafe", "broche"): {"term": "broche", "region": "qc"},
    ("caddie", "panier"): {"term": "panier", "region": "qc"},
    ("mille", "mile"): {"term": "mile", "region": "fr"},
    # The word's own card is labelled for another sense (a car, basketball).
    ("tank", "char"): {"term": "char"},
    ("espadrille", "basket"): {"term": "basket", "region": "fr", "card": "tp-baskets"},
    # Informal in the sense the card means, though the word has a neutral card, one of another kind, or none.
    ("fou", "débile"): None,
    ("fou", "malade"): {"term": "malade", "register": "familier"},
    ("imbécile", "andouille"): {"term": "andouille", "register": "familier"},
    ("faim", "fringale"): {"term": "fringale", "register": "familier"},
    ("choper", "piquer"): {"term": "piquer", "register": "familier"},
    ("ivre", "bourré"): {"term": "bourré", "register": "familier", "region": "fr"},
    ("saoul", "beurré"): {"term": "beurré", "register": "familier", "region": "fr"},
    ("saoul", "bourré"): {"term": "bourré", "register": "familier", "region": "fr"},
    ("bourré", "beurré"): {"term": "beurré", "register": "familier", "region": "fr"},
    ("beurré", "bourré"): {"term": "bourré", "register": "familier", "region": "fr"},
    ("insupportable", "imbuvable"): {"term": "imbuvable", "register": "familier"},
    ("drôlement", "rudement"): {"term": "rudement", "register": "familier"},
    ("rudement", "drôlement"): {"term": "drôlement", "register": "familier"},
    ("parapluie", "pépin"): {"term": "pépin", "register": "familier", "region": "fr"},
    ("pétard", "joint"): None,
    ("barbant", "rasoir"): {"term": "rasoir", "register": "familier", "region": "fr"},
    ("trucider", "descendre"): {"term": "descendre", "register": "familier"},
    ("trucider", "refroidir"): {"term": "refroidir", "register": "familier"},
    ("vétérinaire", "véto"): {"term": "véto", "register": "familier"},
    ("surveillant", "pion"): {"term": "pion", "register": "familier", "region": "fr"},
    ("reluquer", "mater"): {"term": "mater", "register": "familier"},
    ("enflure", "raclure"): {"term": "raclure", "register": "familier"},
    ("méchamment", "salement"): None,
    ("pif", "tarin"): {"term": "tarin", "register": "familier", "region": "fr"},
    ("dégueuler", "gerber"): {"term": "gerber", "register": "familier", "region": "fr"},
    ("vanner", "chambrer"): {"term": "chambrer", "register": "familier"},
    ("plumard", "pieu"): {"term": "pieu", "register": "familier", "region": "fr"},
    ("empoté", "cloche"): {"term": "cloche", "register": "familier"},
    ("trucider", "buter"): {"term": "buter", "register": "familier"},
    ("chourer", "piquer"): {"term": "piquer", "register": "familier"},
    ("déjanté", "fêlé"): {"term": "fêlé", "register": "familier"},
    ("escamoter", "piquer"): None,
    ("bagnole", "caisse"): {"term": "caisse", "register": "familier", "region": "fr"},
    ("mec", "type"): {"term": "type", "register": "familier"},
    ("novice", "bleu"): {"term": "bleu", "register": "familier", "region": "fr"},
    ("bordel", "bazar"): {"term": "bazar", "register": "familier"},
    ("coltiner", "se taper"): {"term": "se taper", "register": "familier"},
    ("coltiner", "se farcir"): {"term": "se farcir", "register": "familier"},
    ("gars", "type"): {"term": "type", "register": "familier"},
    ("rappliquer", "se ramener"): {"term": "se ramener", "register": "familier"},
    ("faramineux", "mirobolant"): {"term": "mirobolant", "register": "familier"},
    ("gnangnan", "cucul la praline"): {"term": "cucul la praline", "register": "familier", "region": "fr"},
    ("cucul", "cucul la praline"): {"term": "cucul la praline", "register": "familier", "region": "fr"},
    ("frère", "frérot"): {"term": "frérot", "register": "familier"},
    ("frangin", "frérot"): {"term": "frérot", "register": "familier"},
    ("pagaille", "bazar"): {"term": "bazar", "register": "familier"},
    ("remue-ménage", "bazar"): {"term": "bazar", "register": "familier"},
    ("dérouillée", "dégelée"): {"term": "dégelée", "register": "familier"},
    ("esbroufe", "épate"): {"term": "épate", "register": "familier"},
    ("enquiquiner", "casser les pieds"): {"term": "casser les pieds", "register": "familier"},
    ("cafteur", "balance"): {"term": "balance", "register": "familier", "region": "fr"},
    ("mouchard", "cafard"): {"term": "cafard", "register": "familier", "region": "fr"},
    ("fesse", "fessier"): {"term": "fessier", "register": "familier"},
    ("naze", "pourri"): {"term": "pourri", "register": "familier"},
    ("grouiller", "magner"): {"term": "se magner", "register": "familier", "region": "fr"},
    # Neutral in the sense the card means (swollen, to babble, a crook, a bicycle), or everywhere (a Walkman).
    ("enflé", "gonflé"): {"term": "gonflé"},
    ("dégonflé", "gonflé"): {"term": "gonflé"},
    ("babiller", "jaser"): {"term": "jaser"},
    ("escroc", "filou"): {"term": "filou"},
    ("baladeur", "walkman"): {"term": "walkman"},
    ("bicyclette", "vélo"): {"term": "vélo"},
    # More near misses, and words no dictionary has in that sense.
    ("têtu", "borné"): {"term": "obstiné"},
    ("voisin", "proche"): None,
    ("autocar", "autobus voyageur"): None,
    ("déjeuner", "lunch"): None,
    ("allumer", "faire démarrer"): None,
    ("démodé", "rétro"): None,
    ("frayeur", "hantise"): None,
    ("mouchard", "judas"): None,
    ("gaga", "foufou"): None,
    ("gaga", "neuneu"): None,
    ("lady", "dame"): None,
    ("enflé", "enfle"): None,
    # The reflexive verb's synonym (« se barrer »), which can't stand for the card's own word.
    ("barrer", "se casser"): None,
    ("barrer", "se tirer"): None,
    ("tailler", "se barrer"): None,
    ("tailler", "se casser"): None,
    ("pointer", "se ramener"): None,
    ("pointer", "ramener sa fraise"): None,
    # Near misses, or synonyms of a side sense only.
    # In France a gang is a band of criminals; only Québec's « une gang » is a group of friends.
    ("bande", "gang"): None,
    ("comique", "bouffon"): None,
    ("criminel", "délinquant"): None,
    ("poète", "rêveur"): None,
    ("infection", "puanteur"): None,
    ("infection", "pestilence"): None,
    ("poignée", "poignée de main"): None,
    ("sein", "poitrine"): None,
    ("sacoche", "sac à main"): None,
    ("gaffe", "couac"): None,
    ("dissertation", "essai"): None,
    ("reproduire", "régénérer"): None,
    ("aube", "lever du soleil"): None,
    ("entrepôt", "magasin"): None,
    ("malchanceux", "heureux"): None,
    # In Québec, « football » is the American or Canadian game.
    ("phoque", "loup marin"): {"term": "loup-marin", "region": "qc"},
    ("phoque", "loup-marin"): {"term": "loup-marin", "region": "qc"},
    # Informal in this sense, though the word's own card has no label.
    ("discothèque", "boîte"): {"term": "boîte", "register": "familier"},
    # Words for a wider, narrower, or different thing than the one the B2 to C2 card shows, or that
    # don't fit where it does (tools/frequency_fixes.tsv has the meanings).
    ("adéquat", "bon"): None,
    ("adéquat", "propre"): None,
    ("aléatoire", "éventuel"): None,
    ("aloyau", "faux-filet"): None,
    ("faux-filet", "aloyau"): None,
    ("amphi", "auditoire"): None,
    ("amphithéâtre", "auditoire"): None,
    ("anodin", "faible"): None,
    ("anémone", "anémone de mer"): None,
    ("apartheid", "ségrégationnisme"): None,
    ("apartheid", "séparation"): None,
    ("ardu", "escarpé"): None,
    ("attrape", "piège"): None,
    ("avare", "grigou"): {"term": "radin", "register": "familier"},
    ("avare", "harpagon"): None,
    ("avare", "picsou"): None,
    ("aveuglément", "au hasard"): None,
    ("aveuglément", "à tâtons"): None,
    ("aveuglement", "cécité"): None,
    ("binôme", "condisciple"): None,
    ("bric-à-brac", "débarras"): None,
    ("débarras", "bric-à-brac"): None,
    ("bénéficier", "profiter à quelqu'un"): {"term": "profiter à"},
    ("caméléon", "protée"): None,
    ("calepin", "cahier"): None,
    ("chorus", "chœur"): None,
    ("cirage", "astiquage"): None,
    ("cirage", "encaustiquage"): None,
    ("combustible", "incombustible"): None,
    ("couver", "câliner"): None,
    ("couver", "chérir"): None,
    ("cuvée", "millésime"): None,
    ("cylindre", "barillet"): None,
    ("débrider", "dételer"): None,
    ("dépuceler", "désillusionner"): None,
    ("dépuceler", "désabuser"): None,
    ("dévêtir", "se déshabiller"): None,
    ("dévêtir", "enlever ses vêtements"): None,
    ("dévêtir", "s'habiller"): None,
    ("dévêtir", "mettre ses vêtements"): None,
    ("discipliner", "pénaliser"): None,
    ("discipliner", "punir"): None,
    ("discipliner", "sanctionner"): None,
    ("dissonance", "assonance"): None,
    ("dûment", "justement"): None,
    ("dûment", "légitimement"): None,
    ("dûment", "à juste titre"): None,
    ("engouffrer", "précipiter"): {"term": "engloutir"},
    ("empresser", "hâter"): {"term": "se hâter"},
    ("hâter", "empresser"): {"term": "accélérer"},
    ("envoûter", "féticher"): None,
    ("érudit", "instruit"): None,
    ("éterniser", "immortaliser"): None,
    ("expirer", "périmer"): {"term": "se périmer"},
    ("faisan", "coq faisan"): None,
    ("faisan", "faisan mâle"): None,
    ("faisan", "mâle du faisan"): None,
    ("flyer", "affiche"): {"term": "prospectus"},
    ("fortuné", "installé"): None,
    ("fortuné", "dépourvu"): None,
    ("froideur", "froidure"): None,
    ("fripe", "chiffon"): None,
    ("gagne-pain", "soutien de famille"): None,
    ("géniteur", "mère"): None,
    ("hallucinogène", "hallucinatoire"): None,
    ("hameau", "bourgade"): None,
    ("hameau", "village"): None,
    ("hébreu", "hébraïque"): None,
    ("hippique", "équin"): {"term": "équestre"},
    ("inconsidéré", "considéré"): {"term": "réfléchi"},
    ("incurable", "inopérable"): None,
    ("inopérable", "incurable"): None,
    ("indigent", "très pauvre"): None,
    ("individuellement", "singulièrement"): None,
    ("inodore", "insipide"): None,
    ("inodore", "plat"): None,
    ("jalon", "commencement"): None,
    ("lointain", "présent"): None,
    ("luciole", "bête à feu"): None,
    ("madeleine", "madeleine de Proust"): None,
    ("malencontreux", "malchanceux"): None,
    ("marginal", "reclus"): None,
    ("mastodonte", "mammouth"): None,
    ("médication", "médicament"): None,
    ("mire", "guidon"): None,
    ("militant", "supporter"): None,
    ("militant", "supporteur"): None,
    ("monte", "saison des amours"): None,
    ("nerveusement", "énergiquement"): None,
    ("non-sens", "contresens"): None,
    ("nouveau", "vieux"): {"term": "ancien"},
    ("obésité", "embonpoint"): None,
    ("obésité", "surpoids"): None,
    ("offensif", "inoffensif"): {"term": "défensif"},
    ("œuvrer", "opérer"): None,
    ("orthographier", "épeler"): None,
    ("patauger", "s'ébattre"): None,
    ("pistolet", "canon"): None,
    ("pistolet", "fusil"): None,
    ("relooker", "refaire"): None,
    ("rouget", "grondin"): None,
    ("round", "tour"): {"term": "reprise"},
    ("soluble", "résoluble"): None,
    ("sortant", "démissionnaire"): None,
    ("sponsor", "caution"): None,
    ("ténu", "élancé"): None,
    ("tenant", "aboutissants"): None,
    ("testamentaire", "intestat"): None,
    ("topo", "croquis"): None,
    ("topo", "dessin"): None,
    ("topo", "plan"): {"term": "exposé"},
    ("topo", "résumé de la situation"): {"term": "laïus", "register": "familier"},
    ("flingue", "canon"): None,
    ("soude", "soude brûlée"): None,
    ("vacher", "cow-boy"): {"term": "bouvier"},
    ("villa", "maison de campagne"): None,
    ("apartheid", "ségrégation"): None,
    ("aveuglément", "à l’aveugle"): None,
    ("aveuglément", "à l’aveuglette"): None,
    ("débarras", "réserve"): None,
    ("envoûter", "marabouter"): None,
    ("érudit", "intellectuel"): {"term": "lettré", "card": "lettre-adj"},
    ("élogieux", "laudateur"): {"term": "laudatif"},
    # Of the meaning the card shows first, "wealthy".
    ("fortuné", "chanceux"): {"term": "riche"},
    ("fortuné", "heureux"): {"term": "aisé"},
    ("fortuné", "malchanceux"): {"term": "pauvre"},
    ("gagne-pain", "subsistance"): None,
    ("inodore", "aromatique"): None,
    ("monte", "copulation"): {"term": "saillie"},
    ("moudre", "écraser"): {"term": "broyer"},
    # The same word with the label it carries on its own card or in the dictionaries.
    ("auto-stop", "stop"): {"term": "stop", "register": "familier", "region": "fr"},
    ("canoë", "canot"): {"term": "canot", "region": "qc"},
    ("cuite", "biture"): {"term": "biture", "register": "familier"},
    ("pruneau", "dragée"): None,
    ("vénéneux", "empoisonné"): None,
    ("vibreur", "vibrateur"): None,
    ("visionnaire", "pionnier"): None,
    ("voguer", "ramer"): None,
    ("surmené", "débordé"): None,
    ("hareng", "maquereau"): None,
    ("hareng", "proxénète"): None,
    ("éclaté", "éclaté au sol"): None,
    ("running", "espadrille"): {"term": "course à pied"},
    ("running", "tennis"): None,
    ("running", "basket"): None,
    ("cachet", "cachet d'artiste"): None,
    ("tuerie", "de la balle"): None,
    ("tuerie", "de la bombe"): None,
    ("modification", "altération"): None,
    ("perversion", "perversité"): None,
    ("perversité", "perversion"): None,
    ("blizzard", "pourga"): None,
    ("limitation", "illimitation"): None,
    ("tif", "poil"): None,
    ("alpaguer", "prendre"): None,
    ("biture", "ivresse"): None,
    ("pubère", "nubile"): None,
    ("campement", "camping"): {"term": "bivouac"},
    # B2 words: another meaning than the card's, or a label the word carries on its own card.
    ("approprier", "usurper"): {"term": "s'attribuer"},
    ("approprier", "s'attribuer"): {"term": "s'attribuer"},
    ("fabrication", "manufacture"): {"term": "production"},
    ("journalisme", "presse"): None,
    ("raccourci", "raccourci clavier"): None,
    ("télégramme", "petit bleu"): None,
    ("alimenter", "repaître"): None,
    ("baiser", "bécoter"): {"term": "bécoter", "register": "familier"},
    ("baiser", "bisou"): {"term": "bisou", "register": "familier"},
    ("cadavre", "macchabée"): {"term": "macchabée", "register": "familier"},
    ("mater", "reluquer"): {"term": "reluquer", "register": "familier"},
    ("dégoûter", "débecter"): {"term": "débecter", "register": "familier"},
    ("peste", "chipie"): {"term": "chipie", "register": "familier"},
    ("bazar", "souk"): {"term": "souk", "register": "familier", "region": "fr"},
    ("hilarant", "tordant"): {"term": "tordant", "register": "familier"},
    ("faculté", "fac"): {"term": "fac", "register": "familier"},
    ("sur-le-champ", "illico"): {"term": "illico", "register": "familier"},
    ("claque", "baffe"): {"term": "baffe", "register": "familier"},
    ("impeccable", "impec"): {"term": "impec", "register": "familier"},
    ("vomi", "gerbe"): {"term": "gerbe", "register": "familier"},
    ("cloche", "manche"): {"term": "manche", "register": "familier", "region": "fr"},
    ("niaiseux", "épais"): {"term": "épais", "register": "familier", "region": "qc"},
    # The second reading of C1.
    ("overdose", "indigestion"): None,
    ("survenir", "advenir"): {"term": "advenir", "register": "littéraire"},
    ("ragot", "qu'en-dira-t-on"): None,
    ("embarras", "souci"): {"term": "gêne"},
    ("galère", "galée"): None,
    ("devancer", "prendre de court"): {"term": "dépasser"},
    ("devancer", "coiffer sur le poteau"): None,
    ("immobilier", "pierre"): None,
    ("épatant", "impressionnant"): {"term": "formidable"},
    ("indication", "enseignement"): None,
    ("arrogance", "superbe"): {"term": "superbe", "register": "littéraire"},
    ("extrémité", "terminaison"): {"term": "bout"},
    ("crépuscule", "coucher de soleil"): None,
    ("gadget", "truc"): None,
    ("satisfaisant", "enrichissant"): None,
    ("satisfaisant", "épanouissant"): None,
    ("nourrice", "nounou"): {"term": "nounou", "register": "familier"},
    ("significatif", "signifiant"): {"term": "révélateur"},
    ("porte-parole", "représentant"): None,
    ("boussole", "compas"): None,
    ("pionnier", "devancier"): None,
    ("pionnier", "prédécesseur"): None,
    ("crypter", "déchiffrer"): {"term": "décrypter"},
    ("accélérateur", "champignon"): {"term": "champignon", "register": "familier"},
    ("bobine", "visage"): {"term": "trombine", "register": "familier"},
    ("faisable", "jouable"): {"term": "jouable", "register": "familier"},
    ("déni", "démenti"): None,
    ("abominable", "méprisable"): None,
    ("indemne", "en un seul morceau"): None,
    ("déclencheur", "stimulus"): None,
    ("entraver", "empêcher"): {"term": "gêner"},
    ("sincérité", "candeur"): None,
    ("indifférent", "désintéressé"): {"term": "détaché"},
    ("indifférent", "insouciant"): None,
    ("indifférent", "inintéressant"): None,
    ("productif", "producteur"): {"term": "fécond"},
    ("plausible", "possible"): {"term": "vraisemblable"},
    ("plausible", "probable"): None,
    ("fanatique", "intégriste"): None,
    ("canular", "tromperie"): {"term": "mystification"},
    ("démerder", "débrouiller"): {"term": "se débrouiller"},
    ("fade", "insignifiant"): {"term": "insipide"},
    ("miniature", "aperçu"): None,
    ("insuffisance", "défaut"): {"term": "manque"},
    ("accoster", "arriver"): None,
    ("farcir", "se taper"): {"term": "se taper", "register": "familier"},
    ("farcir", "se coltiner"): {"term": "se coltiner", "register": "familier", "region": "fr"},
    ("dégommer", "zigouiller"): None,
    ("minimiser", "relativiser"): None,
    ("minimiser", "minifier"): {"term": "minorer"},
    ("capricieux", "caractériel"): None,
    ("intouchable", "touchable"): {"term": "accessible"},
    ("hépatite", "inflammation du foie"): None,
    ("désinfecter", "assainir"): None,
    ("empathie", "apathie"): None,
    ("irréprochable", "reprochable"): {"term": "répréhensible"},
    ("barbant", "raseur"): None,
    ("apprivoiser", "dresser"): None,
    ("intentionnel", "inintentionnel"): {"term": "involontaire"},
    ("mamelon", "téton"): {"term": "téton", "register": "familier"},
    ("narine", "trou de nez"): {"term": "trou de nez", "register": "familier"},
    ("syphilis", "vérole"): {"term": "vérole", "register": "familier"},
    ("tuile", "accident"): {"term": "pépin", "register": "familier"},
    ("imbattable", "qui défie toute concurrence"): None,
    ("variable", "invariable"): None,
    ("éjaculer", "gicler"): None,
    ("bananer", "se tromper"): {"term": "se planter", "register": "familier"},
    ("proxénète", "maquereau"): {"term": "maquereau", "register": "familier"},
    ("plaidoyer", "plaiderie"): None,
    ("abouler", "faire péter"): {"term": "faire péter", "register": "familier"},
    ("détestable", "méprisable"): {"term": "odieux"},
    ("enivrer", "se noircir"): {"term": "griser"},
    ("sanctionner", "réprimander"): {"term": "pénaliser"},
    ("cosmétique", "maquillage"): {"term": "produit de beauté"},
    ("effroi", "peur"): {"term": "épouvante"},
    ("d'ores et déjà", "désormais"): {"term": "dès maintenant"},
    ("perçant", "térébrant"): {"term": "aigu"},
    ("trivial", "nouveau"): None,
    ("abreuver", "arroser"): {"term": "désaltérer"},
    ("pépère", "débonnaire"): {"term": "peinard", "register": "familier"},
    ("progressiste", "progressif"): None,
    ("larynx", "boîte vocale"): None,
    ("débardeur", "camisole"): {"term": "camisole", "region": "qc"},
    ("fringuer", "habiller"): {"term": "s'habiller"},
    ("converser", "entretenir"): {"term": "s'entretenir"},
    ("fret", "nolis"): {"term": "cargaison"},
    ("sous-officier", "bas-officier"): None,
    ("volatil", "évanescent"): None,
    ("imprenable", "impénétrable"): None,
    ("paradoxal", "endoxal"): None,
    ("inconscience", "attitude irresponsable"): None,
    ("intransigeant", "sévère"): {"term": "inflexible"},
    ("intransigeant", "impitoyable"): {"term": "intraitable"},
    ("sauvagerie", "caractère sauvage"): None,
    ("familiarité", "méconnaissance"): None,
    ("enquérir", "enquêter sur"): None,
    ("répercuter", "résonner"): None,
    ("répercuter", "se réverbérer"): None,
    # Everyday words beside an informal one.
    ("bichonner", "parer"): {"term": "parer"},
    ("bichonner", "pomponner"): {"term": "pomponner"},
    ("époustoufler", "impressionner"): {"term": "impressionner"},
    ("époustoufler", "étonner"): {"term": "étonner"},
    # The second reading of C2.
    ("mille-pattes", "diplopode"): {"term": "myriapode"},
    ("répondant", "repartie"): {"term": "garant"},
    ("plumage", "plumée"): None,
    ("relativiser", "minimiser"): {"term": "nuancer"},
    ("acter", "prendre en compte"): {"term": "consigner"},
    ("loquace", "disert"): {"term": "volubile"},
    ("loquace", "prolixe"): None,
    ("svelte", "large"): None,
    ("motte", "tas"): None,
    ("déshonorant", "humiliant"): {"term": "dégradant"},
    ("irascible", "susceptible"): {"term": "emporté"},
    ("loubard", "casseur"): None,
    ("disproportionné", "inapproprié"): None,
    ("caractériel", "capricieux"): None,
    ("réduit", "remise"): {"term": "cagibi"},
    ("équipée", "frasque"): {"term": "escapade"},
    ("réfractaire", "désobéissant"): {"term": "rebelle"},
    ("esbroufe", "frime"): {"term": "frime", "register": "familier"},
    ("dérouillée", "raclée"): {"term": "raclée", "register": "familier"},
    ("pelotage", "tripotage"): {"term": "tripotage", "register": "familier"},
    ("tuant", "crevant"): {"term": "crevant", "register": "familier"},
    ("prout", "pet"): {"term": "pet", "register": "familier"},
    ("pétant", "tapant"): {"term": "tapant", "register": "familier"},
    ("tocard", "ringard"): {"term": "ringard", "register": "familier", "region": "fr"},
    ("pompette", "éméché"): {"term": "éméché", "register": "familier"},
    ("rouste", "raclée"): {"term": "raclée", "register": "familier"},
    ("prolétaire", "prolétarien"): None,
    ("dièse", "hashtag"): None,
    ("dépayser", "égarer"): None,
    # Pairs seen from the other card, and words too rare to teach.
    ("impitoyable", "intransigeant"): {"term": "implacable"},
    ("néophyte", "bleu"): {"term": "bleu", "register": "familier", "region": "fr"},
    ("triomphant", "triomphateur"): {"term": "victorieux"},
    ("temporiser", "ajourner"): {"term": "atermoyer"},
    ("temporiser", "différer"): None,
    ("charpie", "bouillie"): None,
    ("caneton", "canardeau"): None,
    ("dépendance", "assuétude"): None,
    ("subtiliser", "volatiliser"): {"term": "dérober"},
    ("couver", "bichonner"): None,
    ("frayeur", "effroi"): {"term": "effroi", "register": "littéraire"},
    ("enivrer", "se soûler"): {"term": "soûler"},
    ("pirogue", "barque"): None,
    ("compétiteur", "opposant"): {"term": "rival"},
    ("galère", "bagne"): None,
    ("cocu", "cornard"): {"term": "cornard", "register": "populaire"},
    ("fêtard", "bambocheur"): {"term": "bambocheur", "register": "familier"},
    ("farfelu", "ridicule"): {"term": "extravagant"},
    # A neutral word can't answer for a slur or for a vulgar verb.
    ("squaw", "Amérindienne"): None,
    ("niquer", "faire l'amour"): None,
    ("niquer", "baiser"): {"term": "baiser", "register": "vulgaire"},
    ("niquer", "défoncer"): {"term": "défoncer", "register": "vulgaire"},
    ("masturber", "se pignoler"): None,
    # Found while the C1 cards were read for their examples.
    ("cavale", "jument"): None,
    ("déloyal", "injuste"): {"term": "malhonnête"},
    ("dérangé", "détraqué"): {"term": "détraqué", "register": "familier"},
    ("fuyard", "déserteur"): None,
    ("hit", "tube"): {"term": "tube", "register": "familier"},
    ("lamentable", "minable"): {"term": "minable", "register": "familier"},
    ("lustre", "belle lurette"): None,
    ("lustre", "plombes"): None,
    ("lustre", "éternité"): None,
    ("papoter", "tailler le bout de gras"): {"term": "tailler le bout de gras", "register": "familier"},
    ("ringard", "branché"): {"term": "branché", "register": "familier"},
    ("significatif", "important"): None,
    ("sombrer", "s'écrouler"): None,
    ("tuile", "imprévu"): None,
    ("baratiner", "draguer"): {"term": "draguer", "register": "familier"},
    ("communisme", "collectivisme"): None,
    ("couver", "cajoler"): None,
    ("dancing", "boîte de nuit"): None,
    ("dancing", "discothèque"): None,
    ("dégommer", "virer"): {"term": "virer", "register": "familier"},
    ("déserteur", "fuyard"): None,
    ("déserteur", "transfuge"): None,
    ("détaché", "lié"): None,
    ("échappement", "pot d'échappement"): None,
    ("mire", "but"): None,
    ("mire", "visée"): None,
    ("miteux", "minable"): {"term": "minable", "register": "familier"},
    ("occupant", "envahisseur"): None,
    ("ouïe", "branchie"): None,
    ("stone", "défoncé"): {"term": "défoncé", "register": "familier"},
    ("truffe", "truffe au chocolat"): None,
    ("truffe", "truffe en chocolat"): None,
    ("chaudron", "pot"): None,
    ("inédit", "inusité"): None,
    ("noircir", "s'enivrer"): None,
    ("opossum", "rat de bois"): None,
    ("paillasson", "carpette"): {"term": "tapis-brosse"},
    ("pavé", "brique"): None,
    ("pesant", "pondéreux"): None,
    ("pourparlers", "négociation"): {"term": "négociations"},
    ("pourparlers", "tractation"): {"term": "tractations"},
    ("sécuritaire", "sûr"): None,
    ("skateboard", "planche à roues"): None,
    ("talkie-walkie", "walkie-talkie"): {"term": "walkie-talkie", "region": "qc"},
    ("bourdon", "cafard"): None,
    ("luge", "luge de course"): {"term": "traîneau"},
    ("lifting", "lifting de visage"): None,
    ("dressing", "dressing room"): None,
    ("assortiment", "gamme de produits"): None,
    ("égratigner", "scratcher"): {"term": "érafler"},
    ("muer", "changer"): None,
    ("objecter", "alléguer"): None,
    ("réactif", "proactif"): None,
    ("commère", "bavard"): None,
    ("parachutiste", "parachutiste militaire"): None,
    ("dépotoir", "centre d’enfouissement"): None,
    # Found while the C2 cards were read for their examples.
    ("gazouillis", "tweet"): None,
    ("binaire", "manichéen"): None,
    ("binaire", "non-binaire"): None,
    ("fifille", "chouchoute"): None,
    ("expressément", "délibérément"): None,
    ("expressément", "clairement"): None,
    ("reclus", "ermite"): None,
    ("émasculer", "amollir"): None,
    ("cheminer", "faire son chemin"): None,
    ("bergerie", "jas"): None,
    ("loubard", "délinquant"): None,
    ("contraignant", "coercitif"): None,
    ("teinturerie", "teinturier"): None,
    ("râtelier", "denture"): None,
    ("retraire", "retirer"): None,
    ("cadi", "juge"): None,
    ("calorique", "calorifique"): None,
    ("ciboulette", "cive"): None,
    ("cocasse", "grotesque"): None,
    ("gaillard", "puissant"): None,
    ("kif-kif", "pareillement"): None,
    ("plantureux", "voluptueux"): None,
    ("revêche", "quinteux"): None,
    ("tricolore", "trichrome"): None,
    ("acabit", "style"): None,
    ("ébahi", "surpris"): {"term": "stupéfait"},
    ("maid", "soubrette"): None,
    ("refoulement", "non-refoulement"): None,
    ("croquant", "gueux"): None,
    # Words the app itself tells apart, or that fit only a later meaning of the card.
    ("gauche", "empoté"): None,
    # The doughnut and the slap are one card, so the label is written here.
    ("beignet", "beigne"): {"term": "beigne", "region": "qc"},
    ("sud", "midi"): None,
    ("midi", "sud"): None,
    ("proche", "près"): None,
    ("loin", "éloigné"): None,
    ("loin", "proche"): None,
    ("suivant", "prochain"): None,
    ("apprendre", "enseigner"): None,
    ("apprendre", "instruire"): None,
    ("gauche", "lourd"): None,
    ("gauche", "maladroit"): None,
    ("affaire", "société"): None,
    ("affaire", "entreprise"): None,
    ("souffrir", "supporter"): None,
    ("larme", "goutte"): None,
    ("soir", "soirée"): None,
    ("matinée", "matin"): None,
    ("étranger", "inconnu"): None,
    ("métier", "emploi"): None,
    ("métier", "travail"): None,
    ("station-service", "station d’essence"): {"term": "station d'essence"},
    ("instituteur", "maître d’école"): {"term": "maître d'école"},
    ("foutre", "ficher"): {"term": "ficher", "register": "familier"},
    ("turlupiner", "tracasser"): {"term": "tracasser"},
    # Only the slap.
    ("beigne", "baffe"): None,
    # Another meaning or another register than the card's.
    ("initier", "commencer"): None,
    ("initier", "démarrer"): None,
    ("initier", "terminer"): None,
    ("initier", "finir"): None,
    ("initier", "cesser"): None,
    ("gaillard", "gaillard d'avant"): None,
    ("rancunier", "rancuneux"): None,
    ("voiturier", "roulier"): None,
    ("voiturier", "charretier"): None,
    ("cadran", "réveil"): None,
    ("cadran", "réveille-matin"): None,
    ("tiare", "diadème"): None,
    # Québec's word for the wolverine, and only the informal use of « bobine » is a face.
    ("glouton", "carcajou"): {"term": "carcajou", "region": "qc"},
    ("bouille", "bobine"): {"term": "bobine", "register": "familier", "region": "fr"},
    # From a later meaning of the card or of the word, the reflexive verb of a plain one, or another
    # thing. A typed synonym counts as right, whichever meaning is asked.
    ("coucher", "aller au lit"): None,
    ("habiller", "mettre ses vêtements"): None,
    ("inquiéter", "s'en faire"): None,
    ("déshabiller", "se dévêtir"): None,
    ("déshabiller", "enlever ses vêtements"): None,
    ("faillir", "échouer"): None,
    ("métropole", "France métropolitaine"): None,
    ("fier", "orgueilleux"): None,
    ("égal", "indifférent"): None,
    ("franchement", "vraiment"): None,
    ("soupçon", "zeste"): None,
    ("vif", "vivant"): None,
    ("acompte", "arrhes"): None,
    ("joliment", "beaucoup"): None,
    ("joliment", "extrêmement"): None,
    ("brassière", "soutien-gorge"): None,
    ("tarauder", "travailler"): None,
    ("tantôt", "cet après-midi"): None,
    ("tantôt", "tout à l'heure"): None,
    ("route", "chemin"): None,
    ("vélo", "cyclisme"): None,
    ("adieu", "au revoir"): None,
    ("ancien", "vieux"): None,
    ("attraper", "contracter"): None,
    ("parole", "promesse"): None,
    ("pièce", "morceau"): None,
    ("programme", "logiciel"): None,
    ("propriété", "caractéristique"): None,
    ("présent", "cadeau"): None,
    ("sortie", "parution"): None,
    ("sécher", "faire l'école buissonnière"): None,
    ("voix", "vote"): None,
    ("voix", "suffrage"): None,
    ("bouffer", "ronger"): None,
    ("bourse", "porte-monnaie"): None,
    ("capter", "comprendre"): None,
    ("contenu", "fond"): None,
    ("fond", "contenu"): None,
    ("grève", "rive"): None,
    ("intelligence", "entente"): None,
    ("livrer", "dénoncer"): None,
    ("piquer", "chiper"): None,
    ("piquer", "subtiliser"): None,
    ("piquer", "voler"): None,
    ("émettre", "lancer"): None,
    ("aggraver", "empirer"): None,
    ("bassin", "pelvis"): None,
    ("botter", "plaire"): None,
    ("chiffon", "loque"): None,
    ("choper", "voler"): None,
    ("choper", "arrêter"): None,
    ("manège", "jeu"): None,
    ("pasteur", "berger"): None,
    ("pion", "surveillant"): None,
    ("ressaisir", "se reprendre en main"): None,
    ("égarer", "se perdre"): None,
    ("aléatoire", "hypothétique"): None,
    ("cabaret", "plateau"): None,
    ("châssis", "fenêtre"): None,
    ("crosse", "lacrosse"): None,
    ("flasher", "avoir le coup de foudre"): None,
    ("flasher", "craquer"): None,
    ("fondé", "motivé"): None,
    ("gaver", "soûler"): None,
    ("gracieux", "gratuit"): None,
    ("greffer", "enter"): None,
    ("injustifié", "motivé"): None,
    ("jauge", "capacité"): None,
    ("modérer", "affaiblir"): None,
    ("modérer", "amoindrir"): None,
    ("originel", "primordial"): None,
    ("patauger", "se débattre"): None,
    ("patauger", "s'empêtrer"): None,
    ("pif", "flair"): None,
    ("pipeline", "oléoduc"): None,
    ("plaquette", "thrombocyte"): None,
    ("pompon", "comble"): None,
    ("pompon", "bouquet"): None,
    ("primordial", "originel"): None,
    ("primordial", "primitif"): None,
    ("relaxe", "acquittement"): None,
    ("renvoi", "éructation"): None,
    ("rossignol", "passe-partout"): None,
    ("réinventer", "se renouveler"): None,
    ("saturer", "en avoir assez"): None,
    ("sauterelle", "criquet"): None,
    ("tuile", "pépin"): None,
    ("bic", "briquet"): None,
    ("brimade", "bizutage"): None,
    ("bringue", "noce"): None,
    ("croquant", "manant"): None,
    ("embranchement", "phylum"): None,
    ("fayot", "haricot sec"): None,
    ("fayot", "bine"): None,
    ("gauler", "attraper"): None,
    ("gauler", "prendre"): None,
    ("grimpeur", "arriviste"): None,
    ("infondé", "motivé"): None,
    ("mamelle", "téton"): None,
    ("mielleux", "onctueux"): None,
    ("muguet", "candidose"): None,
    ("muguet", "blanchet"): None,
    ("pastis", "imbroglio"): None,
    ("pastis", "embrouillamini"): None,
    ("peinturer", "peinturlurer"): None,
    ("pignon", "noix de pin"): None,
    ("pignon", "pigne"): None,
    ("plus-value", "valeur ajoutée"): None,
    ("quêter", "chercher"): None,
    ("quêter", "rechercher"): None,
    ("riquiqui", "mesquin"): None,
    ("sous-verre", "dessous de verre"): None,
    ("triton", "quarte augmentée"): None,
    ("trivial", "inélégant"): None,
    ("capitale", "majuscule"): None,
    ("plomb", "fusible"): None,
    ("avatar", "péripétie"): None,
    ("compteur", "compteur de vitesse"): None,
    ("coquille", "faute de frappe"): None,
    ("interne", "pensionnaire"): None,
    ("faucheur", "faucheux"): None,
    ("gazer", "foncer"): None,
    ("rame", "train"): None,
    ("silencieux", "pot d'échappement"): None,
    ("absinthe", "fée verte"): None,
    ("apothéose", "déification"): None,
    ("deck", "terrasse"): None,
    ("monte", "saillie"): None,
    # Only one meaning of the word is regional, informal, or literary, so its own card has no label.
    ("miroir", "glace"): {"term": "glace", "region": "fr"},
    ("pause", "break"): {"term": "break", "register": "familier"},
    ("obscurité", "noirceur"): {"term": "noirceur", "region": "qc"},
    ("gifle", "soufflet"): {"term": "soufflet", "register": "littéraire"},
    ("manège", "carrousel"): {"term": "carrousel", "region": "qc"},
    ("lacrosse", "crosse"): {"term": "crosse", "region": "qc"},
    ("berger", "pasteur"): {"term": "pasteur", "register": "littéraire"},
    ("pleurer", "chialer"): {"term": "chialer", "register": "familier", "region": "fr"},
    ("sweat-shirt", "sweat"): {"term": "sweat", "region": "fr"},
    ("cenne", "sou"): {"term": "sou", "region": "qc"},
    ("dégriser", "dessaouler"): {"term": "dessaouler"},
    ("tétine", "suce"): {"term": "suce", "region": "qc"},
    ("imbibé", "beurré"): {"term": "beurré", "register": "familier", "region": "fr"},
    ("grouiller", "se magner"): {"term": "se magner", "register": "familier", "region": "fr"},
    ("magner", "se grouiller"): {"term": "se grouiller", "register": "familier"},
    ("baccalauréat", "bac"): {"term": "bac"},
    ("pitre", "guignol"): {"term": "guignol", "register": "familier"},
    ("déraisonner", "délirer"): {"term": "délirer", "register": "familier"},
    ("divaguer", "délirer"): {"term": "délirer", "register": "familier"},
    ("froussard", "couard"): {"term": "couard", "register": "littéraire"},
    ("lâche", "couard"): {"term": "couard", "register": "littéraire"},
    # No card to open: hardly used, a definition, a technical or a folk name, or another meaning.
    ("abalone", "haliotis"): None,
    ("accoutumance", "inaccoutumance"): None,
    ("aisselle", "creux axillaire"): None,
    ("analphabète", "alphabète"): None,
    ("bau", "barrot"): None,
    ("bayard", "bard"): None,
    ("biker", "bikeur"): None,
    ("bull", "bouldozeur"): None,
    ("bulldozer", "bouldozeur"): None,
    ("cancérologue", "cancérologiste"): None,
    ("clapotis", "clapotage"): None,
    ("coopératif", "coopérant"): None,
    ("couperet", "feuille de boucher"): None,
    ("criminologue", "criminologiste"): None,
    ("cutter", "couteau à lame rétractable"): None,
    ("discriminatoire", "discriminateur"): None,
    ("discriminatoire", "discriminatif"): None,
    ("désintoxication", "détoxication"): None,
    ("edelweiss", "immortelle des neiges"): None,
    ("edelweiss", "pied-de-lion"): None,
    ("edelweiss", "étoile d'argent"): None,
    ("emmerdeur", "chieur"): None,
    ("enchevêtrement", "embrouillement"): None,
    ("engrosser", "encloquer"): None,
    ("fantomatique", "fantomal"): None,
    ("faux-filet", "contrefilet"): None,
    ("figuier", "figuier commun"): None,
    ("formaldéhyde", "aldéhyde formique"): None,
    ("insipide", "sapide"): None,
    ("irrépressible", "répressible"): None,
    ("ivraie", "ivraie enivrante"): None,
    ("mamelle", "tétin"): None,
    ("mamelon", "tétin"): None,
    ("méthanol", "carbinol"): None,
    ("méthanol", "esprit de bois"): None,
    ("nazir", "nazirite"): None,
    ("nazir", "naziréen"): None,
    ("ottoman", "osmanide"): None,
    ("panic", "crête de coq"): None,
    ("panic", "patte de poule"): None,
    ("panic", "pied-de-coq"): None,
    ("perceptible", "percevable"): None,
    ("plumage", "pennage"): None,
    ("prostate", "glande prostatique"): None,
    ("préhistorique", "antéhistorique"): None,
    ("pseudonyme", "orthonyme"): None,
    ("receleur", "fourgat"): None,
    ("receleur", "fourgue"): None,
    ("réer", "raire"): None,
    ("softball", "balle de molle"): None,
    ("soprano", "soprane"): None,
    ("station-service", "station à essence"): None,
    ("subliminal", "subliminaire"): None,
    ("tchétchène", "nokhchi"): None,
    ("urologue", "urologiste"): None,
    ("vaudou", "voudou"): None,
    ("gonflant", "sciant"): None,
    ("webcam", "cybercaméra"): None,
    ("xiang", "hunanais"): None,
    # Found by a tap or a search only, so the label is written here.
    ("imbibé", "bleu"): None,
    ("bactérien", "bactériel"): None,
    ("inédit", "impublié"): None,
    ("rétinien", "rétinal"): None,
    ("fourgonnette", "mini-fourgon"): None,
    ("érudit", "lettré"): {"term": "lettré", "card": "lettre-adj"},
    ("prévaloir", "se réclamer de"): {"term": "se réclamer de", "card": "lx-reclamer-verb"},
    ("aube", "point du jour"): {"term": "point du jour", "register": "littéraire"},
    ("pénis", "membre viril"): {"term": "membre viril", "register": "soutenu"},
    ("orgasme", "petite mort"): {"term": "petite mort", "register": "littéraire"},
    ("cadet", "puîné"): {"term": "puîné", "register": "littéraire"},
    ("espérance", "désespérance"): {"term": "désespérance", "register": "littéraire"},
    ("rusé", "madré"): {"term": "madré", "register": "littéraire"},
    ("insouciant", "insoucieux"): {"term": "insoucieux", "register": "littéraire"},
    ("palourde", "clovisse"): {"term": "clovisse", "region": "fr"},
    ("pillage", "déprédation"): {"term": "déprédation", "register": "soutenu"},
    ("enivrer", "désenivrer"): {"term": "désenivrer", "register": "soutenu"},
    ("inconvenant", "malséant"): {"term": "malséant", "register": "littéraire"},
    ("rot", "éructation"): {"term": "éructation", "register": "soutenu"},
    ("dégradant", "infamant"): {"term": "infamant", "register": "soutenu"},
    ("boueux", "fangeux"): {"term": "fangeux", "register": "littéraire"},
    ("pointilleux", "vétilleux"): {"term": "vétilleux", "register": "littéraire"},
    ("dodu", "replet"): {"term": "replet", "register": "soutenu"},
    ("prépa", "CPGE"): {"term": "CPGE", "region": "fr"},
    ("onduler", "ondoyer"): {"term": "ondoyer", "register": "littéraire"},
    ("imprenable", "inexpugnable"): {"term": "inexpugnable", "register": "littéraire"},
    ("trucider", "occire"): {"term": "occire", "register": "littéraire"},
    ("jaunisse", "ictère"): {"term": "ictère"},
    ("revigorer", "ravigoter"): {"term": "ravigoter", "register": "familier"},
    ("excommunier", "anathématiser"): {"term": "anathématiser", "register": "soutenu"},
    ("amouracher", "s'enamourer"): {"term": "s'enamourer", "register": "littéraire"},
    ("fécond", "infécond"): {"term": "infécond", "register": "soutenu"},
    ("modérément", "immodérément"): {"term": "immodérément", "register": "soutenu"},
    ("contrition", "componction"): {"term": "componction", "register": "littéraire"},
    ("enceindre", "enclore"): {"term": "enclore", "register": "soutenu"},
    ("temporiser", "atermoyer"): {"term": "atermoyer", "register": "soutenu"},
    ("nécromancien", "nécromant"): {"term": "nécromant", "register": "littéraire"},
    ("blafard", "hâve"): {"term": "hâve", "register": "littéraire"},
    ("avant-dernier", "pénultième"): {"term": "pénultième", "register": "soutenu"},
    ("inodore", "odoriférant"): {"term": "odoriférant", "register": "soutenu"},
    ("indécision", "irrésolution"): {"term": "irrésolution", "register": "soutenu"},
    ("occident", "ponant"): {"term": "ponant", "register": "littéraire"},
    ("tempérance", "intempérance"): {"term": "intempérance", "register": "soutenu"},
    ("accoutumance", "assuétude"): {"term": "assuétude", "register": "soutenu"},
    ("kif-kif", "kif-kif bourricot"): {"term": "kif-kif bourricot", "register": "familier"},
    ("viander", "se gameler"): {"term": "se gameler", "register": "familier", "region": "fr"},
    ("fallacieux", "captieux"): {"term": "captieux", "register": "littéraire"},
    ("bretteur", "spadassin"): {"term": "spadassin", "register": "littéraire"},
    ("abstinent", "abstème"): {"term": "abstème", "register": "littéraire"},
    # Set expressions with a card of their own: its label, or the card where the spelling differs.
    ("craquant", "à croquer"): {"term": "à croquer", "register": "familier"},
    ("délibérément", "à dessein"): {"term": "à dessein", "register": "soutenu"},
    ("délibérément", "de propos délibéré"): {"term": "de propos délibéré", "register": "soutenu"},
    ("exprès", "à dessein"): {"term": "à dessein", "register": "soutenu"},
    ("habituellement", "à l'accoutumée"): {"term": "à l'accoutumée", "register": "soutenu"},
    ("crevant", "à mourir de rire"): {"term": "à mourir de rire", "register": "familier"},
    ("satané", "de malheur"): {"term": "de malheur", "register": "familier"},
    ("parfois", "des fois"): {"term": "des fois", "register": "familier"},
    ("depuis", "depuis lors"): {"term": "depuis lors", "register": "soutenu"},
    ("enfanter", "donner le jour"): {"term": "donner le jour", "register": "soutenu"},
    ("délecter", "faire ses délices de"): {"term": "faire ses délices de", "register": "soutenu"},
    ("mouffette", "bête puante"): {"term": "bête puante", "register": "familier", "region": "qc"},
    ("ressembler", "avoir l'air de"): {"term": "avoir l'air de", "card": "avoir-l-air"},
    ("impressionner", "en boucher un coin"): {"term": "en boucher un coin", "register": "familier", "card": "en-boucher-un-coin"},
    ("mémoriser", "apprendre par cœur"): {"term": "apprendre par cœur", "card": "par-coeur"},
    # A suffrage is the vote itself, and a donneur d'ordre is a client with subcontractors, not a sponsor.
    ("suffrage", "droit de vote"): None,
    ("commanditaire", "donneur d'ordre"): None,
    # Said by France's official list, but hardly by anyone.
    ("snowboard", "planche de neige"): None,
    # Set phrases that have a card, under another spelling or with a label.
    ("trouillard", "poule mouillée"): {"term": "poule mouillée", "register": "familier", "card": "poule-mouillee"},
    ("déjà", "pas encore"): {"term": "pas encore", "card": "ne-pas-encore"},
    ("ensemble", "tout seul"): {"term": "tout seul", "card": "tout-seul"},
    ("inconcevable", "qui dépasse l'entendement"): {"term": "qui dépasse l'entendement", "card": "depasser-l-entendement"},
    ("boute-en-train", "gai luron"): {"term": "gai luron", "card": "lx-luron-noun"},
    ("politicien", "femme politique"): {"term": "femme politique", "card": "homme-politique"},
    ("mazout", "huile de chauffage"): {"term": "huile de chauffage", "region": "qc"},
    ("panthéon", "temple de la renommée"): {"term": "temple de la renommée", "region": "qc"},
    ("instituteur", "professeur des écoles"): {"term": "professeur des écoles", "region": "fr"},
    ("coquard", "œil au beurre noir"): {"term": "œil au beurre noir", "register": "familier"},
    ("cocard", "œil au beurre noir"): {"term": "œil au beurre noir", "register": "familier"},
}
# Examples are left out when the English swears or the French uses a word from tools/unlisted.tsv,
# so cards a child may see stay clean. The swearing words themselves are unlisted cards.
SWEARING = re.compile(r"\b(fuck\w*|shit\w*|bitch\w*|cunt|dick|cock|pussy|arse\w*|asshole|bastard|whore|slut|piss\w*|"
                      r"bollocks|wank\w*|tits?|boobs?|twat|crap\w*|damn\w*|goddamn|bloody|penis|horny)\b", re.IGNORECASE)
UNLISTED_TERMS = {line.split("#", 1)[1].split("(")[0].strip()
                  for line in (Path(__file__).with_name("unlisted.tsv")).read_text(encoding="utf-8").splitlines()
                  if line.strip() and not line.startswith("#") and "#" in line} - {"a", "baiser", "cochon"}
# (Those three have a listed homograph: a, avoir; un baiser, a kiss; un cochon, a pig.)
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


# The shipped deck keeps its few crude words unlisted (tools/unlisted.tsv) so that nobody's progress is
# lost. Words added with --extend are new, so a crude one is simply left out, and a crude extra
# meaning of an innocent word is dropped (astiquer is to polish, not the slang sense).
CRUDE_EN = re.compile(
    r"\b(fuck\w*|shit\w*|cunt\w*|wank\w*|dick|arse\w*|ass|asshole\w*|pussy|bitch\w*|bastard\w*|"
    r"piss\w*|penis\w*|testic\w*|sodomi\w*|dildo\w*|clit\w*|whore\w*|tits|titty|boobs?|schlong|willy|"
    r"shag\w*|knockers|bugger\w*|prostitut\w*|sexual\w*|sexy|retard\w*|scumbag|jerk off|bone)\b",
    re.IGNORECASE,
)
SKIP_NEW = {"chaude-pisse", "tapiner"}


def crude_terms():
    path = Path(__file__).resolve().parent / "profanity_terms.txt"
    return {line.strip() for line in path.read_text(encoding="utf-8").splitlines()
            if line.strip() and not line.startswith("#")}


def clean_new(entry, crude):
    """A new word without its crude meanings, or None when nothing decent is left of it."""
    registers = entry.get("register")
    registers = [registers] if isinstance(registers, str) else (registers or [])
    term = re.sub(r"^(se |s['’])", "", entry["term"])
    if "vulgaire" in registers or term in crude or term in SKIP_NEW:
        return None
    entry["en"] = [g.replace(" — ", ": ") for g in entry["en"] if not CRUDE_EN.search(g)]
    if not entry["en"]:
        return None
    for key in ("synonyms", "antonyms"):
        if key in entry:
            entry[key] = [w for w in entry[key] if re.sub(r"^(se |s['’])", "", w["term"]) not in crude]
            if not entry[key]:
                del entry[key]
    if "examples" in entry:
        entry["examples"] = [x for x in entry["examples"] if not CRUDE_EN.search(x["en"])
                             and not set(re.findall(r"[\w’'-]+", x["fr"].lower())) & crude]
        if not entry["examples"]:
            del entry["examples"]
    return entry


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


# Wiktionary writes some senses as sentences, with a capital: « A mental representation », « to pant (To
# breathe heavily) ». A meaning starts in lower case unless its first word is a name (« Monday », « French »),
# so these first words lose their capital, at the start of a meaning and of a bracket.
PLAIN_FIRST_WORDS = set("""
    A An To One Any Some Something Someone The Its Which Either Having Relating Related Relative Pertaining
    Very Extremely Exceedingly Emotionally Physically Specifically Originally Without Action Acting Ensuing
    Large Strong Style Situation Circulation Television Chaste Supply Set Line Sound Bottle Indignation
    Intensitive Similar Savings Worthy Incapable Supporter Unable Done Figurative Borne Torture Identifiable
    Intermittent Water Telecommunication Full Marked Cool Doll Taking Distributed Area Division Word Plot
    Loose Military Pre-1990 Thoroughbred Mafioso Hell Heaven Passion Patronage Gibbon Halo Chicane Reflexive
""".split())
FIRST_WORD = re.compile(r"(^|^\([^()]*\) |\()([A-Z][\w-]*)(?=[\s,:;)]|$)")


def plain_capitals(gloss):
    """« To embark (upon) » -> « to embark (upon) »; « Monday » and « German (the German language) » keep their names."""
    def lower(m):
        word = m.group(2)
        return m.group(1) + (word[0].lower() + word[1:] if word in PLAIN_FIRST_WORDS else word)

    # Twice: « (Reflexive) To lose » has a capital in its bracket and one after it.
    return FIRST_WORD.sub(lower, FIRST_WORD.sub(lower, gloss))


def clean_gloss(gloss):
    """Drop Wiktionary's long bracketed explanations: « error (the condition of one who…) » -> « error »."""
    gloss = plain_capitals(gloss)
    gloss = re.sub(r"\s*\([^()]{25,}\)", "", gloss).strip(" ;,")
    # Notes to the dictionary's reader, not meanings: « promise (all meanings) », « (see usage notes) ».
    gloss = ALL_SENSES.sub("", gloss).strip(" ;,")
    if len(gloss) > MAX_GLOSS:
        cut = max(gloss.rfind(",", 0, MAX_GLOSS), gloss.rfind(";", 0, MAX_GLOSS))
        if cut > 0:
            gloss = gloss[:cut]
    # A cut inside a bracket leaves it open: « subtitle (textual versions of the dialogue in films ».
    while gloss.count("(") > gloss.count(")"):
        gloss = gloss[: gloss.rfind("(")].strip(" ;,")
    # Some senses are written as sentences: « a computer, a computing device. ». « etc. » keeps its stop.
    if gloss.endswith(".") and not gloss.endswith("etc.") and not gloss.endswith(".."):
        gloss = gloss[:-1].rstrip()
    return gloss


def pronominal(lemma, entries):
    """« absenter » -> « s'absenter » when Wiktionary has no non-reflexive sense at all."""
    senses = [s for d in entries for s in d.get("senses", []) if s.get("glosses")]
    if lemma not in PRONOMINAL and (not senses or not all("reflexive" in s.get("tags", []) for s in senses)):
        return lemma
    return with_pronoun(lemma)


def with_pronoun(lemma):
    """« s'absenter » for « absenter », « se hâter » for « hâter »."""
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
    main, note, entries = sourced_gender(lemma, kaikki, lexique)
    # Only the gender changes: the card keeps the senses the sources' own gender picked.
    return ("mf", None, entries) if lemma in EITHER_GENDER else (main, note, entries)


def sourced_gender(lemma, kaikki, lexique):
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
            article = "la " if other[0].startswith("f") else "le "
            if lemma[0] in "aeiouéèêhâîôû":
                article = "l'"
            note = f"Also {'feminine' if other[0].startswith('f') else 'masculine'}: « {article}{lemma} » means '{gloss}'."
    return note


def dialogue(en):
    """English has no dialogue dash: « A. — B. » becomes 'A.' 'B.'. Any other dash: None, skip it."""
    if "—" not in en:
        return en
    turns = [t.strip() for t in re.split(r"\s*—\s*", en) if t.strip()]
    if len(turns) == 2 and all(t[-1] in ".!?…" for t in turns):
        return " ".join(f"'{t}'" for t in turns)
    return None


def examples_for(senses, keep=lambda example: True):
    """Wiktionary's own usage examples, two at most, of those [keep] accepts. Quotations from books and
    songs are left out: they aren't Wiktionary's to license, they lose their source here, and many use
    old spelling."""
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
            fixed = fix_example({"fr": fr, "en": en})
            if fixed and len(fr) <= 140 and len(en) <= 160 and not swears(fr, en) and keep(fixed):
                examples.append(fixed)
            if len(examples) == 2:
                return examples
    return examples


# Notes for nouns whose everyday meaning is the plural one, kept with the gloss fixes in frequency_fixes.tsv.
PLURAL_NOTES = {
    "palabre": "Also masculine: « de longs palabres ».",
    "économie": "« Faire des économies »: to save money.",
}
# Notes on a card that teaches a harmless meaning of a word that is an insult elsewhere, or on usage.
WARNING_NOTES = {
    "gosse": "In Québec, say « enfant » or « jeune ».",
    "tapette": "Said of a person, « tapette » is a homophobic slur, and a strong one in Québec. "
               "For the tool, « une tapette à mouches » is always safe.",
    "bamboula": "Also feminine: « la bamboula » means 'a wild party' (informal). Said of a person, « bamboula » is a racist slur.",
    "chien": "« Une chienne » is a female dog; said of a woman, it is a vulgar insult.",
    "chatte": "« Un chat » is the usual word for any cat.",
    "handicapé": "« Personne handicapée » is preferred today: the noun on its own can offend.",
    "infirme": "« Handicapé » is preferred today: this word can offend.",
    "estropié": "Said of a person, this word can offend. « Handicapé » is preferred today.",
    "infirmité": "« Handicap » is preferred today: this word can offend.",
    "étage": "In Québec, « le premier étage » is often the ground floor. In France, it is one floor up, so « le troisième étage » is the third floor in the UK and the fourth in the US.",
    "beigne": "« Un beigne » is the pastry, « une beigne » the slap.",
    "garde-robe": "In Québec, a closet is usually masculine: « un garde-robe ».",
    "baiser": "As a verb, « baiser » is vulgar today: to kiss someone is « embrasser ».",
    "pourcent": "Usually written « pour cent ».",
    "physiothérapie": "In France, the usual word is « kinésithérapie », or « kiné » for short.",
    "hypothèque": "In France, « une hypothèque » is the security for a loan, not the loan itself. In Québec, people "
                  "say it for both, though the exact term for the loan is « un prêt hypothécaire ».",
    "gagneur": "A « gagneur » has the will to win. Whoever wins a game or a prize is « le gagnant » or « la gagnante ».",
    "ravoir": "Only used in the infinitive.",
    # Usito's remark on the word.
    "amérindien": "In Québec, « les Amérindiens » is now often replaced by « les Premières Nations » or "
                  "« les Autochtones », because the older name is considered inaccurate, even pejorative.",
    # Feminines that Usito calls mostly Québec usage, or says France has another form for.
    "censeur": "« Censeure » is mostly used in Québec. In France, people also say « une censeur ».",
    "gourou": "In France, people also say « une gourou ».",
    "mentor": "« Mentore » is mostly used in Québec. In France, « un mentor » can also be a woman.",
    "possesseur": "« Possesseure » is mostly used in Québec. In France, people also say « une possesseur ».",
    "vainqueur": "« Vainqueure » is mostly used in Québec. In France, people also say « une vainqueur ».",
}
# Notes on one card of a word that has several, such as the adjective « marron » beside the noun.
CARD_NOTES = {
    ("das", "nom"): "Short for « débit d'absorption spécifique ».",
    ("croustille", "nom"): "Mostly in the plural: des croustilles. « Chips » is said in Québec too.",
    ("bogue", "nom"): "« Un bogue » is a bug in a computer or a program.",
    ("hébreu", "nom"): "The adjective has no feminine of its own. French uses « hébraïque » instead: « la langue hébraïque ».",
    ("crêpe", "nom"): "« Le crêpe » is a light fabric with a crinkled surface.",
    ("micro-onde", "nom"): "The oven is « le micro-ondes », also spelt « le micro-onde ».",
    ("poêle", "nom"): "« Une poêle » is the pan, and « un poêle » is the stove.",
    ("lourd", "adjectif"): "« Lourd de » means 'loaded with': « une phrase lourde de sens ».",
    ("bonnet", "nom"): "In Québec, a winter hat is « une tuque ».",
    ("myrtille", "nom"): "In Québec, the berry is « un bleuet », and « myrtille » is only the European one.",
    ("parking", "nom"): "In Québec, « un stationnement » is the usual word for the place.",
    ("party", "nom"): "Borrowed from English. Many people avoid it in writing.",
    ("pull", "nom"): "In Québec, it is « un chandail ».",
    ("marron", "adjectif"): "In Québec, « brun » is more common.",
    ("demi", "adjectif"): "Before a noun, it never changes: « une demi-heure ». After « et », it takes an e with a feminine "
                          "noun: « une heure et demie », but « un an et demi ».",
    ("comédien", "nom"): "A comedian, who makes people laugh, is « un comique » or « un humoriste ».",
    ("assister", "verbe"): "False friend: 'to assist' is most often « aider ».",
    ("actuel", "adjectif"): "False friend: 'actual' is « réel » or « véritable ».",
    ("déception", "nom"): "False friend: 'deception' is « une tromperie ».",
    ("éventuel", "adjectif"): "False friend: 'eventual' is « final ».",
    ("renoi", "nom"): "Verlan of « noir ».",
    ("ripou", "adjectif"): "Verlan of « pourri ».",
    ("cuisinier", "nom"): "« Une cuisinière » is also the cooker in a kitchen.",
    ("fermer", "verbe"): "« Fermer la lumière » and « fermer la télé » are informal. The usual verb is « éteindre ».",
    ("ouvrir", "verbe"): "« Ouvrir la lumière » and « ouvrir la télé » are informal. The usual verb is « allumer ».",
    ("hurricane", "nom"): "The usual word is « ouragan ».",
    ("martyre", "nom"): "« Une martyre » is a woman who is a martyr. A man is « un martyr », without the e.",
    ("mi-temps", "nom"): "« Un mi-temps » is a part-time job. « Travailler à mi-temps »: to work part-time.",
    ("mousse", "nom"): "« Un mousse » is a cabin boy, a boy who works on a ship.",
    ("pendule", "nom"): "« Une pendule » is a small clock, on a wall or a mantelpiece.",
    ("journal", "nom"): "On TV, « le journal » is short for « le journal télévisé ». In Québec, it is often « le "
                        "téléjournal ».",
    ("seconde", "nom"): "In France, « la seconde » is also the first year of « lycée », at about 15: « Elle est en "
                        "seconde. »",
    ("premier", "nom"): "In France, « la première » is also the second year of « lycée », at about 16: « Il est en "
                        "première. »",
    ("sixième", "adjectif"): "In France, « la sixième » is the first year of « collège », at about 11. The numbers "
                             "go down as pupils get older, to « la troisième » at 14.",
    ("cinquième", "adjectif"): "In France, « la cinquième » is the second year of « collège », at about 12.",
    ("quatrième", "adjectif"): "In France, « la quatrième » is the third year of « collège », at about 13.",
    ("troisième", "adjectif"): "In France, « la troisième » is the last year of « collège », at about 14.",
    ("maison", "nom"): "« Une tarte maison » is a tart that is « faite maison ».",
    ("comment", "adverbe"): "French asks for a name with « comment »: « Comment t'appelles-tu ? » is 'What's your "
                            "name?'.",
    ("travail", "nom"): "The plural « les travaux » is also building work or roadworks.",
    ("nouvelle", "nom"): "In France, the news on TV and radio is more often « les infos ».",
    ("grand", "nom"): "« Mon grand » and « ma grande » are friendly, not slang: adults say them to children.",
    ("héros", "nom"): "« L'héroïne » is also the drug, heroin.",
    ("température", "nom"): "« Avoir de la température » is to have a fever, like « avoir de la fièvre ».",
    ("genre", "nom"): "In casual speech, « genre » is also 'like': « Il était genre fatigué. »",
    ("mince", "adjectif"): "« Mince ! » on its own is a mild 'darn!', like « zut ».",
    ("mûr", "adjectif"): "« Une mûre » is a blackberry.",
    ("commercial", "adjectif"): "« Un commercial » is a sales rep. A commercial on TV is « une publicité ».",
    ("pile", "nom"): "« À huit heures pile » is at eight o'clock sharp.",
    ("fil", "nom"): "« Les fils », the wires, is spelt like « le fils », the son, but there the s is silent.",
    ("bon", "nom"): "« C'est le bon ! » is 'that's the right one!'. « Un bon du Trésor » is a government bond.",
    ("louche", "adjectif"): "« Une louche » is a ladle.",
    ("box", "nom"): "In France, « la box » is the internet router.",
    ("contraint", "adjectif"): "« Une contrainte » is a constraint.",
    ("souffleur", "nom"): "In Québec, « une souffleuse » is a snow blower.",
    ("lapin", "nom"): "« Mon lapin » is a pet name, like 'sweetie'.",
    ("cœur", "nom"): "« Mon cœur » is a pet name, like 'sweetheart'.",
    ("ange", "nom"): "« Mon ange » is a pet name, like 'darling'.",
    ("chéri", "nom"): "Other pet names are « mon amour », « mon cœur », « mon ange », « mon lapin », and « ma puce "
                      "».",
    ("garçon", "nom"): "« Mon garçon » is 'my boy'. To anyone but a child, it can sound condescending.",
    ("dernier", "adjectif"): "« Le petit dernier » or « la petite dernière » is the youngest child of a family.",
    ("rouge", "adjectif"): "« Passer au rouge » is to go through a red light. « Le feu passe au rouge » is 'the light is turning red'.",
    ("attendre", "verbe"): "To expect that something will happen is « s'attendre à ». False friend: 'to attend' is « assister à ».",
    ("amitié", "nom"): "« Amitiés » at the end of a message is 'best wishes'.",
    ("classique", "adjectif"): "« Un classique » is a classic, and « du classique » is classical music.",
    ("jardinier", "nom"): "« Une jardinière » is also a window box or a planter.",
    ("cru", "adjectif"): "« Une crue » is a flood, when a river rises.",
    ("romain", "adjectif"): "« Une romaine » is a romaine lettuce (US), or cos (UK).",
    ("coiffeur", "nom"): "« Une coiffeuse » is also a dressing table.",
    ("tyrolien", "adjectif"): "« Une tyrolienne » is a zip line.",
    ("compter", "verbe"): "« La ville compte deux millions d'habitants » is 'the city has two million inhabitants'.",
    ("formule", "nom"): "« Une formule de politesse » is a polite phrase, such as the one that ends a letter.",
    ("entrée", "nom"): "In the US and Canada, an 'entrée' in English is the main course. In French that is « le plat principal ».",
    ("agenda", "nom"): "False friend: the agenda of a meeting is « l'ordre du jour ».",
    ("casserole", "nom"): "False friend: it is the pan, not a dish baked in the oven.",
    ("cave", "nom"): "False friend: a cave in the rock is « une grotte ».",
    ("petite-fille", "nom"): "Without the hyphen, « une petite fille » is a little girl.",
    ("confortable", "adjectif"): "For things, such as a chair. A person who feels comfortable is « à l'aise » or « bien ».",
    ("veste", "nom"): "False friend: a 'vest' is « un maillot de corps » (UK) or « un gilet » (US).",
    ("visiter", "verbe"): "For people, say « rendre visite à » or « aller voir ». In Québec, « visiter » is used for people too.",
    ("aimer", "verbe"): "With a person, « je t'aime » is 'I love you', and « je t'aime bien » is only 'I like you'.",
    ("penser", "verbe"): "« Penser de » is for an opinion: « Que penses-tu de ce film ? »",
    ("demander", "verbe"): "False friend: 'to demand' is « exiger ».",
    ("plus", "adverbe"): "In « ne… plus », the s is silent. At the end of a sentence, it is said when « plus » means 'more': « J'en veux plus. »",
    ("blesser", "verbe"): "False friend: 'to bless' is « bénir ».",
    ("phrase", "nom"): "False friend: a 'phrase', a few words that go together, is « une expression ».",
    ("coin", "nom"): "False friend: a 'coin' is « une pièce ».",
    ("journée", "nom"): "False friend: a 'journey' is « un voyage » or « un trajet ».",
    ("assurer", "verbe"): "« S'assurer que » is to make sure that.",
    ("aussitôt", "adverbe"): "« Aussitôt que » is 'as soon as'. « Aussi tôt », in two words, is 'as early'.",
    ("avertissement", "nom"): "False friend: an 'advertisement' is « une publicité » or « une annonce ».",
    ("caution", "nom"): "False friend: 'caution' is « la prudence ».",
    ("disposer", "verbe"): "False friend: 'to dispose of' is « se débarrasser de » or « jeter ».",
    ("dissertation", "nom"): "False friend: a 'dissertation' is « un mémoire » for a master's, and « une thèse » for a doctorate.",
    ("effectivement", "adverbe"): "False friend: 'effectively' is « efficacement ».",
    ("enceinte", "nom"): "« Enceinte », the adjective, is 'pregnant'.",
    ("engagement", "nom"): "False friend: an 'engagement' before a wedding is « des fiançailles ».",
    ("engin", "nom"): "False friend: an 'engine' is « un moteur ».",
    ("individu", "nom"): "Often said of someone you don't trust: « un individu louche ».",
    ("issue", "nom"): "False friend: an 'issue' to deal with is « un problème », and an 'issue' of a magazine is « "
                      "un numéro ».",
    ("licence", "nom"): "False friend: a 'driving licence' is « un permis de conduire ».",
    ("misérable", "adjectif"): "False friend: 'miserable', very unhappy, is « malheureux ».",
    ("notice", "nom"): "False friend: a 'notice' on a door or a wall is « un avis ».",
    ("pêcheur", "nom"): "« Un pécheur », with an acute accent, is a sinner.",
    ("résumé", "nom"): "False friend: the US 'résumé', for a job, is « un CV ».",
    ("retirer", "verbe"): "False friend: 'to retire' from work is « prendre sa retraite ».",
    ("sort", "nom"): "False friend: 'a sort of' is « une sorte de ».",
    ("stage", "nom"): "False friend: a 'stage' is « une scène » in a theatre, and « une étape » in a process.",
    ("store", "nom"): "False friend: a 'store' is « un magasin ».",
    ("supplier", "verbe"): "False friend: a 'supplier' is « un fournisseur ».",
    ("surnom", "nom"): "False friend: a 'surname' is « un nom de famille ».",
    ("tissu", "nom"): "False friend: a paper 'tissue' is « un mouchoir en papier ».",
    ("turquoise", "nom"): "« Le turquoise » is the colour.",
    ("usé", "adjectif"): "False friend: a 'used' car is « une voiture d'occasion ».",
    ("venue", "nom"): "False friend: a 'venue' is « une salle » or « un lieu ».",
    ("vilain", "adjectif"): "False friend: the 'villain' of a film is « le méchant ».",
    # What an English speaker may take the word for, each checked in a dictionary.
    ("accommoder", "verbe"): "False friend: 'to accommodate' guests is « loger » or « héberger ».",
    ("altérer", "verbe"): "Mostly a change for the worse. 'To alter' is usually « modifier ».",
    ("agonie", "nom"): "False friend: 'agony' is « une douleur atroce ».",
    ("chandelier", "nom"): "False friend: the 'chandelier' that hangs from a ceiling is « un lustre ».",
    ("conjurer", "verbe"): "False friend: 'to conjure up' a memory is « évoquer ».",
    ("commotion", "nom"): "False friend: 'commotion', as noise or fuss, is « de l'agitation » or « du vacarme ».",
    ("corporation", "nom"): "False friend: a large 'corporation' is « une société » or « une entreprise ».",
    ("contrepartie", "nom"): "False friend: someone's 'counterpart' in another team or country is « un homologue ».",
    ("dédicace", "nom"): "False friend: 'dedication' to work is « le dévouement ».",
    ("déporter", "verbe"): "False friend: 'to deport' someone without papers is « expulser ».",
    ("disgrâce", "nom"): "False friend: 'disgrace' is mostly « la honte ».",
    ("évincer", "verbe"): "False friend: 'to evict' a tenant is « expulser ».",
    ("exhiber", "verbe"): "False friend: 'to exhibit' in a gallery is « exposer ».",
    ("fatalité", "nom"): "False friend: a 'fatality' is « un mort ».",
    ("futile", "adjectif"): "False friend: 'futile' is more often « vain » or « inutile ».",
    ("grief", "nom"): "False friend: 'grief' is « le chagrin ».",
    ("groom", "nom"): "False friend: the 'groom' at a wedding is « le marié ».",
    ("hospice", "nom"): "False friend: 'hospice' care for the dying is « les soins palliatifs ».",
    ("inconvenant", "adjectif"): "False friend: 'inconvenient' is « gênant » or « peu pratique ».",
    ("inhabité", "adjectif"): "False friend: 'inhabited' is « habité ».",
    ("instance", "nom"): "False friend: 'for instance' is « par exemple ».",
    ("intoxication", "nom"): "False friend: 'intoxication' by alcohol is « l'ivresse ».",
    ("label", "nom"): "False friend: the 'label' on a jar or a shirt is « une étiquette ».",
    ("lunatique", "adjectif"): "False friend: a 'lunatic' is « un fou ».",
    ("luxure", "nom"): "False friend: 'luxury' is « le luxe ».",
    ("malice", "nom"): "False friend: 'malice' is mostly « la méchanceté » or « la malveillance ».",
    ("meeting", "nom"): "False friend: an ordinary 'meeting' is « une réunion ».",
    ("mondain", "adjectif"): "False friend: 'mundane' is « banal ».",
    ("nurse", "nom"): "False friend: 'nurse' is usually « infirmier » or « infirmière ».",
    ("offense", "nom"): "False friend: an 'offence' in law is « une infraction » or « un délit ».",
    ("outrage", "nom"): "False friend: 'outrage', the feeling, is « l'indignation ».",
    ("palace", "nom"): "False friend: the 'palace' of a king is « un palais ».",
    ("parcelle", "nom"): "False friend: 'parcel' is « un colis ».",
    ("profitable", "adjectif"): "False friend: a 'profitable' business is « rentable ».",
    ("récipient", "nom"): "False friend: the 'recipient' of a letter is « le destinataire ».",
    ("rente", "nom"): "False friend: 'rent' is « le loyer ».",
    ("relief", "nom"): "False friend: 'relief' from pain or worry is « le soulagement ».",
    ("sketch", "nom"): "False friend: a 'sketch' drawn with a pencil is « un croquis ».",
    ("speaker", "nom"): "False friend: a 'speaker' for music is « une enceinte » or « un haut-parleur ».",
    ("squash", "nom"): "False friend: the 'squash' that you eat is « une courge ».",
    ("string", "nom"): "False friend: 'string' is « de la ficelle ».",
    ("succéder", "verbe"): "False friend: 'to succeed' in doing something is « réussir ».",
    ("soude", "nom"): "False friend: the 'soda' that you drink is « un soda » or « une boisson gazeuse ».",
    ("spot", "nom"): "False friend: a 'spot' is « une tache », « un bouton » on the skin, or « un endroit ».",
    ("surcharge", "nom"): "False friend: a 'surcharge' on a bill is « un supplément ».",
    ("tape", "nom"): "False friend: sticky 'tape' is « du ruban adhésif ».",
    ("toque", "nom"): "False friend: the woolly 'toque' of a Canadian winter is « une tuque ».",
    ("réhabilitation", "nom"): "After an injury, 'rehabilitation' is « la rééducation » or « la réadaptation ».",
    ("indigène", "nom"): "Also the old colonial word for the people of a colony. In Québec, Indigenous peoples are "
                         "« les Autochtones ».",
    ("académique", "adjectif"): "In Québec, also used for 'academic', but « scolaire » or « universitaire » is the "
                                "recommended word.",
    ("nominer", "verbe"): "Borrowed from English, and sometimes criticised. « Nommer » and « sélectionner » say the same.",
    ("beaux-parents", "nom"): "Also step-parents, the new partners of someone's mother and father.",
    ("altération", "nom"): "False friend: 'alteration', a change, is « modification », and « retouche » for clothes.",
    ("agonisant", "adjectif"): "False friend: 'agonising' is « atroce » for a pain and « déchirant » for a choice.",
    ("affluence", "nom"): "False friend: 'affluence', wealth, is « richesse » or « aisance ».",
    ("accolade", "nom"): "False friend: 'an accolade', praise or an award, is « un éloge » or « une distinction ».",
    ("agrément", "nom"): "False friend: 'an agreement' between two sides is « un accord ».",
    ("apologie", "nom"): "False friend: 'an apology' is « des excuses »: « présenter ses excuses ».",
    ("bigot", "nom"): "False friend: in English, 'a bigot' is « une personne intolérante ».",
    ("candeur", "nom"): "False friend: 'candour' is « franchise ».",
    ("candide", "adjectif"): "False friend: 'candid' is « franc » or « sincère ».",
    ("commodité", "nom"): "False friend: 'a commodity' is « une marchandise » or « une matière première ».",
    ("confection", "nom"): "False friend: 'confectionery' is « confiserie ».",
    ("consistant", "adjectif"): "False friend: 'consistent' is « cohérent » or « constant ».",
    ("débonnaire", "adjectif"): "False friend: 'debonair' is « élégant » or « raffiné ».",
    ("défiance", "nom"): "False friend: 'defiance' is « défi » or « provocation ».",
    ("disgracieux", "adjectif"): "False friend: 'disgraceful' is « honteux » or « scandaleux ».",
    ("clairvoyant", "adjectif"): "False friend: 'a clairvoyant' is « un voyant » or « une voyante ».",
    ("clairvoyance", "nom"): "False friend: 'clairvoyance', seeing the future, is « voyance ».",
    ("complainte", "nom"): "False friend: 'a complaint' is « une plainte » or « une réclamation ».",
    ("émergence", "nom"): "False friend: 'an emergency' is « une urgence ».",
    ("émincer", "verbe"): "False friend: 'to mince' is « hacher ».",
    ("élévateur", "nom"): "False friend: in the US, 'an elevator' for people is « un ascenseur ».",
    ("exhibition", "nom"): "False friend: 'an exhibition' of art is « une exposition ».",
    ("extravagance", "nom"): "False friend: 'extravagance', spending too much, is « des dépenses excessives ».",
    ("exonérer", "verbe"): "To exonerate someone who was accused is more often « disculper » or « innocenter ».",
    ("fastidieux", "adjectif"): "False friend: 'fastidious' is « méticuleux » or « pointilleux ».",
    ("fatalement", "adverbe"): "False friend: 'fatally' is « mortellement ».",
    ("finalité", "nom"): "False friend: 'finality' is « le caractère définitif ».",
    ("exténuant", "adjectif"): "False friend: 'extenuating' is « atténuant »: « des circonstances atténuantes ».",
    ("groin", "nom"): "False friend: 'the groin' is « l'aine ».",
    ("goal", "nom"): "False friend: 'a goal' in a match is « un but ».",
    ("hardi", "adjectif"): "False friend: 'hardy' is « robuste », or « rustique » for a plant.",
    ("hagard", "adjectif"): "False friend: 'to look haggard', worn out, is « avoir les traits tirés ».",
    ("impotent", "adjectif"): "False friend: 'impotent', said of a man, is « impuissant ».",
    ("inhabitable", "adjectif"): "False friend: 'inhabitable' is « habitable ».",
    ("injurier", "verbe"): "False friend: 'to injure' is « blesser ».",
    ("intoxiquer", "verbe"): "False friend: 'intoxicated' with drink is « ivre » or « en état d'ébriété ».",
    ("inconvenance", "nom"): "False friend: 'an inconvenience' is « un inconvénient » or « un désagrément ».",
    ("inconsidéré", "adjectif"): "False friend: someone 'inconsiderate' « manque d'égards ».",
    ("incessamment", "adverbe"): "False friend: 'incessantly' is usually « sans cesse ».",
    ("laboureur", "nom"): "False friend: 'a labourer' is « un ouvrier » or « un manœuvre ».",
    ("labour", "nom"): "False friend: 'labour' is « travail ».",
    ("magnifier", "verbe"): "False friend: 'to magnify' with a lens is « grossir ».",
    ("malicieux", "adjectif"): "False friend: 'malicious' is « malveillant » or « méchant ».",
    ("molester", "verbe"): "False friend: unlike 'to molest', it isn't about sexual abuse.",
    ("ménagement", "nom"): "False friend: 'management' is « gestion » or « direction ».",
    ("nuisance", "nom"): "False friend: someone who is 'a nuisance' is « pénible » or « casse-pieds ».",
    ("onéreux", "adjectif"): "False friend: 'onerous' is « lourd » or « pénible ».",
    ("pamphlet", "nom"): "False friend: in France, 'a pamphlet' is « une brochure » or « un dépliant ».",
    ("pester", "verbe"): "False friend: 'to pester' is « harceler » or « importuner ».",
    ("promiscuité", "nom"): "False friend: unlike 'promiscuity', it isn't about having many partners.",
    ("proéminent", "adjectif"): "False friend: 'prominent', said of a person, is « important » or « en vue ».",
    ("quiproquo", "nom"): "False friend: 'a quid pro quo' is « une contrepartie ».",
    ("résignation", "nom"): "False friend: 'resignation' from a job is « démission ».",
    ("rétribution", "nom"): "False friend: 'retribution' is « châtiment » or « vengeance ».",
    ("rogue", "adjectif"): "False friend: 'a rogue' is « un escroc » or « un voyou ».",
    ("romanesque", "adjectif"): "False friend: 'Romanesque', said of a church, is « roman ».",
    ("rudesse", "nom"): "False friend: 'rudeness' is « impolitesse » or « grossièreté ».",
    ("sensiblement", "adverbe"): "False friend: 'sensibly' is « raisonnablement ».",
    ("translation", "nom"): "False friend: 'a translation' of a text is « une traduction ».",
    ("trivial", "adjectif"): "False friend: 'trivial', of no importance, is usually « insignifiant » or « sans "
                             "importance ».",
    ("ultérieur", "adjectif"): "False friend: 'an ulterior motive' is « une arrière-pensée ».",
    ("versatile", "adjectif"): "False friend: 'versatile' is « polyvalent ».",
    ("vicaire", "nom"): "False friend: 'a vicar', in charge of an Anglican parish, is « un pasteur ».",
    ("viole", "nom"): "False friend: 'a viola' is « un alto ».",
    ("bribe", "nom"): "False friend: 'a bribe' is « un pot-de-vin ».",
    ("livide", "adjectif"): "False friend: 'livid', very angry, is « furieux ».",
    ("ballot", "nom"): "False friend: 'a ballot' is « un scrutin », and the paper « un bulletin de vote ».",
    ("plot", "nom"): "False friend: 'a plot' is « un complot », or « une intrigue » in a story.",
    ("sensitif", "adjectif"): "False friend: 'sensitive' is « sensible ».",
    ("médiator", "nom"): "False friend: 'a mediator' is « un médiateur ».",
    ("slave", "adjectif"): "False friend: 'a slave' is « un esclave ».",
    ("graduation", "nom"): "False friend: in France, 'graduation' from university is « la remise des diplômes ».",
    ("articulé", "adjectif"): "False friend: someone 'articulate' « s'exprime bien ».",
    ("patente", "nom"): "False friend: 'a patent' is « un brevet ».",
    ("publiciste", "nom"): "False friend: 'a publicist' for a star is « un attaché de presse ».",
    ("arguer", "verbe"): "The u should be heard, as in « tuer », though many people leave it out.",
    ("pallier", "verbe"): "« Pallier à » is often heard, but criticised. Write « pallier un manque », without « à ».",
    ("solutionner", "verbe"): "Some people criticise this verb. « Résoudre » is always safe.",
    ("chiropracteur", "nom"): "In Québec, the official word is « chiropraticien ».",
    ("éligible", "adjectif"): "In Québec, « éligible » for a grant or a job is criticised. The recommended word is "
                              "« admissible ».",
    ("ouvrable", "adjectif"): "In France, « un jour ouvrable » is any day but Sunday and public holidays, so "
                              "Saturday counts. A day when people do work is « un jour ouvré ». In Québec, Saturday "
                              "doesn't count.",
    ("inculpé", "nom"): "In France, the law has said « mis en examen » since 1993.",
    ("digital", "adjectif"): "For computers and technology, the recommended word is « numérique ». « Digital » in "
                             "this sense comes from English.",
    ("décennie", "nom"): "In careful French, « une décade » is ten days, not ten years.",
    ("fabrique", "nom"): "False friend: 'fabric' is « du tissu ».",
    ("facilité", "nom"): "False friend: sports 'facilities' are « des installations ».",
    ("grade", "nom"): "False friend: the 'grade' you get at school is « une note ».",
    ("inculper", "verbe"): "In France, the legal term today is « mettre en examen ».",
    ("lard", "nom"): "False friend: 'lard' is « du saindoux ».",
    ("office", "nom"): "False friend: the 'office' where you work is « un bureau ».",
    ("physicien", "nom"): "False friend: 'a physician' is « un médecin ».",
    ("préservatif", "nom"): "False friend: 'a preservative' in food is « un conservateur ».",
    ("revue", "nom"): "False friend: 'a review' of a film or a book is « une critique ».",
    ("rude", "adjectif"): "False friend: 'rude' is « impoli » or « grossier ».",
    ("réalisation", "nom"): "False friend: when you understand something, the 'realisation' is « une prise de "
                            "conscience ».",
    ("ressort", "nom"): "False friend: a holiday 'resort' is « une station ».",
    ("vicieux", "adjectif"): "False friend: 'vicious' is « méchant » or « violent ».",
    ("contempler", "verbe"): "False friend: 'to contemplate doing' something is « envisager ».",
    ("fosse", "nom"): "Not « un fossé », a ditch.",
    ("compréhensif", "adjectif"): "False friend: 'comprehensive' is « complet ».",
    ("valable", "adjectif"): "False friend: 'valuable' is « précieux ».",
    ("mongol", "adjectif"): "Used as an insult, « mongol » is offensive.",
    ("nain", "nom"): "Said of a person, this word can offend. « Une personne de petite taille » is preferred today.",
    ("avortement", "nom"): "In France, the official term is « une IVG », short for « interruption volontaire de "
                           "grossesse ».",
}


def grammar_meanings():
    """The first meaning of each word in grammar.json (« avant » is before), and of each number card
    in core.json, marked "number" (« mille » is a thousand before it is a mile)."""
    words = json.loads((DECK_DIR / "grammar.json").read_text(encoding="utf-8")).get("words", [])
    # A bracket naming a region stays: « pis » for « puis » is Québec speech only.
    found = {w["term"].lower(): re.sub(r"\s*\((?![^)]*Québec)[^)]*\)", "", w["en"]).split(";")[0].strip()
             for w in words if w.get("term") and w.get("en")}
    for e in json.loads((DECK_DIR / "core.json").read_text(encoding="utf-8"))["entries"]:
        if e.get("pos") == "numéral" and e["term"].lower() not in found:
            found[e["term"].lower()] = ("number", e["en"][0])
    return found


# Cards for a rarer word spelled like a grammar word: the card says so, or a learner who looks up
# « mille » meets only "mile". An adverb card of a preposition is the use with nothing after it
# (« il est parti avec », « je l'avais fait avant »); the note sends a learner to the everyday word.
# A card that already gives the grammar word's meaning needs no note.
GRAMMAR_HOMOGRAPH_POS = {"nom", "adjectif", "adverbe"}


def _meaning_parts(text):
    return {p.strip().lower() for p in re.split(r"[,;]", re.sub(r"\([^)]*\)", "", text)) if p.strip()}


def grammar_note_text(entry, meanings):
    """The note grammar_note adds to the card, or None."""
    meaning = meanings.get(entry["term"].lower())
    if not meaning or entry.get("pos") not in GRAMMAR_HOMOGRAPH_POS:
        return None
    kind, meaning = meaning if isinstance(meaning, tuple) else ("grammar word", meaning)
    if _meaning_parts(meaning) & set().union(*(_meaning_parts(g) for g in entry["en"])):
        return None
    if kind == "number":
        return f"Also the number « {entry['term']} »: {meaning}."
    if entry["pos"] == "adverbe":
        return f"With a noun or a pronoun after it, « {entry['term']} » is the grammar word: {meaning}."
    return f"Also the grammar word « {entry['term']} »: {meaning}."


def grammar_note(entry, meanings):
    note = grammar_note_text(entry, meanings)
    if note:
        entry["notes"] = f"{entry['notes']} {note}" if entry.get("notes") else note


def noun_title(lemma):
    return PLURAL_TITLES.get(lemma) or SPELLINGS.get(lemma, lemma)


def plural_gender(lemma):
    """« fpl » or « mpl » for a noun of PLURAL_TITLES: « des » hides the gender, so the card has to say it."""
    return "fpl" if lemma in FEMININE_PLURAL_TITLES else "mpl" if lemma in MASCULINE_PLURAL_TITLES else None


def build_entry(lemma, cgram, rank, kaikki, genders):
    gender, note = None, None
    if cgram == "NOM":
        gender, note, kaikki = noun_gender(lemma, kaikki, genders.get(lemma, set()))
        gender = plural_gender(lemma) or USUAL_GENDER.get(lemma, gender)
    senses = [s for d in kaikki for s in d.get("senses", []) if usable(s)]
    if not senses:
        return None
    rank = RANKS.get((lemma, POS[cgram][1]), rank)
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
        # Lexique lists a few set phrases as one lemma (à l'improviste, d'ores et déjà).
        "type": "expression" if " " in lemma else "word",
        "level": level_for(rank),
        "term": pronominal(lemma, kaikki) if cgram == "VER" else noun_title(lemma) if cgram == "NOM" else SPELLINGS.get(lemma, lemma),
        "en": glosses,
        "pos": POS[cgram][1],
        "rank": rank,
    }
    if cgram == "NOM":
        if gender:
            entry["gender"] = gender
        if note:
            entry["notes"] = note
        for extra in (PLURAL_NOTES.get(lemma), WARNING_NOTES.get(lemma)):
            if extra:
                entry["notes"] = f"{entry['notes']} {extra}" if entry.get("notes") else extra
    if (lemma, POS[cgram][1]) in CARD_NOTES:
        entry["notes"] = CARD_NOTES[lemma, POS[cgram][1]]
    register = REGISTER_FIXES.get((lemma, POS[cgram][1])) or register_for(first_tags)
    if register and (lemma, POS[cgram][1]) not in NO_REGISTER:
        entry["register"] = register
    regions = {region_for(set(s.get("tags", []))) for s in senses[:3]}
    if regions == {"qc"} and (lemma, POS[cgram][1]) not in NO_REGION:
        entry["region"] = "qc"
    elif (lemma, POS[cgram][1]) in FRANCE_ONLY:
        entry["region"] = "fr"
    elif (lemma, POS[cgram][1]) in QUEBEC_ONLY:
        entry["region"] = "qc"

    # Examples for the meanings on the card come first.
    shown = [s for s in senses if clean_gloss(s["glosses"][-1].strip()) in glosses]
    # Only examples that show one of the card's first meanings (see fit_examples.py).
    fitting = lambda x: fit_examples.fits(glosses, x, lemma)
    examples = examples_for(shown + [s for s in senses if s not in shown], fitting) if lemma not in NO_EXAMPLES else []
    if examples:
        entry["examples"] = examples

    if cgram == "NOM" and lemma in VARIANTS:
        entry["variants"] = VARIANTS[lemma]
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
    parser.add_argument("--limit", type=int, default=20000)
    parser.add_argument("--version", type=int, default=1)
    parser.add_argument("--extend", action="store_true",
                        help="keep the shipped entries as they are and add new words after them, up to --limit in all")
    args = parser.parse_args()

    ranked, genders = read_lexique(args.lexique)
    core = json.loads((DECK_DIR / "core.json").read_text(encoding="utf-8"))
    # A number card doesn't keep out a word spelled like it: « neuf » is also new, « mille » a mile. Nor
    # does the singular of a plural title that has a card of its own: « une vacance » beside « les vacances ».
    core_terms = {e["term"] for e in core["entries"] if e.get("pos") != "numéral"} - PLURAL_TITLES.keys()

    out = DECK_DIR / "frequency.json"
    shipped = json.loads(out.read_text(encoding="utf-8"))["entries"] if args.extend else []
    # A new word must not take an id that has ever meant something else, nor repeat a word another
    # deck already has (topic cards keep their own ids, so the word stays there).
    taken = {e["id"] for e in shipped}
    registry = json.loads((DECK_DIR / "ids.json").read_text(encoding="utf-8"))["entries"]
    taken |= set(registry.get("retired", [])) | set(registry.get("renamed", {}))
    other_words = set()
    if args.extend:
        for name in ("core.json", "topics.json"):
            for e in json.loads((DECK_DIR / name).read_text(encoding="utf-8"))["entries"]:
                other_words.add(e["term"].lower())
        other_words |= {e["term"].lower() for e in shipped}
    topic_words = {(e["term"].lower(), e.get("pos")) for e in json.loads((DECK_DIR / "topics.json").read_text(encoding="utf-8"))["entries"]}

    candidates = [(l, c) for l, c in ranked if l not in core_terms][: args.limit * 2]
    wanted = {(l, POS[c][0]) for l, c in candidates}
    kaikki, spelled = read_kaikki(args.kaikki, wanted)
    for plain, proper in spelled.items():
        genders[proper] = genders.get(plain, set())
    candidates = [(spelled.get(l, l), c) for l, c in candidates]

    entries, ids = [], set()
    added = []
    crude = crude_terms() if args.extend else set()
    meanings = grammar_meanings()
    for lemma, cgram in candidates:
        found = kaikki.get((lemma, POS[cgram][0]))
        if not found:
            continue
        entry = build_entry(lemma, cgram, len(entries) + 1, found, genders)
        if not entry or entry["id"] in ids:
            continue
        # Merged (ids.json "renamed") and retired cards stay gone; IdRegistryTest fails if one comes back.
        if not args.extend and entry["id"] in taken:
            continue
        # Nor does a word that a topic card teaches: build_topics.py refuses a second card for it.
        word = entry["term"].lower()
        if not args.extend and topic_words & {(word, entry["pos"]), (word, None)}:
            continue
        ids.add(entry["id"])
        grammar_note(entry, meanings)
        entries.append(entry)
        if args.extend and entry["id"] not in taken and entry["term"].lower() not in other_words:
            if clean_new(entry, crude):
                added.append(entry)
        if len(shipped) + len(added) >= args.limit if args.extend else len(entries) == args.limit:
            break
    if args.extend:
        # New words go after the shipped ones in the file and keep the rank and level of this build;
        # rank only orders words within a level, so it may sit beside a shipped word's rank.
        entries = shipped + added

    deck = {
        "id": "frequency",
        "version": args.version,
        "name": "Most frequent words",
        "license": LICENSE,
        "entries": entries,
    }
    if args.extend:
        out.write_text(json.dumps(deck, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
    else:
        out.write_text(json.dumps(deck, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
    print(f"{len(entries)} entries -> {out} ({out.stat().st_size // 1024} KiB)", file=sys.stderr)


if __name__ == "__main__":
    main()
