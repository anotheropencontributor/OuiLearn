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

import app.ouilearn.core.routine.CourseWeek
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineItem
import app.ouilearn.core.routine.RoutineStep
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * Changes from one routine to another, and to several at once, as one save each. Only the name, steps, and days change: the
 * learner's goals, reminders, level, daily goal, and new words a day stay, and so do the days already
 * done. The routine that was in use is kept, to go back to.
 */
class Routines(
    private val settings: SettingsRepository,
    private val activity: ActivityProgress,
    private val clock: () -> Long = ::nowMillis,
    /** The week that a routine is of, while the course it comes from is there. */
    private val weekOf: suspend (Routine) -> CourseWeek? = { null },
) {
    /**
     * Uses [plan] from now on, a new one or one of those saved, which is as it was left. The lessons
     * and texts in [again] are done already, and are to be done once more. Returns the settings before,
     * for [undo], or null when there is no room to keep the routine in use now. One that [replaces] it is a
     * newer version of it, so the old one isn't kept. [at] is the place among [Settings.routinesInUse] of the one
     * that it takes the place of. A course that is in use already goes on where it is. [older] is a saved
     * one that [plan] is a newer version of, and goes.
     */
    suspend fun use(plan: Routine, again: Set<RoutineStep> = emptySet(), replaces: Boolean = false, at: Int = 0, older: Routine? = null): Settings? {
        val before = settings.current()
        val place = before.placeOfCourse(plan) ?: at
        val held = replaces || isHeld(before.routinesInUse.getOrNull(place) ?: return null)
        if (!before.withoutSaved(older).hasRoomToUse(plan, held, place)) return null
        val new = plan.asking(again, before)
        settings.update { it.withoutSaved(older).usingRoutine(new, held, place) ?: it }
        return before
    }

    /** Uses [plan] from now on beside those in use, as [use] does in the place of one. Null when no more can be. */
    suspend fun useBeside(plan: Routine, again: Set<RoutineStep> = emptySet(), older: Routine? = null): Settings? {
        val before = settings.current()
        if (before.placeOfCourse(plan) != null) return use(plan, again)
        if (before.withoutSaved(older).usingBeside(plan) == null) return null
        val new = plan.asking(again, before)
        settings.update { it.withoutSaved(older).usingBeside(new) ?: it }
        return before
    }

    /**
     * Uses [plan], a week of a course, [beside] what is in use or in its place. What it has to be done once more is
     * asked for, unless it is the week in use already and the learner has done that.
     */
    suspend fun useWeek(plan: Routine, beside: Boolean): Settings? {
        val had = settings.current().weekInUse(plan.course)?.takeIf { it.week == plan.week }?.items.orEmpty().filterNot { it.again }.mapTo(HashSet()) { it.step }
        val asked = plan.copy(items = plan.items.map { if (it.step in had) it.copy(again = false) else it })
        val again = asked.items.filter { it.again }.mapTo(HashSet()) { it.step }
        return if (beside) useBeside(asked, again) else use(asked, again)
    }

    /** Stops using the routine at [at] among [Settings.routinesInUse], and saves it for later. The last one stays. Returns the settings before, for [undo]. */
    suspend fun pause(at: Int): Settings? {
        val before = settings.current()
        val held = isHeld(before.routinesInUse.getOrNull(at) ?: return null)
        if (before.pausing(at, held) == null) return null
        settings.update { it.pausing(at, held) ?: it }
        return before
    }

    /** Puts the routine at [at] among [Settings.routinesInUse] before the others, so that its steps come first. */
    suspend fun putFirst(at: Int) = settings.update { it.puttingFirst(at) }

    /** Changes the routine in use that has the number [beside], or the first one. */
    suspend fun change(beside: Int?, change: (Routine) -> Routine) = settings.update { it.changing(beside, change) }

    /** Whether [routine] is a week of a course as it is there, so that nothing is lost when another takes its place. */
    suspend fun isHeld(routine: Routine): Boolean = weekOf(routine)?.has(routine) == true

    /** Keeps [plan] besides the routine in use, in the place of the saved one it is a newer version of, if there is an [older] one. False when there is no room for it. */
    suspend fun save(plan: Routine, older: Routine? = null): Boolean {
        settings.update { it.withoutSaved(older).savingRoutine(plan) }
        return settings.current().savedRoutines.any { it.samePlanAs(plan) }
    }

    /**
     * Calls the saved routine [plan] by another [name]. A week of a course is then one of the learner's
     * own, and the next changed week doesn't take its place.
     */
    suspend fun rename(plan: Routine, name: String) = settings.update { s ->
        val named = plan.copy(name = name).sanitized().let { if (it.name == plan.name) it else it.copy(course = null, week = null) }
        if (s.savedRoutines.any { it.samePlanAs(named) }) s
        else s.copy(savedRoutines = s.savedRoutines.map { if (it.samePlanAs(plan)) it.copy(name = named.name, course = named.course, week = named.week) else it })
    }

    /** Takes [plan] from the saved routines. Returns what puts it back where it was, if there is still room. */
    suspend fun delete(plan: Routine): suspend () -> Unit {
        val before = settings.current().savedRoutines
        val at = before.indexOfFirst { it.samePlanAs(plan) }
        if (at < 0) return {}
        settings.update { s -> s.copy(savedRoutines = s.savedRoutines.filterNot { it.samePlanAs(plan) }) }
        return {
            settings.update { s ->
                val now = s.savedRoutines
                if (now.size + s.besideRoutines.size >= Routine.MAX_SAVED || now.any { it.samePlanAs(plan) }) s else s.copy(savedRoutines = now.take(at) + before[at] + now.drop(at))
            }
        }
    }

    /**
     * Puts the steps of [plan] that the learner's own routine ([Settings.ownRoutine]) doesn't have after its own. A lesson or text in [again]
     * that it has already is asked for once more too. Returns the settings before, for [undo].
     */
    suspend fun add(plan: Routine, again: Set<RoutineStep> = emptySet()): Settings {
        val before = settings.current()
        val new = plan.asking(again, before)
        settings.update { s ->
            s.changing(s.ownRoutine.beside) { own ->
                val all = own.plusSteps(new)
                all.copy(items = all.items.map { if (it.step in again) it.copy(again = true) else it })
            }.let { it.copy(routine = it.routine.copy(enabled = true)) }
        }
        return before
    }

    /** Adds one step at the end, from the routine's own page. A lesson or text with a day waits for the next one. A routine that is turned off stays off. */
    suspend fun add(item: RoutineItem, beside: Int? = null) {
        if (item.again) activity.forgetToday(setOf(item.step))
        val new = if (item.kind.named) item.startingOn(item.days?.singleOrNull(), today(settings.current())) else item
        change(beside) { it.withStep(new) }
    }

    /** Puts the routine and those kept besides it back to what they were in [before] a change. What was done to them since it gave [after] stays. */
    suspend fun undo(before: Settings, after: Settings? = null) = settings.update { it.takingBack(before, after ?: it) }

    /** What [undo]es a change that was just made to the settings [before]. */
    suspend fun wayBack(before: Settings): WayBack {
        val after = settings.current()
        return WayBack(settings.settings.map { it.isAsLeftBy(before, after) }.distinctUntilChanged()) { undo(before, after) }
    }

    /** Takes a change back. Once it no longer [fits], it would take back a later change to the same routine too. */
    class WayBack internal constructor(val fits: Flow<Boolean>, private val undo: suspend () -> Unit) {
        suspend operator fun invoke() = undo()
    }

    /** Takes the lessons and texts in [done] out of the routine, which goes on with the rest. */
    suspend fun carryOn(done: Set<RoutineStep>, beside: Int? = null) = change(beside) { r -> r.copy(items = r.items.filterNot { it.kind.named && it.step in done }) }

    /** Asks for the lesson or text [step] from the next [isoDay] on, or at once without one. */
    suspend fun startOn(step: RoutineStep, isoDay: Int?, beside: Int? = null) {
        val today = today(settings.current())
        change(beside) { r -> r.copy(items = r.items.map { if (it.step == step && it.kind.named) it.startingOn(isoDay, today) else it }) }
    }

    private fun today(s: Settings): Long = StudyDay(s.dayStartHour).dayNumber(clock())

    private fun Routine.asking(again: Set<RoutineStep>, s: Settings): Routine {
        // What a saved one still asks for can have been done today, while another was in use.
        val left = (s.savedRoutines + s.routinesInUse).firstOrNull { it.samePlanAs(this) }?.items.orEmpty().associateBy { it.step }
        activity.forgetToday(again.filterNotTo(HashSet()) { left[it]?.again == true })
        val today = today(s)
        return copy(items = items.map { it.resumedOn(today, left[it.step], ofCourse = course != null).copy(again = it.again || it.step in again) })
    }
}

