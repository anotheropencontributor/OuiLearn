# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
#
# Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
# the GPL allows.

"""The topics of the reading texts, for the links between a text and the pages of its topics.

A text is listed under a topic when it uses a fair number of its words, or when the topic is what it is
about: the animals of a fable, the weather of a poem. A text that isn't here has the `topics` written with
it, or arts and culture.
"""

# text id: topic ids, the main one first
TOPICS = {
    "texto-de-montreal": ["weather", "texting", "leisure"],
    "mot-sur-le-frigo": ["daily", "food"],
    "petites-annonces": ["shopping", "housing"],
    "grenouille-boeuf-simple": ["animals", "culture"],
    "laitiere-simple": ["money", "animals", "culture"],
    "corbeau-renard-simple": ["animals", "food", "culture"],
    "loup-cigogne-simple": ["animals", "health", "culture"],
    "chien-fromage-simple": ["animals", "food", "culture"],
    "cigale-fourmi-simple": ["animals", "weather", "culture"],
    "soleil-mariage-simple": ["weather", "culture"],
    "poule-oeufs-or-simple": ["animals", "money", "culture"],
    "lion-rat-simple": ["animals", "culture"],
    "renard-bouc-simple": ["animals", "culture"],
    "poupee-cire-simple": ["weather", "culture"],
    "courriel-proprietaire": ["housing"],
    "carte-postale-bretagne": ["travel", "weather", "leisure"],
    "lievre-tortue-simple": ["animals", "culture"],
    "rat-ville-champs-simple": ["animals", "food", "town", "culture"],
    "cabane-a-sucre": ["food", "leisure", "weather"],
    "laboureur-enfants-simple": ["work", "money", "culture"],
    "renard-cigogne-simple": ["animals", "food", "culture"],
    "meunier-ane-simple": ["animals", "people", "culture"],
    "renart-anguilles-simple": ["animals", "food", "culture"],
    "petits-poissons-simple": ["animals", "food", "emotions", "culture"],
    "belle-cheveux-or-simple": ["animals", "emotions", "culture"],
    "cadichon-simple": ["animals", "food", "shopping", "culture"],
    "prince-desir-simple": ["emotions", "culture"],
    "loup-agneau-simple": ["animals", "law", "culture"],
    "chene-roseau-simple": ["environment", "weather", "culture"],
    "voitures-centre-ville": ["town", "environment"],
    "loup-chien-simple": ["animals", "culture"],
    "chat-botte-simple": ["animals", "culture"],
    "chevre-seguin-simple": ["animals", "culture"],
    "premier-juillet": ["housing", "town"],
    "bisclavret-simple": ["emotions", "animals", "culture"],
    "oiseau-bleu-simple": ["animals", "emotions", "culture"],
    "cendrillon-simple": ["housing", "emotions", "culture"],
    "tour-du-monde-simple": ["travel", "culture"],
    "belle-bete-simple": ["emotions", "culture"],
    "chasse-galerie-simple": ["travel", "culture"],
    "eveque-chandeliers-simple": ["law", "culture"],
    "lupin-arrestation-simple": ["travel", "law", "culture"],
    "parure-simple": ["money", "emotions", "culture"],
    "derniere-classe-simple": ["education", "culture"],
    "chanson-d-automne": ["weather", "emotions", "culture"],
    "il-pleure": ["weather", "emotions", "culture"],
    "cigale-fourmi": ["animals", "weather", "culture"],
    "demain-des-laube": ["travel", "emotions", "culture"],
    "vingt-mille-lieues": ["travel", "animals", "culture"],
    "soir-d-hiver": ["weather", "emotions", "culture"],
    "corbeau-renard": ["animals", "food", "culture"],
    "lion-rat": ["animals", "culture"],
    "charte-canadienne": ["law", "politics"],
    "loup-agneau": ["animals", "law", "culture"],
    "chene-roseau": ["environment", "weather", "culture"],
    "lievre-tortue": ["animals", "culture"],
    "memoires-ane": ["animals", "people", "culture"],
    "chevre-de-monsieur-seguin": ["animals", "culture"],
    "candide-jardin": ["work", "culture"],
    "albatros": ["animals", "travel", "culture"],
    "germinal-ouverture": ["work", "weather", "culture"],
    "maria-chapdelaine": ["people", "weather", "culture"],
    "au-voleur": ["money", "law", "culture"],
    "la-parure": ["money", "emotions", "culture"],
    "la-grive": ["animals", "environment", "culture"],
    "la-madeleine": ["food", "culture"],
    "la-presse-parent": ["news", "politics"],
    "papineau-saint-laurent": ["politics"],
    "combray": ["daily", "culture"],
}
