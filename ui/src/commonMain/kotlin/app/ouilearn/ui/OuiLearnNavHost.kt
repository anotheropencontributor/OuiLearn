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
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import androidx.navigation.FloatingWindow
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.dialog
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import app.ouilearn.data.RailSide
import app.ouilearn.ui.components.AppShortcuts
import app.ouilearn.ui.components.ArrowKeysPage
import app.ouilearn.ui.components.FocusComesBack
import app.ouilearn.ui.components.FocusSpot
import app.ouilearn.ui.components.LargePageWidth
import app.ouilearn.ui.components.LocalPageWindow
import app.ouilearn.ui.components.PageInWindow
import app.ouilearn.ui.components.ReadableWidth
import app.ouilearn.ui.components.ShortcutAction
import app.ouilearn.ui.components.ShortcutSheet
import app.ouilearn.ui.components.KeyHandlers
import app.ouilearn.ui.components.LocalFold
import app.ouilearn.ui.components.LocalHinge
import app.ouilearn.ui.components.LocalKeyHandlers
import app.ouilearn.ui.components.LocalPageKeys
import app.ouilearn.ui.components.LocalPagePlace
import app.ouilearn.ui.components.LocalPagesPlace
import app.ouilearn.ui.components.PageKeys
import app.ouilearn.ui.components.LocalShowShortcuts
import app.ouilearn.ui.components.LocalTabVisit
import app.ouilearn.ui.components.TabBarScroll
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.ui.components.PageColumn
import app.ouilearn.ui.components.PagePlace
import app.ouilearn.ui.components.PagesPlace
import app.ouilearn.ui.components.PagesReading
import app.ouilearn.ui.components.TabScrollRoom
import app.ouilearn.ui.components.TabsPlace
import app.ouilearn.ui.components.TextSizePopup
import app.ouilearn.ui.components.Swipe
import app.ouilearn.ui.components.WIDE_SCREEN_DP
import app.ouilearn.ui.components.arrowTabs
import app.ouilearn.ui.components.fillPage
import app.ouilearn.ui.components.focusSpot
import app.ouilearn.ui.components.holdsPages
import app.ouilearn.ui.components.isPage
import app.ouilearn.ui.components.keepsFocus
import app.ouilearn.ui.components.rememberArrowKeys
import app.ouilearn.ui.components.rememberHaptics
import app.ouilearn.ui.components.rememberKeptFocus
import app.ouilearn.ui.components.sideStepIn
import app.ouilearn.ui.components.sideStepOut
import app.ouilearn.ui.components.sideSwipe
import app.ouilearn.ui.components.textSizePinch
import app.ouilearn.ui.notes.KeepTextDialog
import app.ouilearn.ui.notes.LocalOpenNotes
import app.ouilearn.ui.notes.NotReadDialog
import app.ouilearn.ui.notes.rememberOpenNotes
import app.ouilearn.ui.phrasebook.keepLearnTab
import app.ouilearn.ui.phrasebook.learnTab
import app.ouilearn.ui.platform.BackHandler
import app.ouilearn.ui.platform.clearWindowDialog
import app.ouilearn.ui.platform.hasHardwareKeyboard
import app.ouilearn.ui.platform.pointsWithMouse
import app.ouilearn.ui.platform.rememberCloseApp
import app.ouilearn.ui.platform.rememberSystemBack
import app.ouilearn.ui.platform.screenReaderOn
import app.ouilearn.ui.platform.windowWidthDp
import app.ouilearn.ui.theme.TabsTextSize
import app.ouilearn.ui.theme.tabsShrink
import app.ouilearn.ui.theme.tabsTextScale
import app.ouilearn.ui.theme.LocalAnimationSpeed
import app.ouilearn.ui.theme.LocalAnimations
import app.ouilearn.ui.theme.Spacing
import app.ouilearn.ui.theme.screenSpring
import app.ouilearn.ui.tutorial.tourPageAbout
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/**
 * A screen that keeps to [width] on a wide layout ([PageColumn]), clear of the folded sidebar when
 * one shows beside it ([LocalSidebarPadding]). A screen that lays itself out for the width sets
 * [fullWidth].
 */
private inline fun <reified T : Any> NavGraphBuilder.screen(
    fullWidth: Boolean = false,
    width: Dp = ReadableWidth,
    noinline content: @Composable AnimatedContentScope.(NavBackStackEntry) -> Unit,
) {
    composable<T> { back ->
        val beside = LocalSidebarPadding.current
        val place = remember { PagePlace() }
        CompositionLocalProvider(LocalPagePlace provides place) {
            Box(Modifier.fillMaxSize().isPage(place).padding(beside).consumeWindowInsets(beside)) {
                PageColumn(if (fullWidth) Dp.Unspecified else width) { content(back) }
            }
        }
    }
}

/**
 * A page with one short task. Where one points [withMouse] it is a window over the page it was
 * opened from, and elsewhere a [screen] of [width].
 */
private inline fun <reified T : Any> NavGraphBuilder.task(
    withMouse: Boolean,
    fullWidth: Boolean = false,
    width: Dp = ReadableWidth,
    noinline content: @Composable (NavBackStackEntry) -> Unit,
) {
    if (withMouse) dialog<T>(dialogProperties = clearWindowDialog()) { content(it) } else screen<T>(fullWidth, width) { content(it) }
}

