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

/** Where things went in 2.0.0. It opens over Today once, and [again] from Settings. */
@Serializable data class MovedRoute(val again: Boolean = false)

/** Says once that the words of [levels], their names joined by commas, are finished. It opens over Today. */
@Serializable data class LevelFinishedRoute(val levels: String)

@Serializable object BrowseRoute

/** The one search, over words, grammar, lessons, practice, situations, texts, and pages. */
@Serializable object SearchRoute

/** The word list, with [query] typed. [show] (a [WordGroup] name) opens it on one group, [byLevel] on the learner's level, most common words first, and [part] (a [ListPart] name) on only its words or its expressions. [level] lists that level alone, and of it with [started] only what the learner has begun. [family] (a [app.ouilearn.core.deck.PhraseFamily] name) lists one family of its part. */
@Serializable data class WordsRoute(val query: String = "", val show: String? = null, val byLevel: Boolean = false, val part: String? = null, val level: String? = null, val started: Boolean = false, val family: String? = null)

@Serializable object GrammarRoute
@Serializable data class GrammarPointRoute(val id: String)
@Serializable data class PointPracticeRoute(val id: String)
@Serializable object SituationsRoute
@Serializable object ProgressRoute

/** What Progress keeps one tap down: [part] is the name of a `ProgressPart`. */
@Serializable data class ProgressPartRoute(val part: String)
@Serializable object ShareProgressRoute
@Serializable object SettingsRoute

/** The settings for what cards show, over the word page that leads to one of them. */
@Serializable object CardSettingsRoute

/**
 * [words], ids joined by commas, makes the session free practice of those words. After a break a session
 * holds as many cards as the daily goal at a time, unless it is the [whole] day's. With [ahead] it doesn't
 * wait for the cards in their first steps.
 */
@Serializable data class StudyRoute(val topic: String? = null, val mode: String = app.ouilearn.data.StudyMode.All.name, val more: Boolean = false, val words: String? = null, val whole: Boolean = false, val direction: String? = null, val practise: Boolean = false, val ahead: Boolean = false)

@Serializable object TopicsRoute
@Serializable data class TopicRoute(val id: String)
@Serializable object MistakesRoute
@Serializable data class MistakeRoute(val id: String)
@Serializable data class DrillRoute(val mistakeId: String? = null)
@Serializable object GenderRoute
@Serializable object SmallWordsRoute

/** The first page of Which tense?. [group] (a [app.ouilearn.core.whichtense.TenseGroup] ID) opens with how to choose there. */
@Serializable data class WhichTenseRoute(val group: String? = null)
@Serializable object CompareTensesRoute

/** [tenses] (from Practice.tenseKey) starts one round with those tenses, leaving the learner's own choice alone. [verb] asks only about that infinitive. */
@Serializable data class ConjugationRoute(val tenses: String? = null, val verb: String? = null)

/** [focus] (from Practice.idKey) is cards to ask first, such as a lesson's own. [family] (a [app.ouilearn.core.deck.PhraseFamily] name) opens the trainer set to that family. */
@Serializable data class PhraseRoute(val kind: String, val focus: String? = null, val family: String? = null)

@Serializable data class GenderDrillRoute(val infinite: Boolean = true, val endingsMode: Boolean = false)

/** A round of Small words, or one that goes on. [words] are [WordChoice][app.ouilearn.core.smallwords.WordChoice]s, or null for the groups the learner has ticked. */
@Serializable data class SmallWordsDrillRoute(val words: String? = null, val endless: Boolean = false)

/** A round of Which tense?, or one that goes on. [groups] are the IDs of [TenseGroup][app.ouilearn.core.whichtense.TenseGroup]s, or null for those the learner has ticked. */
@Serializable data class WhichTenseDrillRoute(val groups: String? = null, val endless: Boolean = false)
@Serializable object AboutRoute

/** The routine in use with the number [beside][app.ouilearn.core.routine.Routine.beside], or the first one without a number. The pages of its steps say it the same way. */
@Serializable data class RoutineRoute(val beside: Int? = null)

