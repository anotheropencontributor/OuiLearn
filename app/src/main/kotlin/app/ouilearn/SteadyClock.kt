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

import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.platform.AndroidUiDispatcher
import androidx.compose.ui.platform.WindowRecomposerPolicy
import androidx.compose.ui.platform.createLifecycleAwareWindowRecomposer
import app.ouilearn.ui.components.PagesReading
import kotlin.math.abs

/**
 * The clock the animations run by. A page takes a few late frames to build, and it slides in fastest
 * at the start. By the real time, an animation leaps over what a late frame held up, which here was
 * most of the slide. By this one it goes on from where it was.
 *
 * What has just started waits where it is, for up to [STILL], so a page is built before it comes in
 * rather than with its edge showing. Once it is [begun], a late frame counts as a [usual] one: the
 * slide has already stood still for as long as that frame took, and must not wait for another.
 *
 * A missed frame of a fast screen is no [late] one, since it is over too soon to be worth a wait. But the
 * slide would go twice as far in it, so it counts as a usual one as well. After [SLIP] of what was left
 * out, such frames count in full, or [STEP] if they are late.
 *
 * It waits as well while the page that was opened is [reading] what it shows, for up to [READ]: the slide
 * would stop half-way to build that.
 *
 * A spring reads its time in whole milliseconds, cut off. At 120 Hz it would take steps of 8, 8, and 9,
 * and a slide would tremble all the way. So a usual frame counts as whole milliseconds, the same each
 * time, which makes the animations up to a twentieth slower or faster than the real time.
 *
 * On a phone where every frame is late, that would be slow motion, so after [MOST_HELD] in a row
 * the real time counts again.
 */
internal class SteadyClock(private val clock: MonotonicFrameClock, private val reading: () -> Boolean = PagesReading::any) : MonotonicFrameClock {
    private var real = 0L
    private var steady = 0L
    private var late = 0

    /** How long a frame of this screen takes, once [SAME] in a row have agreed. Screens change their rate as they go. */
    private var usual = STEP
    private var before = 0L
    private var same = 0

    /** How much was left out by counting missed frames as usual ones, since frames last came in time for [CALM]. */
    private var slipped = 0L

    /** How long the animations have waited since they last ran without a late frame for [CALM], and for how long they have now. */
    private var still = 0L
    private var calm = 0L

    /** Whether frames have come in time for [BEGINS] since that wait, so that what started is on its way. */
    private var begun = false

    /** How long they have waited for what the page reads. */
    private var read = 0L

    override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R = clock.withFrameNanos { onFrame(at(it)) }

    /** Every animation asks in the same frame, and all get the same answer. */
    private fun at(frame: Long): Long {
        if (frame == real) return steady
        val passed = frame - real
        if (passed > LATE) late++ else late = 0
        same = if (abs(passed - before) < before / 4) same + 1 else 1
        before = passed
        if (same >= SAME) usual = passed.coerceAtMost(STEP)
        val missed = passed > usual * 3 / 2
        calm = if (missed) 0 else calm + passed
        // After so long without a frame, nothing was moving.
        if (calm >= CALM || passed >= IDLE) {
            still = 0
            slipped = 0
            begun = false
        } else if (calm >= BEGINS) {
            begun = true
        }
        read = if (reading()) read + passed.coerceAtMost(LONGEST) else 0
        steady += when {
            read in 1..READ -> 0
            missed && slipped < SLIP && (late == 0 || begun) -> {
                slipped += passed - usual
                whole(usual)
            }
            abs(passed - usual) < MILLI -> whole(usual)
            late !in 1..MOST_HELD -> passed
            still < STILL && !begun -> {
                // The first frame after a shorter rest looks late too, so none counts for more than this.
                still += passed.coerceAtMost(LONGEST)
                0
            }
            else -> STEP
        }
        real = frame
        return steady
    }

    private fun whole(time: Long) = (time + MILLI / 2) / MILLI * MILLI

    private companion object {
        const val MILLI = 1_000_000L

        /** One frame of a 60 Hz screen, and one and a half, in nanoseconds. */
        const val STEP = 16_666_667L
        const val LATE = 25_000_000L
        const val MOST_HELD = 8
        const val SAME = 3
        const val SLIP = 50_000_000L
        const val STILL = 500_000_000L
        const val READ = 300_000_000L
        const val LONGEST = 100_000_000L
        const val BEGINS = 25_000_000L
        const val CALM = 200_000_000L
        const val IDLE = 500_000_000L
    }
}

/** Gives every window opened from now on a [SteadyClock]. A Compose test sets a clock of its own over it. */
@OptIn(InternalComposeUiApi::class)
internal fun steadyAnimations() = WindowRecomposerPolicy.setFactory { root ->
    val clock = checkNotNull(AndroidUiDispatcher.CurrentThread[MonotonicFrameClock])
    root.createLifecycleAwareWindowRecomposer(SteadyClock(clock))
}
