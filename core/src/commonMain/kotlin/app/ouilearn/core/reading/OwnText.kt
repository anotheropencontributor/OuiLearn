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
import app.ouilearn.core.notes.NoteLimits
import app.ouilearn.core.text.plainCharacters
import app.ouilearn.core.text.plainLine

/** A text the learner added. What nobody has to give is null when it wasn't. */
data class OwnText(
    val title: String,
    val paragraphs: List<OwnParagraph>,
    val titleEn: String? = null,
    val level: Level? = null,
    /** Who wrote it or where it comes from, in their words. */
    val from: String? = null,
    /** Lines that a later version of the app saved with it. This one can only keep them. */
    val later: List<String> = emptyList(),
) {
    /** Whether any of it has an English translation. */
    val hasEnglish: Boolean get() = paragraphs.any { it.en != null }

    /** Whether it is [other], apart from what only a later version of the app knows of. */
    fun isSameAs(other: OwnText): Boolean = copy(later = other.later) == other

    /**
     * Whether it says the same as [other], whatever its title, level, and source. An email program that
     * changed the quotation marks or the spaces on the way made no other text of it.
     */
    fun samePartsAs(other: OwnText): Boolean = paragraphs == other.paragraphs || paragraphs.map(::plain) == other.paragraphs.map(::plain)

    private fun plain(part: OwnParagraph) = OwnParagraph(plain(part.fr), part.en?.let(::plain))

    private fun plain(text: String) = text.lines().joinToString("\n") { plainCharacters(it).replace('“', '"').replace('”', '"').replace(SPACES, " ").trim() }

    /**
     * This as a text of the library, for the pages that show one. Whatever a text of the app has and
     * this can't, such as an author, is left empty, and [ReadingText.own] tells the two apart.
     */
    fun asReading(id: String): ReadingText = ReadingText(
        id = id,
        level = level ?: Level.A1,
        kind = ReadingKind.Written,
        title = title,
        titleEn = titleEn.orEmpty(),
        author = "",
        work = "",
        year = 0,
        form = ReadingForm.Everyday,
        theme = ReadingTheme.Everyday,
        paragraphs = paragraphs.flatMap { it.inParts() },
        own = this,
    )

    companion object {
        const val TITLE = 100
        const val FROM = 200

        /** The longest text with its English, as it is saved. A note can't be longer. */
        const val LENGTH = NoteLimits.TEXT

        /** The title of a text that came without one: its first words. */
        fun titleOf(paragraphs: List<OwnParagraph>): String = paragraphs.firstOrNull()?.fr.orEmpty().substringBefore('\n').shortened(FIRST_WORDS)

        /** The start of [this] in at most [length] characters, up to the end of a word. */
        internal fun String.shortened(length: Int): String {
            if (this.length <= length) return this
            val cut = take(length - 1)
            val end = cut.lastIndexOf(' ').takeIf { it >= length / 2 } ?: cut.length
            return plainLine(cut.take(end)).trimEnd(',', ';', ':', '.', '-', '–', '—', ' ', '\u00A0', '\u202F') + "…"
        }

        private const val FIRST_WORDS = 60
        private val SPACES = Regex(" +")
    }
}

/** A paragraph in French, with its English if it has any. Either can have line breaks, as a verse has. */
data class OwnParagraph(val fr: String, val en: String? = null) {
    /**
     * This as the pages show it. One pasted without its line breaks can be the whole text, and a page
     * takes very long to draw thousands of words to tap in one piece. So it is cut at the ends
     * of sentences, with its English after the last part. What is saved stays as it is.
     */
    internal fun inParts(): List<ReadingParagraph> {
        val parts = ArrayList<String>()
        var rest = fr
        while (rest.length > 2 * PART) {
            val end = partEnd(rest)
            parts += rest.take(end).trimEnd()
            rest = rest.drop(end).trimStart()
        }
        return parts.map { ReadingParagraph(it, "") } + ReadingParagraph(rest, en.orEmpty())
    }

    private companion object {
        /** About a printed page. */
        const val PART = 1_500
        const val ENDS = ".!?…»”"

        /** The spaces that keep a mark beside its word. */
        const val STAYS_TOGETHER = "\u00A0\u202F"

        /** Where the first part of [text] ends: after a line, else a sentence, else a word. */
        fun partEnd(text: String): Int {
            val half = PART / 2
            // A word of three letters before the full stop, so that « St. Paul » stays whole.
            val sentence = { i: Int -> text[i] == ' ' && text[i - 1] in ENDS && (2..4).all { text[i - it].isLetter() } && !text[i + 1].isLowerCase() }
            return (PART downTo half).firstOrNull { text[it] == '\n' }
                ?: (PART downTo half).firstOrNull(sentence)
                ?: (PART downTo half).firstOrNull { text[it].isWhitespace() && text[it] !in STAYS_TOGETHER }
                // Never between the two halves of an emoji.
                ?: if (text[PART].isLowSurrogate()) PART - 1 else PART
        }
    }
}