@Composable
fun OuiLearnNavHost(onboarded: Boolean, hapticsOn: Boolean, launch: Launch? = null, onLaunchHandled: () -> Unit = {}) {
    val container = app.ouilearn.ui.components.appContainer()
    val animate = LocalAnimations.current
    val speed = LocalAnimationSpeed.current
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val destination = entry?.destination
    // Setup is still in sight while Today takes its place.
    val visible = nav.visibleEntries.collectAsStateWithLifecycle()
    val leavingSetup by remember {
        derivedStateOf {
            entry?.destination?.hasRoute<OnboardingRoute>() == false && visible.value.any { it.destination.hasRoute<OnboardingRoute>() }
        }
    }
    // A word looked up from another app opens straight on the search, without Today showing first.
    val start = remember {
        when {
            !onboarded -> OnboardingRoute
            launch is Launch.LookUp -> LookUpRoute(launch.text)
            launch == Launch.Search -> LookUpRoute("")
            else -> TodayRoute
        }
    }
    // When Android closed the app, the pages from before come back in place of the start page.
    var hasPages by rememberSaveable { mutableStateOf(false) }
    var openedAtStart by remember { mutableStateOf(start is LookUpRoute && !hasPages) }
    LaunchedEffect(Unit) { hasPages = true }
    // The section of Learn picked since the app opened. Before that it is the stored one, which a backup restored during setup can still change.
    var pickedLearnTab by remember { mutableStateOf<Int?>(null) }
    var settingsResetTick by rememberSaveable { mutableIntStateOf(0) }
    var settingsFolder by rememberSaveable { mutableStateOf<String?>(null) }
    // Kept here, since Today can't tell being left for another page from the app going to the background, which doesn't end it.
    val tilesMoving = remember { mutableStateOf(false) }
    // How often each tab was tapped while already open, which takes it back to its top.
    var reselectTicks by remember { mutableStateOf(List(5) { 0 }) }
    // How often Browse was opened from another tab. Saved, since the place saved for its page belongs to one visit.
    var browseVisits by rememberSaveable { mutableIntStateOf(0) }
    var barSize by remember { mutableStateOf(IntSize.Zero) }
    // Where each tab sits in the sidebar, so the tour can point at it.
    val sidebarTabs = remember { mutableStateMapOf<Int, Rect>() }
    val density = LocalDensity.current
    // Which of the five pages is open, and which tab is marked: Browse, on a page that belongs to it.
    // Under a page in a window, its own page is still there with its tabs.
    val beneath = if (destination is FloatingWindow) nav.previousBackStackEntry?.destination else destination
    val tabPage = tabIndex(beneath)
    val tabNow = tabShown(beneath)
    val showBar = tabNow >= 0
    LaunchedEffect(tabPage) { if (tabPage != TAB_TODAY) tilesMoving.value = false }
    val layoutSettings = container.settingsState.collectAsStateWithLifecycle().value
    val wideOn = layoutSettings?.wideLayout ?: true
    // Left or right as the learner sees it, so a right-to-left language doesn't swap it back.
    val railRight = layoutSettings?.railSide == RailSide.Right
    // A tablet, or a phone on its side: the tabs go down the side, where a bar would take height.
    val wide = wideOn && windowWidthDp() >= WIDE_SCREEN_DP
    // From about a laptop's width, the rail becomes a sidebar with names, search and today's progress.
    val tabsFollow = layoutSettings?.tabsFollowTextSize != false
    // In a computer's window the tabs can be drawn smaller than the pages, and then they have more room than those.
    val shrink = tabsShrink(tabsFollow)
    val sidebar = wide && windowWidthDp() * shrink >= SIDEBAR_SCREEN_DP
    val hinge = LocalHinge.current
    val window = with(density) { LocalWindowInfo.current.containerSize.toSize().toDpSize() }
    val fold = hinge.fold?.within(window)?.takeIf { layoutSettings?.followFold != false && it.usable(density.fontScale) }
    val pagesPlace = remember { PagesPlace() }
    val haptics = rememberHaptics(hapticsOn)
    val keyHandlers = remember { KeyHandlers() }
    // Page Up, Page Down, Home and End, for whatever a screen leaves them to.
    val pageKeys = remember { PageKeys() }
    val pageScope = androidx.compose.runtime.rememberCoroutineScope()
    /** Runs [change], which opens or leaves a page, once the page in front is in place or on its way: see [onceSlidIn]. */
    fun onceSlidIn(change: () -> Unit) = nav.currentBackStackEntry?.onceSlidIn(pageScope, change) ?: change()
    SideEffect { pageKeys.dispatch = { keyHandlers.handle(it) || pageKeys.handle(it, pageScope, animate) } }
    val arrows = rememberArrowKeys(pageKeys, pageScope, animate)
    val rootFocus = remember { FocusSpot() }
    var rootHasFocus by remember { mutableStateOf(false) }
    // How often the search was asked for while it was open already, which puts the cursor back in its field.
    var searchTicks by remember { mutableIntStateOf(0) }
    val leaving = remember { Leaving() }
    val openNotes = rememberOpenNotes()
    // The widget or a reminder opened the app, or a question stands over Today, so no page opens over it by itself.
    var cameForToday by rememberSaveable { mutableStateOf(false) }
    val waiting by container.waitingTexts.current.collectAsStateWithLifecycle()
    val opensWaiting = waiting.isNotEmpty() && !cameForToday
    // While the tabs slide away, the one the page was opened from stays marked. Below 0 until one was open.
    var lastTab by remember { mutableIntStateOf(tabNow) }
    SideEffect { if (tabNow >= 0) lastTab = tabNow }
    fun isOpen(tab: Tab) = runCatching { nav.getBackStackEntry(tab.route) }.isSuccess
    var tabChange by remember { mutableStateOf<TabChange?>(null) }
    fun AnimatedContentTransitionScope<NavBackStackEntry>.tabStep() = tabStep(tabChange)
    /** Whether another tab took the page's place. */
    fun changeTab(tab: Tab): Boolean {
        if (nav.currentDestination?.let(tab.matches) == true) {
            if (tab.route == SettingsRoute) settingsResetTick++
            if (tab.route == TodayRoute) tilesMoving.value = false
            val i = tabs.indexOf(tab)
            reselectTicks = reselectTicks.mapIndexed { j, n -> if (j == i) n + 1 else n }
            return false
        }
        // A page opened from another tab waits there until that tab is opened again. Any other would be
        // gone. Browse keeps none either, since it opens on its own page again. A half-written card or text
        // then stays as a draft, and one under the search comes back into view.
        val waits = tabs.any { it !== tab && it.route != TodayRoute && it.route != BrowseRoute && isOpen(it) }
        if (!waits && (nav.popBackStack<EditRoute>(inclusive = false) || nav.popBackStack<OwnTextRoute>(inclusive = false) || nav.popBackStack<WordListRoute>(inclusive = false))) return false
        if (!waits) leaving.leave()
        haptics.tick()
        if (tab.route == SettingsRoute) settingsResetTick++
        // The tab a page was opened from takes it back to that tab's own page.
        if (tab.route != TodayRoute && nav.popBackStack(tab.route, inclusive = false)) return true
        if (isOpen(tabs[TAB_BROWSE])) {
            // What was open inside Browse goes, and only its own page is kept.
            nav.popBackStack(BrowseRoute, inclusive = false)
        } else {
            // The search, or another page of Browse, opened over a different tab goes now, rather than being
            // what that tab comes back to.
            while (nav.currentDestination?.let(::inBrowse) == true) if (!nav.popBackStack()) break
            if (nav.currentDestination?.let(tab.matches) == true) return true
        }
        // Browse starts at its top, as someone who comes back to it is usually after something else.
        if (tab.route == BrowseRoute) browseVisits++
        nav.navigate(tab.route) {
            popUpTo<TodayRoute> { saveState = true }
            launchSingleTop = true
            restoreState = tab.route != TodayRoute
        }
        return true
    }
    fun goToTabNow(tab: Tab) {
        settingsFolder = null
        val from = nav.currentBackStackEntry
        val marked = tabShown(from?.destination).takeIf { it >= 0 } ?: lastTab
        if (changeTab(tab)) tabChange = TabChange(from?.id, nav.currentBackStackEntry?.id, step = if (marked < 0) 0 else tabs.indexOf(tab) - marked)
    }
    fun goToTab(tab: Tab) = onceSlidIn { goToTabNow(tab) }

    // On a laptop-wide window the sidebar stays on every screen once setup is done: full on the five
    // pages, folded to its icons on the rest. Its widths are fixed, so pages never shift while it moves.
    val inSetup = destination == null || destination.hasRoute<OnboardingRoute>() || layoutSettings?.onboarded != true
    val sidebarShown = sidebar && (showBar || !inSetup)
    val sidebarFolded = sidebarShown && !showBar
    val setTabsBeside = LocalTabsBeside.current
    if (setTabsBeside != null) SideEffect { setTabsBeside(sidebarShown) }
    // The open sidebar is as much wider as its names are bigger, so they fit beside their shortcuts.
    val sidebarWidth = SIDEBAR_WIDTH * tabsTextScale(tabsFollow).coerceIn(1f, SIDEBAR_WIDEST)
    // The same while the sidebar opens again, so a page on its way out keeps its place.
    val sidebarPadding = when {
        !sidebarShown -> PaddingValues()
        railRight -> PaddingValues.Absolute(right = SIDEBAR_FOLDED / shrink)
        else -> PaddingValues.Absolute(left = SIDEBAR_FOLDED / shrink)
    }
    val tabBarPadding = with(density) {
        when {
            sidebar && railRight -> PaddingValues.Absolute(right = sidebarWidth / shrink)
            sidebar -> PaddingValues.Absolute(left = sidebarWidth / shrink)
            !wide -> PaddingValues()
            railRight -> PaddingValues.Absolute(right = barSize.width.toDp())
            else -> PaddingValues.Absolute(left = barSize.width.toDp())
        }
    }
    // On a phone the tabs float over the page and can slide away while it scrolls down. Never with
    // TalkBack or a keyboard, which need them in reach, and never when the setting is off.
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val hideTabsOnScroll = !wide && (layoutSettings?.hideTabsOnScroll ?: true) && !screenReaderOn() && !hasHardwareKeyboard()
    val tabNames = tabs.map { stringResource(it.label) }
    val pill = pillSize(tabNames, windowWidthDp().dp - Spacing.l, small = layoutSettings?.smallTabs == true)
    val tabClearance = pill.height + PILL_GAP + PILL_BREATHING + navBottom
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
    LaunchedEffect(entry?.id, hideTabsOnScroll) { tabScroll.show() }
    // They also leave and come back with the page of their tab. The page that opens over it can wait a
    // moment until it is built, and the tabs would be gone before anything else had moved. A wide window
    // follows this too, or the tabs would show and leave again when it is made narrow on a page.
    val tabsAway = animateFloatAsState(
        if ((destination != null && !showBar) || (hideTabsOnScroll && tabScroll.hidden)) 1f else 0f,
        if (animate) screenSpring(speed) else snap(),
        label = "tabs away",
    )
    val tabsGone by remember { derivedStateOf { tabsAway.value == 1f } }
    val pillReach = with(density) { (pill.height + PILL_GAP + PILL_BREATHING).toPx() }
    val tabFrame = TabFrame(
        padding = tabBarPadding,
        clearance = if (wide) 0.dp else tabClearance,
        scroll = if (hideTabsOnScroll) tabScroll else null,
        room = if (hideTabsOnScroll) tabRoom else null,
        drop = { if (wide) 0f else tabsAway.value * pillReach },
    )
    // On a tab, a sideways swipe moves to the next tab or the one before, like the bar below.
    val swipeTabs = if (tabPage < 0) Modifier else Modifier.sideSwipe(
        accepts = { (if (it == Swipe.Next) tabPage + 1 else tabPage - 1) in tabs.indices },
        onSwipe = { way -> tabs.getOrNull(if (way == Swipe.Next) tabPage + 1 else tabPage - 1)?.let { goToTab(it) } },
    )

    val pinch = textSizePinch()

    var shortcutsOpen by remember { mutableStateOf(false) }

    // The tour's end can take a while to save, or fail on a full device. It must not start again each time a tab comes back.
    var toured by rememberSaveable { mutableStateOf(false) }
    // Kept here, so the tour goes on where it was after the search or another page has covered it.
    val tourPage = rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(layoutSettings?.tutorialSeen) {
        if (layoutSettings?.tutorialSeen == true) {
            toured = false
            tourPage.intValue = 0
        }
    }
    val touring = onboarded && !leavingSetup && !toured && tabIndex(destination) >= 0 && layoutSettings?.tutorialSeen == false && layoutSettings.movedSeen &&
        openNotes.shared == null && openNotes.notRead == null && !opensWaiting

    // By a shortcut, which on the desktop comes through the window's menu, or by the menu itself.
    fun askForTab(index: Int) {
        // The tour's card stands over the pages, and goes along to the one asked for.
        if (touring) tourPage.intValue = tourPageAbout(index, tourPage.intValue)
        goToTab(tabs[index])
    }
    fun openSearch() = onceSlidIn {
        // Over whatever is open, so that going back returns there.
        if (nav.currentDestination?.hasRoute<SearchRoute>() == true) searchTicks++ else nav.navigate(SearchRoute)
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
            else -> askForTab(NAV_SHORTCUTS.indexOf(action) - 1)
        }
        true
    }
    val setWindowTitle = LocalWindowTitle.current
    if (setWindowTitle != null) {
        val title = argumentTitle(entry) ?: windowTitle(destination)
        SideEffect { setWindowTitle(title) }
    }
    // The root takes the keyboard focus whenever nothing else has it, so keys reach the screen shown.
    fun rootTakesFocus() {
        pageKeys.leaves = false
        val _ = rootFocus.takeFocus()
    }
    LaunchedEffect(rootHasFocus) { if (!rootHasFocus) rootTakesFocus() }

    /** With [leave] to try first when the page is left, which says whether it did. */
    fun navigatorFor(back: NavBackStackEntry, here: Any, leave: (() -> Boolean)? = null) = object : Navigator {
        override fun open(route: Any) = back.onceSlidIn(pageScope) { nav.push(back, here, route) }

        override val linked = back.linked(here)

        override fun leaveLinks() = back.onceSlidIn(pageScope) {
            if (nav.currentBackStackEntry?.id == back.id) repeat(linked) { nav.popBackStack() }
        }

        override fun close(): Boolean {
            if (nav.currentBackStackEntry?.id != back.id) return false
            // Leaving can wait a turn, and a second tap may come before it.
            back.onceSlidIn(pageScope) { if (leave?.invoke() != true) nav.pop(back) }
            return true
        }

        override fun replace(route: Any) = back.onceSlidIn(pageScope) {
            if (nav.currentBackStackEntry?.id == back.id) nav.navigate(route) { popUpTo(back.destination.id) { inclusive = true } }
        }

        override fun showTab(index: Int) = onceSlidIn { showTabNow(index) }

        private fun showTabNow(index: Int) {
            goToTabNow(tabs[index])
            // A tab comes back with the page it was left on, such as a text in Learn, which would cover
            // the one asked for. A half-written card or text stays.
            val writing = runCatching { nav.getBackStackEntry<EditRoute>() }.isSuccess || runCatching { nav.getBackStackEntry<OwnTextRoute>() }.isSuccess ||
                runCatching { nav.getBackStackEntry<WordListRoute>() }.isSuccess
            if (!writing && nav.popBackStack(tabs[index].route, inclusive = false)) tabChange = tabChange?.copy(to = nav.currentBackStackEntry?.id)
        }

        override fun openSettings(folder: String) = onceSlidIn {
            showTabNow(TAB_SETTINGS)
            settingsFolder = folder
        }

        override fun finishSetup() = nav.navigate(TodayRoute) { popUpTo<OnboardingRoute> { inclusive = true } }

        override fun restart() {
            // A backup restored in setup brings its own section.
            pickedLearnTab = null
            tabs.forEach { nav.clearBackStack(it.route) }
            nav.navigate(OnboardingRoute) {
                popUpTo(nav.graph.id) { inclusive = true }
                launchSingleTop = true
            }
        }
    }
    val clipboard = LocalClipboard.current
    val page: @Composable (Any, NavBackStackEntry) -> Unit = page@{ route, back ->
        // A look-up that opened the app (another app's text menu, a share, the launcher shortcut) goes
        // back there on leaving, not to Today. One opened on top of other screens goes back to them.
        val closeApp = if (route is LookUpRoute) rememberCloseApp() else null
        val navigator = remember(back) {
            navigatorFor(back, route, leave = closeApp?.let { close -> { (nav.previousBackStackEntry == null).also { if (it) close() } } })
        }
        // The navigation composes this again as a slide starts and as it ends. With the same four in hand
        // the page itself is left alone, which would otherwise be late for a frame just then.
        val same = remember(route) { route }
        // Each page is given only what it reads, or going to Settings would compose the page being left again.
        val tabState by remember(route) {
            derivedStateOf {
                val learn = route == PhrasebookRoute
                val settings = route == SettingsRoute
                TabState(
                    learnTab = if (learn) pickedLearnTab ?: learnTab(layoutSettings) else 0,
                    onLearnTab = {
                        pickedLearnTab = it
                        container.keepLearnTab(it)
                    },
                    settingsResetTick = if (settings) settingsResetTick else 0,
                    settingsFolder = if (settings) settingsFolder else null,
                    searchTicks = if (route == SearchRoute) searchTicks else 0,
                    tilesMoving = tilesMoving,
                )
            }
        }
        val inWindow = back.destination is FloatingWindow
        val swipe: SwipeFrame = remember(nav, back) { { enabled, content -> SwipeBack(nav, back, enabled, content) } }
        DisposableEffect(back) {
            PagesReading.open()
            onDispose {}
        }
        if (inWindow) return@page PageInWindow(windowSize(route), onClose = { nav.pop(back) }) {
            // A dialog has a clipboard of its own.
            CompositionLocalProvider(LocalClipboard provides clipboard) { RouteScreen(same, navigator, tabState, swipe) }
        }
        BackOnceSlidIn(nav, back, enabled = !touring, pageScope)
        GivesFocusBack(pageKeys, wanted = { tabIndex(nav.currentDestination) < 0 }) {
            RouteScreen(same, navigator, tabState, swipe)
        }
    }

    // The same list of pages for as long as the layout is the same. NavHost takes another one for a new
    // graph and builds every page in it again, and this function runs on each change of page. What
    // changes meanwhile is read as a page composes.
    val shown by rememberUpdatedState(page)
    val frame by rememberUpdatedState(tabFrame)
    val pages: NavGraphBuilder.() -> Unit = remember(nav, wide) {
        { appPages(wide, pointsWithMouse(), { frame }, { reselectTicks }, { browseVisits }) { route, back -> shown(route, back) } }
    }

    // Keep NavHost full-height and pad only the 5 tab screens above the NavigationBar so sub-screens
    // slide smoothly over the bar with no 80dp layout jump on push, pop, or predictive back.
    CompositionLocalProvider(
        LocalWideLayout provides wide,
        LocalFold provides fold,
        LocalPagesPlace provides pagesPlace,
        LocalSidebarPadding provides sidebarPadding,
        app.ouilearn.ui.components.LocalSidebar provides sidebar,
        LocalKeyHandlers provides keyHandlers,
        LocalLeaving provides leaving,
        LocalOpenNotes provides openNotes,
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
                .then(pageKeys.watch)
                .then(commandKeys)
                .then(pageKeys.modifier)
                .onKeyEvent { pageKeys.repeats || pageKeys.dispatch(it) || arrows.handle(it) }
                .onFocusChanged {
                    rootHasFocus = it.hasFocus
                    pageKeys.idle = it.isFocused
                    // A field lets go of the focus while the Enter that checked its answer is still down. The
                    // root takes it at once, or that Enter's release goes unseen, and a quick second Enter too.
                    // Tab is on its way from one end of the page to the other, and gets there by itself.
                    if (!it.hasFocus && pageKeys.byKeys && !pageKeys.tabbed) rootTakesFocus()
                }
                .focusSpot(rootFocus)
                .focusProperties { canFocus = !pageKeys.leaves }
                .focusTarget()
                .holdsPages(pagesPlace),
        ) {
            // Only on a computer: a phone makes the code of the pages ready as it installs the app.
            if (touring && tourPage.intValue < FIRST_TOUR_CARDS && pointsWithMouse()) PreparedTabs(tabFrame)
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
                builder = pages,
            )

            // The tabs keep the device's text size once the learner has asked for that: see TabsTextSize.
            if (sidebarShown) {
                TabsTextSize(tabsFollow) {
                    Sidebar(
                        destination = beneath,
                        right = railRight,
                        folded = sidebarFolded,
                        openWidth = sidebarWidth,
                        onTab = { goToTab(it) },
                        onSearch = { openSearch() },
                        onTabPlaced = { i, bounds -> sidebarTabs[i] = bounds },
                        modifier = Modifier
                            .align(if (railRight) AbsoluteAlignment.CenterRight else AbsoluteAlignment.CenterLeft)
                            .onSizeChanged { barSize = it },
                    )
                }
            }
            if (wide && !sidebarShown) {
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
                        val place = remember(railRight) { TabsPlace(if (railRight) FocusDirection.Right else FocusDirection.Left) }
                        NavigationRail(
                            windowInsets = WindowInsets.systemBars.only(
                                WindowInsetsSides.Vertical + if (railRight) WindowInsetsSides.Right else WindowInsetsSides.Left,
                            ),
                            modifier = Modifier.arrowTabs(place).fillMaxHeight().onSizeChanged { barSize = it },
                        ) {
                            // scroll-cue: the five tabs fit but in the lowest of windows, where the last one is cut in the middle and says so itself.
                            Column(
                                Modifier.weight(1f).verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                tabs.forEachIndexed { i, tab ->
                                    val selected = i == lastTab
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { goToTab(tab) },
                                        icon = { Icon(if (selected) tab.selectedIcon else tab.icon, contentDescription = null) },
                                        label = { TabLabel(tab) },
                                        modifier = if (i == lastTab.coerceAtLeast(0)) Modifier.focusSpot(place.open) else Modifier,
                                    )
                                }
                            }
                        }
                    }
                }
            } else if (!wide && (showBar || (animate && !tabsGone && lastTab >= 0))) {
                val dropBy = with(density) { (pill.height + PILL_GAP + navBottom + 8.dp).toPx() }
                TabPill(
                    tabs = tabs.mapIndexed { i, tab -> PillTab(tabNames[i], tab.icon, tab.selectedIcon) },
                    selected = if (showBar) tabNow else lastTab,
                    onSelect = { goToTab(tabs[it]) },
                    size = pill,
                    highContrast = layoutSettings?.highContrast == true,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
                        .padding(bottom = PILL_GAP)
                        .graphicsLayer { translationY = tabsAway.value * dropBy }
                        // Out of sight, it is out of reach for switch access too until a scroll up brings it back.
                        .then(if (tabsGone) Modifier.clearAndSetSemantics {} else Modifier),
                )
            }

            val liveSettings by container.settingsState.collectAsStateWithLifecycle()
            val scope = androidx.compose.runtime.rememberCoroutineScope()
            // The tour and the offer of backups below wait for its answer, and for what was shared before setup.
            KeepTextDialog(openNotes, onCards = { nav.navigate(WordListRoute(received = true)) }) { nav.navigate(NoteRoute(it)) }
            NotReadDialog(openNotes)
            // Confetti over whatever screen is open, the moment the day's routine is done.
            if (onboarded) app.ouilearn.ui.routine.RoutineCelebration()
            if (shortcutsOpen) ShortcutSheet(onDismiss = { shortcutsOpen = false })
            liveSettings?.let { TextSizePopup(pinch.changes, it.uiTextScale, pinch.step) }
            if (touring) {
                app.ouilearn.ui.tutorial.TutorialDialog(
                    onDone = {
                        toured = true
                        scope.launch { container.settings.update { it.copy(tutorialSeen = true) } }
                    },
                    onShowTab = { idx ->
                        onceSlidIn {
                            // Asked of the navigation itself, since the state above can be a frame behind: the
                            // tour must see the tab it has just opened, and never cover what a launch has.
                            val now = tabIndex(nav.currentDestination)
                            if (now >= 0 && now != idx) tabs.getOrNull(idx)?.let { goToTabNow(it) }
                        }
                    },
                    tabAt = { if (sidebarShown && !sidebarFolded) sidebarTabs[it] else null },
                    sidebarRight = railRight,
                    at = tourPage,
                )
            }
            // Once setup is done, a copy whose progress goes when it is uninstalled offers
            // daily backups, once: nothing can warn at the moment it is uninstalled.
            val nothingAsked = onboarded && !leavingSetup && tabShown(destination) >= 0 && liveSettings?.tutorialSeen == true && liveSettings?.movedSeen == true &&
                openNotes.shared == null && openNotes.notRead == null && !opensWaiting
            StartNotices(liveSettings, nothingAsked, openNotes)
            container.backupOffer?.let { offer ->
                val answered by offer.answered.collectAsStateWithLifecycle()
                if (nothingAsked && !answered) {
                    app.ouilearn.ui.settings.BackupOfferDialog(offer)
                }
            }
        }
    }

    // Someone who knew the app before 2.0.0 reads once what has moved, when they come to Today themselves.
    // Whatever they opened the app for, or shared with it before setup, comes first.
    // When it can't be saved that the page was seen, it must not come back each time Today does.
    var movedOpened by rememberSaveable { mutableStateOf(false) }
    // Asked of the navigation itself, since the page a request has just opened may not have reached the state above.
    fun onToday() = nav.currentDestination?.hasRoute<TodayRoute>() == true
    LaunchedEffect(destination, launch, layoutSettings?.movedSeen, waiting, leavingSetup) {
        if (layoutSettings?.movedSeen == true) movedOpened = false
        if (destination?.hasRoute<TodayRoute>() != true) {
            if (destination != null) cameForToday = false
        } else if (launch == null && !leavingSetup && waiting.isEmpty() && onToday() && !cameForToday && layoutSettings?.onboarded == true && !layoutSettings.movedSeen && !movedOpened) {
            movedOpened = true
            nav.navigate(MovedRoute()) { launchSingleTop = true }
        }
    }

    fun follow(request: Launch) = onceSlidIn {
        when (request) {
            Launch.Today -> cameForToday = true
            is Launch.LookUp -> nav.navigate(LookUpRoute(request.text)) {
                if (nav.currentDestination?.hasRoute<LookUpRoute>() == true) popUpTo<LookUpRoute> { inclusive = true }
            }
            Launch.Search -> nav.navigate(LookUpRoute("")) {
                if (nav.currentDestination?.hasRoute<LookUpRoute>() == true) popUpTo<LookUpRoute> { inclusive = true }
            }
            Launch.Study -> nav.navigate(StudyRoute()) { launchSingleTop = true }
            Launch.Gender -> nav.navigate(GenderRoute) { launchSingleTop = true }
            Launch.Find -> openSearch()
            is Launch.Page -> if (request.index in tabs.indices) askForTab(request.index)
            Launch.About -> nav.navigate(AboutRoute) { launchSingleTop = true }
            Launch.Shortcuts -> shortcutsOpen = true
            is Launch.Received -> nav.navigate(receivedRoute(request.message, openNotes)) {
                if (nav.currentDestination?.hasRoute<RoutineGetRoute>() == true) popUpTo<RoutineGetRoute> { inclusive = true }
            }
            is Launch.Keep -> {
                openNotes.shared = request.text
                // The question stands over the page that is open.
                if (onToday()) cameForToday = true
            }
            is Launch.NotRead -> {
                openNotes.notRead = request
                if (onToday()) cameForToday = true
            }
        }
    }

    // A word selected in another app, a launcher shortcut or the widget: open it once the screens
    // exist. Before setup is finished there is nothing to open. A text that was shared then waits.
    LaunchedEffect(launch, onboarded) {
        val request = launch ?: return@LaunchedEffect
        if (openedAtStart) {
            // Already open: it was the first screen.
            openedAtStart = false
        } else if (request is Launch.NotRead || (onboarded && nav.currentDestination?.hasRoute<OnboardingRoute>() != true)) {
            follow(request)
        } else {
            request.waiting()?.let(container.waitingTexts::add)
        }
        onLaunchHandled()
    }

    // What was shared before setup was done opens over Today, one each time the learner is there, and not
    // before setup's last page is out of sight.
    LaunchedEffect(destination, launch, onboarded, waiting, cameForToday, leavingSetup) {
        val next = waiting.firstOrNull() ?: return@LaunchedEffect
        if (!onboarded || launch != null || cameForToday || leavingSetup || !onToday()) return@LaunchedEffect
        follow(Launch.of(next))
        container.waitingTexts.remove(next)
    }
}

