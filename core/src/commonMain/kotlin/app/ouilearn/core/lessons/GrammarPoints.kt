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
import app.ouilearn.core.search.NameSearch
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
    /** Those of its [lessons] whose English title and goal already say what [name] would. */
    val said: List<String> = emptyList(),
    /** The same for their French title and goal. */
    @SerialName("said_fr") val saidFr: List<String> = emptyList(),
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

    /** Every name it is looked up by, its own first. */
    val names: List<String> get() = listOfNotNull(name, nameEn) + search

    fun name(french: Boolean): String = if (french) name else nameEn ?: name

    /** [name], to show with the title and goal of a lesson that teaches it, or null when those say it already. */
    fun beside(lessonId: String, french: Boolean): String? = name(french).takeIf { lessonId !in if (french) saidFr else said }

    /** The name in the other language, to show beside [name], or null when there is only one. */
    fun otherName(french: Boolean): String? = nameEn?.let { if (french) it else name }
}

/** Words of a reading text that show a point at work, and the paragraph they are in, counted from 0 over the whole text. */
@Serializable
data class GrammarQuote(val id: String, val quote: String, val paragraph: Int) {
    /** The quote as it stands in [text], its paragraph, with « … » where the sentence was cut short. */
    fun shown(text: String): String {
        val at = text.indexOf(quote).takeIf { it >= 0 } ?: return quote
        val before = text.take(at).trimEnd().lastOrNull()
        val after = text.drop(at + quote.length).trimStart()
        val fromStart = quote.first().let { it.isUpperCase() || !it.isLetter() } && (before == null || before in STARTS_AFTER)
        val ending = when {
            quote.last() in SENTENCE_ENDS || after.isEmpty() -> ""
            after.first() in SENTENCE_ENDS && text[at + quote.length] == after.first() -> after.first().toString()
            else -> "…"
        }
        return (if (fromStart) "" else "… ") + quote + ending
    }
}

private const val SENTENCE_ENDS = ".!?…"
private const val STARTS_AFTER = SENTENCE_ENDS + "«»\"“”:—–-]"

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

    private val names = NameSearch(points) { it.names + it.hint }

    fun point(id: String): GrammarPoint? = byId[id]

    /** The point the lesson teaches, or null for a lesson with no grammar of its own. */
    fun of(lessonId: String): GrammarPoint? = byLesson[lessonId]

    /** The name of the lesson's point, to show with its title and goal, or null when those say it already. */
    fun beside(lessonId: String, french: Boolean): String? =
        of(lessonId)?.beside(lessonId, french)

    /** The points a common mistake is about, usually one. */
    fun forMistake(mistakeId: String): List<GrammarPoint> = points.filter { mistakeId in it.mistakes }

    /** The points [tense] is practised for. */
    fun forTense(tense: VerbTense): List<GrammarPoint> = points.filter { tense.name in it.tenses }

    /** Every group with its points, in the order to list them. */
    fun byGroup(): List<Pair<GrammarGroup, List<GrammarPoint>>> =
        groups.map { group -> group to points.filter { it.group == group.id } }

    /** The points [query] names, the closest first, then in the order they are listed: see [NameSearch.search]. */
    fun search(query: String): List<GrammarPoint> = names.search(query)

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun parse(text: String): GrammarPoints = GrammarPoints(json.decodeFromString(GrammarPointFile.serializer(), text))
    }
}
