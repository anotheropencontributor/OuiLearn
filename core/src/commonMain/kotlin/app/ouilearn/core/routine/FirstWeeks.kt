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

package app.ouilearn.core.routine

import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.lessons.Lesson
import app.ouilearn.core.lessons.Lessons
import app.ouilearn.core.lessons.NextStep
import app.ouilearn.core.reading.ReadingLibrary
import app.ouilearn.core.reading.ReadingText
import app.ouilearn.core.text.VerbTense

/**
 * A plan for a learner's first two weeks. The flashcards are on every day, and most days add one thing: a
 * lesson, a short text, or ten answers of practice. The day after always brings something else.
 */
class FirstWeeks(
    private val level: Level,
    private val region: Region,
    private val lessons: List<Lesson>,
    private val texts: List<ReadingText>,
    /** The lessons done and the texts read already, which the plan leaves out. */
    private val lessonsDone: Set<String>,
    private val textsRead: Set<String>,
    private val startedShare: (Lesson) -> Float,
) {
    /**
     * The two weeks from [today] on, called [name], each saying what it is [about]. A week runs from the day of
     * the week it starts on, so nobody waits for a Monday to begin.
     */
    fun startingOn(today: Long, name: String, about: List<String>): Course {
        val lessons = lessonsInOrder().iterator()
        val practices = practice()
        val aboutCulture = culture().take(days().sumOf { week -> week.count { it == CULTURE } }).toList()
        val culture = aboutCulture.iterator()
        val texts = textsInOrder(aboutCulture).iterator()
        return Course(
            name,
            days().mapIndexed { week, days ->
                val start = today + 7 * week
                // In the order of the days they come on.
                val practice = practices[week].copy(days = days.indices.filter { days[it] == PRACTICE }.map { Routine.isoDayOf(start + it) }.toSet())
                val steps = days.mapIndexedNotNull { at, what ->
                    val day = setOf(Routine.isoDayOf(start + at))
                    when (what) {
                        LESSON -> lessons.nextOrNull()?.let { RoutineItem(RoutineKind.NamedLesson, of = it, days = day) }
                        TEXT -> texts.nextOrNull()?.let { RoutineItem(RoutineKind.NamedText, of = it, days = day) }
                        CULTURE -> (culture.nextOrNull() ?: texts.nextOrNull())?.let { RoutineItem(RoutineKind.NamedText, of = it, days = day) }
                        PRACTICE -> practice
                        else -> null
                    }
                }
                CourseWeek(number = week + 1, start = start, about = about.getOrNull(week), items = CARDS + steps.distinct())
            },
        )
    }

    private fun Iterator<String>.nextOrNull(): String? = if (hasNext()) next() else null

    /**
     * What each day of the two weeks adds to the cards. Grammar comes first below B2. From B2 on, more of what is
     * new is in the texts. One text a week is about culture, but at A1 the first week keeps its very short text,
     * half as long as those about culture.
     */
    private fun days(): List<String> = when {
        level == Level.A1 -> listOf("LPLPLT-", "LPLTLPC")
        level < Level.B2 -> listOf("LPLPLC-", "LPLTLPC")
        else -> listOf("TPLPCL-", "TPLTPLC")
    }

    /** The practice of each week, a kind for each so that neither gets dull. */
    private fun practice(): List<RoutineItem> = when (level) {
        // The present once its lesson is done or in the first week. Until then the expressions, which the first lessons teach.
        Level.A1 -> listOf(
            RoutineItem(RoutineKind.LeOuLa, ANSWERS),
            if (knowsPresent()) RoutineItem(RoutineKind.Conjugation, ANSWERS, of = VerbTense.Present.name) else RoutineItem(RoutineKind.Expressions, ANSWERS),
        )
        Level.A2 -> listOf(RoutineItem(RoutineKind.Conjugation, ANSWERS), RoutineItem(RoutineKind.LeOuLa, ANSWERS))
        Level.B1 -> listOf(RoutineItem(RoutineKind.Conjugation, ANSWERS), RoutineItem(RoutineKind.Expressions, ANSWERS))
        Level.B2 -> listOf(RoutineItem(RoutineKind.Expressions, ANSWERS), RoutineItem(RoutineKind.LinkingWords, ANSWERS))
        Level.C1, Level.C2 -> listOf(RoutineItem(RoutineKind.Constructions, ANSWERS), RoutineItem(RoutineKind.LinkingWords, ANSWERS))
    }

    private fun knowsPresent(): Boolean {
        val lesson = Lessons.teaching(VerbTense.Present, lessons)?.id ?: return true
        return lesson in lessonsDone || lesson in lessonsInOrder().take(days().first().count { it == LESSON })
    }

    /** The lessons Today would suggest one after the other, each once those before it are done. */
    private fun lessonsInOrder(): Sequence<String> = sequence {
        val done = lessonsDone.toMutableSet()
        while (true) {
            val next = NextStep.lesson(lessons, level, done, startedShare) ?: return@sequence
            done += next.id
            yield(next.id)
        }
    }

    /** Short texts not read yet, those that suit the learner's region first. */
    private fun textsInOrder(without: List<String>): Sequence<String> = sequence {
        val read = (textsRead + without).toMutableSet()
        while (true) {
            val unread = ReadingLibrary.daily(texts, level, read).filter { it.id !in read }
            val next = unread.firstOrNull { ReadingLibrary.suits(it, region) } ?: unread.firstOrNull() ?: return@sequence
            read += next.id
            yield(next.id)
        }
    }

    /** The texts about culture at the learner's level that aren't read yet, but for the other region's. */
    private fun culture(): Sequence<String> =
        texts.filter { it.culture != null && it.level == level && it.id !in textsRead && ReadingLibrary.suits(it, region) }.asSequence().map { it.id }

    private companion object {
        // A step in a week says its days, also when they are all of them.
        val CARDS = Routine.DEFAULT_ITEMS.map { it.copy(days = Routine.ALL_DAYS) }

        const val LESSON = 'L'
        const val PRACTICE = 'P'
        const val TEXT = 'T'
        const val CULTURE = 'C'

        /** Right answers for a day of practice, which is a few minutes. */
        const val ANSWERS = 10
    }
}
