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
 * rather than with its edge showing. Once it has been [going] for [BEGINS], a late frame counts as a usual
 * one: the slide has already stood still for as long as that frame took, and must not wait for another.
 * Another page [opened] is a new start, since a button that is pressed is on its way before its page.
 * Any other start comes after a calm, which doesn't end the slide of a page.
 *
 * A missed frame of a fast screen is no [late] one, since it is over too soon to be worth a wait. But the
 * slide would go twice as far in it, so it counts as a usual one as well. After [SLIP] of what was left
 * out, such frames count in full, or [STEP] if they are late.
 *
 * It waits as well while the page that was opened is [reading] what it shows, for up to [READ]: the slide
 * would stop half-way to build that.
 *
 * A spring reads its time in whole milliseconds, cut off. At 120 Hz it would take steps of 8, 8, and 9,
 * and a slide would tremble all the way. So a usual frame counts as whole milliseconds ([even]), the same
 * each time, which makes the animations up to a twentieth slower or faster than the real time. The
 * navigation keeps a slide's time as a rounded fraction, which can come out just below the millisecond, so
 * each has a little more ([OVER]).
 *
 * On a phone where every frame is late, that would be slow motion, so after [MOST_HELD] in a row
 * the real time counts again.
 */
internal class SteadyClock(
    private val clock: MonotonicFrameClock,
    private val reading: () -> Boolean = PagesReading::any,
    private val opened: () -> Int = PagesReading::opened,
) : MonotonicFrameClock {
    private var real = 0L
    private var steady = 0L
    private var late = 0

    /** How long a frame of this screen takes, once [SAME] in a row that weren't late have agreed. Screens change their rate as they go. */
    private var usual = STEP
    private var even = whole(STEP)
    private var before = 0L
    private var same = 0

    /** How much was left out by counting missed frames as usual ones, since frames last came in time for [CALM]. */
    private var slipped = 0L

    /** How long the animations have waited since they last ran without a late frame for [CALM], and for how long they have now. */
    private var still = 0L
    private var calm = 0L

    /** For how long what moves has moved since that wait, with every frame in time. */
    private var going = 0L
    private var pages = 0

    /** For how long what moves has moved since a page opened. For [SLIDE], that page may still be on its way. */
    private var sincePage = SLIDE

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
        if (same >= SAME && late == 0) usual = passed.coerceAtMost(STEP)
        // Frames come a little early or late, which must not turn 8 into 9 and back.
        if (abs(usual - even) > MILLI * 3 / 4) even = whole(usual)
        val missed = passed > usual * 3 / 2
        calm = if (missed) 0 else calm + passed
        // After so long without a frame, nothing was moving.
        if (calm >= CALM || passed >= IDLE) {
            still = 0
            slipped = 0
            if (sincePage >= SLIDE || passed >= IDLE) going = 0
        }
        opened().let {
            if (it != pages) {
                going = 0
                sincePage = 0
            }
            pages = it
        }
        read = if (reading()) read + passed.coerceAtMost(LONGEST) else 0
        val step = when {
            read in 1..READ -> 0
            missed && slipped < SLIP && (late == 0 || going >= BEGINS) -> {
                slipped += passed - usual
                even + OVER
            }
            abs(passed - usual) < MILLI -> even + OVER
            late !in 1..MOST_HELD -> passed
            still < STILL && going < BEGINS -> {
                // The first frame after a shorter rest looks late too, so none counts for more than this.
                still += passed.coerceAtMost(LONGEST)
                0
            }
            else -> STEP
        }
        if (step > 0 && !missed) going += passed
        sincePage += step
        steady += step
        real = frame
        return steady
    }

    private fun whole(time: Long) = (time + MILLI / 2) / MILLI * MILLI

    private companion object {
        const val MILLI = 1_000_000L
        const val OVER = 1_000L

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
        const val SLIDE = 1_000_000_000L
        const val IDLE = 500_000_000L
    }
}

/** Gives every window opened from now on a [SteadyClock]. A Compose test sets a clock of its own over it. */
@OptIn(InternalComposeUiApi::class)
internal fun steadyAnimations() = WindowRecomposerPolicy.setFactory { root ->
    val clock = checkNotNull(AndroidUiDispatcher.CurrentThread[MonotonicFrameClock])
    root.createLifecycleAwareWindowRecomposer(SteadyClock(clock))
}
