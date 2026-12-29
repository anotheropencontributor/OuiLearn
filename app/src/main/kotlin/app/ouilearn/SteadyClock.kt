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
import app.ouilearn.ui.components.SteadyTime

/** The clock the animations run by, which gives them [time] instead of the real one. */
internal class SteadyClock(private val clock: MonotonicFrameClock, private val time: SteadyTime = SteadyTime()) : MonotonicFrameClock {
    override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R = clock.withFrameNanos { onFrame(time.at(it)) }
}

/** Gives every window opened from now on a [SteadyClock]. A Compose test sets a clock of its own over it. */
@OptIn(InternalComposeUiApi::class)
internal fun steadyAnimations() = WindowRecomposerPolicy.setFactory { root ->
    val clock = checkNotNull(AndroidUiDispatcher.CurrentThread[MonotonicFrameClock])
    root.createLifecycleAwareWindowRecomposer(SteadyClock(clock))
}
