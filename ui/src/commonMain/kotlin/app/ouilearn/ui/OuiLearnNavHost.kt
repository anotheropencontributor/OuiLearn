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

import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import app.ouilearn.data.RailSide
import app.ouilearn.ui.components.AppShortcuts
import app.ouilearn.ui.components.ShortcutAction
import app.ouilearn.ui.components.ShortcutSheet
import app.ouilearn.ui.components.KeyHandlers
import app.ouilearn.ui.components.LocalKeyHandlers
import app.ouilearn.ui.components.LocalPageKeys
import app.ouilearn.ui.components.PageKeys
import app.ouilearn.ui.components.LocalShowShortcuts
import app.ouilearn.ui.components.LocalTabBarClearance
import app.ouilearn.ui.components.TabBarScroll
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.ui.components.PageColumn
import app.ouilearn.ui.components.ShortcutHint
import app.ouilearn.ui.components.LocalTabScrollRoom
import app.ouilearn.ui.components.TabScrollRoom
import app.ouilearn.ui.components.TextSizePopup
import app.ouilearn.ui.components.commandKey
import app.ouilearn.ui.components.Swipe
import app.ouilearn.ui.components.WIDE_SCREEN_DP
import app.ouilearn.ui.components.grouped
import app.ouilearn.ui.components.rememberHaptics
import app.ouilearn.ui.components.sideStepIn
import app.ouilearn.ui.components.sideStepOut
import app.ouilearn.ui.components.sideSwipe
import app.ouilearn.ui.components.textSizePinch
import app.ouilearn.ui.platform.hasHardwareKeyboard
import app.ouilearn.ui.platform.rememberCloseApp
import app.ouilearn.ui.platform.rememberSystemBack
import app.ouilearn.ui.platform.screenReaderOn
import app.ouilearn.ui.platform.windowWidthDp
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.about_title
import app.ouilearn.ui.res.conj_title
import app.ouilearn.ui.res.edit_new_title
import app.ouilearn.ui.res.edit_title
import app.ouilearn.ui.res.gender_title
import app.ouilearn.ui.res.info_lessons_title
import app.ouilearn.ui.res.info_reading_title
import app.ouilearn.ui.res.info_situations_title
import app.ouilearn.ui.res.lookup_title
import app.ouilearn.ui.res.mistakes_title
import app.ouilearn.ui.res.nav_browse
import app.ouilearn.ui.res.phrase_constructions_title
import app.ouilearn.ui.res.phrase_expressions_title
import app.ouilearn.ui.res.phrase_linking_title
import app.ouilearn.ui.res.pick_title
import app.ouilearn.ui.res.routine_screen_title
import app.ouilearn.ui.res.shortcut_study
import app.ouilearn.ui.res.topics_title
import app.ouilearn.ui.res.triage_title
import app.ouilearn.ui.res.window_title
import app.ouilearn.ui.res.nav_phrasebook
import app.ouilearn.ui.res.nav_progress
import app.ouilearn.ui.res.nav_settings
import app.ouilearn.ui.res.nav_today
import app.ouilearn.ui.res.sidebar_search
import app.ouilearn.ui.res.streak_days
import app.ouilearn.ui.res.today_goal_progress
import app.ouilearn.ui.theme.TabsTextSize
import app.ouilearn.ui.theme.tabsTextScale
import app.ouilearn.ui.theme.LocalAnimationSpeed
import app.ouilearn.ui.theme.LocalAnimations
import app.ouilearn.ui.theme.Spacing
import app.ouilearn.ui.theme.screenSpring
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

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

private class Tab(
    val route: Any,
    val label: StringResource,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
    val matches: (NavDestination) -> Boolean,
)

private val tabs = listOf(
    Tab(TodayRoute, Res.string.nav_today, Icons.Outlined.WbSunny, Icons.Filled.WbSunny) { it.hasRoute<TodayRoute>() },
    Tab(PhrasebookRoute, Res.string.nav_phrasebook, Icons.AutoMirrored.Outlined.MenuBook, Icons.AutoMirrored.Filled.MenuBook) { it.hasRoute<PhrasebookRoute>() },
    Tab(BrowseRoute, Res.string.nav_browse, Icons.Outlined.Search, Icons.Filled.Search) { it.hasRoute<BrowseRoute>() },
    Tab(ProgressRoute, Res.string.nav_progress, Icons.Outlined.Insights, Icons.Filled.Insights) { it.hasRoute<ProgressRoute>() },
    Tab(SettingsRoute, Res.string.nav_settings, Icons.Outlined.Settings, Icons.Filled.Settings) { it.hasRoute<SettingsRoute>() },
)

