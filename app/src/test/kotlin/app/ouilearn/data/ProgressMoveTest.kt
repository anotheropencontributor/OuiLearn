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

import android.app.Application
import android.content.Context
import app.ouilearn.core.lessons.LessonRecord
import app.ouilearn.core.lessons.LessonScore
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.routine.RoutineStep
import app.ouilearn.data.db.OuiDatabase
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Progress saved by versions before the database kept it is copied over whole, once. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class ProgressMoveTest {
    private val app get() = RuntimeEnvironment.getApplication()
    private lateinit var db: OuiDatabase

    @Before
    fun setUp() {
        db = memoryDatabase(app)
        listOf("lessons", "gender", "activity_progress").forEach { app.getSharedPreferences(it, Context.MODE_PRIVATE).edit().clear().commit() }
    }

    @After
    fun tearDown() = db.close()

    /** Files as rc.12 wrote them, with the same keys and value types. */
    private fun oldFiles() {
        app.getSharedPreferences("lessons", Context.MODE_PRIVATE).edit()
            .putString("records", "a1-cafe|8|9|2|500\nbroken|x|9|1|1\nb1-rail|3|4|1|700")
            .putString("marks", "a1-cafe|0\nc1-done|1")
            .commit()
        app.getSharedPreferences("gender", Context.MODE_PRIVATE).edit()
            .putStringSet("missed", setOf("chat", "maison"))
            .commit()
        app.getSharedPreferences("activity_progress", Context.MODE_PRIVATE).edit()
            .putStringSet("readings", setOf("cigale-fourmi-simple"))
            .putInt("gender_right", 40)
            .putInt("mistake_drills", 2)
            .putInt("situation_drills", 1)
            .putInt("conjugation_right", 21)
            .putLong("day", 100L)
            .putInt("day_LeOuLa", 3)
            .putInt("day_Readings", 1)
            .putStringSet("read_today", setOf("cigale-fourmi-simple"))
            .putLong("read_today_day", 100L)
            .putStringSet("routine_days", setOf("98", "99", "junk"))
            .putLong("routine_celebrated", 99L)
            .commit()
    }

    private fun loaded() = runBlocking { testProgress(db) { 100L }.also { it.load() } }

    @Test
    fun everythingIsCopied() = runBlocking {
        oldFiles()
        ProgressMove(app, db).run()
        val progress = loaded()

        assertEquals(
            mapOf(
                "a1-cafe" to LessonRecord(LessonScore(8, 9), runs = 2, lastRun = 500),
                "b1-rail" to LessonRecord(LessonScore(3, 4), runs = 1, lastRun = 700),
            ),
            progress.lessons.records.value,
        )
        assertEquals(mapOf("a1-cafe" to false, "c1-done" to true), progress.lessons.marks.value)
        assertEquals(setOf("chat", "maison"), progress.gender.missed())
        assertEquals(ActivityTotals(setOf("cigale-fourmi-simple"), 40, 2, 1, 21), progress.activity.totals.value)
        assertEquals(DailyActivity(100L, mapOf(RoutineStep(RoutineKind.LeOuLa) to 3, RoutineStep(RoutineKind.Readings) to 1)), progress.activity.daily.value)
        assertEquals(setOf(98L, 99L), progress.activity.routineDays.value)
        assertEquals(99L, progress.activity.celebratedDay)
        // Opened today before the update, so it doesn't count again.
        progress.activity.countReading("cigale-fourmi-simple")
        assertEquals(1, progress.activity.daily.value.on(100L)[RoutineStep(RoutineKind.Readings)])
    }

    @Test
    fun aSecondStartCopiesNothingOverNewerProgress() = runBlocking {
        oldFiles()
        ProgressMove(app, db).run()
        val progress = loaded()
        progress.gender.record("chat", correct = true)
        progress.flush()

        ProgressMove(app, db).run()
        assertEquals(setOf("maison"), loaded().gender.missed())
        // The old files stay as they were, for a downgrade or Android's own backup.
        assertTrue(app.getSharedPreferences("gender", Context.MODE_PRIVATE).getStringSet("missed", null)!!.contains("chat"))
    }

    @Test
    fun aLostFlagStillCopiesNothingOverNewerProgress() = runBlocking {
        oldFiles()
        ProgressMove(app, db).run()
        val progress = loaded()
        progress.gender.record("chat", correct = true)
        progress.gender.record("maison", correct = true)
        progress.lessons.mark("c1-done", false)
        progress.flush()
        // As if the flag never reached the disk after the copy.
        listOf("lessons", "gender", "activity_progress").forEach {
            app.getSharedPreferences(it, Context.MODE_PRIVATE).edit().remove("moved_to_database").commit()
        }

        ProgressMove(app, db).run()
        val again = loaded()
        assertEquals(emptySet<String>(), again.gender.missed())
        assertEquals(null, again.lessons.marks.value["c1-done"])
        // The flag is written again, so the next start doesn't need to look.
        assertTrue(app.getSharedPreferences("gender", Context.MODE_PRIVATE).getBoolean("moved_to_database", false))
    }

    @Test
    fun aFreshInstallHasNothingToCopy() = runBlocking {
        ProgressMove(app, db).run()
        assertEquals(emptyMap<String, LessonRecord>(), loaded().lessons.records.value)
        assertTrue(app.getSharedPreferences("lessons", Context.MODE_PRIVATE).all.isEmpty())
    }
}
