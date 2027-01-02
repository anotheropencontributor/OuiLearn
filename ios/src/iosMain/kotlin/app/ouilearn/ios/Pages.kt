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

package app.ouilearn.ios

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.ComposeUIViewController
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import app.ouilearn.data.Settings
import app.ouilearn.data.ThemeMode
import app.ouilearn.ui.BrowseRoute
import app.ouilearn.ui.EditRoute
import app.ouilearn.ui.GenderDrillRoute
import app.ouilearn.ui.GenderRoute
import app.ouilearn.ui.IosLanguage
import app.ouilearn.ui.Launch
import app.ouilearn.ui.LookUpRoute
import app.ouilearn.ui.MOST_LINKED
import app.ouilearn.ui.MovedRoute
import app.ouilearn.ui.Navigator
import app.ouilearn.ui.NotesRoute
import app.ouilearn.ui.OnboardingRoute
import app.ouilearn.ui.OwnTextRoute
import app.ouilearn.ui.PhrasebookRoute
import app.ouilearn.ui.ProgressRoute
import app.ouilearn.ui.RouteScreen
import app.ouilearn.ui.RoutineGetRoute
import app.ouilearn.ui.SearchRoute
import app.ouilearn.ui.SettingsRoute
import app.ouilearn.ui.StartNotices
import app.ouilearn.ui.StudyRoute
import app.ouilearn.ui.TabState
import app.ouilearn.ui.TodayRoute
import app.ouilearn.ui.WordListRoute
import app.ouilearn.ui.WordsRoute
import app.ouilearn.ui.components.AppShortcuts
import app.ouilearn.ui.components.ArrowKeysPage
import app.ouilearn.ui.components.BarSearch
import app.ouilearn.ui.components.Fold
import app.ouilearn.ui.components.FoldMargin
import app.ouilearn.ui.components.HalfOpen
import app.ouilearn.ui.components.Hinge
import app.ouilearn.ui.components.InterfaceLanguage
import app.ouilearn.ui.components.KeyHandlers
import app.ouilearn.ui.components.LocalFold
import app.ouilearn.ui.components.LocalHinge
import app.ouilearn.ui.components.LocalKeyHandlers
import app.ouilearn.ui.components.LocalNativeAlerts
import app.ouilearn.ui.components.LocalNativeBar
import app.ouilearn.ui.components.LocalNativeSheets
import app.ouilearn.ui.components.LocalPageKeys
import app.ouilearn.ui.components.LocalPagePlace
import app.ouilearn.ui.components.LocalRegion
import app.ouilearn.ui.components.LocalShowShortcuts
import app.ouilearn.ui.components.LocalTabReselect
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.ui.components.NativeBar
import app.ouilearn.ui.components.NativeBarButton
import app.ouilearn.ui.components.PageColumn
import app.ouilearn.ui.components.PageKeys
import app.ouilearn.ui.components.PagePlace
import app.ouilearn.ui.components.ShortcutAction
import app.ouilearn.ui.components.ShortcutSheet
import app.ouilearn.ui.components.TextSizePopup
import app.ouilearn.ui.components.WIDE_SCREEN_DP
import app.ouilearn.ui.components.isPage
import app.ouilearn.ui.components.rememberArrowKeys
import app.ouilearn.ui.components.rememberKeptFocus
import app.ouilearn.ui.components.textSizePinch
import app.ouilearn.ui.isLinkedPage
import app.ouilearn.ui.isTaskRoute
import app.ouilearn.ui.linkedPlace
import app.ouilearn.ui.notes.LocalOpenNotes
import app.ouilearn.ui.notes.OpenNotes
import app.ouilearn.ui.pageMaxWidth
import app.ouilearn.ui.phrasebook.keepLearnTab
import app.ouilearn.ui.phrasebook.learnTab
import app.ouilearn.ui.platform.LocalAppServices
import app.ouilearn.ui.platform.LocalOpenedBackup
import app.ouilearn.ui.platform.OpenedBackup
import app.ouilearn.ui.platform.hasHardwareKeyboard
import app.ouilearn.ui.receivedRoute
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_back
import app.ouilearn.ui.res.action_close
import app.ouilearn.ui.res.desktop_menu_go
import app.ouilearn.ui.res.nav_browse
import app.ouilearn.ui.res.nav_phrasebook
import app.ouilearn.ui.res.nav_progress
import app.ouilearn.ui.res.nav_settings
import app.ouilearn.ui.res.nav_today
import app.ouilearn.ui.res.shortcut_gender_long
import app.ouilearn.ui.res.shortcut_lookup_long
import app.ouilearn.ui.res.shortcut_study_long
import app.ouilearn.ui.routine.RoutineCelebration
import app.ouilearn.ui.theme.LocalAnimations
import app.ouilearn.ui.theme.OuiLearnTheme
import app.ouilearn.ui.tutorial.TutorialDialog
import app.ouilearn.ui.tutorial.tourPageAbout
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import platform.Foundation.NSFileManager
import platform.UIKit.UIViewController

