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

import app.ouilearn.core.deck.DeckParser
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Level
import app.ouilearn.core.srs.CardState
import app.ouilearn.data.DeckRepository.Companion.CUSTOM_DECK
import app.ouilearn.data.DeckRepository.Companion.CUSTOM_PREFIX
import app.ouilearn.data.db.AMONG_LEVELS
import app.ouilearn.data.db.CardEntity
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.Flag
import app.ouilearn.data.db.PART_ALL
import app.ouilearn.data.db.PART_PHRASES
import app.ouilearn.data.db.PART_WORDS
import kotlin.random.Random
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** New cards are read in steps, so that a session needn't sort them all: the steps mustn't change which come. */
class NewCardStepsTest {
    private val db = memoryDatabase()
    private val day = 86_400_000L
    private val today = 20_000 * day

    @After
    fun tearDown() = db.close()

    private fun entry(id: String, level: Level, type: EntryType = EntryType.Word, rank: Int? = null) =
        Entry(id = id, type = type, level = level, term = id, en = listOf(id), rank = rank)

    private suspend fun add(deck: String, vararg entries: Entry) {
        db.entries().upsert(entries.map { it.toEntity(deck, custom = deck == CUSTOM_DECK, now = 0) })
        db.cards().upsertAll(entries.flatMap { e -> Direction.entries.map { CardEntity(entryId = e.id, direction = it) } })
    }

    private suspend fun change(id: String, direction: Direction, to: (CardEntity) -> CardEntity) =
        db.cards().upsert(to(db.cards().forEntry(id).first { it.direction == direction }))

    private fun decks() = ContentRepository(SourceAssets()).bundledDecks().map { DeckParser.parse(SourceAssets().read("deck/${it.file}")) }

    /** The cards as they'd come from one read of every level, whatever [limit] and [directions]. */
    private suspend fun atOnce(scope: StudyScope, part: Int, directions: List<String>) = db.cards().fresh(
        directions = directions, levels = scope.levels, types = scope.types, regions = scope.regions, region = scope.region, decks = scope.decks,
        topics = scope.topics, topic = null, startLevel = scope.startLevel, among = AMONG_LEVELS, near = Level.entries.map { it.name },
        staggered = scope.staggered, dayStart = today, dayEnd = today + day, random = false, recommended = true, part = part, limit = 10_000, sentences = scope.sentences,
    )

    @Test
    fun theSameCardsComeHoweverFewAreAskedFor() = runBlocking {
        val r = Random(4)
        fun <T> List<T>.any() = this[r.nextInt(size)]
        val words = List(240) { entry("lx-$it", Level.entries.any(), rank = it) }
        val phrases = List(50) { entry("phrase-$it", Level.entries.any(), listOf(EntryType.Expression, EntryType.Construction).any()) }
        add("frequency", *words.toTypedArray())
        add("core", *phrases.toTypedArray())
        add(CUSTOM_DECK, *Array(8) { entry("$CUSTOM_PREFIX$it", Level.entries.any()) })
        for (e in words + phrases) for (direction in Direction.entries) when (r.nextInt(10)) {
            0, 1 -> change(e.id, direction) {
                it.copy(state = listOf(CardState.Learning, CardState.Review, CardState.Relearning).any(), introducedAt = today - r.nextInt(-1, 3) * day / 2, reps = 1)
            }
            2 -> change(e.id, direction) { it.copy(priority = 1 + r.nextInt(3)) }
            3 -> change(e.id, direction) { it.copy(flag = Flag.entries.any()) }
        }
        var met = 0
        repeat(120) {
            val scope = StudyScope(
                Settings(
                    startLevel = Level.entries.any(), levels = Level.entries.filter { r.nextInt(4) > 0 }.toSet().ifEmpty { setOf(Level.B1) },
                    directions = StudyDirections.entries.any(), staggerDirections = r.nextBoolean(), listeningCards = r.nextBoolean(),
                ),
            )
            val part = listOf(PART_ALL, PART_PHRASES, PART_WORDS).any()
            val other = scope.directions - Direction.Recognition.name
            val directions = if (r.nextBoolean() && other.isNotEmpty()) other else scope.directions
            val all = atOnce(scope, part, directions)
            if (all.isNotEmpty() && Direction.Recognition.name !in directions && scope.staggered) met++
            for (limit in listOf(1, 3, 15, 60, 1000)) {
                val some = db.cards().fresh(scope, today, today + day, limit, NewCardOrder.ByLevel, part = part, directions = directions)
                assertEquals("$limit of ${scope.levels} from ${scope.startLevel}, part $part, $directions", all.take(limit), some)
            }
        }
        assertTrue("words met in one direction only were among them", met > 0)
    }

    @Test
    fun aWordAskedForInOneDirectionDoesNotBringItsOtherForward() = runBlocking {
        add("frequency", entry("lx-a1", Level.A1, rank = 9), entry("lx-a2", Level.A2, rank = 8), entry("lx-c1", Level.C1, rank = 1))
        change("lx-c1", Direction.Production) { it.copy(priority = 1) }
        val scope = StudyScope(Settings(directions = StudyDirections.Both, staggerDirections = false))
        val first = db.cards().fresh(scope, today, today + day, limit = 4, order = NewCardOrder.ByLevel, part = PART_WORDS)
        assertEquals(listOf("lx-c1", "lx-a1", "lx-a1", "lx-a2"), first.map { it.entryId })
    }

    /** The queries tell the frequency deck by its ids, which the index has, where the deck's name means reading every row. */
    @Test
    fun onlyTheFrequencyDeckHasItsPrefix() {
        for (deck in decks()) for (entry in deck.entries) assertEquals("${entry.id} in ${deck.id}", deck.id == "frequency", entry.id.startsWith("lx-"))
    }
}