/**
 * The app's pages, each with the room it takes. [shown] draws a page, [reselected] is how often each tab
 * was tapped while already open, and [browseVisits] how often Browse was opened from another tab.
 */
private fun NavGraphBuilder.appPages(
    wide: Boolean,
    mouse: Boolean,
    frame: () -> TabFrame,
    reselected: () -> List<Int>,
    browseVisits: () -> Int,
    shown: @Composable (Any, NavBackStackEntry) -> Unit,
) {
    // Setup never has the sidebar beside it, not even as it leaves.
    composable<OnboardingRoute> { back -> shown(OnboardingRoute, back) }
    screen<MovedRoute>(fullWidth = true) { back -> shown(back.toRoute<MovedRoute>(), back) }
    task<LevelFinishedRoute>(mouse, fullWidth = true) { back -> shown(back.toRoute<LevelFinishedRoute>(), back) }
    composable<TodayRoute> { back -> TabBox(frame(), reselected()[0]) { shown(TodayRoute, back) } }
    screen<GenderRoute>(fullWidth = true) { back -> shown(GenderRoute, back) }
    screen<SmallWordsRoute>(fullWidth = true) { back -> shown(SmallWordsRoute, back) }
    screen<WhichTenseRoute>(fullWidth = true) { back -> shown(back.toRoute<WhichTenseRoute>(), back) }
    screen<WhichTenseDrillRoute>(fullWidth = true) { back -> shown(back.toRoute<WhichTenseDrillRoute>(), back) }
    screen<CompareTensesRoute>(width = LargePageWidth) { back -> shown(CompareTensesRoute, back) }
    screen<ConjugationRoute>(fullWidth = true) { back -> shown(back.toRoute<ConjugationRoute>(), back) }
    screen<PhraseRoute>(fullWidth = true) { back -> shown(back.toRoute<PhraseRoute>(), back) }
    screen<GenderDrillRoute>(fullWidth = true) { back -> shown(back.toRoute<GenderDrillRoute>(), back) }
    screen<SmallWordsDrillRoute>(fullWidth = true) { back -> shown(back.toRoute<SmallWordsDrillRoute>(), back) }
    screen<MistakesRoute>(width = LargePageWidth) { back -> shown(MistakesRoute, back) }
    screen<MistakeRoute>(fullWidth = true) { back -> shown(back.toRoute<MistakeRoute>(), back) }
    screen<DrillRoute>(fullWidth = true) { back -> shown(back.toRoute<DrillRoute>(), back) }
    screen<PointPracticeRoute>(fullWidth = true) { back -> shown(back.toRoute<PointPracticeRoute>(), back) }
    screen<TriageRoute>(fullWidth = true) { back -> shown(TriageRoute, back) }
    // Browse and its pages keep the whole width: with room, what is open stands beside the list.
    composable<BrowseRoute> { back ->
        CompositionLocalProvider(LocalTabVisit provides browseVisits()) { TabBox(frame(), reselected()[2]) { shown(BrowseRoute, back) } }
    }
    composable<SearchRoute> { back -> TabBox(frame(), 0) { shown(SearchRoute, back) } }
    composable<WordsRoute> { back -> TabBox(frame(), 0) { shown(back.toRoute<WordsRoute>(), back) } }
    composable<GrammarRoute> { back -> TabBox(frame(), 0) { shown(GrammarRoute, back) } }
    composable<SituationsRoute> { back -> TabBox(frame(), 0) { shown(SituationsRoute, back) } }
    composable<TopicsRoute> { back -> TabBox(frame(), 0) { shown(TopicsRoute, back) } }
    composable<NotesRoute> { back -> TabBox(frame(), 0) { shown(NotesRoute, back) } }
    composable<LookedUpRoute> { back -> TabBox(frame(), 0) { shown(LookedUpRoute, back) } }
    screen<NoteRoute> { back -> shown(back.toRoute<NoteRoute>(), back) }
    screen<TopicRoute>(width = LargePageWidth) { back -> shown(back.toRoute<TopicRoute>(), back) }
    screen<GrammarPointRoute> { back -> shown(back.toRoute<GrammarPointRoute>(), back) }
    screen<LookUpRoute>(fullWidth = wide) { back -> shown(back.toRoute<LookUpRoute>(), back) }
    composable<PhrasebookRoute> { back -> TabBox(frame(), reselected()[1], LargePageWidth) { shown(PhrasebookRoute, back) } }
    screen<ListenRoute>(fullWidth = wide) { back -> shown(ListenRoute, back) }
    screen<CultureRoute>(width = LargePageWidth) { back -> shown(CultureRoute, back) }
    screen<ReadingRoute>(fullWidth = true) { back -> shown(back.toRoute<ReadingRoute>(), back) }
    screen<LessonRoute>(fullWidth = true) { back -> shown(back.toRoute<LessonRoute>(), back) }
    screen<PickWordsRoute>(width = LargePageWidth) { back -> shown(back.toRoute<PickWordsRoute>(), back) }
    screen<SituationRoute>(fullWidth = true) { back -> shown(back.toRoute<SituationRoute>(), back) }
    screen<PractiseRoute>(fullWidth = true) { back -> shown(back.toRoute<PractiseRoute>(), back) }
    composable<ProgressRoute> { back -> TabBox(frame(), reselected()[3]) { shown(ProgressRoute, back) } }
    screen<ProgressPartRoute>(fullWidth = true) { back -> shown(back.toRoute<ProgressPartRoute>(), back) }
    screen<ShareProgressRoute>(fullWidth = true) { back -> shown(ShareProgressRoute, back) }
    screen<CourseProgressRoute>(fullWidth = true) { back -> shown(back.toRoute<CourseProgressRoute>(), back) }
    composable<SettingsRoute> { back -> TabBox(frame(), reselected()[4]) { shown(SettingsRoute, back) } }
    screen<CardSettingsRoute> { back -> shown(CardSettingsRoute, back) }
    screen<AboutRoute>(width = LargePageWidth) { back -> shown(AboutRoute, back) }
    screen<RoutineRoute>(fullWidth = wide) { back -> shown(back.toRoute<RoutineRoute>(), back) }
    screen<RoutineStepRoute>(fullWidth = wide) { back -> shown(back.toRoute<RoutineStepRoute>(), back) }
    task<RoutineAddRoute>(mouse, width = LargePageWidth) { back -> shown(back.toRoute<RoutineAddRoute>(), back) }
    screen<CourseRoute>(fullWidth = wide) { back -> shown(back.toRoute<CourseRoute>(), back) }
    screen<CourseWeekRoute>(fullWidth = wide) { back -> shown(back.toRoute<CourseWeekRoute>(), back) }
    task<ShareCourseRoute>(mouse) { back -> shown(back.toRoute<ShareCourseRoute>(), back) }
    task<RoutinePartRoute>(mouse) { back -> shown(back.toRoute<RoutinePartRoute>(), back) }
    task<RoutineShareRoute>(mouse) { back -> shown(back.toRoute<RoutineShareRoute>(), back) }
    task<RoutineGetRoute>(mouse, fullWidth = wide) { back -> shown(back.toRoute<RoutineGetRoute>(), back) }
    screen<RoutinesRoute> { back -> shown(RoutinesRoute, back) }
    screen<FirstWeeksRoute>(fullWidth = wide) { back -> shown(FirstWeeksRoute, back) }
    screen<StudyRoute>(fullWidth = true) { back -> shown(back.toRoute<StudyRoute>(), back) }
    screen<EntryRoute>(fullWidth = true) { back -> shown(back.toRoute<EntryRoute>(), back) }
    screen<GrammarWordRoute> { back -> shown(back.toRoute<GrammarWordRoute>(), back) }
    screen<EditRoute>(fullWidth = wide) { back -> shown(back.toRoute<EditRoute>(), back) }
    screen<OwnTextRoute>(fullWidth = wide) { back -> shown(back.toRoute<OwnTextRoute>(), back) }
    screen<WordListRoute>(fullWidth = wide) { back -> shown(back.toRoute<WordListRoute>(), back) }
    task<ShareTextRoute>(mouse) { back -> shown(back.toRoute<ShareTextRoute>(), back) }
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
    // A window isn't swiped away, but its second step goes back to the first.
    val window = LocalPageWindow.current
    Box(
        Modifier.fillPage().sideSwipe(accepts = { enabled && it == Swipe.Previous && (window == null || window.step?.inner == true) }) {
            if (nav.currentBackStackEntry?.id != entry.id) return@sideSwipe
            if (systemBack != null) systemBack() else nav.popBackStack()
        },
    ) { content() }
}

