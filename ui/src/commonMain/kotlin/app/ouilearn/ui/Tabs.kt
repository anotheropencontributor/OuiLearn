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

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.outlined.GridView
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
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import app.ouilearn.ui.components.LocalPageKeys
import app.ouilearn.ui.components.LocalPagePlace
import app.ouilearn.ui.components.LocalTabBarClearance
import app.ouilearn.ui.components.LocalTabScrollRoom
import app.ouilearn.ui.components.OpenBook
import app.ouilearn.ui.components.PageColumn
import app.ouilearn.ui.components.PageKeysScroll
import app.ouilearn.ui.components.PagePlace
import app.ouilearn.ui.components.ShortcutAction
import app.ouilearn.ui.components.ShortcutHint
import app.ouilearn.ui.components.TabScrollRoom
import app.ouilearn.ui.components.TabsPlace
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.components.TipPlace
import app.ouilearn.ui.components.arrowTabs
import app.ouilearn.ui.components.commandKey
import app.ouilearn.ui.components.focusSpot
import app.ouilearn.ui.components.grouped
import app.ouilearn.ui.components.isPage
import app.ouilearn.ui.components.scrolls
import app.ouilearn.ui.components.withKeys
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.nav_browse
import app.ouilearn.ui.res.nav_phrasebook
import app.ouilearn.ui.res.nav_progress
import app.ouilearn.ui.res.nav_settings
import app.ouilearn.ui.res.nav_today
import app.ouilearn.ui.res.sidebar_search
import app.ouilearn.ui.res.streak_days
import app.ouilearn.ui.res.today_goal_progress
import app.ouilearn.ui.theme.LocalAnimationSpeed
import app.ouilearn.ui.theme.LocalAnimations
import app.ouilearn.ui.theme.screenSpring
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

internal class Tab(
    val route: Any,
    val label: StringResource,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
    /** Whether a page is the tab's first one. */
    val matches: (NavDestination) -> Boolean,
)

/** Pages that belong to Browse: they keep the tabs in view, with Browse marked. */
internal fun inBrowse(destination: NavDestination): Boolean =
    destination.hasRoute<SearchRoute>() || destination.hasRoute<WordsRoute>() || destination.hasRoute<GrammarRoute>() || destination.hasRoute<SituationsRoute>() ||
        destination.hasRoute<TopicsRoute>() || destination.hasRoute<NotesRoute>() || destination.hasRoute<LookedUpRoute>()

internal val tabs = listOf(
    Tab(TodayRoute, Res.string.nav_today, Icons.Outlined.WbSunny, Icons.Filled.WbSunny) { it.hasRoute<TodayRoute>() },
    Tab(PhrasebookRoute, Res.string.nav_phrasebook, OpenBook, Icons.AutoMirrored.Filled.MenuBook) { it.hasRoute<PhrasebookRoute>() },
    Tab(BrowseRoute, Res.string.nav_browse, Icons.Outlined.GridView, Icons.Filled.GridView) { it.hasRoute<BrowseRoute>() },
    Tab(ProgressRoute, Res.string.nav_progress, Icons.Outlined.Insights, Icons.Filled.Insights) { it.hasRoute<ProgressRoute>() },
    Tab(SettingsRoute, Res.string.nav_settings, Icons.Outlined.Settings, Icons.Filled.Settings) { it.hasRoute<SettingsRoute>() },
)

/** The icon of the tab at [index] in the tab bar, for the tour to show beside the tab's name. */
internal fun tabIcon(index: Int): ImageVector = tabs[index].icon

/** One line that shrinks to fit, so "Aujourd’hui" or "Réglages" never breaks mid-word. */
@Composable
internal fun TabLabel(tab: Tab) {
    Text(
        stringResource(tab.label),
        Modifier.padding(horizontal = 4.dp),
        maxLines = 1,
        autoSize = TextAutoSize.StepBased(
            minFontSize = 8.sp,
            maxFontSize = MaterialTheme.typography.labelMedium.fontSize,
        ),
    )
}