/** The step of the routine with this [key][app.ouilearn.core.routine.RoutineStep.key], or of a [week] of the routine in weeks with the ID [course]. */
@Serializable data class RoutineStepRoute(val step: String, val course: String? = null, val week: Int? = null, val beside: Int? = null)
@Serializable data class RoutineAddRoute(val course: String? = null, val week: Int? = null, val beside: Int? = null)

/** The routine in weeks with this [id]. */
@Serializable data class CourseRoute(val id: String)

/** One [week] of it. With [first] it was opened right after the routine was kept, so the page with all the weeks isn't under it. */
@Serializable data class CourseWeekRoute(val id: String, val week: Int, val first: Boolean = false)

/** The message that shares it, or one [week] of it. */
@Serializable data class ShareCourseRoute(val id: String, val week: Int? = null)

/** The picture of what the learner has done in the routine in weeks with this [id], or first in one [week] of it. */
@Serializable data class CourseProgressRoute(val id: String, val week: Int? = null)

/** [part] is the name of a `RoutinePart`: the goals or the reminder. */
@Serializable data class RoutinePartRoute(val part: String)
@Serializable data class RoutineShareRoute(val beside: Int? = null)

/**
 * A routine someone sent, from its [code], or first the page to paste the message in. [listed] is one opened from
 * [RoutinesRoute]. With [received] `OpenNotes` was handed the whole message, which can have texts in it.
 */
@Serializable data class RoutineGetRoute(val code: String? = null, val listed: Boolean = false, val received: Boolean = false)
@Serializable object RoutinesRoute

/** The plan for a learner's first two weeks, before it is used. */
@Serializable object FirstWeeksRoute
@Serializable object PhrasebookRoute

/** What would you say?, which asks [situation] first when it is given. */
@Serializable data class PractiseRoute(val situation: String? = null)
@Serializable object TriageRoute
@Serializable data class SituationRoute(val id: String)

/** [lookedAt] is a lesson opened by a link, to look something up: it isn't what Today offers to finish until its questions start. */
@Serializable data class LessonRoute(val id: String, val lookedAt: Boolean = false)

/** Easier words to pick from a list; with [known], a level whose words all start out ticked. */
@Serializable data class PickWordsRoute(val known: String? = null)

/**
 * [paragraph] opens the text there, counted from 0 over the whole text, instead of where the learner
 * stopped. With [listen] it is read aloud as it opens.
 */
@Serializable data class ReadingRoute(val id: String, val paragraph: Int? = null, val listen: Boolean = false)

/**
 * The form for a text of the learner's own, new or [id]'s. With [received] it shows the message that
 * `OpenNotes` was handed.
 */
@Serializable data class OwnTextRoute(val id: String? = null, val received: Boolean = false)

/** The text [id] of the learner's own as a message to send. */
@Serializable data class ShareTextRoute(val id: String)

/** The texts, to pick one to listen to. */
@Serializable object ListenRoute

/** The texts about how people live and what they grew up with, and the day's joke. */
@Serializable object CultureRoute
@Serializable data class EntryRoute(val id: String)
@Serializable data class GrammarWordRoute(val term: String)
/** The form for a card of the learner's own, new or [id]'s. [sentence] opens it at the example, to add one. */
@Serializable data class EditRoute(val id: String? = null, val term: String? = null, val sentence: Boolean = false)
/** The page that makes cards from a list of words. With [received] it opens on the text that `OpenNotes` was handed. */
@Serializable data class WordListRoute(val received: Boolean = false)
@Serializable data class LookUpRoute(val text: String)

/** My notes. */
@Serializable object NotesRoute

/** The words looked up lately. */
@Serializable object LookedUpRoute

/**
 * The free note [id], or with a [title] a new one of that name. [pageKind] and [pageId] are the page it was
 * opened from, a `NotePage`, and [write] puts the cursor in its text.
 */
@Serializable
data class NoteRoute(val id: String, val title: String? = null, val pageKind: String? = null, val pageId: String? = null, val write: Boolean = false)
