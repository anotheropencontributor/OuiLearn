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

package app.ouilearn.core.text

/**
 * Adjectives and nouns made from a verb's present participle but spelled differently from it:
 * « fatigant » and « fatiguant », « président » and « présidant », « savant » and « sachant ».
 * A verb's page links to its card and its card names the verb, so the two spellings are seen together.
 *
 * Checked by hand against the Académie française and OQLF notes on present participles and verbal
 * adjectives. Only pairs where the word comes from the verb and keeps a related sense are listed, so
 * « violent » isn't the adjective of « violer ». Keys and values are card ids of the bundled deck;
 * the first card a verb lists is the one its link opens.
 */
object ParticipleWords {
    private val byVerb: Map<String, List<String>> = mapOf(
        "lx-adherer-verb" to listOf("lx-adherent-noun"),
        "lx-convaincre-verb" to listOf("lx-convaincant-adj"),
        "lx-differer-verb" to listOf("lx-different-adj"),
        "lx-diverger-verb" to listOf("lx-divergent-adj"),
        "lx-emerger-verb" to listOf("lx-emergent-adj"),
        "lx-equivaloir-verb" to listOf("lx-equivalent-noun"),
        "lx-exceder-verb" to listOf("lx-excedent-noun"),
        "lx-exceller-verb" to listOf("lx-excellent-adj"),
        "lx-fabriquer-verb" to listOf("lx-fabricant-noun"),
        "lx-fatiguer-verb" to listOf("lx-fatigant-adj"),
        "lx-indifferer-verb" to listOf("lx-indifferent-adj"),
        "lx-influer-verb" to listOf("lx-influent-adj"),
        "lx-intriguer-verb" to listOf("lx-intrigant-adj", "lx-intrigant-noun"),
        "lx-negliger-verb" to listOf("lx-negligent-adj"),
        "lx-preceder-verb" to listOf("lx-precedent-adj", "lx-precedent-noun"),
        "lx-presider-verb" to listOf("lx-president-noun"),
        "lx-provoquer-verb" to listOf("lx-provocant-adj"),
        "lx-referer-verb" to listOf("lx-referent-noun"),
        "lx-resider-verb" to listOf("lx-resident-noun"),
        "lx-savoir-verb" to listOf("lx-savant-adj", "lx-savant-noun"),
        "lx-somnoler-verb" to listOf("lx-somnolent-adj"),
        "lx-suffoquer-verb" to listOf("lx-suffocant-adj"),
        "lx-urger-verb" to listOf("lx-urgent-adj"),
        "lx-vaquer-verb" to listOf("lx-vacant-adj"),
    )

    private val byWord: Map<String, String> =
        byVerb.flatMap { (verb, words) -> words.map { it to verb } }.toMap()

    /** Every verb card id with its word card ids, for the deck's tests. */
    val all: Map<String, List<String>> get() = byVerb

    /** The adjective and noun cards made from the verb card [verbId], most often used first. */
    fun wordsOf(verbId: String): List<String> = byVerb[verbId].orEmpty()

    /** The verb card the adjective or noun card [wordId] is made from, if it's spelled differently. */
    fun verbOf(wordId: String): String? = byWord[wordId]
}