/** The tabs down the side of a tablet, or of a phone on its side, with the one at [marked] picked out. */
@Composable
internal fun TabRail(right: Boolean, marked: Int, onTab: (Tab) -> Unit, modifier: Modifier = Modifier) {
    val place = remember(right) { TabsPlace(if (right) FocusDirection.Right else FocusDirection.Left) }
    NavigationRail(
        windowInsets = WindowInsets.systemBars.only(
            WindowInsetsSides.Vertical + if (right) WindowInsetsSides.Right else WindowInsetsSides.Left,
        ),
        modifier = Modifier.arrowTabs(place).fillMaxHeight().then(modifier),
    ) {
        // scroll-cue: the five tabs fit but in the lowest of windows, where the last one is cut in the middle and says so itself.
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            tabs.forEachIndexed { i, tab ->
                val selected = i == marked
                NavigationRailItem(
                    selected = selected,
                    onClick = { onTab(tab) },
                    icon = { Icon(if (selected) tab.selectedIcon else tab.icon, contentDescription = null) },
                    label = { TabLabel(tab) },
                    modifier = if (i == marked.coerceAtLeast(0)) Modifier.focusSpot(place.open) else Modifier,
                )
            }
        }
    }
}

/** Room for the folded sidebar on a screen that isn't one of the five pages. */
internal val LocalSidebarPadding = staticCompositionLocalOf { PaddingValues() }

/**
 * Where a tab's page sits: clear of the rail or sidebar by [padding] on a wide layout. On a phone the
 * page runs to the bottom edge under the floating tabs, which reach [clearance] up from it, and
 * [scroll] hears its scrolling to slide them away; [drop] says how far they have slid.
 */
internal class TabFrame(val padding: PaddingValues, val clearance: Dp, val scroll: NestedScrollConnection?, val drop: () -> Float, val room: TabScrollRoom?)

/** A tab's screen in its [frame]. On a wide layout it keeps to [width], unless it lays itself out for the width of the window. */
@Composable
internal fun TabBox(frame: TabFrame, reselect: Int, width: Dp = Dp.Unspecified, content: @Composable () -> Unit) {
    val place = remember { PagePlace() }
    CompositionLocalProvider(
        app.ouilearn.ui.components.LocalTabReselect provides reselect,
        LocalTabBarClearance provides frame.clearance,
        app.ouilearn.ui.components.LocalTabBarDrop provides frame.drop,
        LocalTabScrollRoom provides frame.room,
        LocalPagePlace provides place,
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .isPage(place)
                .padding(frame.padding)
                .consumeWindowInsets(frame.padding)
                // The page adds the clearance itself, inside what it scrolls, so it shows under the tabs.
                .then(if (frame.clearance > 0.dp) Modifier.consumeWindowInsets(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom)) else Modifier)
                .then(if (frame.scroll != null) Modifier.nestedScroll(frame.scroll) else Modifier),
        ) {
            if (width.isSpecified) PageColumn(width, content = content) else content()
        }
    }
}

/** The tab whose first page [destination] is, or -1. */
internal fun tabIndex(destination: NavDestination?): Int =
    if (destination == null) -1 else tabs.indexOfFirst { it.matches(destination) }

/** The tab to mark while [destination] shows: its own, or Browse for a page that belongs to it. -1 on a page without tabs. */
internal fun tabShown(destination: NavDestination?): Int =
    if (destination != null && inBrowse(destination)) TAB_BROWSE else tabIndex(destination)

/**
 * A move from one tab to another, by the ids of the page it left and the page it opened. Either can be a
 * page inside its tab, so the pages alone don't tell it from opening one: [step] is how far the tabs are apart.
 */
internal data class TabChange(val from: String?, val to: String?, val step: Int)

/**
 * Positive when moving to a tab further right or from setup to the first one, negative further left, 0 when not
 * between tabs. [last] is the latest change of tab.
 */
internal fun AnimatedContentTransitionScope<NavBackStackEntry>.tabStep(last: TabChange?): Int {
    if (last != null && initialState.id == last.from && targetState.id == last.to) return last.step
    val from = tabIndex(initialState.destination)
    val to = tabIndex(targetState.destination)
    if (to >= 0 && initialState.destination.hasRoute<OnboardingRoute>()) return 1
    return if (from < 0 || to < 0) 0 else to - from
}

/** The shortcuts the app's root handles: search, then the five pages in tab order, then the list of shortcuts. */
internal val NAV_SHORTCUTS = listOf(
    ShortcutAction.Search,
    ShortcutAction.Today,
    ShortcutAction.Learn,
    ShortcutAction.Browse,
    ShortcutAction.Progress,
    ShortcutAction.Settings,
    ShortcutAction.Shortcuts,
)

/** From this window width (in dp) the tabs become a sidebar; Material's large window size starts here. */
internal const val SIDEBAR_SCREEN_DP = 1200

internal val SIDEBAR_WIDTH = 256.dp

/** How much wider than that the sidebar gets for bigger names: as far as the App text size goes. */
internal const val SIDEBAR_WIDEST = 1.4f

/** Whether the sidebar was folded at the last composition; not state, as nothing is drawn from it. */
private class FoldedBefore(var folded: Boolean)

