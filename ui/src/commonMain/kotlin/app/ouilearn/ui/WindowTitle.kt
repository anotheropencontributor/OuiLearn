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

package app.ouilearn.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.toRoute
import app.ouilearn.ui.platform.commandIsMeta
import app.ouilearn.ui.res.compare_tenses_title
import app.ouilearn.ui.res.culture_title
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.about_title
import app.ouilearn.ui.res.browse_all_words
import app.ouilearn.ui.res.conj_title
import app.ouilearn.ui.res.edit_new_title
import app.ouilearn.ui.res.edit_title
import app.ouilearn.ui.res.gender_title
import app.ouilearn.ui.res.grammar_title
import app.ouilearn.ui.res.info_lessons_title
import app.ouilearn.ui.res.info_reading_title
import app.ouilearn.ui.res.info_situations_title
import app.ouilearn.ui.res.list_title
import app.ouilearn.ui.res.listen_to_text
import app.ouilearn.ui.res.looked_up_title
import app.ouilearn.ui.res.lookup_title
import app.ouilearn.ui.res.mistakes_title
import app.ouilearn.ui.res.nav_progress
import app.ouilearn.ui.res.notes_title
import app.ouilearn.ui.res.own_add
import app.ouilearn.ui.res.own_change
import app.ouilearn.ui.res.own_share
import app.ouilearn.ui.res.phrase_constructions_title
import app.ouilearn.ui.res.phrase_expressions_title
import app.ouilearn.ui.res.phrase_linking_title
import app.ouilearn.ui.res.pick_title
import app.ouilearn.ui.res.small_words_title
import app.ouilearn.ui.res.practice_situations
import app.ouilearn.ui.res.routine_screen_title
import app.ouilearn.ui.res.settings_cards
import app.ouilearn.ui.res.share_title
import app.ouilearn.ui.res.shortcut_study
import app.ouilearn.ui.res.sidebar_search
import app.ouilearn.ui.res.topics_title
import app.ouilearn.ui.res.triage_title
import app.ouilearn.ui.res.which_tense_title
import app.ouilearn.ui.res.window_title
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Set by a desktop window to show the page's name in its title bar ("Browse – OuiLearn", or "Browse" on a Mac); null on
 * Android, where the system shows no title.
 */
val LocalWindowTitle = staticCompositionLocalOf<((String) -> Unit)?> { null }

/** Set by a desktop window to hear whether the sidebar shows, so that its menu bar can go on from it in one colour. */
val LocalTabsBeside = staticCompositionLocalOf<((Boolean) -> Unit)?> { null }

/** The window title for [destination]: its page's name and the app's, or the app's alone. */
@Composable
internal fun windowTitle(destination: NavDestination?): String {
    val tab = destination?.let { d -> tabs.firstOrNull { it.matches(d) } }
    val page: StringResource? = when {
        destination == null -> null
        tab != null -> tab.label
        destination.hasRoute<AboutRoute>() -> return stringResource(Res.string.about_title)
        destination.hasRoute<StudyRoute>() -> Res.string.shortcut_study
        destination.hasRoute<TopicsRoute>() || destination.hasRoute<TopicRoute>() -> Res.string.topics_title
        destination.hasRoute<MistakesRoute>() || destination.hasRoute<MistakeRoute>() || destination.hasRoute<DrillRoute>() -> Res.string.mistakes_title
        destination.hasRoute<GenderRoute>() || destination.hasRoute<GenderDrillRoute>() -> Res.string.gender_title
        destination.hasRoute<SmallWordsRoute>() || destination.hasRoute<SmallWordsDrillRoute>() -> Res.string.small_words_title
        destination.hasRoute<WhichTenseRoute>() || destination.hasRoute<WhichTenseDrillRoute>() -> Res.string.which_tense_title
        destination.hasRoute<CompareTensesRoute>() -> Res.string.compare_tenses_title
        destination.hasRoute<ConjugationRoute>() -> Res.string.conj_title
        destination.hasRoute<LessonRoute>() -> Res.string.info_lessons_title
        destination.hasRoute<ListenRoute>() -> Res.string.listen_to_text
        destination.hasRoute<CultureRoute>() -> Res.string.culture_title
        destination.hasRoute<ReadingRoute>() -> Res.string.info_reading_title
        destination.hasRoute<SituationsRoute>() || destination.hasRoute<SituationRoute>() -> Res.string.info_situations_title
        destination.hasRoute<PractiseRoute>() -> Res.string.practice_situations
        destination.hasRoute<RoutineRoute>() || destination.hasRoute<RoutineStepRoute>() || destination.hasRoute<RoutineAddRoute>() ||
            destination.hasRoute<CourseRoute>() || destination.hasRoute<CourseWeekRoute>() || destination.hasRoute<ShareCourseRoute>() ||
            destination.hasRoute<RoutinePartRoute>() || destination.hasRoute<RoutineShareRoute>() || destination.hasRoute<RoutineGetRoute>() || destination.hasRoute<RoutinesRoute>() ||
            destination.hasRoute<FirstWeeksRoute>() -> Res.string.routine_screen_title
        destination.hasRoute<ProgressPartRoute>() -> Res.string.nav_progress
        destination.hasRoute<CardSettingsRoute>() -> Res.string.settings_cards
        destination.hasRoute<ShareProgressRoute>() || destination.hasRoute<CourseProgressRoute>() -> Res.string.share_title
        destination.hasRoute<TriageRoute>() -> Res.string.triage_title
        destination.hasRoute<PickWordsRoute>() -> Res.string.pick_title
        destination.hasRoute<LookUpRoute>() -> Res.string.lookup_title
        destination.hasRoute<SearchRoute>() -> Res.string.sidebar_search
        destination.hasRoute<WordsRoute>() -> Res.string.browse_all_words
        destination.hasRoute<NotesRoute>() || destination.hasRoute<NoteRoute>() -> Res.string.notes_title
        destination.hasRoute<GrammarRoute>() || destination.hasRoute<GrammarPointRoute>() || destination.hasRoute<PointPracticeRoute>() -> Res.string.grammar_title
        destination.hasRoute<LookedUpRoute>() -> Res.string.looked_up_title
        else -> null
    }
    return if (page == null) "OuiLearn" else titled(page)
}

/** The title of a window on [page]. A Mac shows the app's name in its menu bar, and titles leave it out there. */
@Composable
private fun titled(page: StringResource): String =
    if (commandIsMeta()) stringResource(page) else stringResource(Res.string.window_title, stringResource(page))

/** The page name for a phrase screen or a card being edited, which their routes' arguments decide. */
@Composable
internal fun argumentTitle(entry: NavBackStackEntry?): String? {
    val destination = entry?.destination ?: return null
    val page = when {
        destination.hasRoute<PhraseRoute>() -> when (entry.toRoute<PhraseRoute>().kind) {
            app.ouilearn.core.phrases.PhraseKind.Constructions.name -> Res.string.phrase_constructions_title
            app.ouilearn.core.phrases.PhraseKind.LinkingWords.name -> Res.string.phrase_linking_title
            else -> Res.string.phrase_expressions_title
        }
        destination.hasRoute<OwnTextRoute>() -> if (entry.toRoute<OwnTextRoute>().id == null) Res.string.own_add else Res.string.own_change
        destination.hasRoute<ShareTextRoute>() -> Res.string.own_share
        destination.hasRoute<WordListRoute>() -> Res.string.list_title
        destination.hasRoute<EditRoute>() -> if (entry.toRoute<EditRoute>().id == null) Res.string.edit_new_title else Res.string.edit_title
        else -> return null
    }
    return titled(page)
}