/**
 * These settings with [plan] as the routine, and the one before it first among the saved ones, where
 * [plan] isn't any more. Null when that makes too many. Saving this twice changes nothing more.
 *
 * The one before isn't saved when it is [held] by the course it is a week of. A week that the learner
 * changed is, but only the last of a course, or a course would fill the saved routines.
 *
 * With several in use, [plan] takes the place of the one [at] this place among them.
 */
internal fun Settings.usingRoutine(plan: Routine, held: Boolean = false, at: Int = 0): Settings? {
    val old = routinesInUse.getOrNull(at) ?: return null
    if (routinesInUse.withIndex().any { (i, it) -> i != at && it.samePlanAs(plan) }) return null
    if (routine.enabled && old.samePlanAs(plan)) return replacing(at, plan)
    val leaves = held || old.items.isEmpty() || old.samePlanAs(plan)
    val others = savedRoutines.filterNot {
        it.samePlanAs(plan) || it.samePlanAs(old) || (!leaves && it.course != null && it.course == old.course && plan.course == old.course)
    }
    val saved = if (leaves) others else listOf(old.plan()) + others
    if (saved.size + besideRoutines.size > Routine.MAX_SAVED) return null
    return replacing(at, plan).copy(savedRoutines = saved)
}

/** These settings with [plan] in the place [at] among [Settings.routinesInUse]. Using one switches them all on. */
private fun Settings.replacing(at: Int, plan: Routine): Settings =
    if (at == 0) copy(routine = routine.using(plan))
    else copy(routine = routine.copy(enabled = true), besideRoutines = besideRoutines.mapIndexed { i, old -> if (i == at - 1) plan.plan().copy(beside = old.beside) else old })

