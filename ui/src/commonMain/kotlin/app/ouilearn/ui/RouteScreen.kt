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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.core.lessons.Practice
import app.ouilearn.core.phrases.PhraseKind
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.data.ActivityKind
import app.ouilearn.data.StudyMode
import app.ouilearn.ui.about.AboutScreen
import app.ouilearn.ui.browse.BrowseScreen
import app.ouilearn.ui.components.AppLink
import app.ouilearn.ui.components.CentredOverviewFrame
import app.ouilearn.ui.components.FocusWidth
import app.ouilearn.ui.components.LinkKind
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.ui.components.ReadableWidth
import app.ouilearn.ui.components.UnsavedNotice
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.conjugation.ConjugationScreen
import app.ouilearn.ui.entry.EditEntryScreen
import app.ouilearn.ui.entry.EntryScreen
import app.ouilearn.ui.entry.GrammarWordScreen
import app.ouilearn.ui.gender.GenderDrillScreen
import app.ouilearn.ui.gender.GenderScreen
import app.ouilearn.ui.lessons.LessonScreen
import app.ouilearn.ui.mistakes.DrillScreen
import app.ouilearn.ui.mistakes.MistakeScreen
import app.ouilearn.ui.mistakes.MistakesScreen
import app.ouilearn.ui.onboarding.OnboardingScreen
import app.ouilearn.ui.phrasebook.LearnSection
import app.ouilearn.ui.phrasebook.PhrasebookScreen
import app.ouilearn.ui.phrasebook.PractiseScreen
import app.ouilearn.ui.phrasebook.SituationScreen
import app.ouilearn.ui.phrases.PhraseScreen
import app.ouilearn.ui.reading.ReadingScreen
import app.ouilearn.ui.routine.RoutineScreen
import app.ouilearn.ui.settings.SettingsScreen
import app.ouilearn.ui.stats.StatsScreen
import app.ouilearn.ui.study.StudyScreen
import app.ouilearn.ui.today.TodayScreen
import app.ouilearn.ui.topics.TopicsScreen
import app.ouilearn.ui.triage.PickWordsScreen
import app.ouilearn.ui.triage.TriageScreen

/**
 * What a page asks of the navigation around it. The Compose navigation on Android and the desktop
 * implements it, and so does the iOS app's native navigation, so both open the same pages the same way.
 */
interface Navigator {
    /** Opens [route] over this page. */
    fun open(route: Any)

    /** Leaves this page. False when it was no longer in front, so a double tap can't leave two. */
    fun close(): Boolean

    /** Puts [route] in this page's place, so going back still returns to the page before it. */
    fun replace(route: Any)

    /** Shows the tab at [index] (see [TAB_TODAY] and the rest). */
    fun showTab(index: Int)

    /** Setup is done: Today, with setup gone from the history. */
    fun finishSetup()

    /** Everything was reset: setup again, with every tab's history cleared. */
    fun restart()
}

const val TAB_TODAY = 0
const val TAB_LEARN = 1
const val TAB_BROWSE = 2
const val TAB_PROGRESS = 3
const val TAB_SETTINGS = 4

/**
 * What the five tab pages share with the navigation around them: which part of Learn shows, how
 * often Settings was asked to go back to its top, and whether Browse should put the cursor in its
 * search field.
 */
class TabState(
    val learnTab: Int,
    val onLearnTab: (Int) -> Unit,
    val settingsResetTick: Int = 0,
    val searchRequested: Boolean = false,
    val onSearchShown: () -> Unit = {},
)

/**
 * Wraps a page that can also be left with a sideways swipe; [enabled] is false while it must not
 * be, such as while a note is being typed. The Compose navigation adds the swipe; the iOS app
 * leaves it to the system's own back gesture.
 */
typealias SwipeFrame = @Composable (enabled: Boolean, content: @Composable () -> Unit) -> Unit

private val noSwipe: SwipeFrame = { _, content -> content() }

