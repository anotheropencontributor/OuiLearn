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

package app.ouilearn.ui.search

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.automirrored.outlined.StickyNote2
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Celebration
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.EventRepeat
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.JoinInner
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.QuestionAnswer
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Spellcheck
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Timeline
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.ui.graphics.vector.ImageVector
import app.ouilearn.core.deck.PhraseFamily
import app.ouilearn.core.phrases.PhraseKind
import app.ouilearn.core.search.SearchPlace
import app.ouilearn.ui.AboutRoute
import app.ouilearn.ui.CompareTensesRoute
import app.ouilearn.ui.ConjugationRoute
import app.ouilearn.ui.CultureRoute
import app.ouilearn.ui.EditRoute
import app.ouilearn.ui.GenderRoute
import app.ouilearn.ui.GrammarRoute
import app.ouilearn.ui.ListenRoute
import app.ouilearn.ui.LookedUpRoute
import app.ouilearn.ui.MistakesRoute
import app.ouilearn.ui.NotesRoute
import app.ouilearn.ui.PhraseRoute
import app.ouilearn.ui.PractiseRoute
import app.ouilearn.ui.ProgressPartRoute
import app.ouilearn.ui.RoutineGetRoute
import app.ouilearn.ui.RoutineRoute
import app.ouilearn.ui.ShareProgressRoute
import app.ouilearn.ui.SituationsRoute
import app.ouilearn.ui.SmallWordsRoute
import app.ouilearn.ui.TAB_PROGRESS
import app.ouilearn.ui.TAB_SETTINGS
import app.ouilearn.ui.TAB_TODAY
import app.ouilearn.ui.TopicsRoute
import app.ouilearn.ui.TriageRoute
import app.ouilearn.ui.WhichTenseRoute
import app.ouilearn.ui.WordListRoute
import app.ouilearn.ui.WordsRoute
import app.ouilearn.ui.browse.ListPart
import app.ouilearn.ui.browse.WordGroup
import app.ouilearn.ui.phrasebook.LearnSection
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.about_title
import app.ouilearn.ui.res.action_add_card
import app.ouilearn.ui.res.browse_all_words
import app.ouilearn.ui.res.browse_all_words_line
import app.ouilearn.ui.res.browse_expressions_line
import app.ouilearn.ui.res.browse_grammar_line
import app.ouilearn.ui.res.browse_my_cards
import app.ouilearn.ui.res.browse_notes_line
import app.ouilearn.ui.res.browse_situations_line
import app.ouilearn.ui.res.compare_tenses_line
import app.ouilearn.ui.res.compare_tenses_title
import app.ouilearn.ui.res.conj_title
import app.ouilearn.ui.res.culture_line
import app.ouilearn.ui.res.culture_title
import app.ouilearn.ui.res.family_proverbs
import app.ouilearn.ui.res.gender_title
import app.ouilearn.ui.res.grammar_title
import app.ouilearn.ui.res.list_make_line
import app.ouilearn.ui.res.list_title
import app.ouilearn.ui.res.listen_to_text
import app.ouilearn.ui.res.looked_up_line
import app.ouilearn.ui.res.looked_up_title
import app.ouilearn.ui.res.mistakes_title
import app.ouilearn.ui.res.nav_progress
import app.ouilearn.ui.res.nav_settings
import app.ouilearn.ui.res.nav_today
import app.ouilearn.ui.res.notes_title
import app.ouilearn.ui.res.phrase_constructions_title
import app.ouilearn.ui.res.phrase_expressions_title
import app.ouilearn.ui.res.phrase_linking_title
import app.ouilearn.ui.res.practice_conjugation_line
import app.ouilearn.ui.res.practice_constructions_line
import app.ouilearn.ui.res.practice_expressions_line
import app.ouilearn.ui.res.practice_gender_line
import app.ouilearn.ui.res.practice_linking_line
import app.ouilearn.ui.res.practice_listen_line
import app.ouilearn.ui.res.practice_mistakes_line
import app.ouilearn.ui.res.practice_situations
import app.ouilearn.ui.res.practice_situations_line
import app.ouilearn.ui.res.practice_small_words_line
import app.ouilearn.ui.res.progress_history
import app.ouilearn.ui.res.routine_paste
import app.ouilearn.ui.res.routine_paste_line
import app.ouilearn.ui.res.routine_screen_title
import app.ouilearn.ui.res.sayit_tab_lessons
import app.ouilearn.ui.res.sayit_tab_practice
import app.ouilearn.ui.res.sayit_tab_reading
import app.ouilearn.ui.res.sayit_tab_situations
import app.ouilearn.ui.res.search_expressions
import app.ouilearn.ui.res.share_title
import app.ouilearn.ui.res.small_words_title
import app.ouilearn.ui.res.topics_title
import app.ouilearn.ui.res.triage_title
import app.ouilearn.ui.res.which_tense_line
import app.ouilearn.ui.res.which_tense_title
import app.ouilearn.ui.settings.SettingsFolder
import app.ouilearn.ui.stats.ProgressPart
import org.jetbrains.compose.resources.StringResource

