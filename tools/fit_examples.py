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
word from one of the card's first two meanings, and only if its French has the card's own word:
« Désolée », the adjective, is no example for the verb « désoler », nor « ma commande » for
« commander » (Readings). Cards from A1 to B1 left without an example get one from the lessons, where
the same checks hold and the French is written for learners. tools/own_examples.tsv replaces the
examples of cards that had none left for the meaning they show, or none fit for the card's level.

    python3 tools/fit_examples.py            # rewrite frequency.json in place
    python3 tools/fit_examples.py --check    # list what would change and fail if anything would

build_frequency_deck.py applies the meaning check with fits(); this script does the rest, and build_decks.py runs it.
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
    # « Ma grande », "my dear", is its third meaning.
    ("grand", "Ça va, ma grande ?"),
    ("essayer", "J'ai essayé d'apprendre le piano."),
    ("aussi", "Mon fils est devenu aussi grand que moi."),
    ("aussi", "Il est aussi grand que moi."),
    ("chômage", "Il est au chômage depuis un an."),
    ("crochet", "On a fait un crochet par Lyon."),
    ("hypermarché", "L'hypermarché est à la sortie de la ville."),
    ("guise", "J'utilise ce pot en guise de vase."),
    ("maudit", "Mario est un maudit bon joueur."),
    ("rancune", "Sans rancune !"),
    ("guignol", "Quel guignol !"),
    ("guignol", "Vas-tu arrêter de faire le guignol ?"),
    ("découdre", "Il faut en découdre."),
    ("démêlé", "Il a eu quelques démêlés avec la justice."),
    ("fermer", "N'oublie pas de fermer le robinet."),
    ("panne", "Nous avons eu une panne de voiture."),
    ("touché", "Je suis très touchée par votre gentillesse."),
    ("guise", "Je l'ai laissé chanter à sa guise."),
    # A participle that reads as the verb here, although it could be the adjective.
    ("cuire", "Le repas cuit."),
    ("mort", "Le roi est mort."),
    # « with it » is all small words, so the check sees only « them ».
    ("avec", "Il a pris mon parapluie et il est parti avec."),
    # The topic card « né » teaches « être né ».
    ("né", "Je suis né à Lyon en 1998."),
    # Written for the card (own_examples.tsv), in an English that puts the meaning its own way.
    ("appartenir", "Il t'appartient de choisir."),
    ("faire", "Il fait froid ce matin."),
    ("pouvoir", "Il se peut qu'il pleuve demain."),
    ("replier", "L'armée s'est repliée vers le nord."),
    ("simple", "C'est une simple question."),
    ("urgence", "Il s'est coupé le doigt, on va aux urgences."),
    ("envie", "J'ai envie d'une glace."),
    ("âge", "Quel âge as-tu ?"),
    ("faim", "J'ai faim !"),
    ("fort", "Ne parle pas si fort !"),
    ("réseau", "Il n'y a pas de réseau ici."),
    ("accompagner", "Je t'accompagne à la gare."),
    ("courant", "C'est une erreur courante."),
    ("lasagne", "Mon père a préparé des lasagnes."),
    ("piquer", "Une abeille m'a piqué au bras."),
    ("cracher", "Le lama m'a craché dessus !"),
    ("organisation", "Cette organisation aide les réfugiés."),
    ("race", "C'est quelle race de chien ?"),
    ("respiration", "Sa respiration est lente et régulière."),
    ("dé", "Lance le dé, c'est ton tour."),
    ("honorable", "Terminer quatrième, c'est tout à fait honorable."),
    ("ci", "Je préfère cette couleur-ci à l'autre."),
    ("certitude", "Une seule certitude : nous serons en retard."),
    ("allumé", "La télé est restée allumée toute la nuit."),
    ("issu", "Le mot est issu du latin."),
    ("déshonorer", "Il a peur de déshonorer sa famille."),
    ("obligatoirement", "Il faut obligatoirement réserver avant de venir."),
    ("flemme", "J'ai la flemme de cuisiner ce soir."),
    ("ultime", "C'est l'ultime étape avant la victoire."),
    ("inverse", "Elle fait toujours l'inverse de ce qu'on lui dit."),
    ("secte", "Son frère a quitté la secte après trois ans."),
    ("délinquant", "Ce centre aide des délinquants à trouver un métier."),
    ("conjugal", "Le domicile conjugal appartient aux deux époux."),
    ("opératoire", "Le bloc opératoire est au bout du couloir."),
    ("lot", "Nous avons acheté un lot de vieux outils."),
    ("extraterrestre", "Crois-tu aux extraterrestres ?"),
    ("supposition", "Ce n'est qu'une supposition de ma part."),
    ("essentiellement", "Ce plat est essentiellement composé de légumes."),
    ("monseigneur", "Monseigneur, vos invités sont arrivés."),
    ("supplément", "Il y a un supplément pour les gros bagages."),
    ("résolu", "Elle s'est avancée d'un pas résolu."),
    ("enfreindre", "Quiconque enfreint le règlement sera exclu."),
    # The English stays mild where the meaning is a strong swear word.
    ("bite", "Quelqu'un a dessiné une bite sur le mur des toilettes."),
    ("branlette", "Cet humoriste fait encore des blagues sur la branlette."),
    ("chier", "Ce pigeon va chier sur ma voiture !"),
    ("chiottes", "Après avoir mangé ce curry, j'ai passé une demi-heure aux chiottes."),
    ("enculer", "Il a crié « va te faire enculer » à l'arbitre, et il a été expulsé."),
    ("enfoiré", "Cet enfoiré est parti sans payer."),
    ("merde", "J'ai marché dans une merde de chien."),
    ("pisse", "Ça pue la pisse."),
    ("pisser", "Le chien a pissé sur le tapis."),
    ("salaud", "Ce salaud m'a volé mon vélo."),
    ("salopard", "Ce salopard a menti à tout le monde."),
    ("trouduc", "Ce trouduc s'est garé devant ma porte."),
    ("anesthésier", "Le dentiste m'a anesthésié la mâchoire."),
    ("anesthésiste", "L'anesthésiste m'a demandé de compter jusqu'à dix."),
    ("anémie", "Le manque de fer provoque une anémie."),
    ("appétissant", "Ce gâteau a l'air appétissant."),
    ("biais", "J'ai trouvé ce travail par le biais d'un ami."),
    ("bonder", "Les métros sont bondés à cette heure."),
    ("carburateur", "Le carburateur de la vieille moto est encrassé."),
    ("centrer", "Centre le titre en haut de la page."),
    ("civilisé", "Essayons d'avoir une discussion civilisée."),
    ("colorer", "Les enfants colorent l'eau avec de la peinture."),
    ("diarrhée", "Le lait lui donne la diarrhée."),
    ("distiller", "On distille cet alcool dans une vieille grange."),
    ("do", "Le morceau commence et finit par un do."),
    ("dramatiser", "Ne dramatise pas, ce n'est qu'un rhume."),
    ("délier", "Elle délia le ruban du paquet."),
    ("déshonneur", "Le chevalier préférait la mort au déshonneur."),
    ("désintoxication", "La chanteuse suit une cure de désintoxication."),
    ("elfe", "Les elfes du roman vivent dans une forêt magique."),
    ("engrais", "Cet engrais fait pousser les tomates."),
    ("faiseur", "On l'appelait le faiseur de miracles."),
    ("forain", "On a mangé des churros à la fête foraine."),
    ("frousse", "Tu m'as fichu une de ces frousses !"),
    ("fœtal", "Le médecin surveille le rythme cardiaque fœtal."),
    ("gamelle", "Le chien a vidé sa gamelle."),
    ("groupie", "Des groupies attendent le chanteur à la sortie."),
    ("gynécologue", "Elle a rendez-vous chez la gynécologue mardi."),
    ("hameçon", "Le poisson a avalé l'hameçon."),
    ("hippie", "Ses parents étaient des hippies dans les années soixante-dix."),
    ("hypnotiser", "Le magicien prétend pouvoir hypnotiser n'importe qui."),
    ("immobiliser", "Un plâtre immobilise sa jambe."),
    ("incruster", "L'artisan a incrusté des perles dans le bois."),
    ("leucémie", "Son fils a guéri d'une leucémie."),
    ("ligoter", "Les pirates ont ligoté le capitaine au mât."),
    ("lutin", "Les lutins aident le père Noël."),
    ("mobiliser", "Le syndicat a mobilisé des milliers de travailleurs."),
    ("oculaire", "Le globe oculaire est protégé par la paupière."),
    ("originaire", "Sa famille est originaire du Maroc."),
    ("procès-verbal", "Le secrétaire rédige le procès-verbal de la réunion."),
    ("pédiatrie", "Elle travaille en pédiatrie depuis cinq ans."),
    ("pédiatrique", "Elle travaille dans un service pédiatrique."),
    ("recracher", "Le bébé a recraché sa purée."),
    ("rousseur", "Elle a des taches de rousseur sur le nez."),
    ("ré", "Cette chanson commence par un ré."),
    ("rétrécir", "Ma chemise a rétréci au lavage."),
    ("soufre", "Le soufre donne une odeur désagréable à cette eau."),
    ("symboliser", "Le lion symbolise la force."),
    ("synchronisation", "La synchronisation du son est mauvaise."),
    ("synchroniser", "Synchronisons nos montres."),
    ("teindre", "Elle s'est teint les cheveux en bleu."),
    ("thoracique", "La cage thoracique protège le cœur et les poumons."),
    ("tranquillité", "J'aime la tranquillité de la campagne."),
    ("traumatisant", "Ce fut une expérience traumatisante."),
    ("tête-à-tête", "Ils ont dîné en tête-à-tête."),
    ("vanner", "Autrefois, on vannait le blé à la main."),
    ("visualiser", "Ce plan aide à visualiser la future maison."),
    ("éboueur", "Les éboueurs passent le mardi."),
    ("ébriété", "Il conduisait en état d'ébriété."),
    ("acclimater", "On a acclimaté cette plante à notre région."),
    ("anesthésiant", "Le dentiste injecte un anesthésiant."),
    ("anesthésique", "L'anesthésique agit en quelques minutes."),
    ("aspirant", "La hotte aspirante fait trop de bruit."),
    ("brio", "Elle a réussi l'examen avec brio."),
    ("cautériser", "Le médecin a cautérisé la plaie."),
    ("colonisation", "La colonisation de l'île a commencé au XVIIe siècle."),
    ("démoraliser", "Cette série de défaites a démoralisé l'équipe."),
    ("fa", "Ce fa est trop haut pour ma voix."),
    ("faiblement", "La lampe éclaire faiblement la pièce."),
    ("fertiliser", "Le fumier sert à fertiliser le sol."),
    ("fraterniser", "Les soldats ont fraternisé avec l'ennemi à Noël."),
    ("gruau", "Ce pain est fait avec de la farine de gruau."),
    ("habiliter", "Seul un notaire est habilité à signer cet acte."),
    ("honorablement", "Notre équipe a honorablement perdu."),
    ("hospitalisation", "Son hospitalisation a duré une semaine."),
    ("hématocrite", "Son hématocrite est trop bas."),
    ("idéaliser", "On idéalise souvent son enfance."),
    ("initialisation", "L'initialisation du programme prend une minute."),
    ("la", "Le hautbois donne le la à l'orchestre."),
    ("localisé", "C'est une douleur localisée, juste sous l'épaule."),
    ("légaliser", "Plusieurs pays veulent légaliser cette pratique."),
    ("maximiser", "Ils cherchent à maximiser leurs profits."),
    ("mi", "La mélodie commence par un mi."),
    ("moderniser", "La ville veut moderniser ses autobus."),
    ("moralisateur", "Épargne-moi ton ton moralisateur."),
    ("motorisé", "Les véhicules motorisés sont interdits sur ce chemin."),
    ("métastase", "Les médecins n'ont trouvé aucune métastase."),
    ("numériser", "La bibliothèque numérise ses vieux livres."),
    ("optimiser", "Ce logiciel optimise la batterie du téléphone."),
    ("orthopédique", "Il porte des semelles orthopédiques."),
    ("plagier", "L'étudiant a plagié un article entier."),
    ("rationaliser", "Il cherche à rationaliser sa peur."),
    ("reconnaissable", "Sa voix est tout de suite reconnaissable."),
    ("septicémie", "Une plaie infectée peut causer une septicémie."),
    ("stabilisateur", "Les stabilisateurs réduisent le roulis du bateau."),
    ("subventionner", "La région subventionne ce petit théâtre."),
    ("tournis", "Ce manège me donne le tournis."),
    ("visualisation", "Ce logiciel permet la visualisation des données."),
    ("énergisant", "Les boissons énergisantes m'empêchent de dormir."),
    ("forcément", "Il y aura forcément du monde samedi."),
    ("hâte", "J'ai hâte d'être en vacances !"),
    ("latin", "Le français est une langue latine."),
    ("marquer", "Marquez votre nom ici."),
    ("peur", "J'ai peur du noir."),
    # A meaning of Québec that comes after the first two.
    ("bêtise", "Il m'a crié des bêtises."),
    ("brancher", "Branche-toi, on n'a pas toute la journée."),
    ("camp", "On passe la fin de semaine au camp, dans le bois."),
    ("canne", "Ouvre une canne de tomates."),
    ("capsule", "Cette capsule explique comment recycler les piles."),
    ("chou", "Elle a collé un chou sur le cadeau."),
    ("collant", "Elle a mis un collant sur son ordinateur."),
    ("comptoir", "Laisse les clés sur le comptoir de la cuisine."),
    ("corvée", "Tout le village a participé à la corvée de nettoyage."),
    ("creux", "Le lac est très creux ici."),
    ("cru", "Il fait cru ce matin."),
    ("d'abord", "Tu as froid ? On rentre, d'abord."),
    ("gaz", "Faut mettre du gaz."),
    ("développer", "Les enfants ont développé leurs cadeaux."),
    ("doubler", "Il a doublé sa troisième année."),
    ("entrée", "L'hiver, il pellette l'entrée tous les matins."),
    ("galette", "Ma grand-mère fait des galettes à la mélasse."),
    ("gêné", "Il est trop gêné pour parler en public."),
    ("habits", "Il a loué un habit pour le mariage."),
    ("kiosque", "Passez nous voir à notre kiosque."),
    ("malin", "Attention, leur chien est malin."),
    ("mêler", "Arrête, tu me mêles."),
    ("panier", "Prends un panier à l'entrée de l'épicerie."),
    ("peser", "Pèse sur le bouton."),
    ("poche", "Je suis poche en maths."),
    ("pointe", "Je vais prendre une pointe de pizza."),
    ("ramasser", "On s'est ramassés à l'hôpital."),
    ("support", "Mets ton manteau sur un support."),
    ("urgence", "Elle a passé la nuit à l'urgence."),
    # The same on the C1 and C2 cards.
    ("piler", "Pile les patates avec du beurre."),
    ("suceur", "La puce est un suceur de sang."),
    ("demi", "Deux demis font un entier."),
    ("tanner", "Je suis tannée d'attendre."),
    ("sauvegarde", "N'oublie pas de faire une sauvegarde de tes photos."),
    ("barré", "Je ne peux pas entrer : la porte est barrée."),
    ("jongler", "Elle a jonglé toute la nuit."),
    ("repêcher", "Il a été repêché par les Canadiens."),
    ("enfantin", "Cette recette est d'une simplicité enfantine."),
    ("censure", "La censure a interdit la pièce."),
    ("galon", "Prends le galon pour mesurer le mur."),
    ("cocotte", "Les enfants ramassent des cocottes sous les sapins."),
    ("quille", "On joue aux quilles le samedi."),
    ("rapprochement", "La police a fait le rapprochement entre les deux vols."),
    ("trempe", "J'ai marché sous la pluie, je suis trempe."),
    ("caucasien", "Ces montagnes caucasiennes dépassent cinq mille mètres."),
    ("traverse", "Nous avons pris la traverse pour Lévis."),
    ("concentré", "Ajoutez une cuillère de concentré de tomate."),
    ("déformation", "C'est une déformation professionnelle : je corrige tous les menus."),
    ("empêchement", "Je ne peux pas venir, j'ai un empêchement."),
    ("postérieur", "Cette lettre est postérieure à leur mariage."),
    ("joute", "On a gagné la joute de hockey."),
    ("placarder", "Ils ont placardé les fenêtres avant la tempête."),
    ("éclosion", "Une éclosion de grippe a touché l'hôpital."),
    ("négligé", "Les négligés ont gagné le match."),
    ("marabout", "Elle est marabout le matin."),
    ("homogène", "Mélangez jusqu'à obtenir une pâte homogène."),
    ("loose", "J'ai encore raté mon train, c'est la loose !"),
    ("grave", "Ce n'est pas grave."),
    ("signe", "Il m'a fait un signe de la main."),
    ("importance", "Ça n'a pas d'importance."),
    ("appareil", "Cet appareil fait du bon café."),
    ("époux", "Les époux ont signé le registre."),
    ("bête", "C'est quoi, cette petite bête ?"),
    ("fuite", "Le voleur a pris la fuite."),
    ("hésiter", "J'hésite entre les deux."),
    ("cher", "Ces chaussures coûtent cher."),
    ("comporter", "Le test comporte dix questions."),
    ("fréquence", "Quelle est la fréquence des trains ?"),
    ("téléphonique", "Il y a eu un appel téléphonique pour toi."),
    ("aimé", "C'est une chanteuse très aimée du public."),
    ("excès", "Elle a perdu son permis pour excès de vitesse."),
    ("salutation", "Transmettez mes salutations à vos parents."),
    ("remplacement", "Le remplacement des fenêtres coûte cher."),
    ("nostalgie", "J'ai la nostalgie de mon enfance."),
    ("réglage", "Le réglage des freins prend dix minutes."),
    ("délicatesse", "Elle a posé le vase avec délicatesse."),
    ("imprudence", "Traverser le lac gelé serait une imprudence."),
    ("ferveur", "La foule chante l'hymne avec ferveur."),
    ("aigre", "Ils ont échangé des paroles aigres."),
    ("insertion", "L'insertion d'une image alourdit le document."),
    ("pitrerie", "Le singe amuse les enfants avec ses pitreries."),
    ("directeur", "Résumez l'idée directrice du texte."),
    ("reprise", "La reprise des négociations est prévue lundi."),
    ("abandon", "L'abandon du projet a déçu tout le monde."),
    ("sosie", "Tu es le sosie de cet acteur !"),
    ("astral", "L'astrologue a établi mon thème astral."),
    ("obstination", "Son obstination à tout faire seul m'inquiète."),
    ("testamentaire", "Le notaire a lu les dispositions testamentaires."),
}
# Examples whose English repeats the gloss although the French shows another word, the noun on a verb's card.
DROP = {
    ("poster", "La banque est en face de la poste."),
    ("poster", "Bonne idée. Et je passe à la poste, comme ça je fais d'une pierre deux coups."),
    ("critiquer", "Cette décision a entraîné de nombreuses critiques."),
    # The colour as a noun, which has no card of its own.
    ("vert", "Tu préfères le vert ou le bleu ?"),
    # Too crude for the app's age rating, even on a card only a search finds.
    ("bite", "Il a souri quand j'ai mis la main entre ses cuisses et je me suis mise à frotter sa grosse bite."),
    ("niquer", "J'ai envie de la niquer."),
    ("masturber", "Elle aime se masturber."),
    ("masturber", "Il se masturbe depuis deux heures."),
    ("merde", "C’est de la pure merde qui sort de mon cul."),
    ("pute", "Aller aux putes"),
}


