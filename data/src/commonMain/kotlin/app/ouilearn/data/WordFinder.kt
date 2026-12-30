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

import app.ouilearn.core.deck.Alternative
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.deck.otherForms
import app.ouilearn.core.notes.NoteWords
import app.ouilearn.core.reading.GlossaryItem
import app.ouilearn.core.reading.GlossedWords
import app.ouilearn.core.reading.KnownWords
import app.ouilearn.core.reading.ReadingLibrary
import app.ouilearn.core.reading.ReadingText
import app.ouilearn.core.text.ExpressionWords
import app.ouilearn.core.text.GrammarWords
import app.ouilearn.core.text.MarkWord
import app.ouilearn.core.text.Phrase
import app.ouilearn.core.text.WordMarker
import app.ouilearn.data.DeckRepository.Companion.QUERY_CHUNK
import app.ouilearn.data.db.OuiDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Finds the words of running text, and the texts that use a word. */
class WordFinder internal constructor(private val db: OuiDatabase, private val content: ContentRepository, private val own: OwnMeanings, kept: KeptLists) {
    private val marker = kept.list<WordMarker>()
    private val textUses = kept.list<WordUses>()
    private val lessonUses = kept.list<WordUses>()
    private val noteWords = kept.list<NoteWords>()
    private val expressionWords = kept.list<ExpressionWords>()
    private val levelUses = kept.list<WordUses>()

    /** Sentences for a word's page, from the same lessons and texts. */
    val sentences = WordSentences(this, content)

    /**
     * Finds the words of running text, for tapping and underlining them in lessons, situations and
     * reading: every entry, the learner's own cards included, with its inflected forms from
     * `deck/forms.json`, and the grammar words of `deck/grammar.json`. Built once, off the main thread.
     */
    suspend fun wordMarker(): WordMarker = marker.get(own.region()) {
        val grammarJson = withContext(Dispatchers.IO) { content.grammarJson() }
        val forms = content.wordForms()
        // Some twenty parts of speech for twenty thousand words, each kept once.
        val kinds = HashMap<String, String>()
        val rows = db.entries().markWords()
        val first = own.first(rows, { it.id }, { it.gloss })
        val words = rows.mapNotNull { w ->
            val pos = w.pos?.substringBefore('"')?.let { kinds.getOrPut(it) { it } }
            val written = w.formsIn?.let { json -> runCatching { FORMS_JSON.decodeFromString<WrittenForms>(json) }.getOrNull() }
            runCatching { Level.valueOf(w.level) }.getOrNull()?.let {
                MarkWord(
                    w.id, w.term, Spelling.gloss(w.id, first[w.id] ?: w.gloss), it, pos,
                    regional = w.region != Region.All.name,
                    feminine = written?.feminine.orEmpty(),
                    otherForms = written?.variants.orEmpty().otherForms,
                )
            }
        }
        val ids = words.mapTo(HashSet(words.size)) { it.id }
        WordMarker(words, forms, GrammarWords.markWords(GrammarWords.withCards(GrammarWords.parse(grammarJson), ids::contains)))
    }

    /** Finds the word at the cursor in a note, with the [wordMarker]. */
    suspend fun noteWords(): NoteWords {
        val marker = wordMarker()
        return noteWords.get(key = marker) { NoteWords(marker).also { it.prepare() } }
    }

    /**
     * The reading texts whose French uses each word, for a word's page. Worked out on the first page
     * opened, in one pass over every text, and kept with the [wordMarker] it was found with, so a new
     * card is found in the texts once the finder is built again.
     */
    suspend fun textUses(): WordUses = uses(textUses) {
        content.reading().texts.inFrench()
    }

    /**
     * An unread text of [level] that uses at least [FEWEST_WORDS] of the words just studied, or null when none
     * does. The two with the most of them take turns by the [day], so one that is left unread doesn't come
     * back each time. A text about the other region than the learner's [region] has no turn while another has as
     * many of the words. The words that most texts of the level have are no reason to read one.
     */
    suspend fun textWith(words: Set<String>, level: Level, read: Set<String>, region: Region, day: Long): SuggestedText? {
        if (words.size < FEWEST_WORDS) return null
        val texts = textsAt(level)
        val unread = texts.filter { it.id !in read }.ifEmpty { return null }
        val uses = levelUses(level)
        val ids = texts.mapTo(HashSet()) { it.id }
        val found = words.map { word -> uses.of(word).filter { it in ids } }.filter { it.size <= texts.size / 2 }.flatten().groupingBy { it }.eachCount()
        val suited = unread.map { SuggestedText(it, found[it.id] ?: 0) }.filter { it.words >= FEWEST_WORDS }.sortedByDescending { it.words }
        val (own, other) = suited.partition { ReadingLibrary.suits(it.text, region) }
        val most = own.firstOrNull()?.words ?: 0
        val best = suited.filter { it !in other || it.words > most }.take(2)
        return best.getOrNull(day.mod(best.size.coerceAtLeast(1)))
    }

    /** Reads the texts that [textWith] chooses from ahead of time, unless the learner has read them all. */
    suspend fun prepareTexts(level: Level, read: Set<String>) {
        if (textsAt(level).any { it.id !in read }) levelUses(level)
    }

