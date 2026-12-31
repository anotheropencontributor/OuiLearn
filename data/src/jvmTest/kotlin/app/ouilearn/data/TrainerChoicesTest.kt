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

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import app.ouilearn.core.backup.Backup
import app.ouilearn.core.backup.BackupCodec
import app.ouilearn.core.conjugation.ConjugationMode
import app.ouilearn.core.deck.Level
import app.ouilearn.core.lessons.LessonScore
import app.ouilearn.core.phrases.PhraseExercise
import app.ouilearn.core.phrases.PhraseKind
import app.ouilearn.core.smallwords.WordGroup
import app.ouilearn.core.text.VerbTense
import app.ouilearn.core.whichtense.TenseGroup
import app.ouilearn.data.db.OuiDatabase
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** What a backup carries beside the cards: the choices in the trainers, and the sentences that were taken out. */
class TrainerChoicesTest {
    private class Device(val folder: File, val database: OuiDatabase, val store: DataStore<Preferences>) {
        fun open() = AppData(
            database = database,
            settingsStore = store,
            assets = SourceAssets(),
            files = PathFiles,
            versionName = "test",
            store = { name -> FileKeyValueStore(File(folder, "$name.json").path) },
            log = { message, error -> throw AssertionError(message, error) },
        )

        var app = open()

        /** As when the app is closed and opened again. */
        suspend fun reopen(): AppData {
            app.quit()
            app = open()
            app.start().join()
            return app
        }

        suspend fun backup(change: (Backup) -> Backup = { it }): String {
            val file = File(folder, "backup.ouilearn")
            app.backups.export(file.path, null)
            val codec = BackupCodec()
            file.writeBytes(codec.encode(change(codec.decode(file.readBytes(), null))))
            return file.path
        }
    }

    private val devices = ArrayList<Device>()

    private fun device() = Device(tempDir(), memoryDatabase(), testSettingsStore()).also {
        devices += it
        runBlocking { it.app.start().join() }
    }

    @After
    fun tearDown() = devices.forEach {
        runBlocking { it.app.quit() }
        it.database.close()
    }

    private fun AppData.choose() {
        conjugationSetup.update {
            it.copy(mode = ConjugationMode.entries.last(), typing = false, tenses = setOf(VerbTense.Present, VerbTense.Imparfait), tensesPicked = true, commonVerbs = false, length = 20, choosing = Choosing.On)
        }
        repeat(3) { conjugationSetup.countRight(VerbTense.Imparfait) }
        phraseSetup.update(PhraseKind.LinkingWords) {
            it.copy(exercises = setOf(PhraseExercise.Function), exercisesPicked = true, typeGaps = true, typeGapsPicked = true, levels = setOf(Level.B1, Level.B2), levelsPicked = true, roundSize = 20)
        }
        genderSetup.choose(GenderPractice.Endings)
        smallWordsSetup.choose(SmallWordsPractice(WordGroup.entries.take(2).toSet(), typing = true, endless = true))
        whichTenseSetup.choose(WhichTensePractice(setOf(TenseGroup.Si, TenseGroup.SubjonctifPasse), TenseAnswering.Type, endless = true))
        listOf(true, false, true).forEach { whichTenseSetup.answered(TenseGroup.Si, it) }
    }

    private fun AppData.choices(): List<Any?> = listOf(
        conjugationSetup.choices.value, VerbTense.entries.map(conjugationSetup::rightIn), phraseSetup.choices.value, genderSetup.practice.value, smallWordsSetup.practice.value,
        whichTenseSetup.practice.value, whichTenseSetup.answers.value,
    )

    @Test
    fun aRestoreBringsTheChoicesOfEveryTrainer() = runBlocking {
        val one = device()
        val two = device()
        one.app.choose()
        two.app.genderSetup.choose(GenderPractice.Infinite)
        val chosen = one.app.choices()
        two.app.restore(one.backup(), null)
        assertEquals(chosen, two.app.choices())
        assertEquals("they are on the device's disk too", chosen, two.reopen().choices())
        assertEquals("and go into its own backups", chosen, one.also { it.app.restore(two.backup(), null) }.app.choices())
    }

    /** As with progress: what the backup's learner never set up is as in a new app. */
    @Test
    fun aTrainerNeverSetUpInTheBackupStartsAfresh() = runBlocking {
        val one = device()
        val two = device()
        val fresh = one.app.choices()
        two.app.choose()
        two.app.restore(one.backup { assertEquals(emptyMap<String, Any>(), it.trainers); it }, null)
        assertEquals(fresh, two.app.choices())
        assertFalse(two.app.conjugationSetup.isTouched)
    }

    @Test
    fun aBackupFromBefore230LeavesTheChoicesHere() = runBlocking {
        val one = device()
        one.app.choose()
        val chosen = one.app.choices()
        one.app.restore(one.backup { it.copy(trainers = null) }, null)
        assertEquals(chosen, one.app.choices())
    }

