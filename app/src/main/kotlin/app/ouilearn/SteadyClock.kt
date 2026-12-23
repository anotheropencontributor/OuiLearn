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

/**
 * The clock the animations run by. A page takes a few late frames to build, and it slides in fastest
 * at the start. By the real time, an animation leaps over what a late frame held up, which here was
 * most of the slide. By this one it goes on from where it was.
 *
 * On a phone where every frame is late, that would be slow motion, so after [MOST_HELD] in a row
 * the real time counts again.
 */
internal class SteadyClock(private val clock: MonotonicFrameClock) : MonotonicFrameClock {
    private var real = 0L
    private var steady = 0L
    private var late = 0

    override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R = clock.withFrameNanos { onFrame(at(it)) }

    /** Every animation asks in the same frame, and all get the same answer. */
    private fun at(frame: Long): Long {
        if (frame == real) return steady
        val passed = frame - real
        late = if (passed > LATE) late + 1 else 0
        steady += if (late in 1..MOST_HELD) STEP else passed
        real = frame
        return steady
    }

    private companion object {
        /** One frame of a 60 Hz screen, and one and a half, in nanoseconds. */
        const val STEP = 16_666_667L
        const val LATE = 25_000_000L
        const val MOST_HELD = 8
    }
}

/** Gives every window opened from now on a [SteadyClock]. A Compose test sets a clock of its own over it. */
@OptIn(InternalComposeUiApi::class)
internal fun steadyAnimations() = WindowRecomposerPolicy.setFactory { root ->
    val clock = checkNotNull(AndroidUiDispatcher.CurrentThread[MonotonicFrameClock])
    root.createLifecycleAwareWindowRecomposer(SteadyClock(clock))
}
