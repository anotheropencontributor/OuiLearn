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

package app.ouilearn.ui.components

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield

class TextSizeStepsTest {
    @Test
    fun aTurnOfTheWheelIsSavedInTwoParts() = runBlocking {
        var scale = 1f
        var saves = 0
        val disk = CompletableDeferred<Unit>()
        val sizes = TextSizeSteps(this) { change ->
            saves++
            scale = change(scale)
            disk.await()
        }
        sizes.take(1)
        yield()
        assertEquals(1.05f, scale, "the first notch waited")
        // Up past the largest size, and one back from there.
        repeat(9) { sizes.take(1) }
        sizes.take(-1)
        yield()
        assertEquals(1, saves)
        disk.complete(Unit)
        repeat(5) { yield() }
        assertEquals(1.35f, scale)
        assertEquals(2, saves)
        // A later one is saved at once again.
        sizes.take(-1)
        repeat(5) { yield() }
        assertEquals(1.3f, scale)
        assertEquals(3, saves)
    }
}
