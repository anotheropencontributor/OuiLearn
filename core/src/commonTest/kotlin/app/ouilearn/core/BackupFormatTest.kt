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
import app.ouilearn.core.backup.BackupCodec
import app.ouilearn.core.backup.BackupException
import app.ouilearn.core.backup.BackupFile
import app.ouilearn.core.backup.BackupLesson
import app.ouilearn.core.backup.BackupNote
import app.ouilearn.core.backup.BackupNoteDate
import app.ouilearn.core.backup.BackupNoteLink
import app.ouilearn.core.backup.BackupNoteWord
import app.ouilearn.core.deck.Gender
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.notes.NoteKind
import app.ouilearn.core.reading.OwnParagraph
import app.ouilearn.core.reading.OwnText
import app.ouilearn.core.reading.OwnTextForm
import app.ouilearn.core.routine.CourseForm
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Every version's backups must load in every later version, on every platform. The files in
 * `jvmTest/resources/backups` were written by each release; see the README there. The encrypted one
 * is read in `EncryptedBackupTest` on the JVM and by the iOS app's tests.
 */
class BackupFormatTest {
    private val codec = BackupCodec()

    private fun bytes(name: String): ByteArray = testResource("backups/$name")

    private fun read(name: String, password: String? = null): Backup = codec.decode(bytes(name), password?.toCharArray())

    /** What every version's backup holds, whichever version wrote it. */
    private fun checkCommonParts(backup: Backup, laterCards: Int = 0) {
        assertEquals(Backup.FORMAT, backup.format)
        assertEquals(1, backup.version)
        assertEquals(4 + laterCards, backup.cards.size)
        val bonAppetit = backup.cards.first { it.entryId == "tp-bon-appetit" }
        assertEquals("fr_en", bonAppetit.direction)
        assertEquals("Review", bonAppetit.state)
        assertEquals(21.5, bonAppetit.stability)
        assertEquals(1_766_100_000_000L, bonAppetit.lastReview)
        val own = backup.cards.first { it.entryId.startsWith("user-") }
        assertNull(own.lastReview)
        assertNull(own.introducedAt)
        assertEquals(1, own.priority)
        assertEquals("Mastered", backup.cards.first { it.entryId == "lx-vie-noun" }.flag)
        assertEquals(listOf(3, 1, 3), backup.reviews.take(3).map { it.rating })
        assertEquals(listOf("New", "Review", "Learning"), backup.reviews.take(3).map { it.stateBefore })
        val entry = backup.customEntries.single()
        assertEquals(own.entryId, entry.id)
        assertEquals(Gender.Feminine, entry.gender)
        assertEquals(Region.Quebec, entry.region)
        assertEquals("Quebec", backup.settings["region"])
        assertEquals("food,travel", backup.settings["topics"])
        assertEquals("« quelque chose » is masculine: quelque chose de bon", backup.notes["lx-chose-noun"])
    }

    @Test
    fun backupsFrom010AlphaTo020BetaLoad() {
        val backup = read("0.1.0-alpha.ouilearn")
        checkCommonParts(backup)
        assertEquals(emptyList(), backup.lessons)
        assertEquals(emptyList(), backup.genderMissed)
    }

    @Test
    fun backupsFrom030AlphaLoadWithLessonScores() {
        val backup = read("0.3.0-alpha.ouilearn")
        checkCommonParts(backup)
        assertEquals(listOf(BackupLesson("a1-cafe", 8, 9, 2, 1_767_000_000_000L)), backup.lessons)
        assertEquals(emptyList(), backup.genderMissed)
    }

    @Test
    fun backupsFrom040AlphaLoadWithMissedGenders() {
        val backup = read("0.4.0-alpha.ouilearn")
        checkCommonParts(backup)
        assertEquals(1, backup.lessons.size)
        assertEquals(listOf("lx-chose-noun", "lx-vie-noun"), backup.genderMissed)
    }

    @Test
    fun backupsFrom100Rc11LoadWithPracticeCounts() {
        val backup = read("1.0.0-rc.11.ouilearn")
        checkCommonParts(backup)
        assertEquals(listOf("lx-chose-noun", "lx-vie-noun"), backup.genderMissed)
        val activity = assertNotNull(backup.activity)
        assertEquals(listOf("cigale-fourmi-simple", "corbeau-renard-simple"), activity.readingsDone)
        assertEquals(47, activity.genderRight)
        assertEquals(3, activity.mistakeDrills)
        assertEquals(2, activity.situationDrills)
        assertEquals(25, activity.conjugationRight)
    }

