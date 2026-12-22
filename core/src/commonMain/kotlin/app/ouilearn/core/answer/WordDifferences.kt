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

package app.ouilearn.core.answer

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * What tells a few words apart that learners mix up, by the ids of their cards. [either] gives, for
 * a card of [words], the others that say the same in most sentences: « endroit » for « lieu ».
 */
@Serializable
data class WordDifference(val words: List<String>, val text: String, val either: Map<String, List<String>> = emptyMap())

@Serializable
data class WordDifferences(val differences: List<WordDifference> = emptyList()) {
    /** What to say when one card's word was typed for the other's, or null. */
    fun between(id: String, other: String): String? =
        differences.firstOrNull { id != other && id in it.words && other in it.words }?.text

    /** Every line about the card [id]. */
    fun about(id: String): List<WordDifference> = differences.filter { id in it.words }

    /** The cards [id] is easily mixed up with. */
    fun mixedUpWith(id: String): Set<String> = about(id).flatMapTo(LinkedHashSet()) { it.words } - id

    /** The words that are as right as [id]'s own, spelled as they are typed. */
    fun eitherFor(id: String): List<String> = about(id).flatMap { it.either[id].orEmpty() }

    companion object {
        private val JSON = Json { ignoreUnknownKeys = true }

        fun parse(text: String): WordDifferences = JSON.decodeFromString(serializer(), text)
    }
}
