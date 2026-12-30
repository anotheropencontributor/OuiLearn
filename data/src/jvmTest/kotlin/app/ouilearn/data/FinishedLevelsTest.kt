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
import app.ouilearn.core.srs.Rating
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.Flag
import app.ouilearn.data.db.LevelProgress
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** When a level's words are finished, who is told, and what an update that adds or moves words leaves of it. */
class FinishedLevelsTest {
    private val folder = tempDir()
    private val file = File(folder, "words.db")
    private val store = testSettingsStore()
    private val source = SourceAssets()

    /** Fifty words of each level. */
    private val words = Level.entries.flatMap { level -> words(level, 1..50) }

    private fun words(level: Level, numbers: IntRange) =
        numbers.map { Entry(id = "$level-$it".lowercase(), type = EntryType.Word, level = level, term = "mot$level$it", en = listOf("word $level $it")) }

    /** Opens the app with [entries] in its deck, as the version [version] of it brings them, and closes it again. */
    private fun app(version: Int = 1, entries: List<Entry> = words, use: suspend AppData.() -> Unit) = runBlocking {
        val app = AppData(
            fileDatabase(file), store,
            assets = { path ->
                when (path) {
                    "deck/index.json" -> """{"decks": [{"id": "core", "file": "core.json", "version": $version}]}"""
                    "deck/core.json" -> """{"id": "core", "version": $version, "name": "Core", "license": "CC BY-SA 4.0", "entries": """ +
                        entries.joinToString(",", "[", "]") { DeckParser.encodeEntry(it) } + "}"
                    else -> source.read(path)
                }
            },
            files = PathFiles, versionName = "test",
            store = { name -> FileKeyValueStore(File(folder, "$name.json").path) },
            log = { _, error -> throw error },
        )
        try {
            app.start().join()
            app.use()
        } finally {
            app.quit()
            app.database.close()
        }
    }

    private suspend fun AppData.at(level: Level) = settings.update { it.copy(onboarded = true, startLevel = level) }

    private suspend fun AppData.learn(level: Level, numbers: IntRange) = numbers.forEach {
        study.grade(study.cards("$level-$it".lowercase()).single { card -> card.direction == Direction.Recognition }, Rating.Easy, settings.current(), 1_000)
    }

    private suspend fun AppData.mark(level: Level, numbers: IntRange, flag: Flag = Flag.Mastered) =
        study.setFlagAll(numbers.map { "$level-$it".lowercase() }, flag, settings.current())

    private suspend fun AppData.progress(level: Level): LevelProgress =
        database.cards().observeLevelProgress(StudyScope(settings.current())).first().single { it.level == level.name }

    private suspend fun AppData.isFinished(level: Level) = progress(level).isFinished(settings.current().finishedLevels)

    @Test
    fun aLevelIsToldOnceTheLearnerKnowsNearlyAllOfIt() {
        app {
            at(Level.A2)
            learn(Level.A2, 1..48)
            assertEquals(emptyList<Level>(), finishedLevels.toTell())
            learn(Level.A2, 49..49)
            assertEquals(listOf(Level.A2), finishedLevels.toTell())
            with(finishedLevels.page(listOf(Level.A2))) {
                assertEquals(49 to 50, known to total)
                assertEquals(Level.A2 to Level.B1, at to next)
                assertEquals(mapOf(Level.A1 to 0f, Level.A2 to 1f, Level.B1 to 0f), shares.filterKeys { it <= Level.B1 })
            }
        }
        app {
            assertEquals("the app closed before it could say so", listOf(Level.A2), finishedLevels.toTell())
            finishedLevels.told(listOf(Level.A2))
            assertEquals(emptyList<Level>(), finishedLevels.toTell())
        }
        app {
            learn(Level.A2, 50..50)
            assertEquals(emptyList<Level>(), finishedLevels.toTell())
        }
    }

