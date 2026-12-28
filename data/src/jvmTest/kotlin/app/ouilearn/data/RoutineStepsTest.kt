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

import app.ouilearn.core.deck.Deck
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Topic
import app.ouilearn.core.lessons.LessonScore
import app.ouilearn.core.progress.IdChanges
import app.ouilearn.core.progress.IdTable
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineItem
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.srs.CardState
import app.ouilearn.core.text.VerbTense
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.db.ReviewEntity
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** How each step of a routine is counted, and when finishing it is celebrated. */
class RoutineStepsTest {
    private lateinit var db: OuiDatabase
    private lateinit var settings: SettingsRepository
    private lateinit var progress: Progress

    /** One thing at a time and in order: a test that waited for a day goes on after the tracker has dealt with it. */
    private val inOrder = Dispatchers.IO.limitedParallelism(1)
    private val scope = CoroutineScope(SupervisorJob() + inOrder)
    private val hour = farHour()
    private val day = StudyDay(hour)
    private var ahead = 0L
    private fun now() = nowMillis() + ahead
    private val parties = AtomicInteger()

    @Before
    fun setUp() = runBlocking {
        db = memoryDatabase()
        settings = SettingsRepository(testSettingsStore())
        settings.update { it.copy(onboarded = true, dayStartHour = hour) }
        progress = testProgress(db) { day.dayNumber(now()) }
        val words = (1..6).map { Entry(id = "w$it", type = EntryType.Word, level = Level.A1, term = "mot$it", en = listOf("word $it")) }
        val topic = Topic(id = "tp-food", title = "Food", summary = "Food", entries = listOf("w1", "w2", "w3"))
        DeckInstaller(db).install(Deck(id = "core", version = 1, name = "Core", license = "CC BY-SA 4.0", entries = words, topics = listOf(topic)))
    }

    @After
    fun tearDown() = runBlocking {
        scope.coroutineContext.job.cancelAndJoin()
        progress.flush()
        db.close()
    }

    private suspend fun use(vararg items: RoutineItem, name: String? = null) = settings.update { it.copy(routine = it.routine.copy(items = items.toList(), name = name)) }

    private fun tracker() = RoutineTracker(db, settings, progress.activity, progress.lessons, scope, clock = ::now)

    private suspend fun counts(tracker: RoutineTracker) = tracker.now()!!.status.items.associate { it.item.step.key to it.done }

    private suspend fun review(word: String, direction: Direction = Direction.Recognition) {
        db.reviews().insert(
            ReviewEntity(entryId = word, direction = direction, reviewedAt = now(), rating = 3, stateBefore = CardState.Review, intervalMinutes = 1, durationMs = 1),
        )
    }

    @Test
    fun aTenseCountsItsOwnAnswersAndTheTrainersCountAllOfThem() = runBlocking {
        use(RoutineItem(RoutineKind.Conjugation, 3), RoutineItem(RoutineKind.Conjugation, 2, VerbTense.Imparfait.name), RoutineItem(RoutineKind.Conjugation, 2, VerbTense.Present.name))
        val tracker = tracker()
        repeat(2) { progress.activity.recordConjugationRight(VerbTense.Imparfait) }
        progress.activity.recordConjugationRight(VerbTense.Conditionnel)
        assertEquals(mapOf("Conjugation" to 3, "Conjugation:Imparfait" to 2, "Conjugation:Present" to 0), counts(tracker))
        // Saved with the day, read back on the next start, and gone the day after.
        progress.flush()
        progress.load()
        assertEquals(2, counts(tracker)["Conjugation:Imparfait"])
        ahead += DAY
        assertEquals(setOf(0), counts(tracker).values.toSet())
    }

    @Test
    fun aTopicCountsItsWordsAnsweredInStudyAndInFreePractice() = runBlocking {
        use(RoutineItem(RoutineKind.Topic, 3, "tp-food"))
        val tracker = tracker()
        // One word in two directions is one word, and one from outside the topic is none.
        review("w1")
        review("w1", Direction.Production)
        review("w5")
        assertEquals(mapOf("Topic:tp-food" to 1), counts(tracker))
        progress.activity.recordTopicPractised("tp-food")
        progress.activity.recordTopicPractised("tp-food")
        progress.activity.recordTopicPractised("tp-other")
        assertTrue(tracker.now()!!.status.complete)
        progress.activity.recordTopicPractised("tp-food", -1)
        assertEquals(mapOf("Topic:tp-food" to 2), counts(tracker))
        repeat(5) { progress.activity.recordTopicPractised("tp-food", -1) }
        assertEquals(mapOf("Topic:tp-food" to 1), counts(tracker))
    }

