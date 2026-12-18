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
                 "guide", "mime"}
# Wiktionary lists both genders, but one is standard today.
USUAL_GENDER = {"amour": "m", "clope": "f", "évêque": "m", "hymne": "m",
                # Wiktionary's gender here disagrees with Lexique 3.83 and the dictionaries.
                "arc-en-ciel": "m", "nord-est": "m", "acétylène": "m", "félon": "m", "patch": "m", "croco": "m",
                "postiche": "m", "mycose": "f", "insatisfaction": "f", "mégatonne": "f", "mob": "f", "asse": "f",
                "samba": "f"}
# Wiktionary labels its first sense, and the card shows other meanings (tools/frequency_fixes.tsv) or
# the label is wrong for them: « chef » is literary as "head" of a body, not as "boss".
NO_REGISTER = {("chef", "nom"), ("moquer", "verbe"), ("méchant", "adjectif"), ("cependant", "adverbe"),
               ("couche", "nom"), ("industrie", "nom"), ("autrefois", "adverbe"), ("depuis", "adverbe"),
               ("pire", "adjectif"), ("vélo", "nom"), ("maman", "nom"), ("bio", "adjectif"), ("email", "nom"),
               ("raté", "adjectif"), ("appât", "nom"), ("flot", "nom"), ("lointain", "adjectif"), ("non", "nom"),
               ("ivre", "adjectif"), ("défoncé", "adjectif")}
# Wiktionary has no label, or a stronger one than the word carries today.
REGISTER_FIXES = {("meuf", "nom"): "familier", ("clope", "nom"): "familier"}
# Said in France too.
NO_REGION = {("gérant", "nom"), ("caribou", "nom"), ("emplette", "nom"), ("ravoir", "verbe")}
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
    "quelle déception!": ("Quelle déception !", None),
    "Citronata, limonade. Item, saulse faite avec du jus de citron.": None,
    "Limonea, limonnade.": None,
    "― Allons voir le vieux singe ! soupira Maigret, qui n'avait jamais pu sentir le juge Coméliau.": None,
    "Tu causes le céfran, mec ?": None,
    "Tu causes le céfran, mec?": None,
    "Une puissante voiture de marque étrangère stoppa au bout de l’avenue Ruysdaël, tout près de l’entrée du parc Monceau.": None,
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
    "lunette": "For glasses, French uses the plural: des lunettes, mes lunettes de soleil.",
    "économie": "Faire des économies: to save money.",
}
# Notes on a card that teaches a harmless meaning of a word that is an insult elsewhere.
WARNING_NOTES = {
    "gosse": "In Québec, « gosse » is a vulgar word for a testicle: say « enfant » or « jeune » there.",
    "tapette": "Said of a person, « tapette » is a homophobic slur, and a strong one in Québec. "
               "For the tool, « une tapette à mouches » is always safe.",
    "bamboula": "Said of a person, « bamboula » is a racist slur.",
    "chien": "« Une chienne » is a female dog; said of a woman, it is a vulgar insult.",
    "chatte": "« Un chat » is the usual word for any cat. « Chatte » is also vulgar slang for the vulva, "
              "so take care with it out of context.",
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
        # Lexique lists a few set phrases as one lemma (à l'improviste, d'ores et déjà).
        "type": "expression" if " " in lemma else "word",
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
        for extra in (PLURAL_NOTES.get(lemma), WARNING_NOTES.get(lemma)):
            if extra:
                entry["notes"] = f"{entry['notes']} {extra}" if entry.get("notes") else extra
    register = REGISTER_FIXES.get((lemma, POS[cgram][1])) or register_for(first_tags)
    if register and (lemma, POS[cgram][1]) not in NO_REGISTER:
        entry["register"] = register
    regions = {region_for(set(s.get("tags", []))) for s in senses[:3]}
    if regions == {"qc"} and (lemma, POS[cgram][1]) not in NO_REGION:
        entry["region"] = "qc"

    # Examples for the meanings on the card come first.
    shown = [s for s in senses if clean_gloss(s["glosses"][-1].strip()) in glosses]
    # Only examples that show one of the card's first meanings (see fit_examples.py).
    fitting = lambda x: fit_examples.fits(glosses, x, lemma)
    examples = examples_for(shown + [s for s in senses if s not in shown], fitting) if lemma not in NO_EXAMPLES else []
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
    parser.add_argument("--limit", type=int, default=20000)
    parser.add_argument("--version", type=int, default=1)
    parser.add_argument("--extend", action="store_true",
                        help="keep the shipped entries as they are and add new words after them, up to --limit in all")
    args = parser.parse_args()

    ranked, genders = read_lexique(args.lexique)
    core = json.loads((DECK_DIR / "core.json").read_text(encoding="utf-8"))
    core_terms = {e["term"] for e in core["entries"]}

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
        "license": "CC BY-SA 4.0. Frequencies and genders from Lexique 4.15 (New, Pallier et al.); "
        "glosses, examples and synonyms from English Wiktionary via Kaikki.org (wiktextract, Tatu Ylonen).",
        "entries": entries,
    }
    if args.extend:
        out.write_text(json.dumps(deck, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
    else:
        out.write_text(json.dumps(deck, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
    print(f"{len(entries)} entries -> {out} ({out.stat().st_size // 1024} KiB)", file=sys.stderr)


if __name__ == "__main__":
    main()
