# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
#
# Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
# the GPL allows.

"""What each lesson and common mistake can be practised with elsewhere in the app.

The app shows these as a "Practise it" row of links. All of them open practice beside FSRS: no
second queue or score, and nothing here changes what the learner picked in a trainer.

TENSES: Conjugation opens one round with these tenses (names from VerbTense). The learner's own
    choice of tenses is left as it was for their next round.
GENDER: Le or la opens a round of noun genders. It fits any lesson whose words follow the noun's gender.
PHRASES: cards of the Expressions, Constructions and Linking words trainers, by their exact term
    in core.json. The trainer asks them first. build_lessons.py sorts them by trainer and needs at
    least MIN_PHRASES for a trainer, so a link never opens a round about one card.
TOPICS: topic ids from topics.json, for lessons whose words a topic covers well.
TEACHES: grammar words (terms in grammar.json) a lesson is about, so a grammar word's page can say
    where it is taught rather than only where it is used.

Ids and terms are checked by build_lessons.py.
"""

MIN_PHRASES = 3

TENSES = {
    "a1-verbs": ["Present"],
    "a1-imperative": ["Imperatif"],
    "a2-weekend": ["PasseCompose"],
    "a2-went": ["PasseCompose"],
    "a2-routine": ["Present", "PasseCompose"],
    "a2-plans": ["FuturProche", "PasseRecent"],
    "b1-childhood": ["Imparfait"],
    "b1-story": ["Imparfait", "PasseCompose"],
    "b1-advice": ["Conditionnel"],
    "b1-future": ["FuturSimple"],
    "b1-feelings": ["Subjonctif"],
    "b1-if": ["Imparfait", "Conditionnel"],
    "b1-subjunctive": ["Subjonctif"],
    "b1-plus-que-parfait": ["PlusQueParfait"],
    "b2-anecdote": ["PasseCompose", "Imparfait", "PlusQueParfait"],
    "b2-agreement": ["PasseCompose", "PlusQueParfait"],
    "b2-doubt": ["Subjonctif"],
    "b2-concession": ["Subjonctif"],
    "b2-regrets": ["ConditionnelPasse", "PlusQueParfait"],
    "b2-reported": ["Imparfait", "PlusQueParfait", "Conditionnel"],
    "b2-news": ["Conditionnel", "ConditionnelPasse"],
    "b2-futur-anterieur": ["FuturAnterieur"],
    "b2-subjunctive-past": ["SubjonctifPasse"],
    "b2-purpose": ["Subjonctif"],
    "c1-passe-simple": ["PasseSimple"],
    "c1-subjunctive": ["Subjonctif"],
}

GENDER = ["a1-articles", "a1-adjectives", "a1-au-du", "a2-possessives", "c1-possessive-pronouns"]

