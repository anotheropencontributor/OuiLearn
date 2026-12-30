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

/**
 * Changes from one routine to another, as one save each. Only the name, steps, and days change: the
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
     * newer version of it, so the old one isn't kept.
     */
    suspend fun use(plan: Routine, again: Set<RoutineStep> = emptySet(), replaces: Boolean = false): Settings? {
        val before = settings.current()
        val held = replaces || isHeld(before.routine)
        if (!before.hasRoomToUse(plan, held)) return null
        val new = plan.asking(again, before)
        settings.update { it.usingRoutine(new, held) ?: it }
        return before
    }

    /** Whether [routine] is a week of a course as it is there, so that nothing is lost when another takes its place. */
    suspend fun isHeld(routine: Routine): Boolean = weekOf(routine)?.has(routine) == true

    /** Keeps [plan] besides the routine in use. False when there is no room for it. */
    suspend fun save(plan: Routine): Boolean {
        settings.update { it.savingRoutine(plan) }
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
                if (now.size >= Routine.MAX_SAVED || now.any { it.samePlanAs(plan) }) s else s.copy(savedRoutines = now.take(at) + before[at] + now.drop(at))
            }
        }
    }

    /**
     * Puts the steps of [plan] that the routine doesn't have after its own. A lesson or text in [again]
     * that it has already is asked for once more too. Returns the settings before, for [undo].
     */
    suspend fun add(plan: Routine, again: Set<RoutineStep> = emptySet()): Settings {
        val before = settings.current()
        val new = plan.asking(again, before)
        settings.update { s ->
            val all = s.routine.plusSteps(new)
            s.copy(routine = all.copy(enabled = true, items = all.items.map { if (it.step in again) it.copy(again = true) else it }))
        }
        return before
    }

    /** Adds one step at the end, from the routine's own page. A routine that is turned off stays off. */
    suspend fun add(step: RoutineStep, again: Boolean) {
        if (again) activity.forgetToday(setOf(step))
        settings.update { it.copy(routine = it.routine.plusSteps(Routine(days = it.routine.days, items = listOf(RoutineItem(step.kind, of = step.of, again = again))))) }
    }

    /** Puts the routine and those kept besides it back to what they were in [before]. */
    suspend fun undo(before: Settings) = settings.update {
        it.copy(routine = it.routine.using(before.routine).copy(enabled = before.routine.enabled), savedRoutines = before.savedRoutines)
    }

    /** Takes the lessons and texts in [done] out of the routine, which goes on with the rest. */
    suspend fun carryOn(done: Set<RoutineStep>) = settings.update { s ->
        s.copy(routine = s.routine.copy(items = s.routine.items.filterNot { it.kind.named && it.step in done }))
    }

    /** Asks for the lesson or text [step] from the next [isoDay] on, or at once without one. */
    suspend fun startOn(step: RoutineStep, isoDay: Int?) {
        val today = today(settings.current())
        settings.update { s -> s.copy(routine = s.routine.copy(items = s.routine.items.map { if (it.step == step && it.kind.named) it.startingOn(isoDay, today) else it })) }
    }

    private fun today(s: Settings): Long = StudyDay(s.dayStartHour).dayNumber(clock())

    private fun Routine.asking(again: Set<RoutineStep>, s: Settings): Routine {
        // What a saved one still asks for can have been done today, while another was in use.
        val left = (s.savedRoutines + s.routine).firstOrNull { it.samePlanAs(this) }?.items.orEmpty().associateBy { it.step }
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
 */
internal fun Settings.usingRoutine(plan: Routine, held: Boolean = false): Settings? {
    if (routine.enabled && routine.samePlanAs(plan)) return copy(routine = routine.using(plan))
    val leaves = held || routine.items.isEmpty() || routine.samePlanAs(plan)
    val others = savedRoutines.filterNot {
        it.samePlanAs(plan) || it.samePlanAs(routine) || (!leaves && it.course != null && it.course == routine.course && plan.course == routine.course)
    }
    val saved = if (leaves) others else listOf(routine.plan()) + others
    if (saved.size > Routine.MAX_SAVED) return null
    return copy(routine = routine.using(plan), savedRoutines = saved)
}

/** Whether [plan] can take the place of the routine in use, which is kept too unless its course holds it. */
fun Settings.hasRoomToUse(plan: Routine, held: Boolean = false): Boolean = usingRoutine(plan, held) != null

/** These settings with [plan] first among the saved routines, unless it is there or there is no room. */
internal fun Settings.savingRoutine(plan: Routine): Settings =
    if (savedRoutines.size >= Routine.MAX_SAVED || savedRoutines.any { it.samePlanAs(plan) }) this
    else copy(savedRoutines = listOf(plan.sanitized().plan()) + savedRoutines)
