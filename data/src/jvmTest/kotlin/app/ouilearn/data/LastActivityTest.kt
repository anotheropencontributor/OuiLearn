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

import app.ouilearn.core.progress.IdChanges
import app.ouilearn.core.progress.IdTable
import app.ouilearn.core.reading.KnownWords
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** What Today goes back to, and what the learner picked there for the day. */
class LastActivityTest {
    private val file = File(tempDir(), "last_activity").path

    private fun open() = LastActivityStore(FileKeyValueStore(file))

    private val lesson = LastActivity(ActivityKind.Lesson, "a1-old")

    @Test
    fun theChoiceOfADayIsKeptAcrossStartsBesideTheLastActivity() {
        assertNull(open().chosen.value)
        open().choose(lesson, 20_000)
        open().record(ActivityKind.Gender)
        assertEquals(TodayChoice(lesson, 20_000), open().chosen.value)
        assertEquals(LastActivity(ActivityKind.Gender), open().current.value)
        open().choose(LastActivity(ActivityKind.Gender), 20_001)
        assertEquals(TodayChoice(LastActivity(ActivityKind.Gender), 20_001), open().chosen.value)
    }

    @Test
    fun aFinishedTrainerIsNoLongerTheChoice() {
        val phrases = LastActivity(ActivityKind.Phrases, "Expressions")
        open().choose(phrases, 20_000)
        open().finished(ActivityKind.Gender)
        open().finished(ActivityKind.Phrases, "LinkingWords")
        assertEquals(TodayChoice(phrases, 20_000), open().chosen.value)
        val store = open()
        store.finished(ActivityKind.Phrases, "Expressions")
        assertNull(store.chosen.value)
        assertNull(open().chosen.value)
        // The tenses of a round don't matter.
        store.choose(LastActivity(ActivityKind.Conjugation, "PasseCompose"), 20_000)
        store.finished(ActivityKind.Conjugation)
        assertNull(open().chosen.value)
    }

    @Test
    fun aRenamedLessonIsFollowedInBoth() {
        val store = open()
        store.record(ActivityKind.Lesson, "a1-old")
        store.choose(lesson, 20_000)
        store.rename(IdChanges(lessons = IdTable(renamed = mapOf("a1-old" to "a1-new"))))
        assertEquals("a1-new", open().current.value?.targetId)
        assertEquals(TodayChoice(LastActivity(ActivityKind.Lesson, "a1-new"), 20_000), open().chosen.value)
    }

    @Test
    fun theWordsKnownInTextsAreThereAtTheNextStart() {
        val known = mapOf("fable" to KnownWords(30, 80), "conte" to KnownWords(0, 60))
        open().keepKnownInTexts(known)
        assertEquals(known, open().knownInTexts.value)
        // A line that makes no sense is passed over.
        FileKeyValueStore(file).edit { putStringSet(LastActivityStore.KEY_KNOWN, setOf("fable 30 80", "conte 9 0", "ode 9 8", "note", "mot x y")) }
        assertEquals(mapOf("fable" to KnownWords(30, 80)), open().knownInTexts.value)
        open().clear()
        assertEquals(emptyMap<String, KnownWords>(), open().knownInTexts.value)
    }

    @Test
    fun aLessonIsOfferedForTwoWeeksAfterItWasOpened() {
        var today = 20_000L
        fun open() = LastActivityStore(FileKeyValueStore(file)) { today }
        open().record(ActivityKind.Lesson, "a1-old")
        today += 13
        assertEquals(LeftLesson("a1-old", 20_000), open().leftLesson())
        // A new ID doesn't start the two weeks again.
        open().rename(IdChanges(lessons = IdTable(renamed = mapOf("a1-old" to "a1-new"))))
        assertEquals(LeftLesson("a1-new", 20_000), open().leftLesson())
        today += 1
        assertNull(open().leftLesson())
        open().record(ActivityKind.Lesson, "a1-new")
        assertEquals(LeftLesson("a1-new", today), open().leftLesson())
        // A clock that was ahead doesn't keep it longer.
        today -= 5
        assertEquals(LeftLesson("a1-new", today), open().leftLesson())
        open().record(ActivityKind.Gender)
        assertNull(open().leftLesson())
    }

    @Test
    fun aLessonKeptByAnEarlierVersionGetsTheDayItIsFirstSeenOn() {
        FileKeyValueStore(file).edit {
            putString("kind", "Lesson")
            putString("target", "a1-old")
        }
        assertEquals(LeftLesson("a1-old", 20_000), LastActivityStore(FileKeyValueStore(file)) { 20_000 }.leftLesson())
        assertNull(LastActivityStore(FileKeyValueStore(file)) { 20_014 }.leftLesson())
    }

    @Test
    fun aResetForgetsBoth() {
        val store = open()
        store.record(ActivityKind.Lesson, "a1-old")
        store.choose(lesson, 20_000)
        store.clear()
        assertNull(store.current.value)
        assertNull(store.chosen.value)
        assertNull(open().chosen.value)
    }
}
