# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: CC-BY-SA-4.0
#
# Written for OuiLearn and licensed CC BY-SA 4.0, like the decks it goes into (docs/LICENSING.md).

"""The card a glossary word opens, by text, where the reader can't tell it from the meanings alone.

A glossary word opens its card when the glossary names the card's word in brackets, « pousse »
"grows (pousser)", or when one of the card's meanings shares a word with the glossary's
(GlossaryCards in core/reading). These are the words where neither says so but the card means the
same: « fade » glossed "dull, flat" is the card for tasteless. A card is also named here where the
reader picks another word in the sentence (« tonne » glossed "thunders (tonner)" is not the noun
« tonne »). An empty card keeps the text's meaning only, for a word the decks have only as another
word (« brève » here is the adjective, short-lived, and the decks only have the noun « une brève »).

The build adds the card to the glossary item as "card", and refuses one for a word the text's
glossary doesn't have or a card the decks don't have.
"""

GLOSSARY_CARDS = {
    "mot-sur-le-frigo": {
        "croquettes": "lx-croquette-noun",
    },
    "grenouille-boeuf-simple": {
        "bœuf": "lx-boeuf-noun",
    },
    "carte-postale-bretagne": {
        "coquillages": "lx-coquillage-noun",
    },
    "rat-ville-champs-simple": {
        "déranger": "lx-deranger-verb",
    },
    "loup-agneau-simple": {
        "affamé": "lx-affame-adj",
    },
    "cite-des-dames-simple": {
        "dire du mal de": "dire-du-mal-de",
        "défauts": "lx-defaut-noun",
    },
    "voitures-centre-ville": {
        "artisans": "lx-artisan-noun",
    },
    "premier-juillet": {
        "divans": "lx-divan-noun",
    },
    "loup-chien-simple": {
        "pelé": "lx-pele-adj",
    },
    "bisclavret-simple": {
        "sage": "lx-sage-noun",
    },
    "oiseau-bleu-simple": {
        "bijoux": "lx-bijou-noun",
    },
    "ourson-simple": {
        "élevée": "lx-elever-verb",
    },
    "rose-latulipe-simple": {
        "le père Latulipe": "",
        "fondait": "lx-fondre-verb",
    },
    "tour-du-monde-simple": {
        "policier": "lx-policier-noun",
    },
    "chasse-galerie-simple": {
        "courir la chasse-galerie": "",
        "formule": "lx-formule-noun",
        "blonde": "blonde",
        "gelées": "lx-geler-verb",
    },
    "sophie-poupee": {
        "antichambre": "lx-antichambre-noun",
    },
    "a-la-claire-fontaine": {
        "maîtresse": "lx-maitresse-noun",
        "rosier": "lx-rosier-noun",
        "amitiés": "lx-amitie-noun",
    },
    "fantome-opera-simple": {
        "représentation": "lx-representation-noun",
        "détourner": "lx-detourner-verb",
    },
    "derniere-classe-simple": {
        "bouleversé": "lx-bouleverser-verb",
    },
    "chanson-d-automne": {
        "suffocant": "lx-suffocant-adj",
    },
    "roses-de-saadi": {
        "odorant": "lx-odorant-adj",
    },
    "cigale-fourmi": {
        "subsister": "lx-subsister-verb",
    },
    "ma-boheme": {
        "élastiques": "lx-elastique-noun",
    },
    "soir-d-hiver": {
        "vitre": "lx-vitre-noun",
    },
    "loi-1905": {
        "édicter": "lx-edicter-verb",
        "hospice": "lx-hospice-noun",
        "subventionner": "lx-subventionner-verb",
        "disposition": "lx-disposition-noun",
    },
    "corbeau-renard": {
        "plumage": "lx-plumage-noun",
    },
    "lion-rat": {
        "abonder": "lx-abonder-verb",
        "accourir": "lx-accourir-verb",
    },
    "la-vie-profonde": {
        "pleurs": "lx-pleur-noun",
    },
    "hiver-blanc": {
        "immaculés": "lx-immacule-adj",
        "pan": "lx-pan-noun",
    },
    "declaration-femme": {
        "constituer en": "lx-constituer-verb",
        "demeure": "lx-demeurer-verb",
        "admissible": "lx-admissible-adj",
        "concourir à": "lx-concourir-verb",
    },
    "constitution-1958": {
        "tricolore": "lx-tricolore-adj",
    },
    "memoires-ane": {
        "bête": "bete-stupid",
        "docile": "lx-docile-adj",
    },
    "chene-roseau": {
        "redoutable": "lx-redoutable-adj",
        "épouvantable": "lx-epouvantable-adj",
    },
    "belle-bete-souper": {
        "tâcher de": "lx-tacher-verb",
        "frémir": "lx-fremir-verb",
        "obligé": "lx-oblige-adj",
    },
    "universite-laval": {
        "instruction": "lx-instruction-noun",
        "insensée": "lx-insense-adj",
        "bornes": "lx-borne-noun",
        "se plaire à": "lx-plaire-verb",
        "entrevue": "lx-entrevue-noun",
        "solliciter": "lx-solliciter-verb",
        "précédent": "lx-precedent-noun",
    },
    "chevre-de-monsieur-seguin": {
        "plus de corde": "",
        "plus de pieu": "",
        "clos": "",
        "aplomb": "lx-aplomb-noun",
        "sabots": "lx-sabot-noun",
        "bel": "lx-beau-adj",
        "gambader": "lx-gambader-verb",
        "coquine": "lx-coquin-noun",
        "étable": "lx-etable-noun",
        "ravissement": "lx-ravissement-noun",
        "maquis": "lx-maquis-noun",
        "trompe": "lx-trompe-noun",
        "pourvu que": "pourvu-que",
    },
    "zadig-destinee": {
        "pêcheur": "lx-pecheur-noun",
    },
    "universite-laval": {
        "Laval": "",
    },
    "vaisseau-d-or": {
        "massif": "lx-massif-adj",
        "proue": "lx-proue-noun",
        "trompeur": "lx-trompeur-adj",
        "profane": "lx-profane-adj",
        "brève": "",
    },
    "dormeur-du-val": {
        "mousser": "lx-mousser-verb",
        "verdure": "lx-verdure-noun",
        "chaudement": "lx-chaudement-adv",
    },
    "albatros": {
        "mime": "lx-mimer-verb",
    },
    "lingenu-lecture": {
        "éclairé": "lx-eclaire-adj",
    },
    "enivrez-vous": {
        "brise": "lx-briser-verb",
        "martyrisé": "lx-martyriser-verb",
    },
    "contrat-social": {
        "dériver de": "lx-deriver-verb",
        "être fondé à": "lx-fonde-adj",
        "recouvrer": "lx-recouvrer-verb",
    },
    "renan-nation": {
        "être disposé à": "lx-dispose-adj",
    },
    "tyrannie-majorite": {
        "être en butte à": "lx-butte-noun",
    },
    "maria-chapdelaine": {
        "berge": "lx-berge-noun",
    },
    "hugo-misere": {
        "gouvernant": "",
        "messieurs": "lx-monsieur-noun",
        "réclamation": "lx-reclamation-noun",
        "faubourg": "lx-faubourg-noun",
        "infect": "lx-infect-adj",
    },
    "germinal-ouverture": {
        "gourde": "",
        "tantôt": "lx-tantot-adv",
    },
    "barbier-calomnie": {
        "piano": "",
        "écarter": "lx-ecarter-verb",
        "tonne": "lx-tonner-verb",
        "crescendo": "lx-crescendo-adv",
        "raser": "lx-raser-verb",
        "filer": "lx-filer-verb",
    },
    "esprit-des-lois": {
        "magistrature": "lx-magistrature-noun",
        "législateur": "lx-legislateur-noun",
    },
    "remarques-patriotiques": {
        "déplorable": "lx-deplorable-adj",
        "rigueur": "lx-rigueur-noun",
    },
    "femme-reveille-toi": {
        "patrimoine": "tp-patrimoine",
        "étendards": "lx-etendard-noun",
    },
    "monologue-figaro": {
        "disgrâce": "lx-disgrace-noun",
        "retraite": "lx-retraite-noun",
    },
    "mare-au-diable": {
        "une faible part": "",
        "domaine": "lx-domaine-noun",
    },
    "un-coeur-simple": {
        "tout le long du jour": "",
        "servante": "lx-servant-noun",
        "engraisser": "lx-engraisser-verb",
        "pyramidal": "lx-pyramidal-adj",
        "poli": "",
    },
    "sous-la-pluie": {
        "discours": "lx-discours-noun",
        "somnoler": "lx-somnoler-verb",
        "s'échauffer": "lx-echauffer-verb",
    },
    "priere-a-dieu": {
        "décret": "lx-decret-noun",
        "cierge": "lx-cierge-noun",
        "insensé": "lx-insense-adj",
    },
    "j-accuse": {
        "inconscient": "lx-inconscient-adj",
        "machination": "lx-machination-noun",
        "iniquité": "lx-iniquite-noun",
        "enflammé": "lx-enflammer-verb",
        "compromis": "lx-compromettre-verb",
    },
    "au-voleur": {
        "troublé": "lx-troubler-verb",
        "enlevé": "lx-enlever-verb",
    },
    "tirade-du-nez": {
        "en somme": "en-somme",
        "magistral": "lx-magistral-adj",
        "triton": "",
        "articulé": "lx-articuler-verb",
    },
    "union-ouvriere": {
        "pas de suite dans les idées": "",
        "paria": "lx-paria-noun",
        "rémission": "lx-remission-noun",
        "volontaire": "lx-volontaire-adj",
    },
    "lettre-lauzun": {
        "étourdissante": "lx-etourdissant-adj",
        "se résoudre à": "lx-resoudre-verb",
        "fade": "lx-fade-adj",
    },
    "angeline-montbrun": {
        "prendre à part": "",
        "n'importe": "",
        "déprécier": "lx-deprecier-verb",
        "extravagance": "lx-extravagance-noun",
        "prophétesses": "lx-prophete-noun",
        "confidente": "lx-confident-noun",
    },
    "conversations-emilie": {
        "une fois": "",
        "se soucier de": "lx-soucier-verb",
        "se glorifier": "lx-glorifier-verb",
    },
    "la-presse-parent": {
        "devoirs": "lx-devoir-noun",
        "pour avoir eu": "",
        "savoir-vivre": "lx-savoir-vivre-noun",
        "écervelés": "lx-ecervele-noun",
    },
    "la-parure": {
        "faits pour": "",
        "attachés": "",
        "coupés": "",
        "cela, une belle": "",
        "froissé": "",
        "avoir affaire à": "",
        "finesse": "lx-finesse-noun",
        "préfecture": "tp-prefecture",
        "sou": "lx-sou-noun",
    },
    "belle-aux-cheveux-d-or": {
        "à cause que": "",
        "prendre garde": "",
        "tant qu'il l'éveilla": "",
        "avoir sujet de": "",
        "laquais": "lx-laquais-noun",
        "malice": "lx-malice-noun",
        "favori": "lx-favori-adj",
        "cabinet": "lx-cabinet-noun",
        "civilité": "lx-civilite-noun",
        "entassés": "lx-entasser-verb",
        "collation": "lx-collation-noun",
        "revaloir": "lx-revaloir-verb",
        "ténébreuse": "lx-tenebreux-adj",
        "fiole": "lx-fiole-noun",
        "bouchée": "lx-boucher-verb",
        "réjouissances": "lx-rejouissance-noun",
    },
    "je-vis-je-meurs": {
        "seiche": "lx-secher-verb",
    },
    "origine-inegalite": {
        "antérieur": "lx-anterieur-adj",
    },
    "autorite-politique": {
        "borne": "lx-borne-noun",
        "soûmis": "lx-soumettre-verb",
        "déférer": "lx-deferer-verb",
    },
    "sido": {
        "une fois que": "",
        "coquetteries": "lx-coquetterie-noun",
        "exhumée": "lx-exhumer-verb",
        "rompu": "lx-rompre-verb",
    },
    "discours-methode": {
        "et ainsi que": "",
        "fort": "lx-fort-adv",
        "présumé": "lx-presumer-verb",
    },
    "morale-interet": {
        "revers": "lx-revers-noun",
        "égoïsme": "lx-egoisme-noun",
    },
    "la-grive": {
        "percée": "lx-percee-noun",
    },
    "la-madeleine": {
        "appréhender": "lx-apprehender-verb",
    },
    "esprit-de-conversation": {
        "émigrés": "lx-emigre-noun",
        "bien-être": "lx-bien-etre-noun",
        "réciproquement": "lx-reciproquement-adv",
        "vivacité": "lx-vivacite-noun",
    },
    "papineau-saint-laurent": {
        "iniquité": "lx-iniquite-noun",
        "bienveillante": "lx-bienveillant-adj",
        "blâme": "lx-blame-noun",
    },
    "princesse-de-cleves": {
        "héritières": "lx-heritier-noun",
        "le bien": "lx-bien-noun",
        "défiance": "lx-defiance-noun",
    },
    "ardoise-du-cafe": {
        "petit déjeuner": "breakfast",
    },
    "train-en-retard": {
        "horaires": "tp-horaires",
    },
    "cendrillon-simple": {
        "travaux": "",
    },
    "laboureur-enfants-simple": {
        "courage": "",
    },
    "chene-roseau-simple": {
        "avoir de quoi": "avoir-de-quoi",
        "une fois la tempête passée": "",
    },
    "cadichon-simple": {
        "salades": "",
    },
    "prince-desir-simple": {
        "en route": "",
    },
    "louise-michel-proces": {
        "jamais voulu que": "",
    },
    "ou-est-le-gateau": {
        "policière": "lx-policier-noun",
    },
    "la-valise-grise": {
        "exprès": "lx-expres-adv",
    },
    "repondre-a-tous": {
        "étiqueté": "lx-etiqueter-verb",
        "conforme à": "lx-conforme-adj",
        "personnel": "lx-personnel-noun",
        "précédent": "lx-precedent-adj",
    },
    "nuit-en-souffleuse": {
        "cabine": "",
    },
    "boite-a-livres": {
        "cache": "lx-cacher-verb",
        "codes-barres": "lx-code-barres-noun",
        "courage": "lx-courage-noun",
    },
    "trop-beau-pour-etre-vrai": {
        "Taché": "",
        "voyage": "lx-voyager-verb",
    },
    "quatrieme-etage": {
        "mort": "lx-mort-adj",
    },
    "file-d-attente": {
        "avance": "lx-avancer-verb",
    },
}
