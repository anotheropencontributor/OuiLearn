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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.PhraseFamily
import app.ouilearn.core.lessons.Practice
import app.ouilearn.core.phrases.PhraseKind
import app.ouilearn.core.routine.RoutineCode
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.routine.RoutineStep
import app.ouilearn.core.search.SearchPlace
import app.ouilearn.data.ActivityKind
import app.ouilearn.data.LookUps
import app.ouilearn.data.LookedUp
import app.ouilearn.data.LookedUpKind
import app.ouilearn.data.StudyMode
import app.ouilearn.data.db.Direction
import app.ouilearn.ui.about.AboutScreen
import app.ouilearn.ui.browse.BrowseScreen
import app.ouilearn.ui.browse.ListPart
import app.ouilearn.ui.browse.WordListScreen
import app.ouilearn.ui.browse.wordsStart
import app.ouilearn.ui.components.AppLink
import app.ouilearn.ui.components.CentredOverviewFrame
import app.ouilearn.ui.components.FocusWidth
import app.ouilearn.ui.components.LargePageWidth
import app.ouilearn.ui.components.LinkKind
import app.ouilearn.ui.components.LocalPageWindow
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.ui.components.ReadableWidth
import app.ouilearn.ui.components.TWO_PANE_WIDTH
import app.ouilearn.ui.components.TapWords
import app.ouilearn.ui.components.UnsavedNotice
import app.ouilearn.ui.components.WindowSize
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.conjugation.ConjugationScreen
import app.ouilearn.ui.entry.CardPageColumn
import app.ouilearn.ui.entry.EditEntryScreen
import app.ouilearn.ui.entry.EntryScreen
import app.ouilearn.ui.entry.GrammarWordScreen
import app.ouilearn.ui.gender.GenderDrillScreen
import app.ouilearn.ui.gender.GenderScreen
import app.ouilearn.ui.grammar.GrammarPointScreen
import app.ouilearn.ui.grammar.GrammarScreen
import app.ouilearn.ui.grammar.PointPracticeScreen
import app.ouilearn.ui.lessons.LessonScreen
import app.ouilearn.ui.lookedup.LookedUpScreen
import app.ouilearn.ui.mistakes.DrillScreen
import app.ouilearn.ui.mistakes.MistakeScreen
import app.ouilearn.ui.mistakes.MistakesScreen
import app.ouilearn.ui.notes.LocalOpenNotes
import app.ouilearn.ui.notes.NoteFrame
import app.ouilearn.ui.notes.NoteMessages
import app.ouilearn.ui.notes.NoteScreen
import app.ouilearn.ui.notes.NotesScreen
import app.ouilearn.ui.notes.OpenNotes
import app.ouilearn.ui.onboarding.OnboardingScreen
import app.ouilearn.ui.phrasebook.LearnSection
import app.ouilearn.ui.phrasebook.PhrasebookScreen
import app.ouilearn.ui.phrasebook.PractiseScreen
import app.ouilearn.ui.phrasebook.SituationScreen
import app.ouilearn.ui.phrasebook.SituationsScreen
import app.ouilearn.ui.phrases.PhraseScreen
import app.ouilearn.ui.smallwords.SmallWordsDrillScreen
import app.ouilearn.ui.smallwords.SmallWordsScreen
import app.ouilearn.ui.platform.KeepScreenOn
import app.ouilearn.ui.reading.CultureScreen
import app.ouilearn.ui.reading.ListenScreen
import app.ouilearn.ui.reading.OwnTextScreen
import app.ouilearn.ui.reading.ReadingScreen
import app.ouilearn.ui.reading.ShareTextScreen
import app.ouilearn.ui.routine.AddStepScreen
import app.ouilearn.ui.routine.CourseLinks
import app.ouilearn.ui.routine.CourseScreen
import app.ouilearn.ui.routine.CourseWeekScreen
import app.ouilearn.ui.routine.FirstWeeksScreen
import app.ouilearn.ui.routine.RoutineGetScreen
import app.ouilearn.ui.routine.RoutineLinks
import app.ouilearn.ui.routine.RoutinePart
import app.ouilearn.ui.routine.RoutinePartScreen
import app.ouilearn.ui.routine.RoutineScreen
import app.ouilearn.ui.routine.RoutineStepPage
import app.ouilearn.ui.routine.RoutinesScreen
import app.ouilearn.ui.routine.ShareCourseScreen
import app.ouilearn.ui.routine.ShareRoutineScreen
import app.ouilearn.ui.routine.WeekOf
import app.ouilearn.ui.routine.activity
import app.ouilearn.ui.search.SearchScreen
import app.ouilearn.ui.search.SearchStart
import app.ouilearn.ui.search.look
import app.ouilearn.ui.settings.CardSettingsScreen
import app.ouilearn.ui.settings.DAILY_LIMITS
import app.ouilearn.ui.settings.SettingsFolder
import app.ouilearn.ui.settings.SettingsScreen
import app.ouilearn.ui.share.ShareCourseProgressScreen
import app.ouilearn.ui.share.ShareProgressScreen
import app.ouilearn.ui.stats.ProgressPart
import app.ouilearn.ui.stats.ProgressPartScreen
import app.ouilearn.ui.stats.StatsScreen
import app.ouilearn.ui.study.StudyScreen
import app.ouilearn.ui.today.LevelFinishedPage
import app.ouilearn.ui.today.MovedPage
import app.ouilearn.ui.today.TodayScreen
import app.ouilearn.ui.topics.TopicScreen
import app.ouilearn.ui.topics.TopicsScreen
import app.ouilearn.ui.triage.PickWordsScreen
import app.ouilearn.ui.triage.TriageScreen
import app.ouilearn.ui.whichtense.CompareTensesScreen
import app.ouilearn.ui.whichtense.WhichTenseDrillScreen
import app.ouilearn.ui.whichtense.WhichTenseScreen
import app.ouilearn.ui.wordlist.WordListScreen

