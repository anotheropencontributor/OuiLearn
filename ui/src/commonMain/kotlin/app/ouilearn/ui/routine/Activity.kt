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

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Celebration
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.JoinInner
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.QuestionAnswer
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.ui.graphics.vector.ImageVector
import app.ouilearn.core.phrases.PhraseKind
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.data.StudyMode
import app.ouilearn.ui.ConjugationRoute
import app.ouilearn.ui.CultureRoute
import app.ouilearn.ui.GenderRoute
import app.ouilearn.ui.MistakesRoute
import app.ouilearn.ui.PhraseRoute
import app.ouilearn.ui.PractiseRoute
import app.ouilearn.ui.SmallWordsRoute
import app.ouilearn.ui.StudyRoute
import app.ouilearn.ui.TopicsRoute
import app.ouilearn.ui.WhichTenseRoute
import app.ouilearn.ui.phrasebook.LearnSection
import app.ouilearn.ui.phrases.title
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.conj_title
import app.ouilearn.ui.res.culture_title
import app.ouilearn.ui.res.gender_title
import app.ouilearn.ui.res.mistakes_title
import app.ouilearn.ui.res.practice_situations
import app.ouilearn.ui.res.routine_kind_conjugation
import app.ouilearn.ui.res.routine_kind_constructions
import app.ouilearn.ui.res.routine_kind_culture
import app.ouilearn.ui.res.routine_kind_expressions
import app.ouilearn.ui.res.routine_kind_gender
import app.ouilearn.ui.res.routine_kind_lessons
import app.ouilearn.ui.res.routine_kind_linking
import app.ouilearn.ui.res.routine_kind_mistakes
import app.ouilearn.ui.res.routine_kind_named_lesson
import app.ouilearn.ui.res.routine_kind_named_text
import app.ouilearn.ui.res.routine_kind_new_words
import app.ouilearn.ui.res.routine_kind_readings
import app.ouilearn.ui.res.routine_kind_reviews
import app.ouilearn.ui.res.routine_kind_situations
import app.ouilearn.ui.res.routine_kind_small_words
import app.ouilearn.ui.res.routine_kind_topic
import app.ouilearn.ui.res.routine_kind_which_tense
import app.ouilearn.ui.res.small_words_title
import app.ouilearn.ui.res.topics_title
import app.ouilearn.ui.res.which_tense_title
import org.jetbrains.compose.resources.StringResource

/**
 * How the app shows a [RoutineKind] everywhere: on Today, in Continue, in links, in the routine and
 * its reminders, and among the points. Something new to practise gets its line in [activity].
 */
class Activity(
    val title: StringResource,
    /** Its name in the routine, which says what counts: "Le or la, right answers". */
    val counted: StringResource,
    /** None for the cards, which **Study** opens. */
    val icon: ImageVector?,
    /** Where it opens: a route, or a [LearnSection]. */
    val place: Any,
)

val RoutineKind.activity: Activity
    get() = when (this) {
        RoutineKind.Reviews ->
            Activity(Res.string.routine_kind_reviews, Res.string.routine_kind_reviews, null, StudyRoute())
        RoutineKind.NewWords ->
            Activity(Res.string.routine_kind_new_words, Res.string.routine_kind_new_words, null, StudyRoute(mode = StudyMode.NewOnly.name))
        RoutineKind.LeOuLa ->
            Activity(Res.string.gender_title, Res.string.routine_kind_gender, Icons.Outlined.SwapHoriz, GenderRoute)
        RoutineKind.SmallWords ->
            Activity(Res.string.small_words_title, Res.string.routine_kind_small_words, Icons.Outlined.JoinInner, SmallWordsRoute)
        RoutineKind.WhichTense ->
            Activity(Res.string.which_tense_title, Res.string.routine_kind_which_tense, Icons.Outlined.HourglassEmpty, WhichTenseRoute())
        RoutineKind.Conjugation ->
            Activity(Res.string.conj_title, Res.string.routine_kind_conjugation, Icons.Outlined.Translate, ConjugationRoute())
        RoutineKind.Expressions ->
            phrases(PhraseKind.Expressions, Res.string.routine_kind_expressions, Icons.Outlined.FormatQuote)
        RoutineKind.Constructions ->
            phrases(PhraseKind.Constructions, Res.string.routine_kind_constructions, Icons.Outlined.Extension)
        RoutineKind.LinkingWords ->
            phrases(PhraseKind.LinkingWords, Res.string.routine_kind_linking, Icons.Outlined.Link)
        RoutineKind.Lessons -> learn(LearnSection.Lessons, Res.string.routine_kind_lessons)
        RoutineKind.Readings -> learn(LearnSection.Reading, Res.string.routine_kind_readings)
        RoutineKind.Culture ->
            Activity(Res.string.culture_title, Res.string.routine_kind_culture, Icons.Outlined.Celebration, CultureRoute)
        RoutineKind.Mistakes ->
            Activity(Res.string.mistakes_title, Res.string.routine_kind_mistakes, Icons.Outlined.ErrorOutline, MistakesRoute)
        RoutineKind.Situations ->
            Activity(Res.string.practice_situations, Res.string.routine_kind_situations, Icons.Outlined.QuestionAnswer, PractiseRoute())
        RoutineKind.Topic ->
            Activity(Res.string.topics_title, Res.string.routine_kind_topic, Icons.Outlined.Category, TopicsRoute)
        // The page of the one lesson or text needs its ID, so by its kind alone it opens the list.
        RoutineKind.NamedLesson -> learn(LearnSection.Lessons, Res.string.routine_kind_named_lesson)
        RoutineKind.NamedText -> learn(LearnSection.Reading, Res.string.routine_kind_named_text)
    }

private fun phrases(kind: PhraseKind, counted: StringResource, icon: ImageVector) = Activity(kind.title, counted, icon, PhraseRoute(kind.name))

private fun learn(section: LearnSection, counted: StringResource) = Activity(section.label, counted, section.icon, section)
