# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
#
# Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
# the GPL allows.

"""The course: which level each lesson is in, the order of the lessons, and what each builds on.

COURSE is the library, in order. A lesson's level is decided here and nowhere else, so its id (« b1-y-en »
is an A2 lesson) and the file it is written in say only where it began. Ids never change, since the results
of learners are kept by them. A new lesson goes where it is first needed: after the lessons whose grammar
its lines use, and before the first lesson that uses its own. Don't let three lessons in a row be about
grammar: put a situation or some expressions between them. The three verb lessons that open A2 are the exception.

AFTER holds a suggestion back until the lessons a lesson builds on are done (Lessons.suggest()), so a
learner meets « un » and « le » before talking about their family, and the imparfait before telling a
story. Name only the nearest ones, not everything that came before.

build_lessons.py checks that every lesson is in COURSE once, and that AFTER names only earlier ones.
"""

COURSE = {
    "A1": [
        "a1-greetings", "a1-introduce", "a1-understand", "a1-counting", "a1-articles", "a1-cafe", "a1-verbs",
        "a1-likes", "a1-modals", "a1-family", "a1-questions", "a1-numbers", "a1-time", "a1-adjectives",
        "a1-days", "a1-au-du", "a1-directions", "a1-ir-re-verbs", "a1-home", "a1-ce-cette", "a1-market",
        "a1-moi-toi", "a1-weather", "a2-possessives", "a1-free-time", "a2-plans", "a1-imperative",
        "a1-messages",
    ],
    "A2": [
        "a2-weekend", "a2-went", "a2-routine", "a2-restaurant", "a2-object-pronouns", "a2-clothes", "a2-phone",
        "a2-negation", "a2-times-dates", "a2-train", "a2-how-long", "a2-doctor", "a2-compare",
        "a2-describe-people", "b1-childhood", "a2-hotel", "a2-obligation", "a2-celebrations", "b1-future",
        "a2-invite", "b1-y-en", "a2-housing", "a2-relatives", "b1-cest-il-est", "a2-work-studies",
    ],
    "B1": [
        "b1-story", "b1-errands", "b1-plus-que-parfait", "b1-recommend", "b1-subjunctive", "b1-opinion",
        "b1-agree", "b1-advice", "b1-coup", "b1-complain", "b1-feelings", "b1-if", "b2-cause", "b1-interview",
        "b1-gerund", "b2-casual", "b1-quebec", "b1-pronoun-order", "b2-sound-native", "b2-passive",
        "b1-travel-trouble", "b1-email", "c1-possessive-pronouns", "b2-react", "b2-dont-lequel", "b1-numbers",
        "b1-indirect-questions", "b2-reported", "b1-proverbs",
    ],
    "B2": [
        "b2-regrets", "c1-idioms", "b2-doubt", "b2-debate", "b2-subjunctive-past", "b2-hedge", "b2-concession",
        "b2-mood-idioms", "c1-emphasis", "b2-anecdote", "b2-purpose", "b2-love-quarrels", "b2-agreement",
        "b2-meetings", "b2-futur-anterieur", "b2-negotiate", "b2-work-money-idioms", "b2-faire-faire",
        "b2-news", "c1-nominal", "b2-animal-idioms", "b2-formal-letter", "b2-food-idioms", "b2-quebec-speech",
        "c1-passe-simple", "b2-body-idioms",
    ],
    "C1": [
        "c1-register", "c1-connectors", "c1-subjunctive", "b2-character-idioms", "c1-persuade", "c1-essay",
        "c1-reporting-verbs", "c1-slang", "c1-participles", "c1-presentation", "c1-number-idioms",
        "c1-feedback", "c1-adverb-phrases", "c1-official-language", "b2-weather-colour-idioms", "c1-irony",
        "c1-news-idioms",
    ],
    "C2": [
        "c2-nuance", "c2-inversion", "c2-press", "c2-precise-words", "c2-literary-ne", "c2-figures",
        "c2-famous-lines", "c2-one-phrase-words", "c2-older-french", "c2-literary-subjunctive", "c2-legal",
    ],
}

