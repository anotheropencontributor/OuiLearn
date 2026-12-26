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

package app.ouilearn.core.deck

/**
 * Words that are filed as something else but that a learner looks for under Linking words or
 * Constructions too. « et », « mais » and « parce que » are grammar words (`grammar.json`) and
 * « cependant » or « ensuite » are frequency-list adverbs, yet a Linking words filter without them
 * looks broken. Their own type stays as it is, so study settings that pick types don't change.
 */
object AlsoListedAs {
    private val SPACES = Regex("\\s+")

    internal val linking = setOf(
        // Grammar words that join or order ideas.
        "et", "ou", "mais", "donc", "ni", "car", "lorsque", "puisque", "quoique", "quand", "comme",
        "parce que", "pendant que", "tandis que", "bien que", "pour que", "afin que", "dès que",
        "depuis que", "avant que", "après que", "sans que", "à moins que", "jusqu'à ce que",
        "même si", "ainsi que", "c'est-à-dire", "quant à", "en fait", "par contre", "quand même",
        "tout de même", "au moins", "grâce à", "à cause de", "au lieu de", "afin de", "malgré",
        "lors de", "tout à coup", "concernant",
        // Frequency-list adverbs used to link sentences.
        "si", "cependant", "alors", "ensuite", "enfin", "ainsi", "toutefois", "puis", "aussi",
        "finalement", "également", "notamment", "effectivement", "d'abord", "premièrement",
        "deuxièmement", "troisièmement", "désormais", "dorénavant", "voire", "auparavant", "aussitôt",
        "entre-temps",
        // Expressions in the core deck that work as linking words.
        "en effet",
    )

    internal val constructions = setOf(
        "ne... que", "ne... plus", "ne... plus que", "ne... guère", "ne... point", "venir de",
        "être en train de", "sur le point de", "est-ce que", "qu'est-ce que", "qu'est-ce qui",
        "n'est-ce pas", "il y avait", "il y aura", "au fur et à mesure", "de plus en plus",
        "de moins en moins", "peu importe",
    )

    internal fun key(term: String): String =
        term.trim().lowercase().replace('’', '\'').replace("…", "...").replace(SPACES, " ")

    /** The other type [term] is listed under, if any. */
    fun typeOf(term: String): EntryType? = when (key(term)) {
        in linking -> EntryType.Connector
        in constructions -> EntryType.Construction
        else -> null
    }
}