/**
 * What the SwiftUI app does with the pages: tab stacks, the stack shown over the tabs for a task
 * (a study session, a drill, a card being written), and setup before the tabs. The Swift side
 * implements it.
 */
interface PageHost {
    /** Shows [page], opened from [from]: on [from]'s stack, or over the tabs for a task. */
    fun open(from: Page, page: Page)

    /** Takes [page] away. False when it isn't in front, so a double tap can't close two. */
    fun close(page: Page): Boolean

    /** Puts [with] in [page]'s place. */
    fun replace(page: Page, with: Page)

    fun showTab(index: Int)

    /** Shows tab [index] at its first page, with the pages opened from it and any task gone. */
    fun showTabStart(index: Int)

    /** Takes away the pages opened over [page] in the task over the tabs. False when it isn't in one. */
    fun backTo(page: Page): Boolean

    /** The page in front, on the tab that shows or in the task over the tabs; null until setup is done. */
    fun front(): Page?

    /** Setup is done: the tabs, with setup's pages gone. */
    fun finishSetup()

    /** Everything was reset: setup again, every page gone. */
    fun restart()

    /** The interface language changed: the pages follow by themselves, the tab names need reloading. */
    fun languageChanged()
}

/** A button in a page's navigation bar, or an item in a button's menu, as Swift shows it. */
class BarItem internal constructor(button: NativeBarButton) {
    val label = button.label

    /** An SF Symbol name; empty for a button that shows [label], such as Done. */
    val symbol = button.symbol
    val enabled = button.enabled
    val on = button.on
    val menu: List<BarItem> = button.menu.map(::BarItem)
    private var action = button.onClick

    fun press() = action()

    /** Takes the actions of [other], which looks the same and was made for what the screen shows now. */
    internal fun takeActions(other: BarItem) {
        action = other.action
        menu.indices.forEach { menu[it].takeActions(other.menu[it]) }
    }

    internal fun looksLike(other: BarItem): Boolean =
        label == other.label && symbol == other.symbol && enabled == other.enabled && on == other.on &&
            menu.size == other.menu.size && menu.indices.all { menu[it].looksLike(other.menu[it]) }
}

private var lastPageId = 0L

/**
 * One page of the app: a route drawn by the shared screens in its own view controller, with its own
 * view models, which [dispose] lets go once Swift has taken the page away. Its title and buttons go
 * to the native navigation bar.
 */