    @Test
    fun backupsFrom100Rc12LoadWithRoutineDaysAndLessonMarks() {
        val backup = read("1.0.0-rc.12.ouilearn")
        checkCommonParts(backup)
        val activity = assertNotNull(backup.activity)
        assertEquals(listOf(20434L, 20435L), activity.routineDays)
        assertEquals(25, activity.conjugationRight)
        val routine = Routine.decode(assertNotNull(backup.settings["routine"]))
        assertEquals(setOf(1, 2, 3, 4, 5), routine.days)
        assertEquals(3, routine.items.size)
        assertEquals(mapOf("a1-cafe" to false, "a1-bonjour" to true), backup.lessonMarks)
    }

    @Test
    fun backupsFrom100Rc16LoadWithListeningCardsSentencesAndTrainerCounts() {
        val backup = read("1.0.0-rc.17.ouilearn")
        checkCommonParts(backup, laterCards = 4)
        assertEquals(listOf("fr_en", "audio_fr"), backup.cards.filter { it.entryId == "lx-vert-adj" }.map { it.direction })
        assertEquals(listOf("audio_fr"), backup.reviews.filter { it.entryId == "lx-vert-adj" }.map { it.direction })
        assertTrue(backup.cards.any { it.entryId.startsWith("ls-") && it.priority == 1 })
        assertTrue(backup.cards.any { it.entryId.startsWith("mk-") && it.state == "Review" })
        val activity = assertNotNull(backup.activity)
        assertEquals(listOf(12, 3, 21), listOf(activity.expressionsRight, activity.constructionsRight, activity.linkingRight))
        assertEquals("true", backup.settings["listening_cards"])
        assertEquals("false", backup.settings["gender_when_typing"])
        val routine = Routine.decode(assertNotNull(backup.settings["routine"]))
        assertEquals(
            listOf(RoutineKind.Reviews, RoutineKind.Expressions, RoutineKind.LinkingWords),
            routine.items.map { it.kind },
        )
    }

    @Test
    fun backupsFrom101KeepTheDaysTheGoalWasMet() {
        val backup = read("1.0.1.ouilearn")
        checkCommonParts(backup, laterCards = 4)
        val activity = assertNotNull(backup.activity)
        assertEquals(listOf(20805L, 20806L, 20807L), activity.goalDays)
        assertEquals(20808L, activity.goalDaysThrough)
    }

    /** 1.1.0 gzips a backup without a password unless Compress backups is off. */
    @Test
    fun backupsFrom110AreGzippedAndHoldTheCompressionSetting() {
        val bytes = bytes("1.1.0.ouilearn")
        assertTrue(BackupFile.isGzipped(bytes) && !codec.isEncrypted(bytes))
        assertTrue(BackupFile.looksLikeBackup(bytes.copyOf(BackupFile.START_BYTES)))
        val backup = read("1.1.0.ouilearn")
        checkCommonParts(backup, laterCards = 4)
        assertEquals("1.1.0", backup.appVersion)
        assertEquals("true", backup.settings["compress_backups"])
        assertEquals(listOf(20805L, 20806L, 20807L), assertNotNull(backup.activity).goalDays)
    }

    /** 1.2.0 adds Strict accents in search, Rarer gender exceptions (C1–C2), and the offers answered with no, and number and time cards. */
    @Test
    fun backupsFrom120HoldTheNewSettingsAndCards() {
        val bytes = bytes("1.2.0.ouilearn")
        assertTrue(BackupFile.isGzipped(bytes) && !codec.isEncrypted(bytes))
        val backup = read("1.2.0.ouilearn")
        checkCommonParts(backup, laterCards = 6)
        assertEquals("1.2.0", backup.appVersion)
        assertEquals("true", backup.settings["strict_accents_search"])
        assertEquals("true", backup.settings["gender_advanced_exceptions"])
        assertEquals("known-A2", backup.settings["declined_offers"])
        assertEquals("Review", backup.cards.first { it.entryId == "deux" }.state)
        assertEquals("et-quart", backup.reviews.last().entryId)
        assertEquals(listOf(20805L, 20806L, 20807L), assertNotNull(backup.activity).goalDays)
    }

