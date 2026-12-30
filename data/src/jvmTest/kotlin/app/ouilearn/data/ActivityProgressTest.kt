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
import app.ouilearn.core.phrases.PhraseKind
import app.ouilearn.core.progress.IdChanges
import app.ouilearn.core.progress.IdTable
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.routine.RoutineStep
import app.ouilearn.core.text.VerbTense
import app.ouilearn.data.db.OuiDatabase
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class ActivityProgressTest {
    private var day = 100L
    private lateinit var db: OuiDatabase
    private lateinit var progress: Progress
    private val activity get() = progress.activity

    @Before
    fun setUp() {
        db = memoryDatabase()
        progress = testProgress(db) { day }
    }

    // Progress is written in the background; closing the database under a write crashes SQLite.
    @After
    fun tearDown() = runBlocking {
        progress.flush()
        db.close()
    }

    /** The counts as a fresh start reads them from the database. */
    private fun reopen() = runBlocking {
        progress.flush()
        testProgress(db) { day }.also { it.load() }.activity
    }

    private fun readingsToday() = activity.daily.value.on(day)[RoutineStep(RoutineKind.Readings)] ?: 0

    @Test
    fun aTextCountsOnceADay() {
        activity.countReading("a")
        activity.countReading("a")
        activity.countReading("b")
        assertEquals(2, readingsToday())
    }

    @Test
    fun aTextAboutCultureCountsForBothSteps() {
        activity.countReading("a")
        activity.countReading("b", culture = true)
        activity.countReading("b", culture = true)
        assertEquals(2, readingsToday())
        assertEquals(1, activity.daily.value.on(day)[RoutineStep(RoutineKind.Culture)])
        assertEquals(1, reopen().daily.value.on(day)[RoutineStep(RoutineKind.Culture)])
    }

    @Test
    fun yesterdaysTextCountsAgainAfterAnotherActivity() {
        activity.countReading("a")
        day++
        // Another activity first moves the routine's day on; yesterday's text still counts today.
        activity.recordGenderRight()
        activity.countReading("a")
        assertEquals(1, readingsToday())
    }

    @Test
    fun everythingIsSavedAndReadBack() {
        activity.countReading("a")
        activity.markReading("a", true)
        activity.recordGenderRight()
        activity.recordConjugationRight(VerbTense.Present)
        activity.recordMistakeDrill()
        activity.recordSituationDrill()
        activity.recordLesson()
        activity.recordRoutineDone(day)
        activity.markCelebrated(day)
        val again = reopen()
        assertEquals(activity.totals.value, again.totals.value)
        assertEquals(activity.daily.value, again.daily.value)
        assertEquals(setOf(day), again.routineDays.value)
        assertEquals(day, again.celebratedDay)
        // The text opened today is remembered, so opening it again counts nothing.
        again.countReading("a")
        assertEquals(1, again.daily.value.on(day)[RoutineStep(RoutineKind.Readings)])
    }

    @Test
    fun everyRoutineDayIsKept() = runBlocking {
        // "Days the whole routine was done" counts them all, and the routine streak can pass a year.
        val days = (1L..1_000L).toList()
        progress.replacing { activity.replace(BackupActivity(routineDays = days)) }
        assertEquals(1_000, activity.routineDays.value.size)
        activity.recordRoutineDone(1_001L)
        val again = reopen()
        assertEquals((1L..1_001L).toSet(), again.routineDays.value)
        assertEquals((1L..1_001L).toList(), again.export().routineDays)
    }

    @Test
    fun aTextKeepsTheDateItWasFirstRead() = runBlocking {
        activity.markReading("a", true, now = 5)
        activity.markReading("a", true, now = 6)
        activity.markReading("b", true, now = 7)
        activity.markReading("b", false)
        assertEquals(mapOf("a" to 5L), reopen().totals.value.readingDates)

        // A backup before 2.0.0 has no dates, and one text with a date that isn't read has no place.
        val backup = BackupActivity(listOf("old", "new", "c"), readingDates = mapOf("old" to 9, "new" to 8, "unread" to 1))
        progress.replacing { activity.replace(backup) }
        assertEquals(mapOf("old" to 9L, "new" to 8L), activity.totals.value.readingDates)
        progress.replacing { activity.rename(IdChanges(readings = IdTable(renamed = mapOf("old" to "new")))) }
        assertEquals(mapOf("new" to 8L), reopen().export().readingDates)
        progress.replacing { activity.rename(IdChanges(readings = IdTable(renamed = mapOf("new" to "c")))) }
        assertEquals("read before the dates were kept", emptyMap<String, Long>(), activity.totals.value.readingDates)
        assertEquals(setOf("c"), activity.totals.value.readingsDone)
    }

    @Test
    fun aRestoreKeepsTodaysCountsAndARenameMovesReadings() = runBlocking {
        activity.recordGenderRight()
        progress.replacing { activity.replace(BackupActivity(listOf("old-text"), genderRight = 7, routineDays = listOf(1L, 2L))) }
        assertEquals(7, activity.totals.value.genderRight)
        assertEquals(setOf(1L, 2L), activity.routineDays.value)
        assertEquals(1, activity.daily.value.on(day)[RoutineStep(RoutineKind.LeOuLa)])

        progress.replacing { activity.rename(IdChanges(readings = IdTable(renamed = mapOf("old-text" to "new-text")))) }
        assertEquals(setOf("new-text"), activity.totals.value.readingsDone)
        assertEquals(setOf("new-text"), reopen().totals.value.readingsDone)

        progress.replacing { activity.clear(pairs = 0) }
        assertEquals(ActivityTotals(), reopen().totals.value)
    }

    @Test
    fun phraseTrainersEarnPointsAndCountForTheirRoutineItems() = runBlocking {
        repeat(20) { activity.recordPhraseRight(PhraseKind.LinkingWords) }
        activity.recordPhraseRight(PhraseKind.Expressions)
        val totals = activity.totals.value
        assertEquals(20, totals.linkingRight)
        assertEquals(1, totals.expressionsRight)
        assertEquals(42, totals.practicePoints)
        assertEquals(1, totals.practiceStars)
        assertEquals(20, activity.daily.value.on(day)[RoutineStep(RoutineKind.LinkingWords)])
        assertEquals(1, activity.daily.value.on(day)[RoutineStep(RoutineKind.Expressions)])
        assertEquals(null, activity.daily.value.on(day)[RoutineStep(RoutineKind.Constructions)])
        assertEquals(totals, reopen().totals.value)

        // A backup carries them, and one made before they existed leaves them at zero.
        val exported = activity.export()
        assertEquals(20, exported.linkingRight)
        progress.replacing { activity.replace(BackupActivity(genderRight = 3)) }
        assertEquals(0, activity.totals.value.phrasesRight)
        progress.replacing { activity.replace(exported.copy(constructionsRight = -4)) }
        assertEquals(totals, activity.totals.value)
    }
}