class Page internal constructor(
    internal val route: Any,
    private val pages: Pages,
    /** The page's place in a row of linked pages, and the page before it there. */
    private val linked: Int = linkedPlace(route, 0),
    private val before: Page? = null,
) {
    val id = ++lastPageId

    /** A task, shown over the tabs with a close button rather than pushed on a tab's stack. */
    val isTask = isTaskRoute(route)

    var title = ""
        private set

    /** The page has a back step of its own, such as closing a Settings folder, for its bar's back or close button. */
    var hasBack = false
        private set

    /**
     * The screen has a step to take before it may be left (unsaved changes, a lesson's practice): a
     * pushed page's back button then calls [goBack] instead of leaving the page.
     */
    var holdsBack = false
        private set
    private var backHolds = 0

    var buttons: List<BarItem> = emptyList()
        private set

    /** The page has a search field in its bar, which stays for as long as the page does. */
    val hasSearch = route == BrowseRoute || route == SearchRoute || route is WordsRoute || route == NotesRoute || route == SettingsRoute || route is LookUpRoute

    /** The placeholder of the page's search field in the bar. */
    var searchPrompt = ""
        private set

    /** What is in the page's search field. */
    var searchQuery = ""
        private set
    private var onQuery: ((String) -> Unit)? = null

    /** The one search over the whole app, which is opened to type in it. */
    val isSearch = route == SearchRoute
    private var searchAsked = false

    /** Whether the search field is to take the cursor: true once for each time the screen asks. */
    fun takeSearchAsk(): Boolean = searchAsked.also { searchAsked = false }

    internal fun focusSearch() {
        searchAsked = true
        onChange?.invoke()
    }

    /** The learner typed in the bar's search field. */
    fun typeInSearch(text: String) {
        if (text == searchQuery) return
        searchQuery = text
        onQuery?.invoke(text)
    }

    /** The screen's background colour as ARGB, for what SwiftUI draws around it; 0 until it is known. */
    var backgroundColor = 0
        private set

    internal fun background(argb: Int) {
        if (argb == backgroundColor) return
        backgroundColor = argb
        onChange?.invoke()
    }

    /** The colour, as ARGB, of a panel at the foot of the screen, for the strip under it; 0 when there is none. */
    var footColor = 0
        private set

    /** Where the phone bends in this page's view. It says where, and [Pages.halfOpen] whether it counts. */
    internal var fold by mutableStateOf<Fold?>(null)
        private set

    /**
     * Swift's: the phone bends [across] the page or down it, [at] points from the page's top or its
     * left edge. [whole] is the length it divides with the keyboard away, and [strip] is how much of
     * it the system wants clear, half of it on each side.
     */
    fun bends(across: Boolean, at: Double, whole: Double, strip: Double) {
        fold = Fold(across, at.dp, whole.dp, maxOf(FoldMargin, (strip / 2).dp))
    }

    /** Swift's: nothing bends in this page. */
    fun liesFlat() {
        fold = null
    }

    /** Swift's: called after [title], [hasBack], [holdsBack], [buttons], the search field, [backgroundColor] or [footColor] change. */
    var onChange: (() -> Unit)? = null

    private var backAction: (() -> Unit)? = null
    internal var reselectTick by mutableIntStateOf(0)
    internal val owner = PageOwner()
    internal val sheets = IosSheets(this)
    internal val alerts = IosAlerts(this)

    internal val navigator = object : Navigator {
        override fun open(route: Any) {
            if (route.isLinkedPage && route == this@Page.route) return
            val host = pages.host ?: return
            pages.stopMovingTiles()
            // SwiftUI can't show a task over a page that still shows a sheet, such as a word's,
            // so the task waits until the sheet has gone.
            if (isTaskRoute(route)) return closePresented { host.open(this@Page, Page(route, pages, linkedPlace(route, linked), this@Page)) }
            if (route.isLinkedPage && linked == MOST_LINKED) {
                host.replace(this@Page, Page(route, pages, linked, before))
            } else {
                host.open(this@Page, Page(route, pages, linkedPlace(route, linked), this@Page))
            }
        }

        override val linked = this@Page.linked

        override fun leaveLinks() {
            var page: Page? = this@Page
            while (page != null && page.linked > 0 && pages.host?.close(page) == true) page = page.before
        }

        override fun close(): Boolean = pages.host?.close(this@Page) ?: false

        override fun replace(route: Any) = pages.host?.replace(this@Page, Page(route, pages, before = before)) ?: Unit

        override fun showTab(index: Int) {
            if (pages.cardFirst(this@Page)) return
            leaveForGood()
            pages.host?.showTabStart(index)
        }

        override fun openSettings(folder: String) {
            if (pages.cardFirst(this@Page)) return
            leaveForGood()
            pages.settingsFolder = folder
            pages.settingsResetTick++
            pages.host?.showTabStart(tabRoutes.indexOf(SettingsRoute))
        }

        // The page about what moved is read once. Left under Today, it would be in the way there later
        // and keep the tour waiting.
        private fun leaveForGood() {
            if (route is MovedRoute && !route.again) pages.host?.close(this@Page)
        }

        override fun finishSetup() {
            pages.host?.finishSetup()
            // A backup opened too late in setup to start from it.
            pages.deliver()
        }

        override fun restart() {
            // A backup restored in setup brings its own section.
            pages.pickedLearnTab = null
            pages.host?.restart()
        }
    }

    /** The page's view controller, made the first time Swift asks for it. */
    val controller: UIViewController by lazy {
        pages.live += this
        ComposeUIViewController { pages.Content(this) }
    }

    /** What the bar's back or close button does: the page's own back step, or closing it. */
    fun goBack() {
        val action = backAction
        if (action != null) action() else navigator.close()
    }

    /** The page's tab was tapped while showing it: back to its top, as each tab does. */
    fun reselect() {
        reselectTick++
        pages.stopMovingTiles()
        if (route == SettingsRoute) {
            pages.settingsFolder = null
            pages.settingsResetTick++
        }
    }

    /** Closes the sheets and alerts over the page, as if the learner had closed each. [then] runs once the sheets are gone. */
    internal fun closePresented(then: () -> Unit = {}) {
        alerts.cancelAll()
        sheets.closeAll(then)
    }

    /** Lets go of the page's view models; Swift calls it once the page is gone for good. */
    fun dispose() {
        pages.live -= this
        owner.viewModelStore.clear()
        // A backup opened while the card or text was being written has waited for this.
        if (route.isForm) pages.deliver()
    }

    /** What the screen publishes for the navigation bar. */
    internal val bar = object : NativeBar {
        override fun title(title: String) {
            if (this@Page.title == title) return
            this@Page.title = title
            onChange?.invoke()
        }

        override fun back(onBack: (() -> Unit)?) {
            backAction = onBack
            if (hasBack == (onBack != null)) return
            hasBack = onBack != null
            onChange?.invoke()
        }

        override fun holdBack(held: Boolean) {
            backHolds += if (held) 1 else -1
            if (holdsBack == (backHolds > 0)) return
            holdsBack = backHolds > 0
            onChange?.invoke()
        }

        override fun buttons(buttons: List<NativeBarButton>) {
            val items = buttons.map(::BarItem)
            val shown = this@Page.buttons
            if (items.size == shown.size && items.indices.all { items[it].looksLike(shown[it]) }) {
                // Swift keeps the buttons it was given: they take the new actions, so a press and a
                // line of a menu always do what the screen does now.
                shown.indices.forEach { shown[it].takeActions(items[it]) }
            } else {
                this@Page.buttons = items
                onChange?.invoke()
            }
        }

        override fun foot(argb: Int?) {
            if ((argb ?: 0) == footColor) return
            footColor = argb ?: 0
            onChange?.invoke()
        }

        override fun search(search: BarSearch?) {
            onQuery = search?.onQuery
            // A field the screen takes away keeps its words; what is typed there then waits for it.
            val prompt = search?.prompt ?: searchPrompt
            val query = search?.query ?: searchQuery
            if (prompt == searchPrompt && query == searchQuery) return
            searchPrompt = prompt
            searchQuery = query
            onChange?.invoke()
        }

        override fun focusSearch() = this@Page.focusSearch()
    }
}

