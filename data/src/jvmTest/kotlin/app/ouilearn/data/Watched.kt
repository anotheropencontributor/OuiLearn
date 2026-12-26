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

package app.ouilearn.data

import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout

/**
 * The I/O threads, with a count of what is still to do on them. The test databases and settings use
 * them, so a test that gives its trackers the same can wait until they have acted on a change, and
 * needn't guess how long that takes. Work on other threads isn't counted, nor is a coroutine that
 * waits, for the next minute say.
 */
object Watched : CoroutineDispatcher() {
    private val left = AtomicInteger()

    override fun dispatch(context: CoroutineContext, block: Runnable) {
        left.incrementAndGet()
        Dispatchers.IO.dispatch(context) {
            try {
                block.run()
            } finally {
                left.decrementAndGet()
            }
        }
    }

    /** Waits until nothing is left to do, and nothing new came of it. */
    suspend fun quiet() = withTimeout(30_000) {
        var still = 0
        while (still < 5) {
            delay(2)
            still = if (left.get() == 0) still + 1 else 0
        }
    }
}
