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
import app.ouilearn.core.text.plainCharacters
import app.ouilearn.core.text.stripAccents

/** How the library orders a level's texts. */
enum class ReadingSort {
    /**
     * The order the texts ship in, a path through the level: texts written or retold for learners
     * first, then the originals, each shortest first, and long reads last.
     */
    Suggested,
    Shortest,
    Author,
    Year,
}

/** How long a text is: one page, or a long read of several pages. */
enum class ReadingLength { Short, Long }

/**
 * What the library shows: one [level], narrowed by the chosen kinds, forms, themes, regions and
 * lengths (any of the chosen in each group, every group that has a choice), and unread texts only.
 */
data class ReadingFilter(
    val level: Level? = null,
    val kinds: Set<ReadingKind> = emptySet(),
    val forms: Set<ReadingForm> = emptySet(),
    val themes: Set<ReadingTheme> = emptySet(),
    val regions: Set<Region> = emptySet(),
    val lengths: Set<ReadingLength> = emptySet(),
    val unreadOnly: Boolean = false,
    val sort: ReadingSort = ReadingSort.Suggested,
) {
    /** How many groups have a choice, for the filter button's count; the level and sort don't count. */
    val count: Int
        get() = listOf(kinds, forms, themes, regions, lengths).count { it.isNotEmpty() } + (if (unreadOnly) 1 else 0)

    fun cleared(): ReadingFilter = ReadingFilter(level = level, sort = sort)
}

val ReadingText.length: ReadingLength get() = if (paged) ReadingLength.Long else ReadingLength.Short

/** France when the text has no region of its own: everything not from Québec is filed under France. */
val ReadingText.from: Region get() = region ?: Region.France

/** How many of the words of a text the learner knows. Only words with a card count, each once: « le » and names don't. */
data class KnownWords(val known: Int, val words: Int) {
    val share: Float get() = if (words == 0) 0f else known.toFloat() / words
}

object ReadingLibrary {
    /** The texts [filter] lets through, in its order. [read] holds the IDs of texts already read. */
    fun apply(texts: List<ReadingText>, filter: ReadingFilter, read: Set<String>): List<ReadingText> {
        val shown = texts.filter { t ->
            (filter.level == null || t.level == filter.level) &&
                (filter.kinds.isEmpty() || t.kind in filter.kinds) &&
                (filter.forms.isEmpty() || t.form in filter.forms) &&
                (filter.themes.isEmpty() || t.theme in filter.themes) &&
                (filter.regions.isEmpty() || t.from in filter.regions) &&
                (filter.lengths.isEmpty() || t.length in filter.lengths) &&
                (!filter.unreadOnly || t.id !in read)
        }
        return when (filter.sort) {
            ReadingSort.Suggested -> shown
            ReadingSort.Shortest -> shown.sortedBy { it.wordCount }
            ReadingSort.Author -> shown.sortedWith(compareBy({ authorKey(it.author) }, { it.year }))
            ReadingSort.Year -> shown.sortedBy { it.year }
        }
    }

    /**
     * The texts to finish, first those in [recent], the one read last first, then the long reads left
     * longer ago, which are still in [started] and worth going back to. A short one left that long is
     * dropped, as on Today.
     */
    fun unfinished(texts: List<ReadingText>, recent: List<String>, started: Set<String>, read: Set<String>): List<ReadingText> {
        val byId = texts.associateBy { it.id }
        return recent.mapNotNull(byId::get) + texts.filter { it.paged && it.id in started && it.id !in read && it.id !in recent }
    }

    /**
     * The first text at [level] not yet read, in the suggested order. An everyday text from the
     * other region is there for words the learner's [region] doesn't say, so it waits until the
     * rest have been read. Those about culture have a place of their own ([Culture.next]).
     */
    fun next(texts: List<ReadingText>, level: Level, read: Set<String>, region: Region): ReadingText? {
        val unread = texts.filter { it.level == level && it.culture == null && it.id !in read }
        return unread.firstOrNull { suits(it, region) } ?: unread.firstOrNull()
    }

