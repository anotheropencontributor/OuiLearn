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
import app.ouilearn.core.deck.Region
import app.ouilearn.core.notes.NoteWords
import app.ouilearn.core.text.GrammarWords
import app.ouilearn.core.text.MarkWord
import app.ouilearn.core.text.WordMarker
import app.ouilearn.data.DeckRepository.Companion.CUSTOM_PREFIX
import app.ouilearn.data.db.OuiDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext

/** Finds the words of running text, and the texts that use a word. */
class WordFinder internal constructor(private val db: OuiDatabase, private val content: ContentRepository, kept: KeptLists) {
    private val marker = kept.list<WordMarker>()
    private val textUses = kept.list<WordUses>()
    private val lessonUses = kept.list<WordUses>()
    private val noteWords = kept.list<NoteWords>()

    /** Sentences for a word's page, from the same lessons and texts. */
    val sentences = WordSentences(this, content)

    /**
     * Finds the words of running text, for tapping and underlining them in lessons, situations and
     * reading: every entry, the learner's own cards included, with its inflected forms from
     * `deck/forms.json`, and the grammar words of `deck/grammar.json`. Built once, off the main thread.
     */
    suspend fun wordMarker(): WordMarker = marker.get {
        val grammarJson = withContext(Dispatchers.IO) { content.grammarJson() }
        val forms = content.wordForms()
        val words = db.entries().markWords().mapNotNull { w ->
            runCatching { Level.valueOf(w.level) }.getOrNull()?.let {
                MarkWord(w.id, w.term, if (w.id.startsWith(CUSTOM_PREFIX)) w.gloss else Spelling.spell(w.gloss), it, POS.find(w.json)?.groupValues?.get(1), regional = w.region != Region.All.name)
            }
        }
        WordMarker(words, forms, GrammarWords.markWords(GrammarWords.parse(grammarJson)))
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
        content.reading().texts.map { t -> t.id to t.paragraphs.map { it.fr } }
    }

    /**
     * The lessons whose examples use each word, the same way as [textUses].
     */
    suspend fun lessonUses(): WordUses = uses(lessonUses) {
        content.lessons().lessons.map { l -> l.id to l.examples.map { it.fr } }
    }

    private suspend fun uses(list: KeptLists.Kept<WordUses>, sources: suspend () -> List<Pair<String, List<String>>>): WordUses {
        val marker = wordMarker()
        return list.get(key = marker) {
            val out = HashMap<String, MutableList<String>>()
            for ((sourceId, text) in sources()) {
                val ids = LinkedHashSet<String>()
                for (line in text) marker.tappable(line).forEach { w -> w.word?.let { ids += it.id } }
                for (id in ids) out.getOrPut(id) { ArrayList(2) } += sourceId
            }
            WordUses(out)
        }
    }

    private companion object {
        /** The part of speech in an entry's stored json, e.g. "pos":"n. m.". */
        private val POS = Regex("\"pos\"\\s*:\\s*\"([^\"]*)\"")
    }
}

/** The ids of the reading texts, or of the lessons, whose French uses each word, by word id, in content order. */
class WordUses(private val byWord: Map<String, List<String>>) {
    fun of(wordId: String): List<String> = byWord[wordId].orEmpty()
}
