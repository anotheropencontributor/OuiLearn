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

import app.ouilearn.core.backup.Backup
import app.ouilearn.core.backup.BackupNote
import app.ouilearn.core.backup.BackupNoteDate
import app.ouilearn.core.backup.BackupNoteLink
import app.ouilearn.core.backup.BackupNoteWord
import app.ouilearn.core.notes.LearnerNotes
import app.ouilearn.core.notes.NoteLimits
import app.ouilearn.core.notes.NoteMerge
import app.ouilearn.core.notes.NoteText
import app.ouilearn.core.notes.learnerNotes
import app.ouilearn.core.progress.IdChanges
import app.ouilearn.core.progress.IdTable
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The notes of two devices, brought from one to the other in backups. A device here is what it holds:
 * [edit] changes a note as the app does, [backup] is what goes into the file, and [take] a restore.
 */
class NoteMergeTest {
    private var clock = 1_000L

    private inner class Device(var notes: LearnerNotes = LearnerNotes()) {
        val deleted = HashMap<String, Long>()

        fun write(id: String, text: String, title: String = "Cours") {
            val old = notes.free.firstOrNull { it.id == id }
            val note = (old ?: BackupNote(id, createdAt = clock)).copy(title = title, text = text, updatedAt = ++clock)
            notes = notes.copy(free = notes.free.filter { it.id != id } + note)
        }

        fun writeOn(word: String, text: String) {
            notes = notes.copy(onWords = notes.onWords + (word to NoteText(text, ++clock, notes.onWords[word]?.versions.orEmpty())))
        }

        fun delete(id: String) {
            deleted[id] = ++clock
            notes = LearnerNotes(notes.onWords - id, notes.free.filter { it.id != id })
        }

        /** What the file holds. The device notes that these versions have left it. */
        fun backup(): LearnerNotes = notes.also {
            notes = LearnerNotes(
                notes.onWords.mapValues { (_, n) -> n.copy(versions = n.versions + n.updatedAt!!) },
                notes.free.map { it.copy(versions = (it.versions + it.updatedAt).distinct().sorted()) },
            )
        }

        fun take(from: LearnerNotes, madeAt: Long = clock, keepDeleted: Boolean = false): NoteMerge.Result {
            val result = NoteMerge.merge(notes, from, madeAt, now = ++clock, deleted = if (keepDeleted) deleted else emptyMap())
            notes = LearnerNotes(notes.onWords + result.onWords, notes.free.filter { old -> result.free.none { it.id == old.id } } + result.free)
            // Taking the same backup again never changes anything.
            val again = NoteMerge.merge(notes, from, madeAt, now = ++clock, deleted = if (keepDeleted) deleted else emptyMap())
            assertEquals(emptyMap(), again.onWords)
            assertEquals(emptyList(), again.free)
            assertEquals(listOf(0, 0, 0), listOf(again.added, again.changed, again.doubled))
            return result
        }

        val texts get() = notes.free.associate { it.id to it.text.ifEmpty { it.title } }
        fun on(word: String) = notes.onWords.getValue(word).text
    }

    private val laptop = Device()
    private val phone = Device()

    /** Both devices hold the same free note and the same note on a word. */
    private fun shared() {
        laptop.write("note-1", "le subjonctif")
        laptop.writeOn("chat", "pas de t")
        phone.take(laptop.backup())
        assertEquals("le subjonctif", phone.texts["note-1"])
    }

    @Test
    fun theSameTextOnBothSidesStaysAsItIs() {
        shared()
        val result = phone.take(laptop.backup())
        assertEquals(listOf(0, 0, 0, 0), listOf(result.added, result.changed, result.doubled, result.onlyHere))
    }

    @Test
    fun changedOnlyInTheBackupTakesTheBackups() {
        shared()
        laptop.write("note-1", "l’indicatif")
        laptop.writeOn("chat", "un t muet")
        val result = phone.take(laptop.backup())
        assertEquals(mapOf("note-1" to "l’indicatif"), phone.texts)
        assertEquals("un t muet", phone.on("chat"))
        assertEquals(2, result.changed)
    }