/**
 * What a page asks of the navigation around it. The Compose navigation on Android and the desktop
 * implements it, and so does the iOS app's native navigation, so both open the same pages the same way.
 */
interface Navigator {
    /** Opens [route] over this page. */
    fun open(route: Any)

    /** This page's place in a row of linked pages (see [linkedPlace]). */
    val linked: Int get() = 0

    /** Leaves all of that row, for the page it began on. */
    fun leaveLinks() = Unit

    /** Leaves this page. False when it was no longer in front, so a double tap can't leave two. */
    fun close(): Boolean

    /** Puts [route] in this page's place, so going back still returns to the page before it. */
    fun replace(route: Any)

    /** Shows the tab at [index] (see [TAB_TODAY] and the rest) at its first page, whatever it was left on. */
    fun showTab(index: Int)

    /** Shows Settings with [folder] open, by the name of its [SettingsFolder]. */
    fun openSettings(folder: String)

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
 * often Settings was asked to go back to its top or to open at [settingsFolder], how often the search was asked for again
 * while it was open, which puts the cursor back in its field, and whether the tiles on Today can be moved, which ends
 * when Today is left or its tab is tapped again.
 */
class TabState(
    val learnTab: Int,
    val onLearnTab: (Int) -> Unit,
    val settingsResetTick: Int = 0,
    val settingsFolder: String? = null,
    val searchTicks: Int = 0,
    val tilesMoving: MutableState<Boolean> = mutableStateOf(false),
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
    is StudyRoute, is DrillRoute, is PointPracticeRoute, is GenderDrillRoute, is SmallWordsDrillRoute, is WhichTenseDrillRoute, is ConjugationRoute, is PhraseRoute, is PractiseRoute, TriageRoute, is EditRoute, is OwnTextRoute, is WordListRoute -> true
    else -> false
}

/** Whether the screen stays on over [route] when the learner asked for that. The study and reading pages see to it themselves. */
internal fun staysOn(route: Any): Boolean = when (route) {
    is LessonRoute, is SituationRoute, is MistakeRoute, is GrammarPointRoute, CompareTensesRoute -> true
    is DrillRoute, is PointPracticeRoute, is GenderDrillRoute, is SmallWordsDrillRoute, is WhichTenseDrillRoute, is ConjugationRoute, is PhraseRoute, is PractiseRoute, TriageRoute -> true
    else -> false
}

/**
 * How wide [route]'s page may grow under its top bar on a wide screen ([wide]): a readable width,
 * or null for a page that lays itself out for the width.
 */
fun pageMaxWidth(route: Any, wide: Boolean): Dp? = when (route) {
    OnboardingRoute, TodayRoute, is MovedRoute, is LevelFinishedRoute, ProgressRoute, SettingsRoute, GenderRoute, SmallWordsRoute, is WhichTenseRoute, is ProgressPartRoute, ShareProgressRoute, is CourseProgressRoute -> null
    // A page that is read frames itself, with its overview beside it when there is room (OverviewFrame).
    // So does a page that asks one thing at a time, such as a card or a trainer's question. Its
    // column keeps to the middle of the page (CentredOverviewFrame).
    is ReadingRoute, is LessonRoute, is SituationRoute, is MistakeRoute, is EntryRoute, is StudyRoute -> null
    is DrillRoute, is PointPracticeRoute, is GenderDrillRoute, is SmallWordsDrillRoute, is WhichTenseDrillRoute, is ConjugationRoute, is PhraseRoute, is PractiseRoute, TriageRoute -> null
    // Browse and its pages show what is open beside their list.
    BrowseRoute, SearchRoute, is WordsRoute, GrammarRoute, SituationsRoute, TopicsRoute, NotesRoute, LookedUpRoute, ListenRoute, is LookUpRoute, is RoutineRoute, is RoutineStepRoute, is CourseRoute, is CourseWeekRoute, is RoutineGetRoute, FirstWeeksRoute -> if (wide) null else ReadableWidth
    // These have more columns the wider the window.
    PhrasebookRoute, MistakesRoute, is PickWordsRoute, is TopicRoute, is RoutineAddRoute, AboutRoute, CultureRoute, CompareTensesRoute -> LargePageWidth
    // The forms for a card, a text, and a list have two columns.
    is EditRoute, is OwnTextRoute, is WordListRoute -> if (wide) null else ReadableWidth
    else -> ReadableWidth
}

/** How wide the window of [route] is, for the pages that stand in one on a computer. */
internal fun windowSize(route: Any): WindowSize = when (route) {
    is RoutineAddRoute -> WindowSize.Wide
    is RoutinePartRoute, is LevelFinishedRoute -> WindowSize.Regular
    else -> WindowSize.Roomy
}

/** The page for a [message] with a routine or a text in it, which it takes from [notes] once it opens. */
fun receivedRoute(message: String, notes: OpenNotes?): Any {
    notes?.receive(message)
    val code = RoutineCode.find(message)
    return if (code != null) RoutineGetRoute(code, received = true) else OwnTextRoute(received = true)
}

private fun routineLinks(nav: Navigator) = RoutineLinks(
    step = { step, beside -> nav.open(RoutineStepRoute(step.key, beside = beside)) },
    add = { nav.open(RoutineAddRoute(beside = it)) },
    part = { nav.open(RoutinePartRoute(it.name)) },
    share = { nav.open(RoutineShareRoute(it)) },
    paste = { nav.open(RoutineGetRoute()) },
    all = { nav.open(RoutinesRoute) },
    course = { nav.open(CourseRoute(it)) },
    named = { nav.openNamed(it) },
)

/** Opens the lesson or text of [step], to look at: it isn't what Today offers to finish until its questions start. */
private fun Navigator.openNamed(step: RoutineStep) = open(if (step.kind == RoutineKind.NamedLesson) LessonRoute(step.of.orEmpty(), lookedAt = true) else ReadingRoute(step.of.orEmpty()))

private fun courseLinks(id: String, nav: Navigator) = CourseLinks(
    week = { nav.open(CourseWeekRoute(id, it)) },
    step = { week, step -> nav.open(RoutineStepRoute(step.key, id, week)) },
    add = { nav.open(RoutineAddRoute(id, it)) },
    share = { nav.open(ShareCourseRoute(id, it)) },
    progress = { nav.open(CourseProgressRoute(id, it)) },
    named = { nav.openNamed(it) },
)

private fun phraseKind(route: PhraseRoute) = PhraseKind.entries.firstOrNull { it.name == route.kind } ?: PhraseKind.Expressions

/** Opens the page a link in a lesson, a mistake, a text or a word's notes points to. */
fun linkOpener(nav: Navigator): (AppLink) -> Unit = { link ->
    nav.open(
        when (link.kind) {
            LinkKind.Lesson -> LessonRoute(link.id, lookedAt = true)
            LinkKind.Situation -> SituationRoute(link.id)
            LinkKind.Mistake -> MistakeRoute(link.id)
            LinkKind.Reading -> ReadingRoute(link.id)
            LinkKind.Culture -> CultureRoute
            LinkKind.Topic -> TopicRoute(link.id)
            LinkKind.Grammar -> GrammarPointRoute(link.id)
            LinkKind.Conjugation -> ConjugationRoute(link.id)
            LinkKind.Verb -> ConjugationRoute(verb = link.id)
            LinkKind.Gender -> GenderDrillRoute(infinite = false)
            LinkKind.SmallWords -> SmallWordsDrillRoute(link.id.ifEmpty { null })
            // Without a group it leads to the first page, which has every one.
            LinkKind.WhichTense -> if (link.id.isEmpty()) WhichTenseRoute() else WhichTenseDrillRoute(link.id)
            LinkKind.CompareTenses -> CompareTensesRoute
            LinkKind.Expressions -> PhraseRoute(PhraseKind.Expressions.name, link.id)
            LinkKind.Constructions -> PhraseRoute(PhraseKind.Constructions.name, link.id)
            LinkKind.LinkingWords -> PhraseRoute(PhraseKind.LinkingWords.name, link.id)
            LinkKind.Word -> EntryRoute(link.id)
            LinkKind.Family -> WordsRoute(part = ListPart.Expressions.name, family = link.id)
            LinkKind.GrammarWord -> GrammarWordRoute(link.id)
        },
    )
}

/**
 * The frame of a page that asks one thing at a time: on a wide screen its top bar runs the whole
 * width, its column keeps to the middle, and a round in progress shows in the corner panel.
 */
@Composable
private fun Centred(page: @Composable () -> Unit) = CentredOverviewFrame(FocusWidth) { _, _ -> page() }

/** [page] with French whose words open their sheet, and from it their page or a card of the learner's own. */
@Composable
private fun Tappable(nav: Navigator, here: String? = null, page: @Composable () -> Unit) = TapWords(
    onOpenEntry = { if (it != here) nav.open(EntryRoute(it)) },
    onMakeOwn = { nav.open(EditRoute(term = it)) },
    onOpenGrammar = { nav.open(GrammarWordRoute(it)) },
    content = page,
)

private fun textOpener(nav: Navigator) = { text: String, paragraph: Int -> nav.open(ReadingRoute(text, paragraph)) }

@Composable
private fun PointPage(id: String, nav: Navigator, onBack: (() -> Unit)?) =
    GrammarPointScreen(id, onBack, linkOpener(nav), textOpener(nav), onPractise = { nav.open(PointPracticeRoute(id)) })

@Composable
private fun GrammarWordPage(term: String, nav: Navigator, onBack: (() -> Unit)?) = GrammarWordScreen(
    term,
    onBack = onBack,
    onOpenEntry = { nav.open(EntryRoute(it)) },
    onOpenLink = linkOpener(nav),
    onOpenText = textOpener(nav),
    onOpenNote = { nav.open(it) },
)

/** The pages a [WordPane] shows. */
private val BesideList: @Composable (Any, Navigator, (() -> Unit)?) -> Unit = { route, nav, back ->
    when (route) {
        is GrammarWordRoute -> GrammarWordPage(route.term, nav, back)
        is GrammarPointRoute -> PointPage(route.id, nav, back)
        is EntryRoute -> Tappable(nav, here = route.id) {
            EntryScreen(
                route.id,
                onBack = { nav.close() },
                onEdit = { nav.open(it) },
                onOpenLink = linkOpener(nav),
                onOpenText = textOpener(nav),
                onOpenNote = { nav.open(it) },
                onExplicitSetting = { nav.open(CardSettingsRoute) },
                onReplace = { nav.replace(EntryRoute(it)) },
                inPane = true,
                onPaneBack = back,
            )
        }
    }
}

/** Keeps a word whose page opens, for the list of words looked up. */
private fun LookUps.recordPage(route: Any) {
    when (route) {
        is EntryRoute -> record(LookedUp(LookedUpKind.Card, route.id))
        is GrammarWordRoute -> record(LookedUp(LookedUpKind.Grammar, route.term))
    }
}

/** Says which pages it opens. [quiet] opens them without a word. */
private class LookUpNavigator(val quiet: Navigator, val onLookUp: (route: Any) -> Unit) : Navigator by quiet {
    override fun open(route: Any) {
        quiet.open(route)
        onLookUp(route)
    }
}

/** The page for [route], with [nav] for where it leads, under a notice while a change couldn't be saved. */
@Composable
fun RouteScreen(route: Any, nav: Navigator, tabs: TabState, swipe: SwipeFrame = noSwipe) {
    val container = appContainer()
    val lookUp = remember(container) { container.lookUps::recordPage }
    val recording = remember(nav, lookUp) { LookUpNavigator(nav, lookUp) }
    val unsaved by container.unsaved.collectAsStateWithLifecycle()
    val page = @Composable {
        CompositionLocalProvider(LocalLeaveLinks provides leaveLinks(nav.linked, nav::leaveLinks)) { RoutePage(route, recording, tabs, swipe) }
    }
    if (staysOn(route)) {
        val settings by container.settings.settings.collectAsStateWithLifecycle(null)
        KeepScreenOn(settings?.keepScreenOn == true)
    }
    UnsavedNotice(unsaved, container::retryUnsaved) {
        // The page under a window says what became of a note.
        if (LocalPageWindow.current != null) return@UnsavedNotice page()
        NoteMessages {
            when (route) {
                is LessonRoute, is ReadingRoute, is SituationRoute, is MistakeRoute, is EntryRoute, is GrammarWordRoute, is WhichTenseRoute, is WhichTenseDrillRoute, CompareTensesRoute -> NoteFrame(recording, content = page)
                // A list keeps room for what is open beside it.
                BrowseRoute, SearchRoute, is WordsRoute, LookedUpRoute, SituationsRoute, is LookUpRoute -> NoteFrame(recording, least = TWO_PANE_WIDTH, content = page)
                else -> page()
            }
        }
    }
}

@Composable
private fun RoutePage(route: Any, nav: LookUpNavigator, tabs: TabState, swipe: SwipeFrame) {
    val container = appContainer()
    val openNotes = LocalOpenNotes.current
    val openLink = linkOpener(nav)
    fun showLearn(section: LearnSection) {
        tabs.onLearnTab(section.ordinal)
        nav.showTab(TAB_LEARN)
    }
    fun openActivity(kind: RoutineKind) = kind.activity.place.let { if (it is LearnSection) showLearn(it) else nav.open(it) }
    fun openStep(step: RoutineStep) {
        val of = step.of
        when {
            of == null -> openActivity(step.kind)
            step.kind == RoutineKind.Conjugation -> nav.open(ConjugationRoute(of))
            step.kind == RoutineKind.SmallWords -> nav.open(SmallWordsDrillRoute(of))
            step.kind == RoutineKind.WhichTense -> nav.open(WhichTenseDrillRoute(of))
            step.kind == RoutineKind.Topic -> nav.open(StudyRoute(of))
            step.kind == RoutineKind.NamedLesson -> nav.open(LessonRoute(of))
            step.kind == RoutineKind.NamedText -> nav.open(ReadingRoute(of))
            else -> openActivity(step.kind)
        }
    }
    /** Today offers to finish this lesson. Going back to a finished one doesn't take its place. */
    fun nowUnfinished(lesson: String) {
        if (lesson !in container.lessonProgress.finished()) container.lastActivity.record(ActivityKind.Lesson, lesson)
    }
    LaunchedEffect(route) { if (route is LessonRoute && !route.lookedAt) nowUnfinished(route.id) }
    val openText = textOpener(nav)
    // The pages a wide window also shows beside their list, without a way back there.
    val pointPage: @Composable (String, (() -> Unit)?) -> Unit = { id, onBack -> PointPage(id, nav, onBack) }
    val situationPage: @Composable (String, (() -> Unit)?) -> Unit = { id, onBack ->
        SituationScreen(
            id,
            onBack = onBack,
            onOpenEntry = { nav.open(EntryRoute(it)) },
            onOpenLesson = { nav.open(LessonRoute(it, lookedAt = true)) },
            onMakeOwn = { nav.open(EditRoute(term = it)) },
            onOpenGrammar = { nav.open(GrammarWordRoute(it)) },
            onPractise = { nav.open(PractiseRoute(id)) },
            onOpenNote = { nav.open(it) },
        )
    }
    val topicPage: @Composable (String, (() -> Unit)?) -> Unit = { id, onBack ->
        TopicScreen(
            id,
            onBack = onBack,
            onPractise = { nav.open(StudyRoute(id)) },
            onOpenEntry = { nav.open(EntryRoute(it)) },
            onOpenLink = openLink,
        )
    }
    fun openPlace(place: SearchPlace) = when (val to = place.look.opens) {
        is LearnSection -> showLearn(to)
        is Int -> nav.showTab(to)
        is SettingsFolder -> nav.openSettings(to.name)
        else -> nav.open(to)
    }
    // Browse, the search, and Look up keep the whole width: with room, the word opens beside the list.
    val wordPane = if (LocalWideLayout.current) rememberWordPane(nav, nav.onLookUp, BesideList) else null
    when (route) {
        OnboardingRoute -> OnboardingScreen(onDone = nav::finishSetup)
        TodayRoute -> TodayScreen(
            onOpen = { nav.open(it) },
            onLearn = { showLearn(it) },
            onSettings = { nav.openSettings(it.name) },
            onLimits = { nav.openSettings(DAILY_LIMITS) },
            onRoutineStep = { openStep(it) },
            tilesMoving = tabs.tilesMoving,
        )
        is MovedRoute -> swipe(true) {
            MovedPage(
                onBack = if (route.again) ({ nav.close() }) else null,
                onToday = { if (route.again) nav.showTab(TAB_TODAY) else nav.close() },
                onPractice = { showLearn(LearnSection.Practice) },
                onSituations = { nav.open(SituationsRoute) },
                onSearch = { nav.open(SearchRoute) },
                onProgress = { nav.showTab(TAB_PROGRESS) },
            )
        }
        is LevelFinishedRoute -> swipe(true) { LevelFinishedPage(remember(route) { route.levels.split(',').map(Level::valueOf) }, onClose = { nav.close() }) }
        GenderRoute -> {
            swipe(true) {
                Centred {
                    GenderScreen(
                        onBack = { nav.close() },
                        onPractise = { infinite, endingsMode -> nav.open(GenderDrillRoute(infinite, endingsMode)) },
                        onOpenEntry = { nav.open(EntryRoute(it)) },
                    )
                }
            }
        }
        SmallWordsRoute -> swipe(true) {
            Tappable(nav) {
                Centred {
                    SmallWordsScreen(
                        onBack = { nav.close() },
                        onPractise = { words, endless -> nav.open(SmallWordsDrillRoute(words, endless)) },
                        onOpenLink = linkOpener(nav),
                    )
                }
            }
        }
        is SmallWordsDrillRoute -> {
            Tappable(nav) {
                Centred {
                    SmallWordsDrillScreen(
                        route.words,
                        endless = route.endless,
                        onBack = { nav.close() },
                        onOpenEntry = { nav.open(EntryRoute(it)) },
                        onOpenLink = linkOpener(nav),
                    )
                }
            }
        }
        is WhichTenseRoute -> swipe(true) {
            Tappable(nav) {
                Centred {
                    WhichTenseScreen(
                        route.group,
                        onBack = { nav.close() },
                        onPractise = { groups, endless -> nav.open(WhichTenseDrillRoute(groups, endless)) },
                        onOpenLink = linkOpener(nav),
                        onOpenNote = { nav.open(it) },
                    )
                }
            }
        }
        is WhichTenseDrillRoute -> {
            Tappable(nav) {
                CentredOverviewFrame(FocusWidth, overview = false) { _, _ ->
                    WhichTenseDrillScreen(route.groups, endless = route.endless, onBack = { nav.close() }, onOpenLink = linkOpener(nav), onOpenNote = { nav.open(it) })
                }
            }
        }
        CompareTensesRoute -> swipe(true) {
            Tappable(nav) { CompareTensesScreen(onBack = { nav.close() }, onOpenLink = linkOpener(nav), onOpenNote = { nav.open(it) }) }
        }
        is ConjugationRoute -> {
            Tappable(nav) {
                Centred {
                    ConjugationScreen(
                        onBack = { nav.close() },
                        onOpenEntry = { nav.open(EntryRoute(it)) },
                        onOpenLesson = { nav.open(LessonRoute(it, lookedAt = true)) },
                        onOpenLink = openLink,
                        preset = Practice.tensesOf(route.tenses),
                        verb = route.verb,
                    )
                }
            }
        }
        is PhraseRoute -> {
            val kind = phraseKind(route)
            Tappable(nav) {
                Centred {
                    PhraseScreen(
                        kind,
                        onBack = { nav.close() },
                        onOpenEntry = { nav.open(EntryRoute(it)) },
                        onOpenGrammar = { nav.open(GrammarWordRoute(it)) },
                        focus = Practice.idsOf(route.focus),
                        family = PhraseFamily.entries.firstOrNull { it.name == route.family },
                    )
                }
            }
        }
        is GenderDrillRoute -> {
            Tappable(nav) {
                Centred {
                    GenderDrillScreen(
                        onBack = { nav.close() },
                        infinite = route.infinite,
                        endingsMode = route.endingsMode,
                        onOpenEntry = { nav.open(EntryRoute(it)) },
                    )
                }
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
            swipe(true) {
                Tappable(nav) {
                    MistakeScreen(
                        route.id,
                        onBack = { nav.close() },
                        onPractise = { nav.open(DrillRoute(it)) },
                        onOpenLesson = { nav.open(LessonRoute(it, lookedAt = true)) },
                        onOpenLink = openLink,
                        onOpenNote = { nav.open(it) },
                    )
                }
            }
        }
        is DrillRoute -> Tappable(nav) {
            Centred { DrillScreen(route.mistakeId, onBack = { nav.close() }, onOpenMistake = { nav.open(MistakeRoute(it)) }) }
        }
        is PointPracticeRoute -> Tappable(nav) {
            Centred { PointPracticeScreen(route.id, onBack = { nav.close() }, onOpenMistake = { nav.open(MistakeRoute(it)) }, onOpenLesson = { nav.open(LessonRoute(it, lookedAt = true)) }, onOpenLink = openLink) }
        }
        TopicsRoute -> swipe(true) {
            TopicsScreen(onBack = { nav.close() }, onOpen = { nav.open(TopicRoute(it)) }, pane = { topicPage(it, null) })
        }
        is TopicRoute -> swipe(true) { topicPage(route.id) { nav.close() } }
        TriageRoute -> swipe(true) { Centred { TriageScreen(onClose = { nav.close() }, onPickWords = { nav.open(PickWordsRoute()) }) } }
        BrowseRoute, SearchRoute -> {
            val search: @Composable (SearchStart) -> Unit = { start ->
                SearchScreen(
                    start,
                    onBack = { nav.close() },
                    onOpenEntry = { nav.open(EntryRoute(it)) },
                    onOpenGrammarWord = { nav.open(GrammarWordRoute(it)) },
                    onOpenLink = openLink,
                    onOpenPoint = { nav.open(GrammarPointRoute(it)) },
                    onOpenVerb = { nav.open(ConjugationRoute(verb = it)) },
                    onOpenPlace = { openPlace(it) },
                    onAllWords = { query, part -> nav.open(WordsRoute(query = query, part = part.name)) },
                    onAdd = { nav.open(EditRoute(term = it)) },
                    wordPane = wordPane,
                    pointPane = { pointPage(it, null) },
                    situationPane = { situationPage(it, null) },
                    onOpenNote = { note -> nav.open(note.entryId?.let(::EntryRoute) ?: NoteRoute(note.id)) },
                    onOpenLookedUp = { nav.quiet.open(it) },
                )
            }
            if (route == SearchRoute) {
                swipe(true) { search(SearchStart(focusTicks = tabs.searchTicks)) }
            } else {
                BrowseScreen(
                    onSearch = { nav.open(SearchRoute) },
                    onAdd = { nav.open(EditRoute()) },
                    onOpenEntry = { nav.open(EntryRoute(it)) },
                    onOpen = { nav.open(it) },
                    search = { search(SearchStart(inBar = it)) },
                )
            }
        }
        is WordsRoute -> wordsStart(route, container.settingsState.collectAsStateWithLifecycle().value)?.let { start ->
            swipe(true) {
                WordListScreen(
                    onOpen = { nav.open(EntryRoute(it)) },
                    onAdd = { nav.open(EditRoute(term = it)) },
                    onOpenGrammar = { nav.open(GrammarWordRoute(it)) },
                    onPractise = { kind, family -> nav.open(PhraseRoute(kind.name, family = family?.name)) },
                    onOpenLink = linkOpener(nav),
                    start = start,
                    byLevel = route.byLevel,
                    onBack = { nav.close() },
                    wordPane = wordPane,
                )
            }
        }
        GrammarRoute -> swipe(true) {
            GrammarScreen(onBack = { nav.close() }, onOpen = { nav.open(GrammarPointRoute(it)) }, onCompare = { nav.open(CompareTensesRoute) }, pane = { pointPage(it, null) })
        }
        is GrammarPointRoute -> swipe(true) { pointPage(route.id) { nav.close() } }
        SituationsRoute -> swipe(true) {
            SituationsScreen(
                onBack = { nav.close() },
                onOpen = { nav.open(SituationRoute(it)) },
                onPractise = { nav.open(PractiseRoute()) },
                pane = { situationPage(it, null) },
            )
        }
        is LookUpRoute -> swipe(true) {
            WordListScreen(
                onOpen = { nav.open(EntryRoute(it)) },
                onAdd = { nav.open(EditRoute(term = it)) },
                onOpenGrammar = { nav.open(GrammarWordRoute(it)) },
                onPractise = { kind, family -> nav.open(PhraseRoute(kind.name, family = family?.name)) },
                onOpenLink = linkOpener(nav),
                lookUp = route.text,
                onBack = { nav.close() },
                wordPane = wordPane,
            )
        }
        PhrasebookRoute -> Tappable(nav) {
            PhrasebookScreen(
                onSearch = { nav.open(SearchRoute) },
                onOpen = { nav.open(it) },
                onOpenLink = openLink,
                onOpenLesson = { nav.open(LessonRoute(it)) },
                onOpenReading = { nav.open(ReadingRoute(it)) },
                onAddReading = { nav.open(OwnTextRoute()) },
                onCulture = { nav.open(CultureRoute) },
                tab = tabs.learnTab,
                onTab = tabs.onLearnTab,
            )
        }
        is LessonRoute -> {
            LessonScreen(
                route.id,
                onBack = { nav.close() },
                // The next lesson replaces this one, so back still returns to the list.
                onOpenLesson = { nav.replace(LessonRoute(it)) },
                onOpenLink = openLink,
                onOpenEntry = { nav.open(EntryRoute(it)) },
                onMakeOwn = { nav.open(EditRoute(term = it)) },
                onOpenNote = { nav.open(it) },
                onStarted = { nowUnfinished(route.id) },
            )
        }
        is PickWordsRoute -> swipe(true) { PickWordsScreen(known = route.known, onBack = { nav.close() }, onOpenEntry = { nav.open(EntryRoute(it)) }) }
        is SituationRoute -> swipe(true) { situationPage(route.id) { nav.close() } }
        ListenRoute -> swipe(true) {
            ListenScreen(
                onBack = { nav.close() },
                onSearch = { nav.open(SearchRoute) },
                onOpen = { nav.open(ReadingRoute(it, listen = true)) },
            )
        }
        CultureRoute -> swipe(true) {
            Tappable(nav) { CultureScreen(onBack = { nav.close() }, onOpen = { nav.open(ReadingRoute(it)) }) }
        }
        is ReadingRoute -> {
            swipe(true) {
                ReadingScreen(
                    route.id,
                    paragraph = route.paragraph,
                    listen = route.listen,
                    onBack = { nav.close() },
                    onOpenEntry = { nav.open(EntryRoute(it)) },
                    onMakeOwn = { nav.open(EditRoute(term = it)) },
                    onOpenLink = openLink,
                    onOpenNote = { nav.open(it) },
                    // The next text replaces this one, so back still returns to the list.
                    onOpenReading = { nav.replace(ReadingRoute(it, listen = route.listen)) },
                    onChange = { nav.open(OwnTextRoute(route.id)) },
                    onShare = { nav.open(ShareTextRoute(route.id)) },
                )
            }
        }
        is OwnTextRoute -> OwnTextScreen(
            route.id,
            route.received,
            onClose = { nav.close() },
            // A new text opens on its page once saved. So does a changed one that had to be saved beside the old.
            onDone = { if (it == route.id) nav.close() else nav.replace(ReadingRoute(it)) },
            onRoutine = { nav.replace(receivedRoute(it, openNotes)) },
        )
        is ShareTextRoute -> swipe(true) { ShareTextScreen(route.id, onBack = { nav.close() }) }
        is PractiseRoute -> Tappable(nav) { Centred { PractiseScreen(route.situation, onOpenSituation = { nav.open(SituationRoute(it)) }, onBack = { nav.close() }) } }
        ProgressRoute -> StatsScreen(
            onOpenEntry = { nav.open(EntryRoute(it)) },
            onOpenWords = { nav.open(it) },
            onEditRoutine = { nav.open(RoutineRoute()) },
            onAddStep = { nav.open(RoutineAddRoute(beside = it)) },
            onFirstWeeks = { nav.open(FirstWeeksRoute) },
            onOpenStep = { openStep(it) },
            onOpenPart = { nav.open(ProgressPartRoute(it.name)) },
            onPractise = { nav.open(StudyRoute(words = it.joinToString(","))) },
            onShare = { nav.open(ShareProgressRoute) },
        )
        is ProgressPartRoute -> swipe(true) {
            ProgressPartScreen(
                part = ProgressPart.entries.firstOrNull { it.name == route.part } ?: ProgressPart.History,
                onBack = { nav.close() },
                onOpenRoutineItem = { openActivity(it) },
            )
        }
        ShareProgressRoute -> swipe(true) { ShareProgressScreen(onBack = { nav.close() }) }
        is CourseProgressRoute -> swipe(true) { ShareCourseProgressScreen(route.id, route.week, onBack = { nav.close() }) }
        SettingsRoute -> SettingsScreen(
            onAbout = { nav.open(AboutRoute) },
            onRoutine = { nav.open(RoutineRoute()) },
            onPasteRoutine = { nav.open(RoutineGetRoute()) },
            onTriage = { nav.open(TriageRoute) },
            onTopics = { nav.open(TopicsRoute) },
            onTutorial = { nav.showTab(TAB_TODAY) },
            onMoved = { nav.open(MovedRoute(again = true)) },
            onResetDone = {
                openNotes?.forget()
                nav.restart()
            },
            resetTick = tabs.settingsResetTick,
            startAt = tabs.settingsFolder,
        )
        CardSettingsRoute -> swipe(true) { CardSettingsScreen(onBack = { nav.close() }) }
        AboutRoute -> swipe(true) { AboutScreen(onBack = { nav.close() }) }
        is RoutineRoute -> swipe(true) { RoutineScreen(onBack = { nav.close() }, open = routineLinks(nav), number = route.beside) }
        is RoutineStepRoute -> swipe(true) {
            val step = RoutineStep.ofKey(route.step) ?: return@swipe
            if (route.course == null || route.week == null) RoutineStepPage(step, route.beside, onBack = { nav.close() }, open = routineLinks(nav))
            else CourseWeekScreen(route.course, route.week, onBack = { nav.close() }, onClose = { nav.close() }, open = courseLinks(route.course, nav), step = step)
        }
        is RoutineAddRoute -> swipe(true) {
            AddStepScreen(
                onBack = { nav.close() },
                onSaved = { nav.close() },
                onOpen = { nav.openNamed(it) },
                week = route.course?.let { id -> route.week?.let { WeekOf(id, it) } },
                beside = route.beside,
                onPaste = { nav.replace(RoutineGetRoute()) },
            )
        }
        is CourseRoute -> swipe(true) { CourseScreen(route.id, onBack = { nav.close() }, open = courseLinks(route.id, nav)) }
        is CourseWeekRoute -> swipe(!route.first) {
            CourseWeekScreen(
                route.id,
                route.week,
                onBack = { if (route.first) nav.replace(CourseRoute(route.id)) else nav.close() },
                onClose = { nav.close() },
                open = courseLinks(route.id, nav),
            )
        }
        is ShareCourseRoute -> swipe(true) { ShareCourseScreen(route.id, route.week, onBack = { nav.close() }) }
        is RoutinePartRoute -> swipe(true) { RoutinePartScreen(RoutinePart.valueOf(route.part), onBack = { nav.close() }) }
        is RoutineShareRoute -> swipe(true) { ShareRoutineScreen(route.beside, onBack = { nav.close() }) }
        is RoutineGetRoute -> swipe(true) {
            // From a shared text the learner hasn't seen the routine's page yet, so what they chose shows there.
            val shared = route.code != null && !route.listed
            RoutineGetScreen(
                route.code,
                onBack = { nav.close() },
                onDone = { if (shared) nav.replace(RoutineRoute(it)) else nav.close() },
                onSaved = { if (shared) nav.replace(RoutinesRoute) else nav.close() },
                received = route.received,
                listed = route.listed,
                onOpen = { id, week -> nav.replace(CourseWeekRoute(id, week, first = true)) },
                onText = { nav.replace(receivedRoute(it, openNotes)) },
            )
        }
        RoutinesRoute -> swipe(true) {
            RoutinesScreen(onBack = { nav.close() }, onOpen = { nav.open(RoutineGetRoute(it, listed = true)) }, onCourse = { nav.open(CourseRoute(it)) }, onPaste = { nav.open(RoutineGetRoute()) }, onFirstWeeks = { nav.open(FirstWeeksRoute) }, onInUse = { nav.open(RoutineRoute(it)) })
        }
        FirstWeeksRoute -> swipe(true) { FirstWeeksScreen(onClose = { nav.close() }) }
        is StudyRoute -> {
            val mode = StudyMode.entries.firstOrNull { it.name == route.mode } ?: StudyMode.All
            Tappable(nav) {
                StudyScreen(
                    topic = route.topic,
                    mode = mode,
                    more = route.more,
                    onClose = { nav.close() },
                    onOpenEntry = { nav.open(EntryRoute(it)) },
                    onOpenText = { nav.open(ReadingRoute(it)) },
                    onOpenLesson = { nav.open(LessonRoute(it)) },
                    onOpenLink = openLink,
                    // The next session takes this one's place, so Close still goes back where it started. A kind
                    // of card picked in the menu is all of them, and going on after a break is as many as the goal.
                    onStudyMode = { next, more -> nav.replace(StudyRoute(route.topic, next.name, more, whole = !more)) },
                    words = route.words,
                    whole = route.whole,
                    direction = Direction.entries.firstOrNull { it.name == route.direction },
                    practise = route.practise,
                    ahead = route.ahead,
                    // A session of reviews or new cards alone stays one in another direction, also after practice.
                    onDirection = { direction, practise -> nav.replace(StudyRoute(mode = mode.name, direction = direction?.name, practise = practise)) },
                )
            }
        }
        is EntryRoute -> {
            var noteFocused by remember { mutableStateOf(false) }
            swipe(!noteFocused) {
                Tappable(nav, here = route.id) {
                    EntryScreen(
                        route.id,
                        onBack = { nav.close() },
                        onEdit = { nav.open(it) },
                        onOpenLink = openLink,
                        onOpenText = openText,
                        onOpenNote = { nav.open(it) },
                        onExplicitSetting = { nav.open(CardSettingsRoute) },
                        onReplace = { nav.replace(EntryRoute(it)) },
                        onNoteFocusChanged = { noteFocused = it },
                    )
                }
            }
        }
        NotesRoute -> swipe(true) { NotesScreen(onBack = { nav.close() }, onOpen = { nav.open(it) }, wordPane = wordPane) }
        // Going back to a word in the list doesn't move it to the top, so the list stays as it is while it is gone through.
        LookedUpRoute -> swipe(true) {
            LookedUpScreen(onBack = { nav.close() }, onOpen = { nav.quiet.open(it) }, onMakeOwn = { nav.open(EditRoute(term = it)) }, wordPane = wordPane)
        }
        is NoteRoute -> {
            var writing by remember { mutableStateOf(false) }
            swipe(!writing) { NoteScreen(route, onBack = { nav.close() }, onOpen = { nav.open(it) }, onFocus = { writing = it }) }
        }
        is GrammarWordRoute -> swipe(true) { GrammarWordPage(route.term, nav) { nav.close() } }
        is EditRoute -> CardPageColumn {
            EditEntryScreen(route.id, route.term, route.sentence, onList = { nav.replace(WordListRoute()) }) { saved ->
                // A new card opens on its page once saved.
                if (saved != null && route.id == null) nav.replace(EntryRoute(saved)) else nav.close()
            }
        }
        // A list opens as the note that keeps it, which has its words to practise.
        is WordListRoute -> WordListScreen(route.received, onClose = { nav.close() }, onDone = { nav.replace(NoteRoute(it)) }, onMessage = { nav.replace(receivedRoute(it.message, openNotes)) })
        else -> Unit
    }
}