PHRASES = {
    "a1-time": ["et quart", "et demie", "moins le quart", "à quelle heure ?", "être à l'heure"],
    "a1-greetings": ["bonjour", "salut", "bonsoir", "au revoir", "à bientôt", "bonne journée", "à demain"],
    "a1-understand": ["je ne comprends pas", "pouvez-vous répéter, s'il vous plaît ?", "d'accord"],
    "a1-questions": ["comment ça va ?", "où est… ? / où sont… ?", "combien ça coûte ?", "à quelle heure ?", "comment dit-on… en français ?",
                     "vous parlez anglais ?", "quoi de neuf ?"],
    "a2-invite": ["ça te dit ?", "bien sûr", "ça marche", "avoir hâte (de)", "la prochaine fois", "je suis désolé(e)"],
    "a2-celebrations": ["joyeux anniversaire !", "félicitations !", "bonne chance !", "bon courage !", "bon voyage !", "bon appétit !"],
    "a2-obligation": ["avoir besoin de", "tu devrais + infinitif", "avoir à + infinitif", "ce n'est pas la peine de + infinitif"],
    "a2-negation": ["ne… jamais", "ne… rien", "ne… personne", "ne… pas encore"],
    "a2-compare": ["aussi… que", "autant de… que", "le plus / le moins + adjectif", "le même… que"],
    "b1-agree": ["je suis d'accord (avec toi)", "tout à fait", "ça dépend", "vous n'avez pas tort, mais…"],
    "b1-opinion": ["à mon avis", "je suis d'accord (avec toi)", "ça dépend", "pas forcément", "tout à fait"],
    "b1-complain": ["ça m'énerve", "en avoir marre (de)", "c'est dommage", "ce n'est pas grave", "c'est n'importe quoi"],
    "b1-y-en": ["avoir besoin de", "avoir envie de", "avoir peur (de)", "tenir à + infinitif / nom", "s'habituer à"],
    "b1-email": ["merci infiniment", "je vous en prie / je t'en prie", "je vous tiendrai au courant"],
    "b1-advice": ["tu devrais + infinitif", "à ta place, je + conditionnel", "il vaut mieux + infinitif / que + subjonctif"],
    "b1-if": ["si jamais", "au cas où + conditionnel", "à condition que + subjonctif"],
    "b1-subjunctive": ["il faut que + subjonctif", "il vaut mieux + infinitif / que + subjonctif", "il est temps de + infinitif / que + subjonctif",
                       "à condition que + subjonctif", "afin de + infinitif / afin que + subjonctif", "pourvu que + subjonctif"],
    "b1-story": ["d'abord… ensuite… enfin", "pendant ce temps", "au moment où + indicatif", "du coup"],
    "b1-coup": ["donner un coup de main (à qqn)", "jeter un coup d'œil (à qqch)", "un coup de soleil", "sur un coup de tête",
                "tout d'un coup", "boire un coup"],
    "b2-anecdote": ["d'abord… ensuite… enfin", "au moment où + indicatif", "pendant ce temps", "du coup", "bref"],
    "b2-faire-faire": ["faire + infinitif", "laisser + infinitif", "se faire + infinitif"],
    "b2-dont-lequel": ["avoir besoin de", "avoir envie de", "avoir peur (de)", "tenir à + infinitif / nom", "tenir compte de"],
    "b2-debate": ["en revanche", "certes", "par conséquent", "de plus", "d'une part… d'autre part", "en somme", "en conclusion"],
    "b2-concession": ["bien que + subjonctif", "néanmoins", "pourtant", "malgré tout", "cela dit / ceci dit", "il n'empêche que / n'empêche que",
                      "avoir beau + infinitif", "quoi que + subjonctif", "(ne…) pas pour autant"],
    "b2-cause": ["puisque", "vu que", "du coup", "c'est pourquoi", "si bien que"],
    "b2-purpose": ["afin de + infinitif / afin que + subjonctif", "dans le but de + infinitif", "en vue de", "de manière à / de façon à + infinitif",
                   "de sorte que"],
    "b2-hedge": ["il me semble que", "il se peut que + subjonctif", "il paraît que"],
    "b2-doubt": ["il se peut que + subjonctif", "sans que + subjonctif", "il faut que + subjonctif", "à moins que + (ne) subjonctif",
                 "bien que + subjonctif", "pourvu que + subjonctif"],
    "b2-react": ["sans blague ?", "félicitations !", "tout à fait", "je suis désolé(e)"],
    "b2-animal-idioms": ["il n'y a pas un chat", "chat échaudé craint l'eau froide", "quand le chat n'est pas là, les souris dansent",
                         "quand on parle du loup (on en voit la queue)", "un froid de canard", "quand les poules auront des dents",
                         "muet comme une carpe", "myope comme une taupe", "têtu comme une mule", "vendre la peau de l'ours (avant de l'avoir tué)"],
    "b2-sound-native": ["ce n'est pas ma tasse de thé", "broyer du noir", "ça me dit quelque chose", "ça te dit ?", "tomber à pic", "avoir la pêche",
                        "se creuser la tête"],
    "c1-emphasis": ["c'est moi qui… / c'est ici que…", "ce qui / ce que", "ce n'est que", "il n'y a que"],
    "c1-nominal": ["en cas de + nom", "en raison de", "dans le but de + infinitif", "en vue de", "en dépit de"],
    "c1-persuade": ["force est de constater que", "non seulement… mais (aussi / encore)…", "d'autant plus que", "qui plus est", "certes"],
    "c1-feedback": ["tu aurais pu + infinitif", "avoir intérêt à + infinitif", "il vaut mieux + infinitif / que + subjonctif", "il me semble que"],
    "c1-irony": ["ça me fait une belle jambe", "ce n'est pas la mer à boire", "ce n'est pas de la tarte", "ça ne casse pas trois pattes à un canard",
                 "ne pas avoir froid aux yeux"],
    "c1-idioms": ["coûter les yeux de la tête", "poser un lapin à qqn", "se lever du pied gauche", "avoir le cafard", "ne pas être sorti de l'auberge",
                  "tourner autour du pot", "raconter des salades"],
    "c1-connectors": ["or", "dès lors", "en effet", "d'ailleurs", "en raison de", "faute de + nom / infinitif", "au cas où + conditionnel"],
    "c1-essay": ["tout d'abord", "certes", "à savoir", "par exemple", "en définitive"],
    "c1-participles": ["une fois que", "étant donné que", "compte tenu de", "du fait que + indicatif"],
    "c1-subjunctive": ["quoi que + subjonctif", "où que + subjonctif", "quel que soit + nom", "si + adjectif + que + subjonctif",
                       "pour peu que + subjonctif", "de peur que / de crainte que + (ne) subjonctif", "quoique + subjonctif"],
    "c2-nuance": ["force est de constater que", "il n'en demeure pas moins que", "si tant est que + subjonctif", "quand bien même + conditionnel",
                  "toujours est-il que", "il n'empêche que / n'empêche que"],
    "c2-literary-subjunctive": ["ne serait-ce que", "coûte que coûte", "vaille que vaille"],
    "c2-literary-ne": ["ne… guère", "vous n'êtes pas sans savoir que…", "il s'en est fallu de peu (que + subjonctif)"],
}