    @Test
    fun changedOnlyHereStays() {
        shared()
        phone.write("note-1", "l’indicatif")
        phone.writeOn("chat", "un t muet")
        phone.take(laptop.backup())
        assertEquals(mapOf("note-1" to "l’indicatif"), phone.texts)
        assertEquals("un t muet", phone.on("chat"))
    }

    @Test
    fun changedOnBothSidesKeepsTheOneThatHoldsTheOther() {
        shared()
        laptop.write("note-1", "le subjonctif, puis le conditionnel")
        laptop.writeOn("chat", "pas de t à l’oral")
        phone.write("note-1", "le subjonctif, puis le conditionnel, puis rien")
        phone.writeOn("chat", "pas de t")
        phone.take(laptop.backup())
        assertEquals(mapOf("note-1" to "le subjonctif, puis le conditionnel, puis rien"), phone.texts)
        assertEquals("pas de t à l’oral", phone.on("chat"))
    }

    @Test
    fun changedApartKeepsBothAndLaterBackupsGoToTheirOwnCopy() {
        shared()
        laptop.write("note-1", "ordinateur")
        laptop.writeOn("chat", "ordinateur")
        phone.write("note-1", "téléphone")
        phone.writeOn("chat", "téléphone")
        val result = phone.take(laptop.backup())
        assertEquals(mapOf("note-1" to "téléphone", "note-1.2" to "ordinateur"), phone.texts)
        assertEquals("téléphone\n\nordinateur", phone.on("chat"))
        assertEquals(1, result.doubled)

        laptop.write("note-1", "l’ordinateur du bureau")
        phone.take(laptop.backup())
        assertEquals(mapOf("note-1" to "téléphone", "note-1.2" to "l’ordinateur du bureau"), phone.texts)
    }

    /** With only the time of the last restore to go by, the laptop would think that both had changed. */
    @Test
    fun aNoteThatGoesThereAndBackIsNotDoubled() {
        shared()
        phone.write("note-1", "réécrit au téléphone")
        phone.writeOn("chat", "réécrit au téléphone")
        val result = laptop.take(phone.backup())
        assertEquals(mapOf("note-1" to "réécrit au téléphone"), laptop.texts)
        assertEquals("réécrit au téléphone", laptop.on("chat"))
        assertEquals(0, result.doubled)
        repeat(3) { i ->
            laptop.write("note-1", "ordinateur $i"); phone.take(laptop.backup())
            phone.write("note-1", "téléphone $i"); laptop.take(phone.backup())
        }
        assertEquals(mapOf("note-1" to "téléphone 2"), laptop.texts)
        assertEquals(laptop.texts, phone.texts)
    }

    @Test
    fun bothDevicesEndUpWithBothTexts() {
        shared()
        laptop.write("note-1", "ordinateur")
        phone.write("note-1", "téléphone")
        laptop.writeOn("chat", "ordinateur")
        phone.writeOn("chat", "téléphone")
        val fromLaptop = laptop.backup()
        val fromPhone = phone.backup()
        // Each takes the other's, from before either knew.
        phone.take(fromLaptop)
        laptop.take(fromPhone)
        repeat(2) {
            phone.take(laptop.backup())
            laptop.take(phone.backup())
        }
        assertEquals(setOf("ordinateur", "téléphone"), laptop.texts.values.toSet())
        assertEquals(2, laptop.texts.size)
        assertEquals(laptop.texts.values.toSet(), phone.texts.values.toSet())
        assertEquals(2, phone.texts.size)
        assertEquals(setOf("ordinateur", "téléphone"), phone.on("chat").split("\n\n").toSet())
        assertEquals("téléphone\n\nordinateur".length, phone.on("chat").length)
        assertEquals("téléphone\n\nordinateur".length, laptop.on("chat").length)
    }

