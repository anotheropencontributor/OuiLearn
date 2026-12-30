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

package app.ouilearn.core.reading

import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.json.Json

@Serializable
data class ReadingFile(val version: Int, val texts: List<ReadingText>)

@Serializable
enum class ReadingKind {
    /** A public-domain text as first published. */
    @SerialName("original") Original,

    /** A simple retelling written for OuiLearn, after a public-domain story. */
    @SerialName("retold") Retold,

    /** An everyday text written for OuiLearn, such as a message, a notice or a short account. */
    @SerialName("written") Written,
}

/** What sort of text it is, for the library's filters and the line under a title. Stored names. */
@Serializable
enum class ReadingForm {
    @SerialName("fable") Fable,
    @SerialName("tale") Tale,
    @SerialName("story") Story,
    @SerialName("novel") Novel,
    @SerialName("poem") Poem,
    @SerialName("song") Song,
    @SerialName("play") Play,
    @SerialName("letter") Letter,
    @SerialName("speech") Speech,
    @SerialName("essay") Essay,
    @SerialName("law") Law,

    /** Articles, reviews, opinion pieces, interviews and podcasts. */
    @SerialName("press") Press,
    @SerialName("everyday") Everyday,
}

/** What a text is about, for the library's filters. Stored names. */
@Serializable
enum class ReadingTheme {
    /** Stories, poems and plays. */
    @SerialName("literature") Literature,

    /** Philosophy, ethics and essays on how to live or think. */
    @SerialName("ideas") Ideas,

    /** Rights, laws and the speeches and texts that shaped them. */
    @SerialName("rights") Rights,

    /** Messages, notices and accounts of daily life. */
    @SerialName("everyday") Everyday,

    /** How people live in France and Québec, and what they grew up with. */
    @SerialName("culture") Culture,
}

/** Under what terms OuiLearn ships a text, which its credit line says. Stored names. */
@Serializable
enum class ReadingLicence {
    /** Public domain everywhere OuiLearn is distributed; retellings and written texts are OuiLearn's own, CC BY-SA 4.0. */
    @SerialName("public-domain") PublicDomain,

    /**
     * A federal Canadian law printed in both its official languages, like the Canadian Charter:
     * the English is the law's own wording, reproduced under the Reproduction of Federal Law Order.
     */
    @SerialName("canada-federal-law") CanadianFederalLaw,

    /**
     * A French official text reused under Etalab's Licence Ouverte 2.0, which asks for its source
     * and the date of the version: [ReadingText.source].
     */
    @SerialName("licence-ouverte-2.0") LicenceOuverte,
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
    val form: ReadingForm = ReadingForm.Story,
    val theme: ReadingTheme = ReadingTheme.Literature,
    /** Set for a text from or set in one region, such as Québec; null for the rest. */
    val region: Region? = null,
    val licence: ReadingLicence = ReadingLicence.PublicDomain,
    /** Where a licensed text was taken from and the date of its version, as its licence asks to credit. */
    val source: String? = null,
    val note: String? = null,
    /** For a text about culture: its group on the Culture page. */
    val culture: CultureGroup? = null,
    /** For a text about culture: a line in English that says what is in it for the reader. */
    val hook: String? = null,
    /** For an original: the printed edition the text was checked against (as transcribed on Wikisource). */
    val edition: String? = null,
    val paragraphs: List<ReadingParagraph>,
    val glossary: List<GlossaryItem> = emptyList(),
    /** Lessons that practise what the text uses. */
    val lessons: List<String> = emptyList(),
    /** Topic lists whose words go with the text. */
    val topics: List<String> = emptyList(),
    /** Two or three questions to check the text was understood, answered after reading it. Most texts about culture have none. */
    val questions: List<ReadingQuestion> = emptyList(),
    /** Set for a text the learner added, which is never in the app's own file: see [OwnText.asReading]. */
    @Transient val own: OwnText? = null,
) {
    /** Counted once: the library reads it for every row it draws and sorts by it. */
    val wordCount: Int by lazy { paragraphs.sumOf { it.wordCount } }

    /** Minutes to read it slowly, as a learner would, at about 80 words a minute. */
    val minutes: Int get() = Reading.minutes(wordCount)

    /**
     * The text cut where its paragraphs start a new page. A short text is one page; a long one
     * has a page for each chapter or part, and its questions sit at the end of their page.
     */
    val pages: List<ReadingPage> by lazy {
        val starts = paragraphs.indices.filter { it == 0 || paragraphs[it].page != null }
        starts.mapIndexed { n, start ->
            val end = starts.getOrNull(n + 1) ?: paragraphs.size
            val last = n == starts.lastIndex
            ReadingPage(
                index = n,
                title = paragraphs[start].page?.takeIf { it.isNotBlank() },
                firstParagraph = start,
                paragraphs = paragraphs.subList(start, end),
                questions = questions.filter { q -> q.page == n || (last && (q.page == null || q.page > n)) },
            )
        }
    }

    /** Whether the text is read a page at a time. */
    val paged: Boolean get() = paragraphs.drop(1).any { it.page != null }

    /** Whether it is the law's own wording in both languages, so the English is not a translation. */
    val law: Boolean get() = licence == ReadingLicence.CanadianFederalLaw
}

/**
 * A paragraph in French with its English. [page] starts a new page here, named by it (a chapter's
 * number or title), or unnamed when blank. [footnote] is French shown under it in small type, such
 * as the printed edition's translation of a line in Provençal.
 */
@Serializable
data class ReadingParagraph(val fr: String, val en: String, val page: String? = null, val footnote: String? = null) {
    val wordCount: Int by lazy { fr.split(Reading.WORD_SEP).count { it.any(Char::isLetter) } }
}

/** One page of a text: [firstParagraph] is its first paragraph's place in the whole text. */
data class ReadingPage(
    val index: Int,
    val title: String?,
    val firstParagraph: Int,
    val paragraphs: List<ReadingParagraph>,
    val questions: List<ReadingQuestion>,
) {
    val minutes: Int get() = Reading.minutes(paragraphs.sumOf { it.wordCount })
}

/** A multiple-choice question on a text: [why] (in English) points to the line that answers it. */
@Serializable
data class ReadingQuestion(
    val question: String,
    @SerialName("question_en") val questionEn: String,
    val choices: List<String>,
    val answer: String,
    val why: String,
    /** The page it is asked at the end of, from 0; null asks it at the end of the text. */
    val page: Int? = null,
)

/**
 * A word or phrase the decks don't have, or have with another meaning, explained for this text.
 * [card] is the card it opens, where [GlossaryCards] can't tell from the meanings alone (« fade »
 * glossed "dull, flat" is the card for tasteless). [forms] are how the text writes it where the term
 * alone doesn't find it: « taille encore ma plume » for « tailler sa plume ».
 */
@Serializable
data class GlossaryItem(val term: String, val en: String, val card: String? = null, val forms: List<String> = emptyList())

object Reading {
    internal val WORD_SEP = Regex("""[\s'’]+""")
    private val json = Json { ignoreUnknownKeys = true }

    fun parse(text: String): ReadingFile = json.decodeFromString(ReadingFile.serializer(), text)

    /** Minutes to read [words] slowly, as a learner would, at about 80 words a minute; at least one. */
    fun minutes(words: Int): Int = maxOf(1, (words + 40) / 80)
}