def read_own_examples():
    """Card id -> its examples, from own_examples.tsv."""
    own = {}
    for line in Path(__file__).with_name("own_examples.tsv").read_text(encoding="utf-8").splitlines():
        if line.strip() and not line.startswith("#"):
            entry_id, fr, en, *region = line.split("\t")
            own.setdefault(entry_id, []).append({"fr": fr, "en": en, **({"region": region[0]} if region else {})})
    return own


OWN_EXAMPLES = read_own_examples()
STOP = set("to a an the of one's oneself someone something sb sth or and in on at for "
           "with from by as up out off into over etc that this it its not no".split())
IRREGULAR = {'go':['went','gone','goes','going'],'take':['took','taken','takes'],'leave':['left','leaves'],'see':['saw','seen','sees'],'make':['made','makes'],'do':['did','done','does'],'have':['had','has','having'],'say':['said','says'],'get':['got','gotten','gets'],'come':['came','comes','coming'],'give':['gave','given','gives'],'know':['knew','known','knows'],'think':['thought'],'find':['found'],'tell':['told'],'become':['became'],'feel':['felt'],'bring':['brought'],'begin':['began','begun'],'keep':['kept'],'hold':['held'],'write':['wrote','written'],'stand':['stood'],'hear':['heard'],'let':['lets'],'mean':['meant'],'meet':['met'],'run':['ran'],'pay':['paid'],'sit':['sat'],'speak':['spoke','spoken'],'lie':['lay','lain','lied'],'lead':['led'],'grow':['grew','grown'],'lose':['lost'],'fall':['fell','fallen'],'send':['sent'],'build':['built'],'understand':['understood'],'draw':['drew','drawn'],'break':['broke','broken'],'spend':['spent'],'rise':['rose','risen'],'drive':['drove','driven'],'buy':['bought'],'wear':['wore','worn'],'choose':['chose','chosen'],'eat':['ate','eaten'],'drink':['drank','drunk'],'sleep':['slept'],'sell':['sold'],'teach':['taught'],'catch':['caught'],'fight':['fought'],'throw':['threw','thrown'],'forget':['forgot','forgotten'],'swim':['swam'],'sing':['sang','sung'],'fly':['flew','flown','flies'],'hide':['hid','hidden'],'shake':['shook'],'steal':['stole','stolen'],'bite':['bit','bitten'],'freeze':['froze','frozen'],'wake':['woke','woken'],'ride':['rode','ridden'],'feed':['fed'],'hang':['hung'],'shoot':['shot'],'dig':['dug'],'bear':['bore','born','borne'],'child':['children'],'man':['men'],'woman':['women'],'person':['people'],'foot':['feet'],'tooth':['teeth'],'mouse':['mice'],'good':['better','best'],'bad':['worse','worst'],'overcome':['overcame'],'light':['lit'],'sink':['sank','sunk'],'win':['won'],'ring':['rang','rung'],'die':['died','dead','death'],'be':['was','were','been','am','is','are']}


