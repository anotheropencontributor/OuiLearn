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

import androidx.compose.ui.unit.IntOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

/** A tile let go goes over the others until it is in its place. */
@OptIn(ExperimentalCoroutinesApi::class)
class TileMotionTest {
    private val finger = IntOffset(40, 30)

    @Test
    fun aTileStaysOverTheOthersUntilItLands() = runTest {
        val motion = TileMotion()
        val landed = CompletableDeferred<Unit>()
        fun shift(at: IntOffset?) = motion.shift(at, true, this) { to -> landed.await(); snapTo(to) }.also { runCurrent() }
        assertEquals(IntOffset.Zero, shift(null))
        assertFalse(motion.aloft)
        assertEquals(finger, shift(finger))
        assertTrue(motion.aloft)
        assertEquals(finger, shift(null))
        assertTrue(motion.aloft)
        landed.complete(Unit)
        runCurrent()
        assertEquals(IntOffset.Zero, shift(null))
        assertFalse(motion.aloft)
    }

    /** The way of the first drop ends while the tile is on its way from the second. */
    @Test
    fun aTileTakenUpAgainOnItsWayStaysUp() = runTest {
        val motion = TileMotion()
        val ways = mutableListOf<CompletableDeferred<Unit>>()
        fun shift(at: IntOffset?) = motion.shift(at, true, this) { to ->
            CompletableDeferred<Unit>().also(ways::add).await()
            snapTo(to)
        }.also { runCurrent() }
        shift(null)
        ways.forEach { it.complete(Unit) }
        runCurrent()
        ways.clear()
        shift(finger)
        shift(null)
        shift(finger)
        ways.single().complete(Unit)
        runCurrent()
        assertTrue(motion.aloft)
        shift(null)
        assertTrue(motion.aloft)
        ways.last().complete(Unit)
        runCurrent()
        assertFalse(motion.aloft)
    }

    @Test
    fun aTileDroppedOnItsPlaceLiesDown() = runTest {
        val motion = TileMotion()
        fun shift(at: IntOffset?) = motion.shift(at, true, this) { to -> snapTo(to) }.also { runCurrent() }
        shift(IntOffset.Zero)
        assertTrue(motion.aloft)
        shift(null)
        assertFalse(motion.aloft)
    }

    /** A row let go without having moved is placed again before it is on its way. */
    @Test
    fun aRowPutBackWhereItWasLiesDownToo() = runTest {
        val motion = TileMotion()
        val landed = CompletableDeferred<Unit>()
        fun shift(at: IntOffset?) = motion.shift(at, false, this) { to -> landed.await(); snapTo(to) }
        shift(finger)
        shift(null)
        assertEquals(finger, shift(null))
        landed.complete(Unit)
        runCurrent()
        assertEquals(IntOffset.Zero, shift(null))
        assertFalse(motion.aloft)
    }
}