    @Test
    fun aNamedLessonNeedsAPassAndANamedTextItsEnd() = runBlocking {
        use(RoutineItem(RoutineKind.LeOuLa, 1), RoutineItem(RoutineKind.NamedLesson, of = "a1-cafe"), RoutineItem(RoutineKind.NamedText, of = "candide"))
        val tracker = tracker()
        progress.lessons.record("a1-cafe", LessonScore(2, 8))
        progress.activity.countReading("candide")
        assertEquals(mapOf("LeOuLa" to 0, "NamedLesson:a1-cafe" to 0, "NamedText:candide" to 0), counts(tracker))
        progress.lessons.record("a1-cafe", LessonScore(8, 8))
        progress.activity.markReading("candide", true)
        assertEquals(mapOf("LeOuLa" to 0, "NamedLesson:a1-cafe" to 1, "NamedText:candide" to 1), counts(tracker))
        // The streak only waits for the step that repeats.
        assertFalse(tracker.now()!!.status.complete)
        progress.activity.recordGenderRight()
        assertTrue(tracker.now()!!.status.complete)
        // Taken back by hand, the text is asked for again.
        progress.activity.markReading("candide", false)
        assertEquals(0, counts(tracker)["NamedText:candide"])
        progress.activity.markReading("candide", true)
        ahead += DAY
        assertEquals(mapOf("LeOuLa" to 0), counts(tracker))
        progress.lessons.mark("a1-cafe", false)
        assertEquals(mapOf("LeOuLa" to 0, "NamedLesson:a1-cafe" to 0), counts(tracker))
        progress.lessons.mark("a1-cafe", true)
        assertEquals(mapOf("LeOuLa" to 0, "NamedLesson:a1-cafe" to 1), counts(tracker))
    }

    @Test
    fun renamedStepsKeepTodaysCount() = runBlocking {
        progress.activity.recordTopicPractised("tp-food")
        progress.activity.recordPassed("old")
        progress.activity.recordGenderRight()
        val ids = IdChanges(topics = IdTable(renamed = mapOf("tp-food" to "tp-meals")), lessons = IdTable(renamed = mapOf("old" to "new")))
        progress.replacing { progress.activity.rename(ids) }
        val counts = progress.activity.daily.value.on(day.dayNumber(now()))
        assertEquals(setOf("Topic:tp-meals", "NamedLesson:new", "LeOuLa"), counts.keys.map { it.key }.toSet())
        assertEquals("tp-meals", Settings(routine = Routine(items = listOf(RoutineItem(RoutineKind.Topic, 5, "tp-food")))).withCurrentIds(ids).routine.items.single().of)
    }

    private suspend fun RoutineTracker.settled(what: (RoutineToday) -> Boolean): RoutineToday {
        // A finished day has settled once it is noted, which comes before its party.
        return withTimeout(30_000) { today.first { it != null && what(it) && (!it.status.complete || it.today in it.doneDays) } }!!
    }

    @Test
    fun finishingARoutineIsCelebratedAndSwitchingToADoneOneIsNot() = runBlocking(inOrder) {
        use(RoutineItem(RoutineKind.LeOuLa, 5))
        val firstRun = CoroutineScope(SupervisorJob() + inOrder)
        val tracker = RoutineTracker(db, settings, progress.activity, progress.lessons, firstRun, clock = ::now)
        tracker.completed.onEach { parties.incrementAndGet() }.launchIn(scope)
        tracker.settled { true }
        repeat(2) { progress.activity.recordGenderRight() }
        tracker.settled { it.status.items.single().done == 2 }
        // Two right answers are already enough for this one: the day is done, without a party.
        use(RoutineItem(RoutineKind.LeOuLa, 2))
        val today = tracker.settled { it.status.complete }.today
        assertEquals(0, parties.get())
        assertEquals(setOf(today), progress.activity.routineDays.value)
        firstRun.coroutineContext.job.cancelAndJoin()

        ahead += DAY
        use(RoutineItem(RoutineKind.LeOuLa, 1))
        val next = RoutineTracker(db, settings, progress.activity, progress.lessons, scope, clock = ::now)
        next.completed.onEach { parties.incrementAndGet() }.launchIn(scope)
        next.settled { it.today == today + 1 }
        progress.activity.recordGenderRight()
        next.settled { it.status.complete }
        assertEquals(1, parties.get())
    }

    /** A new goal, name, or reminder time isn't another routine, so finishing the day right after still counts as finishing it. */
    @Test
    fun aNewNameDoesNotStopTheParty() = runBlocking(inOrder) {
        use(RoutineItem(RoutineKind.LeOuLa, 1))
        val tracker = tracker()
        tracker.completed.onEach { parties.incrementAndGet() }.launchIn(scope)
        tracker.settled { true }
        use(RoutineItem(RoutineKind.LeOuLa, 1), name = "Every evening")
        tracker.settled { it.routine.name != null }
        progress.activity.recordGenderRight()
        tracker.settled { it.status.complete }
        assertEquals(1, parties.get())
    }

    private companion object {
        const val DAY = 86_400_000L
    }

    /** The answers and days go before the settings do. In between, the routine still looks finished and its day not yet recorded. */
    @Test
    fun aResetLeavesNoFinishedDayBehind() = runBlocking {
        use(RoutineItem(RoutineKind.LeOuLa, 1))
        val tracker = tracker()
        progress.activity.recordGenderRight()
        withTimeout(10_000) { progress.activity.routineDays.first { it.isNotEmpty() } }
        tracker.whileErasing {
            progress.replacing(all = true) { progress.activity.clear(pairs = 0) }
            progress.activity.recordGenderRight()
            delay(300)
            settings.reset()
        }
        withTimeout(10_000) { tracker.today.first { it == null } }
        delay(200)
        assertEquals(emptySet<Long>(), progress.activity.routineDays.value)
    }
}