/**
 * Whether [route] is a task the learner enters and then leaves, such as a study session, a drill or
 * a card being written, rather than a page to browse. The iOS app shows these over the tabs.
 */
fun isTaskRoute(route: Any): Boolean = when (route) {
    is StudyRoute, is DrillRoute, is GenderDrillRoute, is ConjugationRoute, is PhraseRoute, PractiseRoute, TriageRoute, is EditRoute -> true
    else -> false
}

/**
 * How wide [route]'s page may grow under its top bar on a wide screen ([wide]): a readable width,
 * or null for a page that lays itself out for the width.
 */
fun pageMaxWidth(route: Any, wide: Boolean): Dp? = when (route) {
    OnboardingRoute, TodayRoute, ProgressRoute, SettingsRoute -> null
    // A page that is read frames itself, with its overview beside it when there is room (OverviewFrame).
    // So does a page that asks one thing at a time, such as a card or a trainer's question. Its
    // column keeps to the middle of the page (CentredOverviewFrame).
    is ReadingRoute, is LessonRoute, is SituationRoute, is MistakeRoute, is EntryRoute, is StudyRoute -> null
    is DrillRoute, is GenderDrillRoute, is ConjugationRoute, is PhraseRoute, PractiseRoute, TriageRoute -> null
    BrowseRoute, is LookUpRoute -> if (wide) null else ReadableWidth
    else -> ReadableWidth
}

/** Opens the page a link in a lesson, a mistake, a text or a word's notes points to. */
fun linkOpener(nav: Navigator): (AppLink) -> Unit = { link ->
    nav.open(
        when (link.kind) {
            LinkKind.Lesson -> LessonRoute(link.id)
            LinkKind.Situation -> SituationRoute(link.id)
            LinkKind.Mistake -> MistakeRoute(link.id)
            LinkKind.Reading -> ReadingRoute(link.id)
            LinkKind.Topic -> StudyRoute(link.id)
            LinkKind.Conjugation -> ConjugationRoute(link.id)
            LinkKind.Gender -> GenderDrillRoute(infinite = false)
            LinkKind.Expressions -> PhraseRoute(PhraseKind.Expressions.name, link.id)
            LinkKind.Constructions -> PhraseRoute(PhraseKind.Constructions.name, link.id)
            LinkKind.LinkingWords -> PhraseRoute(PhraseKind.LinkingWords.name, link.id)
            LinkKind.Word -> EntryRoute(link.id)
        },
    )
}

/**
 * The frame of a page that asks one thing at a time: on a wide screen its top bar runs the whole
 * width, its column keeps to the middle, and a round in progress shows in the corner panel.
 */
@Composable
private fun Centred(page: @Composable () -> Unit) = CentredOverviewFrame(FocusWidth) { _, _ -> page() }

/** The page for [route], with [nav] for where it leads, under a notice while a change couldn't be saved. */
@Composable
fun RouteScreen(route: Any, nav: Navigator, tabs: TabState, swipe: SwipeFrame = noSwipe) {
    val container = appContainer()
    val unsaved by container.unsaved.collectAsStateWithLifecycle()
    UnsavedNotice(unsaved, container::retryUnsaved) { RoutePage(route, nav, tabs, swipe) }
}