/** These settings with [plan] in use after the others, or null when as many are as can be, it is one of them, or there is no room to keep it. */
fun Settings.usingBeside(plan: Routine): Settings? {
    if (routinesInUse.size >= Routine.MAX_IN_USE || routinesInUse.any { it.samePlanAs(plan) }) return null
    val saved = savedRoutines.filterNot { it.samePlanAs(plan) }
    if (saved.size + besideRoutines.size >= Routine.MAX_SAVED) return null
    return copy(routine = routine.copy(enabled = true), besideRoutines = besideRoutines + plan.sanitized().plan().copy(beside = freeNumber), savedRoutines = saved)
}

/** The number that the next routine gets beside the others in use. */
val Settings.freeNumber: Int get() = (1..Routine.MAX_IN_USE).first { n -> besideRoutines.none { it.beside == n } }

/** These settings without the routine [at] this place among those in use. It is the first of the saved ones then, unless it is [held] by its course. The only one in use stays. */
internal fun Settings.pausing(at: Int, held: Boolean = false): Settings? {
    val old = routinesInUse.getOrNull(at)?.takeIf { besideRoutines.isNotEmpty() } ?: return null
    val saved = if (held || old.items.isEmpty()) savedRoutines else listOf(old.plan()) + savedRoutines.filterNot { it.samePlanAs(old) }
    return if (at == 0) copy(routine = routine.using(besideRoutines.first()).copy(enabled = routine.enabled), besideRoutines = besideRoutines.drop(1), savedRoutines = saved)
    else copy(besideRoutines = besideRoutines.filterIndexed { i, _ -> i != at - 1 }, savedRoutines = saved)
}

/** These settings with the routine [at] this place before the others in use. The goals and the switches are for all of them, and stay. */
internal fun Settings.puttingFirst(at: Int): Settings {
    val new = besideRoutines.getOrNull(at - 1) ?: return this
    return copy(routine = routine.using(new).copy(enabled = routine.enabled), besideRoutines = listOf(routine.plan().copy(beside = new.beside)) + (besideRoutines - new))
}

/**
 * These settings with the routines as they were [before] a change that gave [after]. What the learner did since
 * to a routine that the change left alone stays: its steps, its days, or its name.
 */
internal fun Settings.takingBack(before: Settings, after: Settings): Settings {
    val nowIs = routinesInUse.sameAs(after.routinesInUse)
    fun sinceThen(old: Routine): Routine {
        val left = after.routinesInUse.indexOfFirst { it.samePlanAs(old) }.takeIf { it >= 0 } ?: return old
        return nowIs[left]?.takeIf { it.plan() != after.routinesInUse[left].plan() } ?: old
    }
    val inUse = before.routinesInUse.map(::sinceThen).let { now -> if (now.distinctBy { it.name to it.plan().items }.size == now.size) now else before.routinesInUse }
    return copy(
        routine = routine.using(inUse.first()).copy(enabled = if (routine.enabled == after.routine.enabled) before.routine.enabled else routine.enabled),
        besideRoutines = inUse.drop(1).mapIndexed { i, now -> now.plan().copy(beside = before.besideRoutines[i].beside) },
        savedRoutines = before.savedRoutines.map { old ->
            val at = after.savedRoutines.indexOfFirst { it.samePlanAs(old) }
            savedRoutines.getOrNull(at)?.takeIf { savedRoutines.size == after.savedRoutines.size && it.items == old.items } ?: old
        },
    )
}