    /** The notes of 2.0.0: free ones with their links and words, dates for those on words, and the rest days. */
    @Test
    fun backupsFrom200HoldFreeNotesAndDates() {
        val backup = read("2.0.0-notes.ouilearn")
        assertEquals(2, backup.version)
        assertEquals(1_766_000_000_000, backup.lessons.single().doneAt)
        assertEquals(mapOf("a1-bonjour" to 1_797_880_000_000), backup.lessonMarkDates)
        checkCommonParts(backup.copy(version = 1, lessons = backup.lessons.map { it.copy(doneAt = null) }), laterCards = 4)
        assertEquals(BackupNoteDate(1_797_000_000_000, listOf(1_796_000_000_000)), backup.noteDates["lx-chose-noun"])
        val (written, kept) = backup.freeNotes
        assertEquals("Mardi 22 décembre 2026", written.title)
        assertEquals("participe passé avec avoir : accord si le COD est avant le verbe\n« les fleurs que j’ai achetées »", written.text)
        assertEquals("Written", written.kind)
        assertEquals(listOf(1_797_800_000_000, 1_797_900_000_000), listOf(written.createdAt, written.updatedAt))
        assertEquals(listOf(1_797_850_000_000), written.versions)
        assertEquals(listOf(BackupNoteLink("Lesson", "a1-cafe"), BackupNoteLink("Reading", "corbeau-renard-simple")), written.links)
        assertEquals(listOf(BackupNoteWord("lx-vie-noun", 1_797_810_000_000)), written.words)
        assertEquals("Kept", kept.kind)
        val activity = assertNotNull(backup.activity)
        assertEquals(listOf(20804L, 20808L), activity.restDays)
        assertEquals(20807L, activity.restDaysThrough)
        assertEquals(mapOf("corbeau-renard-simple" to 1_797_890_000_000), activity.readingDates)
    }

    /** A text of the learner's own and a routine in weeks are free notes of their own kinds. */
    @Test
    fun backupsFrom200Beta2LoadWithTheLearnersTextsAndRoutinesInWeeks() {
        val backup = read("2.0.0-beta.2.ouilearn")
        assertEquals(2, backup.version)
        assertEquals(setOf("Text", "Course", "Written", "Kept"), backup.freeNotes.map { it.kind }.toSet())
        val text = backup.freeNotes.single { it.kind == NoteKind.Text.name }
        val paragraphs = listOf(OwnParagraph("Où sont les enfants ?", "Where are the children?"), OwnParagraph("Ils jouent au parc."))
        assertEquals(OwnText("Au parc", paragraphs, "At the park", Level.A1, "Mme Roy"), OwnTextForm.ofSaved(text.title, text.text))
        val note = backup.freeNotes.single { it.kind == NoteKind.Course.name }
        val course = CourseForm.ofSaved(note.title, note.text)
        assertEquals(listOf(1 to 20_829L, 2 to 20_836L), course.weeks.map { it.number to it.start })
        assertEquals(listOf("Food", "A week off"), course.weeks.map { it.about })
        assertEquals(listOf(RoutineKind.LeOuLa to null, RoutineKind.NamedText to text.id), course.week(1)?.items?.map { it.kind to it.of })
        val routine = Routine.decode(assertNotNull(backup.settings["routine"]))
        assertEquals(note.id to 1, routine.course to routine.week)
    }

    /** With what an update has already done once, so that a restore doesn't do it again. */
    @Test
    fun backupsFrom211HoldWhatTheUpdateHasDone() {
        val backup = read("2.1.1.ouilearn")
        assertEquals(setOf("avoir-chaud", "avoir-froid"), backup.cards.map { it.entryId }.filter { it.startsWith("avoir-") }.toSet())
        val activity = assertNotNull(backup.activity)
        assertTrue(activity.cardsSplit && activity.asksRaised)
        assertEquals(5, activity.pairsSplit)
        assertEquals(mapOf("show_explicit_meanings" to "false", "easier_follows_pace" to "true", "follow_fold" to "true"), backup.settings - read("2.0.0-notes.ouilearn").settings.keys)
        assertEquals(bytes("2.1.1.ouilearn").decodeToString(), BackupFile.encodeJson(backup))
    }