/** The icon of the tab at [index] in the tab bar, for the tour to show beside the tab's name. */
internal fun tabIcon(index: Int): ImageVector = tabs[index].icon

/**
 * Set by a desktop window to show the page's name in its title bar ("Browse – OuiLearn"); null on
 * Android, where the system shows no title.
 */
val LocalWindowTitle = staticCompositionLocalOf<((String) -> Unit)?> { null }

/** The window title for [destination]: its page's name and the app's, or the app's alone. */
@Composable
private fun windowTitle(destination: NavDestination?): String {
    val tab = destination?.let { d -> tabs.firstOrNull { it.matches(d) } }
    val page: StringResource? = when {
        destination == null -> null
        tab != null -> tab.label
        destination.hasRoute<AboutRoute>() -> return stringResource(Res.string.about_title)
        destination.hasRoute<StudyRoute>() -> Res.string.shortcut_study
        destination.hasRoute<TopicsRoute>() -> Res.string.topics_title
        destination.hasRoute<MistakesRoute>() || destination.hasRoute<MistakeRoute>() || destination.hasRoute<DrillRoute>() -> Res.string.mistakes_title
        destination.hasRoute<GenderRoute>() || destination.hasRoute<GenderDrillRoute>() -> Res.string.gender_title
        destination.hasRoute<ConjugationRoute>() -> Res.string.conj_title
        destination.hasRoute<LessonRoute>() -> Res.string.info_lessons_title
        destination.hasRoute<ReadingRoute>() -> Res.string.info_reading_title
        destination.hasRoute<SituationRoute>() || destination.hasRoute<PractiseRoute>() -> Res.string.info_situations_title
        destination.hasRoute<RoutineRoute>() -> Res.string.routine_screen_title
        destination.hasRoute<TriageRoute>() -> Res.string.triage_title
        destination.hasRoute<PickWordsRoute>() -> Res.string.pick_title
        destination.hasRoute<LookUpRoute>() -> Res.string.lookup_title
        else -> null
    }
    return if (page == null) "OuiLearn" else stringResource(Res.string.window_title, stringResource(page))
}

/** The page name for a phrase screen or a card being edited, which their routes' arguments decide. */
@Composable
private fun argumentTitle(entry: NavBackStackEntry?): String? {
    val destination = entry?.destination ?: return null
    val page = when {
        destination.hasRoute<PhraseRoute>() -> when (entry.toRoute<PhraseRoute>().kind) {
            app.ouilearn.core.phrases.PhraseKind.Constructions.name -> Res.string.phrase_constructions_title
            app.ouilearn.core.phrases.PhraseKind.LinkingWords.name -> Res.string.phrase_linking_title
            else -> Res.string.phrase_expressions_title
        }
        destination.hasRoute<EditRoute>() -> if (entry.toRoute<EditRoute>().id == null) Res.string.edit_new_title else Res.string.edit_title
        else -> return null
    }
    return stringResource(Res.string.window_title, stringResource(page))
}

/** One line that shrinks to fit, so "Aujourd’hui" or "Réglages" never breaks mid-word. */
@Composable
private fun TabLabel(tab: Tab) {
    Text(
        stringResource(tab.label),
        maxLines = 1,
        autoSize = TextAutoSize.StepBased(
            minFontSize = 8.sp,
            maxFontSize = MaterialTheme.typography.labelMedium.fontSize,
        ),
    )
}

/**
 * A screen that keeps to a readable width on a wide layout ([PageColumn]), clear of the folded
 * sidebar when one shows beside it ([LocalSidebarPadding]). A screen that lays itself out for the
 * width sets [fullWidth].
 */
private inline fun <reified T : Any> NavGraphBuilder.screen(
    fullWidth: Boolean = false,
    noinline content: @Composable AnimatedContentScope.(NavBackStackEntry) -> Unit,
) {
    composable<T> { back ->
        val beside = LocalSidebarPadding.current
        Box(Modifier.fillMaxSize().padding(beside).consumeWindowInsets(beside)) {
            if (fullWidth) content(back) else PageColumn { content(back) }
        }
    }
}

/** Room for the folded sidebar on a screen that isn't one of the five pages. */
private val LocalSidebarPadding = staticCompositionLocalOf { PaddingValues() }