/** Whether the routines that a change of [before] to [after] put in use or altered are still as it left them. */
internal fun Settings.isAsLeftBy(before: Settings, after: Settings): Boolean {
    val left = after.routinesInUse.map { it.plan() } - before.routinesInUse.map { it.plan() }.toSet()
    return routinesInUse.map { it.plan() }.containsAll(left)
}

/**
 * What each routine [then] in use is among these now, by its place. Putting one first gives another its number, so
 * those that are as they were are found before one that was changed, which has kept its name or its steps.
 */
private fun List<Routine>.sameAs(then: List<Routine>): Map<Int, Routine> {
    val rest = toMutableList()
    val found = HashMap<Int, Routine>()
    fun find(same: (Routine, Routine) -> Boolean) = then.forEachIndexed { at, old ->
        if (at !in found) rest.indexOfFirst { same(old, it) }.takeIf { it >= 0 }?.let { found[at] = rest.removeAt(it) }
    }
    fun alike(old: Routine, now: Routine) = old.course == now.course && (old.name == now.name || old.items == now.items)
    find { old, now -> old.course == now.course && old.samePlanAs(now) }
    find { old, now -> old.beside == now.beside && alike(old, now) }
    find(::alike)
    return found
}

/** These settings with each routine in use changed. */
internal fun Settings.changingInUse(change: (Routine) -> Routine): Settings =
    copy(routine = change(routine), besideRoutines = besideRoutines.map { change(it).copy(beside = it.beside) })

/** These settings with the routine in use changed that has the number [beside], or the first one without a number. Its goals and switches are those of the first. */
internal fun Settings.changing(beside: Int?, change: (Routine) -> Routine): Settings {
    if (beside == null) return copy(routine = change(routine))
    val new = change(usedAs(beside) ?: return this)
    return copy(
        routine = routine.copy(enabled = new.enabled, goals = new.goals, remindOnRoutineDaysOnly = new.remindOnRoutineDaysOnly, confetti = new.confetti),
        besideRoutines = besideRoutines.map { if (it.beside == beside) new.plan().copy(beside = beside) else it },
    )
}

/** The routine in use that has the number [beside], or the first one without a number, with the goals and switches they share. */
fun Settings.usedAs(beside: Int?): Routine? =
    if (beside == null) routine else besideRoutines.firstOrNull { it.beside == beside }?.let { routine.using(it).copy(enabled = routine.enabled, beside = beside) }

/** Where among those in use the course is that [plan] is a week of. It is in use once at most. */
internal fun Settings.placeOfCourse(plan: Routine): Int? = plan.course?.let { course -> routinesInUse.indexOfFirst { it.course == course } }?.takeIf { it >= 0 }

/** The routine that the learner's own steps go into: the first one in use that isn't a week of a course, or else the first. */
val Settings.ownRoutine: Routine get() = routinesInUse.own

/** The one of these routines in use that is [ownRoutine]. */
val List<Routine>.own: Routine get() = firstOrNull { it.course == null } ?: first()

/** The routine whose place [plan] takes: the week in use of the same course, or else the first one. */
fun Settings.replacedBy(plan: Routine): Routine = routinesInUse[placeOfCourse(plan) ?: 0]

/** The routine in use that is a week of the course [id]. */
fun Settings.weekInUse(id: String?): Routine? = id?.let { routinesInUse.firstOrNull { it.course == id } }

/** Whether the learner has something else in use that [plan] can go beside. Flashcards alone are no routine to keep. */
fun Settings.goesBeside(plan: Routine): Boolean =
    placeOfCourse(plan) == null && routinesInUse.none { it.samePlanAs(plan) } && (besideRoutines.isNotEmpty() || routine.enabled && !routine.onlyFlashcards)

/** Whether [plan] can take the place of the routine in use, which is kept too unless its course holds it. */
fun Settings.hasRoomToUse(plan: Routine, held: Boolean = false, at: Int = 0): Boolean = usingRoutine(plan, held, placeOfCourse(plan) ?: at) != null

/** These settings without [routine] among the saved ones. */
private fun Settings.withoutSaved(routine: Routine?): Settings =
    if (routine == null) this else copy(savedRoutines = savedRoutines.filterNot { it.samePlanAs(routine) })

/** These settings with [plan] first among the saved routines, unless it is there or there is no room. */
internal fun Settings.savingRoutine(plan: Routine): Settings =
    if (savedRoutines.size + besideRoutines.size >= Routine.MAX_SAVED || savedRoutines.any { it.samePlanAs(plan) }) this
    else copy(savedRoutines = listOf(plan.sanitized().plan()) + savedRoutines)