@Composable
private fun RoutePage(route: Any, nav: Navigator, tabs: TabState, swipe: SwipeFrame) {
    val container = appContainer()
    val openLink = linkOpener(nav)
    fun showLearn(section: LearnSection) {
        tabs.onLearnTab(section.ordinal)
        nav.showTab(TAB_LEARN)
    }
    // Browse and Look up keep the whole width: with room, the word opens beside the list.
    val wordPane: (@Composable (String, () -> Unit) -> Unit)? = if (!LocalWideLayout.current) null else { id, onClose ->
        EntryScreen(
            id,
            onBack = onClose,
            onEdit = { nav.open(EditRoute(it)) },
            onOpenLink = openLink,
            inPane = true,
        )
    }
    when (route) {
        OnboardingRoute -> OnboardingScreen(onDone = nav::finishSetup, onTriage = { nav.open(PickWordsRoute()) })
        TodayRoute -> TodayScreen(
            onStudy = { nav.open(StudyRoute()) },
            onStudyReviews = { nav.open(StudyRoute(mode = StudyMode.ReviewsOnly.name)) },
            onStudyNew = { nav.open(StudyRoute(mode = StudyMode.NewOnly.name)) },
            onStudyMore = { mode -> nav.open(StudyRoute(mode = mode.name, more = true)) },
            onStudyTopic = { nav.open(StudyRoute(it)) },
            onTriage = { nav.open(TriageRoute) },
            onKnownWords = { nav.open(PickWordsRoute(known = it)) },
            onTopics = { nav.open(TopicsRoute) },
            onGender = { nav.open(GenderRoute) },
            onGenderDrill = { infinite, endingsMode -> nav.open(GenderDrillRoute(infinite, endingsMode)) },
            onConjugation = { nav.open(ConjugationRoute()) },
            onPhrases = { nav.open(PhraseRoute(it.name)) },
            onLesson = { nav.open(LessonRoute(it)) },
            onReading = { nav.open(ReadingRoute(it)) },
            onAddCard = { nav.open(EditRoute()) },
            onLessons = { showLearn(LearnSection.Lessons) },
            onRoutine = { nav.showTab(TAB_PROGRESS) },
            onSituation = { nav.open(SituationRoute(it)) },
            onSituations = { showLearn(LearnSection.Situations) },
            onMistake = { id -> nav.open(if (id != null) MistakeRoute(id) else MistakesRoute) },
        )
        GenderRoute -> {
            LaunchedEffect(Unit) {
                if (container.lastActivity.current.value?.kind != ActivityKind.Gender) {
                    container.lastActivity.record(ActivityKind.Gender)
                }
            }
            swipe(true) {
                GenderScreen(
                    onBack = { nav.close() },
                    onPractise = { infinite, endingsMode -> nav.open(GenderDrillRoute(infinite, endingsMode)) },
                    onOpenEntry = { nav.open(EntryRoute(it)) },
                )
            }
        }
        is ConjugationRoute -> {
            LaunchedEffect(Unit) { container.lastActivity.record(ActivityKind.Conjugation) }
            Centred { ConjugationScreen(onBack = { nav.close() }, onOpenEntry = { nav.open(EntryRoute(it)) }, preset = Practice.tensesOf(route.tenses)) }
        }
        is PhraseRoute -> {
            val kind = PhraseKind.entries.firstOrNull { it.name == route.kind } ?: PhraseKind.Expressions
            LaunchedEffect(kind) { container.lastActivity.record(ActivityKind.Phrases, kind.name) }
            Centred {
                PhraseScreen(
                    kind,
                    onBack = { nav.close() },
                    onOpenEntry = { nav.open(EntryRoute(it)) },
                    onOpenGrammar = { nav.open(GrammarWordRoute(it)) },
                    focus = Practice.idsOf(route.focus),
                )
            }
        }
        is GenderDrillRoute -> {
            val modeKey = when {
                route.endingsMode -> "endings"
                route.infinite -> "infinite"
                else -> "round"
            }
            LaunchedEffect(modeKey) { container.lastActivity.record(ActivityKind.Gender, modeKey) }
            Centred {
                GenderDrillScreen(
                    onBack = { nav.close() },
                    infinite = route.infinite,
                    endingsMode = route.endingsMode,
                    onOpenEntry = { nav.open(EntryRoute(it)) },
                )
            }
        }
        MistakesRoute -> swipe(true) {
            MistakesScreen(
                onBack = { nav.close() },
                onOpen = { nav.open(MistakeRoute(it)) },
                onPractiseMix = { nav.open(DrillRoute()) },
                onGender = { nav.open(GenderRoute) },
            )
        }
        is MistakeRoute -> {
            LaunchedEffect(route.id) { container.lastActivity.record(ActivityKind.Mistake, route.id) }
            swipe(true) {
                MistakeScreen(
                    route.id,
                    onBack = { nav.close() },
                    onPractise = { nav.open(DrillRoute(it)) },
                    onOpenLesson = { nav.open(LessonRoute(it)) },
                    onOpenLink = openLink,
                )
            }
        }
        is DrillRoute -> Centred { DrillScreen(route.mistakeId, onBack = { nav.close() }) }
        TopicsRoute -> {
            LaunchedEffect(Unit) {
                if (container.lastActivity.current.value?.kind != ActivityKind.Topic) {
                    container.lastActivity.record(ActivityKind.Topic)
                }
            }
            swipe(true) {
                TopicsScreen(
                    onBack = { nav.close() },
                    onStudy = { topicId ->
                        container.lastActivity.record(ActivityKind.Topic, topicId)
                        nav.open(StudyRoute(topicId))
                    },
                    onOpenEntry = { nav.open(EntryRoute(it)) },
                )
            }
        }
        TriageRoute -> swipe(true) { Centred { TriageScreen(onClose = { nav.close() }, onPickWords = { nav.open(PickWordsRoute()) }) } }
        BrowseRoute -> BrowseScreen(
            onOpen = { nav.open(EntryRoute(it)) },
            onAdd = { nav.open(EditRoute(term = it)) },
            onOpenGrammar = { nav.open(GrammarWordRoute(it)) },
            searchRequested = tabs.searchRequested,
            onSearchShown = tabs.onSearchShown,
            wordPane = wordPane,
        )
        is LookUpRoute -> swipe(true) {
            BrowseScreen(
                onOpen = { nav.open(EntryRoute(it)) },
                onAdd = { nav.open(EditRoute(term = it)) },
                onOpenGrammar = { nav.open(GrammarWordRoute(it)) },
                lookUp = route.text,
                onBack = { nav.close() },
                wordPane = wordPane,
            )
        }
        PhrasebookRoute -> PhrasebookScreen(
            onOpen = { nav.open(SituationRoute(it)) },
            onPractise = { nav.open(PractiseRoute) },
            onMistakes = { nav.open(MistakesRoute) },
            onOpenLesson = { nav.open(LessonRoute(it)) },
            onOpenReading = { nav.open(ReadingRoute(it)) },
            tab = tabs.learnTab,
            onTab = tabs.onLearnTab,
        )
        is LessonRoute -> {
            LaunchedEffect(route.id) { container.lastActivity.record(ActivityKind.Lesson, route.id) }
            LessonScreen(
                route.id,
                onBack = { nav.close() },
                // The next lesson replaces this one, so back still returns to the list.
                onOpenLesson = { nav.replace(LessonRoute(it)) },
                onOpenLink = openLink,
                onOpenEntry = { nav.open(EntryRoute(it)) },
                onMakeOwn = { nav.open(EditRoute(term = it)) },
            )
        }
        is PickWordsRoute -> swipe(true) { PickWordsScreen(known = route.known, onBack = { nav.close() }, onOpenEntry = { nav.open(EntryRoute(it)) }) }
        is SituationRoute -> {
            LaunchedEffect(route.id) { container.lastActivity.record(ActivityKind.Situation, route.id) }
            swipe(true) {
                SituationScreen(
                    route.id,
                    onBack = { nav.close() },
                    onOpenEntry = { nav.open(EntryRoute(it)) },
                    onOpenLesson = { nav.open(LessonRoute(it)) },
                    onMakeOwn = { nav.open(EditRoute(term = it)) },
                )
            }
        }
        is ReadingRoute -> {
            LaunchedEffect(route.id) { container.lastActivity.record(ActivityKind.Reading, route.id) }
            swipe(true) {
                ReadingScreen(
                    route.id,
                    onBack = { nav.close() },
                    onOpenEntry = { nav.open(EntryRoute(it)) },
                    onMakeOwn = { nav.open(EditRoute(term = it)) },
                    onOpenLink = openLink,
                    // The next text replaces this one, so back still returns to the list.
                    onOpenReading = { nav.replace(ReadingRoute(it)) },
                )
            }
        }
        PractiseRoute -> Centred { PractiseScreen(onBack = { nav.close() }) }
        ProgressRoute -> StatsScreen(
            onOpenEntry = { nav.open(EntryRoute(it)) },
            onEditRoutine = { nav.open(RoutineRoute) },
            onOpenRoutineItem = { kind ->
                when (kind) {
                    RoutineKind.Reviews -> nav.open(StudyRoute())
                    RoutineKind.NewWords -> nav.open(StudyRoute(mode = StudyMode.NewOnly.name))
                    RoutineKind.LeOuLa -> nav.open(GenderRoute)
                    RoutineKind.Conjugation -> nav.open(ConjugationRoute())
                    RoutineKind.Expressions -> nav.open(PhraseRoute(PhraseKind.Expressions.name))
                    RoutineKind.Constructions -> nav.open(PhraseRoute(PhraseKind.Constructions.name))
                    RoutineKind.LinkingWords -> nav.open(PhraseRoute(PhraseKind.LinkingWords.name))
                    RoutineKind.Mistakes -> nav.open(MistakesRoute)
                    RoutineKind.Lessons -> showLearn(LearnSection.Lessons)
                    RoutineKind.Readings -> showLearn(LearnSection.Reading)
                    RoutineKind.Situations -> showLearn(LearnSection.Situations)
                }
            },
        )
        SettingsRoute -> SettingsScreen(
            onAbout = { nav.open(AboutRoute) },
            onRoutine = { nav.open(RoutineRoute) },
            onTriage = { nav.open(TriageRoute) },
            onTopics = { nav.open(TopicsRoute) },
            onTutorial = { nav.showTab(TAB_TODAY) },
            onResetDone = {
                tabs.onLearnTab(LearnSection.entries.first().ordinal)
                nav.restart()
            },
            resetTick = tabs.settingsResetTick,
        )
        AboutRoute -> swipe(true) { AboutScreen(onBack = { nav.close() }) }
        RoutineRoute -> swipe(true) { RoutineScreen(onBack = { nav.close() }) }
        is StudyRoute -> {
            val mode = StudyMode.entries.firstOrNull { it.name == route.mode } ?: StudyMode.All
            StudyScreen(
                topic = route.topic,
                mode = mode,
                more = route.more,
                onClose = { nav.close() },
                onOpenEntry = { nav.open(EntryRoute(it)) },
                // The next session takes this one's place, so Close still goes back where it started.
                onStudyMode = { next, more -> nav.replace(StudyRoute(route.topic, next.name, more)) },
            )
        }
        is EntryRoute -> {
            var noteFocused by remember { mutableStateOf(false) }
            swipe(!noteFocused) {
                EntryScreen(
                    route.id,
                    onBack = { nav.close() },
                    onEdit = { nav.open(EditRoute(it)) },
                    onOpenLink = openLink,
                    onNoteFocusChanged = { noteFocused = it },
                )
            }
        }
        is GrammarWordRoute -> swipe(true) {
            GrammarWordScreen(
                route.term,
                onBack = { nav.close() },
                onOpenEntry = { nav.open(EntryRoute(it)) },
                onOpenLink = openLink,
            )
        }
        is EditRoute -> EditEntryScreen(route.id, route.term) { saved ->
            // A new card opens on its page once saved.
            if (saved != null && route.id == null) nav.replace(EntryRoute(saved)) else nav.close()
        }
        else -> Unit
    }
}