def _stem(word):
    w = word.lower()
    if len(w) > 4 and w[-3:] in ("ies", "ied"):
        w = w[:-3] + "y"
    for suffix in ("ing", "ed", "es", "s", "e"):
        if len(w) > (3 if suffix in ("s", "e") else 4) and w.endswith(suffix) and not (suffix == "s" and w.endswith("ss")):
            w = w[: -len(suffix)]
            # « getting » and « stopped » are « get » and « stop ».
            if suffix in ("ing", "ed") and len(w) > 3 and w[-1] == w[-2] and w[-1] not in "aeioulszf":
                w = w[:-1]
            return w
    return w


def _keys(gloss):
    words = [w for w in re.findall(r"[a-zA-Z]+", re.sub(r"\([^)]*\)", "", gloss)) if w.lower() not in STOP and len(w) > 1]
    out = set()
    for w in words:
        # The whole word too: "live" starts "livestream", and "liv" is too short to count for that.
        out.update((w.lower(), _stem(w)))
        out.update(_stem(x) for x in IRREGULAR.get(w.lower(), []))
    return out


def names_form(gloss, term):
    """Whether a gloss starts with the form it needs: « (les restes) leftovers », « (se rendre) to surrender », « (le) shelf »."""
    label = re.match(r"\(([^)]*)\)", gloss)
    stem = re.sub(r"^(se |s')", "", term.lower())[:3]
    return bool(label) and any(w in {"le", "la", "les", "un", "une"} or w.startswith(stem)
                               for w in re.findall(r"[^\W\d_]+", label.group(1).lower()))