TOPICS = {
    "a1-introduce": ["people"],
    "a1-counting": ["dates"],
    "a1-family": ["people"],
    "a1-numbers": ["dates", "money"],
    "a1-likes": ["leisure", "food"],
    "a1-au-du": ["town"],
    "a1-cafe": ["food"],
    "a1-time": ["daily"],
    "a1-days": ["daily", "dates"],
    "a1-directions": ["town"],
    "a1-home": ["housing"],
    "a1-weather": ["weather"],
    "a1-market": ["shopping", "food"],
    "a1-free-time": ["leisure"],
    "a1-messages": ["texting"],
    "a2-routine": ["daily"],
    "a2-restaurant": ["food"],
    "a2-doctor": ["health"],
    "a2-train": ["travel"],
    "a2-how-long": ["dates"],
    "a2-times-dates": ["daily", "dates"],
    "a2-hotel": ["travel"],
    "a2-clothes": ["shopping"],
    "a2-phone": ["texting"],
    "a2-describe-people": ["people"],
    "a2-work-studies": ["work", "education"],
    "a2-housing": ["housing"],
    "b1-feelings": ["emotions"],
    "b1-interview": ["work"],
    "b1-travel-trouble": ["travel"],
    "b1-errands": ["shopping", "money"],
    "b1-recommend": ["culture"],
    "b1-numbers": ["dates", "money"],
    "b2-meetings": ["work"],
    "b2-negotiate": ["work", "money"],
    "b2-news": ["news"],
    "b2-formal-letter": ["work"],
    "c1-presentation": ["work"],
    "c1-reporting-verbs": ["news"],
    "c1-official-language": ["law", "politics"],
    "c1-slang": ["slang"],
    "c1-register": ["slang"],
    "b2-casual": ["slang"],
    "c2-press": ["news", "politics"],
    "c2-legal": ["law"],
    "c2-figures": ["culture"],
    "c2-famous-lines": ["culture"],
    "c2-older-french": ["culture"],
}

TEACHES = {
    "a1-articles": ["le", "la", "l'", "les", "un", "une", "des"],
    "a1-au-du": ["au", "aux", "du", "des"],
    "a1-questions": ["est-ce que", "qu'est-ce que", "quel", "quand", "où"],
    "a2-object-pronouns": ["le", "la", "les", "lui", "leur", "me", "te"],
    "a2-relatives": ["qui", "que", "où"],
    "a2-possessives": ["mon", "ma", "mes", "ton", "ta", "tes", "son", "sa", "ses", "notre", "nos", "votre", "vos", "leur", "leurs"],
    "a2-negation": ["ne", "rien", "personne", "ne... plus", "ne... que"],
    "a2-how-long": ["depuis", "pendant", "dans"],
    "a2-plans": ["venir de"],
    "b1-y-en": ["y", "en"],
    "b1-pronoun-order": ["y", "en", "lui", "leur"],
    "b1-cest-il-est": ["ce"],
    "b1-subjunctive": ["pour que", "avant que"],
    "b2-doubt": ["sans que", "jusqu'à ce que", "avant que", "pour que"],
    "b2-dont-lequel": ["dont", "lequel"],
    "b2-concession": ["bien que", "malgré", "quoique", "même si"],
    "b2-cause": ["puisque", "car", "grâce à", "à cause de", "parce que", "donc"],
    "b2-purpose": ["pour que", "afin que", "afin de"],
    "b2-futur-anterieur": ["dès que", "lorsque", "quand"],
    "c1-possessive-pronouns": ["mien", "tien", "sien", "nôtre", "vôtre", "celui"],
    "c1-subjunctive": ["quoique", "à moins que"],
    "c2-literary-ne": ["ne", "ne... guère"],
    "c2-inversion": ["à peine"],
    "c2-older-french": ["ne... point"],
    "c2-legal": ["nul"],
}