/**
 * Where a tab's page sits: clear of the rail or sidebar by [padding] on a wide layout. On a phone the
 * page runs to the bottom edge under the floating tabs, which reach [clearance] up from it, and
 * [scroll] hears its scrolling to slide them away; [drop] says how far they have slid.
 */
private class TabFrame(val padding: PaddingValues, val clearance: Dp, val scroll: NestedScrollConnection?, val drop: () -> Float, val room: TabScrollRoom?)

/** A tab's screen in its [frame]; [readable] keeps it to a readable width on a wide layout. */
@Composable
private fun TabBox(frame: TabFrame, reselect: Int, readable: Boolean = true, content: @Composable () -> Unit) {
    CompositionLocalProvider(
        app.ouilearn.ui.components.LocalTabReselect provides reselect,
        LocalTabBarClearance provides frame.clearance,
        app.ouilearn.ui.components.LocalTabBarDrop provides frame.drop,
        LocalTabScrollRoom provides frame.room,
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .padding(frame.padding)
                .consumeWindowInsets(frame.padding)
                // The page adds the clearance itself, inside what it scrolls, so it shows under the tabs.
                .then(if (frame.clearance > 0.dp) Modifier.consumeWindowInsets(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom)) else Modifier)
                .then(if (frame.scroll != null) Modifier.nestedScroll(frame.scroll) else Modifier),
        ) {
            if (readable) PageColumn(content = content) else content()
        }
    }
}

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
    val speed = LocalAnimationSpeed.current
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
    // How often each tab was tapped while already open, which takes it back to its top.
    var reselectTicks by remember { mutableStateOf(List(5) { 0 }) }
    var barSize by remember { mutableStateOf(IntSize.Zero) }
    // Where each tab sits in the sidebar, so the tour can point at it.
    val sidebarTabs = remember { mutableStateMapOf<Int, Rect>() }
    val density = LocalDensity.current
    val tabNow = tabIndex(destination)
    val showBar = tabNow >= 0
    val layoutSettings = container.settingsState.collectAsStateWithLifecycle().value
    val wideOn = layoutSettings?.wideLayout ?: true
    // Left or right as the learner sees it, so a right-to-left language doesn't swap it back.
    val railRight = layoutSettings?.railSide == RailSide.Right
    // A tablet, or a phone on its side: the tabs go down the side, where a bar would take height.
    val wide = wideOn && windowWidthDp() >= WIDE_SCREEN_DP
    // From about a laptop's width, the rail becomes a sidebar with names, search and today's progress.
    val sidebar = wide && windowWidthDp() >= SIDEBAR_SCREEN_DP
    val haptics = rememberHaptics(hapticsOn)
    val keyHandlers = remember { KeyHandlers() }
    // Page Up, Page Down, Home and End, for whatever a screen leaves them to.
    val pageKeys = remember { PageKeys() }
    val pageScope = androidx.compose.runtime.rememberCoroutineScope()
    SideEffect { pageKeys.dispatch = { keyHandlers.handle(it) || pageKeys.handle(it, pageScope, animate) } }
    val rootFocus = remember { FocusRequester() }
    var rootHasFocus by remember { mutableStateOf(false) }
    // How often search was asked for from the sidebar or with Ctrl K; Browse puts the cursor in its field.
    var searchPending by remember { mutableStateOf(false) }
    fun goToTab(tab: Tab) {
        if (nav.currentDestination?.let(tab.matches) == true) {
            if (tab.route == SettingsRoute) settingsResetTick++
            val i = tabs.indexOf(tab)
            reselectTicks = reselectTicks.mapIndexed { j, n -> if (j == i) n + 1 else n }
            return
        }
        haptics.tick()
        if (tab.route == SettingsRoute) settingsResetTick++
        nav.navigate(tab.route) {
            popUpTo<TodayRoute> { saveState = true }
            launchSingleTop = true
            restoreState = tab.route != TodayRoute
        }
    }

    // On a laptop-wide window the sidebar stays on every screen once setup is done: full on the five
    // pages, folded to its icons on the rest. Its widths are fixed, so pages never shift while it moves.
    val inSetup = destination == null || destination.hasRoute<OnboardingRoute>() || layoutSettings?.onboarded != true
    val sidebarShown = sidebar && (showBar || !inSetup)
    val sidebarFolded = sidebarShown && !showBar
    // The open sidebar is as much wider as its names are bigger, so they fit beside their shortcuts.
    val tabsFollow = layoutSettings?.tabsFollowTextSize != false
    val sidebarWidth = SIDEBAR_WIDTH * tabsTextScale(tabsFollow).coerceIn(1f, SIDEBAR_WIDEST)
    val sidebarPadding = when {
        !sidebarFolded -> PaddingValues()
        railRight -> PaddingValues.Absolute(right = SIDEBAR_FOLDED)
        else -> PaddingValues.Absolute(left = SIDEBAR_FOLDED)
    }
    val tabBarPadding = with(density) {
        when {
            sidebar && railRight -> PaddingValues.Absolute(right = sidebarWidth)
            sidebar -> PaddingValues.Absolute(left = sidebarWidth)
            !wide -> PaddingValues()
            railRight -> PaddingValues.Absolute(right = barSize.width.toDp())
            else -> PaddingValues.Absolute(left = barSize.width.toDp())
        }
    }
    // On a phone the tabs float over the page and can slide away while it scrolls down. Never with
    // TalkBack or a keyboard, which need them in reach, and never when the setting is off.
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val hideTabsOnScroll = !wide && (layoutSettings?.hideTabsOnScroll ?: true) && !screenReaderOn() && !hasHardwareKeyboard()
    val tabClearance = PILL_HEIGHT + PILL_GAP + PILL_BREATHING + navBottom
    val tabRoom = remember { TabScrollRoom() }
    val tabScroll = remember(density, tabClearance) {
        with(density) {
            TabBarScroll(
                hideAfter = 48.dp.toPx(),
                showAfter = 16.dp.toPx(),
                // A page with less than this left keeps its tabs: they would only be back a moment later.
                hideRoom = TABS_HIDE_ROOM.toPx(),
                endRoom = tabClearance.toPx(),
                room = tabRoom,
            )
        }
    }
    LaunchedEffect(tabNow, hideTabsOnScroll) { tabScroll.show() }
    val tabsAway = animateFloatAsState(
        if (hideTabsOnScroll && tabScroll.hidden) 1f else 0f,
        if (animate) screenSpring(speed) else snap(),
        label = "tabs away",
    )
    val pillReach = with(density) { (PILL_HEIGHT + PILL_GAP + PILL_BREATHING).toPx() }
    val tabFrame = TabFrame(
        padding = tabBarPadding,
        clearance = if (wide) 0.dp else tabClearance,
        scroll = if (hideTabsOnScroll) tabScroll else null,
        room = if (hideTabsOnScroll) tabRoom else null,
        drop = { tabsAway.value * pillReach },
    )
    // On a tab, a sideways swipe moves to the next tab or the one before, like the bar below.
    val swipeTabs = if (tabNow < 0) Modifier else Modifier.sideSwipe(
        accepts = { (if (it == Swipe.Next) tabNow + 1 else tabNow - 1) in tabs.indices },
        onSwipe = { way -> tabs.getOrNull(if (way == Swipe.Next) tabNow + 1 else tabNow - 1)?.let { goToTab(it) } },
    )

    val pinch = textSizePinch()

    var shortcutsOpen by remember { mutableStateOf(false) }

    fun openSearch() {
        // Already on Browse, the list stays where it is rather than jumping back to the top.
        tabs.firstOrNull { it.route == BrowseRoute }
            ?.takeUnless { nav.currentDestination?.let(it.matches) == true }
            ?.let { goToTab(it) }
        searchPending = true
    }
    // Ctrl K (or Ctrl F, as in most desktop apps) searches, Ctrl 1 to Ctrl 5 open the five pages,
    // Ctrl comma opens Settings, as on a Mac, and Ctrl / lists every shortcut. The pages need setup
    // done; the list opens from anywhere.
    val commandKeys = Modifier.onPreviewKeyEvent { event ->
        val action = AppShortcuts.match(event, NAV_SHORTCUTS) ?: return@onPreviewKeyEvent false
        if (inSetup && action != ShortcutAction.Shortcuts) return@onPreviewKeyEvent false
        when (action) {
            ShortcutAction.Search -> openSearch()
            ShortcutAction.Shortcuts -> shortcutsOpen = true
            else -> goToTab(tabs[NAV_SHORTCUTS.indexOf(action) - 1])
        }
        true
    }
    val setWindowTitle = LocalWindowTitle.current
    if (setWindowTitle != null) {
        val title = argumentTitle(entry) ?: windowTitle(destination)
        SideEffect { setWindowTitle(title) }
    }
    // The root takes the keyboard focus whenever nothing else has it, so keys reach the screen shown.
    LaunchedEffect(rootHasFocus) {
        if (!rootHasFocus) { val _ = runCatching { rootFocus.requestFocus() } }
    }

    fun navigatorFor(back: NavBackStackEntry, leave: (() -> Boolean)? = null) = object : Navigator {
        override fun open(route: Any) = nav.push(back, route)

        override fun close(): Boolean = leave?.invoke() ?: nav.pop(back)

        override fun replace(route: Any) {
            if (nav.currentBackStackEntry?.id == back.id) nav.navigate(route) { popUpTo(back.destination.id) { inclusive = true } }
        }

        override fun showTab(index: Int) = goToTab(tabs[index])

        override fun finishSetup() = nav.navigate(TodayRoute) { popUpTo<OnboardingRoute> { inclusive = true } }

        override fun restart() {
            tabs.forEach { nav.clearBackStack(it.route) }
            nav.navigate(OnboardingRoute) {
                popUpTo(nav.graph.id) { inclusive = true }
                launchSingleTop = true
            }
        }
    }
    // Read when each page composes, so a page sees the latest state.
    val tabState = {
        TabState(
            learnTab = learnTab,
            onLearnTab = { learnTab = it },
            settingsResetTick = settingsResetTick,
            searchRequested = searchPending,
            onSearchShown = { searchPending = false },
        )
    }
    val page: @Composable (Any, NavBackStackEntry) -> Unit = { route, back ->
        // A look-up that opened the app (another app's text menu, a share, the launcher shortcut) goes
        // back there on leaving, not to Today. One opened on top of other screens goes back to them.
        val closeApp = if (route is LookUpRoute) rememberCloseApp() else null
        val navigator = remember(back) {
            navigatorFor(back, leave = closeApp?.let { close -> { if (nav.previousBackStackEntry == null) { close(); true } else nav.pop(back) } })
        }
        RouteScreen(route, navigator, tabState(), swipe = { enabled, content -> SwipeBack(nav, back, enabled, content) })
    }

    // Keep NavHost full-height and pad only the 5 tab screens above the NavigationBar so sub-screens
    // slide smoothly over the bar with no 80dp layout jump on push, pop, or predictive back.
    CompositionLocalProvider(
        LocalWideLayout provides wide,
        LocalSidebarPadding provides sidebarPadding,
        app.ouilearn.ui.components.LocalSidebar provides sidebar,
        LocalKeyHandlers provides keyHandlers,
        LocalPageKeys provides pageKeys,
        LocalShowShortcuts provides (hasHardwareKeyboard() && layoutSettings?.keyHints != false),
    ) {
        // On a phone turned on its side, the front camera sits at the left or right edge, often halfway
        // down, which is where the tabs and the start of each line would go. Keep everything beside it.
        Box(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                .then(pinch.modifier)
                .then(swipeTabs)
                .then(commandKeys)
                .then(pageKeys.modifier)
                .onKeyEvent { pageKeys.dispatch(it) }
                .onFocusChanged { rootHasFocus = it.hasFocus }
                .focusRequester(rootFocus)
                .focusTarget(),
        ) {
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
                        step != 0 -> sideStepIn(step > 0, speed)
                        else -> slideInHorizontally(screenSpring(speed, IntOffset.VisibilityThreshold)) { it }
                    }
                },
                exitTransition = {
                    val step = tabStep()
                    when {
                        !animate -> ExitTransition.None
                        step != 0 -> sideStepOut(step > 0, speed)
                        else -> slideOutHorizontally(screenSpring(speed, IntOffset.VisibilityThreshold)) { -it / 4 }
                    }
                },
                popEnterTransition = {
                    val step = tabStep()
                    when {
                        !animate -> EnterTransition.None
                        step != 0 -> sideStepIn(step > 0, speed)
                        else -> slideInHorizontally(screenSpring(speed, IntOffset.VisibilityThreshold)) { -it / 4 }
                    }
                },
                popExitTransition = {
                    val step = tabStep()
                    when {
                        !animate -> ExitTransition.None
                        step != 0 -> sideStepOut(step > 0, speed)
                        else -> slideOutHorizontally(screenSpring(speed, IntOffset.VisibilityThreshold)) { it }
                    }
                },
            ) {
                screen<OnboardingRoute>(fullWidth = true) { back -> page(OnboardingRoute, back) }
                composable<TodayRoute> { back -> TabBox(tabFrame, reselectTicks[0], readable = false) { page(TodayRoute, back) } }
                screen<GenderRoute> { back -> page(GenderRoute, back) }
                screen<ConjugationRoute>(fullWidth = true) { back -> page(back.toRoute<ConjugationRoute>(), back) }
                screen<PhraseRoute>(fullWidth = true) { back -> page(back.toRoute<PhraseRoute>(), back) }
                screen<GenderDrillRoute>(fullWidth = true) { back -> page(back.toRoute<GenderDrillRoute>(), back) }
                screen<MistakesRoute> { back -> page(MistakesRoute, back) }
                screen<MistakeRoute>(fullWidth = true) { back -> page(back.toRoute<MistakeRoute>(), back) }
                screen<DrillRoute>(fullWidth = true) { back -> page(back.toRoute<DrillRoute>(), back) }
                screen<TopicsRoute> { back -> page(TopicsRoute, back) }
                screen<TriageRoute>(fullWidth = true) { back -> page(TriageRoute, back) }
                composable<BrowseRoute> { back ->
                    // Browse keeps the whole width: with room, the word opens beside the list.
                    TabBox(tabFrame, reselectTicks[2], readable = !wide) { page(BrowseRoute, back) }
                }
                screen<LookUpRoute>(fullWidth = wide) { back -> page(back.toRoute<LookUpRoute>(), back) }
                composable<PhrasebookRoute> { back -> TabBox(tabFrame, reselectTicks[1]) { page(PhrasebookRoute, back) } }
                screen<ReadingRoute>(fullWidth = true) { back -> page(back.toRoute<ReadingRoute>(), back) }
                screen<LessonRoute>(fullWidth = true) { back -> page(back.toRoute<LessonRoute>(), back) }
                screen<PickWordsRoute> { back -> page(back.toRoute<PickWordsRoute>(), back) }
                screen<SituationRoute>(fullWidth = true) { back -> page(back.toRoute<SituationRoute>(), back) }
                screen<PractiseRoute>(fullWidth = true) { back -> page(PractiseRoute, back) }
                composable<ProgressRoute> { back -> TabBox(tabFrame, reselectTicks[3], readable = false) { page(ProgressRoute, back) } }
                composable<SettingsRoute> { back -> TabBox(tabFrame, reselectTicks[4], readable = false) { page(SettingsRoute, back) } }
                screen<AboutRoute> { back -> page(AboutRoute, back) }
                screen<RoutineRoute> { back -> page(RoutineRoute, back) }
                screen<StudyRoute>(fullWidth = true) { back -> page(back.toRoute<StudyRoute>(), back) }
                screen<EntryRoute>(fullWidth = true) { back -> page(back.toRoute<EntryRoute>(), back) }
                screen<GrammarWordRoute> { back -> page(back.toRoute<GrammarWordRoute>(), back) }
                screen<EditRoute> { back -> page(back.toRoute<EditRoute>(), back) }
            }

            // The tabs keep the device's text size once the learner has asked for that: see TabsTextSize.
            if (sidebarShown) {
                TabsTextSize(tabsFollow) {
                    Sidebar(
                        destination = destination,
                        right = railRight,
                        folded = sidebarFolded,
                        openWidth = sidebarWidth,
                        onTab = ::goToTab,
                        onSearch = ::openSearch,
                        onTabPlaced = { i, bounds -> sidebarTabs[i] = bounds },
                        modifier = Modifier
                            .align(if (railRight) AbsoluteAlignment.CenterRight else AbsoluteAlignment.CenterLeft)
                            .onSizeChanged { barSize = it },
                    )
                }
            }
            if (wide && !sidebarShown) {
                var railTab by remember { mutableIntStateOf(tabNow) }
                SideEffect { if (tabNow >= 0) railTab = tabNow }
                // The rail slides away under a screen opened from a tab and back when returning, rather
                // than vanishing the moment the new screen starts to come in.
                AnimatedVisibility(
                    visible = showBar,
                    enter = if (animate) slideInHorizontally(screenSpring(speed, IntOffset.VisibilityThreshold)) { if (railRight) it else -it } else EnterTransition.None,
                    exit = if (animate) slideOutHorizontally(screenSpring(speed, IntOffset.VisibilityThreshold)) { if (railRight) it else -it } else ExitTransition.None,
                    modifier = Modifier
                        .align(if (railRight) AbsoluteAlignment.CenterRight else AbsoluteAlignment.CenterLeft)
                        .fillMaxHeight(),
                ) {
                    TabsTextSize(tabsFollow) {
                        NavigationRail(
                            windowInsets = WindowInsets.systemBars.only(
                                WindowInsetsSides.Vertical + if (railRight) WindowInsetsSides.Right else WindowInsetsSides.Left,
                            ),
                            modifier = Modifier.fillMaxHeight().onSizeChanged { barSize = it },
                        ) {
                            Spacer(Modifier.weight(1f))
                            tabs.forEachIndexed { i, tab ->
                                // While it slides away, the tab it came from stays marked.
                                val selected = i == railTab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { goToTab(tab) },
                                    icon = { Icon(if (selected) tab.selectedIcon else tab.icon, contentDescription = null) },
                                    label = { TabLabel(tab) },
                                )
                            }
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            } else if (showBar && !wide) {
                val drop = tabsAway
                val dropBy = with(density) { (PILL_HEIGHT + PILL_GAP + navBottom + 8.dp).toPx() }
                TabPill(
                    tabs = tabs.map { PillTab(stringResource(it.label), it.icon, it.selectedIcon) },
                    selected = tabNow,
                    onSelect = { goToTab(tabs[it]) },
                    maxWidth = windowWidthDp().dp - Spacing.xxl,
                    highContrast = layoutSettings?.highContrast == true,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
                        .padding(bottom = PILL_GAP)
                        .graphicsLayer { translationY = drop.value * dropBy }
                        // Out of sight, it is out of reach for switch access too until a scroll up brings it back.
                        .then(if (drop.value == 1f) Modifier.clearAndSetSemantics {} else Modifier),
                )
            }

            val liveSettings by container.settingsState.collectAsStateWithLifecycle()
            val scope = androidx.compose.runtime.rememberCoroutineScope()
            // Confetti over whatever screen is open, the moment the day's routine is done.
            if (onboarded) app.ouilearn.ui.routine.RoutineCelebration()
            if (shortcutsOpen) ShortcutSheet(onDismiss = { shortcutsOpen = false })
            liveSettings?.let { TextSizePopup(pinch.changes, it.uiTextScale, pinch.step) }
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
                    tabAt = { if (sidebarShown && !sidebarFolded) sidebarTabs[it] else null },
                    sidebarRight = railRight,
                )
            }
            // Once setup and the tour are done, a copy whose progress goes when it is uninstalled offers
            // daily backups, once: nothing can warn at the moment it is uninstalled.
            container.backupOffer?.let { offer ->
                val answered by offer.answered.collectAsStateWithLifecycle()
                if (onboarded && showBar && liveSettings?.tutorialSeen == true && !answered) {
                    app.ouilearn.ui.settings.BackupOfferDialog(offer)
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
                is Launch.LookUp -> nav.navigate(LookUpRoute(request.text)) {
                    if (nav.currentDestination?.hasRoute<LookUpRoute>() == true) popUpTo<LookUpRoute> { inclusive = true }
                }
                Launch.Search -> nav.navigate(LookUpRoute("")) {
                    if (nav.currentDestination?.hasRoute<LookUpRoute>() == true) popUpTo<LookUpRoute> { inclusive = true }
                }
                Launch.Study -> nav.navigate(StudyRoute()) { launchSingleTop = true }
                Launch.Gender -> nav.navigate(GenderRoute) { launchSingleTop = true }
                Launch.Find -> openSearch()
                is Launch.Page -> tabs.getOrNull(request.index)?.let { goToTab(it) }
                Launch.About -> nav.navigate(AboutRoute) { launchSingleTop = true }
                Launch.Shortcuts -> shortcutsOpen = true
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
    val systemBack = rememberSystemBack()
    Box(
        Modifier.fillMaxSize().sideSwipe(accepts = { enabled && it == Swipe.Previous }) {
            if (nav.currentBackStackEntry?.id != entry.id) return@sideSwipe
            if (systemBack != null) systemBack() else nav.popBackStack()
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

/** The shortcuts the app's root handles: search, then the five pages in tab order, then the list of shortcuts. */
private val NAV_SHORTCUTS = listOf(
    ShortcutAction.Search,
    ShortcutAction.Today,
    ShortcutAction.Learn,
    ShortcutAction.Browse,
    ShortcutAction.Progress,
    ShortcutAction.Settings,
    ShortcutAction.Shortcuts,
)

/** From this window width (in dp) the tabs become a sidebar; Material's large window size starts here. */
private const val SIDEBAR_SCREEN_DP = 1200
private val SIDEBAR_WIDTH = 256.dp

/** How much of a phone's tab page must be left below for the floating tabs to slide away. */
private val TABS_HIDE_ROOM = 240.dp

/** How much wider than that the sidebar gets for bigger names: as far as the App text size goes. */
private const val SIDEBAR_WIDEST = 1.4f

/** Whether the sidebar was folded at the last composition; not state, as nothing is drawn from it. */
private class FoldedBefore(var folded: Boolean)

/** The sidebar folded to its icons, beside a screen that isn't one of the five pages. */
private val SIDEBAR_FOLDED = 80.dp

/**
 * The tabs on a wide window: a search field at the top, the five pages with their names and keys,
 * and the day's progress at the foot, where it stays in sight from every page. [folded] keeps only
 * the icons, beside a reading or a lesson, and it opens to [openWidth] and closes with a short slide.
 */
@Composable
private fun Sidebar(
    destination: NavDestination?,
    right: Boolean,
    folded: Boolean,
    openWidth: Dp,
    onTab: (Tab) -> Unit,
    onSearch: () -> Unit,
    onTabPlaced: (Int, Rect) -> Unit,
    modifier: Modifier = Modifier,
) {
    val container = app.ouilearn.ui.components.appContainer()
    val today by remember { container.stats.today() }.collectAsStateWithLifecycle(null)
    val settings by container.settingsState.collectAsStateWithLifecycle()
    // It slides as it folds and opens. A new text size moves the pages beside it at once, so a new
    // open width is taken at once too, and the sidebar never covers them or leaves a gap.
    val last = remember { FoldedBefore(folded) }
    val slides = LocalAnimations.current && last.folded != folded
    SideEffect { last.folded = folded }
    val width by animateDpAsState(
        if (folded) SIDEBAR_FOLDED else openWidth,
        animationSpec = if (slides) screenSpring(LocalAnimationSpeed.current, Dp.VisibilityThreshold) else snap(),
        label = "sidebar",
    )
    // Names show once there is room for them, so they never squeeze while the sidebar opens.
    val open = !folded && width > openWidth - 48.dp
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier.width(width).fillMaxHeight(),
    ) {
        Column(
            Modifier
                .windowInsetsPadding(
                    WindowInsets.systemBars.only(
                        WindowInsetsSides.Vertical + if (right) WindowInsetsSides.Right else WindowInsetsSides.Left,
                    ),
                )
                .padding(12.dp),
        ) {
            Surface(
                onClick = onSearch,
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                val search = stringResource(Res.string.sidebar_search)
                Row(Modifier.padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Outlined.Search,
                        contentDescription = if (open) null else search,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                    if (open) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            search,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Clip,
                            softWrap = false,
                            modifier = Modifier.weight(1f).padding(end = 4.dp),
                        )
                        ShortcutHint(commandKey("K"))
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            tabs.forEachIndexed { i, tab ->
                val label = stringResource(tab.label)
                val selected = destination?.let(tab.matches) == true
                if (open) {
                    NavigationDrawerItem(
                        label = { Text(label, maxLines = 1, overflow = TextOverflow.Clip, softWrap = false) },
                        icon = { Icon(if (selected) tab.selectedIcon else tab.icon, contentDescription = null) },
                        badge = { ShortcutHint(commandKey("${i + 1}")) },
                        selected = selected,
                        onClick = { onTab(tab) },
                        modifier = Modifier.onGloballyPositioned { onTabPlaced(i, it.boundsInWindow()) },
                    )
                } else {
                    // The icon sits where it does in the open sidebar, so folding moves nothing but the names.
                    Surface(
                        onClick = { onTab(tab) },
                        shape = MaterialTheme.shapes.extraLarge,
                        color = if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                        modifier = Modifier.size(56.dp).semantics { this.selected = selected },
                    ) {
                        Box(contentAlignment = Alignment.Center) { Icon(if (selected) tab.selectedIcon else tab.icon, contentDescription = label) }
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            val t = today
            val s = settings
            if (open && t != null && s != null) {
                val goal = s.dailyGoal.coerceAtLeast(1)
                Column(
                    Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        pluralStringResource(Res.plurals.today_goal_progress, goal, grouped(t.reviewedToday), grouped(goal)),
                        style = MaterialTheme.typography.labelMedium,
                    )
                    LinearProgressIndicator(
                        progress = { (t.reviewedToday.toFloat() / goal).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(4.dp).clearAndSetSemantics {},
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        strokeCap = StrokeCap.Round,
                        gapSize = 0.dp,
                        drawStopIndicator = {},
                    )
                    if (t.streak.current > 0) {
                        Text(
                            pluralStringResource(Res.plurals.streak_days, t.streak.current, grouped(t.streak.current)),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