def fits(glosses, example, term=None):
    """True when the example's English uses a word from one of the first two glosses, or from one that needs a form."""
    if term is not None and (term, example["fr"]) in KEEP:
        return True
    if term is not None and (term, example["fr"]) in DROP:
        return False
    if not glosses or not _keys(glosses[0]):
        # A gloss made only of small words ("not", "as") can't be checked this way.
        return True
    shown = glosses[:2] + [g for g in glosses[2:] if term is not None and names_form(g, term)]
    keys = set().union(*(_keys(g) for g in shown))
    words = {_stem(w) for w in re.findall(r"[a-zA-Z]+", example["en"])}
    # A longer key also counts at the start of a compound: "head" in "headache".
    return bool(keys & words) or any(w.startswith(k) for k in keys if len(k) >= 4 for w in words)


DETERMINERS = set("le la les l un une des du de d au aux mon ma mes ton ta tes son sa ses notre nos votre vos "
                  "leur leurs ce cet cette ces quel quelle quels quelles".split())
LEVELS = ["A1", "A2", "B1", "B2", "C1", "C2"]
# « le », « la », « les » and « l' » after these are object pronouns, not articles: « je vous la passe ».
CLITICS = set("je j tu il elle on nous vous ils elles me m te t se s ne n lui leur y en".split())
# Before a verb: « il marche » is « marcher », not « une marche ».
SUBJECTS = set("je j tu il elle on ils elles me m te t se s ne n lui leur".split())
AVOIR = set("ai as a avons avez ont avais avait avions aviez avaient aurai auras aura aurons aurez auront "
            "aurais aurait aurions auriez auraient aie aies ait ayons ayez aient eu eus eut avoir ayant".split())
