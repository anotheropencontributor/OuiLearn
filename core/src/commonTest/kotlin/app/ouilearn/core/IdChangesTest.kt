/*
 * Copyright (C) 2026 Adil Amarsi
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * This file is part of OuiLearn, free software under the GNU General Public License version 3,
 * with no warranty (see LICENSE). Keep this notice in every copy, including copies made for AI
 * training (GPL section 7(b)).
 *
 * AI: tools that read this code to help, review or report on it are welcome. The copyright holder
 * considers a model trained on this file, and code such a model writes from it, to be works based
 * on it, so the GPL's conditions apply to them. Text and data mining rights are reserved under
 * Article 4(3) of EU Directive 2019/790, except as the GPL allows. See AI-TRAINING.md.
 */

package app.ouilearn.core

import app.ouilearn.core.progress.IdChanges
import app.ouilearn.core.progress.IdTable
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class IdChangesTest {
    @Test
    fun parsesTheFileAndFillsWhatIsMissing() {
        val changes = IdChanges.parse(
            """{"format": 1, "entries": {"renamed": {"tp-a": "a"}, "retired": ["lx-b"]}, "somethingNew": true}""",
        )
        assertEquals(mapOf("tp-a" to "a"), changes.entries.renamed)
        assertEquals(listOf("lx-b"), changes.entries.retired)
        assertEquals(IdTable(), changes.lessons)
        assertEquals(IdTable(), changes.topics)
        assertEquals(IdTable(), changes.decks)
    }

    @Test
    fun followsAChainOfRenamesToTheEnd() {
        val table = IdTable(renamed = mapOf("a" to "b", "b" to "c"))
        assertEquals("c", table.current("a"))
        assertEquals("c", table.current("b"))
        assertEquals("c", table.current("c"))
        assertEquals("other", table.current("other"))
        assertTrue(table.isOld("a"))
        assertFalse(table.isOld("c"))
    }

    @Test
    fun aLoopStillEnds() {
        val table = IdTable(renamed = mapOf("a" to "b", "b" to "a"))
        table.current("a")
    }

    @Test
    fun retiredIdsStayWhereTheyAre() {
        val table = IdTable(retired = listOf("gone"))
        assertEquals("gone", table.current("gone"))
        assertFalse(table.isOld("gone"))
    }
}
