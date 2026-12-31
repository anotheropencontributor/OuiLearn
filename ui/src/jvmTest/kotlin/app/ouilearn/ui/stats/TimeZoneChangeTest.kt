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

package app.ouilearn.ui.stats

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.srs.CardState
import app.ouilearn.data.Progress
import app.ouilearn.data.RoutineTracker
import app.ouilearn.data.SettingsRepository
import app.ouilearn.data.StatsRepository
import app.ouilearn.data.StudyDay
import app.ouilearn.data.TodayProgress
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.db.ReviewEntity
import java.io.File
import java.nio.file.Files
import java.time.LocalTime
import java.time.ZoneOffset
import java.util.TimeZone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Today follows the device into another time zone without waiting for the old one's day to end. */
@OptIn(ExperimentalCoroutinesApi::class)
class TimeZoneChangeTest {
    private val savedZone: TimeZone = TimeZone.getDefault()
    private val db = OuiDatabase.configure(Room.inMemoryDatabaseBuilder<OuiDatabase>())
        .setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(Dispatchers.IO)
        .build()

    @After
    fun tearDown() {
        TimeZone.setDefault(savedZone)
        db.close()
    }

    /** Lets the database's background reads finish and their results arrive, until [condition] holds. */
    private fun TestScope.until(condition: () -> Boolean) {
        repeat(1_500) {
            runCurrent()
            if (condition()) return
            Thread.sleep(20)
        }
        runCurrent()
    }

    /**
     * Settings in UTC, and one review between the start of today in UTC and in UTC+14, so it counts in
     * UTC only. The day began 17 hours ago in one and 7 in the other, and ends in neither soon.
     */
    private suspend fun setUp(settings: SettingsRepository) {
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
        val hour = (LocalTime.now(ZoneOffset.UTC).hour + 7) % 24
        settings.update { it.copy(onboarded = true, dayStartHour = hour) }
        db.reviews().insert(
            ReviewEntity(
                entryId = "w1", direction = Direction.Recognition, reviewedAt = StudyDay(hour, kotlinx.datetime.TimeZone.UTC).start(System.currentTimeMillis()), rating = 3,
                stateBefore = CardState.Review, intervalMinutes = 1_440, durationMs = 1_000,
            ),
        )
    }

    /** Waits at the end for what still reads the database, so that it can close. */
    private fun test(body: suspend TestScope.() -> Unit) = runTest {
        try {
            body()
        } finally {
            withContext(NonCancellable) { backgroundScope.coroutineContext.job.cancelAndJoin() }
        }
    }

    private fun settings(): SettingsRepository {
        val folder = Files.createTempDirectory("ouilearn").toFile().apply { deleteOnExit() }
        return SettingsRepository(PreferenceDataStoreFactory.create(produceFile = { File(folder, "settings.preferences_pb") }))
    }

    @Test
    fun todayMovesToTheStudyDayOfTheNewTimeZone() = test {
        val settings = settings()
        setUp(settings)

        var latest: TodayProgress? = null
        backgroundScope.launch { StatsRepository(db, settings).today().collect { latest = it } }
        until { latest != null }
        assertEquals(1, latest?.reviewedToday)

        TimeZone.setDefault(TimeZone.getTimeZone("Pacific/Kiritimati"))
        advanceTimeBy(61_000)
        until { latest?.reviewedToday != 1 }
        assertTrue("Today still counts the old time zone's day", latest?.reviewedToday == 0)
    }

    /** The delay that finds the new day stops while a phone sleeps, so coming back to the app asks for a look at the clock. */
    @Test
    fun todayHasTheNewDayAsSoonAsTheLearnerIsBack() = test {
        val settings = settings()
        setUp(settings)

        val looks = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
        var latest: TodayProgress? = null
        backgroundScope.launch { StatsRepository(db, settings, looks = looks).today().collect { latest = it } }
        until { latest != null }

        TimeZone.setDefault(TimeZone.getTimeZone("Pacific/Kiritimati"))
        val before = testScheduler.currentTime
        looks.emit(Unit)
        until { latest?.reviewedToday != 1 }
        assertEquals(0, latest?.reviewedToday)
        assertTrue("It waited for the next minute", testScheduler.currentTime - before < 60_000)
    }

    @Test
    fun theRoutineMovesToTheStudyDayOfTheNewTimeZone() = test {
        val settings = settings()
        setUp(settings)
        val progress = Progress(db, backgroundScope)
        progress.load()
        val routine = RoutineTracker(db, settings, progress.activity, progress.lessons, backgroundScope)
        fun reviews() = routine.today.value?.status?.items?.single { it.item.kind == RoutineKind.Reviews }?.done
        until { reviews() != null }
        assertEquals(1, reviews())

        TimeZone.setDefault(TimeZone.getTimeZone("Pacific/Kiritimati"))
        advanceTimeBy(61_000)
        until { reviews() != 1 }
        assertTrue("The routine still counts the old time zone's day", reviews() == 0)
    }

    /** Samoa and American Samoa begin their days at the same moment, a date apart. */
    @Test
    fun theDayFollowsAFlightAcrossTheDateLine() = test {
        val settings = settings()
        settings.update { it.copy(onboarded = true, dayStartHour = 4) }
        TimeZone.setDefault(TimeZone.getTimeZone("Pacific/Apia"))
        val progress = Progress(db, backgroundScope)
        progress.load()
        val routine = RoutineTracker(db, settings, progress.activity, progress.lessons, backgroundScope)
        var calendar: List<LocalDate>? = null
        backgroundScope.launch { StatsRepository(db, settings).overview().collect { o -> calendar = o.calendar.map { it.first } } }
        until { routine.today.value != null && calendar != null }
        val inSamoa = StudyDay(4).date(System.currentTimeMillis())
        assertEquals(inSamoa.toEpochDays(), routine.today.value?.today)
        assertEquals(inSamoa, calendar?.last())

        TimeZone.setDefault(TimeZone.getTimeZone("Pacific/Pago_Pago"))
        advanceTimeBy(61_000)
        val before = inSamoa.minus(1, DateTimeUnit.DAY)
        until { routine.today.value?.today == before.toEpochDays() && calendar?.last() == before }
        assertEquals(before.toEpochDays(), routine.today.value?.today)
        assertEquals(before, calendar?.last())
    }
}
