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

package app.ouilearn.ui.share

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.ouilearn.core.lessons.Lesson
import app.ouilearn.core.routine.Course
import app.ouilearn.core.routine.CourseWeek
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.routine.RoutineStep
import app.ouilearn.core.routine.done
import app.ouilearn.core.routine.topics
import app.ouilearn.data.DataServices
import app.ouilearn.data.HandedOver
import app.ouilearn.data.Settings
import app.ouilearn.data.SharedWord
import app.ouilearn.data.SharedWords
import app.ouilearn.data.weekInUse
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate

/** What a routine in weeks has for a picture, in one [week] or in all of them, before the learner changes it. */
data class SharedCourse(
    val course: Course,
    /** Null for the whole routine. */
    val week: CourseWeek?,
    /** The number of the week in use, whatever the date, or null when none is. */
    val now: Int?,
    val lessons: List<SharedTitle>,
    val texts: List<SharedTitle>,
    /** How many lessons and texts there are, done or not. */
    val lessonsAsked: Int,
    val textsAsked: Int,
    /** Words the learner knows from the topics it practises. */
    val topicWords: Int,
    val placed: PlacedWords,
    val choices: List<SharedWord>,
) {
    val isEmpty: Boolean get() = lessons.isEmpty() && texts.isEmpty() && topicWords == 0
}

data class CourseShareState(
    val today: LocalDate? = null,
    /** The whole routine, then each week with something in it. Null until they are read. */
    val pictures: List<SharedCourse>? = null,
    val at: Int = 0,
    val parts: Set<SharePart> = setOf(SharePart.Words, SharePart.Lessons, SharePart.Texts, SharePart.OutOf),
) {
    val shown: SharedCourse? get() = pictures?.getOrNull(at)

    /** A routine with one week has nothing to choose between. */
    val hasWeeks: Boolean get() = pictures.orEmpty().size > 1
}

/** The picture of the routine in weeks kept under [id]. It opens on the whole of it, or on the week [start]. */
class CourseShareViewModel(private val id: String, private val start: Int?, private val data: DataServices) : ViewModel() {
    private val _state = MutableStateFlow(CourseShareState())
    val state: StateFlow<CourseShareState> = _state.asStateFlow()

    /** The week last looked at, to come back to. */
    private var lastWeek = 0

    init {
        viewModelScope.launch {
            val read = withContext(Dispatchers.IO) { read() }
            fun at(week: Int?): Int? = read.indexOfFirst { it.week != null && it.week.number == week }.takeIf { it > 0 }
            // The week in use comes first, or one before it while nothing of it is done yet.
            val now = read.firstOrNull()?.now
            lastWeek = at(start) ?: at(now) ?: read.indexOfLast { it.week != null && it.week.number < (now ?: Int.MAX_VALUE) }.takeIf { it > 0 } ?: read.lastIndex
            val today = data.share.today()
            _state.update { it.copy(today = today, pictures = read, at = at(start) ?: 0) }
        }
    }

    fun showWeeks(weeks: Boolean) = show(if (weeks) lastWeek else 0)

    /** An arrow can be tapped again before it greys out, so a step past either end does nothing. */
    fun step(by: Int) {
        if (_state.value.at + by > 0) show(_state.value.at + by)
    }

    private fun show(at: Int) {
        if (at !in _state.value.pictures.orEmpty().indices) return
        if (at > 0) lastWeek = at
        _state.update { it.copy(at = at) }
    }

    fun toggle(part: SharePart) = _state.update { it.copy(parts = if (part in it.parts) it.parts - part else it.parts + part) }

    fun choose(slot: Int?, word: SharedWord) = _state.update { s ->
        s.copy(pictures = s.pictures?.mapIndexed { i, one -> if (i == s.at) one.copy(placed = one.placed.with(slot, word)) else one })
    }

    suspend fun save(file: String, png: ByteArray): HandedOver = data.files.keep(file, png)

    private suspend fun read(): List<SharedCourse> {
        val course = data.courses.get(id) ?: return emptyList()
        val inUse = data.settings.current().routineOf(id)
        // A week that a shorter version of the routine no longer has can still be in use.
        val now = inUse?.week?.takeIf { course.week(it) != null }
        val from = Sources(
            done = data.share.done(),
            lessons = data.content.lessons().lessons.associateBy { it.id },
            texts = data.content.reading().texts.associate { it.id to it.title } + data.texts.all().associate { it.id to it.title },
            topics = data.content.topics().associate { it.id to it.entries },
            heavy = data.content.heavy(),
        )
        val whole = from.picture(course, null, now, inUse)
        if (whole.isEmpty) return emptyList()
        if (course.weeks.size == 1) return listOf(whole)
        // A later week is there too, for whoever works ahead.
        return listOf(whole) + course.weeks.map { from.picture(course, it, now, inUse) }.filterNot { it.isEmpty }
    }

    private inner class Sources(
        val done: Set<RoutineStep>,
        val lessons: Map<String, Lesson>,
        val texts: Map<String, String>,
        val topics: Map<String, List<String>>,
        val heavy: Set<String>,
    ) {
        suspend fun picture(course: Course, week: CourseWeek?, now: Int?, inUse: Routine?): SharedCourse {
            val weeks = if (week == null) course.weeks else listOf(week)
            val steps = course.done(done, inUse, weeks) { it.of in if (it.kind == RoutineKind.NamedLesson) lessons else texts }
            val finished = steps.done.filter { it.kind == RoutineKind.NamedLesson }.mapNotNull { lessons[it.of] }
            val read = steps.done.filter { it.kind == RoutineKind.NamedText }.mapNotNull { texts[it.of] }
            val practised = data.deck.knownAmong(course.topics(weeks).flatMap { topics[it].orEmpty() }.distinct())
            val taught = finished.flatMap { it.words }.distinct()
            val known = practised + data.deck.knownAmong(taught)
            // Mixed in a way that stays the same, so that the picture is the same each time.
            val mixed = (practised + taught).sorted().shuffled(Random(week?.number ?: 0))
            val words = data.deck.shared(mixed, heavy)
            val (mine, others) = words.partition { it.id in known }
            val shown = SharedWords.choose(mine, others, SharedWords.SHOWN)
            val left = (mine + others).filter { word -> shown.none { it.french == word.french } }
            return SharedCourse(
                course = course,
                week = week,
                now = now,
                lessons = finished.map { SharedTitle(it.title, it.titleFr ?: it.title) },
                texts = read.map { SharedTitle(it, it) },
                lessonsAsked = steps.asked(RoutineKind.NamedLesson),
                textsAsked = steps.asked(RoutineKind.NamedText),
                topicWords = practised.size,
                placed = PlacedWords(shown, SharedWords.keep(left, shown)),
                choices = words.sortedBy { it.french.substringAfter(' ') },
            )
        }
    }
}

/** The routine in use when it is a week of the course [id]. */
internal fun Settings.routineOf(id: String): Routine? = weekInUse(id).takeIf { routine.enabled }
