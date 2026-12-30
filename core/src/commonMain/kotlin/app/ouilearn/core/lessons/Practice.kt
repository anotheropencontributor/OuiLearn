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

package app.ouilearn.core.lessons

import app.ouilearn.core.phrases.PhraseKind
import app.ouilearn.core.smallwords.WordChoice
import app.ouilearn.core.text.VerbTense
import app.ouilearn.core.whichtense.TenseGroup
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Where else in the app a lesson or a common mistake can be practised. These are only links: the
 * trainers they open are practice beside FSRS, so nothing here adds a queue or a score.
 */
@Serializable
data class Practice(
    /** Conjugation asks these tenses for one round, by their [VerbTense] names. */
    val tenses: List<String> = emptyList(),
    /** Le or la is worth a round. */
    val gender: Boolean = false,
    /** Small words asks about these, each as [WordChoice] writes it. */
    @SerialName("small_words") val smallWords: List<String> = emptyList(),
    /** Which tense? asks about these contrasts, by the IDs of their [TenseGroup]s. */
    @SerialName("which_tense") val whichTense: List<String> = emptyList(),
    /** Cards each phrase trainer asks first, by deck id. */
    val expressions: List<String> = emptyList(),
    val constructions: List<String> = emptyList(),
    val linking: List<String> = emptyList(),
    /** Topics whose words go with this, by topic id. */
    val topics: List<String> = emptyList(),
) {
    /** The tenses, in the order Conjugation lists them. A name this version doesn't know is left out. */
    val verbTenses: List<VerbTense> get() = VerbTense.entries.filter { it.name in tenses }

    /** The groups of Small words, without those this version doesn't know. */
    val wordChoices: List<WordChoice> get() = smallWords.flatMap(WordChoice::parse)

    /** The contrasts of Which tense?, without those this version doesn't know. */
    val tenseGroups: List<TenseGroup> get() = whichTense.mapNotNull(TenseGroup::of)

    /** Whether a trainer asks about it, not only a topic. */
    val hasTrainer: Boolean get() = verbTenses.isNotEmpty() || gender || wordChoices.isNotEmpty() || tenseGroups.isNotEmpty() || PhraseKind.entries.any { phrases(it).isNotEmpty() }

    fun phrases(kind: PhraseKind): List<String> = when (kind) {
        PhraseKind.Expressions -> expressions
        PhraseKind.Constructions -> constructions
        PhraseKind.LinkingWords -> linking
    }

    companion object {
        /** [tenses] as one route argument, and back. */
        fun tenseKey(tenses: Collection<VerbTense>): String = tenses.joinToString(",") { it.name }

        fun tensesOf(key: String?): Set<VerbTense> {
            val names = key?.split(',').orEmpty().toSet()
            return VerbTense.entries.filter { it.name in names }.toSet()
        }

        /** Card ids as one route argument, and back. Deck ids never hold a comma. */
        fun idKey(ids: Collection<String>): String = ids.joinToString(",")

        fun idsOf(key: String?): Set<String> = key?.split(',')?.filter { it.isNotBlank() }?.toSet().orEmpty()
    }
}
