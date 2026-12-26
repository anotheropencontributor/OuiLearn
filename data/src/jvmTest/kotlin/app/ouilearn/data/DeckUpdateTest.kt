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

import app.ouilearn.core.answer.AnswerChecker
import app.ouilearn.core.answer.Verdict
import app.ouilearn.core.deck.Alternative
import app.ouilearn.core.deck.Deck
import app.ouilearn.core.deck.DeckParser
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Example
import app.ouilearn.core.deck.Gender
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.srs.Rating
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.Flag
import app.ouilearn.data.db.OuiDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * An app update that rewrites what cards say: synonyms, opposites, links, and examples that come, go,
 * or change. What the learner did with those cards stays, and every page and answer goes by the new words.
 */
class DeckUpdateTest {
    private lateinit var db: OuiDatabase
    private lateinit var deck: DeckRepository
    private lateinit var study: StudyRepository
    private val settings = Settings(levels = Level.entries.toSet())
    private val source = SourceAssets()

    /** The decks the installed version of the app comes with. */
    private var bundled: Deck = deck(1, emptyList())

    @Before
    fun setUp() {
        db = memoryDatabase()
        study = StudyRepository(db)
        deck = DeckRepository(db, SettingsRepository(testSettingsStore()), ContentRepository { path ->
            when (path) {
                "deck/index.json" -> """{"decks": [{"id": "core", "file": "core.json", "version": ${bundled.version}}]}"""
                "deck/core.json" -> """{"id": "core", "version": ${bundled.version}, "name": "Core", "license": "CC BY-SA 4.0", "entries": """ +
                    bundled.entries.joinToString(",", "[", "]") { DeckParser.encodeEntry(it) } + "}"
                else -> source.read(path)
            }
        })
    }

    @After
    fun tearDown() = db.close()

    private fun deck(version: Int, entries: List<Entry>) =
        Deck(id = "core", version = version, name = "Core", license = "CC BY-SA 4.0", entries = entries)

    private fun noun(id: String, term: String, en: String, region: Region = Region.All) = Entry(
        id = id, type = EntryType.Word, level = Level.B1, term = term, en = listOf(en), pos = "nom", gender = Gender.Feminine, region = region,
    )

    private val car = noun("car", "voiture", "car").copy(
        synonyms = listOf(Alternative("auto"), Alternative("wagon")),
        antonyms = listOf(Alternative("vélo")),
        examples = listOf(Example("La voiture est là.", "The car is there."), Example("Ma voiture roule.", "My car runs.")),
    )
    private val quebecCar = noun("char", "char", "car", Region.Quebec).copy(variants = listOf(Alternative("voiture", card = "car")))
    private val before = listOf(car, quebecCar, noun("house", "maison", "house"), noun("street", "rue", "street"), noun("lane", "ruelle", "lane"))

    private suspend fun update(version: Int, entries: List<Entry>) {
        bundled = deck(version, entries)
        assertEquals(listOf("core"), deck.installBundledDecks())
    }