    @Test
    fun anEasierLevelMarkedAsKnownIsNotedQuietly() = app {
        at(Level.B1)
        mark(Level.A1, 1..50)
        learn(Level.A2, 1..30)
        mark(Level.A2, 31..50)
        assertEquals(listOf(Level.A2), finishedLevels.toTell())
        assertEquals(setOf(Level.A1), settings.current().finishedLevels)
        assertNull("the learner is past it already", finishedLevels.page(listOf(Level.A2)).next)
        // Their own level counts however it was finished.
        mark(Level.B1, 1..50)
        assertEquals(listOf(Level.A2, Level.B1), finishedLevels.toTell())
        with(finishedLevels.page(listOf(Level.A2, Level.B1))) { assertEquals(Triple(100, 100, Level.B2), Triple(known, total, next)) }
    }

    /** A word that never comes up doesn't stand between the learner and the end of the level. */
    @Test
    fun ignoredWordsLeaveTheLevel() = app {
        at(Level.A2)
        learn(Level.A2, 1..40)
        mark(Level.A2, 31..49, Flag.Ignored)
        with(progress(Level.A2)) { assertEquals(Triple(30, 31, 19), Triple(known, total, ignored)) }
        assertEquals(emptyList<Level>(), finishedLevels.toTell())
        mark(Level.A2, 50..50, Flag.Ignored)
        assertEquals(listOf(Level.A2), finishedLevels.toTell())
        with(finishedLevels.page(listOf(Level.A2))) { assertEquals(30 to 30, known to total) }
        // Brought back, they are there to learn again.
        mark(Level.A2, 41..50, Flag.None)
        assertEquals(emptyList<Level>(), finishedLevels.toTell())
        assertEquals(40, progress(Level.A2).total)
    }

    @Test
    fun anEasierLevelMostlyIgnoredIsNotedQuietly() = app {
        at(Level.A2)
        learn(Level.A1, 1..3)
        mark(Level.A1, 4..50, Flag.Ignored)
        assertEquals(emptyList<Level>(), finishedLevels.toTell())
        assertEquals(setOf(Level.A1), settings.current().finishedLevels)
    }

    @Test
    fun aLevelIgnoredToTheEndIsNotOffered() = app {
        at(Level.A2)
        learn(Level.A2, 1..50)
        mark(Level.B1, 1..50, Flag.Ignored)
        assertEquals(Level.B2, study.levelAfter(settings.current()))
    }

    /** Expressions turned off never come up, so they don't count unless started. Words count even while they are turned off. */
    @Test
    fun cardTypesTurnedOffLeaveTheLevel() {
        val mixed = words.map { if (it.level == Level.A2 && it.id.substringAfter('-').toInt() > 40) it.copy(type = EntryType.Expression) else it }
        app(entries = mixed) {
            at(Level.A2)
            learn(Level.A2, 1..41)
            assertEquals(50, progress(Level.A2).total)
            assertEquals(emptyList<Level>(), finishedLevels.toTell())
            settings.update { it.copy(types = it.types - EntryType.Expression - EntryType.Idiom) }
            assertEquals(41, progress(Level.A2).total)
            assertEquals(listOf(Level.A2), finishedLevels.toTell())
        }
        app(entries = mixed) {
            settings.update { it.copy(types = setOf(EntryType.Expression, EntryType.Idiom)) }
            assertEquals(50, progress(Level.A2).total)
        }
        app(entries = mixed) {
            settings.update { it.copy(types = EntryType.studied, decks = setOf("frequency")) }
            assertEquals("only what was started of a set turned off", 41, progress(Level.A2).total)
        }
    }

    /** The device has no room to save it, or a restore took it away: once told is enough for as long as the level is finished. */
    @Test
    fun whatWasToldIsForgottenWithTheProgress() = app {
        at(Level.A2)
        mark(Level.A2, 1..50)
        finishedLevels.told(finishedLevels.toTell())
        settings.update { it.copy(finishedLevels = emptySet()) }
        assertEquals(emptyList<Level>(), finishedLevels.toTell())
        mark(Level.A2, 1..50, Flag.None)
        assertEquals(emptyList<Level>(), finishedLevels.toTell())
        mark(Level.A2, 1..50)
        assertEquals(listOf(Level.A2), finishedLevels.toTell())
    }

    @Test
    fun movingUpNeverLowersTheLevel() = app {
        at(Level.B2)
        study.moveUp(settings, Level.B1)
        assertEquals(Level.B2, settings.current().startLevel)
    }