/**
 * A page left with the keyboard has the focus on the same row or button again when the learner comes
 * back to it, and Tab goes on from there. [wanted] says no to a change of tab, which starts afresh.
 */
@Composable
private fun GivesFocusBack(keys: PageKeys, wanted: () -> Boolean, content: @Composable () -> Unit) {
    val kept = rememberKeptFocus()
    val shouldKeep by rememberUpdatedState(wanted)
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { if (keys.byKeys && shouldKeep()) kept.keep() else kept.forget() }
    FocusComesBack(kept, keys)
    ArrowKeysPage(kept, keys, content)
}

/**
 * The system's Back, which the navigation would act on at once, waits for [onceSlidIn] as well while [entry] may only
 * just have come into place. A handler of the page itself comes first, as it does before the navigation's own.
 */
@Composable
private fun BackOnceSlidIn(nav: NavController, entry: NavBackStackEntry, enabled: Boolean, scope: CoroutineScope) {
    val state by entry.lifecycle.currentStateAsState()
    // Without a page to go back to, Back leaves the app.
    val leaves = state != Lifecycle.State.RESUMED && nav.currentBackStackEntry?.id == entry.id && nav.previousBackStackEntry != null
    BackHandler(enabled = enabled && leaves) { entry.onceSlidIn(scope) { nav.pop(entry) } }
}