    @Test
    fun whatTheLearnerDidStaysWhenEverythingOnTheCardChanges() = runBlocking {
        update(1, before)
        for ((i, id) in before.map { it.id }.withIndex()) {
            val card = study.cards(id).single { it.direction == Direction.Recognition }
            val (next, _) = study.grade(card, Rating.Good, settings, 2_000, now = 1_000L + i)
            study.grade(next, if (i % 2 == 0) Rating.Again else Rating.Easy, settings, 2_000, now = 1_000_000L + i)
        }
        study.setFlag("car", Flag.Shaky, settings, now = 2_000_000)
        study.setFlag("street", Flag.Mastered, settings, now = 2_000_000)
        study.setFlag("lane", Flag.Ignored, settings, now = 2_000_000)
        study.prioritise("house")
        deck.saveNote("car", "« une voiture », pas « un »")
        val cards = db.cards().all().sortedBy { it.entryId + it.direction }
        val reviews = db.reviews().all()
        assertEquals(10, reviews.size)

        val after = listOf(
            // A synonym leaves, one gets its register and a card, an opposite leaves, and an example is corrected.
            car.copy(
                synonyms = listOf(Alternative("automobile")), antonyms = emptyList(),
                examples = listOf(Example("Sa voiture est là.", "Their car is there.")),
            ),
            quebecCar.copy(variants = emptyList(), examples = listOf(Example("Mon char est parti.", "My car is gone."))),
            before[2].copy(antonyms = listOf(Alternative("rue", card = "street")), examples = listOf(Example("La maison est grande.", "The house is big."))),
            before[3].copy(synonyms = listOf(Alternative("ruelle", card = "lane"))),
            // Listed by no one any more: the learner set it aside, so it stays with its card.
        )
        update(2, after)

        assertEquals(cards, db.cards().all().sortedBy { it.entryId + it.direction })
        assertEquals(reviews, db.reviews().all())
        assertEquals("« une voiture », pas « un »", deck.observeNote("car").first())
        for (entry in after) assertEquals(entry, deck.get(entry.id))
        assertEquals(before[4], deck.get("lane"))

        // The next start finds nothing to do, and going on from the kept schedule still works.
        assertEquals(emptyList<String>(), deck.installBundledDecks())
        val (graded, undo) = study.grade(study.cards("car").single { it.direction == Direction.Recognition }, Rating.Good, settings, 2_000, now = 3_000_000)
        assertEquals(3, graded.reps)
        assertTrue(study.undo(undo))
        assertEquals(cards, db.cards().all().sortedBy { it.entryId + it.direction })
    }

    /** Lists worked out from the old words, which pages opened before the update have asked for. */
    @Test
    fun pagesAndAnswersGoByTheNewWords() = runBlocking {
        update(1, before)
        suspend fun answer(typed: String, id: String): Verdict {
            val entry = deck.get(id)!!
            return AnswerChecker(formsOf = deck.answers.readingsOf(typed)).checkFrench(typed, entry, Region.France, deck.answers.sameMeaning(entry)).verdict
        }
        suspend fun found(word: String) = db.entries().observeRows().first().filter { word in it.searchText }.map { it.id }.toSet()
        suspend fun foundWithAccents(word: String) = before.map { it.id }.filterTo(HashSet()) { word in deck.search.accented().of(it, "").orEmpty() }

        assertEquals(listOf("char"), deck.taughtBeside("car").map { it.word.card })
        assertEquals(Verdict.Alternative, answer("wagon", "car"))
        assertEquals(Verdict.Wrong, answer("vélo", "car"))
        assertEquals(Verdict.SameEnglish, answer("char", "car"))
        assertEquals(setOf("car"), found("wagon"))
        assertEquals(setOf("car"), foundWithAccents("wagon"))

        update(
            2,
            listOf(
                car.copy(synonyms = listOf(Alternative("auto"), Alternative("bagnole")), antonyms = emptyList()),
                quebecCar.copy(en = listOf("tank"), variants = emptyList()),
                before[2].copy(antonyms = listOf(Alternative("wagon"))),
                before[3].copy(region = Region.France, variants = listOf(Alternative("ruelle", card = "lane"))),
                before[4],
            ),
        )
        assertEquals(emptyList<Alternative>(), deck.taughtBeside("car"))
        assertEquals(listOf("street"), deck.taughtBeside("lane").map { it.word.card })
        assertEquals(Verdict.Wrong, answer("wagon", "car"))
        assertEquals(Verdict.Alternative, answer("bagnole", "car"))
        assertEquals(Verdict.Wrong, answer("char", "car"))
        assertEquals("an opposite is no search result", emptySet<String>(), found("wagon"))
        assertEquals(setOf("car"), found("bagnole"))
        assertEquals(setOf("car"), foundWithAccents("bagnole"))
        assertFalse("wagon" in deck.search.accented().of("car", "").orEmpty())
    }
}