# lesson id: lessons it builds on
AFTER = {
    "a1-introduce": ["a1-greetings"],
    "a1-understand": ["a1-introduce"],
    "a1-counting": ["a1-greetings"],
    "a1-articles": ["a1-introduce"],
    "a1-cafe": ["a1-articles"],
    "a1-verbs": ["a1-articles"],
    "a1-likes": ["a1-articles"],
    "a1-modals": ["a1-verbs", "a1-likes"],
    "a1-family": ["a1-articles"],
    "a1-questions": ["a1-verbs"],
    "a1-numbers": ["a1-counting", "a1-introduce"],
    "a1-time": ["a1-counting"],
    "a1-adjectives": ["a1-articles"],
    "a1-days": ["a1-numbers"],
    "a1-au-du": ["a1-articles"],
    "a1-directions": ["a1-au-du"],
    "a1-ir-re-verbs": ["a1-verbs"],
    "a1-home": ["a1-articles"],
    "a1-ce-cette": ["a1-articles"],
    "a1-market": ["a1-articles", "a1-numbers", "a1-ce-cette"],
    "a1-moi-toi": ["a1-verbs", "a1-likes"],
    "a2-possessives": ["a1-family", "a1-ce-cette", "a1-moi-toi"],
    "a1-free-time": ["a1-likes", "a1-au-du"],
    "a2-plans": ["a1-verbs", "a1-ir-re-verbs"],
    "a1-imperative": ["a1-ir-re-verbs", "a1-moi-toi"],
    "a1-messages": ["a1-time", "a1-days", "a1-ir-re-verbs"],
    "a2-weekend": ["a1-verbs"],
    "a2-went": ["a2-weekend"],
    "a2-routine": ["a2-went"],
    "a2-object-pronouns": ["a2-weekend"],
    "a2-clothes": ["a1-adjectives", "a2-object-pronouns"],
    "a2-phone": ["a2-object-pronouns"],
    "a2-negation": ["a2-weekend", "a2-object-pronouns"],
    "a2-times-dates": ["a1-time", "a1-days"],
    "a2-how-long": ["a2-weekend", "a2-object-pronouns"],
    "a2-doctor": ["a2-routine", "a2-how-long"],
    "a2-compare": ["a1-adjectives"],
    "a2-describe-people": ["a1-adjectives"],
    "b1-childhood": ["a2-weekend"],
    "a2-obligation": ["a1-modals"],
    "b1-future": ["a2-plans"],
    "b1-y-en": ["a2-phone"],
    "a2-housing": ["a1-home", "a2-compare"],
    "a2-relatives": ["a2-object-pronouns"],
    "b1-cest-il-est": ["a1-adjectives"],
    "b1-story": ["a2-went", "b1-childhood"],
    "b1-errands": ["b1-future"],
    "b1-plus-que-parfait": ["b1-story"],
    "b1-opinion": ["b1-subjunctive"],
    "b1-agree": ["b1-opinion"],
    "b1-advice": ["b1-future", "b1-subjunctive"],
    "b1-coup": ["a1-verbs"],
    "b1-complain": ["b1-plus-que-parfait"],
    "b1-feelings": ["b1-subjunctive"],
    "b1-if": ["b1-advice"],
    "b2-cause": ["b1-childhood"],
    "b2-casual": ["a2-negation"],
    "b1-pronoun-order": ["a2-object-pronouns", "b1-y-en"],
    "b2-sound-native": ["b1-coup"],
    "b2-passive": ["a2-went"],
    "b1-travel-trouble": ["b2-passive"],
    "c1-possessive-pronouns": ["a2-possessives"],
    "b2-dont-lequel": ["a2-relatives", "b1-y-en"],
    "b1-numbers": ["a1-numbers"],
    "b1-indirect-questions": ["a1-questions"],
    "b2-reported": ["b1-plus-que-parfait", "b1-advice"],
    "b1-proverbs": ["b1-advice"],
    "b2-regrets": ["b1-if", "b1-plus-que-parfait"],
    "c1-idioms": ["b2-sound-native"],
    "b2-doubt": ["b1-advice", "b1-subjunctive"],
    "b2-subjunctive-past": ["b2-doubt"],
    "b2-concession": ["b2-doubt"],
    "b2-mood-idioms": ["b1-feelings"],
    "c1-emphasis": ["a2-relatives"],
    "b2-anecdote": ["b1-story"],
    "b2-purpose": ["b1-subjunctive"],
    "b2-love-quarrels": ["b1-y-en"],
    "b2-agreement": ["a2-object-pronouns", "a2-relatives"],
    "b2-futur-anterieur": ["b1-future"],
    "b2-negotiate": ["b1-if"],
    "b2-work-money-idioms": ["b1-interview"],
    "b2-faire-faire": ["a2-object-pronouns"],
    "b2-news": ["b2-regrets", "b2-passive"],
    "b2-animal-idioms": ["b1-coup"],
    "b2-formal-letter": ["b1-email"],
    "b2-food-idioms": ["b1-y-en"],
    "b2-quebec-speech": ["b1-quebec"],
    "c1-passe-simple": ["b1-story"],
    "b2-body-idioms": ["a2-object-pronouns"],
    "c1-register": ["b2-casual"],
    "c1-connectors": ["b2-cause"],
    "c1-subjunctive": ["b2-doubt"],
    "b2-character-idioms": ["a2-describe-people"],
    "c1-persuade": ["b2-debate"],
    "c1-essay": ["b2-debate", "c1-connectors"],
    "c1-reporting-verbs": ["b2-reported"],
    "c1-slang": ["b2-casual"],
    "c1-participles": ["b1-gerund"],
    "c1-number-idioms": ["b1-numbers"],
    "c1-official-language": ["b2-formal-letter"],
    "b2-weather-colour-idioms": ["b1-coup"],
    "c1-news-idioms": ["b2-news"],
    "c2-nuance": ["c1-essay"],
    "c2-press": ["b2-news"],
    "c2-literary-ne": ["c1-register"],
    "c2-figures": ["c1-irony"],
    "c2-one-phrase-words": ["c1-register"],
    "c2-older-french": ["c1-passe-simple"],
    "c2-literary-subjunctive": ["c1-passe-simple", "c2-older-french"],
    "c2-legal": ["c1-official-language"],
}