/** The sidebar folded to its icons, beside a screen that isn't one of the five pages. */
internal val SIDEBAR_FOLDED = 80.dp

/** How far open the sidebar is when its names begin to show. */
private const val NAMES_FROM = 0.4f

/**
 * The tabs on a wide window: a search field at the top, the five pages with their names and keys,
 * and the day's progress at the foot, where it stays in sight from every page. [folded] keeps only
 * the icons, beside a reading or a lesson, and it opens to [openWidth] and closes with a short slide.
 */
@Composable
internal fun Sidebar(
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
    val width = animateDpAsState(
        if (folded) SIDEBAR_FOLDED else openWidth,
        animationSpec = if (slides) screenSpring(LocalAnimationSpeed.current, Dp.VisibilityThreshold) else snap(),
        label = "sidebar",
    )
    // The names stay laid out while the sidebar folds and opens. Its edge cuts them, and they fade before it gets to the icons.
    val open by remember { derivedStateOf { width.value > SIDEBAR_FOLDED + 1.dp } }
    val names = Modifier.graphicsLayer {
        val way = (width.value - SIDEBAR_FOLDED) / (openWidth - SIDEBAR_FOLDED)
        alpha = ((way - NAMES_FROM) / (1f - NAMES_FROM)).coerceIn(0f, 1f)
    }
    val shown = tabShown(destination)
    val place = remember(right) { TabsPlace(if (right) FocusDirection.Right else FocusDirection.Left) }
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
            .arrowTabs(place)
            .then(LocalPageKeys.current?.let { keys -> Modifier.scrolls(remember(keys) { PageKeysScroll(keys) }) } ?: Modifier)
            // Read while it is laid out, so the bar isn't composed again for every step of the way.
            .layout { measurable, constraints ->
                val bar = measurable.measure(constraints.copy(minWidth = width.value.roundToPx(), maxWidth = width.value.roundToPx()))
                layout(bar.width, bar.height) { bar.place(0, 0) }
            }
            .fillMaxHeight(),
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
            val search = stringResource(Res.string.sidebar_search)
            FoldedTip(if (open) null else withKeys(search, ShortcutAction.Search), right) {
                Surface(
                    onClick = onSearch,
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics { role = Role.Button },
                ) {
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
                                modifier = Modifier.weight(1f).padding(end = 4.dp).then(names),
                            )
                            Box(names) { ShortcutHint(commandKey("K")) }
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Column(Modifier.selectableGroup()) {
                tabs.forEachIndexed { i, tab ->
                    val label = stringResource(tab.label)
                    val selected = i == shown
                    val spot = if (i == shown.coerceAtLeast(0)) Modifier.focusSpot(place.open) else Modifier
                    if (open) {
                        NavigationDrawerItem(
                            label = { Text(label, maxLines = 1, overflow = TextOverflow.Clip, softWrap = false, modifier = names) },
                            icon = { Icon(if (selected) tab.selectedIcon else tab.icon, contentDescription = null) },
                            badge = { Box(names) { ShortcutHint(commandKey("${i + 1}")) } },
                            selected = selected,
                            onClick = { onTab(tab) },
                            modifier = spot.onGloballyPositioned { onTabPlaced(i, it.boundsInWindow()) },
                        )
                    } else {
                        // The icon sits where it does in the open sidebar, so folding moves nothing but the names.
                        FoldedTip(withKeys(label, NAV_SHORTCUTS[i + 1]), right) {
                            Surface(
                                selected = selected,
                                onClick = { onTab(tab) },
                                shape = MaterialTheme.shapes.extraLarge,
                                color = if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                                modifier = spot.size(56.dp).semantics { role = Role.Tab },
                            ) {
                                Box(contentAlignment = Alignment.Center) { Icon(if (selected) tab.selectedIcon else tab.icon, contentDescription = label) }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            val t = today
            val s = settings
            // Today's own panel says it all, so there the sidebar doesn't say it again.
            if (open && t != null && s != null && shown != TAB_TODAY) {
                val goal = s.dailyGoal.coerceAtLeast(1)
                Column(
                    // As wide as in the open sidebar, so no line breaks anew on the way.
                    Modifier.wrapContentWidth(Alignment.Start, unbounded = true).width(openWidth - 24.dp).then(names).padding(horizontal = 16.dp, vertical = 8.dp),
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

/** The name of a folded sidebar's icon, on the side of the page. Nothing where the name shows already. */
@Composable
private fun FoldedTip(label: String?, right: Boolean, content: @Composable () -> Unit) {
    if (label == null) content() else Tip(label, if (right) TipPlace.Left else TipPlace.Right, content)
}
