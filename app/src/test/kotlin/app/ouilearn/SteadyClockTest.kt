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
    /** How far the clock moves on, in nanoseconds, for frames that come this long after each other. */
    private fun nanos(waits: LongArray, reading: () -> Boolean = { false }): List<Long> {
        var now = 1_000_000_000L
        val clock = SteadyClock(
            object : MonotonicFrameClock {
                override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R = onFrame(now)
            },
            reading,
        )
        return runBlocking {
            var last = clock.withFrameNanos { it }
            waits.map { wait ->
                now += wait
                val time = clock.withFrameNanos { it }
                assertEquals("another animation in the same frame", time, clock.withFrameNanos { it })
                (time - last).also { last = time }
            }
        }
    }

    /** The same in milliseconds. */
    private fun steps(vararg waits: Int, reading: () -> Boolean = { false }): List<Long> =
        nanos(LongArray(waits.size) { waits[it] * 1_000_000L }, reading).map { it / 1_000_000 }

    /** A quarter of a second of ordinary frames, and what the clock does after them. */
    private fun afterACalm(vararg waits: Int): List<Long> = steps(*IntArray(25) { 10 }, *waits).drop(25)

    @Test
    fun framesInTimeCountInFull() = assertEquals(listOf(8L, 8L, 17L, 17L), steps(8, 8, 17, 17))

    @Test
    fun whatStartsWaitsForTheLateFrames() = assertEquals(listOf(0L, 0L, 0L, 8L, 8L), afterACalm(300, 120, 40, 8, 8))

    @Test
    fun whatIsOnItsWayDoesNotStopForALateFrame() {
        // At 120 Hz: a page is built, slides for a moment, and one frame comes late.
        assertEquals(listOf(0L, 0L, 8L, 8L, 8L, 8L, 8L, 8L), afterACalm(120, 40, 8, 8, 8, 8, 40, 8))
        assertEquals("still building", listOf(0L, 8L, 0L, 0L, 8L), afterACalm(120, 8, 60, 40, 8))
        assertEquals("the next page", 0L, afterACalm(120, 8, 8, 8, 8, 40, 8, 600, 80).last())
    }

    @Test
    fun aMissedFrameOfAFastScreenDoesNotLeap() {
        assertEquals("at 120 Hz", listOf(8L, 8L, 8L, 8L, 8L, 8L, 8L), steps(8, 8, 8, 16, 8, 24, 8))
        assertEquals("at 90 Hz", listOf(11L, 11L, 11L, 11L, 11L), steps(11, 11, 11, 22, 11))
        assertEquals("a screen that goes down to 60 Hz", listOf(8L, 8L, 8L, 8L, 8L, 17L, 17L), steps(8, 8, 8, 17, 17, 17, 17))
        assertEquals("one that keeps missing them", listOf(16L, 8L, 16L, 8L), steps(8, 8, 8, *IntArray(20) { if (it % 2 == 0) 16 else 8 }).takeLast(4))
    }

    /** Springs cut their time to whole milliseconds. */
    @Test
    fun aSpringTakesEvenSteps() {
        for ((rate, step) in listOf(60 to 17L, 90 to 11L, 120 to 8L, 144 to 7L)) {
            val waits = LongArray(200) { frame -> (frame + 1) * 1_000_000_000L / rate - frame * 1_000_000_000L / rate + if (frame % 2 == 0) 60_000 else -60_000 }
            val steps = nanos(waits).drop(3)
            assertEquals("$rate Hz", setOf(step * 1_000_000), steps.toSet())
        }
    }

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

    /** Whether a page is reading in each frame, the first of which only starts the clock. */
    private fun pageReads(vararg frames: Boolean): () -> Boolean {
        val left = ArrayDeque(listOf(false) + frames.toList())
        return { left.removeFirst() }
    }

    @Test
    fun aSlideWaitsForWhatThePageReads() =
        assertEquals(listOf(10L, 0L, 0L, 10L, 10L), steps(10, 10, 10, 10, 10, reading = pageReads(false, true, true, false, false)))

    @Test
    fun itWaitsNoLongerThanAThirdOfASecond() {
        val reads = BooleanArray(40) { true }
        assertEquals(List(30) { 0L } + List(10) { 10L }, steps(*IntArray(40) { 10 }, reading = pageReads(*reads)))
    }

    @Test
    fun theNextPageGetsTheWholeWait() {
        val reads = BooleanArray(40) { true } + false + BooleanArray(35) { true }
        assertEquals(List(30) { 0L } + List(5) { 10L }, steps(*IntArray(76) { 10 }, reading = pageReads(*reads)).takeLast(35))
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