/** Holds a page's view models until the page is gone. */
internal class PageOwner : ViewModelStoreOwner {
    override val viewModelStore = ViewModelStore()
}

/** The tabs, in order, with the SF Symbol each shows. */
private val tabRoutes = listOf(TodayRoute, PhrasebookRoute, BrowseRoute, ProgressRoute, SettingsRoute)
private val tabLabels = listOf(Res.string.nav_today, Res.string.nav_phrasebook, Res.string.nav_browse, Res.string.nav_progress, Res.string.nav_settings)

/** Whether this is a page where a card, a text, or a list is written. Closed before it is saved, it stays as a draft. */
private val Any.isForm: Boolean get() = this is EditRoute || this is OwnTextRoute || this is WordListRoute

/** What the iPad's menu bar and the ⌘ keys offer: search, the five pages in the order of [tabRoutes], and the list of shortcuts. */
private val MENU_ACTIONS = listOf(
    ShortcutAction.Search,
    ShortcutAction.Today,
    ShortcutAction.Learn,
    ShortcutAction.Browse,
    ShortcutAction.Progress,
    ShortcutAction.Settings,
    ShortcutAction.Shortcuts,
)

/** A line of the iPad's menu bar: what it does, its name in the interface language, and the key pressed with ⌘. */
class MenuCommand internal constructor(val action: String, val label: String, val key: String)

/**
 * An action under the app's icon on the Home Screen: the place it opens (as [Pages.follow] takes
 * it), its name in the interface language and its SF Symbol.
 */
class QuickAction internal constructor(val place: String, val title: String, val symbol: String)

/**
 * The pages as Swift sees them: the tabs, setup, a page for each route, and the layer above them
 * all for the tour and the confetti.
 */
class Pages internal constructor(private val services: IosContainer) {
    internal var host: PageHost? = null
    private val scope = MainScope()
    /** The section of Learn picked since the app opened. Before that it is the stored one, which is still being read when this is made. */
    internal var pickedLearnTab by mutableStateOf<Int?>(null)
    internal var settingsResetTick by mutableIntStateOf(0)
    internal var settingsFolder by mutableStateOf<String?>(null)
    private val tilesMoving = mutableStateOf(false)
    private var fresh by mutableIntStateOf(0)

    /** One for all pages, so a note stays open beside them from page to page. */
    private val openNotes = OpenNotes(services)

    /** The pages whose view controllers exist and haven't been let go. */
    internal val live = mutableSetOf<Page>()

    internal val halfOpen = HalfOpen(scope)
    private var folds by mutableStateOf(false)

    /** Swift's: the phone has a hinge, whether it is open or closed. Settings then has a switch for it. */
    fun phoneFolds() {
        folds = true
    }

    /** Swift's: the phone stands half open [now], or it doesn't. One that does has a hinge, whether iOS has told of it or not. */
    fun phoneHalfOpen(now: Boolean) {
        if (now) folds = true
        halfOpen.says(now)
    }

    /** Swift's: the layer above the pages needs touches (the tour shows) or lets them through. */
    var onOverlayTouches: ((Boolean) -> Unit)? = null

