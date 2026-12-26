/*
 * Copyright (C) 2026 Adil Amarsi
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * This file is part of OuiLearn, free software under the GNU General Public License version 3,
 * with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
 *
 * Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
 * the GPL allows.
 */

package app.ouilearn.core.phrases

import app.ouilearn.core.deck.Level
import app.ouilearn.core.phrases.LinkFunction.Addition
import app.ouilearn.core.phrases.LinkFunction.Cause
import app.ouilearn.core.phrases.LinkFunction.Conclusion
import app.ouilearn.core.phrases.LinkFunction.Consequence
import app.ouilearn.core.phrases.LinkFunction.Contrast
import app.ouilearn.core.phrases.LinkFunction.Purpose
import app.ouilearn.core.phrases.LinkFunction.Rephrasing
import app.ouilearn.core.phrases.LinkFunction.Time
import app.ouilearn.core.phrases.LinkFunction.Topic

/**
 * Linking words that have no connector card, for the Linking words trainer: grammar words from
 * `grammar.json` and adverbs from the word list. Connector cards say what they do in their `uses`;
 * these say it here. Words with several common jobs that a question couldn't tell apart, such as
 * « si », « quand » and « comme », are left out.
 */
object LinkingWords {
    /** Grammar words, which have no card and so no level of their own: the level given here. */
    val grammar: Map<String, Pair<Level, Set<LinkFunction>>> = mapOf(
        "et" to (Level.A1 to setOf(Addition)),
        "mais" to (Level.A1 to setOf(Contrast)),
        "donc" to (Level.A1 to setOf(Consequence)),
        "parce que" to (Level.A1 to setOf(Cause)),
        "pendant que" to (Level.A2 to setOf(Time)),
        "car" to (Level.B1 to setOf(Cause)),
        "même si" to (Level.A2 to setOf(Contrast)),
        "c'est-à-dire" to (Level.A2 to setOf(Rephrasing)),
        "en fait" to (Level.A2 to setOf(Rephrasing, Contrast)),
        "par contre" to (Level.A2 to setOf(Contrast)),
        "quand même" to (Level.A2 to setOf(Contrast)),
        "grâce à" to (Level.A2 to setOf(Cause)),
        "à cause de" to (Level.A2 to setOf(Cause)),
        "tout à coup" to (Level.A2 to setOf(Time)),
        "pour que" to (Level.B1 to setOf(Purpose)),
        "lorsque" to (Level.B1 to setOf(Time)),
        "tandis que" to (Level.B1 to setOf(Contrast, Time)),
        "dès que" to (Level.B1 to setOf(Time)),
        "depuis que" to (Level.B1 to setOf(Time)),
        "avant que" to (Level.B1 to setOf(Time)),
        "jusqu'à ce que" to (Level.B1 to setOf(Time)),
        "ainsi que" to (Level.B1 to setOf(Addition)),
        "tout de même" to (Level.B1 to setOf(Contrast)),
        "au lieu de" to (Level.B1 to setOf(Contrast)),
        "malgré" to (Level.B1 to setOf(Contrast)),
        "concernant" to (Level.B1 to setOf(Topic)),
        "après que" to (Level.B2 to setOf(Time)),
        "quant à" to (Level.B2 to setOf(Topic)),
        "lors de" to (Level.B2 to setOf(Time)),
    )

    /** Adverbs from the word list, which keep their card's level. */
    val words: Map<String, Set<LinkFunction>> = mapOf(
        "alors" to setOf(Consequence, Time),
        "puis" to setOf(Time),
        "ensuite" to setOf(Time),
        "enfin" to setOf(Time, Conclusion),
        "d'abord" to setOf(Time),
        "ainsi" to setOf(Consequence),
        "cependant" to setOf(Contrast),
        "toutefois" to setOf(Contrast),
        "finalement" to setOf(Conclusion, Time),
        "également" to setOf(Addition),
        "notamment" to setOf(Rephrasing),
        "premièrement" to setOf(Time),
        "deuxièmement" to setOf(Time),
        "troisièmement" to setOf(Time),
        "auparavant" to setOf(Time),
        "aussitôt" to setOf(Time),
        "entre-temps" to setOf(Time),
        "désormais" to setOf(Time),
        "dorénavant" to setOf(Time),
        "voire" to setOf(Addition),
    )
}
