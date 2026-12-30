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

package app.ouilearn.core.routine

import app.ouilearn.core.answer.AnswerChecker
import app.ouilearn.core.deck.Topic
import app.ouilearn.core.lessons.GrammarPoints
import app.ouilearn.core.lessons.Lesson
import app.ouilearn.core.progress.IdChanges
import app.ouilearn.core.reading.ReadingText
import app.ouilearn.core.search.ContentSearch
import app.ouilearn.core.smallwords.WordGroup
import app.ouilearn.core.text.BrowseSearch
import app.ouilearn.core.text.VerbTense
import app.ouilearn.core.whichtense.TenseGroup

/** A lesson, text, topic, tense, group of small words, or group of Which tense? that a line of a routine can name by its [id]. */
data class KnownName(val id: String, val title: String)

/**
 * The names that the lines of a routine can use: the IDs of the content, the names of the tenses, and in
 * [own] the titles of the learner's texts with their IDs. A name that isn't here is never guessed. For one,
 * [close] finds those that could have been meant.
 */
class RoutineNames(
    lessons: List<Lesson>,
    points: GrammarPoints,
    texts: List<ReadingText>,
    topics: List<Topic>,
    private val own: Map<String, String> = emptyMap(),
    private val ids: IdChanges = IdChanges(),
) {
    private val byId: Map<RoutineKind, Map<String, KnownName>> = mapOf(
        RoutineKind.NamedLesson to lessons.map { KnownName(it.id, it.title) },
        RoutineKind.NamedText to texts.map { KnownName(it.id, it.title) },
        RoutineKind.Topic to topics.map { KnownName(it.id, it.title) },
        RoutineKind.Conjugation to VerbTense.entries.map { KnownName(it.name, ContentSearch.TENSE_NAMES.getValue(it).first()) },
        RoutineKind.SmallWords to WordGroup.entries.map { KnownName(it.id, ContentSearch.WORD_GROUP_NAMES.getValue(it).first()) },
        RoutineKind.WhichTense to TenseGroup.entries.map { KnownName(it.id, ContentSearch.TENSE_GROUP_NAMES.getValue(it).first()) },
    ).mapValues { (_, names) -> names.associateBy { it.id.lowercase() } }

    /** What is known of a name: [about] is every word that says what it is, as [words] gives them. */
    private class Entry(val name: KnownName, val about: Set<String>)

    /** Only a name that isn't known needs these, and they take a while. */
    private val entries: Map<RoutineKind, List<Entry>> by lazy {
        mapOf(
            RoutineKind.NamedLesson to lessons.map { l -> entry(l.id, l.title, listOfNotNull(l.titleFr) + points.of(l.id)?.names.orEmpty()) },
            RoutineKind.NamedText to texts.map { t -> entry(t.id, t.title, listOf(t.titleEn, t.author)) },
            RoutineKind.Topic to topics.map { t -> entry(t.id, t.title, listOfNotNull(t.titleFr, t.summary) + t.entries) },
            RoutineKind.Conjugation to VerbTense.entries.map { tense -> ContentSearch.TENSE_NAMES.getValue(tense).let { entry(tense.name, it.first(), it) } },
            RoutineKind.SmallWords to WordGroup.entries.map { group -> ContentSearch.WORD_GROUP_NAMES.getValue(group).let { entry(group.id, it.first(), it) } },
            RoutineKind.WhichTense to TenseGroup.entries.map { group -> ContentSearch.TENSE_GROUP_NAMES.getValue(group).let { entry(group.id, it.first(), it) } },
        )
    }

    private fun entry(id: String, title: String, more: List<String>) = Entry(KnownName(id, title), (more + id + title).flatMapTo(HashSet(), ::words))

    /** The ID that [written] stands for, whatever its letters' size and its dashes, or null when there is none. */
    fun find(kind: RoutineKind, written: String): String? {
        val id = written.replace(DASH, "-").lowercase()
        val known = byId[kind] ?: return null
        return (known[id] ?: known[RoutineStep(kind, id).current(ids).of?.lowercase()])?.id ?: own.values.firstOrNull { kind == RoutineKind.NamedText && it == written }
    }

    /** The ID of the learner's text called [title], or null when there is none, or more than one that it could be. */
    fun findOwn(title: String): String? = own[title] ?: plainTitle(title).ifEmpty { null }?.let { wanted -> own.filterKeys { plainTitle(it) == wanted }.values.singleOrNull() }

    /** What the lesson, text, or topic of [step] is called, or null for one that isn't known. */
    fun titleOf(step: RoutineStep): String? = byId[step.kind]?.get(step.of?.lowercase())?.title ?: own.entries.firstOrNull { it.value == step.of }?.key

    /** Whether [text] is the title of the lesson or text that [written] stands for. */
    fun isTitle(kind: RoutineKind, written: String, text: String): Boolean =
        find(kind, written)?.let { byId[kind]?.get(it.lowercase()) }?.let { plainTitle(it.title) == plainTitle(text) } == true

    /**
     * Up to three names that could have been meant by [written], which had [title] beside it, the closest
     * first. A slip in the name counts most, then its words: what it says it is about has to be most of what
     * the other is called, or it isn't close.
     */
    fun close(kind: RoutineKind, written: String, title: String?): List<KnownName> {
        val id = written.replace(DASH, "-").lowercase().take(LONGEST)
        val asked = (words(id) + words(title.orEmpty().take(LONGEST))).toSet()
        val level = LEVEL.find(id)?.value
        val name = title?.let(::plainTitle)?.takeIf { it.isNotEmpty() }
        return entries[kind].orEmpty().mapNotNull { entry ->
            val other = entry.name.id.lowercase()
            val slips = AnswerChecker.levenshtein(id, other)
            val score = when {
                name != null && plainTitle(entry.name.title) == name -> 3f
                slips <= maxOf(1, minOf(id.length, other.length) / 5) -> 3f - slips * 0.1f
                asked.isEmpty() -> 0f
                else -> asked.count { word -> entry.about.any { it == word || near(word, it) } }.toFloat() / asked.size
            }
            if (score < CLOSE) null else entry.name to score + (if (level != null && other.startsWith(level)) SAME_LEVEL else 0f)
        }.sortedByDescending { it.second }.let { all -> all.filter { it.second > all.first().second - FAR_BEHIND } }.take(MOST).map { it.first }
    }

    companion object {
        private const val MOST = 3
        private const val LONGEST = 100
        private const val CLOSE = 0.6f
        private const val SAME_LEVEL = 0.3f
        private const val FAR_BEHIND = 0.25f
        private val DASH = Regex("[\\u2010-\\u2015\\u2212_]")
        private val LEVEL = Regex("^[abc][12]-")
        private val NOT_A_WORD = Regex("[^\\p{L}\\p{N}]+")

        /** Words that are in so many names that they tell nothing. */
        private val COMMON = setOf(
            "the", "and", "with", "your", "you", "for", "about", "say", "tell", "use", "talk", "what", "how", "les", "des", "une", "aux", "avec", "sur", "dans",
            "noun", "verb", "adj", "adv", "phrase", "lesson", "text", "topic", "french", "part", "simple", "fable",
        )

        /** The words of [text] that say something, without accents and in the singular. */
        private fun words(text: String): List<String> = BrowseSearch.normalize(text.replace(CAPITAL, "$1 $2"), strictAccents = false).split(NOT_A_WORD)
            .filter { it.length > 2 && it !in COMMON }.map { if (it.length > 3) it.removeSuffix("s") else it }

        /** « conditional » and « conditionnel », but not two short words that begin alike. */
        private fun near(a: String, b: String): Boolean = minOf(a.length, b.length) >= 5 && (a.startsWith(b.take(6)) || b.startsWith(a.take(6)))

        /** A title however its apostrophes, spaces, and strokes were changed on the way. */
        private fun plainTitle(title: String): String = BrowseSearch.normalize(title, strictAccents = true).replace(NOT_A_WORD, " ").trim()

        /** The names of the tenses are several words in one: PasseCompose. */
        private val CAPITAL = Regex("(\\p{Ll})(\\p{Lu})")
    }
}