    /**
     * Hands [show] the theme chosen in Settings, now and each time it changes: 0 to follow the
     * device, 1 for light, 2 for dark. The bars, sheets, menus and alerts are iOS's own and would
     * otherwise follow the device alone, dark words on a dark page with the app set to dark on a
     * light phone. Swift gives the app's windows that look.
     */
    fun whenThemeChanges(show: (Int) -> Unit) {
        scope.launch {
            services.settingsState.filterNotNull().map { it.theme }.distinctUntilChanged().collect { theme ->
                show(
                    when (theme) {
                        ThemeMode.System -> 0
                        ThemeMode.Light -> 1
                        ThemeMode.Dark -> 2
                    },
                )
            }
        }
    }

    init {
        scope.launch { snapshotFlow { IosLanguage.shown }.drop(1).collect { host?.languageChanged() } }
        // A new English spelling starts every page afresh, with new view models, as on Android and the desktop.
        IosLanguage.onFreshStart = {
            live.forEach { it.owner.viewModelStore.clear() }
            fresh++
        }
    }

    fun attach(host: PageHost) {
        this.host = host
    }

    val tabCount = tabRoutes.size

    /**
     * SF Symbols for the tabs, in order. Browse has the magnifying glass here, not the grid of the other
     * platforms: it is iOS's search tab, which iOS 26 shows apart from the others and without its name.
     */
    val tabSymbols = listOf("sun.max", "book", "magnifyingglass", "chart.line.uptrend.xyaxis", "gearshape")

    /** Index of the search tab, which iOS shows apart from the others. */
    val searchTab = tabRoutes.indexOf(BrowseRoute)

    /** The tabs from left to right: the tab bar keeps the search tab apart, at its end. */
    private val tabBarOrder = tabRoutes.indices.filter { it != searchTab } + searchTab

    /** The root page of tab [index]. */
    fun tab(index: Int) = Page(tabRoutes[index], this)

    /** The first page of setup. */
    fun setup() = Page(OnboardingRoute, this)

    /** Hands [done] the tab names in the interface language, then the words for Close and Back. */
    fun loadLabels(done: (List<String>) -> Unit) {
        scope.launch { done((tabLabels + Res.string.action_close + Res.string.action_back).map { getString(it) }) }
    }

    private var shortcutsShown by mutableStateOf(false)

    /**
     * Hands [done] the menu's name and its lines, named and keyed from the table the desktop's menus
     * and the list of shortcuts use.
     */
    fun loadCommands(done: (String, List<MenuCommand>) -> Unit) {
        scope.launch {
            val lines = MENU_ACTIONS.map { action ->
                val shortcut = AppShortcuts[action]
                MenuCommand(action.name, getString(shortcut.label), shortcut.keys.first { it.command }.name.lowercase())
            }
            done(getString(Res.string.desktop_menu_go), lines)
        }
    }

    /** Does what the menu bar's line named [action] says. */
    fun runCommand(action: String) {
        ShortcutAction.entries.firstOrNull { it.name == action }?.let { perform(it) }
    }

    /**
     * Another tab, or Settings with a backup, would close the task over the tabs. A card or text being
     * written there comes first: in [front] it is closed, with its draft kept, and under the search or another page it
     * comes back into view. False when nothing is in the way any more.
     */
    internal fun cardFirst(front: Page): Boolean {
        val host = host ?: return false
        if (front.route.isForm) {
            // Its close button keeps the draft, or goes back to the first step of a page that has two.
            front.goBack()
            if (host.front() === front) return true
        }
        // The newest first, since going back to one closes those over it.
        return live.toList().asReversed().any { it !== front && it.route.isForm && host.backTo(it) }
    }

    /** The pages and search wait for setup to be done; the list of shortcuts opens from anywhere. */
    private fun perform(action: ShortcutAction) {
        if (action == ShortcutAction.Shortcuts) {
            shortcutsShown = true
            return
        }
        val host = host ?: return
        val front = host.front() ?: return
        if (action == ShortcutAction.Search) {
            // It would open under the tour's card.
            if (!touring) openSearch(host, front)
            return
        }
        val tab = MENU_ACTIONS.indexOf(action) - 1
        if (tab !in tabRoutes.indices || cardFirst(front)) return
        front.closePresented()
        // The tour's card goes along to the tab asked for.
        if (touring) tourPage.intValue = tourPageAbout(tab, tourPage.intValue, tabBarOrder)
        // Asked for while it shows, Today keeps its tab, and Swift has nothing to say.
        stopMovingTiles()
        host.showTab(tab)
    }

    /** The search with the cursor in its field, over whatever is open, so that going back returns there. */
    private fun openSearch(host: PageHost, front: Page) {
        front.closePresented()
        if (front.isSearch) front.focusSearch() else {
            stopMovingTiles()
            host.open(front, Page(SearchRoute, this))
        }
    }