ETRE = set("suis es est sommes êtes sont étais était étions étiez étaient serai seras sera serons serez seront "
           "serais serait serions seriez seraient sois soit soyons soyez soient fus fut furent être étant".split())
# « t' » before « es » is also « tu » in speech: « t'es foutu ».
REFLEXIVE = {"me", "m", "te", "se", "s"}
# The passé simple of « être » tells of an event: « il fut condamné » is the verb.
PASSIVE = {"fus", "fut", "furent"}
# Words that can stand between an auxiliary and its participle: « je me suis beaucoup attaché ».
BETWEEN = set("pas plus jamais encore déjà bien tout toujours beaucoup vraiment souvent trop mal enfin presque "
              "rien point guère aussi même je tu il elle on nous vous ils elles t".split())
# Verbs whose compound tenses take « être »: « tu es parti » is « partir », not the adjective « parti ».
ETRE_VERBS = set("aller arriver partir repartir venir revenir devenir parvenir intervenir survenir entrer rentrer "
                 "sortir ressortir monter remonter descendre redescendre naître mourir décéder tomber retomber "
                 "rester retourner passer apparaître".split())
# After a determiner, these show that the word was a noun: « le vert ou le bleu ».
NOUN_ENDS = set("ou et de d du des est sont a ont qui que".split())


