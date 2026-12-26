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

import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.lessons.LessonScore
import app.ouilearn.core.routine.Course
import app.ouilearn.core.routine.CourseWeek
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineItem
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.srs.CardState
import app.ouilearn.core.srs.Rating
import app.ouilearn.data.db.CardEntity
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.Flag
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** When the app asks about the plan for the first two weeks, and what the plan starts from. */
class FirstWeeksOfferTest {
    private val folder = tempDir()
    private val data = AppData(
        database = memoryDatabase(),
        settingsStore = testSettingsStore(),
        assets = SourceAssets(),
        files = PathFiles,
        versionName = "test",
        store = { name -> FileKeyValueStore(File(folder, "$name.json").path) },
        log = { _, error -> throw error },
    )

    @After
    fun tearDown() {
        runBlocking { data.quit() }
        data.database.close()
    }

    private val new = Settings(onboarded = true)
    private val finished = TodayProgress(reviewedToday = 12, dueNow = 0, newAvailable = 0, newToday = 5, streak = Streak(3, 3, goalMetToday = true))

    @Test
    fun onlySomeoneWithoutARoutineOfTheirOwnIsAsked() {
        assertTrue(FirstWeeksOffer.isOpen(new, emptyList()))
        // The amounts are study settings, and goals and reminders aren't a routine.
        assertTrue(FirstWeeksOffer.isOpen(new.copy(dailyGoal = 60, routine = Routine(items = listOf(RoutineItem(RoutineKind.Reviews, 60)), confetti = false)), emptyList()))
        val own = listOf(
            Routine(items = Routine.DEFAULT_ITEMS + RoutineItem(RoutineKind.LeOuLa)),
            Routine(days = setOf(1, 2, 3, 4, 5)),
            Routine(items = emptyList()),
            Routine(name = "Moi"),
            Routine(enabled = false),
        )
        for (routine in own) assertFalse("$routine", FirstWeeksOffer.isOpen(new.copy(routine = routine), emptyList()))
        assertFalse(FirstWeeksOffer.isOpen(new.copy(savedRoutines = own.take(1)), emptyList()))
        assertFalse(FirstWeeksOffer.isOpen(new, listOf(KeptCourse("a", Course("French 102", listOf(CourseWeek(1)))))))
        assertFalse(FirstWeeksOffer.isOpen(new.copy(onboarded = false), emptyList()))
        assertFalse("no is final", FirstWeeksOffer.isOpen(FirstWeeksOffer.answered(new), emptyList()))
    }

    @Test
    fun itComesFromTheThirdDayOnOnceTheCardsAreDone() {
        assertEquals((2..9).toList(), (0..30).filter { FirstWeeksOffer.isTime(it, done = 0, finished) })
        assertEquals((0..9).toList(), (0..30).filter { FirstWeeksOffer.isTime(2, done = it, finished) })
        assertFalse(FirstWeeksOffer.isTime(2, 0, finished.copy(reviewedToday = 0)))
        assertFalse(FirstWeeksOffer.isTime(2, 0, finished.copy(dueNow = 1)))
        assertFalse(FirstWeeksOffer.isTime(2, 0, finished.copy(newAvailable = 1)))
        assertTrue("a card in its first steps comes back by itself", FirstWeeksOffer.isTime(2, 0, finished.copy(dueNow = 1, waiting = 1)))
    }

    @Test
    fun theAnswerIsKeptAndAskedForOnce() = runBlocking {
        data.start().join()
        data.settings.update { it.copy(onboarded = true, dailyGoal = 5, newPerDay = 2) }
        val settings = data.settings.current()
        val now = nowMillis()
        val day = 86_400_000L
        suspend fun offered() = withTimeout(20_000) { data.offersFirstWeeks().first() }
        assertFalse(offered())
        for (ago in listOf(3, 2)) data.study.buildQueue(settings, now = now - ago * day).take(2).forEach { data.study.grade(it, Rating.Easy, settings, 2_000, now - ago * day) }
        assertFalse("today's cards are still to do", offered())
        while (true) data.study.buildQueue(settings).ifEmpty { break }.forEach { data.study.grade(it, Rating.Easy, settings, 2_000, nowMillis()) }
        assertTrue(offered())
        data.settings.update(FirstWeeksOffer::answered)
        assertFalse(offered())
        assertTrue(FirstWeeksOffer.KEY in data.settings.current().declinedOffers)
    }