    /** Seven automatic backups are kept, so an older one is easily taken by mistake. */
    @Test
    fun anOlderBackupChangesNothing() {
        laptop.write("note-1", "lundi")
        laptop.writeOn("chat", "lundi")
        val monday = laptop.backup()
        laptop.write("note-1", "mercredi")
        laptop.writeOn("chat", "mercredi")
        val wednesday = laptop.backup()
        phone.take(monday)
        phone.take(wednesday)
        phone.take(monday)
        assertEquals(mapOf("note-1" to "mercredi"), phone.texts)
        assertEquals("mercredi", phone.on("chat"))
        // On the device that made it, too.
        laptop.take(monday)
        assertEquals(mapOf("note-1" to "mercredi"), laptop.texts)
        assertEquals("mercredi", laptop.on("chat"))
    }

    /** The third device's text is older than the last one taken, but nobody here has seen it. */
    @Test
    fun aThirdDevicesTextIsKeptThoughItIsOlder() {
        shared()
        val tablet = Device().apply { take(laptop.backup()) }
        tablet.write("note-1", "tablette")
        val fromTablet = tablet.backup()
        laptop.write("note-1", "ordinateur")
        phone.take(laptop.backup())
        phone.take(fromTablet)
        assertEquals(setOf("ordinateur", "tablette"), phone.texts.values.toSet())
    }

    /** A phone's own backup put on a new phone makes two devices that nothing tells apart. */
    @Test
    fun aCopiedPhoneThatWritesOnItsOwnLosesNothing() {
        phone.write("note-1", "au début")
        val copy = Device(phone.notes)
        phone.write("note-1", "ancien")
        copy.write("note-1", "nouveau")
        copy.take(phone.backup())
        assertEquals(setOf("ancien", "nouveau"), copy.texts.values.toSet())
    }

    /**
     * Three devices write, back up, and take any backup made so far, in any order. In the end each has
     * every text that nobody wrote over, and no other one.
     */
    @Test
    fun noOrderOfBackupsLosesOrDoublesANote() {
        repeat(400) { seed ->
            val random = Random(seed)
            val devices = List(3) { Device() }
            devices[0].write("note-1", "[0]")
            devices[0].writeOn("chat", "[0]")
            val start = devices[0].backup()
            devices.drop(1).forEach { it.take(start) }

            // The texts that somebody has written over, on a free note and on a word.
            val replaced = HashSet<String>()
            val replacedOnWord = HashSet<String>()
            var written = 0
            val backups = ArrayList<LearnerNotes>()
            repeat(20) {
                val device = devices.random(random)
                when (random.nextInt(4)) {
                    0 -> {
                        val (id, old) = device.texts.entries.random(random)
                        replaced += old
                        // A note can be a title and nothing else.
                        val new = "[${++written}]"
                        if (random.nextBoolean()) device.write(id, new) else device.write(id, "", title = new)
                    }
                    1 -> {
                        replacedOnWord += device.on("chat").split("\n\n")
                        device.writeOn("chat", "[${++written}]")
                    }
                    2 -> backups += device.backup()
                    else -> backups.randomOrNull(random)?.let(device::take)
                }
            }
            val writtenFree = (0..written).map { "[$it]" }.filter { text -> text == "[0]" || text in replaced || devices.any { text in it.texts.values } }
            repeat(3) { devices.forEach { from -> val file = from.backup(); devices.forEach { it.take(file) } } }
            for (device in devices) {
                assertEquals((writtenFree - replaced).sorted(), device.texts.values.sorted(), "seed $seed")
            }
            val latest = devices.map { it.on("chat").split("\n\n").toSet() }
            assertEquals(1, latest.map { it - replacedOnWord }.toSet().size, "seed $seed: $latest")
        }
    }

    /** A text from a clock that was a day ahead, written on by two devices whose clocks are right. */
    @Test
    fun twoClocksBehindOneTextGiveTwoTimes() {
        val ahead = 90_000_000L
        val times = listOf(5_123L, 5_124L).map { NoteMerge.timeAfter(ahead, now = it) }
        assertTrue(times[0] != times[1] && times.all { it > ahead })
        assertEquals(90_000_001L, NoteMerge.timeAfter(ahead, now = 90_000_001))
    }