    /** Whether the [wordMarker] is there already, so that finding words takes no noticeable time. */
    val ready: Boolean get() = marker.current() != null

    /** How many of its words the learner knows, for each text of [level], by its ID. */
    suspend fun knownIn(level: Level): Map<String, KnownWords> = withContext(Dispatchers.Default) {
        val words = levelUses(level).inEach(textsAt(level).map { it.id })
        val known = words.values.flatMapTo(HashSet()) { it }.chunked(QUERY_CHUNK).flatMapTo(HashSet()) { db.cards().knownAmong(it) }
        words.mapValues { (_, ids) -> KnownWords(ids.count { it in known }, ids.size) }
    }

    private suspend fun textsAt(level: Level): List<ReadingText> = content.reading().texts.filter { it.level == level }

    /**
     * [textUses] if a word's page had them worked out already, or else those of the texts of [level] alone. All
     * the texts take several times as long to read, and a study session needs no others.
     */
    private suspend fun levelUses(level: Level): WordUses {
        val marker = wordMarker()
        return textUses.current() ?: levelUses.get(key = marker to level) { usesIn(marker, textsAt(level).inFrench()) }
    }

    private fun List<ReadingText>.inFrench() = map { t -> Source(t.id, t.paragraphs.map { it.fr }, t.glossary) }

    /**
     * The lessons whose examples use each word, the same way as [textUses].
     */
    suspend fun lessonUses(): WordUses = uses(lessonUses) {
        content.lessons().lessons.map { l -> Source(l.id, l.examples.map { it.fr }) }
    }

    /** Looks through the texts, lessons, and expressions ahead of time: right after a start it is most of the wait on the first word's page. */
    suspend fun prepareUses() {
        textUses()
        lessonUses()
        expressionWords()
    }

    /** The expressions each word is in, and the words of each expression, with the [wordMarker]. */
    suspend fun expressionWords(): ExpressionWords {
        val marker = wordMarker()
        return expressionWords.get(key = marker) {
            ExpressionWords(marker, db.entries().phrases().map { Phrase(it.id, it.term, EntryType.valueOf(it.type)) })
        }
    }

    /** Every meaning of the entries with these [ids], by id. */
    internal suspend fun meanings(ids: Collection<String>): Map<String, List<String>> = withContext(Dispatchers.Default) {
        val region = own.region()
        ids.chunked(QUERY_CHUNK).flatMap { db.entries().getAll(it) }.associate { it.id to decodeEntry(it.json, region).en }
    }

    private suspend fun uses(list: KeptLists.Kept<WordUses>, sources: suspend () -> List<Source>): WordUses {
        val marker = wordMarker()
        return list.get(key = marker) { usesIn(marker, sources()) }
    }

    /** The marker only reads what it was made with, so several texts are gone through side by side. */
    private suspend fun usesIn(marker: WordMarker, sources: List<Source>): WordUses = withContext(readers) {
        val found = sources.map { source ->
            async { GlossedWords(source.glossary, marker).let { words -> source.lines.flatMap(words::of) } }
        }.awaitAll()
        // Only the words a glossary explains need their meanings read.
        val explained = found.flatMapTo(HashSet()) { words -> words.mapNotNull { w -> w.word.word?.id.takeIf { w.item != null } } }
        val meanings = meanings(explained)
        val out = HashMap<String, MutableList<String>>()
        sources.forEachIndexed { i, source ->
            for (id in found[i].mapNotNullTo(LinkedHashSet()) { w -> w.card { meanings[it].orEmpty() } }) out.getOrPut(id) { ArrayList(2) } += source.id
        }
        WordUses(out)
    }

    /** What [usesIn] reads: a lesson's examples, or a text with its glossary. */
    private class Source(val id: String, val lines: List<String>, val glossary: List<GlossaryItem> = emptyList())

    private companion object {
        /** One word in common is chance. */
        const val FEWEST_WORDS = 2

        private val FORMS_JSON = Json { ignoreUnknownKeys = true }
    }
}

/** What the word finder reads of a stored entry: its feminines, and its variants, which can be the same words written another way. */
@Serializable
private class WrittenForms(val feminine: List<String> = emptyList(), val variants: List<Alternative> = emptyList())

/** A [text] to read, with how many of the words just studied it uses. */
data class SuggestedText(val text: ReadingText, val words: Int)

/** The ids of the reading texts, or of the lessons, whose French uses each word, by word id, in content order. */
class WordUses(private val byWord: Map<String, List<String>>) {
    fun of(wordId: String): List<String> = byWord[wordId].orEmpty()

    /** The other way round: the ids of the words in each of [sources]. */
    fun inEach(sources: Collection<String>): Map<String, List<String>> {
        val out = sources.associateWith { ArrayList<String>() }
        for ((word, uses) in byWord) for (id in uses) out[id]?.add(word)
        return out
    }
}

/** Three at a time, so that a phone with four cores has one left for the page that is sliding in. */
internal val readers = Dispatchers.Default.limitedParallelism(3)