    @Test
    fun valuesOfADamagedOrLaterBackupGoToTheirDefaults() = runBlocking {
        val one = device()
        one.app.restore(
            one.backup {
                it.copy(
                    trainers = mapOf(
                        AppData.CONJUGATION to mapOf("mode" to "Sing", "typing" to "perhaps", "tenses" to "Present, FuturLointain,", "tenses_picked" to "true", "length" to "-7", "choosing" to "x", "right_by_tense" to "Present=900,Imparfait=-4,Nope=3,=,Futur"),
                        AppData.PHRASES to mapOf("Expressions_exercises" to "Function,Dance", "Expressions_levels" to "A1,Z9", "Expressions_levels_picked" to "true", "Expressions_round" to "100000"),
                        AppData.GENDER to mapOf("practice" to "Neuter"),
                        AppData.SMALL_WORDS to mapOf("length" to "Longer", "groups" to "nothing,", "typing" to "maybe"),
                        AppData.WHICH_TENSE to mapOf("length" to "Longer", "groups" to "nothing,", "answering" to "maybe", "answers" to "si=1x0,nothing=1,depuis=,="),
                        "a_later_trainer" to mapOf("a" to "b"),
                    ),
                )
            },
            null,
        )
        val conjugation = one.app.conjugationSetup.choices.value
        assertEquals(ConjugationChoices(tenses = setOf(VerbTense.Present), tensesPicked = true), conjugation)
        assertEquals(listOf(20, 0), listOf(VerbTense.Present, VerbTense.Imparfait).map(one.app.conjugationSetup::rightIn))
        val phrases = one.app.phraseSetup.choices(PhraseKind.Expressions)
        assertEquals(PhraseChoices.defaults(PhraseKind.Expressions).copy(levels = setOf(Level.A1), levelsPicked = true), phrases)
        assertNull(one.app.genderSetup.practice.value)
        assertEquals(SmallWordsPractice(), one.app.smallWordsSetup.practice.value)
        assertEquals(WhichTensePractice(), one.app.whichTenseSetup.practice.value)
        assertEquals(mapOf(TenseGroup.Si to listOf(true, false)), one.app.whichTenseSetup.answers.value)
    }

    /** Nothing ticked is known here, so what is ticked follows the level, as before the learner chose. */
    @Test
    fun choicesThatOnlyALaterVersionKnowsFollowTheLevel() = runBlocking {
        val one = device()
        one.app.restore(
            one.backup {
                it.copy(
                    trainers = mapOf(
                        AppData.CONJUGATION to mapOf("mode" to "Conjugate", "tenses" to "FuturLointain", "tenses_picked" to "true"),
                        AppData.PHRASES to mapOf("LinkingWords_exercises" to "", "LinkingWords_exercises_picked" to "true", "LinkingWords_levels" to "Z9", "LinkingWords_levels_picked" to "true"),
                        AppData.SMALL_WORDS to mapOf("length" to "Round", "groups" to "later"),
                    ),
                )
            },
            null,
        )
        assertEquals(ConjugationChoices(), one.app.conjugationSetup.choices.value)
        assertEquals(PhraseChoices.defaults(PhraseKind.LinkingWords), one.app.phraseSetup.choices(PhraseKind.LinkingWords))
        assertEquals(SmallWordsPractice(), one.app.smallWordsSetup.practice.value)
    }

    /** The choices are in files of their own, and the app can be closed between those, the cards, and the settings. */
    @Test
    fun aRestoreCutShortTakesTheChoicesOnTheNextStart() = runBlocking {
        val one = device()
        val two = device()
        one.app.choose()
        val chosen = one.app.choices()
        val before = two.app.choices()
        val backup = one.backup()
        assertTrue(runCatching { two.app.backups.import(backup, null, replaced = { error("closed") }) }.isFailure)
        assertEquals(before, two.app.choices())
        assertEquals(chosen, two.reopen().choices())
        // Once only: what the learner chooses after that stays.
        two.app.genderSetup.choose(GenderPractice.Round)
        assertEquals(GenderPractice.Round, two.reopen().genderSetup.practice.value)
    }

    private val lesson = "a1-greetings"

    /** Passes the lesson as its page does, and takes one of its sentences out again. */
    private suspend fun AppData.passAndTakeOut(): String {
        settings.update { it.copy(onboarded = true, lessonCards = true) }
        lessonProgress.record(lesson, LessonScore(5, 5))
        progress.flush()
        val out = study.joinLessonSentences(lesson).first()
        study.unprioritise(out)
        return out
    }

    private suspend fun AppData.queued(): Set<String> =
        database.entries().sentencesOf(lesson).filterTo(HashSet()) { id -> database.cards().forEntry(id).any { it.priority > 0 } }

