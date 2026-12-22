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

package app.ouilearn.ui.notes

import androidx.compose.ui.unit.dp
import app.ouilearn.ui.components.TWO_PANE_WIDTH
import kotlin.test.Test
import kotlin.test.assertEquals

/** Where a note opens from a page: beside it, over its lower half, or on a page of its own. */
class NotePlaceTest {
    @Test
    fun aPhoneGivesANoteAPageOfItsOwn() {
        assertEquals(NotePlace.OwnPage, notePlace(412.dp, 915.dp, wide = false, tablet = false, scale = 1f, least = READING_LEAST))
        // On its side it is wide, but not high enough to share.
        assertEquals(NotePlace.OwnPage, notePlace(832.dp, 412.dp, wide = true, tablet = false, scale = 1f, least = READING_LEAST))
    }

    @Test
    fun aWidePageKeepsItsNoteBesideIt() {
        assertEquals(NotePlace.Beside, notePlace(1184.dp, 900.dp, wide = true, tablet = true, scale = 1f, least = READING_LEAST))
        assertEquals(NotePlace.Beside, notePlace(940.dp, 700.dp, wide = true, tablet = true, scale = 1f, least = READING_LEAST))
        assertEquals(NotePlace.OwnPage, notePlace(939.dp, 700.dp, wide = true, tablet = true, scale = 1f, least = READING_LEAST))
    }

    @Test
    fun aTabletHeldUprightHasItOverTheLowerHalf() {
        assertEquals(NotePlace.Below, notePlace(754.dp, 1194.dp, wide = true, tablet = true, scale = 1f, least = READING_LEAST))
        assertEquals(NotePlace.OwnPage, notePlace(754.dp, 1000.dp, wide = true, tablet = true, scale = 1.6f, least = READING_LEAST))
    }

    /** With large letters the page and the note would both be too narrow to read. */
    @Test
    fun largeTextGivesItAPageOfItsOwnInAWideWindow() {
        assertEquals(NotePlace.OwnPage, notePlace(1184.dp, 900.dp, wide = true, tablet = true, scale = 1.4f, least = READING_LEAST))
    }

    @Test
    fun aListWithAPageBesideItNeedsMoreRoom() {
        assertEquals(NotePlace.OwnPage, notePlace(1000.dp, 900.dp, wide = true, tablet = true, scale = 1f, least = TWO_PANE_WIDTH))
        assertEquals(NotePlace.Beside, notePlace(1500.dp, 900.dp, wide = true, tablet = true, scale = 1f, least = TWO_PANE_WIDTH))
    }
}
