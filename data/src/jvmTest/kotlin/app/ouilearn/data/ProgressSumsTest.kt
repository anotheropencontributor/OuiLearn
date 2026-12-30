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

import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.srs.CardState
import app.ouilearn.data.db.CardEntity
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.EntryEntity
import app.ouilearn.data.db.Flag
import app.ouilearn.data.db.LevelProgress
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.db.WordCounts
import kotlin.random.Random
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/**
 * The totals behind Progress and Browse, which the database adds up from as few cards as it can, against
 * the same rules gone through word by word, over cards in every mixture of states and marks.
 */
class ProgressSumsTest {
    private lateinit var db: OuiDatabase

    @Before
    fun setUp() {
        db = memoryDatabase()
    }

    @After
    fun tearDown() = db.close()

    private fun entry(n: Int, random: Random) = EntryEntity(
        id = "w$n",
        deck = listOf("core", "frequency", "topics").random(random),
        type = listOf("Sentence", "Word", "Word", "Word", "Expression", "Construction").random(random),
        level = listOf("A1", "A2", "B1").random(random),
        term = if (random.nextInt(8) == 0) "-mot$n" else "mot$n",
        gloss = "word $n",
        gender = null,
        region = listOf("All", "All", "France", "Quebec").random(random),
        rank = null,
        searchText = "",
        json = if (random.nextInt(8) == 0) """{"unlisted":true}""" else "{}",
        custom = random.nextInt(5) == 0,
        updatedAt = 0,
    )

    /** Most words are new throughout, as in the app, and some have no card at all. */
    private fun cards(n: Int, random: Random): List<CardEntity> {
        val touched = random.nextInt(3) == 0
        return Direction.entries.filter { random.nextInt(4) > 0 }.map { direction ->
            val card = CardEntity("w$n", direction)
            if (!touched || random.nextInt(3) == 0) card
            else card.copy(
                state = CardState.entries.random(random),
                reps = random.nextInt(3),
                flag = Flag.entries.random(random),
                priority = random.nextInt(-1, 3),
                stability = listOf(0.0, 5.0, 20.999, 21.0, 300.0).random(random),
            )
        }
    }

    @Test
    fun theTotalsAreThoseOfTheWordsOneByOne() = runBlocking {
        for (round in 1..25) {
            val random = Random(round)
            val entries = (1..200).map { entry(it, random) }.associateBy { it.id }
            db.cards().deleteAll()
            db.entries().upsert(entries.values.toList())
            db.cards().upsertAll((1..200).flatMap { cards(it, random) })
            val rows = db.entries().observeRows().first()
            assertEquals(200, rows.size)

            val everything = EntryType.studied.map { it.name }
            val sets = listOf("core", "frequency", "custom", "topics")
            for ((regions, types, decks) in listOf(
                Triple(listOf("All", "France"), everything, sets),
                Triple(listOf("All", "France", "Quebec"), everything, sets),
                Triple(listOf("All", "France"), everything - "Expression", sets),
                Triple(listOf("All", "France"), listOf("Expression"), sets - "frequency"),
                Triple(listOf("All", "France"), everything, sets - "core"),
            )) {
                val shown = rows.filter {
                    val entry = entries.getValue(it.id)
                    val met = it.newCards < it.totalCards || it.flagRank == Flag.Mastered.ordinal || it.priority > 0
                    entry.type != "Sentence" && !(entry.custom && entry.term.startsWith("-")) &&
                        (entry.region in regions && entry.deck != "topics" && !it.unlisted && (entry.type == "Word" || entry.type in types) && (entry.deck != "core" || "core" in decks) || met)
                }
                val expected = shown.groupBy { it.level }.toList().sortedBy { it.first }.map { (level, words) ->
                    LevelProgress(
                        level,
                        total = words.count { it.flagRank != Flag.Ignored.ordinal },
                        learned = words.count { it.flagRank == 0 && it.learnedCards > 0 },
                        marked = words.count { it.flagRank == Flag.Mastered.ordinal },
                        learning = words.count { it.flagRank == 0 && it.learnedCards == 0 && it.newCards < it.totalCards },
                        unsure = words.count { it.flagRank == Flag.Shaky.ordinal },
                        ignored = words.count { it.flagRank == Flag.Ignored.ordinal },
                        smallWords = 0,
                    )
                }
                assertEquals("levels, round $round, $types, $decks", expected, db.cards().observeLevelProgress(regions, types, decks).first())
            }

            // Browse's groups go by the cards, so a word of the learner's own without any isn't in one.
            val withCards = rows.filter { it.totalCards > 0 }
            val words = withCards.filter { val e = entries.getValue(it.id); e.type != "Sentence" && !(e.custom && e.term.startsWith("-")) }
            assertEquals(
                "words, round $round",
                WordCounts(
                    learning = words.count { it.flagRank == 0 && it.learnedCards == 0 && it.newCards < it.totalCards },
                    known = words.count { it.known },
                    unsure = words.count { it.flagRank == Flag.Shaky.ordinal },
                    own = withCards.count { it.custom },
                ),
                db.cards().observeWordCounts().first(),
            )

            val kinds = db.cards().all().groupingBy {
                when {
                    it.flag == Flag.Ignored -> Maturity.Ignored
                    it.flag == Flag.Mastered -> Maturity.Mastered
                    it.flag == Flag.Shaky -> Maturity.Shaky
                    it.state == CardState.New -> Maturity.New
                    it.state != CardState.Review -> Maturity.Learning
                    it.stability >= 21 -> Maturity.Mature
                    else -> Maturity.Young
                }
            }.eachCount()
            assertEquals("cards, round $round", kinds, StatsRepository(db, SettingsRepository(testSettingsStore())).overview().first().counts)
        }
    }
}