    /** The same shortcuts from a keyboard, for the keys the menu bar doesn't list, such as ⌘F beside ⌘K. */
    private fun commandKey(event: KeyEvent): Boolean {
        perform(AppShortcuts.match(event, MENU_ACTIONS) ?: return false)
        return true
    }

    /** Hands [done] the actions for the app's icon, the three Android has under its own. */
    fun loadQuickActions(done: (List<QuickAction>) -> Unit) {
        scope.launch {
            done(
                listOf(
                    QuickAction(PLACE_STUDY, getString(Res.string.shortcut_study_long), "rectangle.on.rectangle.angled"),
                    QuickAction(PLACE_LOOKUP, getString(Res.string.shortcut_lookup_long), "magnifyingglass"),
                    QuickAction(PLACE_GENDER, getString(Res.string.shortcut_gender_long), "questionmark.circle"),
                ),
            )
        }
    }

    private var started = false
    private var asked: Launch? = null
    private val openedBackup = OpenedBackup()

    /**
     * A backup that was opened and that the pages don't know of yet. Settings stays composed behind the
     * other tabs, so it would ask about the file over a half-written card as soon as it could see it.
     */
    private var waitingBackup: String? = null

    /**
     * Opens what was asked for from outside the app: a study session, the le or la drill or a search,
     * for [text] if there is some, or for the widget and a reminder only the app. Links (`ouilearn://study`, `ouilearn://gender`,
     * `ouilearn://lookup?q=chat`), the actions under the app's icon and the Shortcuts actions all come
     * here. Asked before the pages exist, it waits for them. Before setup is done there is nothing to
     * open, and only a text waits, as on Android.
     */
    fun follow(place: String, text: String?) {
        asked = when (place) {
            PLACE_TODAY -> Launch.Today
            PLACE_STUDY -> Launch.Study
            PLACE_GENDER -> Launch.Gender
            PLACE_LOOKUP -> Launch.lookUp(text)
            else -> return
        }
        deliver()
    }

    /**
     * A backup file opened from Files, Mail or AirDrop, which iOS copied to [path] in the app's
     * Inbox: Settings shows and asks before restoring it, as for a file picked there. Setup
     * starts from it instead. The copy of a file opened earlier is deleted.
     */
    fun openBackup(path: String) {
        val files = NSFileManager.defaultManager
        val folder = path.substringBeforeLast('/')
        if (folder.endsWith("/Inbox")) {
            files.contentsOfDirectoryAtPath(folder, null)?.filterIsInstance<String>().orEmpty()
                .map { "$folder/$it" }.filter { it != path }.forEach { files.removeItemAtPath(it, null) }
        }
        waitingBackup = path
        deliver()
    }

    private fun showBackup() {
        openedBackup.file = waitingBackup ?: return
        waitingBackup = null
    }

    internal fun deliver() {
        val host = host?.takeIf { started } ?: return
        val launch = asked
        asked = null
        val front = host.front()
        if (front == null) {
            launch?.waiting()?.let(services.waitingTexts::add)
            showBackup()
            return
        }
        if (waitingBackup != null || openedBackup.file != null) {
            // It waits until a half-written card or text is saved or closed.
            if (cardFirst(front)) return
            showBackup()
            front.closePresented()
            host.showTabStart(tabRoutes.indexOf(SettingsRoute))
            return
        }
        val route: Any = when (launch) {
            Launch.Today -> {
                if (front.route == TodayRoute) cameForToday = true
                return
            }
            is Launch.LookUp -> LookUpRoute(launch.text)
            Launch.Study -> StudyRoute()
            Launch.Gender -> GenderRoute
            is Launch.Received -> receivedRoute(launch.message, openNotes)
            Launch.Search -> {
                openSearch(host, front)
                return
            }
            else -> return
        }
        val there = front.route
        // Already there: a second study session or drill over the first would only be in the way.
        // A message is handed over beside its route, so a second one has the same.
        if ((there == route && launch !is Launch.Received) || (there is StudyRoute && route is StudyRoute) || (there is GenderDrillRoute && route == GenderRoute)) return
        front.closePresented {
            stopMovingTiles()
            if ((there is LookUpRoute && route is LookUpRoute) || (there is RoutineGetRoute && route is RoutineGetRoute)) host.replace(front, Page(route, this)) else host.open(front, Page(route, this))
        }
    }

    /** The widget or a reminder opened the app, so Today stays as it is until the learner comes back to it. */
    private var cameForToday = false

    /** The page about what moved has been opened, which can't always be saved. */
    private var movedOpened = false

    /** It is open, so the tour waits. */
    private var movedShows by mutableStateOf(false)

    /** What was shared before setup was done is open, so the tour waits until the learner is back on Today. */
    private var sharedShows by mutableStateOf(false)

    /** Setup is on the page after the first word, when the app already counts as set up. The tour waits for it too. */
    private var setupShows by mutableStateOf(false)

