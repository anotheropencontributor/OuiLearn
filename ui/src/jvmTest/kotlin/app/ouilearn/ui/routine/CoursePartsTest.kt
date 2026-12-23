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

package app.ouilearn.ui.routine

import app.ouilearn.core.routine.Course
import app.ouilearn.data.KeptCourse
import kotlin.test.Test
import kotlin.test.assertEquals

class CoursePartsTest {
    /** A teacher who pastes their own message back gets the routine it came from, whatever the message made of the name. */
    @Test
    fun aRoutineIsFoundByTheNameItHasInAMessage() {
        val kept = listOf(KeptCourse("a", Course("French 1", emptyList())), KeptCourse("b", Course("L'hiver | groupe 2", emptyList())))
        assertEquals("b", kept.like(Course("L’hiver / groupe 2", emptyList()))?.id)
        assertEquals("a", kept.like(Course("french 1", emptyList()))?.id)
        assertEquals(null, kept.like(Course("L’hiver", emptyList())))
        assertEquals(null, kept.like(Course(null, emptyList())))
    }
}
