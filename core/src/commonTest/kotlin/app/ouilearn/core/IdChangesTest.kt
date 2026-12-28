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

package app.ouilearn.core

import app.ouilearn.core.backup.BackupNote
import app.ouilearn.core.backup.BackupNoteLink
import app.ouilearn.core.backup.BackupNoteWord
import app.ouilearn.core.notes.LearnerNotes
import app.ouilearn.core.notes.NoteLinkKind
import app.ouilearn.core.notes.NoteText
import app.ouilearn.core.progress.CardPair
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

    @Test
    fun pairsAreReadAfterThoseAlreadyDone() {
        val changes = IdChanges.parse(
            """
            {"entries": {"renamed": {"oldest": "older", "older": "both", "both": "first", "second": "second-now"}},
             "pairs": [{"from": "x", "to": "y"}, {"from": "both", "to": "second"}]}
            """,
        )
        val both = setOf("both", "older", "oldest")
        assertEquals(listOf(setOf("x") to "y", both to "second-now"), changes.pairsAfter(0))
        assertEquals(listOf(both to "second-now"), changes.pairsAfter(1))
        assertEquals(emptyList(), changes.pairsAfter(2))
        assertEquals(emptyList(), changes.pairsAfter(9), "a backup from a later version")
    }

    /** The notes of a backup are joined with the device's under the IDs of today, where the old card has none any more. */
    @Test
    fun notesOnACardOfTwoPhrasesGoToBoth() {
        val changes = IdChanges(
            entries = IdTable(renamed = mapOf("plug-unplug" to "plug")),
            pairs = listOf(CardPair("hot-cold", "cold"), CardPair("plug-unplug", "unplug")),
        )
        val page = BackupNoteLink(NoteLinkKind.Entry.name, "plug-unplug")
        val notes = LearnerNotes(
            onWords = mapOf("hot-cold" to NoteText("avoir, not être", 5L), "cold" to NoteText("mine", 6L), "plug-unplug" to NoteText("la prise", 7L)),
            free = listOf(BackupNote("note-1", "Lundi", "", links = listOf(page), words = listOf(BackupNoteWord("hot-cold", 3L)))),
        )
        val now = notes.withSecondHalves(changes, 0).withCurrentIds(changes, 9L)
        assertEquals(mapOf("hot-cold" to "avoir, not être", "cold" to "mine", "plug" to "la prise", "unplug" to "la prise"), now.onWords.mapValues { it.value.text })
        assertEquals(7L, now.onWords.getValue("unplug").updatedAt)
        assertEquals(listOf("plug", "unplug"), now.free.single().links.map { it.targetId })
        assertEquals(listOf("hot-cold", "cold"), now.free.single().words.map { it.entryId })
        assertEquals(notes, notes.withSecondHalves(changes, 2), "already split when the backup was made")
    }
}