/**
 * How a [SearchPlace] looks in a list, in the search and among Learn's practice alike, and where it
 * [opens]: a route, one of Learn's sections, a tab by its index, or a folder of Settings.
 */
class PlaceLook(val icon: ImageVector, val title: StringResource, val line: StringResource?, val opens: Any)

val SearchPlace.look: PlaceLook
    get() = when (this) {
        SearchPlace.Gender -> PlaceLook(Icons.Outlined.SwapHoriz, Res.string.gender_title, Res.string.practice_gender_line, GenderRoute)
        SearchPlace.SmallWords -> PlaceLook(Icons.Outlined.JoinInner, Res.string.small_words_title, Res.string.practice_small_words_line, SmallWordsRoute)
        SearchPlace.WhichTense -> PlaceLook(Icons.Outlined.HourglassEmpty, Res.string.which_tense_title, Res.string.which_tense_line, WhichTenseRoute())
        SearchPlace.CompareTenses -> PlaceLook(Icons.Outlined.Timeline, Res.string.compare_tenses_title, Res.string.compare_tenses_line, CompareTensesRoute)
        SearchPlace.Conjugation -> PlaceLook(Icons.Outlined.Translate, Res.string.conj_title, Res.string.practice_conjugation_line, ConjugationRoute())
        SearchPlace.Mistakes -> PlaceLook(Icons.Outlined.ErrorOutline, Res.string.mistakes_title, Res.string.practice_mistakes_line, MistakesRoute)
        SearchPlace.Expressions ->
            PlaceLook(Icons.Outlined.FormatQuote, Res.string.phrase_expressions_title, Res.string.practice_expressions_line, PhraseRoute(PhraseKind.Expressions.name))
        SearchPlace.Constructions ->
            PlaceLook(Icons.Outlined.Extension, Res.string.phrase_constructions_title, Res.string.practice_constructions_line, PhraseRoute(PhraseKind.Constructions.name))
        SearchPlace.LinkingWords ->
            PlaceLook(Icons.Outlined.Link, Res.string.phrase_linking_title, Res.string.practice_linking_line, PhraseRoute(PhraseKind.LinkingWords.name))
        SearchPlace.Listening -> PlaceLook(Icons.Outlined.Headphones, Res.string.listen_to_text, Res.string.practice_listen_line, ListenRoute)
        SearchPlace.SituationDrill -> PlaceLook(Icons.Outlined.QuestionAnswer, Res.string.practice_situations, Res.string.practice_situations_line, PractiseRoute())
        SearchPlace.Today -> PlaceLook(Icons.Outlined.WbSunny, Res.string.nav_today, null, TAB_TODAY)
        SearchPlace.Lessons -> PlaceLook(Icons.Outlined.School, Res.string.sayit_tab_lessons, null, LearnSection.Lessons)
        SearchPlace.Reading -> PlaceLook(Icons.Outlined.AutoStories, Res.string.sayit_tab_reading, null, LearnSection.Reading)
        SearchPlace.Culture -> PlaceLook(Icons.Outlined.Celebration, Res.string.culture_title, Res.string.culture_line, CultureRoute)
        SearchPlace.Practice -> PlaceLook(Icons.Outlined.FitnessCenter, Res.string.sayit_tab_practice, null, LearnSection.Practice)
        SearchPlace.Topics -> PlaceLook(Icons.Outlined.Category, Res.string.topics_title, null, TopicsRoute)
        SearchPlace.Grammar -> PlaceLook(Icons.Outlined.Spellcheck, Res.string.grammar_title, Res.string.browse_grammar_line, GrammarRoute)
        SearchPlace.Situations -> PlaceLook(Icons.Outlined.QuestionAnswer, Res.string.sayit_tab_situations, Res.string.browse_situations_line, SituationsRoute)
        SearchPlace.Words -> PlaceLook(Icons.AutoMirrored.Outlined.FormatListBulleted, Res.string.browse_all_words, Res.string.browse_all_words_line, WordsRoute())
        SearchPlace.ExpressionList ->
            PlaceLook(Icons.Outlined.FormatQuote, Res.string.search_expressions, Res.string.browse_expressions_line, WordsRoute(part = ListPart.Expressions.name))
        SearchPlace.Proverbs ->
            PlaceLook(Icons.Outlined.FormatQuote, Res.string.family_proverbs, null, WordsRoute(part = ListPart.Expressions.name, family = PhraseFamily.Proverbs.name))
        SearchPlace.MyCards -> PlaceLook(Icons.Outlined.EditNote, Res.string.browse_my_cards, null, WordsRoute(show = WordGroup.Own.name))
        SearchPlace.Notes -> PlaceLook(Icons.AutoMirrored.Outlined.StickyNote2, Res.string.notes_title, Res.string.browse_notes_line, NotesRoute)
        SearchPlace.LookedUp -> PlaceLook(Icons.Outlined.History, Res.string.looked_up_title, Res.string.looked_up_line, LookedUpRoute)
        SearchPlace.AddCard -> PlaceLook(Icons.Outlined.Add, Res.string.action_add_card, null, EditRoute())
        SearchPlace.WordList -> PlaceLook(Icons.Outlined.Checklist, Res.string.list_title, Res.string.list_make_line, WordListRoute())
        SearchPlace.EasierWords -> PlaceLook(Icons.Outlined.FilterList, Res.string.triage_title, null, TriageRoute)
        SearchPlace.Progress -> PlaceLook(Icons.Outlined.Insights, Res.string.nav_progress, null, TAB_PROGRESS)
        SearchPlace.Calendar ->
            PlaceLook(Icons.Outlined.CalendarMonth, Res.string.progress_history, null, ProgressPartRoute(ProgressPart.History.name))
        SearchPlace.Share -> PlaceLook(Icons.Outlined.Share, Res.string.share_title, null, ShareProgressRoute)
        SearchPlace.Routine -> PlaceLook(Icons.Outlined.EventRepeat, Res.string.routine_screen_title, null, RoutineRoute())
        SearchPlace.PasteRoutine -> PlaceLook(Icons.Outlined.ContentPaste, Res.string.routine_paste, Res.string.routine_paste_line, RoutineGetRoute())
        SearchPlace.Settings -> PlaceLook(Icons.Outlined.Settings, Res.string.nav_settings, null, TAB_SETTINGS)
        SearchPlace.GeneralSettings -> settings(SettingsFolder.General)
        SearchPlace.StudySettings -> settings(SettingsFolder.Study)
        SearchPlace.ContentSettings -> settings(SettingsFolder.Content)
        SearchPlace.CardSettings -> settings(SettingsFolder.Cards)
        SearchPlace.SoundSettings -> settings(SettingsFolder.Pronunciation)
        SearchPlace.AppearanceSettings -> settings(SettingsFolder.Appearance)
        SearchPlace.MotionSettings -> settings(SettingsFolder.Effects)
        SearchPlace.DataSettings -> settings(SettingsFolder.Data)
        SearchPlace.HelpSettings -> settings(SettingsFolder.About)
        SearchPlace.About -> PlaceLook(Icons.Outlined.Info, Res.string.about_title, null, AboutRoute)
    }

/** The gear says that it is a part of Settings, since the names of some folders don't. */
private fun settings(folder: SettingsFolder) = PlaceLook(Icons.Outlined.Settings, folder.title, folder.summary, folder)