    /**
     * The unread short texts at a beginner's [level], the one with the largest share of words they know
     * first, by how much they know of each ([known], by ID). One about the other region waits until the
     * rest have been read. Empty from B1, and while they know less than [ENOUGH] of the first: someone
     * who starts at A2 knows many words that no card has asked yet, so a low count says nothing.
     */
    fun mostKnown(texts: List<ReadingText>, level: Level, read: Set<String>, region: Region, known: Map<String, KnownWords>): List<ReadingText> {
        if (!goesByKnownWords(level)) return emptyList()
        fun share(text: ReadingText) = known[text.id]?.share ?: 0f
        val unread = texts.filter { it.level == level && it.culture == null && !it.paged && it.id !in read }
            .sortedWith(compareBy<ReadingText> { !suits(it, region) }.thenByDescending(::share))
        return unread.takeIf { ordered -> ordered.isNotEmpty() && share(ordered.first()) >= ENOUGH }.orEmpty()
    }

    /** Whether the words a learner at [level] knows choose the text to read next. Later on, any text of the level has enough of them. */
    fun goesByKnownWords(level: Level): Boolean = level <= Level.A2

    private const val ENOUGH = 0.2f

    /** Whether [text] isn't an everyday text from the other region than the learner's [region]. */
    fun suits(text: ReadingText, region: Region): Boolean = text.kind != ReadingKind.Written || text.region == null || text.region == region

    /**
     * The short texts at [level] to listen to, in the suggested order, those not yet in [read] first.
     * One about the other region than the learner's [region] comes after the rest. Those about culture
     * have a place of their own ([Culture.next]).
     */
    fun toHear(texts: List<ReadingText>, level: Level, read: Set<String>, region: Region): List<ReadingText> =
        texts.filter { it.level == level && !it.paged && it.culture == null }.sortedWith(compareBy({ it.id in read }, { !suits(it, region) }))

    /**
     * The short texts Today picks from, one for each study day: those at [level] not yet in [read],
     * then those of the next level that has some. With nothing higher left, all of the level's come
     * round again. A text with pages is a longer sit-down read, which the library offers instead, and
     * those about culture come only where the learner put them ([Culture.next]).
     */
    fun daily(texts: List<ReadingText>, level: Level, read: Set<String>): List<ReadingText> {
        val short = texts.filter { !it.paged && it.culture == null }
        val unread = short.filter { it.level >= level && it.id !in read }
        val nearest = unread.minOfOrNull { it.level }
        return unread.filter { it.level == nearest }
            .ifEmpty { short.filter { it.level == level } }
            .ifEmpty { short.filter { it.level == Level.C1 } }
    }

    /**
     * Lower case, no accents, apostrophes and dashes as spaces, so « l’Étranger » finds « letranger » too.
     * Any apostrophe or space a keyboard types counts ([plainCharacters]).
     */
    fun normalise(text: String): String =
        stripAccents(plainCharacters(text).lowercase()).replace(JOINS, " ").replace(SPACES, " ").trim()

    /**
     * Sorts « Jean de La Fontaine » under L and « Victor Hugo » under H, by the last name. A hyphen
     * keeps a name whole (Desbordes-Valmore under D), a name of several words that is not split is
     * listed in [SURNAMES], and a body or anything else in [NOT_A_PERSON] sorts as it is written.
     * A real name in brackets after a pen name is left out: « Fadette (Henriette Dessaulles) »
     * sorts under F.
     */
    internal fun authorKey(author: String): String {
        val credited = author.replace(BRACKETS, " ").trim()
        val whole = normalise(credited)
        if (whole in NOT_A_PERSON) return whole
        SURNAMES.firstOrNull { " $whole ".contains(" $it ") }?.let { return it }
        val name = stripAccents(credited.lowercase()).replace(APOSTROPHES, " ").split(' ').filter { it.isNotEmpty() }
        val particle = setOf("de", "du", "des", "d", "la", "le")
        val start = name.indexOfFirst { it in particle }.takeIf { it > 0 && it < name.lastIndex }
        val last = if (start != null) name.drop(start).dropWhile { it == "de" || it == "d" || it == "du" }.joinToString(" ") else name.last()
        return last
    }

    private val JOINS = Regex("[’'‐-]")
    private val APOSTROPHES = Regex("[’']")
    private val SPACES = Regex("\\s+")
    private val BRACKETS = Regex("\\([^)]*\\)")
    private val SURNAMES = listOf("leprince de beaumont", "aubert de gaspe", "marie de france", "christine de pizan")
    private val NOT_A_PERSON = setOf(
        "assemblee nationale constituante", "chanson populaire", "loi constitutionnelle du canada", "parlement francais",
        "republique francaise",
    )
}
