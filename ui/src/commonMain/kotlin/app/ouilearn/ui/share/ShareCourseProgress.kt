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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.core.routine.CourseDone
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.routine.RoutineStep
import app.ouilearn.core.routine.done
import app.ouilearn.core.routine.topics
import app.ouilearn.data.KeptCourse
import app.ouilearn.ui.EnglishChoice
import app.ouilearn.ui.components.ConnectedChoice
import app.ouilearn.ui.components.ConnectedChoices
import app.ouilearn.ui.components.PageRow
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.grouped
import app.ouilearn.ui.components.inWords
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.share_chip_lessons
import app.ouilearn.ui.res.share_chip_out_of
import app.ouilearn.ui.res.share_chip_texts
import app.ouilearn.ui.res.share_chip_words
import app.ouilearn.ui.res.share_course_count
import app.ouilearn.ui.res.share_course_empty
import app.ouilearn.ui.res.share_course_lessons
import app.ouilearn.ui.res.share_course_lessons_of
import app.ouilearn.ui.res.share_course_line
import app.ouilearn.ui.res.share_course_some_words
import app.ouilearn.ui.res.share_course_texts
import app.ouilearn.ui.res.share_course_texts_of
import app.ouilearn.ui.res.share_course_unnamed
import app.ouilearn.ui.res.share_course_week
import app.ouilearn.ui.res.share_course_week_line
import app.ouilearn.ui.res.share_course_week_title
import app.ouilearn.ui.res.share_course_words
import app.ouilearn.ui.res.share_keep
import app.ouilearn.ui.res.share_lesson
import app.ouilearn.ui.res.share_lessons
import app.ouilearn.ui.res.share_sofar
import app.ouilearn.ui.res.share_text
import app.ouilearn.ui.res.share_texts
import app.ouilearn.ui.res.share_title
import app.ouilearn.ui.res.share_week
import app.ouilearn.ui.routine.rememberNamed
import app.ouilearn.ui.routine.weekTitle
import app.ouilearn.ui.routine.weeksText
import app.ouilearn.ui.theme.Spacing
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The way from the page of a routine in weeks to the picture of what the learner has done in it, with how
 * far they are. It isn't there while nothing of [kept] is in use or done, as for someone who only wrote it
 * for a class, nor for a routine without lessons, texts, and topics, which has nothing to count.
 */
@Composable
internal fun ShareCourseProgress(kept: KeptCourse, inUse: Routine?, done: Set<RoutineStep>?, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val course = kept.course
    val steps = remember(course) { Routine(items = course.weeks.flatMap { it.items }.filter { it.kind.named }.distinctBy { it.step }) }
    val here = rememberNamed(steps)?.keys
    if (here == null || done == null) return
    val count = remember(course, inUse, done, here) { course.done(done, inUse) { it in here } }
    if (count.asked.isEmpty() && course.topics().isEmpty() || inUse == null && count.done.isEmpty()) return
    val line = countLine(count).takeIf { count.done.isNotEmpty() } ?: stringResource(Res.string.share_course_line)
    PageRow(Icons.Outlined.Image, stringResource(Res.string.share_title), onOpen, modifier, line)
}

/** The same for the week [number] alone, on its own page, once something of it is done. */
@Composable
internal fun ShareWeekProgress(kept: KeptCourse, number: Int, inUse: Routine?, done: Set<RoutineStep>?, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val week = kept.course.week(number) ?: return
    if (done == null || kept.course.done(done, inUse, listOf(week)).done.isEmpty()) return
    PageRow(Icons.Outlined.Image, stringResource(Res.string.share_course_week_title, number), onOpen, modifier, stringResource(Res.string.share_course_week_line))
}

/** "9 of 24 lessons, 3 of 8 texts" */
@Composable
private fun countLine(count: CourseDone): String = listOf(RoutineKind.NamedLesson, RoutineKind.NamedText)
    .filter { count.asked(it) > 0 }
    .map { counted(count.done(it), label(it, count.done(it), count.asked(it))) }
    .joinToString(", ")

