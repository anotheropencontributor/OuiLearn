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

import app.ouilearn.core.deck.Deck
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Level
import app.ouilearn.data.db.OuiDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** What the deck keeps between screens, and when it works it out again. */
class DeckRepositoryTest {
    private lateinit var db: OuiDatabase
    private lateinit var deck: DeckRepository
    private val settings = Settings(levels = Level.entries.toSet())

    @Before
    fun setUp() = runBlocking {
        db = memoryDatabase()
        deck = DeckRepository(db, SettingsRepository(testSettingsStore()), ContentRepository(SourceAssets()))
        val entries = listOf(
            Entry(id = "parler", type = EntryType.Word, level = Level.A1, term = "parler", en = listOf("to speak"), pos = "verbe"),
            Entry(id = "finir", type = EntryType.Word, level = Level.A2, term = "finir", en = listOf("to finish"), pos = "verbe"),
            Entry(id = "maison", type = EntryType.Word, level = Level.A1, term = "maison", en = listOf("house"), pos = "nom"),
        )
        DeckInstaller(db).install(Deck(id = "core", version = 1, name = "Core", license = "CC BY-SA 4.0", entries = entries))
    }

    @After
    fun tearDown() = db.close()

    /** The app adds the sentences of passed lessons only when this says the sentences deck came in. */
    @Test
    fun bundledDecksSayWhichOnesWereInstalled() = runBlocking {
        val fresh = memoryDatabase()
        try {
            val repo = DeckRepository(fresh, SettingsRepository(testSettingsStore()), ContentRepository(SourceAssets()))
            val first = repo.installBundledDecks()
            assertTrue(first.toString(), DeckRepository.SENTENCES_DECK in first && "frequency" in first)
            assertEquals(emptyList<String>(), repo.installBundledDecks())
        } finally {
            fresh.close()
        }
    }

    @Test
    fun conjugationVerbsAreKeptUntilTheDecksChange() = runBlocking {
        val first = deck.conjugationVerbs(settings)
        assertEquals(setOf("parler", "finir"), first.map { it.infinitive }.toSet())
        // The verbs are decoded once; each call only picks the levels.
        assertSame(first.first(), deck.conjugationVerbs(settings).first())

        val a1 = deck.conjugationVerbs(settings.copy(levels = setOf(Level.A1)))
        assertEquals(listOf("parler"), a1.map { it.infinitive })
        assertSame(first.first { it.infinitive == "parler" }, a1.single())
        val every = deck.conjugationVerbs(settings.copy(levels = setOf(Level.C1)), allLevels = true)
        assertEquals(setOf("parler", "finir"), every.map { it.infinitive }.toSet())

        deck.invalidateCaches()
        val again = deck.conjugationVerbs(settings)
        assertNotSame(first.first(), again.first())
        assertEquals(first, again)
    }

    @Test
    fun wordFinderIsBuiltOnceForScreensOpenedTogether() = runBlocking {
        val markers = (1..4).map { async(Dispatchers.Default) { deck.wordMarker() } }.awaitAll()
        markers.forEach { assertSame(markers.first(), it) }
        assertTrue(markers.first().lookup("parler").entries.any { it.id == "parler" })
    }

    @Test
    fun aNewCardIsFoundByTheNextWordFinder() = runBlocking {
        val before = deck.wordMarker()
        val id = deck.saveCustom(Entry(id = "", type = EntryType.Word, level = Level.B1, term = "zorglub", en = listOf("gizmo")))
        val after = deck.wordMarker()
        assertNotSame(before, after)
        assertTrue(after.lookup("zorglub").entries.any { it.id == id })
        assertTrue(after.lookup("parler").entries.any { it.id == "parler" })
    }
}
