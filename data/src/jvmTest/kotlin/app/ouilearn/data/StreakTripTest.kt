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

import app.ouilearn.core.backup.BackupActivity
import app.ouilearn.core.srs.CardState
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.db.ReviewEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Which day of the streak a trip leaves met. The hour a new day starts at stands in for the time zone:
 * a later one moves reviews to the day before, as a trip west does, and an earlier one moves them on.
 */
class StreakTripTest {
    private lateinit var db: OuiDatabase
    private lateinit var settings: SettingsRepository
    private lateinit var progress: Progress
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val date = LocalDate(2026, 3, 11)
    private val today = date.toEpochDays()
    private val met get() = today in progress.activity.export().goalDays.orEmpty()

    @Before
    fun setUp() = runBlocking {
        db = memoryDatabase()
        settings = SettingsRepository(testSettingsStore())
        settings.update { it.copy(onboarded = true, dayStartHour = 4, dailyGoal = 2) }
        progress = testProgress(db) { today }
    }

    // Progress is written in the background; closing the database under a write crashes SQLite.
    @After
    fun tearDown() = runBlocking {
        scope.coroutineContext.job.cancelAndJoin()
        progress.flush()
        db.close()
    }

    private fun at(hour: Int): Long = LocalDateTime(date.year, date.month, date.day, hour, 0).toInstant(TimeZone.currentSystemDefault()).toEpochMilliseconds()

    private suspend fun reviews(hour: Int, count: Int = 2): List<Long> = List(count) {
        db.reviews().insert(
            ReviewEntity(
                entryId = "w$hour-$it", direction = Direction.Recognition, reviewedAt = at(hour) + it, rating = 3,
                stateBefore = CardState.Review, intervalMinutes = 1_440, durationMs = 1_000,
            ),
        )
    }

    /** The app, opened at [hour] o'clock, once it has looked at the day. */
    private suspend fun open(hour: Int): RoutineTracker =
        RoutineTracker(db, settings, progress.activity, progress.lessons, scope, clock = { at(hour) }).also { it.sees { true } }

    /** Waits until the app has seen a day of which [seen] holds. It acts on it a moment later. */
    private suspend fun RoutineTracker.sees(seen: (RoutineToday) -> Boolean) {
        withTimeout(5_000) { today.first { it != null && seen(it) } }
        delay(200)
    }

    private suspend fun dayStartsAt(hour: Int) = settings.update { it.copy(dayStartHour = hour) }

    /** Reviews from 6 AM in Paris were at midnight in Montréal, the evening before. */
    @Test
    fun aTripWestLeavesTheDayMet() = runBlocking {
        val app = open(hour = 14)
        reviews(hour = 6)
        app.sees { it.reviewed == 2 }
        assertTrue(met)
        dayStartsAt(8)
        app.sees { it.reviewed == 0 }
        assertTrue(met)
    }

    @Test
    fun anUndoneReviewAfterATripAndARestartLeavesTheDayMet() = runBlocking {
        progress.activity.recordGoalMet(today)
        val app = open(hour = 14)
        val last = reviews(hour = 13).last()
        app.sees { it.reviewed == 2 }
        db.reviews().delete(last)
        app.sees { it.reviewed == 1 }
        assertTrue(met)
    }

    /** Last night's reviews are today's in a time zone further east. Back again, today isn't met by them. */
    @Test
    fun aDayMetOnlyByATripEastGoesWithTheTripBack() = runBlocking {
        reviews(hour = 1)
        val app = open(hour = 14)
        assertFalse(met)
        dayStartsAt(0)
        app.sees { it.reviewed == 2 }
        assertTrue(met)
        dayStartsAt(4)
        app.sees { it.reviewed == 0 }
        assertFalse(met)
    }

    /** The same in the night: the day would be met before it came. */
    @Test
    fun aDayMetOnlyByATripEastGoesWhenItIsYesterdayAgain() = runBlocking {
        reviews(hour = 1)
        val app = open(hour = 3)
        assertFalse(met)
        dayStartsAt(0)
        app.sees { it.today == today }
        assertTrue(met)
        dayStartsAt(4)
        app.sees { it.today < today }
        assertFalse(met)
    }

    @Test
    fun aDayStudiedAfterATripEastStaysMetAfterTheTripBack() = runBlocking {
        reviews(hour = 1)
        val app = open(hour = 14)
        dayStartsAt(0)
        app.sees { it.reviewed == 2 }
        reviews(hour = 6)
        app.sees { it.reviewed == 4 }
        dayStartsAt(8)
        app.sees { it.reviewed == 0 }
        assertTrue(met)
    }

    /** The app was closed before it could save that the day was met, so it finds that out when it is opened again. */
    @Test
    fun aDayFoundMetOnOpeningStaysMetAfterATripWest() = runBlocking {
        reviews(hour = 6)
        val app = open(hour = 14)
        app.sees { it.reviewed == 2 }
        assertTrue(met)
        dayStartsAt(8)
        app.sees { it.reviewed == 0 }
        assertTrue(met)
    }

    /** One review was today's before the trip and one came after it, so the goal of two was reached today. */
    @Test
    fun reviewsFromBeforeAndAfterATripEastKeepTheDayMet() = runBlocking {
        reviews(hour = 1)
        reviews(hour = 5, count = 1)
        val app = open(hour = 14)
        app.sees { it.reviewed == 1 }
        dayStartsAt(0)
        app.sees { it.reviewed == 3 }
        reviews(hour = 13, count = 1)
        app.sees { it.reviewed == 4 }
        dayStartsAt(8)
        app.sees { it.reviewed == 1 }
        assertTrue(met)
    }

    @Test
    fun aDayStudiedAtTheSecondStopOfATripStaysMet() = runBlocking {
        reviews(hour = 3)
        val app = open(hour = 14)
        dayStartsAt(0)
        app.sees { it.reviewed == 2 }
        dayStartsAt(2)
        app.sees { it.start == at(2) }
        reviews(hour = 6)
        app.sees { it.reviewed == 4 }
        dayStartsAt(8)
        app.sees { it.reviewed == 0 }
        assertTrue(met)
    }

    /** A backup from a device with a lower goal has fewer reviews today, and they can come in after its days. */
    @Test
    fun aRestoredDayStaysMetWithFewerReviews() = runBlocking {
        val app = open(hour = 14)
        val last = reviews(hour = 13).last()
        app.sees { it.reviewed == 2 }
        assertTrue(met)
        app.beforeRestore()
        progress.replacing { progress.activity.replace(BackupActivity(goalDays = listOf(today), goalDaysThrough = today - 1)) }
        db.reviews().delete(last)
        app.sees { it.reviewed == 1 }
        assertTrue(met)
    }
}