    /** Today is in front, where the app may say what the device doesn't let it do. */
    private var todayShows by mutableStateOf(false)

    /** Whether the tour stands over the pages, and the page of it that shows. */
    private var touring = false
    private val tourPage = mutableIntStateOf(0)

    /**
     * What opens by itself over Today, [page]: what was shared before setup was done, and then once, for
     * someone who knew the app before 2.0.0, what has moved. Both wait until they come to Today themselves.
     */
    @Composable
    private fun OverToday(page: Page) {
        val settings by services.settingsState.collectAsState()
        val waiting by services.waitingTexts.current.collectAsState()
        val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
        val shows = lifecycle.isAtLeast(Lifecycle.State.RESUMED)
        val waits = settings?.let { it.onboarded && !it.movedSeen } == true
        LaunchedEffect(shows, waits, waiting) {
            val host = host ?: return@LaunchedEffect
            if (settings?.movedSeen == true) movedOpened = false
            if (!shows || host.front() !== page) return@LaunchedEffect
            sharedShows = false
            if (asked != null || cameForToday) return@LaunchedEffect
            val next = waiting.firstOrNull()
            if (next != null) {
                // A backup that was opened comes first, and Settings asks about it.
                if (waitingBackup != null || openedBackup.file != null) return@LaunchedEffect
                sharedShows = true
                asked = Launch.of(next)
                deliver()
                services.waitingTexts.remove(next)
            } else if (waits && !movedOpened) {
                movedOpened = true
                stopMovingTiles()
                host.open(page, Page(MovedRoute(), this@Pages))
            }
        }
        if (shows) {
            DisposableEffect(Unit) {
                todayShows = true
                onDispose {
                    todayShows = false
                    cameForToday = false
                }
            }
        }
    }

    private var skipSetup = false

    /**
     * Starts on the tabs as if setup and the tour were done, for the screenshot tests in a debug
     * build; call before [whenReady].
     */
    fun skipSetupForScreenshots() {
        skipSetup = true
    }

    /** Hands [done] whether setup has been done, once the settings are read. */
    fun whenReady(done: (Boolean) -> Unit) {
        scope.launch {
            if (skipSetup) services.settings.update { it.copy(onboarded = true, tutorialSeen = true) }
            done(services.settingsState.filterNotNull().first { !skipSetup || it.onboarded }.onboarded)
            started = true
            deliver()
        }
    }

    /** The layer above every page: the confetti when the day's routine is done, the tour, and the list of shortcuts. */
    fun overlay(): UIViewController = ComposeUIViewController(configure = { opaque = false }) {
        Themed { settings ->
            RoutineCelebration()
            val waiting by services.waitingTexts.current.collectAsState()
            // The tour's end can take a while to save, or fail on a full device. This layer must let touches through meanwhile.
            var toured by remember { mutableStateOf(false) }
            LaunchedEffect(settings.tutorialSeen) { if (settings.tutorialSeen) toured = false }
            val tour = !toured && settings.onboarded && settings.movedSeen && !movedShows && !setupShows && !settings.tutorialSeen && waiting.isEmpty() && !sharedShows
            LaunchedEffect(tour) {
                touring = tour
                if (!tour) tourPage.intValue = 0
            }
            // A backup opened before the tour or during it waits until it is over. Its question would be hidden under the tour's card.
            val tourDue = !toured && settings.onboarded && settings.movedSeen && !settings.tutorialSeen
            LaunchedEffect(tourDue) {
                val waited = openedBackup.waits
                openedBackup.waits = tourDue
                if (waited && !tourDue && openedBackup.file != null) deliver()
            }
            LaunchedEffect(tour, shortcutsShown) { onOverlayTouches?.invoke(tour || shortcutsShown) }
            val nothingAsked = todayShows && settings.onboarded && settings.tutorialSeen && settings.movedSeen && !setupShows && waiting.isEmpty() && openedBackup.file == null
            StartNotices(settings, nothingAsked, openNotes)
            if (shortcutsShown) ShortcutSheet(onDismiss = { shortcutsShown = false })
            if (tour) {
                val scope = rememberCoroutineScope()
                TutorialDialog(
                    onDone = {
                        toured = true
                        scope.launch { services.settings.update { it.copy(tutorialSeen = true) } }
                    },
                    onShowTab = { host?.showTab(it) },
                    tabOrder = tabBarOrder,
                    swipesBetweenTabs = false,
                    at = tourPage,
                )
            }
        }
    }

    /** Today is left, or its tab was tapped again. Every tab's page stays as it is meanwhile, so Swift says when another one shows. */
    fun stopMovingTiles() {
        tilesMoving.value = false
    }

