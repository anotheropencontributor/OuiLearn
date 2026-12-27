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

package app.ouilearn.ui.stats

import app.ouilearn.core.routine.RoutineItem
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.routine.ItemStatus
import kotlin.test.Test
import kotlin.test.assertEquals

class ShownStepsTest {
    private val kinds = listOf(RoutineKind.Reviews, RoutineKind.LeOuLa, RoutineKind.Conjugation, RoutineKind.Lessons, RoutineKind.Readings, RoutineKind.Mistakes, RoutineKind.Situations)

    private fun shown(count: Int, vararg done: RoutineKind) =
        shownSteps(kinds.take(count).map { ItemStatus(RoutineItem(it, 5), if (it in done) 5 else 0) }).map { it.item.kind }

    @Test
    fun allStepsShowInOrderUnlessThreeOrMoreWouldBeLeftOut() {
        assertEquals(kinds.take(4), shown(4, RoutineKind.Reviews))
        assertEquals(kinds.take(6), shown(6, RoutineKind.Reviews))
    }

    @Test
    fun stepsStillToDoComeBeforeDoneOnesInALongRoutine() {
        assertEquals(kinds.take(4), shown(7))
        assertEquals(kinds.drop(3), shown(7, *kinds.take(3).toTypedArray()))
        // The one done step that is left room keeps its place.
        assertEquals(listOf(RoutineKind.Reviews) + kinds.drop(4), shown(7, *kinds.take(4).toTypedArray()))
    }
}
