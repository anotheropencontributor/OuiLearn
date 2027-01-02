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
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.data.db.Flag
import app.ouilearn.data.db.OuiDatabase
import kotlinx.coroutines.runBlocking
import org.junit.AfterClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test

/** The order of **Easier words**, of those mixed into a session, and of the list to pick from, on the decks the app comes with. */
class EasierWordsTest {
    private val study = StudyRepository(db)

    private fun learner(level: Level, region: Region = Region.France) = Settings(startLevel = level, region = region)

    private suspend fun first(settings: Settings, limit: Int): List<Entry> {
        val ids = study.untriaged(settings, limit)
        val entries = deck.getAll(ids)
        return ids.map(entries::getValue)
    }

    private fun Entry.isOf(topic: String) = id in topics.getValue(topic)

    @Test
    fun noTopicCrowdsTheFirstWords() = runBlocking {
        for (level in Level.entries.drop(1)) for (region in listOf(Region.France, Region.Quebec)) {
            val words = first(learner(level, region), limit = 60)
            for (topic in topics.keys) {
                val some = words.filter { it.isOf(topic) }.map { it.term }
                assertTrue("$level, $region: $topic has $some", some.size <= 9)
            }
            val countries = words.filter { it.isOf("countries") }.map { it.term }
            assertTrue("$level, $region: $countries", countries.size <= 2)
        }
    }

    @Test
    fun theFirstAdjectivesAreFewNationalities() = runBlocking {
        for (level in Level.entries.drop(1)) for (region in listOf(Region.France, Region.Quebec)) {
            val adjectives = first(learner(level, region), limit = 1500).filter { it.pos.orEmpty().startsWith("adj") }.take(30)
            val countries = adjectives.filter { it.isOf("countries") }.map { it.term }
            assertTrue("$level, $region: $countries", countries.size <= 5)
        }
    }

    /** The core deck's cards have no frequency, and among its adjectives of B1 most are nationalities. */
    @Test
    fun theListToPickFromOpensWithFewNationalities() = runBlocking {
        for (region in listOf(Region.France, Region.Quebec)) {
            val words = study.untriagedWords(learner(Level.C2, region))
            val entries = deck.getAll(words.map { it.id })
            for ((level, ofLevel) in words.groupBy { it.level }) {
                val adjectives = ofLevel.map { entries.getValue(it.id) }.filter { it.pos.orEmpty().startsWith("adj") }.take(30)
                val countries = adjectives.filter { it.isOf("countries") }.map { it.term }
                assertTrue("$level, $region: $countries", countries.size <= 2)
            }
        }
    }

    /** With the places in focus, their cards have no frequency and used to come before every other word. */
    @Test
    fun aTopicInFocusIsSharedOutToo() = runBlocking {
        val settings = learner(Level.B2).let { it.copy(topics = it.topics + "places") }
        val places = first(settings, limit = 300).filter { it.isOf("places") }.map { it.term }
        assertTrue("$places", places.size in 2..10)
    }

    /** The words sorted keep their places, or the next nationality would move back each time. */
    @Test
    fun theOrderStaysTheSameWhileWordsAreSorted() = runBlocking {
        val settings = learner(Level.B2)
        val all = study.untriaged(settings, limit = 400)
        try {
            for (day in all.chunked(100)) {
                assertEquals(day, study.untriaged(settings, limit = 100))
                study.setFlagAll(day, Flag.Mastered, settings)
            }
        } finally {
            study.undoSort(all, Sort.Familiar)
        }
        assertEquals(all, study.untriaged(settings, limit = 400))
    }

    /** The rarest words below B1 begin with « ci-dessus » and « ci-dessous », which a learner would mix up. */
    @Test
    fun aWordAndItsOppositeDoNotStartOnOneDay() = runBlocking {
        for (level in Level.entries.drop(1)) for (region in listOf(Region.France, Region.Quebec)) {
            val settings = learner(level, region).copy(newPerDay = 30, easierPerDay = 10, easierFollowsPace = false)
            val easier = study.buildSession(settings).easier
            assertEquals("$level, $region", 10, easier.size)
            val words = deck.getAll(easier.toList()).values
            val terms = words.map { it.term }
            for (word in words) assertEquals("$level, $region: ${word.term}", emptyList<String>(), word.antonyms.map { it.term }.filter { it in terms })
        }
    }

    companion object {
        private val db: OuiDatabase = memoryDatabase()
        private val deck = DeckRepository(db, SettingsRepository(testSettingsStore()), ContentRepository(SourceAssets()))
        private lateinit var topics: Map<String, Set<String>>

        @BeforeClass
        @JvmStatic
        fun install(): Unit = runBlocking {
            deck.installBundledDecks()
            topics = ContentRepository(SourceAssets()).bundledDecks()
                .flatMap { DeckParser.parse(SourceAssets().read("deck/${it.file}")).topics }
                .associate { it.id to it.entries.toSet() }
        }

        @AfterClass
        @JvmStatic
        fun close() = db.close()
    }
}
