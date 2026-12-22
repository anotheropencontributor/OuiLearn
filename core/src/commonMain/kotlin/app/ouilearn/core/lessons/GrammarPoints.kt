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

import app.ouilearn.core.deck.Level
import app.ouilearn.core.text.BrowseSearch
import app.ouilearn.core.text.VerbTense
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * One point of grammar, such as the « imparfait » or the « pronoms COD », with the lessons that teach
 * it and what else in the app goes with it. A lesson is the lesson of one point at most, and many
 * lessons, which teach words or a situation, have none. The names are in lower case, for a screen to
 * capitalise where it starts a line with one.
 */
@Serializable
data class GrammarPoint(
    /** Stable, since a page's address holds it: a point that goes is renamed or retired in ids.json. */
    val id: String,
    /** The id of its [GrammarGroup]. */
    val group: String,
    /** The easiest level of its [lessons]. */
    val level: Level,
    /** Its name in French, as a French course calls it. */
    val name: String,
    /** Its name in English, or null for one the app names in French (a tense or a mood) or that is the same word. */
    @SerialName("name_en") val nameEn: String? = null,
    /** A few English words on what it is. */
    val hint: String,
    /** Other names it is looked up by, in either language, for [GrammarPoints.search]. */
    val search: List<String> = emptyList(),
    /** The lessons that teach it, in the order of the library, so the first is the one to open first. */
    val lessons: List<String>,
    /** Lessons that touch on it on the way to something else. */
    val also: List<String> = emptyList(),
    /** Common mistakes about it. */
    val mistakes: List<String> = emptyList(),
    /** The tenses Conjugation can ask for it, by their [VerbTense] names. */
    val tenses: List<String> = emptyList(),
    val texts: List<GrammarQuote> = emptyList(),
) {
    /** The tenses, in the order Conjugation lists them. A name this version doesn't know is left out. */
    val verbTenses: List<VerbTense> get() = VerbTense.entries.filter { it.name in tenses }

    fun name(french: Boolean): String = if (french) name else nameEn ?: name

    /** The name in the other language, to show beside [name], or null when there is only one. */
    fun otherName(french: Boolean): String? = nameEn?.let { if (french) it else name }
}

/** Words of a reading text that show a point at work, and the paragraph they are in, counted from 0 over the whole text. */
@Serializable
data class GrammarQuote(val id: String, val quote: String, val paragraph: Int)

@Serializable
data class GrammarGroup(val id: String, val title: String, @SerialName("title_fr") val titleFr: String) {
    fun title(french: Boolean): String = if (french) titleFr else title
}

@Serializable
data class GrammarPointFile(val version: Int, val groups: List<GrammarGroup>, val points: List<GrammarPoint>)

/** The grammar points of `deck/points.json`, and the ways the screens find one. */
class GrammarPoints(file: GrammarPointFile) {
    val groups: List<GrammarGroup> = file.groups
    val points: List<GrammarPoint> = file.points

    private val byId = points.associateBy { it.id }
    private val byLesson = points.flatMap { point -> point.lessons.map { it to point } }.toMap()

    /** What [search] looks through: the French name first, then the others, as [BrowseSearch] reads them. */
    private val searchTexts by lazy {
        points.map { point ->
            (listOfNotNull(point.name, point.nameEn) + point.search + point.hint)
                .joinToString(" | ") { singular(BrowseSearch.normalize(it, strictAccents = false)) }
        }
    }

    /** The words of each name in [searchTexts]. */
    private val searchWords by lazy { searchTexts.map { text -> text.split(" | ").map(::words) } }

    fun point(id: String): GrammarPoint? = byId[id]

    /** The point the lesson teaches, or null for a lesson with no grammar of its own. */
    fun of(lessonId: String): GrammarPoint? = byLesson[lessonId]

    /** The points a common mistake is about, usually one. */
    fun forMistake(mistakeId: String): List<GrammarPoint> = points.filter { mistakeId in it.mistakes }

    /** The points [tense] is practised for. */
    fun forTense(tense: VerbTense): List<GrammarPoint> = points.filter { tense.name in it.tenses }

    /** Every group with its points, in the order to list them. */
    fun byGroup(): List<Pair<GrammarGroup, List<GrammarPoint>>> =
        groups.map { group -> group to points.filter { it.group == group.id } }

    /**
     * The points [query] names, the closest first, then in the order they are listed. Either language
     * will do, singular or plural, in any English spelling, with or without accents. Letters inside a
     * word don't count, so « our » doesn't find « four ». Nothing typed finds nothing.
     *
     * When no name holds the words as typed, the points whose names hold each of them, in any order:
     * « plus que parfait », « order pronouns ».
     */
    fun search(query: String): List<GrammarPoint> {
        val search = BrowseSearch(singular(query))
        if (search.isEmpty) return emptyList()
        return points.indices
            .filter { search.matches(searchTexts[it]) }
            .map { points[it] to search.rank(searchTexts[it]) }
            .filter { (_, rank) -> rank < INSIDE_A_WORD }
            .sortedBy { (_, rank) -> rank }
            .map { (point, _) -> point }
            .ifEmpty { byWords(query) }
    }

    /** The points that have a word for each word of [query], those with all of them in one name first. */
    private fun byWords(query: String): List<GrammarPoint> {
        val typed = words(singular(BrowseSearch.normalize(query, strictAccents = false)))
        if (typed.isEmpty()) return emptyList()
        fun holds(words: List<String>) = typed.all { t -> words.any { startsOrIs(t, it) } }
        return points.indices
            .filter { holds(searchWords[it].flatten()) }
            .sortedBy { i -> if (searchWords[i].any(::holds)) 0 else 1 }
            .map { points[it] }
    }

    companion object {
        /** The [BrowseSearch.rank] of a query found only inside a word. */
        private const val INSIDE_A_WORD = 5

        private val NOT_A_WORD = Regex("[^\\p{L}\\p{N}]+")

        private val PLURAL = Regex("(\\p{L}{3})s(?!\\p{L})", RegexOption.IGNORE_CASE)

        /** Without the "s" of a plural, so « pronom COD » finds « pronoms COD ». Only to compare: « temps » loses it too. */
        private fun singular(text: String): String = text.replace(PLURAL, "$1")

        private fun words(text: String): List<String> = text.split(NOT_A_WORD).filter { it.isNotEmpty() }

        /** « condition » is the start of « conditionnel », but a short word such as « en » has to be the whole one. */
        private fun startsOrIs(typed: String, word: String): Boolean = typed == word || (typed.length > 3 && word.startsWith(typed))

        private val json = Json { ignoreUnknownKeys = true }

        fun parse(text: String): GrammarPoints = GrammarPoints(json.decodeFromString(GrammarPointFile.serializer(), text))
    }
}