@Composable
private fun counted(number: Int, label: String): String = stringResource(Res.string.share_course_count, grouped(number), label)

/** What stands after the number [done]: "of 24 lessons", or "lessons done" where [asked] isn't said. */
@Composable
private fun label(kind: RoutineKind, done: Int, asked: Int?): String {
    val lesson = kind == RoutineKind.NamedLesson
    if (asked == null) return pluralStringResource(if (lesson) Res.plurals.share_course_lessons else Res.plurals.share_course_texts, done)
    // French counts what is done, « 1 leçon sur 24 », and English what there is, "1 of 24 lessons".
    return pluralStringResource(if (lesson) Res.plurals.share_course_lessons_of else Res.plurals.share_course_texts_of, if (frenchUi()) done else asked, grouped(asked))
}

/**
 * A picture of what the learner did in the routine in weeks kept under [id]: the whole of it so far, or
 * one week, which is [week] at first when there is one. Like the one of all their progress, it says what is done and never how well.
 */
@Composable
fun ShareCourseProgressScreen(id: String, week: Int?, onBack: () -> Unit) {
    val vm = appViewModel(key = "share-$week-$id") { CourseShareViewModel(id, week, it) }
    val state by vm.state.collectAsStateWithLifecycle()
    val shown = state.shown
    PicturePage(
        shown = shown?.let { courseContent(it, state.parts) },
        choices = shown?.choices.orEmpty(),
        day = state.today,
        nothing = stringResource(Res.string.share_course_empty).takeIf { state.pictures?.isEmpty() == true },
        onBack = onBack,
        onChoose = vm::choose,
        onSave = vm::save,
        time = { if (state.hasWeeks) WhichWeek(state, vm) },
        parts = { side -> if (shown != null) Parts(partsOf(shown), state.parts, side, vm::toggle) },
    )
}

/** The whole routine so far or one week of it, then the arrows to an earlier or a later week. */
@Composable
private fun WhichWeek(state: CourseShareState, vm: CourseShareViewModel) {
    val shown = state.shown ?: return
    Column(Modifier.widthIn(max = 560.dp), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
        ConnectedChoices(
            choices = listOf(Res.string.share_sofar, Res.string.share_week).map { ConnectedChoice(stringResource(it), Icons.Outlined.Check) },
            selected = if (state.at == 0) 0 else 1,
            onSelect = { vm.showWeeks(it == 1) },
            role = Role.RadioButton,
        )
        Between(whichWeeks(shown), arrows = state.at > 0, earlier = state.at > 1, later = state.at < state.pictures.orEmpty().lastIndex, vm::step)
    }
}

/** "Week 3: The past", or for the whole routine "Week 3 of 12", or without one in use "12 weeks from January 11". */
@Composable
private fun whichWeeks(shared: SharedCourse): String {
    val week = shared.week ?: shared.course.weeks.singleOrNull()
    if (week != null) return weekTitle(week)
    return shared.now?.let { stringResource(Res.string.share_course_week, it, shared.course.weeks.last().number) } ?: weeksText(shared.course)
}

/** The parts of the picture that [shared] has something for, with their names. */
@Composable
private fun partsOf(shared: SharedCourse): List<Pair<SharePart, String>> = buildList {
    if (shared.placed.shown.isNotEmpty() || shared.topicWords > 0) add(SharePart.Words to stringResource(Res.string.share_chip_words))
    if (shared.lessons.isNotEmpty()) add(SharePart.Lessons to pluralStringResource(Res.plurals.share_chip_lessons, shared.lessons.size))
    if (shared.texts.isNotEmpty()) add(SharePart.Texts to pluralStringResource(Res.plurals.share_chip_texts, shared.texts.size))
    if (shared.isWhole && (shared.lessons.isNotEmpty() || shared.texts.isNotEmpty())) add(SharePart.OutOf to stringResource(Res.string.share_chip_out_of))
    if (shared.placed.keep != null) add(SharePart.Keep to stringResource(Res.string.share_keep))
}

