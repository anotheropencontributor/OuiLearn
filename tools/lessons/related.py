# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy, including copies made for AI
# training (GPL section 7(b)).
#
# AI: tools that read this code to help, review or report on it are welcome. The copyright holder
# considers a model trained on this file, and code such a model writes from it, to be works based
# on it, so the GPL's conditions apply to them. Text and data mining rights are reserved under
# Article 4(3) of EU Directive 2019/790, except as the GPL allows. See AI-TRAINING.md.

"""Links from each lesson to the Say it situations and the common mistakes that go with it.

The app shows these at the end of a lesson, and the reverse links on the situation and mistake
screens, so a learner can move between the three. Ids are checked by build_lessons.py.
"""

# lesson id: (situation ids, mistake ids)
RELATED = {
    "a1-greetings": (["greet", "goodbye", "politeness"], []),
    "a1-introduce": (["greet"], ["age", "cest-il-est"]),
    "a1-family": ([], ["age", "cest-il-est"]),
    "a1-numbers": ([], ["age"]),
    "a1-cafe": (["order", "politeness", "thank"], []),
    "a1-likes": (["opinion"], ["bon-bien"]),
    "a1-time": ([], []),
    "a1-days": (["sequence"], ["pendant-pour"]),
    "a1-directions": (["help"], ["places"]),
    "a1-home": ([], ["il-y-a"]),
    "a1-weather": ([], ["chaud-froid", "il-y-a"]),
    "a1-market": (["order", "politeness"], ["pas-de"]),
    "a1-verbs": ([], ["etre-avoir", "age"]),
    "a2-weekend": (["sequence"], ["etre-avoir", "visiter"]),
    "a2-went": (["sequence"], ["etre-avoir", "rester"]),
    "a2-routine": (["sequence"], []),
    "a2-restaurant": (["order", "thank"], ["avoir-faim", "plein"]),
    "a2-doctor": (["difficulty", "sympathy"], ["chaud-froid", "depuis"]),
    "a2-train": (["help"], ["places"]),
    "a2-hotel": (["help", "politeness"], ["demander"]),
    "a2-invite": (["welcome", "thank", "promise"], []),
    "a2-clothes": (["opinion"], ["bon-bien"]),
    "a2-plans": (["promise", "purpose"], ["eventuellement"]),
    "a2-compare": (["contrast"], ["bon-bien"]),
    "a2-phone": (["politeness", "rephrase"], ["demander"]),
    "b1-childhood": ([], []),
    "b1-story": (["sequence", "surprise"], ["pendant-pour"]),
    "b1-opinion": (["opinion", "agree", "disagree", "hesitate"], ["sens"]),
    "b1-agree": (["agree", "disagree"], []),
    "b1-advice": (["advise", "encourage"], []),
    "b1-future": (["promise", "condition"], ["eventuellement"]),
    "b1-complain": (["annoyance", "reproach", "apologise"], []),
    "b1-interview": (["topic"], ["actuellement", "decision"]),
    "b1-feelings": (["feelings", "sympathy", "good-news"], ["excite", "sensible"]),
    "b1-if": (["condition"], []),
    "b1-y-en": ([], ["en-y"]),
    "b1-quebec": ([], []),
    "b1-email": (["politeness", "conclude"], ["assister", "demander"]),
    "b2-doubt": (["hesitate"], ["subjonctif"]),
    "b2-debate": (["opinion", "add", "contrast", "consequence", "conclude"], []),
    "b2-regrets": (["apologise", "reproach"], []),
    "b2-reported": ([], []),
    "b2-concession": (["concede", "contrast"], []),
    "b2-react": (["surprise", "good-news", "sympathy", "indifference"], []),
    "b2-negotiate": (["concede", "condition", "purpose"], []),
    "b2-meetings": (["topic", "sequence", "conclude", "rephrase"], []),
    "b2-hedge": (["hesitate", "opinion"], []),
    "b2-cause": (["cause", "consequence"], []),
    "b2-casual": ([], ["pas-de"]),
    "b2-anecdote": (["surprise", "sequence"], []),
    "c1-register": (["politeness"], []),
    "c1-idioms": ([], []),
    "c1-persuade": (["opinion", "add", "consequence"], []),
    "c1-presentation": (["sequence", "topic", "conclude"], []),
    "c1-feedback": (["reproach", "encourage", "concede"], []),
    "c1-irony": (["indifference", "annoyance"], []),
    "c1-passe-simple": ([], []),
    "c1-nominal": ([], []),
    "c1-emphasis": ([], []),
    "c1-connectors": (["add", "contrast", "concede", "cause", "consequence", "condition", "purpose"], []),
    "c1-slang": (["annoyance"], []),
    "c1-subjunctive": (["purpose"], ["subjonctif"]),
}
