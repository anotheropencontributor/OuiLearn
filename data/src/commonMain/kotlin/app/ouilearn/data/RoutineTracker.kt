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

import app.ouilearn.core.notes.NoteKind
import app.ouilearn.core.routine.CourseForm
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineInUse
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.routine.RoutineStatus
import app.ouilearn.core.routine.RoutineStep
import app.ouilearn.core.routine.WeeksOff
import app.ouilearn.core.routine.routineStreak
import app.ouilearn.core.routine.status
import app.ouilearn.core.routine.together
import app.ouilearn.data.db.OuiDatabase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.LocalDate
import kotlin.concurrent.Volatile

/** Where today's routine stands. */
data class RoutineToday(
    /** The routine with reviews and new words set to the study settings. Several in use are one here ([together]). */
    val routine: Routine,
    val status: RoutineStatus,
    /** Today's study day, as an epoch day. */
    val today: Long,
    /** 1 for Monday to 7 for Sunday. */
    val isoDay: Int,
    /** Study days on which the whole routine was done. */
    val doneDays: Set<Long>,
    /** Routine days done in a row; rest days don't break it. */
    val streak: Int,
    /** Today's reviews. */
    val reviewed: Int = 0,
    /** The daily goal, at least 1. */
    val goal: Int = 1,
    /** The lessons and texts the routine names that are done, today or before. */
    val done: Set<RoutineStep> = emptySet(),
    val restDays: RestDays = RestDays(),
    /** When [today] began, which a trip to another time zone moves. */
    val start: Long = 0,
    /** When the next day begins. */
    val end: Long = 0,
    /** Each routine in use, the learner's first one first. */
    val inUse: List<RoutineInUse> = listOf(RoutineInUse(routine)),
    /** The lessons and texts to do once more that have been, also those of a routine that rests today while another goes on. */
    val doneAgain: Set<RoutineStep> = emptySet(),
) {
    /** Today's reviews have reached the daily goal. */
    val goalMet: Boolean get() = reviewed >= goal

    /**
     * The routine asks for the daily goal every day and nothing else, so the goal's streak stands for
     * both. A routine with rest days keeps its own, since those break the goal's. So does one that is
     * longer than the goal's, from the time when the routine had rest days. One without steps has nothing
     * else to show.
     */
    fun followsGoal(goalStreak: Int): Boolean =
        routine.onlyFlashcards && (routine.items.isEmpty() || (1..7).all { routine.isRoutineDay(it) }) && streak <= goalStreak

    /** Whether the routine asks for something on [day], or did when it was that day. */
    fun isRoutineDay(day: Long): Boolean =
        if (day < today) !restDays.isRest(day, routine) else inUse.any { it.asksOn(day) }

    /** Whether [day], today or later, is in a week off, and no other routine asks for anything then, not even a lesson or text. */
    fun isWeekOff(day: Long = today): Boolean = inUse.any { it.isOff(day) } && inUse.none { it.hasStepsOn(day) }

    private fun RoutineInUse.hasStepsOn(day: Long): Boolean =
        routine.copy(enabled = true).status(emptyMap(), Routine.isoDayOf(day), done, day, off = isOff(day)).let { it.reminds && !it.finished }
}

