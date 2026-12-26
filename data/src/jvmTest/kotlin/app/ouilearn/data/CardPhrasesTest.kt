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
import app.ouilearn.core.text.BrowseSearch
import app.ouilearn.data.CardPhrases.Kind
import app.ouilearn.data.db.EntryRow
import app.ouilearn.data.db.OuiDatabase
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotSame
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After

class CardPhrasesTest {
    private val db: OuiDatabase = memoryDatabase()
    private val deck = DeckRepository(db, SettingsRepository(testSettingsStore()), ContentRepository(SourceAssets()))

    @After
    fun tearDown() = db.close()

    private suspend fun rows(): List<EntryRow> = deck.observeBrowseRows().first()

    private suspend fun phrases(): CardPhrases = deck.search.phrases(rows())

    private suspend fun save(meaning: String, id: String = OWN) =
        deck.own.save(Entry(id = id, type = EntryType.Expression, level = Level.A1, term = "faire zigou", en = listOf(meaning, "to zag (off)")))

    private fun CardPhrases.kinds(text: String): List<Kind> = of(text).map { it.kind }

    @Test
    fun aCardIsFoundByEachPhraseItHas() = runBlocking {
        save("to do (someone) a zigou, to zig (out)")
        val phrases = phrases()
        assertEquals(listOf(Kind.Name), phrases.kinds("faire zigou"))
        assertEquals(listOf(Kind.FirstMeaning), phrases.kinds("to do someone a zigou"))
        assertEquals(listOf(Kind.ShortenedFirstMeaning), phrases.kinds("to do a zigou"))
        assertEquals(listOf(Kind.OtherMeaning), phrases.kinds("to zag off"))
        assertEquals(listOf(OWN), phrases.named("fairezigou").map { it.id })
    }

    /** The search reads the phrases of every card once, however often it is opened and whatever is answered between. */
    @Test
    fun thePhrasesAreKeptWhileTheCardsSayTheSame() = runBlocking {
        save("to zig (out)")
        val rows = rows()
        val before = deck.search.phrases(rows)
        assertSame(before, phrases())
        assertSame(before, deck.search.phrases(rows.map { it.copy(newCards = 0, learnedCards = 1, flagRank = 1, priority = 2) }))
    }

    @Test
    fun aCardMadeEditedOrDeletedIsReadAgain() = runBlocking {
        save("to zig (out)")
        val first = phrases()
        save("to zig (away)")
        val edited = phrases()
        assertEquals(emptyList(), edited.of("to zig out"))
        assertEquals(1, edited.of("to zig away").size)
        assertNotSame(first, edited)
        save("to zig (in)", OTHER)
        assertEquals(listOf(OTHER), phrases().of("to zig in").map { it.id })
        deck.own.delete(OTHER)
        assertEquals(emptyList(), phrases().of("to zig in"))
    }

    /** The rows can be there before the repository says that the cards changed, so their own texts decide. */
    @Test
    fun rowsReadBeforeTheChangeIsKnownAreReadAsTheyAre() = runBlocking {
        save("to zig (out)")
        val rows = rows()
        deck.search.phrases(rows)
        val newer = rows.map { it.copy(gloss = "to zig (away)", searchText = it.searchText.replace("out", "away")) }
        assertEquals(1, deck.search.phrases(newer).of("to zig away").size)
        assertEquals(1, deck.search.phrases(rows).of("to zig out").size)

        val print = CardPhrases.fingerprint(rows)
        assertNotEquals(print, CardPhrases.fingerprint(rows.map { it.copy(term = "faire zigoü") }))
        assertNotEquals(print, CardPhrases.fingerprint(rows.map { it.copy(id = OTHER) }))
        assertNotEquals(print, CardPhrases.fingerprint(rows + rows.first().copy(id = OTHER)))
        assertNotEquals(print, CardPhrases.fingerprint(emptyList()))
    }

    /** Every meaning with a bracket in the decks, read on its own, finds its card with the words in the bracket and without. */
    @Test
    fun everyMeaningOfTheDecksIsFound() = runBlocking {
        deck.installBundledDecks()
        val rows = rows().filter { it.type != EntryType.Sentence.name }
        val phrases = deck.search.phrases(rows)
        var read = 0
        fun find(row: EntryRow, text: String, kinds: Set<Kind>) {
            val typed = BrowseSearch.normalize(text.replace(Regex(" +"), " "), strictAccents = false)
            if (' ' !in typed) return
            read++
            assertTrue(phrases.of(typed).any { it.id == row.id && it.kind in kinds }, "${row.term}: $typed")
        }
        for (row in rows) {
            val fields = listOf(row.gloss) + row.searchText.split(" | ").drop(1)
            fields.forEachIndexed { i, field ->
                for (meaning in field.split(Regex("[,;](?![^(]*\\))")).filter { '(' in it }) {
                    find(row, meaning.filter { it !in "()" }, if (i == 0) setOf(Kind.FirstMeaning) else setOf(Kind.FirstMeaning, Kind.OtherMeaning))
                    find(row, meaning.replace(Regex("\\([^)]*\\)|\\[[^]]*]"), " "), if (i == 0) setOf(Kind.FirstMeaning, Kind.ShortenedFirstMeaning) else Kind.entries.toSet())
                }
            }
        }
        assertTrue(read > 10_000, "$read")
    }

    private companion object {
        const val OWN = DeckRepository.CUSTOM_PREFIX + "zigou"
        const val OTHER = DeckRepository.CUSTOM_PREFIX + "zigou-2"
    }
}