    @Test
    fun aSentenceTakenOutStaysOutAfterARestore() = runBlocking {
        val one = device()
        val two = device()
        val out = one.app.passAndTakeOut()
        val queued = one.app.queued()
        assertTrue(queued.isNotEmpty() && out !in queued)
        val backup = one.backup { assertEquals(listOf(out), it.sentencesOut); it }
        for (device in listOf(one, two)) {
            device.app.restore(backup, null)
            assertEquals(queued, device.app.queued())
            device.reopen()
            assertEquals(queued, device.app.queued())
            assertEquals(emptySet<String>(), device.app.settings.sentencesOut())
        }
    }

    /** A sentence that came with an update isn't among those the backup left out, so it still joins. */
    @Test
    fun theOtherSentencesOfAPassedLessonStillJoin() = runBlocking {
        val one = device()
        val out = one.app.passAndTakeOut()
        val queued = one.app.queued()
        val new = queued.first()
        one.app.restore(one.backup { b -> b.copy(cards = b.cards.filter { it.entryId != new }) }, null)
        assertEquals(queued, one.app.queued())
        // One from before 2.3.0 can't say what was taken out.
        one.app.restore(one.backup { it.copy(sentencesOut = emptyList()) }, null)
        assertEquals(queued + out, one.app.queued())
    }

    @Test
    fun aSentenceStaysOutHoweverARestoreIsCutShort() = runBlocking {
        val one = device()
        val out = one.app.passAndTakeOut()
        val queued = one.app.queued()
        val new = queued.first()
        val backup = one.backup { b -> b.copy(cards = b.cards.filter { it.entryId != new }) }
        // Before its settings, and after them.
        for (cut in listOf<suspend (AppData) -> Unit>(
            { app -> assertTrue(runCatching { app.backups.import(backup, null, replaced = { error("closed") }) }.isFailure) },
            { app -> app.backups.import(backup, null) { false } },
        )) {
            val two = device()
            cut(two.app)
            two.reopen()
            assertEquals(queued, two.app.queued())
            assertFalse(out in two.app.queued())
            assertEquals(emptySet<String>(), two.app.settings.sentencesOut())
        }
    }

    /** Until the sentences of its lessons are in, a backup can't tell those from the ones taken out. */
    @Test
    fun aBackupAfterAnUnfinishedRestoreCallsNothingTakenOut() = runBlocking {
        val one = device()
        val two = device()
        one.app.passAndTakeOut()
        val new = one.app.queued().first()
        two.app.backups.import(one.backup { b -> b.copy(cards = b.cards.filter { it.entryId != new }) }, null) { false }
        two.backup { assertEquals(emptyList<String>(), it.sentencesOut); it }
        two.reopen()
        assertTrue(new in two.app.queued())
        Unit
    }

    /** One put back in after a restore is among the cards of the next backup. */
    @Test
    fun aSentencePutBackInAfterARestoreStaysIn() = runBlocking {
        val one = device()
        val two = device()
        val out = one.app.passAndTakeOut()
        val all = one.app.queued() + out
        two.app.restore(one.backup(), null)
        two.app.study.prioritise(out)
        assertEquals(all, two.reopen().queued())
        one.app.restore(two.backup { assertEquals(emptyList<String>(), it.sentencesOut); it }, null)
        assertEquals(all, one.app.queued())
    }

    /** With the setting off no lesson gives its sentences, so none of them was taken out. */
    @Test
    fun nothingIsTakenOutWhileSentencesAreNoCards() = runBlocking {
        val one = device()
        one.app.settings.update { it.copy(onboarded = true, lessonCards = false) }
        one.app.lessonProgress.record(lesson, LessonScore(5, 5))
        one.backup { assertEquals(emptyList<String>(), it.sentencesOut); it }
        Unit
    }

    /** Two devices that have each done the lesson: either backup keeps the points its own device had. */
    @Test
    fun aLessonsPointsComeWithABackup() = runBlocking {
        val one = device()
        val two = device()
        one.app.lessonProgress.record(lesson, LessonScore(14, 18))
        one.app.lessonProgress.record(lesson, LessonScore(8, 9))
        two.app.lessonProgress.record(lesson, LessonScore(8, 9))
        two.app.restore(one.backup(), null)
        val record = two.app.lessonProgress.records.value.getValue(lesson)
        assertEquals(LessonScore(8, 9) to 140, record.best to record.points)
        assertEquals(140, two.reopen().lessonProgress.records.value.getValue(lesson).points)
        // 2.2.0 reads the best run and writes no more than that.
        two.app.restore(two.backup { b -> b.copy(lessons = b.lessons.map { it.copy(points = 0) }) }, null)
        assertEquals(80, two.app.lessonProgress.records.value.getValue(lesson).points)
    }
}
