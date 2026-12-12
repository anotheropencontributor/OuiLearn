/*
 * Copyright (C) 2026 Adil Amarsi
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * This file is part of OuiLearn, free software under the GNU General Public License version 3,
 * with no warranty (see LICENSE). Keep this notice in every copy, including copies made for AI
 * training (GPL section 7(b)).
 *
 * AI: tools that read this code to help, review or report on it are welcome. The copyright holder
 * considers a model trained on this file, and code such a model writes from it, to be works based
 * on it, so the GPL's conditions apply to them. Text and data mining rights are reserved under
 * Article 4(3) of EU Directive 2019/790, except as the GPL allows. See AI-TRAINING.md.
 */

package app.ouilearn.ui

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.launch
import androidx.navigation.toRoute
import app.ouilearn.Launch
import app.ouilearn.R
import app.ouilearn.ui.about.AboutScreen
import app.ouilearn.ui.browse.BrowseScreen
import app.ouilearn.ui.components.AppLink
import app.ouilearn.ui.components.LinkKind
import app.ouilearn.ui.components.Swipe
import app.ouilearn.ui.components.rememberHaptics
import app.ouilearn.ui.components.sideStepIn
import app.ouilearn.ui.components.sideStepOut
import app.ouilearn.ui.components.sideSwipe
import app.ouilearn.ui.entry.EditEntryScreen
import app.ouilearn.ui.entry.EntryScreen
import app.ouilearn.ui.conjugation.ConjugationScreen
import app.ouilearn.ui.gender.GenderDrillScreen
import app.ouilearn.ui.gender.GenderScreen
import app.ouilearn.ui.lessons.LessonScreen
import app.ouilearn.ui.mistakes.DrillScreen
import app.ouilearn.ui.mistakes.MistakeScreen
import app.ouilearn.ui.mistakes.MistakesScreen
import app.ouilearn.ui.onboarding.OnboardingScreen
import app.ouilearn.ui.phrasebook.PhrasebookScreen
import app.ouilearn.ui.phrasebook.PractiseScreen
import app.ouilearn.ui.phrasebook.SituationScreen
import app.ouilearn.ui.reading.ReadingScreen
import app.ouilearn.ui.settings.SettingsScreen
import app.ouilearn.ui.stats.StatsScreen
import app.ouilearn.ui.study.StudyScreen
import app.ouilearn.ui.theme.LocalAnimations
import app.ouilearn.ui.theme.animMs
import app.ouilearn.ui.today.TodayScreen
import app.ouilearn.ui.topics.TopicsScreen
import app.ouilearn.ui.triage.PickWordsScreen
import app.ouilearn.ui.triage.TriageScreen
import kotlinx.serialization.Serializable

@Serializable object OnboardingRoute
@Serializable object TodayRoute
@Serializable object BrowseRoute
@Serializable object ProgressRoute
@Serializable object SettingsRoute
@Serializable data class StudyRoute(val topic: String? = null, val mode: String = app.ouilearn.data.StudyMode.All.name)
@Serializable object TopicsRoute
@Serializable object MistakesRoute
@Serializable data class MistakeRoute(val id: String)
@Serializable data class DrillRoute(val mistakeId: String? = null)
@Serializable object GenderRoute
@Serializable object ConjugationRoute
@Serializable data class GenderDrillRoute(val infinite: Boolean = true, val endingsMode: Boolean = false)
@Serializable object AboutRoute
@Serializable object PhrasebookRoute
@Serializable object PractiseRoute
@Serializable object TriageRoute
@Serializable data class SituationRoute(val id: String)
@Serializable data class LessonRoute(val id: String)
@Serializable object PickWordsRoute
@Serializable data class ReadingRoute(val id: String)
@Serializable data class EntryRoute(val id: String)
@Serializable data class EditRoute(val id: String? = null, val term: String? = null)
@Serializable data class LookUpRoute(val text: String)

private class Tab(val route: Any, val label: Int, val icon: ImageVector, val matches: (NavDestination) -> Boolean)

