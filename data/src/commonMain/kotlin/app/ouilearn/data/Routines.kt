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

import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineItem
import app.ouilearn.core.routine.RoutineStep

/**
 * Changes from one routine to another, as one save each. Only the name, steps, and days change: the
 * learner's goals, reminders, level, daily goal, and new words a day stay, and so do the days already
 * done. The routine that was in use is kept, to go back to.
 */
class Routines(private val settings: SettingsRepository, private val activity: ActivityProgress) {
    /**
     * Uses [plan] from now on. The lessons and texts in [again] are done already, and are to be done
     * once more. Returns the settings before, for [undo].
     */
    suspend fun use(plan: Routine, again: Set<RoutineStep> = emptySet()): Settings {
        val before = settings.current()
        val new = plan.asking(again)
        settings.update { it.usingRoutine(new) }
        return before
    }

    /** Goes back to [saved], one of the routines kept, as it was left. Returns the settings before, for [undo]. */
    suspend fun goBack(saved: Routine): Settings {
        val before = settings.current()
        settings.update { it.usingRoutine(saved) }
        return before
    }

    /**
     * Puts the steps of [plan] that the routine doesn't have after its own. A lesson or text in [again]
     * that it has already is asked for once more too. Returns the settings before, for [undo].
     */
    suspend fun add(plan: Routine, again: Set<RoutineStep> = emptySet()): Settings {
        val before = settings.current()
        val new = plan.asking(again)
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

    private fun Routine.asking(again: Set<RoutineStep>): Routine {
        activity.forgetToday(again)
        return copy(items = items.map { it.copy(again = it.step in again) })
    }
}

/** These settings with [plan] as the routine and the one before it kept. Saving this twice changes nothing more. */
internal fun Settings.usingRoutine(plan: Routine): Settings {
    // The same one, turned on again, or one with no steps is nothing to go back to.
    val keep = routine.items.isNotEmpty() && !routine.samePlanAs(plan)
    return copy(routine = routine.using(plan), savedRoutines = if (keep) listOf(routine.plan()) else savedRoutines)
}
