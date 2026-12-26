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

package app.ouilearn.data

import app.ouilearn.core.deck.Level
import app.ouilearn.core.reading.GlossaryItem
import app.ouilearn.core.reading.GlossedWords
import app.ouilearn.core.text.SentencePairs
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A lesson or a text a sentence comes from. A text's title is French in both languages. */
data class SentenceSource(val lesson: Boolean, val id: String, val title: String, val titleFr: String?, val level: Level)

/**
 * A sentence that uses a word, with the word from [start] until [end] (exclusive) in [fr]. In a text
 * it is in [paragraph], counted from 0; a lesson's examples have none.
 */
data class WordSentence(val fr: String, val en: String, val start: Int, val end: Int, val source: SentenceSource, val paragraph: Int? = null)

/**
 * Where a learner meets a word: a few [sentences] from lessons and texts at their level, and every
 * lesson and text that uses it. [more] counts those at their level that gave none of the sentences.
 */
data class WordMeetings(val sentences: List<WordSentence> = emptyList(), val sources: List<SentenceSource> = emptyList(), val more: List<SentenceSource> = emptyList())

/** Finds sentences for a word's page. They are shown there and never become part of a card. */
class WordSentences internal constructor(private val finder: WordFinder, private val content: ContentRepository) {

    /**
     * Where [wordId] comes up, for a learner at [level]. What is nearest to that level comes first,
     * and a lesson and a text take turns, so the few sentences don't all come from one kind.
     */
    suspend fun of(wordId: String, level: Level): WordMeetings = withContext(Dispatchers.Default) {
        val marker = finder.wordMarker()
        val lessonIds = finder.lessonUses().of(wordId).toSet()
        val textIds = finder.textUses().of(wordId).toSet()
        val lessons = content.lessons().lessons.filter { it.id in lessonIds || wordId in it.words }
        val texts = content.reading().texts.filter { it.id in textIds }

        val meanings = finder.meanings(listOf(wordId))
        val fromLessons = lessons.map { l ->
            Place(SentenceSource(true, l.id, l.title, l.titleFr, l.level), emptyList()) { l.examples.asSequence().map { Found(SentencePairs.Pair(it.fr, it.en)) } }
        }
        val fromTexts = texts.map { t ->
            Place(SentenceSource(false, t.id, t.title, null, t.level), t.glossary) {
                t.paragraphs.asSequence().flatMapIndexed { i, p -> SentencePairs.of(p.fr, p.en).map { Found(it, i) } }
            }
        }
        val places = takingTurns(fromLessons.nearest(level), fromTexts.nearest(level))
        val sentences = ArrayList<WordSentence>(SENTENCES)
        for (place in places) {
            if (sentences.size == SENTENCES) break
            place.sentence(wordId, GlossedWords(place.glossary, marker), meanings, known = sentences.map { it.fr })?.let { sentences += it }
        }
        val shown = sentences.map { it.source }.toSet()
        WordMeetings(
            sentences = sentences,
            sources = (fromLessons + fromTexts).map { it.source },
            more = places.map { it.source }.filter { it !in shown },
        )
    }

    private fun List<Place>.nearest(level: Level) = filter { it.source.level <= level }.sortedByDescending { it.source.level }

    private fun takingTurns(first: List<Place>, second: List<Place>): List<Place> = buildList {
        for (i in 0 until maxOf(first.size, second.size)) {
            first.getOrNull(i)?.let(::add)
            second.getOrNull(i)?.let(::add)
        }
    }

    /** A sentence of a lesson or a text, with the text's [paragraph] it is in. */
    private class Found(val pair: SentencePairs.Pair, val paragraph: Int? = null)

    private class Place(val source: SentenceSource, val glossary: List<GlossaryItem>, val found: () -> Sequence<Found>) {
        /**
         * The sentence here that shows the word best, close to [GOOD_LENGTH] letters: long enough to
         * say something, short enough to read at a glance. One where the word could be read as
         * another word as well is left out, and so is one where the text's glossary explains another word.
         */
        fun sentence(wordId: String, words: GlossedWords, meanings: Map<String, List<String>>, known: List<String>): WordSentence? = found()
            .filter { it.pair.fr.length in MIN_LENGTH..MAX_LENGTH && it.pair.fr !in known }
            .mapNotNull { found ->
                val pair = found.pair
                val word = words.of(pair.fr)
                    .firstOrNull { w -> w.card { meanings[it].orEmpty() } == wordId && (w.word.other == null || w.item?.card == wordId) }?.word ?: return@mapNotNull null
                WordSentence(pair.fr, pair.en, word.start, word.until, source, found.paragraph)
            }
            .minByOrNull { abs(it.fr.length - GOOD_LENGTH) }
    }

    companion object {
        /** The most sentences a word's page shows. */
        const val SENTENCES = 3
        private const val GOOD_LENGTH = 48
        private const val MIN_LENGTH = 12
        private const val MAX_LENGTH = 140
    }
}
