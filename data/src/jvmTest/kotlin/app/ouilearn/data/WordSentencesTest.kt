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

import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Level
import app.ouilearn.data.db.OuiDatabase
import kotlinx.coroutines.runBlocking
import org.junit.AfterClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test

/** The sentences a word's page shows, from the bundled lessons and texts. */
class WordSentencesTest {
    private suspend fun idOf(term: String, pos: String) =
        db.entries().withTerms(listOf(term)).map { it.id }.first { deck.get(it)?.pos == pos }

    private suspend fun meetings(term: String, pos: String, level: Level) = deck.finder.sentences.of(idOf(term, pos), level)

    @Test
    fun aCommonWordShowsThreeSentencesAndHasMore() = runBlocking {
        val aller = meetings("aller", "verbe", Level.A2)
        assertEquals(WordSentences.SENTENCES, aller.sentences.size)
        assertEquals(3, aller.sentences.map { it.source }.toSet().size)
        assertTrue(aller.sentences.any { it.source.lesson } && aller.sentences.any { !it.source.lesson })
        assertTrue(aller.more.isNotEmpty())
        assertTrue(aller.sources.containsAll(aller.more))
    }

    @Test
    fun aSentenceIsAtTheLearnersLevelAndReadsAsTheWord() = runBlocking {
        val marker = deck.finder.wordMarker()
        for ((term, pos) in listOf("aller" to "verbe", "femme" to "nom", "grand" to "adjectif", "temps" to "nom", "être" to "verbe")) {
            for (level in listOf(Level.A1, Level.B1)) {
                val id = idOf(term, pos)
                for (s in deck.finder.sentences.of(id, level).sentences) {
                    assertTrue("$term: ${s.source}", s.source.level <= level)
                    val word = marker.tappable(s.fr).single { it.start == s.start && it.end == s.end }
                    assertEquals(id, word.word?.id)
                    assertEquals(null, word.other)
                }
            }
        }
    }

    @Test
    fun aSentenceOfATextSaysWhichParagraphItIsIn() = runBlocking {
        val texts = ContentRepository(SourceAssets()).reading().texts.associateBy { it.id }
        val sentences = listOf("aller" to "verbe", "femme" to "nom", "temps" to "nom").flatMap { (term, pos) -> meetings(term, pos, Level.B1).sentences }
        assertTrue(sentences.any { (it.paragraph ?: 0) > 0 })
        for (s in sentences) {
            if (s.source.lesson) assertEquals(null, s.paragraph)
            else assertTrue(s.fr, s.fr in texts.getValue(s.source.id).paragraphs[s.paragraph!!].fr)
        }
    }

    @Test
    fun aWordOfTheLearnersOwnHasNone() = runBlocking {
        val id = DeckRepository.CUSTOM_PREFIX + "covoit"
        deck.own.save(Entry(id = id, type = EntryType.Word, level = Level.A1, term = "covoit", en = listOf("ride share")))
        assertEquals(WordMeetings(), deck.finder.sentences.of(id, Level.C2))
    }

    companion object {
        private lateinit var db: OuiDatabase
        private lateinit var deck: DeckRepository

        @BeforeClass
        @JvmStatic
        fun setUp() = runBlocking<Unit> {
            db = memoryDatabase()
            deck = DeckRepository(db, SettingsRepository(testSettingsStore()), ContentRepository(SourceAssets()))
            deck.installBundledDecks()
        }

        @AfterClass
        @JvmStatic
        fun tearDown() = db.close()
    }
}