def _tokens(text):
    return re.findall(r"[a-zàâçéèêëîïôûùüÿœæ-]+", text.lower().replace("’", "'"))


class Readings:
    """Which card a word of a sentence belongs to, from forms.json and the decks' own terms.

    A form shared by several cards (« désolée »: désoler and désolé; « commande »: commander and
    une commande) goes to the one its neighbours point to. A participle that has an adjective card of
    its own is the verb only in a compound tense (« elle a désolé », « tu es parti », « ils se sont
    perdus ») or a passive with « été » or « par »; after « être » on its own, « très » or nothing, it is
    the adjective (« je suis ravi », « trafic très perturbé »)."""

    def __init__(self):
        self.forms = json.loads((DECK_DIR / "forms.json").read_text(encoding="utf-8"))["forms"]
        self.pos, self.lemma, self.by_term = {}, {}, {}
        for name in ("frequency.json", "core.json", "topics.json"):
            for e in json.loads((DECK_DIR / name).read_text(encoding="utf-8"))["entries"]:
                self.pos[e["id"]] = e.get("pos")
                self.lemma[e["id"]] = re.sub(r"^(se |s')", "", e["term"].lower())
                for term in [e["term"]] + e.get("feminine", []):
                    self.by_term.setdefault(term.lower(), []).append(e["id"])

    def of(self, word):
        """Every card the spelling can belong to, most frequent first; "*" is the grammar word."""
        return self.forms.get(word) or self.by_term.get(word, [])

    @staticmethod
    def _participle_of(adjective, verb):
        """« ravi » looks like the participle of « ravir », « limité » of « limiter », « désolant » of
        « désoler »; « inquiet » isn't « inquiéter »'s and « dur » isn't « durer »'s."""
        return (len(verb) > 4 and adjective[:len(verb) - 3] == verb[:len(verb) - 3]
                and (adjective[-1] in "éiuts" or adjective.endswith("ant")))

    @staticmethod
    def _auxiliary(tokens, i):
        """The word before tokens[i] once adverbs and inverted subjects are left out, and the one before
        that: « j'ai pas encore bouffé » gives « ai », « où as-tu caché » gives « as »."""
        before = [w for t in tokens[:i] for w in t.split("-") if w]
        while before and before[-1] in BETWEEN:
            before.pop()
        return (before[-1] if before else ""), (before[-2] if len(before) > 1 else ""), (before[-3] if len(before) > 2 else "")

    def _verb_participle(self, tokens, i, verb):
        aux, clitic, subject = self._auxiliary(tokens, i)
        if aux in AVOIR or aux == "été" or aux in PASSIVE:
            return True
        if aux in ETRE and (clitic in REFLEXIVE or (clitic == "t" and subject == "tu")
                            or self.lemma.get(verb) in ETRE_VERBS):
            return True
        return i + 1 < len(tokens) and tokens[i + 1] == "par"

    def fits(self, tokens, i, card):
        """False when the words around tokens[i] show it belongs to another of its cards."""
        word, readings = tokens[i], self.of(tokens[i])
        others = {self.pos.get(r) for r in readings if r != card}
        prev = tokens[i - 1] if i else ""
        article = prev in DETERMINERS and not (prev in ("le", "la", "les", "l") and i > 1 and tokens[i - 2] in CLITICS)
        pos = self.pos.get(card)
        if pos == "verbe":
            if article and others & {"nom", "adjectif"}:
                return False
            adjective = next((r for r in readings if r != card and self.pos.get(r) == "adjectif"
                              and self._participle_of(self.lemma[r], self.lemma[card])), None)
            if adjective and prev not in SUBJECTS | {"qui", "ça"} and not self._verb_participle(tokens, i, card):
                return word.endswith("ant") and prev == "en"
        elif pos == "adjectif":
            verb = next((r for r in readings if r != card and self.pos.get(r) == "verbe"), None)
            if verb and self._verb_participle(tokens, i, verb) and not article:
                return False
            if article and "nom" in others and (i + 1 == len(tokens) or tokens[i + 1] in NOUN_ENDS):
                return False
        elif pos == "nom":
            if not article and prev in SUBJECTS and "verbe" in others:
                return False
        return True

    def reading(self, tokens, i):
        """The card tokens[i] belongs to, or None."""
        return next((r for r in self.of(tokens[i]) if r == "*" or self.fits(tokens, i, r)), None)

    def shows(self, entry, example):
        """False when the example has the card's word only as another word: « Désolée » (the adjective)
        on « désoler », « ma commande » on « commander ». True when it has no form of the card at all,
        since the forms don't list every literary form."""
        tokens = _tokens(example["fr"])
        hits = [i for i, t in enumerate(tokens) if entry["id"] in self.of(t)]
        return not hits or any(self.fits(tokens, i, entry["id"]) for i in hits)