/**
 * Follows today's routine from the counts that the activities keep and the reviews in the database,
 * records each study day on which all of it was done, and says so once, the moment it happens, so the
 * app can celebrate on whatever screen the learner is.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class RoutineTracker(
    private val db: OuiDatabase,
    private val settings: SettingsRepository,
    private val activity: ActivityProgress,
    private val lessons: LessonProgress,
    scope: CoroutineScope,
    private val log: (message: String, error: Throwable) -> Unit = { _, _ -> },
    private val clock: () -> Long = ::nowMillis,
    /** Says when to look at the clock again before the minute is over ([DataServices.lookAtClock]). */
    looks: Flow<Unit> = emptyFlow(),
) {
    private val study = StudyRepository(db)
    private val _completed = MutableSharedFlow<Long>(extraBufferCapacity = 1)

    /** A study day whose routine has just been finished. */
    val completed: SharedFlow<Long> = _completed.asSharedFlow()

    /**
     * The routines in use as they were when the days were last looked at. A computer that slept over the weekend
     * notices the new day only after a moment, and a routine changed before that says nothing about the
     * days gone by. Null when nothing is known of them, as after a restore. It stands above [today],
     * which begins at once.
     */
    private val inUse = MutableStateFlow<List<RoutineInUse>?>(null)

    /**
     * Whether a restore is going on. Its cards come in before its settings, and until those are here the
     * routine and the goal are the ones from before it, which say nothing about its days.
     */
    private val restoring = MutableStateFlow(false)

    val today: StateFlow<RoutineToday?> = restoring.flatMapLatest { if (it) flowOf(null) else settings.counted }.flatMapLatest { s ->
        when {
            // What was there before the restore stays until the backup's settings are read.
            s == null -> emptyFlow()
            !s.onboarded -> flowOf(null).also { inUse.value = null }
            else -> studyDays(s.dayStartHour, clock, looks).onEach { (day, _) -> tryCatchUp(day, s) }.flatMapLatest { (day, start) -> standing(s, day, start) }
        }
    }.stateIn(scope, SharingStarted.Eagerly, null)

    /**
     * Where the routine stands by the clock as it is now, or null before setup is done. A reminder
     * asks here rather than [today], which looks at the clock by a timer that stops while the device
     * sleeps: woken in the morning, it can still say for a minute that yesterday's routine is done.
     */
    suspend fun now(): RoutineToday? {
        val s = settings.current()
        if (!s.onboarded) return null
        val day = StudyDay(s.dayStartHour)
        val now = clock()
        return standing(s, day.dayNumber(now), day.start(now)).first()
    }

    /** Where the routine stands on the study day [day], which began at [start]. */
    private fun standing(s: Settings, day: Long, start: Long): Flow<RoutineToday> {
        // Up to the end of the day: reviews dated later, from a clock that was ahead, aren't today's.
        val end = StudyDay(s.dayStartHour).end(start)
        // A routine that asks for new words asks for no more than a session can start today, so a
        // learner who has started every card at their levels can still finish it.
        // Nor does it ask for more than come after a break, which would leave it open for days.
        val all = s.routinesInUse
        val asked = s.allRoutines
        val fresh = if (asked.items.none { it.kind == RoutineKind.NewWords }) flowOf(Fresh(Int.MAX_VALUE, Int.MAX_VALUE))
        else combine(study.observeNewPerDay(s, start), study.observeFreshCount(s, start, s.newPerDay.coerceAtLeast(0), besideReviews = true), ::Fresh)
        return combine(
            combine(db.reviews().observeCountSince(start, end), db.cards().observeIntroducedSince(start, end), fresh, ::Cards),
            activity.daily,
            combine(activity.routineDays, activity.restDays, weeksOff(all).onEach { now -> inUse.update { if (it?.map(RoutineInUse::routine) == all) now else it } }, ::Triple),
            namedDone(asked),
            topicWords(asked, start, end),
        ) { cards, daily, (doneDays, rest, uses), done, topics ->
            val newLeft = minOf(cards.introduced.toLong() + cards.fresh.left, maxOf(cards.introduced, cards.fresh.perDay).toLong()).toInt()
            val linked = uses.map { it.copy(routine = it.routine.withLinked(s.dailyGoal, s.newPerDay, newLeft)) }
            val routine = asked.withLinked(s.dailyGoal, s.newPerDay, newLeft)
            val iso = Routine.isoDayOf(day)
            val counts = daily.on(day).toMutableMap()
            counts[RoutineStep(RoutineKind.Reviews)] = cards.reviewed
            counts[RoutineStep(RoutineKind.NewWords)] = cards.introduced
            for ((step, words) in topics) counts[step] = (counts[step] ?: 0) + words
            RoutineToday(
                routine, linked.status(counts, iso, done, day), day, iso, doneDays,
                routineStreak(doneDays, day) { rest.isRest(it, routine) || (it > rest.checked && it !in doneDays && uses.all { use -> !use.routine.isRoutineDay(Routine.isoDayOf(it)) || it in use.weeksOff }) },
                reviewed = cards.reviewed,
                goal = s.dailyGoal.coerceAtLeast(1),
                done = done,
                restDays = rest,
                start = start,
                end = end,
                inUse = linked,
                doneAgain = linked.flatMap { it.routine.status(counts, iso, done, day, off = it.isOff(day)).items }.filter { it.item.again && it.complete }.mapTo(HashSet()) { it.item.step },
            )
        }
    }

    private data class Cards(val reviewed: Int, val introduced: Int, val fresh: Fresh)

    /** The new cards a day has, and how many are [left] to start, counted up to a day's usual number. */
    private data class Fresh(val perDay: Int, val left: Int)

    /** Each of [routines] with the weeks off of its course. */
    private fun weeksOff(routines: List<Routine>): Flow<List<RoutineInUse>> =
        combine(routines.map(::weeksOff)) { offs -> routines.zip(offs) { routine, off -> RoutineInUse(routine, off) } }

    /** The weeks off of the course that [routine] is a week of. None once the course is deleted. */
    private fun weeksOff(routine: Routine): Flow<WeeksOff> {
        val course = routine.course ?: return flowOf(WeeksOff())
        return db.freeNotes().observe(course).distinctUntilChanged()
            .map { row -> if (row?.kind == NoteKind.Course.name) CourseForm.ofSaved(row.title, row.text).weeksOff else WeeksOff() }
            .distinctUntilChanged()
    }

    /** The lessons and texts [routine] names that are done, whenever that was. */
    private fun namedDone(routine: Routine): Flow<Set<RoutineStep>> {
        val named = routine.items.map { it.step }.filter { it.kind.named }
        if (named.isEmpty()) return flowOf(emptySet())
        return combine(lessons.records, lessons.marks, activity.totals) { records, marks, totals ->
            val passed = LessonProgress.done(records, marks)
            named.filterTo(HashSet()) { it.of in if (it.kind == RoutineKind.NamedLesson) passed else totals.readingsDone }
        }.distinctUntilChanged()
    }

    /** The words reviewed today of each topic [routine] asks for. Those of free practice are in the day's own counts. */
    private fun topicWords(routine: Routine, start: Long, end: Long): Flow<Map<RoutineStep, Int>> {
        val topics = routine.items.filter { it.kind == RoutineKind.Topic }.mapNotNull { it.of }
        if (topics.isEmpty()) return flowOf(emptyMap())
        return db.reviews().observeTopicWords(topics, start, end)
            .map { rows -> rows.associate { RoutineStep(RoutineKind.Topic, it.topic) to it.words } }
            .distinctUntilChanged()
    }

    /**
     * A study [day] that began at [start], on which the reviews reached the [goal]. [moved] when they
     * were there as soon as it became that day, and none has come since: last night's in a time zone
     * further east, or with an earlier hour for a new day.
     */
    private data class Met(val day: Long, val start: Long, val goal: Int, val moved: Boolean) {
        /**
         * Whether [t] takes the day back. An undone review can take it below the goal it was met at. A
         * goal raised after that leaves it met, and so does a day that begins later since, in a time
         * zone further west say, where the morning's reviews are the day before's. A day met only
         * because it [moved] goes when it moves back.
         */
        fun takenBackBy(t: RoutineToday): Boolean =
            if (t.today == day) t.reviewed < goal && (moved || t.start == start) else moved && t.today < day
    }

    /** The day this run recorded as met. One recorded before stays, and a restore forgets it. */
    @Volatile
    private var metAt: Met? = null

    /** What [today] last said, to tell a routine that was just finished from one that was just changed. */
    private var last: RoutineToday? = null

    /** Held while a day is recorded, so that [whileErasing] has none of it going on. */
    private val recording = Mutex()

    init {
        today.onEach { t ->
            recording.withLock { note(t) }
            if (t != null) doneAgain(t)
        }.launchIn(scope)
    }

    /** Records what [t] says of its day, unless it was seen before a reset and comes in after it. */
    private suspend fun note(t: RoutineToday?) {
        if (t != null && settings.currentOrDefaults().onboarded) {
            // One review after the trip is enough: which of the others were the day's own can't be told
            // for sure, and a day too many is better than one lost.
            val met = metAt?.let { if (it.moved && t.studiedSince(last)) it.copy(moved = false) else it }
            metAt = met
            if (met != null && met.takenBackBy(t)) {
                metAt = null
                activity.forgetGoalMet(met.day)
            }
            if (t.goalMet && activity.recordGoalMet(t.today)) metAt = Met(t.today, t.start, t.goal, moved = t.movedFrom(last))
            if (t.status.complete && t.today !in t.doneDays) {
                activity.recordRoutineDone(t.today)
                // Changing the routine to one whose steps are done already finishes the day, and is no
                // moment to celebrate.
                val before = last
                if (before == null || before.today != t.today || before.routine.asksTheSameAs(t.routine)) _completed.tryEmit(t.today)
            }
        }
        last = t
    }

    /**
     * Whether this day began before the one of [before] was over, as after a trip. Without one the app
     * was just opened, and the reviews can be of a day it was closed on before it saved that it was met.
     */
    private fun RoutineToday.movedFrom(before: RoutineToday?): Boolean =
        before != null && !sameDayAs(before) && start < before.end

    /** Whether a review came in after [before], with no trip in between. */
    private fun RoutineToday.studiedSince(before: RoutineToday?): Boolean =
        before != null && sameDayAs(before) && reviewed > before.reviewed

    private fun RoutineToday.sameDayAs(other: RoutineToday): Boolean = today == other.today && start == other.start

    /** Takes [RoutineItem.again] off a lesson or text that has now been done again, so it stays done tomorrow. */
    private suspend fun doneAgain(t: RoutineToday) {
        val done = t.doneAgain
        if (done.isEmpty()) return
        try {
            settings.record { s -> s.changingInUse { r -> r.copy(items = r.items.map { if (it.step in done) it.copy(again = false) else it }) } }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            // The next answer or start of the app tries again.
            log("Could not note a step of the routine as done again", e)
        }
    }

    /**
     * Call this before a restore, and [afterRestore] once it has ended or failed. Its reviews can come in
     * after its days, and fewer of them than today's goal was met with here would look like undone ones and
     * take today off again. Nor do its days go by the routine that was in use here.
     */
    fun beforeRestore() {
        restoring.value = true
        forget()
    }

    fun afterRestore() {
        restoring.value = false
    }

    private fun forget() {
        metAt = null
        inUse.value = null
    }

    /**
     * Runs a reset, [erase]. The day it erases can still be on its way here as finished, and would be
     * the first day of a streak nobody has begun.
     */
    suspend fun whileErasing(erase: suspend () -> Unit) = recording.withLock {
        forget()
        erase()
    }

    /**
     * Records the days before today on which the daily goal was met, and the routine's rest days,
     * that the app hasn't recorded yet: the whole history the first time, then the days it wasn't
     * running at their end. A restore calls it too, once its settings are in, for a backup whose days have
     * to be worked out.
     */
    suspend fun catchUpDays() {
        forget()
        afterRestore()
        val s = settings.current()
        if (s.onboarded) catchUpDays(StudyDay(s.dayStartHour).dayNumber(clock()), s)
    }

    /** [catchUpDays] for the routine's own flow, which a failure mustn't stop: it is tried again the next study day. */
    private suspend fun tryCatchUp(today: Long, s: Settings) {
        try {
            catchUpDays(today, s)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            log("Could not work out the days the daily goal was met and the rest days", e)
        }
    }

    private suspend fun catchUpDays(today: Long, s: Settings) {
        val holds: suspend (Long) -> Boolean = { restored -> !restoring.value && !settings.waitsFor(restored) }
        val now = weeksOff(s.routinesInUse).first()
        // The same routine goes by its course as it is now, also when a change to that has only just been made.
        val then = inUse.value?.map { was -> now.firstOrNull { it.routine == was.routine } ?: was } ?: now
        var held = false
        activity.catchUpRestDays(today, then) { restored -> holds(restored).also { held = it } }
        if (!held) return
        inUse.value = now
        val day = StudyDay(s.dayStartHour)
        val goal = s.dailyGoal.coerceAtLeast(1)
        activity.catchUpGoalDays(today, holds) { after ->
            val since = if (after == null) 0L else day.startOf(LocalDate.fromEpochDays(after + 1))
            day.byDay(db.reviews().quarterHoursSince(since)).filterValues { it.count >= goal }.keys
        }
    }
}
