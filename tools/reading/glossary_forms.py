# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: CC-BY-SA-4.0
#
# Written for OuiLearn and licensed CC BY-SA 4.0, like the decks it goes into (docs/LICENSING.md).

"""How a glossary entry is written in its text, by text, where the reader can't find it by its term.

The reader finds an entry written as in the text, or a single word in its dictionary form (« se faner »
on « se fane »). It doesn't work out an expression around a conjugated verb, where other words can come
in between or change (« tailler sa plume » is « taille encore ma plume »), or the feminine of a word
whose part of speech it can't tell (« nulle »). Those are written out here, in as few words as hold the
expression together, so the words around them still open on their own: « rendent le change » without
its « leur ».

An elided last word is written in full, as in a term: « ne laisse pas de » is found in « ne laisse pas
d'être ». The build adds the forms to the glossary item as "forms", and refuses one the text doesn't
have. WordMarksTest fails on an expression that nothing in its text opens.
"""

GLOSSARY_FORMS = {
    "renart-anguilles-simple": {"faire le mort": ["fait le mort"]},
    "au-clair-de-la-lune": {"battre le briquet": ["bat le briquet"]},
    "a-la-claire-fontaine": {"avoir le cœur à": ["as le cœur à"]},
    "il-pleure": {"nul": ["nulle"]},
    "corbeau-renard": {"ne pas se sentir de joie": ["ne se sent pas de joie"]},
    "lion-rat": {
        "faire foi de": ["feront foi"],
        "avoir affaire de": ["eût affaire"],
    },
    "charte-canadienne": {
        "porter atteinte à": ["porté atteinte à"],
        "ne faire acception de personne": ["ne fait acception de personne"],
    },
    "chene-roseau": {"avoir sujet de": ["avez bien sujet de"]},
    "lievre-tortue": {"renvoyer aux calendes": ["renvoie aux calendes"]},
    "belle-bete-souper": {"tâcher de": ["tâchez de"]},
    "sous-la-pluie": {"prendre pour tel": ["prends pour tel"]},
    "zadig-destinee": {"prendre son vol": ["prenait déjà son vol"]},
    "contrat-social": {
        "ne pas laisser de": ["ne laisse pas de"],
        "dériver de": ["dérive"],
        "être fondé à": ["est fondé à"],
    },
    "lettres-au-peuple": {"prendre à témoin": ["prend à témoin"]},
    "renan-nation": {"être disposé à": ["est disposé à"]},
    "tyrannie-majorite": {"être en butte à": ["est en butte à"]},
    "barbier-calomnie": {
        "venir à bout de": ["viendrait à bout de"],
        "s'y prendre": ["s'y prenant"],
        "plat": ["plate"],
    },
    "esprit-des-lois": {"être porté à": ["est porté à"]},
    "monologue-figaro": {
        "se donner la peine de": ["vous êtes donné la peine de"],
        "gêner le cours": ["gêne le cours"],
        "tailler sa plume": ["taille encore ma plume"],
        "tenir à quelque chose": ["tienne à quelque chose"],
    },
    "priere-a-dieu": {
        "avoir en exécration": ["ont en exécration"],
        "passager": ["passagère"],
    },
    "j-accuse": {"se rendre complice": ["s'être rendu complice"]},
    "au-voleur": {
        "n'avoir plus que faire": ["n'ai plus que faire"],
        "faire le coup": ["ait fait le coup"],
        "avoir part à": ["ont part"],
    },
    "union-ouvriere": {"faire cas de": ["fera plus aucun cas de"]},
    "lettre-lauzun": {
        "combler de joie": ["comble de joie"],
        "jeter sa langue aux chiens": ["Jetez-vous votre langue aux chiens"],
    },
    "angeline-montbrun": {"prendre à part": ["prit à part"], "rendre justice": ["rendent justice"]},
    "conversations-emilie": {
        "prendre garde": ["pris garde"],
        "ne faire aucun cas de": ["ne font aucun cas de"],
        "tenir des propos": ["tenir ces propos"],
    },
    "belle-aux-cheveux-d-or": {"avoir sujet de": ["avez sujet de"], "rien qui vaille": ["rien fait qui vaille"]},
    "servitude-volontaire": {"être résolu de": ["Soyez résolus de"]},
    "origine-inegalite": {"enclore": ["enclos"]},
    "egalite-hommes-femmes": {"rendre le change": ["rendent le change"]},
    "autorite-politique": {
        "l'emporter sur": ["l'emporte sur"],
        "secouer le joug": ["secouent le joug"],
    },
    "discours-methode": {"avoir coutume de": ["ont point coutume de"]},
    "la-grive": {"mettre à profit": ["Mettons à profit"]},
    "train-en-retard": {"venir chercher": ["viens te chercher"]},
    "affiche-poubelles": {"se permettre de": ["me permets donc de"]},
    "cite-des-dames-simple": {"dire du mal de": ["disait beaucoup de mal des"]},
    "chene-roseau-simple": {"avoir de quoi": ["as vraiment de quoi"]},
    "la-parure": {"avoir affaire à": ["eut affaire aux"]},
    "perroquet-madame-gagnon": {"s'occuper de": ["s'occupe de"]},
    "repondre-a-tous": {"être gonflé": ["est gonflée"]},
    "nuit-en-souffleuse": {"envoyer la main": ["envoie la main", "envoyez-lui la main"]},
    "boite-a-livres": {
        "en dire long sur": ["en dit long sur"],
        "tenir en": ["tient en"],
        "hausser les épaules": ["hausse les épaules"],
    },
    "la-carotte": {"dispenser de": ["dispense de"]},
    "rendez-moi-mon-vous": {"s'en remettre": ["s'en est remis"]},
    "trop-beau-pour-etre-vrai": {
        "y aller de": ["y va de"],
        "se faire l'écho de": ["s'en fait l'écho"],
        "tenir de": ["tenez-vous cela", "tiens ça d'où"],
    },
    "quatrieme-etage": {
        "il m'arrivait de": ["Il m'arrivait bien de"],
        "en vouloir à": ["lui en vouloir", "lui en voulus"],
        "advenir de": ["adviendrait de"],
        "prendre garde de": ["prenant garde de"],
    },
    "file-d-attente": {
        "prendre goût à": ["y prendre goût"],
        "se gâter": ["se gâte"],
        "faire commerce de": ["en font commerce"],
        "tenir registre de": ["tenons registre"],
        "songer à": ["y avons plus songé"],
    },
}
