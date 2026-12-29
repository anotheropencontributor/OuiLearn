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
import androidx.compose.animation.core.AnimationVector
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.animation.core.TwoWayConverter
import androidx.compose.animation.core.VectorizedFiniteAnimationSpec
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberTransition
import androidx.compose.runtime.AbstractApplier
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.Composition
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.withFrameNanos
import app.ouilearn.ui.components.SteadyTime
import app.ouilearn.ui.theme.screenSpring
import java.time.Duration
import kotlin.random.Random
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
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
    private fun nanos(waits: LongArray, reading: () -> Boolean = { false }, opened: (frame: Int) -> Int = { 0 }): List<Long> {
        var now = 1_000_000_000L
        var frame = 0
        val clock = SteadyClock(
            object : MonotonicFrameClock {
                override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R = onFrame(now)
            },
            SteadyTime(reading = reading) { opened(frame) },
        )
        return runBlocking {
            var last = clock.withFrameNanos { it }
            waits.map { wait ->
                now += wait
                frame++
                val time = clock.withFrameNanos { it }
                assertEquals("another animation in the same frame", time, clock.withFrameNanos { it })
                (time - last).also { last = time }
            }
        }
    }

    /** The same in milliseconds. */
    private fun steps(vararg waits: Int, reading: () -> Boolean = { false }, opened: (frame: Int) -> Int = { 0 }): List<Long> =
        nanos(LongArray(waits.size) { waits[it] * 1_000_000L }, reading, opened).map { it / 1_000_000 }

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
    fun aSlideIsOnItsWayUntilItEnds() {
        for ((frame, step) in listOf(8 to 8L, 11 to 11L, 17 to 17L)) for (after in listOf(4, 200 / frame + 1, 400 / frame)) {
            val waits = intArrayOf(800, 120, 40, *IntArray(after) { frame }, 40, frame)
            assertEquals("$after frames of $frame ms", listOf(step, step), steps(*waits, opened = { if (it > 1) 1 else 0 }).takeLast(2))
        }
        val later = intArrayOf(800, 120, 40, *IntArray(130) { 8 }, 40)
        assertEquals("what starts long after the page", 0L, steps(*later, opened = { if (it > 1) 1 else 0 }).last())
    }

    @Test
    fun lateFramesDoNotTeachTheRateOfTheScreen() =
        assertEquals(listOf(8L, 8L, 8L), steps(8, 8, 8, 40, 40, 40, 8, 16, 8).takeLast(3))

    @Test
    fun aMissedFrameOfAFastScreenDoesNotLeap() {
        assertEquals("at 120 Hz", listOf(8L, 8L, 8L, 8L, 8L, 8L, 8L), steps(8, 8, 8, 16, 8, 24, 8))
        assertEquals("at 90 Hz", listOf(11L, 11L, 11L, 11L, 11L), steps(11, 11, 11, 22, 11))
        assertEquals("a screen that goes down to 60 Hz", listOf(8L, 8L, 8L, 8L, 8L, 17L, 17L), steps(8, 8, 8, 17, 17, 17, 17))
        assertEquals("one that keeps missing them", listOf(16L, 8L, 16L, 8L), steps(8, 8, 8, *IntArray(20) { if (it % 2 == 0) 16 else 8 }).takeLast(4))
    }

    /** A button that is pressed moves before its page is there, and frames come in time while a page is reading. */
    @Test
    fun aPageIsBuiltBeforeItSlidesWhateverMovedBefore() {
        val press = IntArray(9) { 8 }
        assertEquals("a press", listOf(0L, 0L, 0L, 8L), steps(800, *press, 120, 40, 60, 8, opened = { if (it > 10) 1 else 0 }).takeLast(4))
        val reads = pageReads(false, *BooleanArray(6) { true }, false, false, false)
        assertEquals("a page that was reading", listOf(0L, 0L, 8L), steps(800, *IntArray(6) { 8 }, 60, 40, 8, reading = reads).takeLast(3))
    }

    /** Springs cut their time to whole milliseconds. */
    @Test
    fun aSpringTakesEvenSteps() {
        for ((rate, step) in listOf(60 to 17L, 75 to 13L, 90 to 11L, 120 to 8L, 144 to 7L, 165 to 6L, 240 to 4L)) {
            // Frames come up to a fifth of a millisecond early or late.
            val early = Random(rate)
            val waits = LongArray(200) { 1_000_000_000L / rate + early.nextLong(-200_000, 200_000) }
            assertEquals("$rate Hz", 1, nanos(waits).drop(3).toSet().size)
            assertEquals("$rate Hz", step, nanos(LongArray(200) { 1_000_000_000L / rate }).last() / 1_000_000)
        }
    }

    /** The navigation keeps how far a slide has come as a fraction of it, and works the time out from that again. */
    @Test
    fun aPageTakesEvenSteps() {
        for ((rate, step) in listOf(60 to 17, 75 to 13, 90 to 11, 120 to 8, 144 to 7, 165 to 6, 240 to 4)) {
            val times = playTimes(rate)
            assertTrue("$rate Hz: $times", times.size > rate / 4)
            assertEquals("$rate Hz: $times", setOf(step), times.zipWithNext { a, b -> b - a }.toSet())
        }
    }

    /** The milliseconds at which a spring of a page's slide is read, frame by frame. */
    private fun playTimes(rate: Int): List<Int> = runBlocking {
        val frames = BroadcastFrameClock()
        val clock = SteadyClock(frames, SteadyTime(reading = { false }))
        val recomposer = Recomposer(coroutineContext + clock)
        val running = launch(clock) { recomposer.runRecomposeAndApplyChanges() }
        val state = SeekableTransitionState(false)
        val read = mutableListOf<Int>()
        val composition = Composition(NoNodes, recomposer)
        composition.setContent {
            rememberTransition(state).animateFloat(transitionSpec = { ReadingSpring(read) }, label = "slide") { if (it) 1_000f else 0f }.value
        }
        var frame = 0
        suspend fun next() {
            Snapshot.sendApplyNotifications()
            repeat(5) { yield() }
            frames.sendFrame(1_000_000_000L + ++frame * 1_000_000_000L / rate)
            repeat(5) { yield() }
        }
        val moved = launch(clock) { repeat(9) { withFrameNanos {} } }
        repeat(10) { next() }
        moved.join()
        val slide = launch(clock) { state.animateTo(true) }
        repeat(rate * 2 / 5) { next() }
        slide.cancel()
        composition.dispose()
        recomposer.cancel()
        running.cancel()
        read.filter { it > 0 }.distinct()
    }

    /** A page's spring, which writes down the whole milliseconds it is asked for. */
    private class ReadingSpring(private val read: MutableList<Int>) : FiniteAnimationSpec<Float> {
        override fun <V : AnimationVector> vectorize(converter: TwoWayConverter<Float, V>): VectorizedFiniteAnimationSpec<V> {
            val spring = screenSpring<Float>(1f).vectorize(converter)
            return object : VectorizedFiniteAnimationSpec<V> by spring {
                override fun getValueFromNanos(playTimeNanos: Long, initialValue: V, targetValue: V, initialVelocity: V): V {
                    read += (playTimeNanos / 1_000_000).toInt()
                    return spring.getValueFromNanos(playTimeNanos, initialValue, targetValue, initialVelocity)
                }
            }
        }
    }

    private object NoNodes : AbstractApplier<Unit>(Unit) {
        override fun insertTopDown(index: Int, instance: Unit) = Unit
        override fun insertBottomUp(index: Int, instance: Unit) = Unit
        override fun remove(index: Int, count: Int) = Unit
        override fun move(from: Int, to: Int, count: Int) = Unit
        override fun onClear() = Unit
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