    /** The backup's text took in both notes here. It goes to the one that has it already. */
    @Test
    fun theCopyThatHasTheTextIsTheOneThatMatches() {
        val device = Device(LearnerNotes(free = listOf(BackupNote("note-1", text = "un", updatedAt = 5), BackupNote("note-1.2", text = "deux", updatedAt = 7))))
        device.take(LearnerNotes(free = listOf(BackupNote("note-1", text = "deux", updatedAt = 7, versions = listOf(5, 6)))))
        assertEquals(mapOf("note-1" to "un", "note-1.2" to "deux"), device.texts)
    }

    @Test
    fun aNewTitleCountsAsAChange() {
        shared()
        laptop.write("note-1", "le subjonctif", title = "Mardi")
        phone.take(laptop.backup())
        assertEquals("Mardi", phone.notes.free.single().title)
        laptop.write("note-1", "le subjonctif", title = "Mardi 5")
        phone.write("note-1", "le subjonctif", title = "Mardi 5, et 12")
        phone.take(laptop.backup())
        assertEquals("Mardi 5, et 12", phone.notes.free.single().title)
    }

    @Test
    fun twoNewTitlesAreBothKept() {
        phone.write("note-1", "", title = "22 décembre")
        laptop.take(phone.backup())
        phone.write("note-1", "", title = "Revoir « dont »")
        laptop.write("note-1", "", title = "Subjonctif après « bien que »")
        phone.take(laptop.backup())
        assertEquals(setOf("Revoir « dont »", "Subjonctif après « bien que »"), phone.notes.free.map { it.title }.toSet())
    }

    /** Backups before 2.0.0 have no dates. */
    @Test
    fun notesWithoutADateAreNeverLostOrDoubled() {
        phone.writeOn("same", "un")
        phone.writeOn("longer", "un et deux")
        phone.writeOn("shorter", "un")
        phone.writeOn("other", "un")
        phone.writeOn("here", "ici")
        val old = LearnerNotes(
            mapOf("same" to "un", "longer" to "deux", "shorter" to "un, deux", "other" to "deux", "new" to "trois").mapValues { NoteText(it.value, null) },
        )
        val result = phone.take(old, madeAt = 77)
        assertEquals(
            mapOf("same" to "un", "longer" to "un et deux", "shorter" to "un, deux", "other" to "un\n\ndeux", "here" to "ici", "new" to "trois"),
            phone.notes.onWords.mapValues { it.value.text },
        )
        assertEquals("the backup can't be younger than its notes", 77L, phone.notes.onWords.getValue("new").updatedAt)
        assertEquals(1, result.onlyHere)
    }

    private fun assertEquals(message: String, expected: Long, actual: Long?) = assertEquals<Long?>(expected, actual, message)

    @Test
    fun aDeletedNoteStaysDeletedOnlyWhenNotesAreTaken() {
        shared()
        val before = laptop.backup()
        val madeAt = clock
        phone.delete("note-1")
        phone.delete("chat")
        assertEquals(2, phone.take(before, madeAt, keepDeleted = true).leftDeleted)
        assertTrue(phone.texts.isEmpty() && phone.notes.onWords.isEmpty())
        // One without dates is as old as its file.
        phone.take(LearnerNotes(mapOf("chat" to NoteText("pas de t", null))), madeAt, keepDeleted = true)
        assertTrue(phone.notes.onWords.isEmpty())

        // Written since: it comes back.
        laptop.write("note-1", "plus tard")
        phone.take(laptop.backup(), keepDeleted = true)
        assertEquals(mapOf("note-1" to "plus tard"), phone.texts)

        phone.take(before, madeAt)
        assertEquals("pas de t", phone.on("chat"))
    }

    @Test
    fun aDeletedCopyIsNotMadeAgain() {
        shared()
        laptop.write("note-1", "ordinateur")
        phone.write("note-1", "téléphone")
        val before = laptop.backup()
        phone.take(before)
        phone.delete("note-1.2")
        phone.take(before, keepDeleted = true)
        assertEquals(mapOf("note-1" to "téléphone"), phone.texts)
    }