    @Composable
    private fun Themed(content: @Composable (Settings) -> Unit) {
        val settings by services.settingsState.collectAsState()
        val s = settings ?: return
        InterfaceLanguage(IosLanguage.shown) {
            OuiLearnTheme(s) {
                CompositionLocalProvider(LocalRegion provides s.region, LocalAppServices provides services) { content(s) }
            }
        }
    }

    @Composable
    internal fun Content(page: Page) {
        key(fresh) {
            PageContent(page)
        }
    }

    @Composable
    private fun PageContent(page: Page) {
        CompositionLocalProvider(LocalViewModelStoreOwner provides page.owner) {
            Themed { settings ->
                val keyHandlers = remember { KeyHandlers() }
                val pageKeys = remember { PageKeys() }
                val pageScope = rememberCoroutineScope()
                val animate = LocalAnimations.current
                val arrows = rememberArrowKeys(pageKeys, pageScope, animate)
                val kept = rememberKeptFocus()
                SideEffect { pageKeys.dispatch = { keyHandlers.handle(it) || commandKey(it) || pageKeys.handle(it, pageScope, animate) } }
                val focus = remember { FocusRequester() }
                var focused by remember { mutableStateOf(false) }
                // Keys reach the page's own shortcuts whenever nothing inside it has the focus.
                LaunchedEffect(focused) {
                    if (!focused) { val _ = runCatching { focus.requestFocus() } }
                }
                val background = MaterialTheme.colorScheme.background
                SideEffect { page.background(background.toArgb()) }
                val pinch = textSizePinch()
                val hinge = Hinge(folds, page.fold?.takeIf { halfOpen.stands })
                val textScale = LocalDensity.current.fontScale
                val fold = hinge.fold?.takeIf { settings.followFold && it.usable(textScale) }
                val place = remember { PagePlace() }
                BoxWithConstraints(
                    Modifier
                        .fillMaxSize()
                        .isPage(place)
                        .background(background)
                        // SwiftUI already keeps the page clear of the status bar, the bars and the home
                        // indicator, yet Compose is still told the window's insets: without this a
                        // screen that pads for them leaves the space twice.
                        .consumeWindowInsets(WindowInsets.systemBars.union(WindowInsets.displayCutout))
                        .then(pinch.modifier)
                        .then(pageKeys.watch)
                        .then(pageKeys.modifier)
                        .onKeyEvent { pageKeys.dispatch(it) || arrows.handle(it) }
                        .onFocusChanged {
                            focused = it.hasFocus
                            pageKeys.idle = it.isFocused
                        }
                        .focusRequester(focus)
                        .focusable(),
                ) {
                    val wide = settings.wideLayout && maxWidth.value >= WIDE_SCREEN_DP
                    CompositionLocalProvider(
                        LocalNativeBar provides page.bar,
                        LocalNativeSheets provides page.sheets,
                        LocalNativeAlerts provides page.alerts,
                        LocalTabReselect provides page.reselectTick,
                        LocalWideLayout provides wide,
                        LocalHinge provides hinge,
                        LocalFold provides fold,
                        LocalPagePlace provides place,
                        LocalKeyHandlers provides keyHandlers,
                        LocalPageKeys provides pageKeys,
                        LocalShowShortcuts provides (hasHardwareKeyboard() && settings.keyHints),
                        LocalOpenedBackup provides openedBackup,
                        LocalOpenNotes provides openNotes,
                    ) {
                        ArrowKeysPage(kept, pageKeys) { PageColumn(pageMaxWidth(page.route, wide) ?: Dp.Unspecified) { Route(page) } }
                    }
                    TextSizePopup(pinch.changes, settings.uiTextScale, pinch.step)
                }
            }
        }
    }

    @Composable
    private fun Route(page: Page) {
        if (page.route == TodayRoute) OverToday(page)
        if (page.route is MovedRoute) {
            DisposableEffect(Unit) {
                movedShows = true
                onDispose { movedShows = false }
            }
        }
        if (page.route == OnboardingRoute) {
            DisposableEffect(Unit) {
                setupShows = true
                onDispose { setupShows = false }
            }
        }
        // Only Learn follows the settings here, or every page would compose again with each of them.
        val shown = if (page.route == PhrasebookRoute) pickedLearnTab ?: learnTab(services.settingsState.collectAsState().value) else 0
        val pickLearnTab = { tab: Int ->
            pickedLearnTab = tab
            services.keepLearnTab(tab)
        }
        val tabs = TabState(shown, pickLearnTab, settingsResetTick, settingsFolder, tilesMoving = tilesMoving)
        RouteScreen(page.route, page.navigator, tabs)
    }

    private companion object {
        const val PLACE_TODAY = "today"
        const val PLACE_STUDY = "study"
        const val PLACE_GENDER = "gender"
        const val PLACE_LOOKUP = "lookup"
    }
}