/** Only the whole routine says out of how many. In one week that would point at what is missing. */
private val SharedCourse.isWhole: Boolean get() = week == null && course.weeks.size > 1

/** A week with a few lessons and texts names them. More of them, or the whole routine, are counted. */
private val SharedCourse.byTitle: Boolean get() = !isWhole && lessons.size + texts.size <= TITLES

private class Count(val number: Int, val label: String, val icon: ShareIcon)

/** What the picture says of [shared], with the [parts] the learner left on. */
@Composable
private fun courseContent(shared: SharedCourse, parts: Set<SharePart>): ShareContent {
    val french = frenchUi()
    val keep = shared.placed.keep?.takeIf { SharePart.Keep in parts }
    val words = SharePart.Words in parts
    val lessons = shared.lessons.takeIf { SharePart.Lessons in parts }.orEmpty()
    val texts = shared.texts.takeIf { SharePart.Texts in parts }.orEmpty()
    val outOf = shared.isWhole && SharePart.OutOf in parts
    val counts = buildList {
        if (!shared.byTitle) {
            if (lessons.isNotEmpty()) add(Count(lessons.size, label(RoutineKind.NamedLesson, lessons.size, shared.lessonsAsked.takeIf { outOf }), ShareIcon.Lesson))
            if (texts.isNotEmpty()) add(Count(texts.size, label(RoutineKind.NamedText, texts.size, shared.textsAsked.takeIf { outOf }), ShareIcon.Text))
        }
        if (words && shared.topicWords > 0) add(Count(shared.topicWords, pluralStringResource(Res.plurals.share_course_words, shared.topicWords), ShareIcon.Words))
    }
    val titles = if (!shared.byTitle) emptyList() else {
        lessons.map { ShareLine(stringResource(Res.string.share_lesson, fr(if (french) it.french else it.english)), ShareIcon.Lesson) } +
            texts.map { ShareLine(stringResource(Res.string.share_text, fr(it.french)), ShareIcon.Text) }
    }
    // Titles say more than a number of words, which then stands under them.
    val first = counts.firstOrNull().takeIf { titles.isEmpty() }
    // The note takes the room of a line or two, so it leaves out the number of words, and counts more than two titles.
    val under = counts.filter { it !== first && (keep == null || it.icon != ShareIcon.Words) }.map { ShareLine(counted(it.number, it.label), it.icon) }
    val named = if (keep == null || titles.size <= 2) titles else listOf(bothCounted(lessons.size, texts.size))
    val date = whichWeeks(shared)
    return ShareContent(
        title = shared.course.name?.let { fr(it) } ?: stringResource(Res.string.share_course_unnamed),
        date = date,
        dateInText = date.replaceFirstChar { it.lowercase() },
        // The note takes the room of a card.
        words = if (words) shared.placed.shown.take(if (keep != null) 4 else 5).map { fr(it.french) } else emptyList(),
        number = first?.let { grouped(it.number) },
        numberLabel = first?.label.orEmpty(),
        lines = named + under,
        keep = keep?.let { KeptWord(stringResource(Res.string.share_keep), fr(it.french), en(EnglishChoice.gloss(it.id, it.meaning))) },
        wordsLabel = stringResource(Res.string.share_course_some_words),
    )
}

/** "2 lessons and 1 text" */
@Composable
internal fun bothCounted(lessons: Int, texts: Int): ShareLine {
    val both = listOfNotNull(
        if (lessons > 0) pluralStringResource(Res.plurals.share_lessons, lessons, grouped(lessons)) else null,
        if (texts > 0) pluralStringResource(Res.plurals.share_texts, texts, grouped(texts)) else null,
    )
    return ShareLine(inWords(both), if (lessons > 0) ShareIcon.Lesson else ShareIcon.Text)
}

/** As many lessons and texts as the picture has room to name. */
private const val TITLES = 3
