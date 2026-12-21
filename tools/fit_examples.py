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
the same checks hold and the French is written for learners. OWN_EXAMPLES replaces the examples of
cards that had none left for the meaning they show.

    python3 tools/fit_examples.py            # rewrite frequency.json in place
    python3 tools/fit_examples.py --check    # list what would change and fail if anything would

build_frequency_deck.py applies the meaning check with fits(); run this script after a rebuild for the rest.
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
    # A participle that reads as the verb here, although it could be the adjective.
    ("cuire", "Le repas cuit."),
    ("mort", "Le roi est mort."),
    # « with it » is all small words, so the check sees only « them ».
    ("avec", "Il a pris mon parapluie et il est parti avec."),
    # The topic card « né » teaches « être né ».
    ("né", "Je suis né à Lyon en 1998."),
}
# Examples whose English repeats the gloss although the French shows another word, the noun on a verb's card.
DROP = {
    ("poster", "La banque est en face de la poste."),
    ("poster", "Bonne idée. Et je passe à la poste, comme ça je fais d'une pierre deux coups."),
    ("critiquer", "Cette décision a entraîné de nombreuses critiques."),
    # The colour as a noun, which has no card of its own.
    ("vert", "Tu préfères le vert ou le bleu ?"),
}
# Examples written for cards whose own showed the word only as another word (« Désolée », the
# adjective, on « désoler »), had none for the meaning shown, or had a slip in the French. They
# replace the card's examples and must fit it like any other.
OWN_EXAMPLES = {
    # The first cards a new learner meets: a sentence they can read, about nothing grim.
    "lx-etre-verb": [
        {"fr": "Elle est française.", "en": "She is French."},
        {"fr": "Nous sommes à la maison.", "en": "We are at home."},
    ],
    "lx-dire-verb": [
        {"fr": "Elle dit toujours la vérité.", "en": "She always tells the truth."},
        {"fr": "Il lui a dit de partir.", "en": "He told him to go away."},
    ],
    "lx-vouloir-verb": [
        {"fr": "Tu veux un café ?", "en": "Do you want a coffee?"},
        {"fr": "Je veux voir le soleil.", "en": "I want to see the sun."},
    ],
    "lx-penser-verb": [
        {"fr": "Qu'est-ce que tu en penses ?", "en": "What do you think?"},
        {"fr": "Je pense souvent à elle.", "en": "I often think about her."},
    ],
    "lx-laisser-verb": [
        {"fr": "Tu peux laisser ton sac ici.", "en": "You can leave your bag here."},
        {"fr": "Laisse-moi t'aider.", "en": "Let me help you."},
    ],
    "lx-quand-adv": [
        {"fr": "Quand pars-tu ?", "en": "When are you leaving?"},
        {"fr": "Je ne sais pas quand il arrive.", "en": "I don't know when he's arriving."},
    ],
    "lx-desoler-verb": [
        {"fr": "Cette nouvelle me désole.", "en": "This news upsets me."},
        {"fr": "Ne te désole pas pour si peu.", "en": "Don't get upset over so little."},
    ],
    "lx-ravir-verb": [
        {"fr": "Ce cadeau va la ravir.", "en": "This present will delight her."},
        {"fr": "Elle lui a ravi la première place.", "en": "She snatched first place from him."},
    ],
    "lx-obliger-verb": [
        {"fr": "Rien ne t'oblige à accepter.", "en": "Nothing forces you to accept."},
        {"fr": "La pluie nous a obligés à rentrer.", "en": "The rain forced us to go home."},
    ],
    "lx-convaincre-verb": [
        {"fr": "Ses arguments ont convaincu le jury.", "en": "Her arguments convinced the jury."},
        {"fr": "J'ai essayé de la convaincre de venir.", "en": "I tried to persuade her to come."},
    ],
    "lx-serrer-verb": [
        {"fr": "Doucement ! Ça ne sert à rien de trop serrer cette vis.", "en": "Gently! It's no use to tighten this screw too much."},
        {"fr": "Il m'a serré la main.", "en": "He shook my hand."},
    ],
    "lx-satisfaire-verb": [
        {"fr": "Cette réponse ne me satisfait pas.", "en": "This answer doesn't satisfy me."},
        {"fr": "On ne peut pas satisfaire tout le monde.", "en": "You can't satisfy everyone."},
    ],
    "lx-limiter-verb": [
        {"fr": "Il faut limiter les dépenses.", "en": "We need to limit spending."},
        {"fr": "Essaie de limiter le temps passé sur ton téléphone.", "en": "Try to limit the time you spend on your phone."},
    ],
    "lx-perturber-verb": [
        {"fr": "La grève perturbe les transports.", "en": "The strike is disrupting transport."},
        {"fr": "Le bruit me perturbe quand je travaille.", "en": "Noise disturbs me when I'm working."},
    ],
    "lx-clore-verb": [
        {"fr": "Elle a clos la réunion par un discours.", "en": "She closed the meeting with a speech."},
    ],
    "lx-parer-verb": [
        {"fr": "Le gardien a paré le tir.", "en": "The goalkeeper parried the shot."},
        {"fr": "On avait paré la salle de fleurs.", "en": "They had adorned the hall with flowers."},
    ],
    "lx-joindre-verb": [
        {"fr": "Je joins le contrat à ce message.", "en": "I'm attaching the contract to this message."},
        {"fr": "L'Yonne se joint à la Seine à Montereau.", "en": "The Yonne joins the Seine at Montereau."},
    ],
    "lx-assortir-verb": [
        {"fr": "Elle assortit toujours son sac à ses chaussures.", "en": "She always matches her bag to her shoes."},
    ],
    "lx-justifier-verb": [
        {"fr": "Rien ne justifie une telle violence.", "en": "Nothing justifies such violence."},
    ],
    "lx-parvenir-verb": [
        {"fr": "Je suis parvenu à l'église.", "en": "I've reached the church."},
        {"fr": "Elle est parvenue à le convaincre.", "en": "She succeeded in convincing him."},
    ],
    "lx-demi-noun": [
        {"fr": "Le demi de mêlée a marqué un essai.", "en": "The scrum half scored a try."},
        {"fr": "Un demi, s'il vous plaît !", "en": "A glass of beer, please!", "region": "fr"},
    ],
    "lx-coquette-noun": [
        {"fr": "C'est une vraie coquette.", "en": "She's such a flirt."},
    ],
    "lx-avec-adv": [
        {"fr": "Il a pris mon parapluie et il est parti avec.", "en": "He took my umbrella and went off with it."},
        {"fr": "Ce n'est pas idéal, mais il faudra faire avec.", "en": "It's not ideal, but we'll have to make do."},
    ],
    "lx-chercher-verb": [
        {"fr": "Je cherche du boulot.", "en": "I'm looking for some work."},
        {"fr": "Je suis venu chercher mes clés.", "en": "I've come to pick up my keys."},
    ],
    "lx-demarrer-verb": [
        {"fr": "Démarre la voiture !", "en": "Start the car!"},
        {"fr": "Fais démarrer la voiture !", "en": "Get the car started!"},
    ],
    "lx-reaction-noun": [
        {"fr": "réaction en chaîne", "en": "chain reaction"},
        {"fr": "Sa réaction m'a surpris.", "en": "His reaction surprised me."},
    ],
    "lx-casse-pipe-noun": [
        {"fr": "Ils vont au casse-pipe.", "en": "They're heading for certain death."},
    ],
    "lx-regle-noun": [
        {"fr": "C'est la règle.", "en": "That's the rule."},
        {"fr": "J'ai besoin d'une règle pour tracer un trait.", "en": "I need a ruler to draw a line."},
    ],
    "lx-niveau-noun": [
        {"fr": "Quel est ton niveau en français ?", "en": "What's your level in French?"},
        {"fr": "Le niveau de l'eau a monté.", "en": "The water level has risen."},
    ],
    "lx-societe-noun": [
        {"fr": "Il travaille pour une société d'informatique.", "en": "He works for an IT company."},
    ],
    "lx-chaussure-noun": [
        {"fr": "J'ai perdu une chaussure.", "en": "I've lost a shoe."},
    ],
    "lx-exercice-noun": [
        {"fr": "Faites l'exercice numéro trois.", "en": "Do exercise number three."},
        {"fr": "l'exercice de son autorité", "en": "the exercise of his authority"},
    ],
    "lx-cuisiner-verb": [
        {"fr": "J'adore cuisiner pour mes amis.", "en": "I love cooking for my friends."},
        {"fr": "Les policiers m'ont cuisiné tout l'après-midi.", "en": "The police grilled me all afternoon."},
    ],
    "lx-salade-noun": [
        {"fr": "Je vais prendre une salade verte.", "en": "I'll have a green salad."},
        {"fr": "raconter des salades", "en": "to talk nonsense"},
    ],
    "lx-fourchette-noun": [
        {"fr": "Pourriez-vous m'apporter une fourchette ?", "en": "Could you bring me a fork?"},
        {"fr": "Le prix se situe dans une fourchette de 10 à 15 euros.", "en": "The price is in a range of 10 to 15 euros."},
    ],
    "lx-culture-noun": [
        {"fr": "Je m'intéresse à la culture française.", "en": "I'm interested in French culture."},
        {"fr": "bouillon de culture", "en": "culture medium"},
    ],
    "lx-classique-adj": [
        {"fr": "J'écoute surtout de la musique classique.", "en": "I mostly listen to classical music."},
        {"fr": "C'est une erreur classique.", "en": "It's a classic mistake."},
    ],
    "lx-revolution-noun": [
        {"fr": "la Révolution française", "en": "the French Revolution"},
        {"fr": "la révolution démographique", "en": "The demographic revolution"},
    ],
    "lx-majeur-adj": [
        {"fr": "C'est un problème majeur.", "en": "It's a major problem."},
        {"fr": "Elle sera majeure en mai.", "en": "She comes of age in May."},
    ],
    "lx-absolu-adj": [
        {"fr": "oreille absolue", "en": "absolute pitch, perfect pitch"},
        {"fr": "le pouvoir absolu", "en": "absolute power"},
    ],
    "lx-simple-adj": [
        {"fr": "C'est très simple.", "en": "It's very simple."},
        {"fr": "un aller simple pour Lyon", "en": "a single ticket to Lyon"},
    ],
    "lx-marquer-verb": [
        {"fr": "Il a marqué deux buts.", "en": "He scored two goals."},
        {"fr": "Marquer la page dans le livre", "en": "Mark a page in a book."},
    ],
    "lx-fortement-adv": [
        {"fr": "Je vous le déconseille fortement.", "en": "I strongly advise against it."},
    ],
    "lx-echouer-verb": [
        {"fr": "Il a échoué à son examen.", "en": "He failed his exam."},
    ],
    "lx-croiser-verb": [
        {"fr": "Il croise les bras.", "en": "He folds his arms."},
        {"fr": "Je l'ai croisé dans la rue ce matin.", "en": "I bumped into him in the street this morning."},
    ],
    "lx-sort-noun": [
        {"fr": "Le sort en a décidé autrement.", "en": "Fate decided otherwise."},
    ],
    "lx-revivre-verb": [
        {"fr": "Je revis cette scène chaque nuit.", "en": "I relive that scene every night."},
    ],
    "lx-confondre-verb": [
        {"fr": "Je confonds toujours les deux jumeaux.", "en": "I always confuse the two twins."},
        {"fr": "Vous me confondez avec quelqu'un d'autre.", "en": "You're confusing me with someone else."},
    ],
    "lx-squat-noun": [
        {"fr": "Ils vivent dans un squat.", "en": "They live in a squat."},
    ],
    "lx-puceau-adj": [
        {"fr": "Il est toujours puceau.", "en": "He's still a virgin."},
        {"fr": "Elle est toujours pucelle.", "en": "She is still a virgin."},
    ],
    "lx-membre-noun": [
        {"fr": "un membre de la famille", "en": "a family member"},
        {"fr": "Cet État était alors membre de la confédération germanique.", "en": "At the time, this state was a member of the German Confederation."},
    ],
    "lx-blanc-noun": [
        {"fr": "Le blanc est ma couleur préférée.", "en": "White is my favourite colour."},
    ],
    "lx-peu-noun": [
        {"fr": "Je parle un peu français.", "en": "I speak a little French."},
        {"fr": "Tu veux un peu de café ?", "en": "Would you like a bit of coffee?"},
    ],
    "lx-si-adv": [
        {"fr": "Si tu veux, on peut y aller demain.", "en": "If you want, we can go tomorrow."},
        {"fr": "Cela n'aurait pas été une si bonne idée.", "en": "That wouldn't have been such a good idea."},
    ],
    "lx-gouter-verb": [
        {"fr": "Je goûterai ta tarte demain car j’ai goûté un fameux tiramisu tout à l'heure.", "en": "I will taste your pie tomorrow, since I have just tasted an excellent tiramisu."},
        {"fr": "Cette tarte goûte la cannelle.", "en": "This pie tastes like cinnamon.", "region": "qc"},
    ],
    "lx-souper-noun": [
        {"fr": "Veuillez m'excuser, je serai en retard pour le souper.", "en": "Excuse me, I'll be late for dinner.", "region": "qc"},
    ],
    "lx-souper-verb": [
        {"fr": "J'ai hâte d'aller souper !", "en": "I can't wait to have dinner!", "region": "qc"},
    ],
    "lx-tantot-adv": [
        {"fr": "On le voit tantôt.", "en": "We're seeing him in a little while.", "region": "qc"},
        {"fr": "Il était tantôt adulé, tantôt critiqué.", "en": "He was sometimes adored, sometimes criticised."},
    ],
    "lx-sou-noun": [
        {"fr": "Tu peux me prêter des sous ?", "en": "Can you lend me some cash?"},
        {"fr": "Ça va être six piastres et vingt-cinq sous, s'il te plaît.", "en": "That'll be six dollars and twenty-five cents, please.", "region": "qc"},
    ],
    "lx-parente-noun": [
        {"fr": "J'ai de la parenté en Beauce.", "en": "I have relatives in Beauce.", "region": "qc"},
    ],
    "lx-maudit-adj": [
        {"fr": "Mario est un maudit bon joueur.", "en": "Mario is a darn good player.", "region": "qc"},
    ],
    "lx-laitier-adj": [
        {"fr": "produit laitier", "en": "dairy product"},
        {"fr": "bar laitier", "en": "dairy bar (an ice cream stand, in Québec)", "region": "qc"},
    ],
    "lx-cop-noun": [
        {"fr": "Tu travailles avec les cops de Gatineau ?", "en": "Do you work with the Gatineau cops?", "region": "qc"},
    ],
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
