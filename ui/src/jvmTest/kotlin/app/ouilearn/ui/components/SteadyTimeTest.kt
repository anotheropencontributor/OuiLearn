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

package app.ouilearn.ui.components

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue

/** The time of a computer's animations. SteadyClockTest in the app has the rest, on a phone's screens. */
class SteadyTimeTest {
    private val time = SteadyTime(SteadyTime.SLOWEST_SCREEN, reading = { false }, opened = { 0 })
    private var real = 1_000_000_000L
    private var last = time.at(real)

    /** How far the animations go in a frame that comes after [wait], in milliseconds. */
    private fun step(wait: Double): Double {
        real += (wait * 1_000_000).toLong()
        val now = time.at(real)
        return ((now - last) / 1_000_000.0).also { last = now }
    }

    @Test
    fun everyScreenMovesAtItsOwnRate() {
        for (hertz in listOf(240, 165, 144, 120, 100, 75, 60, 50, 30)) {
            val frame = 1000.0 / hertz
            repeat(20) { step(frame) }
            // Nothing moved for a while, then something does.
            step(3_000.0)
            val steps = List(30) { step(frame) }
            assertTrue(steps.all { abs(it - frame) < 0.8 }, "$hertz Hz: $steps")
            assertTrue(steps.max() - steps.min() < 0.01, "$hertz Hz: $steps")
        }
    }

    @Test
    fun aLateFrameHoldsTheAnimationsOnEveryScreen() {
        for (hertz in listOf(165, 60, 30)) {
            val frame = 1000.0 / hertz
            repeat(20) { step(frame) }
            step(3_000.0)
            assertTrue(step(120.0) == 0.0, "$hertz Hz")
            assertTrue(abs(step(frame) - frame) < 0.8, "$hertz Hz")
        }
    }
}
