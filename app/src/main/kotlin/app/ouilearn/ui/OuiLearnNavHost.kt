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

import androidx.activity.compose.BackHandler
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.sp
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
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
@Serializable data class StudyRoute(val topic: String? = null)
@Serializable object TopicsRoute
@Serializable object MistakesRoute
@Serializable data class MistakeRoute(val id: String)
@Serializable data class DrillRoute(val mistakeId: String? = null)
@Serializable object GenderRoute
@Serializable object GenderDrillRoute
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
    val tabNow = tabIndex(destination)
    val showBar = tabNow >= 0
    val haptics = rememberHaptics(hapticsOn)
    fun goToTab(tab: Tab) {
        if (nav.currentDestination?.let(tab.matches) == true) return
        haptics.tick()
        nav.navigate(tab.route) {
            popUpTo<TodayRoute> { saveState = true }
            launchSingleTop = true
            restoreState = tab.route != TodayRoute
        }
    }

    Scaffold(
        bottomBar = {
            if (showBar) {
                NavigationBar {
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
        },
    ) { padding ->
        // Only the bottom bar's space is taken here. The status bar inset is left for each screen's top
        // app bar; consuming it here put titles and buttons under a translucent status bar.
        val bottom = PaddingValues(bottom = padding.calculateBottomPadding())
        // On a tab, a sideways swipe moves to the next tab or the one before, like the bar below.
        val swipeTabs = if (tabNow < 0) Modifier else Modifier.sideSwipe(
            accepts = { (if (it == Swipe.Next) tabNow + 1 else tabNow - 1) in tabs.indices },
            onSwipe = { way -> tabs.getOrNull(if (way == Swipe.Next) tabNow + 1 else tabNow - 1)?.let { goToTab(it) } },
        )
        Box(Modifier.fillMaxSize().padding(bottom).consumeWindowInsets(bottom).then(swipeTabs)) {
            NavHost(
                nav,
                startDestination = start,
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
                val openLink: (AppLink) -> Unit = { link ->
                    when (link.kind) {
                        LinkKind.Lesson -> nav.navigate(LessonRoute(link.id))
                        LinkKind.Situation -> nav.navigate(SituationRoute(link.id))
                        LinkKind.Mistake -> nav.navigate(MistakeRoute(link.id))
                        LinkKind.Reading -> nav.navigate(ReadingRoute(link.id))
                        LinkKind.Topic -> nav.navigate(StudyRoute(link.id))
                    }
                }
                composable<OnboardingRoute> {
                    OnboardingScreen(onDone = { triage ->
                        nav.navigate(TodayRoute) { popUpTo<OnboardingRoute> { inclusive = true } }
                        if (triage) nav.navigate(TriageRoute)
                    })
                }
                composable<TodayRoute> {
                    TodayScreen(
                        onStudy = { nav.navigate(StudyRoute()) },
                        onTriage = { nav.navigate(TriageRoute) },
                        onPickWords = { nav.navigate(PickWordsRoute) },
                        onTopics = { nav.navigate(TopicsRoute) },
                        onGender = { nav.navigate(GenderRoute) },
                        onLesson = { nav.navigate(LessonRoute(it)) },
                        onReading = { nav.navigate(ReadingRoute(it)) },
                        onAddCard = { nav.navigate(EditRoute()) },
                        onLessons = {
                            nav.navigate(PhrasebookRoute) {
                                popUpTo<TodayRoute> { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                    )
                }
                composable<GenderRoute> { back ->
                    SwipeBack(nav, back) { GenderScreen(onBack = { nav.pop(back) }, onPractise = { nav.navigate(GenderDrillRoute) }) }
                }
                composable<GenderDrillRoute> { back -> GenderDrillScreen(onBack = { nav.pop(back) }) }
                composable<MistakesRoute> { back ->
                    SwipeBack(nav, back) {
                        MistakesScreen(
                            onBack = { nav.pop(back) },
                            onOpen = { nav.navigate(MistakeRoute(it)) },
                            onPractiseMix = { nav.navigate(DrillRoute()) },
                            onGender = { nav.navigate(GenderRoute) },
                        )
                    }
                }
                composable<MistakeRoute> { back ->
                    SwipeBack(nav, back) {
                        MistakeScreen(
                            back.toRoute<MistakeRoute>().id,
                            onBack = { nav.pop(back) },
                            onPractise = { nav.navigate(DrillRoute(it)) },
                            onOpenLesson = { nav.navigate(LessonRoute(it)) },
                        )
                    }
                }
                composable<DrillRoute> { back ->
                    DrillScreen(back.toRoute<DrillRoute>().mistakeId, onBack = { nav.pop(back) })
                }
                composable<TopicsRoute> { back ->
                    SwipeBack(nav, back) { TopicsScreen(onBack = { nav.pop(back) }, onStudy = { nav.navigate(StudyRoute(it)) }) }
                }
                composable<TriageRoute> { back -> TriageScreen(onClose = { nav.pop(back) }, onPickWords = { nav.navigate(PickWordsRoute) }) }
                composable<BrowseRoute> {
                    BrowseScreen(onOpen = { nav.navigate(EntryRoute(it)) }, onAdd = { nav.navigate(EditRoute(term = it)) })
                }
                composable<LookUpRoute> { back ->
                    // A look-up that opened the app (another app's text menu, a share, the launcher
                    // shortcut) goes back there on leaving, not to Today. One opened on top of other
                    // screens goes back to them.
                    val activity = LocalContext.current.findActivity()
                    val leave: () -> Unit = {
                        if (nav.previousBackStackEntry == null && activity != null) activity.finish() else nav.pop(back)
                    }
                    BackHandler(onBack = leave)
                    BrowseScreen(
                        onOpen = { nav.navigate(EntryRoute(it)) },
                        onAdd = { nav.navigate(EditRoute(term = it)) },
                        lookUp = back.toRoute<LookUpRoute>().text,
                        onBack = leave,
                    )
                }
                composable<PhrasebookRoute> {
                    PhrasebookScreen(
                        onOpen = { nav.navigate(SituationRoute(it)) },
                        onPractise = { nav.navigate(PractiseRoute) },
                        onMistakes = { nav.navigate(MistakesRoute) },
                        onOpenLesson = { nav.navigate(LessonRoute(it)) },
                        onOpenReading = { nav.navigate(ReadingRoute(it)) },
                    )
                }
                composable<ReadingRoute> { back ->
                    SwipeBack(nav, back) {
                        ReadingScreen(
                            back.toRoute<ReadingRoute>().id,
                            onBack = { nav.pop(back) },
                            onOpenEntry = { nav.navigate(EntryRoute(it)) },
                            onMakeOwn = { nav.navigate(EditRoute(term = it)) },
                            onOpenLink = openLink,
                        )
                    }
                }
                composable<LessonRoute> { back ->
                    LessonScreen(
                        back.toRoute<LessonRoute>().id,
                        onBack = { nav.pop(back) },
                        // The next lesson replaces this one, so back still returns to the list.
                        onOpenLesson = { next -> nav.navigate(LessonRoute(next)) { popUpTo<LessonRoute> { inclusive = true } } },
                        onOpenLink = openLink,
                        onOpenEntry = { nav.navigate(EntryRoute(it)) },
                        onMakeOwn = { nav.navigate(EditRoute(term = it)) },
                    )
                }
                composable<PickWordsRoute> { back -> PickWordsScreen(onBack = { nav.pop(back) }) }
                composable<SituationRoute> { back ->
                    SwipeBack(nav, back) {
                        SituationScreen(
                            back.toRoute<SituationRoute>().id,
                            onBack = { nav.pop(back) },
                            onOpenEntry = { nav.navigate(EntryRoute(it)) },
                            onOpenLesson = { nav.navigate(LessonRoute(it)) },
                            onMakeOwn = { nav.navigate(EditRoute(term = it)) },
                        )
                    }
                }
                composable<PractiseRoute> { back -> PractiseScreen(onBack = { nav.pop(back) }) }
                composable<ProgressRoute> { StatsScreen(onOpenEntry = { nav.navigate(EntryRoute(it)) }) }
                composable<SettingsRoute> { SettingsScreen(
                        onAbout = { nav.navigate(AboutRoute) },
                        onTriage = { nav.navigate(TriageRoute) },
                        onTopics = { nav.navigate(TopicsRoute) },
                        onTutorial = {
                            nav.navigate(TodayRoute) {
                                popUpTo<TodayRoute> { saveState = true }
                                launchSingleTop = true
                                restoreState = false
                            }
                        },
                        onResetDone = {
                            tabs.forEach { nav.clearBackStack(it.route) }
                            nav.navigate(OnboardingRoute) {
                                popUpTo(nav.graph.id) { inclusive = true }
                                launchSingleTop = true
                            }
                        },
                    ) }
                composable<AboutRoute> { back -> SwipeBack(nav, back) { AboutScreen(onBack = { nav.pop(back) }) } }
                composable<StudyRoute> { back ->
                    StudyScreen(
                        topic = back.toRoute<StudyRoute>().topic,
                        onClose = { nav.pop(back) },
                        onOpenEntry = { nav.navigate(EntryRoute(it)) },
                    )
                }
                composable<EntryRoute> { back ->
                    val route = back.toRoute<EntryRoute>()
                    SwipeBack(nav, back) {
                        EntryScreen(route.id, onBack = { nav.pop(back) }, onEdit = { nav.navigate(EditRoute(it)) }, onOpenLink = openLink)
                    }
                }
                composable<EditRoute> { back ->
                    val route = back.toRoute<EditRoute>()
                    EditEntryScreen(route.id, route.term) { saved ->
                        if (nav.pop(back) && saved != null && route.id == null) nav.navigate(EntryRoute(saved))
                    }
                }
            }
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
                is Launch.LookUp -> nav.navigate(LookUpRoute(request.text))
                Launch.Search -> nav.navigate(LookUpRoute(""))
                Launch.Study -> nav.navigate(StudyRoute())
                Launch.Gender -> nav.navigate(GenderRoute)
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
private fun SwipeBack(nav: NavController, entry: NavBackStackEntry, content: @Composable () -> Unit) {
    val dispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    Box(
        Modifier.fillMaxSize().sideSwipe(accepts = { it == Swipe.Previous }) {
            if (nav.currentBackStackEntry?.id != entry.id) return@sideSwipe
            if (dispatcher != null) dispatcher.onBackPressed() else nav.popBackStack()
        },
    ) { content() }
}

/** Pops only while [entry] is still on top, so a double tap on Back or Close can't pop two screens. */
private fun NavController.pop(entry: NavBackStackEntry): Boolean =
    currentBackStackEntry?.id == entry.id && popBackStack()
