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

package app.ouilearn.ui.today

import androidx.compose.ui.geometry.Offset
import kotlin.test.Test
import kotlin.test.assertEquals

/** Where a held tile goes when the tiles left at the end are wider than the others. */
class TileBoardStateTest {
    private val grips = listOf(0.05f, 0.25f, 0.5f, 0.75f, 0.95f)

    private fun board(count: Int, columns: Int) = TileBoardState().apply { grid = Grid(count, columns, across = 330, height = 100, gap = 8) }

    /** Lifts the tile at [index], held [along] its width and halfway down, and returns where the finger is. */
    private fun TileBoardState.liftAt(index: Int, along: Float): Offset {
        val corner = grid.place(index)
        val finger = Offset(corner.x + along * grid.width(index), corner.y + grid.height / 2f)
        lift(index, finger)
        return finger
    }

    @Test
    fun aTileStaysWhereItIsWhenItIsLifted() {
        for ((count, columns) in listOf(3 to 2, 5 to 2, 5 to 3, 4 to 2, 7 to 4)) for (index in 0 until count) for (along in grips) {
            val board = board(count, columns)
            board.liftAt(index, along)
            assertEquals(index, board.over(), "tile $index of $count, held at $along")
        }
    }

    /** A finger that stays where it is mustn't make the tiles change places again and again. */
    @Test
    fun aTileTakesOnePlaceForEachPlaceOfTheFinger() {
        for ((count, columns) in listOf(3 to 2, 5 to 2, 5 to 3, 4 to 2, 7 to 4)) for (index in 0 until count) for (along in grips) {
            for (x in 5 until 330 step 25) for (y in 5 until 320 step 9) {
                val board = board(count, columns)
                board.drag(index, Offset(x.toFloat(), y.toFloat()) - board.liftAt(index, along))
                val to = board.over()
                board.settle(to)
                board.drag(to, Offset.Zero)
                assertEquals(to, board.over(), "tile $index of $count, held at $along, with the finger at $x, $y")
            }
        }
    }
}