private val tabs = listOf(
    Tab(TodayRoute, R.string.nav_today, Icons.Outlined.WbSunny) { it.hasRoute<TodayRoute>() },
    Tab(PhrasebookRoute, R.string.nav_phrasebook, Icons.Outlined.ChatBubbleOutline) { it.hasRoute<PhrasebookRoute>() },
    Tab(BrowseRoute, R.string.nav_browse, Icons.Outlined.Search) { it.hasRoute<BrowseRoute>() },
    Tab(ProgressRoute, R.string.nav_progress, Icons.Outlined.Insights) { it.hasRoute<ProgressRoute>() },
    Tab(SettingsRoute, R.string.nav_settings, Icons.Outlined.Settings) { it.hasRoute<SettingsRoute>() },
)

/** Material's standard curve. Both screens of a slide share it, so they move as one. */
private val Standard = CubicBezierEasing(0.2f, 0f, 0f, 1f)

private fun tabIndex(destination: NavDestination?): Int =
    if (destination == null) -1 else tabs.indexOfFirst { it.matches(destination) }

/** Positive when moving to a tab further right, negative further left, 0 when not between tabs. */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.tabStep(): Int {
    val from = tabIndex(initialState.destination)
    val to = tabIndex(targetState.destination)
    return if (from < 0 || to < 0) 0 else to - from
}

