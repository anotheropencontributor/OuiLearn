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

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import app.ouilearn.core.backup.BackupActivity
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Level
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineItem
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.srs.CardState
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.db.ReviewEntity
import java.io.File
import java.util.TimeZone
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** A backup restored on a device that has a routine and a goal of its own, which say nothing about the backup's days. */
class RestoreInUseTest {
    private val folder = tempDir()
    private val apps = ArrayList<AppData>()

    /** 7 December 2026, a Monday. */
    private val monday = 20_794L

    @After
    fun tearDown() {
        apps.forEach { app ->
            runBlocking { app.quit() }
            app.database.close()
        }
        appClock = Clock.System
    }

    private fun noon(day: Long): Long = (day * 24 + 12) * 3_600_000L - TimeZone.getDefault().getOffset(day * 86_400_000L)

    private fun setClock(day: Long) {
        appClock = object : Clock {
            override fun now(): Instant = Instant.fromEpochMilliseconds(noon(day))
        }
    }

    private fun start(database: OuiDatabase, store: DataStore<Preferences>) = AppData(
        database = database,
        settingsStore = store,
        assets = SourceAssets(),
        files = PathFiles,
        versionName = "test",
        store = { name -> FileKeyValueStore(File(folder, "$name.json").path) },
        log = { _, _ -> },
    ).also { it.deckReady.value = true }

    private suspend fun device(goal: Int, days: Set<Int>, store: DataStore<Preferences> = testSettingsStore()): AppData = start(memoryDatabase(), store).also { app ->
        apps += app
        app.settings.update { it.copy(onboarded = true, dailyGoal = goal, routine = Routine(days = days, items = listOf(RoutineItem(RoutineKind.Reviews)))) }
    }

    /** The app looked at on [day], once it goes by [goal]. */
    private suspend fun AppData.open(day: Long, goal: Int): RoutineToday {
        setClock(day)
        return withTimeout(30_000) {
            var seen: RoutineToday? = null
            while (seen == null || seen.today != day || seen.goal != goal) {
                lookAtClock()
                delay(5)
                seen = routine.today.value
            }
            Watched.quiet()
            progress.flush()
            routine.today.value!!
        }
    }

    private suspend fun AppData.export(name: String): String = File(folder, name).path.also { backups.export(it, null) }

    /** Someone who studies from Monday to Friday and did so until the backup on Friday. */
    private suspend fun fridaysBackup(): String {
        setClock(monday + 4)
        val app = device(goal = 20, days = (1..5).toSet())
        app.progress.replacing {
            app.activityProgress.replace(BackupActivity(routineDays = (monday..monday + 4).toList(), restDays = emptyList(), restDaysThrough = monday + 3))
        }
        return app.export("friday.ouilearn")
    }

    @Test
    fun theDaysSinceTheBackupGoByItsOwnRoutine() = runBlocking {
        val backup = fridaysBackup()
        setClock(monday + 7)
        val app = device(goal = 5, days = Routine.ALL_DAYS)
        app.open(monday + 7, goal = 5)
        app.restore(backup, null)
        val now = app.open(monday + 7, goal = 20)
        assertEquals(setOf(monday + 5, monday + 6), now.restDays.days)
        assertEquals(5, now.streak)
    }

    /** A file that is no backup changes nothing, and the days go on by the routine that is here. */
    @Test
    fun theRoutineGoesOnAfterARestoreThatFailed() = runBlocking {
        setClock(monday + 4)
        val app = device(goal = 5, days = (1..5).toSet())
        app.open(monday + 4, goal = 5)
        val other = File(folder, "other.ouilearn").apply { writeText("not a backup") }
        assertTrue(runCatching { app.restore(other.path, null) }.isFailure)
        val now = app.open(monday + 7, goal = 5)
        assertEquals(setOf(monday + 5, monday + 6), now.restDays.days.filterTo(HashSet()) { it > monday + 4 })
        assertEquals(monday + 6, now.restDays.checked)
    }

    /** The app was closed when the cards were in and the settings weren't, and couldn't take them on the next start. */
    @Test
    fun daysWaitForTheSettingsOfARestoreThatWasCutShort() = runBlocking {
        val backup = fridaysBackup()
        setClock(monday + 7)
        val store = testSettingsStore()
        val app = device(goal = 5, days = Routine.ALL_DAYS, store)
        app.open(monday + 7, goal = 5)
        assertTrue(runCatching { app.backups.import(backup, null, replaced = { error("closed") }) }.isFailure)
        assertEquals(monday + 3, app.open(monday + 8, goal = 5).restDays.checked)
        app.quit()
        val next = start(app.database, store)
        apps[apps.lastIndex] = next
        val now = next.open(monday + 8, goal = 20)
        assertEquals(setOf(monday + 5, monday + 6), now.restDays.days)
    }

    /** A backup from before the days with the goal met were kept: they are worked out from its reviews, by its goal of twenty. */
    @Test
    fun theReviewsOfTheBackupGoByItsOwnGoal() = runBlocking {
        setClock(monday + 2)
        val from = device(goal = 20, days = Routine.ALL_DAYS)
        val id = from.deck.own.save(Entry(id = "", type = EntryType.Word, level = Level.A1, term = "mot", en = listOf("word")))
        for ((day, reviews) in mapOf(monday to 25, monday + 1 to 12, monday + 2 to 12)) repeat(reviews) {
            from.database.reviews().insert(
                ReviewEntity(
                    entryId = id, direction = Direction.Recognition, reviewedAt = noon(day) - 60_000L * it, rating = 3,
                    stateBefore = CardState.Review, intervalMinutes = 1_440, durationMs = 1_000,
                ),
            )
        }
        from.progress.replacing { from.activityProgress.replace(BackupActivity()) }
        val backup = from.export("reviews.ouilearn")
        for (goal in listOf(5, 50)) {
            val app = device(goal, days = Routine.ALL_DAYS)
            app.open(monday + 2, goal)
            app.restore(backup, null)
            assertEquals(12, app.open(monday + 2, goal = 20).reviewed)
            assertEquals("with a goal of $goal before", listOf(monday), app.activityProgress.export().goalDays)
        }
    }
}