/**
 * Runs [navigate] after what was already due to run, if this page's slide may only just have ended. The
 * navigation tidies up right after a slide, and a page opened before that would be there at once,
 * without a slide of its own.
 */
private fun NavBackStackEntry.onceSlidIn(scope: CoroutineScope, navigate: () -> Unit) {
    if (lifecycle.currentState == Lifecycle.State.RESUMED) navigate() else scope.launch { navigate() }
}

/**
 * Navigates only while [from], which shows [here], is still on top, so a double tap can't stack duplicate
 * screens. A word or a grammar point that links to itself stays where it is, and past [MOST_LINKED] of
 * them in a row, the next one takes the place of the one it was opened from.
 */
private fun NavController.push(from: NavBackStackEntry, here: Any, route: Any) {
    if (currentBackStackEntry?.id != from.id || (route.isLinkedPage && route == here)) return
    val place = from.linked(here)
    val full = route.isLinkedPage && place == MOST_LINKED
    navigate(route) { if (full) popUpTo(from.destination.id) { inclusive = true } }
    if (route.isLinkedPage) currentBackStackEntry?.savedStateHandle?.set(LINKED, linkedPlace(route, place))
}

/** The place of this entry, which shows [route], in a row of linked pages. It is saved with the entry. */
private fun NavBackStackEntry.linked(route: Any): Int = if (route.isLinkedPage) savedStateHandle[LINKED] ?: 1 else 0

private const val LINKED = "linked"

/** Pops only while [entry] is still on top, so a double tap on Back or Close can't pop two screens. */
private fun NavController.pop(entry: NavBackStackEntry): Boolean =
    currentBackStackEntry?.id == entry.id && popBackStack()

/** The tour's cards about Today, before it goes to another tab. */
private const val FIRST_TOUR_CARDS = 2

/** How much of a phone's tab page must be left below for the floating tabs to slide away. */
private val TABS_HIDE_ROOM = 240.dp