    /** With the right answers in Small words and Which tense?, and that the cards for them were marked for a learner past A1. */
    @Test
    fun backupsFrom230HoldSmallWordsAndFinishedLevels() {
        val backup = read("2.3.0.ouilearn")
        assertEquals(setOf("mot-je", "mot-chez"), backup.cards.map { it.entryId }.filter { it.startsWith("mot-") }.toSet())
        val activity = assertNotNull(backup.activity)
        assertEquals(6, activity.smallWordsRight)
        assertEquals(4, activity.whichTenseRight)
        assertTrue(activity.smallWordsKnown)
        assertEquals(listOf("true", "A1", "true", "true"), listOf("share_phrases", "finished_levels", "culture_open", "mix_levels").map { backup.settings[it] })
        val beside = Routine.decodeAll(backup.settings["saved_routines"]).single()
        assertEquals("French 102" to 1, beside.name to beside.beside)
        assertEquals(listOf(RoutineKind.SmallWords, RoutineKind.WhichTense), beside.items.map { it.kind })
        assertEquals(backup.settings["saved_routines"], Routine.encodeAll(listOf(beside)))
        val trainers = assertNotNull(backup.trainers)
        assertEquals(setOf("conjugation_practice", "phrase_practice", "gender_practice", "small_words_practice", "which_tense_practice"), trainers.keys)
        assertEquals(mapOf("groups" to "depuis,si", "answering" to "choose_then_type", "length" to "Round", "answers" to "si=1101"), trainers["which_tense_practice"])
        assertEquals(mapOf("practice" to "Endings"), trainers["gender_practice"])
        assertEquals(listOf("Present,Imparfait", "20", "Imparfait=1"), listOf("tenses", "length", "right_by_tense").map { trainers["conjugation_practice"]?.get(it) })
        assertEquals(listOf("ls-a1-greetings-a-demain"), backup.sentencesOut)
        assertEquals(listOf(8, 9, 140), backup.lessons.first { it.id == "a1-greetings" }.run { listOf(correct, total, points) })
        assertEquals(bytes("2.3.0.ouilearn").decodeToString(), BackupFile.encodeJson(backup))
    }

    /** One without free notes keeps the format that every version since 0.1.0 reads. */
    @Test
    fun onlyFreeNotesRaiseTheVersion() {
        assertEquals(1, Backup.versionFor(emptyList()))
        assertEquals(2, Backup.versionFor(listOf(BackupNote("note-1", "a"))))
        val dated = read("1.1.0.ouilearn").copy(noteDates = mapOf("lx-chose-noun" to BackupNoteDate(5)))
        assertEquals(1, BackupFile.decodeJson(BackupFile.encodeJson(dated)).version)
        assertTrue("freeNotes" !in BackupFile.encodeJson(dated))
    }

    @Test
    fun backupsBefore200HaveNoDatesFreeNotesOrRestDays() {
        val backup = read("1.1.0.ouilearn")
        assertEquals(emptyMap(), backup.noteDates)
        assertEquals(emptyList(), backup.freeNotes)
        assertNull(assertNotNull(backup.activity).restDays)
    }

    @Test
    fun backupsBefore101HaveNoGoalDays() {
        listOf("1.0.0-rc.11.ouilearn", "1.0.0-rc.12.ouilearn", "1.0.0-rc.17.ouilearn").forEach {
            val activity = assertNotNull(read(it).activity, it)
            assertNull(activity.goalDays, it)
            assertNull(activity.goalDaysThrough, it)
        }
    }

    @Test
    fun backupsBefore100Rc16HaveNoTrainerCounts() {
        val activity = assertNotNull(read("1.0.0-rc.12.ouilearn").activity)
        assertEquals(listOf(0, 0, 0), listOf(activity.expressionsRight, activity.constructionsRight, activity.linkingRight))
    }

    @Test
    fun backupsBefore100Rc12HaveNoRoutineDaysOrLessonMarks() {
        assertEquals(emptyList(), assertNotNull(read("1.0.0-rc.11.ouilearn").activity).routineDays)
        assertEquals(emptyMap(), read("1.0.0-rc.11.ouilearn").lessonMarks)
    }