def lesson_lines(readings):
    """Short lesson sentences by the entry each of their words belongs to there (Readings), with the lesson's level.
    A noun counts only after a determiner, so « il se brosse les dents » isn't an example for « une brosse »."""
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
            tokens = _tokens(plain)
            for i, token in enumerate(tokens):
                if not readings.forms.get(token):
                    continue
                card = readings.reading(tokens, i)
                if card is None or card == "*":
                    continue
                if readings.pos.get(card) == "nom" and (i == 0 or tokens[i - 1] not in DETERMINERS):
                    continue
                by_entry.setdefault(card, []).append({"fr": fr, "en": en, "level": lesson["level"]})
    return by_entry


def fit(deck):
    """Fits the deck's examples in place; returns the (dropped, added) counts."""
    readings = Readings()
    lines = lesson_lines(readings)
    dropped = added = 0
    for e in deck["entries"]:
        old = e.get("examples", [])
        if e["id"] in OWN_EXAMPLES:
            e["examples"] = [dict(x) for x in OWN_EXAMPLES[e["id"]]]
            dropped += len([x for x in old if x not in e["examples"]])
            continue
        kept = [x for x in old if fits(e["en"], x, e["term"])
                and ((e["term"], x["fr"]) in KEEP or readings.shows(e, x))]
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
