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

import kotlinx.serialization.Serializable

@Serializable object OnboardingRoute
@Serializable object TodayRoute
@Serializable object BrowseRoute
@Serializable object ProgressRoute
@Serializable object SettingsRoute
@Serializable data class StudyRoute(val topic: String? = null, val mode: String = app.ouilearn.data.StudyMode.All.name, val more: Boolean = false)
@Serializable object TopicsRoute
@Serializable object MistakesRoute
@Serializable data class MistakeRoute(val id: String)
@Serializable data class DrillRoute(val mistakeId: String? = null)
@Serializable object GenderRoute

/** [tenses] (from Practice.tenseKey) starts one round with those tenses, leaving the learner's own choice alone. */
@Serializable data class ConjugationRoute(val tenses: String? = null)

/** [focus] (from Practice.idKey) is cards to ask first, such as a lesson's own. */
@Serializable data class PhraseRoute(val kind: String, val focus: String? = null)

@Serializable data class GenderDrillRoute(val infinite: Boolean = true, val endingsMode: Boolean = false)
@Serializable object AboutRoute
@Serializable object RoutineRoute
@Serializable object PhrasebookRoute
@Serializable object PractiseRoute
@Serializable object TriageRoute
@Serializable data class SituationRoute(val id: String)
@Serializable data class LessonRoute(val id: String)

/** Easier words to pick from a list; with [known], a level whose words all start out ticked. */
@Serializable data class PickWordsRoute(val known: String? = null)

@Serializable data class ReadingRoute(val id: String)
@Serializable data class EntryRoute(val id: String)
@Serializable data class GrammarWordRoute(val term: String)
@Serializable data class EditRoute(val id: String? = null, val term: String? = null)
@Serializable data class LookUpRoute(val text: String)