    @Test
    fun backupsBefore100Rc11HaveNoPracticeCounts() {
        listOf("0.1.0-alpha.ouilearn", "0.3.0-alpha.ouilearn", "0.4.0-alpha.ouilearn").forEach {
            assertNull(read(it).activity, it)
        }
    }

    @Test
    fun aBackupFromANewerVersionOfTheSameFormatLoads() {
        val newer = bytes("0.4.0-alpha.ouilearn").decodeToString()
            .replaceFirst("\"cards\":[", "\"somethingNew\":{\"a\":[1,2]},\"cards\":[")
            .replaceFirst("\"priority\":0}", "\"priority\":0,\"alsoNew\":true}")
        assertEquals(read("0.4.0-alpha.ouilearn").cards, BackupFile.decodeJson(newer).cards)
    }

    @Test
    fun aBackupInANewerFormatIsRefused() {
        val future = bytes("0.4.0-alpha.ouilearn").decodeToString().replaceFirst("\"version\":1", "\"version\":3")
        val error = assertFailsWith<BackupException.Unsupported> { BackupFile.decodeJson(future) }
        assertEquals("Made by a newer version of OuiLearn", error.message)

        val incompatible = """{"format":"ouilearn-backup","version":3,"cards":"not-a-list"}"""
        val incompatibleError = assertFailsWith<BackupException.Unsupported> { BackupFile.decodeJson(incompatible) }
        assertEquals("Made by a newer version of OuiLearn", incompatibleError.message)
    }

    /** Some text editors put a byte-order mark at the start of a file they save. */
    @Test
    fun aBackupSavedAgainWithAByteOrderMarkLoads() {
        val plain = bytes("1.0.0-rc.17.ouilearn")
        val marked = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + plain
        assertEquals(codec.decode(plain), codec.decode(marked))
        assertTrue(BackupFile.looksLikeBackup(marked.copyOf(BackupFile.START_BYTES)))
    }

