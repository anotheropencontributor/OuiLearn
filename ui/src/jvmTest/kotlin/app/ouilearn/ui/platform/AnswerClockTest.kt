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

package app.ouilearn.ui.platform

import app.ouilearn.data.appClock
import kotlin.time.Clock
import kotlin.time.Instant
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

class AnswerClockTest {
    private var millis = 1_000_000L
    private val clock = AnswerClock()

    init {
        appClock = object : Clock {
            override fun now() = Instant.fromEpochMilliseconds(millis)
        }
    }

    @After
    fun reset() {
        appClock = Clock.System
    }

    /** How long an answer took, with what [happens] between the card and the answer. */
    private fun timed(happens: () -> Unit): Long {
        val shown = clock.now()
        happens()
        return clock.now() - shown
    }

    @Test
    fun onlyTheTimeOnScreenCounts() {
        assertEquals(7_000L, timed { millis += 7_000 })
        val answer = timed {
            millis += 3_000
            clock.stop()
            millis += 3_600_000
            // Told twice, as when a window is minimised and then goes to the tray.
            clock.stop()
            millis += 1_000
            clock.goOn()
            clock.goOn()
            millis += 2_000
        }
        assertEquals(5_000L, answer)
        // The next card is timed as ever.
        assertEquals(4_000L, timed { millis += 4_000 })
    }

    @Test
    fun aCardThatComesUpInTheBackgroundIsTimedFromTheReturn() {
        clock.stop()
        val answer = timed {
            millis += 60_000
            clock.goOn()
            millis += 2_000
        }
        assertEquals(2_000L, answer)
    }

    @Test
    fun aClockSetBackMeanwhileChangesNothing() {
        val answer = timed {
            millis += 3_000
            clock.stop()
            millis -= 86_400_000
            clock.goOn()
            millis += 2_000
        }
        assertEquals(5_000L, answer)
    }
}
