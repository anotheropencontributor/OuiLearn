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

package app.ouilearn.ui.routine

import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.ouilearn.core.reading.OwnText
import app.ouilearn.core.routine.ChangedWeeks
import app.ouilearn.core.routine.Course
import app.ouilearn.core.routine.CourseWeek
import app.ouilearn.core.routine.GoalKind
import app.ouilearn.core.routine.GoalProgress
import app.ouilearn.core.routine.LongGoal
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineCode
import app.ouilearn.core.routine.RoutineItem
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.routine.RoutineStep
import app.ouilearn.core.routine.SharedRoutine
import app.ouilearn.core.routine.adding
import app.ouilearn.core.routine.goalProgress
import app.ouilearn.core.routine.moving
import app.ouilearn.core.routine.removing
import app.ouilearn.data.ArrivingCourse
import app.ouilearn.data.DataServices
import app.ouilearn.data.FewerNew
import app.ouilearn.data.KeptCourse
import app.ouilearn.data.LessonProgress
import app.ouilearn.data.Maturity
import app.ouilearn.data.Overview
import app.ouilearn.data.RoutineToday
import app.ouilearn.data.Settings
import app.ouilearn.data.firstWeeks
import app.ouilearn.data.goesBeside
import app.ouilearn.data.usedAs
import app.ouilearn.data.weekInUse
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.notes.OpenNotes
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.routine_added
import app.ouilearn.ui.res.routine_carried_on
import app.ouilearn.ui.res.routine_deleted
import app.ouilearn.ui.res.routine_kept_for_later
import app.ouilearn.ui.res.routine_paused
import app.ouilearn.ui.res.routine_saved
import app.ouilearn.ui.res.routine_start_changed
import app.ouilearn.ui.res.routine_step_removed
import app.ouilearn.ui.res.routine_used
import app.ouilearn.ui.res.routine_used_beside
import app.ouilearn.ui.res.routine_week_added
import app.ouilearn.ui.res.routine_week_moved
import app.ouilearn.ui.res.routine_week_removed
import app.ouilearn.ui.res.routine_week_removed_used
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.StringResource

/** One [week] of the routine in weeks that is kept under the ID [course]. */
data class WeekOf(val course: String, val week: Int)