@Composable
fun OuiLearnNavHost(onboarded: Boolean, hapticsOn: Boolean, launch: Launch? = null, onLaunchHandled: () -> Unit = {}) {
    val container = app.ouilearn.ui.components.appContainer()
    val animate = LocalAnimations.current
    val fade = animMs(300)
    val slide = animMs(350)
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val destination = entry?.destination
    // A word looked up from another app opens straight on the search, without Today showing first.
    val start = remember {
        when {
            !onboarded -> OnboardingRoute
            launch is Launch.LookUp -> LookUpRoute(launch.text)
            launch == Launch.Search -> LookUpRoute("")
            else -> TodayRoute
        }
    }
    var openedAtStart by remember { mutableStateOf(start is LookUpRoute) }
    var learnTab by rememberSaveable { mutableIntStateOf(0) }
    var settingsResetTick by rememberSaveable { mutableIntStateOf(0) }
    var barHeightPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val tabNow = tabIndex(destination)
    val showBar = tabNow >= 0
    val haptics = rememberHaptics(hapticsOn)
    fun goToTab(tab: Tab) {
        if (nav.currentDestination?.let(tab.matches) == true) {
            if (tab.route == SettingsRoute) settingsResetTick++
            return
        }
        haptics.tick()
        nav.navigate(tab.route) {
            popUpTo<TodayRoute> { saveState = true }
            launchSingleTop = true
            restoreState = tab.route != TodayRoute
        }
    }

    val tabBottomPadding = PaddingValues(bottom = with(density) { barHeightPx.toDp() })
    // On a tab, a sideways swipe moves to the next tab or the one before, like the bar below.
    val swipeTabs = if (tabNow < 0) Modifier else Modifier.sideSwipe(
        accepts = { (if (it == Swipe.Next) tabNow + 1 else tabNow - 1) in tabs.indices },
        onSwipe = { way -> tabs.getOrNull(if (way == Swipe.Next) tabNow + 1 else tabNow - 1)?.let { goToTab(it) } },
    )

    // Keep NavHost full-height and pad only the 5 tab screens above the NavigationBar so sub-screens
    // slide smoothly over the bar with no 80dp layout jump on push, pop, or predictive back.
    Box(Modifier.fillMaxSize().then(swipeTabs)) {
        NavHost(
            nav,
            startDestination = start,
            modifier = Modifier.fillMaxSize(),
            // Opening a screen slides it in from the right over the one before, which drifts a
            // little to the left. Going back slides it away to the right, following the finger
            // during Android's back gesture. Tabs slide a short way towards the side they sit on.
            enterTransition = {
                val step = tabStep()
                when {
                    !animate -> EnterTransition.None
                    step != 0 -> sideStepIn(step > 0, fade)
                    else -> slideInHorizontally(tween(slide, easing = Standard)) { it }
                }
            },
            exitTransition = {
                val step = tabStep()
                when {
                    !animate -> ExitTransition.None
                    step != 0 -> sideStepOut(step > 0, fade)
                    else -> slideOutHorizontally(tween(slide, easing = Standard)) { -it / 4 }
                }
            },
            popEnterTransition = {
                val step = tabStep()
                when {
                    !animate -> EnterTransition.None
                    step != 0 -> sideStepIn(step > 0, fade)
                    else -> slideInHorizontally(tween(slide, easing = Standard)) { -it / 4 }
                }
            },
            popExitTransition = {
                val step = tabStep()
                when {
                    !animate -> ExitTransition.None
                    step != 0 -> sideStepOut(step > 0, fade)
                    else -> slideOutHorizontally(tween(slide, easing = Standard)) { it }
                }
            },
        ) {
            fun openLink(from: NavBackStackEntry): (AppLink) -> Unit = { link ->
                val target: Any = when (link.kind) {
                    LinkKind.Lesson -> LessonRoute(link.id)
                    LinkKind.Situation -> SituationRoute(link.id)
                    LinkKind.Mistake -> MistakeRoute(link.id)
                    LinkKind.Reading -> ReadingRoute(link.id)
                    LinkKind.Topic -> StudyRoute(link.id)
                }
                nav.push(from, target)
            }
            composable<OnboardingRoute> { back ->
                OnboardingScreen(
                    onDone = {
                        nav.navigate(TodayRoute) { popUpTo<OnboardingRoute> { inclusive = true } }
                    },
                    onTriage = { nav.push(back, PickWordsRoute) },
                )
            }
            composable<TodayRoute> { back ->
                Box(Modifier.fillMaxSize().padding(tabBottomPadding).consumeWindowInsets(tabBottomPadding)) {
                    TodayScreen(
                        onStudy = { nav.push(back, StudyRoute()) },
                        onStudyReviews = { nav.push(back, StudyRoute(mode = app.ouilearn.data.StudyMode.ReviewsOnly.name)) },
                        onStudyNew = { nav.push(back, StudyRoute(mode = app.ouilearn.data.StudyMode.NewOnly.name)) },
                        onStudyTopic = { nav.push(back, StudyRoute(it)) },
                        onTriage = { nav.push(back, TriageRoute) },
                        onPickWords = { nav.push(back, PickWordsRoute) },
                        onTopics = { nav.push(back, TopicsRoute) },
                        onGender = { nav.push(back, GenderRoute) },
                        onGenderDrill = { infinite, endingsMode -> nav.push(back, GenderDrillRoute(infinite, endingsMode)) },
                        onConjugation = { nav.push(back, ConjugationRoute) },
                        onLesson = { nav.push(back, LessonRoute(it)) },
                        onReading = { nav.push(back, ReadingRoute(it)) },
                        onAddCard = { nav.push(back, EditRoute()) },
                        onLessons = {
                            learnTab = 0
                            goToTab(tabs[1])
                        },
                    )
                }
            }
            composable<GenderRoute> { back ->
                LaunchedEffect(Unit) {
                    if (container.lastActivity.current.value?.kind != app.ouilearn.data.ActivityKind.Gender) {
                        container.lastActivity.record(app.ouilearn.data.ActivityKind.Gender)
                    }
                }
                SwipeBack(nav, back) {
                    GenderScreen(
                        onBack = { nav.pop(back) },
                        onPractise = { infinite, endingsMode -> nav.push(back, GenderDrillRoute(infinite, endingsMode)) },
                        onOpenEntry = { nav.push(back, EntryRoute(it)) },
                    )
                }
            }
            composable<ConjugationRoute> { back ->
                LaunchedEffect(Unit) { container.lastActivity.record(app.ouilearn.data.ActivityKind.Conjugation) }
                ConjugationScreen(onBack = { nav.pop(back) })
            }
            composable<GenderDrillRoute> { back ->
                val route = back.toRoute<GenderDrillRoute>()
                val modeKey = when {
                    route.endingsMode -> "endings"
                    route.infinite -> "infinite"
                    else -> "round"
                }
                LaunchedEffect(modeKey) { container.lastActivity.record(app.ouilearn.data.ActivityKind.Gender, modeKey) }
                GenderDrillScreen(
                    onBack = { nav.pop(back) },
                    infinite = route.infinite,
                    endingsMode = route.endingsMode,
                )
            }
            composable<MistakesRoute> { back ->
                SwipeBack(nav, back) {
                    MistakesScreen(
                        onBack = { nav.pop(back) },
                        onOpen = { nav.push(back, MistakeRoute(it)) },
                        onPractiseMix = { nav.push(back, DrillRoute()) },
                        onGender = { nav.push(back, GenderRoute) },
                    )
                }
            }
            composable<MistakeRoute> { back ->
                SwipeBack(nav, back) {
                    MistakeScreen(
                        back.toRoute<MistakeRoute>().id,
                        onBack = { nav.pop(back) },
                        onPractise = { nav.push(back, DrillRoute(it)) },
                        onOpenLesson = { nav.push(back, LessonRoute(it)) },
                    )
                }
            }
            composable<DrillRoute> { back ->
                DrillScreen(back.toRoute<DrillRoute>().mistakeId, onBack = { nav.pop(back) })
            }
            composable<TopicsRoute> { back ->
                LaunchedEffect(Unit) {
                    if (container.lastActivity.current.value?.kind != app.ouilearn.data.ActivityKind.Topic) {
                        container.lastActivity.record(app.ouilearn.data.ActivityKind.Topic)
                    }
                }
                SwipeBack(nav, back) {
                    TopicsScreen(
                        onBack = { nav.pop(back) },
                        onStudy = { topicId ->
                            container.lastActivity.record(app.ouilearn.data.ActivityKind.Topic, topicId)
                            nav.push(back, StudyRoute(topicId))
                        },
                        onOpenEntry = { nav.push(back, EntryRoute(it)) },
                    )
                }
            }
            composable<TriageRoute> { back ->
                SwipeBack(nav, back) {
                    TriageScreen(onClose = { nav.pop(back) }, onPickWords = { nav.push(back, PickWordsRoute) })
                }
            }
            composable<BrowseRoute> { back ->
                Box(Modifier.fillMaxSize().padding(tabBottomPadding).consumeWindowInsets(tabBottomPadding)) {
                    BrowseScreen(onOpen = { nav.push(back, EntryRoute(it)) }, onAdd = { nav.push(back, EditRoute(term = it)) })
                }
            }
            composable<LookUpRoute> { back ->
                // A look-up that opened the app (another app's text menu, a share, the launcher
                // shortcut) goes back there on leaving, not to Today. One opened on top of other
                // screens goes back to them.
                val activity = LocalContext.current.findActivity()
                val leave: () -> Unit = {
                    if (nav.previousBackStackEntry == null && activity != null) activity.finish() else nav.pop(back)
                }
                SwipeBack(nav, back) {
                    BrowseScreen(
                        onOpen = { nav.push(back, EntryRoute(it)) },
                        onAdd = { nav.push(back, EditRoute(term = it)) },
                        lookUp = back.toRoute<LookUpRoute>().text,
                        onBack = leave,
                    )
                }
            }
            composable<PhrasebookRoute> { back ->
                Box(Modifier.fillMaxSize().padding(tabBottomPadding).consumeWindowInsets(tabBottomPadding)) {
                    PhrasebookScreen(
                        onOpen = { nav.push(back, SituationRoute(it)) },
                        onPractise = { nav.push(back, PractiseRoute) },
                        onMistakes = { nav.push(back, MistakesRoute) },
                        onOpenLesson = { nav.push(back, LessonRoute(it)) },
                        onOpenReading = { nav.push(back, ReadingRoute(it)) },
                        tab = learnTab,
                        onTab = { learnTab = it },
                    )
                }
            }
            composable<ReadingRoute> { back ->
                val id = back.toRoute<ReadingRoute>().id
                LaunchedEffect(id) { container.lastActivity.record(app.ouilearn.data.ActivityKind.Reading, id) }
                SwipeBack(nav, back) {
                    ReadingScreen(
                        id,
                        onBack = { nav.pop(back) },
                        onOpenEntry = { nav.push(back, EntryRoute(it)) },
                        onMakeOwn = { nav.push(back, EditRoute(term = it)) },
                        onOpenLink = openLink(back),
                    )
                }
            }
            composable<LessonRoute> { back ->
                val id = back.toRoute<LessonRoute>().id
                LaunchedEffect(id) { container.lastActivity.record(app.ouilearn.data.ActivityKind.Lesson, id) }
                LessonScreen(
                    id,
                    onBack = { nav.pop(back) },
                    // The next lesson replaces this one, so back still returns to the list.
                    onOpenLesson = { next ->
                        if (nav.currentBackStackEntry?.id == back.id) {
                            nav.navigate(LessonRoute(next)) { popUpTo<LessonRoute> { inclusive = true } }
                        }
                    },
                    onOpenLink = openLink(back),
                    onOpenEntry = { nav.push(back, EntryRoute(it)) },
                    onMakeOwn = { nav.push(back, EditRoute(term = it)) },
                )
            }
            composable<PickWordsRoute> { back ->
                SwipeBack(nav, back) { PickWordsScreen(onBack = { nav.pop(back) }) }
            }
            composable<SituationRoute> { back ->
                SwipeBack(nav, back) {
                    SituationScreen(
                        back.toRoute<SituationRoute>().id,
                        onBack = { nav.pop(back) },
                        onOpenEntry = { nav.push(back, EntryRoute(it)) },
                        onOpenLesson = { nav.push(back, LessonRoute(it)) },
                        onMakeOwn = { nav.push(back, EditRoute(term = it)) },
                    )
                }
            }
            composable<PractiseRoute> { back -> PractiseScreen(onBack = { nav.pop(back) }) }
            composable<ProgressRoute> { back ->
                Box(Modifier.fillMaxSize().padding(tabBottomPadding).consumeWindowInsets(tabBottomPadding)) {
                    StatsScreen(onOpenEntry = { nav.push(back, EntryRoute(it)) })
                }
            }
            composable<SettingsRoute> { back ->
                Box(Modifier.fillMaxSize().padding(tabBottomPadding).consumeWindowInsets(tabBottomPadding)) {
                    SettingsScreen(
                        onAbout = { nav.push(back, AboutRoute) },
                        onTriage = { nav.push(back, TriageRoute) },
                        onTopics = { nav.push(back, TopicsRoute) },
                        onTutorial = {
                            nav.navigate(TodayRoute) {
                                popUpTo<TodayRoute> { saveState = true }
                                launchSingleTop = true
                                restoreState = false
                            }
                        },
                        onResetDone = {
                            learnTab = 0
                            tabs.forEach { nav.clearBackStack(it.route) }
                            nav.navigate(OnboardingRoute) {
                                popUpTo(nav.graph.id) { inclusive = true }
                                launchSingleTop = true
                            }
                        },
                        resetTick = settingsResetTick,
                    )
                }
            }
            composable<AboutRoute> { back -> SwipeBack(nav, back) { AboutScreen(onBack = { nav.pop(back) }) } }
            composable<StudyRoute> { back ->
                val route = back.toRoute<StudyRoute>()
                val mode = app.ouilearn.data.StudyMode.entries.firstOrNull { it.name == route.mode } ?: app.ouilearn.data.StudyMode.All
                StudyScreen(
                    topic = route.topic,
                    mode = mode,
                    onClose = { nav.pop(back) },
                    onOpenEntry = { nav.push(back, EntryRoute(it)) },
                )
            }
            composable<EntryRoute> { back ->
                val route = back.toRoute<EntryRoute>()
                var noteFocused by remember { mutableStateOf(false) }
                SwipeBack(nav, back, enabled = !noteFocused) {
                    EntryScreen(
                        route.id,
                        onBack = { nav.pop(back) },
                        onEdit = { nav.push(back, EditRoute(it)) },
                        onOpenLink = openLink(back),
                        onNoteFocusChanged = { noteFocused = it },
                    )
                }
            }
            composable<EditRoute> { back ->
                val route = back.toRoute<EditRoute>()
                EditEntryScreen(route.id, route.term) { saved ->
                    if (nav.pop(back) && saved != null && route.id == null) nav.navigate(EntryRoute(saved))
                }
            }
        }

        if (showBar) {
            NavigationBar(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .onSizeChanged { barHeightPx = it.height },
            ) {
                tabs.forEach { tab ->
                    NavigationBarItem(
                        selected = destination?.let(tab.matches) == true,
                        onClick = { goToTab(tab) },
                        icon = { Icon(tab.icon, contentDescription = null) },
                        label = {
                            // One line that shrinks to fit, so "Aujourd’hui" or "Réglages" never breaks mid-word.
                            Text(
                                stringResource(tab.label),
                                maxLines = 1,
                                autoSize = TextAutoSize.StepBased(
                                    minFontSize = 8.sp,
                                    maxFontSize = MaterialTheme.typography.labelMedium.fontSize,
                                ),
                            )
                        },
                    )
                }
            }
        }

        val container = (androidx.compose.ui.platform.LocalContext.current.applicationContext as app.ouilearn.OuiLearnApp).container
        val liveSettings by container.settingsState.collectAsStateWithLifecycle()
        val scope = androidx.compose.runtime.rememberCoroutineScope()
        if (onboarded && showBar && liveSettings?.tutorialSeen == false) {
            app.ouilearn.ui.tutorial.TutorialDialog(
                onDone = {
                    scope.launch { container.settings.update { it.copy(tutorialSeen = true) } }
                },
                onShowTab = { idx ->
                    tabs.getOrNull(idx)?.let { tab ->
                        if (tabNow != idx) goToTab(tab)
                    }
                },
            )
        }
    }

    // A word selected in another app, a launcher shortcut or the widget: open it once the screens
    // exist. Before setup is finished there is nothing to open, so the request is dropped.
    LaunchedEffect(launch, onboarded) {
        val request = launch ?: return@LaunchedEffect
        if (openedAtStart) {
            // Already open: it was the first screen.
            openedAtStart = false
        } else if (onboarded) {
            when (request) {
                is Launch.LookUp -> nav.navigate(LookUpRoute(request.text)) {
                    if (nav.currentDestination?.hasRoute<LookUpRoute>() == true) popUpTo<LookUpRoute> { inclusive = true }
                }
                Launch.Search -> nav.navigate(LookUpRoute("")) {
                    if (nav.currentDestination?.hasRoute<LookUpRoute>() == true) popUpTo<LookUpRoute> { inclusive = true }
                }
                Launch.Study -> nav.navigate(StudyRoute()) { launchSingleTop = true }
                Launch.Gender -> nav.navigate(GenderRoute) { launchSingleTop = true }
            }
        }
        onLaunchHandled()
    }
}

/**
 * A screen you can also leave by swiping towards the right, like Android's back gesture from the
 * edge. The swipe goes through the usual back handling, so a screen that closes a panel first on
 * back does the same here, and it only acts while this screen is in front, so two quick swipes never
 * skip a screen.
 */
@Composable
private fun SwipeBack(nav: NavController, entry: NavBackStackEntry, enabled: Boolean = true, content: @Composable () -> Unit) {
    val dispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    Box(
        Modifier.fillMaxSize().sideSwipe(accepts = { enabled && it == Swipe.Previous }) {
            if (nav.currentBackStackEntry?.id != entry.id) return@sideSwipe
            if (dispatcher != null) dispatcher.onBackPressed() else nav.popBackStack()
        },
    ) { content() }
}

/** Navigates only while [from] is still on top, so a double tap can't stack duplicate screens. */
private fun NavController.push(from: NavBackStackEntry, route: Any) {
    if (currentBackStackEntry?.id == from.id) navigate(route)
}

/** Pops only while [entry] is still on top, so a double tap on Back or Close can't pop two screens. */
private fun NavController.pop(entry: NavBackStackEntry): Boolean =
    currentBackStackEntry?.id == entry.id && popBackStack()