    @Test
    fun linksAndWordsOfBothAreKept() {
        fun note(link: String, word: String) = BackupNote(
            "note-1", text = "un", createdAt = 5, updatedAt = 5,
            links = listOf(BackupNoteLink("Lesson", "a1-cafe"), BackupNoteLink("Lesson", link)), words = listOf(BackupNoteWord(word, 6)),
        )
        val device = Device(LearnerNotes(free = listOf(note("a1-gare", "lx-gare-noun"))))
        device.take(LearnerNotes(free = listOf(note("a1-metro", "lx-metro-noun"))))
        val merged = device.notes.free.single()
        assertEquals(listOf("a1-cafe", "a1-gare", "a1-metro"), merged.links.map { it.targetId })
        assertEquals(listOf("lx-gare-noun", "lx-metro-noun"), merged.words.map { it.entryId })
    }

    @Test
    fun notesFollowRenamedContent() {
        val ids = IdChanges(
            entries = IdTable(renamed = mapOf("old" to "new")),
            lessons = IdTable(renamed = mapOf("a1-old" to "a1-new")),
            readings = IdTable(renamed = mapOf("text-old" to "text-new")),
        )
        val links = listOf("Entry" to "old", "Entry" to "new", "Lesson" to "a1-old", "Reading" to "text-old", "Mistake" to "old", "Later" to "old")
        val moved = LearnerNotes(
            onWords = mapOf("old" to NoteText("vieux", 1), "new" to NoteText("neuf", 2)),
            free = listOf(BackupNote("note-1", "t", links = links.map { (k, id) -> BackupNoteLink(k, id) }, words = listOf(BackupNoteWord("old", 1), BackupNoteWord("new", 2)))),
        ).withCurrentIds(ids, madeAt = 9)
        assertEquals(mapOf("new" to "neuf\n\nvieux"), moved.onWords.mapValues { it.value.text })
        assertEquals(
            listOf("Entry" to "new", "Lesson" to "a1-new", "Reading" to "text-new", "Mistake" to "old", "Later" to "old"),
            moved.free.single().links.map { it.kind to it.targetId },
        )
        assertEquals(listOf("new"), moved.free.single().words.map { it.entryId })
    }

    /** What the app never writes is left out or made safe. It must not stop the rest of the backup. */
    @Test
    fun aDamagedBackupsNotesAreMadeSafe() {
        val long = "é".repeat(500_000)
        val backup = Backup(
            createdAt = 1, appVersion = "test", cards = emptyList(), reviews = emptyList(),
            notes = mapOf("blank" to "  ", "long" to long, "dated" to "ok"),
            noteDates = mapOf("dated" to BackupNoteDate(Long.MAX_VALUE, listOf(-1, 5, Long.MAX_VALUE)), "gone" to BackupNoteDate(1)),
            freeNotes = listOf(
                BackupNote("chat", "a word’s id"),
                BackupNote("note-blank", " ", ""),
                BackupNote("note-1", "t".repeat(5_000), long, kind = "no kind!", createdAt = -4, updatedAt = Long.MAX_VALUE,
                    links = listOf(BackupNoteLink("", "a1-cafe"), BackupNoteLink("Lesson", ""), BackupNoteLink("Grammar", "gp-1")),
                    words = listOf(BackupNoteWord(""), BackupNoteWord("lx-gare-noun", -1))),
                BackupNote("note-1", "again"),
            ),
        )
        val notes = backup.learnerNotes()
        assertEquals(setOf("long", "dated"), notes.onWords.keys)
        assertTrue(notes.onWords.getValue("long").text.length in NoteLimits.TEXT..400_000)
        assertEquals(setOf(5L), notes.onWords.getValue("dated").versions)
        val note = notes.free.single()
        assertEquals("Written", note.kind)
        assertEquals(0L, note.createdAt)
        assertEquals(listOf("Grammar"), note.links.map { it.kind })
        assertEquals(listOf(BackupNoteWord("lx-gare-noun", 0)), note.words)
        // Counting up from the time it was given still works.
        val joined = NoteMerge.onWord(notes.onWords.getValue("dated"), NoteText("autre", 3), now = 4)
        assertTrue(joined.updatedAt!! > 4)
    }
}