/**
 * The routine's pages: they show [settings] and change them, each change saved at once. With a [week]
 * the same pages show and change that week, which stands in [settings] as the routine. With several routines in
 * use, the one with the number [beside] stands there, or the first without one, with the goals and switches they share.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class RoutineViewModel(private val data: DataServices, val week: WeekOf? = null, val beside: Int? = null) : ViewModel() {
    /** The learner's own settings, whichever week the page is about. */
    val own: StateFlow<Settings?> = data.settings.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** The routines in weeks, the last added first. Null until they are read. */
    val courses: StateFlow<List<KeptCourse>?> = data.courses.observe()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val settings: StateFlow<Settings?> = if (week == null) data.settings.settings.map { s -> s.copy(routine = s.usedAs(beside) ?: s.routine) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    else combine(data.settings.settings, data.courses.observe()) { s, all ->
        all.firstOrNull { it.id == week.course }?.course?.let { course -> course.week(week.week)?.let { s.copy(routine = it.routine(course.name)) } }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** The lessons passed and the texts read, whatever the routine asks for. Null until they are read. */
    val done: StateFlow<Set<RoutineStep>?> =
        combine(data.lessonProgress.records, data.lessonProgress.marks, data.activityProgress.totals) { records, marks, totals ->
            LessonProgress.done(records, marks).map { RoutineStep(RoutineKind.NamedLesson, it) }.toSet() +
                totals.readingsDone.map { RoutineStep(RoutineKind.NamedText, it) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val today: StateFlow<RoutineToday?> = data.routine.today

    /** The long-term goals with how far each one is. Without any, the whole history isn't gone through for them. */
    val goals: StateFlow<List<GoalProgress>> = data.settings.settings.map { it.routine.goals }.distinctUntilChanged().flatMapLatest { goals ->
        if (goals.isEmpty()) return@flatMapLatest flowOf(emptyList())
        combine(data.stats.overview(), data.routine.today.filterNotNull(), done.filterNotNull(), flow { emit(data.content.lessons().lessons) }) { o, today, done, lessons ->
            val lessonsDone = lessons.count { RoutineStep(RoutineKind.NamedLesson, it.id) in done }
            Routine(goals = goals).goalProgress(goalValues(o, lessonsDone, done.count { it.kind == RoutineKind.NamedText }, today.doneDays.size))
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // In the app's own scope, so that a change made just before leaving the page is saved.
    fun update(transform: (Settings) -> Settings) {
        data.scope.launch { data.settings.update(transform) }
    }

    fun routine(transform: (Routine) -> Routine) {
        data.scope.launch { change(transform) }
    }

    private suspend fun change(transform: (Routine) -> Routine) {
        if (week == null) data.routines.change(beside, transform) else data.courses.change(week.course, week.week, transform)
    }

    /** One more or one less of what [step] asks for. Reviews and new cards are the daily goal and new cards a day. */
    fun nudge(step: RoutineStep, up: Boolean) {
        val by = stepper(step.kind)
        when (step.kind) {
            RoutineKind.Reviews -> update { it.copy(dailyGoal = by.next(it.dailyGoal, up)) }
            RoutineKind.NewWords -> data.scope.launch {
                data.settings.update { it.withNewPerDay(by.next(it.newPerDay, up)) }
                if (!up) FewerNew.lowered(data.settings, data.study)
            }
            else -> item(step) { it.copy(target = by.next(it.target, up)) }
        }
    }

    private fun item(step: RoutineStep, change: (RoutineItem) -> RoutineItem) = routine { r -> r.copy(items = r.items.map { if (it.step == step) change(it) else it }) }

    fun nudge(goal: GoalKind, up: Boolean) = routine { r ->
        r.copy(goals = r.goals.map { if (it.kind == goal) it.copy(target = stepper(goal).next(it.target, up)) else it })
    }

    /** Adds [item] at the end, as it was set up. A lesson or text done already is one to do once more. */
    fun add(item: RoutineItem) {
        // The amount of flashcards is kept in the study settings, and a week leaves it to whoever uses it.
        val new = if (item.kind.linked) item.copy(target = item.kind.suggested) else item
        // Whoever uses a week has done other lessons than the one who writes it.
        if (week != null) return routine { it.withStep(new) }
        val again = item.step in done.value.orEmpty()
        data.scope.launch {
            when (item.kind) {
                RoutineKind.Reviews -> data.settings.update { it.copy(dailyGoal = item.target) }
                RoutineKind.NewWords -> setNewPerDay(item.target)
                else -> {}
            }
            data.routines.add(new.copy(again = again), beside)
        }
    }

    private suspend fun setNewPerDay(count: Int) {
        val fewer = count < data.settings.current().newPerDay
        data.settings.update { it.withNewPerDay(count) }
        if (fewer) FewerNew.lowered(data.settings, data.study)
    }

    /** Has the step [old] ask for [new] instead, in the same place, as often and on the same days. */
    fun replace(old: RoutineStep, new: RoutineStep) {
        val again = week == null && new in done.value.orEmpty()
        data.scope.launch {
            if (again) data.activityProgress.forgetToday(setOf(new))
            change { r -> r.copy(items = r.items.map { if (it.step == old) it.copy(of = new.of, again = again) else it }) }
        }
    }

    /** Takes [step] out, with a line that can put it back where it was. */
    fun remove(step: RoutineStep, notes: OpenNotes?) {
        data.scope.launch {
            var before = Routine()
            change { r -> r.copy(items = r.items.filterNot { it.step == step }).also { before = r } }
            val at = before.items.indexOfFirst { it.step == step }.takeIf { it >= 0 } ?: return@launch
            // With its days written out, as the days of the routine can be fewer without it.
            val removed = before.items[at].let { if (it.kind.named) it else it.copy(days = before.daysOf(it)) }
            notes?.say(Res.string.routine_step_removed) {
                // In a routine that was filled up meanwhile, another step would go for it.
                val putBack = { r: Routine -> if (r.items.size >= Routine.MAX_ITEMS || r.items.any { it.step == step }) r else r.copy(items = r.items.take(at) + removed + r.items.drop(at)) }
                if (week != null) return@say change(putBack)
                // Put first or paused meanwhile, it no longer has its number, and another routine can.
                val inUse = data.settings.current().routinesInUse
                val left = before.copy(items = before.items.filterNot { it.step == step })
                val now = inUse.firstOrNull { it.samePlanAs(left) } ?: inUse.firstOrNull { it.beside == beside && it.name == before.name } ?: return@say
                data.routines.change(now.beside, putBack)
            }
        }
    }

    /** Takes [goal] out. Gives the way to put it back where it was. */
    fun removeGoal(goal: LongGoal): () -> Unit {
        var at = 0
        routine { r -> r.copy(goals = r.goals.filterNot { it.kind == goal.kind }).also { at = r.goals.indexOfFirst { it.kind == goal.kind }.coerceAtLeast(0) } }
        return { routine { r -> if (r.goals.size >= Routine.MAX_GOALS || r.goals.any { it.kind == goal.kind }) r else r.copy(goals = r.goals.take(at) + goal + r.goals.drop(at)) } }
    }

    /** Takes [day] off the days of [step] or adds it. A step needs one, so the last stays. */
    fun toggleDay(step: RoutineStep, day: Int) = routine { r ->
        val item = r.items.firstOrNull { it.step == step } ?: return@routine r
        r.withDays(step, r.daysOf(item).toggled(day))
    }

    fun everyDay(step: RoutineStep) = routine { it.withDays(step, Routine.ALL_DAYS) }

    /** Asks for a lesson or text from the next [day] on, or right away without one. */
    fun startOn(step: RoutineStep, day: Int?) {
        if (week != null) return item(step) { it.copy(days = day?.let(::setOf)) }
        data.scope.launch { data.routines.startOn(step, day, beside) }
    }

    /** Whether a week asks for the lesson or text [step] also of someone who has done it. */
    fun again(step: RoutineStep, on: Boolean) = item(step) { it.copy(again = on) }

    /** Uses [week] of [kept] [beside] what is in use, or in its place. Without a choice it goes beside another routine and never takes its place. */
    fun useWeek(kept: KeptCourse, week: CourseWeek, notes: OpenNotes?, beside: Boolean? = null) {
        data.scope.launch {
            val joins = beside ?: data.settings.current().goesBeside(week.toUse(kept.course.name, kept.id))
            start(kept.id, kept.course.name, week, joins)?.let { back -> notes?.say(usedText(joins), back.fits, undo = back.undo) }
        }
    }

    private fun usedText(beside: Boolean) = if (beside) Res.string.routine_used_beside else Res.string.routine_used

    /** Stops using [routine] while the others go on. It says [said], with a way back. */
    fun pause(routine: Routine, notes: OpenNotes?, said: StringResource = Res.string.routine_paused) {
        data.scope.launch {
            val back = data.routines.wayBack(data.routines.pause(placeOf(routine)) ?: return@launch)
            notes?.say(said, back.fits) { back() }
        }
    }

    /** Has the steps of [routine] come before those of the others in use. */
    fun putFirst(routine: Routine) {
        data.scope.launch { data.routines.putFirst(placeOf(routine)) }
    }

    private suspend fun placeOf(routine: Routine) = data.settings.current().routinesInUse.indexOfFirst { it.beside == routine.beside && it.samePlanAs(routine) }

    /** Leaves the routine [id] in My routines and no longer offers it on Today. */
    fun notNow(id: String, notes: OpenNotes?) {
        data.scope.launch { data.courses.answerStart(id)?.let { notes?.say(Res.string.routine_kept_for_later, it) } }
    }

    private suspend fun start(id: String, name: String?, week: CourseWeek, beside: Boolean): Back? {
        val plan = week.toUse(name, id)
        val again = plan.items.filter { it.again }.mapTo(HashSet()) { it.step }
        val before = (if (beside) data.routines.useBeside(plan, again) else data.routines.use(plan, again)) ?: return null
        val back = data.routines.wayBack(before)
        val asked = data.courses.answerStart(id)
        return Back(back.fits) {
            back()
            asked?.invoke()
        }
    }

    /** What takes a change back while it [fits]. */
    private class Back(val fits: Flow<Boolean>, val undo: suspend () -> Unit)

    private suspend fun wayBack(before: Settings): Back = data.routines.wayBack(before).let { back -> Back(back.fits) { back() } }

    /** The plan for the first two weeks from [today] on, called [name], with what each week is [about]. */
    suspend fun firstWeeks(today: Long, name: String, about: List<String>): Course = withContext(Dispatchers.Default) { data.firstWeeks(today, name, about) }

    /** Keeps [course] with the [texts] it came with, in place of the one [onto], and uses the week [number] of it, [beside] what is in use or in its place. */
    fun useSent(course: Course, texts: Map<String, OwnText>, onto: String?, number: Int, notes: OpenNotes?, beside: Boolean = false) {
        data.scope.launch {
            val kept = data.courses.keep(course, texts, onto)
            // What came can have fewer steps than the week it is put into.
            val week = kept.course.week(number)
            val back = week?.let { start(kept.id, kept.course.name, it, beside) }
            notes?.say(if (back == null) Res.string.routine_saved else usedText(beside), back?.fits) {
                back?.undo?.invoke()
                kept.undo()
            }
        }
    }

    /** Keeps [course] as [useSent] does, and gives its ID. */
    suspend fun saveSent(course: Course, texts: Map<String, OwnText>, onto: String?, notes: OpenNotes?): String {
        // It is saved whole also when the page closes meanwhile.
        val kept = withContext(NonCancellable) { data.courses.keep(course, texts, onto) }
        notes?.say(Res.string.routine_saved) { kept.undo() }
        return kept.id
    }

    fun renameCourse(id: String, name: String) {
        data.scope.launch { data.courses.rename(id, name) }
    }

    fun describe(week: WeekOf, about: String) {
        data.scope.launch { data.courses.describe(week.course, week.week, about) }
    }

    /** Adds a week to the routine [id] after the week [after], a [copy] of that one or one without steps. Gives its number. */
    suspend fun addWeek(id: String, after: Int, copy: Boolean, notes: OpenNotes?): Int? =
        rearrange(id, notes, { Res.string.routine_week_added }) { it.adding(after, copy) }?.added

    /** Moves the week [number] of the routine [id] by as many places as [by] says. Gives where every week is now. */
    suspend fun moveWeek(id: String, number: Int, by: Int, notes: OpenNotes?): Map<Int, Int>? =
        rearrange(id, notes, { Res.string.routine_week_moved }) { it.moving(number, by) }?.numbers

    /** Takes the week [number] out of the routine [id], with a line that can put it back. */
    suspend fun removeWeek(id: String, number: Int, notes: OpenNotes?): Boolean {
        val day = today.value?.today ?: data.routine.now()?.today ?: return false
        return rearrange(id, notes, { own ->
            if (own.weekInUse(id)?.week == number) Res.string.routine_week_removed_used else Res.string.routine_week_removed
        }) { it.removing(number, day) } != null
    }

    /** The same for a page that closes with its week. */
    fun removeWeekLater(id: String, number: Int, notes: OpenNotes?) {
        data.scope.launch { removeWeek(id, number, notes) }
    }

    /** Has the routine [id] start on the Monday [day], or on none, with a line that can take it back. */
    fun startCourse(id: String, day: Long?, ofClass: Boolean, notes: OpenNotes?) {
        data.scope.launch { data.courses.start(id, day, ofClass)?.let { notes?.say(Res.string.routine_start_changed, it) } }
    }

    /** Saves [change] also when the page closes meanwhile, and returns once the pages show it. */
    private suspend fun rearrange(id: String, notes: OpenNotes?, said: (Settings) -> StringResource, change: (Course) -> ChangedWeeks?): ChangedWeeks? {
        val done = data.scope.async {
            val before = data.settings.current()
            data.courses.rearrange(id, change)?.also { notes?.say(said(before), it.undo) }?.weeks
        }.await() ?: return null
        withTimeoutOrNull(1_000) {
            courses.first { all -> all?.firstOrNull { it.id == id }?.course == done.course }
            val saved = data.settings.current().routinesInUse
            own.first { it?.routinesInUse == saved }
        }
        return done
    }

    fun deleteCourse(id: String, notes: OpenNotes?) {
        data.scope.launch {
            val undo = data.courses.delete(id)
            notes?.say(Res.string.routine_deleted) { undo() }
        }
    }

    /** [kept] as a message to send, the [whole] of it or one week, with the learner's own texts it asks for. */
    suspend fun message(kept: Course, whole: Boolean): Pair<String, List<OwnText>> = withContext(Dispatchers.Default) { data.courses.message(kept, whole) }

    /**
     * Uses [plan], with the [texts] that came with it, [beside] what is in use or in the place [at] among [Settings.routinesInUse].
     * A newer version of the one there [replaces] it, and one of a saved routine takes the place of that [older] one.
     */
    fun use(plan: Routine, again: Set<RoutineStep>, notes: OpenNotes?, texts: Map<RoutineStep, OwnText> = emptyMap(), replaces: Boolean = false, at: Int = 0, beside: Boolean = false, older: Routine? = null) = take(plan, texts, notes, usedText(beside)) { new ->
        (if (beside) data.routines.useBeside(new, again, older) else data.routines.use(new, again, replaces, at, older))?.let { wayBack(it) }
    }

    fun save(plan: Routine, notes: OpenNotes?, texts: Map<RoutineStep, OwnText> = emptyMap(), older: Routine? = null) = take(plan, texts, notes, Res.string.routine_saved) { new ->
        val before = data.settings.current()
        if (!data.routines.save(new, older)) null else if (older != null) wayBack(before) else Back(flowOf(true)) { data.routines.delete(new) }
    }

    private fun take(plan: Routine, texts: Map<RoutineStep, OwnText>, notes: OpenNotes?, said: StringResource, change: suspend (Routine) -> Back?) {
        data.scope.launch {
            var fits: Flow<Boolean>? = null
            data.texts.addWith(plan, texts) { new -> change(new)?.also { fits = it.fits }?.undo }?.let { undo -> notes?.say(said, fits, undo = undo) }
        }
    }

    fun rename(saved: Routine, name: String) {
        data.scope.launch { data.routines.rename(saved, name) }
    }

    /** Calls [used], a routine in use, by another [name]. */
    fun renameInUse(used: Routine, name: String) {
        data.scope.launch { data.routines.change(used.beside) { it.copy(name = name) } }
    }

    fun delete(saved: Routine, notes: OpenNotes?) {
        data.scope.launch {
            val undo = data.routines.delete(saved)
            notes?.say(Res.string.routine_deleted) { undo() }
        }
    }

    fun addAll(plan: Routine, again: Set<RoutineStep>, notes: OpenNotes?, texts: Map<RoutineStep, OwnText> = emptyMap()) = take(plan, texts, notes, Res.string.routine_added) { new ->
        wayBack(data.routines.add(new, again))
    }

    /** Goes on without the lessons and texts that are done, with a line that can put them back. */
    fun carryOn(notes: OpenNotes?) {
        data.scope.launch {
            val before = data.settings.current()
            data.routines.carryOn(done.value.orEmpty(), beside)
            val back = wayBack(before)
            notes?.say(Res.string.routine_carried_on, back.fits, undo = back.undo)
        }
    }

    /** What [text] holds, with its steps under their current IDs, and the texts that came with it. */
    suspend fun read(text: String): GotRoutine = withContext(Dispatchers.Default) {
        val read = readCode(text)
        if (read == SharedRoutine.InWeeks) data.courses.arriving(text)?.let { return@withContext GotRoutine(read, course = it) }
        if (read !is SharedRoutine.Read) return@withContext GotRoutine(read)
        val arriving = data.texts.arriving(read.routine, text)
        GotRoutine(read.copy(routine = arriving.routine), arriving.texts, arriving.missing)
    }

    private suspend fun readCode(text: String): SharedRoutine = when (val read = RoutineCode.read(text)) {
        is SharedRoutine.Read -> {
            // A name with a link isn't taken from a message, but the learner's own routine keeps it, and the week it is.
            val own = data.settings.current().savedRoutines.firstOrNull { RoutineCode.write(it) == text }
            read.copy(routine = read.routine.copy(name = own?.name ?: read.routine.name, course = own?.course, week = own?.week).withCurrentIds(data.content.idChanges()))
        }
        else -> read
    }
}

/** What a message held: the routine, the [texts] of someone else that it asks for, and how many of those are [missing]. One in weeks is a [course]. */
class GotRoutine(val shared: SharedRoutine, val texts: Map<RoutineStep, OwnText> = emptyMap(), val missing: Int = 0, val course: ArrivingCourse? = null)

@Composable
internal fun routineViewModel(week: WeekOf? = null, beside: Int? = null): RoutineViewModel =
    if (week == null) appViewModel(key = beside?.let { "beside-$it" }) { RoutineViewModel(it, beside = beside) } else appViewModel(key = "week-${week.week}-${week.course}") { RoutineViewModel(it, week) }

/** How far each kind of long-term goal is. */
internal fun goalValues(o: Overview, lessonsDone: Int, textsRead: Int, routineDays: Int): Map<GoalKind, Int> = mapOf(
    GoalKind.CardsLearned to listOf(Maturity.Young, Maturity.Mature, Maturity.Mastered, Maturity.Shaky).sumOf { o.counts[it] ?: 0 },
    GoalKind.StreakDays to o.streak.current,
    GoalKind.Lessons to lessonsDone,
    GoalKind.Readings to textsRead,
    GoalKind.Reviews to o.totalReviews,
    GoalKind.RoutineDays to routineDays,
    GoalKind.WordsKnown to o.wordsKnown,
)

/** How a number moves with − and +: its range, and by how much. */
internal data class Stepper(val min: Int, val max: Int, val by: Int) {
    fun next(value: Int, up: Boolean): Int = when {
        up -> if (value >= max) value else (value + by).coerceAtMost(max)
        else -> if (value <= min) value else (value - by).coerceAtLeast(min)
    }
}

internal fun stepper(kind: RoutineKind) = when (kind) {
    RoutineKind.NewWords -> Stepper(0, 60, 5)
    RoutineKind.Reviews, RoutineKind.LeOuLa, RoutineKind.Conjugation -> Stepper(5, 200, 5)
    RoutineKind.SmallWords, RoutineKind.WhichTense, RoutineKind.Expressions, RoutineKind.Constructions, RoutineKind.LinkingWords, RoutineKind.Topic -> Stepper(5, 100, 5)
    RoutineKind.Lessons, RoutineKind.Readings, RoutineKind.Culture, RoutineKind.Mistakes, RoutineKind.Situations -> Stepper(1, 10, 1)
    RoutineKind.NamedLesson, RoutineKind.NamedText -> Stepper(1, 1, 1)
}

internal fun stepper(kind: GoalKind) = when (kind) {
    GoalKind.CardsLearned, GoalKind.WordsKnown -> Stepper(100, 20_000, 100)
    GoalKind.StreakDays -> Stepper(5, 365, 5)
    GoalKind.Lessons, GoalKind.Readings -> Stepper(5, 200, 5)
    GoalKind.Reviews -> Stepper(1_000, 200_000, 1_000)
    GoalKind.RoutineDays -> Stepper(10, 365, 10)
}