    /** Today asks one thing at a time. */
    @Test
    fun aQuestionThatTodayAlreadyHasComesFirst() = runBlocking {
        data.start().join()
        data.settings.update { it.copy(onboarded = true, dailyGoal = 5, newPerDay = 2, startLevel = Level.A2) }
        val settings = data.settings.current()
        val now = nowMillis()
        val day = 86_400_000L
        suspend fun offered() = withTimeout(20_000) { data.offersFirstWeeks().first() }
        for (ago in listOf(3, 2)) data.study.buildQueue(settings, now = now - ago * day).take(2).forEach { data.study.grade(it, Rating.Easy, settings, 2_000, now - ago * day) }
        while (true) data.study.buildQueue(settings).ifEmpty { break }.forEach { data.study.grade(it, Rating.Easy, settings, 2_000, nowMillis()) }
        assertTrue(offered())
        data.study.untriaged(settings, limit = 12).forEach { data.study.setFlag(it, Flag.Mastered, settings) }
        val known = data.study.offer(settings)!!
        assertFalse(offered())
        data.settings.update { it.copy(declinedOffers = it.declinedOffers + known.key) }
        assertTrue(offered())

        val moved = data.deck.getAll(data.content.idChanges().regional).values.first { it.region == Region.France }
        data.database.cards().upsertAll(
            listOf(CardEntity(moved.id, Direction.Recognition, CardState.Review, stability = 60.0, difficulty = 5.0, due = now + 30 * day, lastReview = now - 2 * day, reps = 3, introducedAt = now - 3 * day)),
        )
        data.settings.update { it.copy(region = Region.Quebec, studyOtherRegion = false) }
        val paused = data.deck.paused.offer()!!
        assertFalse(offered())
        data.settings.update { it.copy(declinedOffers = it.declinedOffers + paused.answers) }
        assertTrue(offered())
    }

    @Test
    fun aLearnerOfLongAgoIsNotAsked() = runBlocking {
        data.start().join()
        data.settings.update { it.copy(onboarded = true, dailyGoal = 5, newPerDay = 2) }
        val settings = data.settings.current()
        assertTrue(data.stats.isNew(FirstWeeksOffer.DAYS))
        val card = data.study.buildQueue(settings).first()
        data.study.grade(card, Rating.Easy, settings, 2_000, nowMillis() - 20 * 86_400_000L)
        assertTrue(data.stats.isNew(FirstWeeksOffer.DAYS))
        data.study.grade(card, Rating.Easy, settings, 2_000, nowMillis() - 21 * 86_400_000L)
        assertFalse(data.stats.isNew(FirstWeeksOffer.DAYS))
    }

    @Test
    fun thePlanGoesOnFromWhatTheLearnerHasDone() = runBlocking {
        data.start().join()
        data.settings.update { it.copy(startLevel = Level.A2) }
        val today = 20_000L
        val about = listOf("One", "Two")
        val before = data.firstWeeks(today, "Plan", about)
        val lesson = before.weeks.first().items.first { it.kind == RoutineKind.NamedLesson }.of!!
        data.lessonProgress.record(lesson, LessonScore(10, 10))
        val after = data.firstWeeks(today, "Plan", about)
        assertTrue(after.weeks.all { week -> week.items.none { it.of == lesson } })

        // Used, it is a week like any other, and the routine there was stays among the saved ones.
        val kept = data.courses.keep(after)
        assertEquals(after, data.courses.get(kept.id))
        data.routines.use(after.weeks.first().toUse(after.name, kept.id))
        val used = data.settings.current()
        assertEquals("Plan" to 1, used.routine.name to used.routine.week)
        assertTrue(used.savedRoutines.single().onlyFlashcards)
    }
}