    @Test
    fun theLastLevelHasNoNext() = app {
        at(Level.C2)
        learn(Level.C2, 1..50)
        assertEquals(listOf(Level.C2), finishedLevels.toTell())
        assertNull(finishedLevels.page(listOf(Level.C2)).next)
    }

    /** Words marked by mistake: the level isn't finished any more, and is told again once it is. */
    @Test
    fun marksTakenBackTakeTheLevelBack() = app {
        at(Level.A2)
        mark(Level.A2, 1..50)
        finishedLevels.told(finishedLevels.toTell())
        assertTrue(isFinished(Level.A2))
        mark(Level.A2, 1..50, Flag.None)
        assertFalse(isFinished(Level.A2))
        assertEquals(emptyList<Level>(), finishedLevels.toTell())
        assertEquals(emptySet<Level>(), settings.current().finishedLevels)
        mark(Level.A2, 1..50)
        assertEquals(listOf(Level.A2), finishedLevels.toTell())
    }

    /** The update adds ten words to the level, moves ten the learner knows out of it, and ten they don't into it. */
    private val updated = words.map {
        when (it.id) {
            in (1..10).map { n -> "a2-$n" } -> it.copy(level = Level.B1)
            in (1..10).map { n -> "b2-$n" } -> it.copy(level = Level.A2)
            else -> it
        }
    } + words(Level.A2, 51..60)

    @Test
    fun anUpdateLeavesAFinishedLevelFinished() {
        app {
            at(Level.A2)
            learn(Level.A2, 1..50)
            finishedLevels.told(finishedLevels.toTell())
        }
        app(2, updated) {
            with(progress(Level.A2)) { assertEquals("the new words are there to learn", 40 to 60, known to total) }
            assertTrue(isFinished(Level.A2))
            assertEquals(emptyList<Level>(), finishedLevels.toTell())
            assertEquals(setOf(Level.A2), settings.current().finishedLevels)
            assertEquals(1f, finishedLevels.page(listOf(Level.A2)).shares[Level.A2])
        }
    }

    @Test
    fun aLevelNotFinishedBeforeAnUpdateGoesByTheNewWords() {
        app {
            at(Level.A2)
            learn(Level.A2, 1..47)
        }
        app(2, updated) {
            learn(Level.A2, 48..50)
            assertEquals(emptyList<Level>(), finishedLevels.toTell())
            assertFalse(isFinished(Level.A2))
        }
    }

    @Test
    fun backupsKeepIt() {
        val backup = File(folder, "backup.json").path
        app {
            at(Level.A2)
            learn(Level.A2, 1..50)
            finishedLevels.told(finishedLevels.toTell())
            backups.export(backup, null)
        }
        app(2, updated) {
            settings.reset()
            assertEquals(emptySet<Level>(), settings.current().finishedLevels)
            restore(backup, null, withoutCopy = true)
            assertEquals(setOf(Level.A2), settings.current().finishedLevels)
            assertEquals(emptyList<Level>(), finishedLevels.toTell())
            assertTrue(isFinished(Level.A2))
        }
    }

    /** With only some levels chosen in Settings, no new word of the next one would have come. */
    @Test
    fun movingUpStudiesTheNewLevelToo() = app {
        at(Level.A2)
        settings.update { it.copy(levels = setOf(Level.A1, Level.A2), newPerDay = 100) }
        learn(Level.A2, 1..50)
        study.moveUp(settings, checkNotNull(finishedLevels.page(listOf(Level.A2)).next))
        with(settings.current()) {
            assertEquals(Level.B1, startLevel)
            assertEquals(setOf(Level.A1, Level.A2, Level.B1), levels)
        }
        assertTrue(study.buildQueue(settings.current()).any { it.entryId.startsWith("b1-") })
    }

    @Test
    fun stayingIsTheAnswerToTheEarlyOfferToo() = app {
        at(Level.A2)
        learn(Level.A2, 1..50)
        assertEquals("level-B1", study.offer(settings.current())?.key)
        study.stay(settings, Level.B1)
        assertNull(study.offer(settings.current()))
        assertEquals("Progress still offers it", Level.B1, study.levelAfter(settings.current()))
    }
}