    @Test
    fun aFileIsToldFromABackupByItsFirstBytes() {
        fun looks(start: String) = BackupFile.looksLikeBackup(start.encodeToByteArray())
        assertTrue(looks("{\"format\":"))
        assertTrue(looks(" \r\n\t{"))
        assertTrue(looks("OUIB\u0001"))
        assertTrue(BackupFile.looksLikeBackup(bytes("0.4.0-alpha-encrypted.ouilearn").copyOf(BackupFile.START_BYTES)))
        assertTrue(BackupFile.looksLikeBackup(bytes("1.0.1-gzipped.ouilearn").copyOf(BackupFile.START_BYTES)))
        assertTrue(!looks(""))
        assertTrue(!looks("    "))
        assertTrue(!looks("[1, 2]"))
        assertTrue(!looks("#separator:tab"))
        assertTrue(!BackupFile.looksLikeBackup(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())))
    }

    /** 1.0.1.ouilearn gzipped outside the app, so each platform reads gzip it didn't write itself. */
    @Test
    fun aGzippedBackupReadsAsItsJson() {
        assertTrue(BackupFile.isGzipped(bytes("1.0.1-gzipped.ouilearn")))
        assertTrue(!codec.isEncrypted(bytes("1.0.1-gzipped.ouilearn")))
        assertEquals(read("1.0.1.ouilearn"), read("1.0.1-gzipped.ouilearn"))
        val cut = bytes("1.0.1-gzipped.ouilearn").let { it.copyOf(it.size / 2) }
        assertFailsWith<BackupException.Unsupported> { codec.decode(cut) }
    }

    @Test
    fun aCompressedBackupIsItsJsonGzipped() {
        val backup = read("1.0.1.ouilearn")
        val packed = codec.encode(backup, compress = true)
        assertTrue(BackupFile.isGzipped(packed) && !codec.isEncrypted(packed))
        assertTrue(BackupFile.looksLikeBackup(packed.copyOf(BackupFile.START_BYTES)))
        assertEquals(backup, codec.decode(packed))
        assertTrue(packed.size < bytes("1.0.1.ouilearn").size / 2, "${packed.size} bytes")
        // Without compression the file is the JSON itself, which every version reads.
        assertEquals(BackupFile.encodeJson(backup), codec.encode(backup, compress = false).decodeToString())
    }

    @Test
    fun phraseTrainerCountsAreWrittenOnlyOnceThereAreAny() {
        val backup = read("1.0.0-rc.12.ouilearn")
        val activity = assertNotNull(backup.activity).copy(expressionsRight = 4, linkingRight = 21, smallWordsRight = 6, whichTenseRight = 9)
        val json = BackupFile.encodeJson(backup.copy(activity = activity))
        assertTrue("\"expressionsRight\":4" in json && "\"linkingRight\":21" in json && "\"smallWordsRight\":6" in json && "\"whichTenseRight\":9" in json && "constructionsRight" !in json, json)
        assertEquals(activity, BackupFile.decodeJson(json).activity)
    }

    /** A backup without it is from before two regional words had a card each, so its progress is copied. */
    @Test
    fun splitCardsAreNotedOnlyOnceTheyHaveBeenSplit() {
        val backup = read("1.0.0-rc.12.ouilearn")
        val activity = assertNotNull(backup.activity)
        assertEquals(false, activity.cardsSplit)
        assertTrue("cardsSplit" !in BackupFile.encodeJson(backup))
        val json = BackupFile.encodeJson(backup.copy(activity = activity.copy(cardsSplit = true)))
        assertEquals(true, BackupFile.decodeJson(json).activity?.cardsSplit)
    }

    /** A backup without it is from before cards of two phrases were split, so its progress is copied. */
    @Test
    fun splitPairsAreCountedOnceTheyHaveBeenSplit() {
        val backup = read("1.0.0-rc.12.ouilearn")
        val activity = assertNotNull(backup.activity)
        assertEquals(0, activity.pairsSplit)
        assertTrue("pairsSplit" !in BackupFile.encodeJson(backup))
        val json = BackupFile.encodeJson(backup.copy(activity = activity.copy(pairsSplit = 5)))
        assertEquals(5, BackupFile.decodeJson(json).activity?.pairsSplit)
    }

    /** A backup without it is from before lists of words, so the words it has waiting were asked for one by one. */
    @Test
    fun raisedAsksAreNotedOnlyOnceTheyHaveBeenRaised() {
        val backup = read("1.0.0-rc.12.ouilearn")
        val activity = assertNotNull(backup.activity)
        assertEquals(false, activity.asksRaised)
        assertTrue("asksRaised" !in BackupFile.encodeJson(backup))
        val json = BackupFile.encodeJson(backup.copy(activity = activity.copy(asksRaised = true)))
        assertEquals(true, BackupFile.decodeJson(json).activity?.asksRaised)
    }

    /** A backup without it has no cards for small words, so a learner past A1 has them marked known. */
    @Test
    fun knownSmallWordsAreNotedOnlyOnceTheyAreMarked() {
        val backup = read("2.1.1.ouilearn")
        val activity = assertNotNull(backup.activity)
        assertEquals(false, activity.smallWordsKnown)
        val json = BackupFile.encodeJson(backup.copy(activity = activity.copy(smallWordsKnown = true)))
        assertEquals(true, BackupFile.decodeJson(json).activity?.smallWordsKnown)
    }

    /** Null and empty aren't the same: a restore clears the trainers of a learner who set up none, and leaves them alone for an older backup. */
    @Test
    fun backupsBefore230SayNothingOfTheTrainers() {
        val old = read("2.1.1.ouilearn")
        assertNull(old.trainers)
        assertEquals(emptyList(), old.sentencesOut)
        assertEquals(emptyMap(), BackupFile.decodeJson(BackupFile.encodeJson(old.copy(trainers = emptyMap()))).trainers)
    }

    /** When the format gains a field, add a backup from that version and point this test at it. */
    @Test
    fun theAppWritesTheNewestFormat() {
        val backup = read("2.0.0-notes.ouilearn")
        assertEquals(backup, codec.decode(codec.encode(backup)))
        assertEquals(bytes("2.0.0-notes.ouilearn").decodeToString(), BackupFile.encodeJson(backup))
        // One without free notes, note dates, or rest days is written as 1.0.1 wrote it.
        assertEquals(bytes("1.0.1.ouilearn").decodeToString(), BackupFile.encodeJson(read("1.0.1.ouilearn")))
        // A backup without the days the goal was met is written as it was, without them.
        assertEquals(bytes("1.0.0-rc.17.ouilearn").decodeToString(), BackupFile.encodeJson(read("1.0.0-rc.17.ouilearn")))
    }
}
