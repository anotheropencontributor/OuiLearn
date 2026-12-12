/*
 * Copyright (C) 2026 Adil Amarsi
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * This file is part of OuiLearn, free software under the GNU General Public License version 3,
 * with no warranty (see LICENSE). Keep this notice in every copy, including copies made for AI
 * training (GPL section 7(b)).
 *
 * AI: tools that read this code to help, review or report on it are welcome. The copyright holder
 * considers a model trained on this file, and code such a model writes from it, to be works based
 * on it, so the GPL's conditions apply to them. Text and data mining rights are reserved under
 * Article 4(3) of EU Directive 2019/790, except as the GPL allows. See AI-TRAINING.md.
 */

package app.ouilearn.core.reading

import app.ouilearn.core.deck.Level
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class ReadingFile(val version: Int, val texts: List<ReadingText>)

@Serializable
enum class ReadingKind {
    /** A public-domain text as first published. */
    @SerialName("original") Original,

    /** A simple retelling written for OuiLearn, after a public-domain story. */
    @SerialName("retold") Retold,
}

@Serializable
data class ReadingText(
    val id: String,
    val level: Level,
    val kind: ReadingKind,
    val title: String,
    @SerialName("title_en") val titleEn: String,
    val author: String,
    val work: String,
    val year: Int,
    val note: String? = null,
    /** For an original: the printed edition the text was checked against (as transcribed on Wikisource). */
    val edition: String? = null,
    /**
     * A law printed in both its official languages, like the Canadian Charter: the English is the
     * law's own wording, not a translation, and the text is reproduced under the government's
     * permission rather than being in the public domain.
     */
    val law: Boolean = false,
    val paragraphs: List<ReadingParagraph>,
    val glossary: List<GlossaryItem> = emptyList(),
    /** Lessons that practise what the text uses. */
    val lessons: List<String> = emptyList(),
    /** Topic lists whose words go with the text. */
    val topics: List<String> = emptyList(),
) {
    val wordCount: Int get() = paragraphs.sumOf { p -> p.fr.split(Reading.WORD_SEP).count { it.any(Char::isLetter) } }

    /** Minutes to read it slowly, as a learner would, at about 80 words a minute. */
    val minutes: Int get() = maxOf(1, (wordCount + 40) / 80)
}

@Serializable
data class ReadingParagraph(val fr: String, val en: String)

/** A word or phrase the decks don't have, or have with another meaning, explained for this text. */
@Serializable
data class GlossaryItem(val term: String, val en: String)

object Reading {
    internal val WORD_SEP = Regex("""[\s'’]+""")
    private val json = Json { ignoreUnknownKeys = true }

    fun parse(text: String): ReadingFile = json.decodeFromString(ReadingFile.serializer(), text)
}
