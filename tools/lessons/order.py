# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
#
# Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
# the GPL allows.

"""What each lesson builds on. Lessons.suggest() holds a lesson back until these are done, so a
learner meets « un » and « le » before talking about their family, and the imparfait before telling a
story.
Each id must come earlier in the library; build_lessons.py checks this.

BEFORE moves a grammar lesson from the end of its level to just before a lesson of that level,
for a point the level's own lessons use before the end.
"""

# lesson id: lessons it builds on
AFTER = {
    "a1-introduce": ["a1-greetings"],
    "a1-understand": ["a1-introduce"],
    "a1-counting": ["a1-greetings"],
    "a1-articles": ["a1-introduce"],
    "a1-family": ["a1-articles"],
    "a1-numbers": ["a1-counting", "a1-introduce"],
    "a1-cafe": ["a1-articles"],
    "a1-likes": ["a1-articles"],
    "a1-time": ["a1-counting"],
    "a1-days": ["a1-counting"],
    "a1-au-du": ["a1-articles"],
    "a1-directions": ["a1-au-du"],
    "a1-home": ["a1-articles"],
    "a1-market": ["a1-articles", "a1-numbers"],
    "a1-verbs": ["a1-articles"],
    "a1-free-time": ["a1-likes", "a1-au-du"],
    "a1-messages": ["a1-days", "a1-verbs"],
    "a1-questions": ["a1-verbs"],
    "a1-imperative": ["a1-likes", "a1-ir-re-verbs"],
    "a1-adjectives": ["a1-articles"],
    "a1-ir-re-verbs": ["a1-verbs"],
    "a1-ce-cette": ["a1-articles"],
    "a1-moi-toi": ["a1-verbs", "a1-likes"],
    "a2-possessives": ["a1-family", "a1-ce-cette", "a1-moi-toi"],
    "a2-weekend": ["a1-verbs"],
    "a2-times-dates": ["a1-time", "a1-days"],
    "a2-went": ["a2-weekend"],
    "a2-routine": ["a2-weekend"],
    "a2-plans": ["a1-verbs"],
    "b1-childhood": ["a2-weekend"],
    "b1-story": ["b1-childhood"],
    "b1-future": ["a2-plans"],
    "b1-feelings": ["b1-subjunctive"],
    "b1-if": ["b1-future"],
    "b1-y-en": ["a2-phone"],
    "b1-coup": ["a1-verbs"],
    "b1-numbers": ["a1-numbers"],
    "b2-doubt": ["b1-advice", "b1-subjunctive"],
    "b2-regrets": ["b1-if"],
    "b2-reported": ["b1-story"],
    "b2-concession": ["b2-doubt"],
    "b2-anecdote": ["b1-story"],
    "b2-animal-idioms": ["b1-coup"],
    "c1-subjunctive": ["b2-doubt"],
    "c1-passe-simple": ["b1-story"],
    "c1-connectors": ["b2-cause"],
    "c1-register": ["b2-casual"],
    "c1-idioms": ["b2-sound-native"],
    "a2-object-pronouns": ["a2-weekend"],
    "b1-pronoun-order": ["a2-object-pronouns", "b1-y-en"],
    "b2-dont-lequel": ["a2-relatives"],
    "b2-futur-anterieur": ["b1-future"],
    "c1-possessive-pronouns": ["a2-possessives"],
    "b1-plus-que-parfait": ["a2-weekend"],
    "b1-indirect-questions": ["a1-questions"],
    "b2-subjunctive-past": ["b2-doubt"],
    "b2-agreement": ["a2-object-pronouns", "a2-relatives"],
    "b2-purpose": ["b1-subjunctive"],
    "b2-quebec-speech": ["b1-quebec"],
    "b2-news": ["b1-advice"],
    "c1-essay": ["b2-debate"],
    "c1-reporting-verbs": ["b2-reported"],
    "c1-official-language": ["b2-formal-letter"],
    "c1-participles": ["b1-gerund"],
    "c2-nuance": ["c1-essay"],
    "c2-press": ["b2-news"],
    "c2-legal": ["c1-official-language"],
    "c2-figures": ["c1-irony"],
    "c2-older-french": ["c1-passe-simple"],
    "c2-literary-subjunctive": ["c1-passe-simple"],
    "c2-literary-ne": ["c1-register"],
    "b1-proverbs": ["b1-advice"],
    "b2-mood-idioms": ["b1-feelings"],
    "b2-work-money-idioms": ["b1-interview"],
    "b2-love-quarrels": ["b1-y-en"],
    "b2-character-idioms": ["a2-describe-people"],
    "b2-food-idioms": ["b1-y-en"],
    "b2-body-idioms": ["a2-object-pronouns"],
    "b2-weather-colour-idioms": ["b1-coup"],
    "c1-number-idioms": ["b1-numbers"],
    "c1-news-idioms": ["b2-news"],
    "c2-one-phrase-words": ["c1-register"],
}

# grammar lesson id: the lesson of its level it goes before
BEFORE = {
    "a1-articles": "a1-verbs",
    "a1-au-du": "a1-directions",
    "a1-ir-re-verbs": "a1-home",
    "a1-moi-toi": "a1-weather",
    "a1-ce-cette": "a1-market",
    "a2-object-pronouns": "a2-clothes",
    "b1-subjunctive": "b1-feelings",
}
