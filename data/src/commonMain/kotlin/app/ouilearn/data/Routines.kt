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
import app.ouilearn.core.routine.RoutineStep

/**
 * Changes from one routine to another, as one save each. Only the name, steps, and days change: the
 * learner's goals, reminders, level, daily goal, and new words a day stay, and so do the days already
 * done. The routine that was in use is kept, to go back to.
 */
class Routines(private val settings: SettingsRepository, private val activity: ActivityProgress) {
    /** Uses [plan] from now on. The lessons and texts in [again] are done already, and are to be done once more. */
    suspend fun use(plan: Routine, again: Set<RoutineStep> = emptySet()) {
        val new = plan.asking(again)
        settings.update { it.usingRoutine(new) }
    }

    /** Puts the steps of [plan] that the routine doesn't have after its own. */
    suspend fun add(plan: Routine, again: Set<RoutineStep> = emptySet()) {
        val new = plan.asking(again)
        settings.update { it.copy(routine = it.routine.plusSteps(new)) }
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
    if (routine.enabled && routine.samePlanAs(plan)) return copy(routine = routine.using(plan))
    return copy(routine = routine.using(plan), savedRoutines = listOf(routine.plan()))
}
