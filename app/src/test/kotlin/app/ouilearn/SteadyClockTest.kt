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

package app.ouilearn

import android.app.Application
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.runtime.withFrameNanos
import java.time.Duration
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class SteadyClockTest {
    /** How far the clock moves on, in milliseconds, for frames that come this many milliseconds after each other. */
    private fun steps(vararg waits: Int): List<Long> {
        var now = 1_000_000_000L
        val clock = SteadyClock(object : MonotonicFrameClock {
            override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R = onFrame(now)
        })
        return runBlocking {
            var last = clock.withFrameNanos { it }
            waits.map { wait ->
                now += wait * 1_000_000L
                val time = clock.withFrameNanos { it }
                assertEquals("another animation in the same frame", time, clock.withFrameNanos { it })
                ((time - last) / 1_000_000).also { last = time }
            }
        }
    }

    @Test
    fun framesInTimeCountInFull() = assertEquals(listOf(8L, 8L, 17L, 17L), steps(8, 8, 17, 17))

    @Test
    fun aLateFrameCountsAsOne() = assertEquals(listOf(8L, 16L, 16L, 8L), steps(8, 200, 33, 8))

    @Test
    fun aPhoneThatIsAlwaysLateGetsTheRealTime() {
        val late = IntArray(10) { 50 }
        assertEquals(listOf(8L) + List(8) { 16L } + listOf(50L, 50L), steps(8, *late))
        assertEquals("once it has caught up", listOf(8L, 16L), steps(8, *late, 8, 50).takeLast(2))
    }

    @Test
    fun theWindowsUseIt() {
        steadyAnimations()
        var passed = Long.MAX_VALUE
        Robolectric.buildActivity(ComponentActivity::class.java).setup().get().setContent {
            LaunchedEffect(Unit) {
                val first = withFrameNanos { it }
                ShadowSystemClock.advanceBy(Duration.ofMillis(300))
                passed = withFrameNanos { it } - first
            }
        }
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
        assertTrue("$passed", passed in 1..20_000_000L)
    }
}
