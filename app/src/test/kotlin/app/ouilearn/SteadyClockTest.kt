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

    /** A quarter of a second of ordinary frames, and what the clock does after them. */
    private fun afterACalm(vararg waits: Int): List<Long> = steps(*IntArray(25) { 10 }, *waits).drop(25)

    @Test
    fun framesInTimeCountInFull() = assertEquals(listOf(8L, 8L, 17L, 17L), steps(8, 8, 17, 17))

    @Test
    fun whatStartsWaitsForTheLateFrames() = assertEquals(listOf(0L, 0L, 0L, 8L, 8L), afterACalm(300, 120, 40, 8, 8))

    @Test
    fun aLateFrameCountsAsOneAfterHalfASecondOfWaiting() {
        val waiting = IntArray(5) { 100 }
        assertEquals(List(5) { 0L } + listOf(16L, 8L, 16L), afterACalm(*waiting, 60, 8, 60))
        assertEquals("after a calm", 0L, afterACalm(*waiting, 60, *IntArray(25) { 8 }, 60).last())
        assertEquals("after a rest", 0L, afterACalm(*waiting, 60, 8, 3_000).last())
    }

    @Test
    fun aPhoneThatIsAlwaysLateGetsTheRealTime() {
        val late = IntArray(10) { 100 }
        assertEquals(List(5) { 0L } + List(3) { 16L } + listOf(100L, 100L), afterACalm(*late))
        assertEquals("once it has caught up", listOf(8L, 16L), afterACalm(*late, 8, 50).takeLast(2))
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
        assertTrue("$passed", passed in 0..20_000_000L)
    }
}
