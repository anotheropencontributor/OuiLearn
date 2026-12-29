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

package app.ouilearn.desktop

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.SwingWindow
import androidx.compose.ui.awt.awtEventOrNull
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyShortcut
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerKeyboardModifiers
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isMetaPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.ApplicationScope
import androidx.compose.ui.window.FrameWindowScope
import androidx.compose.ui.window.MenuBar
import androidx.compose.ui.window.MenuScope
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.WindowState
import androidx.compose.ui.window.isTraySupported
import androidx.compose.ui.window.rememberWindowState
import app.ouilearn.data.FileKeyValueStore
import app.ouilearn.data.KeyValueStore
import app.ouilearn.data.Settings
import app.ouilearn.ui.Launch
import app.ouilearn.ui.LocalWindowTitle
import app.ouilearn.ui.components.AppShortcuts
import app.ouilearn.ui.components.ConfirmDialog
import app.ouilearn.ui.components.Shortcut
import app.ouilearn.ui.components.ShortcutAction
import app.ouilearn.ui.platform.AutoBackupResult
import app.ouilearn.ui.platform.LocalOpenedBackup
import app.ouilearn.ui.platform.autoBackupResult
import app.ouilearn.ui.platform.deviceInDarkTheme
import app.ouilearn.ui.theme.LARGEST_PAGES
import app.ouilearn.ui.theme.colorScheme
import app.ouilearn.ui.theme.isDark
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.about_title
import app.ouilearn.ui.res.action_cancel
import app.ouilearn.ui.res.action_close
import app.ouilearn.ui.res.action_discard
import app.ouilearn.ui.res.auto_backup_failed
import app.ouilearn.ui.res.auto_backup_kept
import app.ouilearn.ui.res.auto_backup_now
import app.ouilearn.ui.res.backup_exported
import app.ouilearn.ui.res.backup_incomplete
import app.ouilearn.ui.res.desktop_already_open
import app.ouilearn.ui.res.desktop_already_open_mac
import app.ouilearn.ui.res.desktop_close_to_tray
import app.ouilearn.ui.res.desktop_menu_file
import app.ouilearn.ui.res.desktop_menu_go
import app.ouilearn.ui.res.desktop_menu_help
import app.ouilearn.ui.res.desktop_menu_view
import app.ouilearn.ui.res.desktop_menu_window
import app.ouilearn.ui.res.desktop_open
import app.ouilearn.ui.res.desktop_show_in_tray
import app.ouilearn.ui.res.desktop_still_running
import app.ouilearn.ui.res.desktop_unsaved
import app.ouilearn.ui.res.edit_discard_title
import app.ouilearn.ui.res.settings_replay_tour
import app.ouilearn.ui.res.desktop_study_now
import app.ouilearn.ui.res.desktop_quit
import app.ouilearn.ui.res.desktop_zoom
import app.ouilearn.ui.res.sidebar_search
import java.awt.AWTEvent
import java.awt.Container
import java.awt.Desktop
import java.awt.Frame
import java.awt.GraphicsEnvironment
import java.awt.KeyboardFocusManager
import java.awt.MenuItem
import java.awt.PopupMenu
import java.awt.Rectangle
import java.awt.Taskbar
import java.awt.Toolkit
import java.awt.Window as AwtWindow
import java.awt.event.AWTEventListener
import java.awt.event.KeyEvent
import java.awt.event.MouseEvent
import java.awt.event.MouseWheelEvent
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import javax.swing.JMenuBar
import javax.swing.SwingUtilities
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.skiko.SkiaLayer
import app.ouilearn.ui.components.InterfaceLanguage
import app.ouilearn.ui.components.ScrollZoom
import app.ouilearn.ui.components.steppedTextScale

private val mac = System.getProperty("os.name").orEmpty().startsWith("Mac")
private val linux = System.getProperty("os.name").orEmpty().startsWith("Linux")
private val gnome = linux && "GNOME" in System.getenv("XDG_CURRENT_DESKTOP").orEmpty()

/** The place of Settings among the tabs. */
private const val SETTINGS_TAB = 4

/** How long a window takes to leave full screen or to be restored, in milliseconds. A Mac slides it back. */
private val CHANGING_PLACEMENT = if (mac) 1000L else 300L

/** By when the first page is drawn at the window's full size, in milliseconds from its first frame. */
private const val UNTIL_DRAWN = 1000L

/** How long to wait between looks for a Linux desktop's tray, which may still be starting itself. */
private val TRAY_CHECKS_MS = listOf(0L, 2_000L, 4_000L, 8_000L, 16_000L, 32_000L, 64_000L)

/**
 * OuiLearn's window: the shared screens under the system's own title bar, with a menu bar and the
 * window's size and place kept between runs. On Linux and Windows a tray icon (on unless turned
 * off) keeps the app and its reminders running while the window is minimised, and also while it is
 * closed if the learner chooses that; otherwise closing the window quits.
 */
@Composable
fun ApplicationScope.OuiLearnWindow(app: DesktopApp) {
    // A backup chosen in place of a damaged database is asked about in Settings.
    var pending by remember { mutableStateOf<Launch?>(if (app.openedBackup.file != null) Launch.Page(SETTINGS_TAB) else null) }
    var visible by remember { mutableStateOf(true) }
    // Tray icons are for Linux and Windows; macOS apps keep to the Dock. On Linux, Java knows only the
    // older kind of tray, so the kind OuiLearn's own icon uses is looked for as well. An app that opens as
    // the learner logs in can be there before the panel, and without the icon it couldn't stay for its reminders.
    var trayAvailable by remember { mutableStateOf(!mac && isTraySupported) }
    var trayWanted by remember { mutableStateOf(app.tray) }
    val trayOn by remember { derivedStateOf { trayWanted && trayAvailable } }
    LaunchedEffect(Unit) {
        if (!linux) return@LaunchedEffect
        for (wait in TRAY_CHECKS_MS) {
            delay(wait)
            if (trayAvailable) break
            trayAvailable = withContext(Dispatchers.IO) { StatusNotifierTray.hostRuns() }
        }
    }
    var closeToTray by remember { mutableStateOf(app.closeToTray) }
    var raise by remember { mutableStateOf(0) }
    var title by remember { mutableStateOf("OuiLearn") }
    val setTitle = remember { { page: String -> title = page } }
    val place = remember { openingPlace(app.prefs) }
    val state = rememberPlace(place)
    var sized by remember { mutableStateOf(app.sizeKept) }
    LaunchedEffect(Unit) {
        if (!sized) app.keepTextSize(place.pageRoom(screens(), LinuxScale.rest))
        sized = true
    }
    val scope = rememberCoroutineScope()

    fun show() {
        visible = true
        state.isMinimized = false
        raise++
    }

    fun open(launch: Launch) {
        show()
        pending = launch
    }

    // How the window was when it went to the tray, until it is back.
    var hidden by remember { mutableStateOf<WindowPlacement?>(null) }

    fun hideToTray() {
        hidden = state.placement
        visible = false
        if (!app.toldAboutTray) {
            app.toldAboutTray = true
            scope.launch { app.notifier.show("OuiLearn", getString(Res.string.desktop_still_running)) }
        }
    }

    // Whether the learner is asked about what they were writing before the app closes, when no draft of it could be kept.
    var asksToClose by remember { mutableStateOf(false) }
    val quitKey = remember { QuitKey() }

    fun quit() {
        if (!app.container.forms.saveNow()) {
            show()
            asksToClose = true
        } else {
            exitApplication()
        }
    }

    fun close() {
        if (trayOn && closeToTray) hideToTray() else quit()
    }

    // Counted so the screens can show the new size each time it changes from the menu, a key or a zoom.
    var textSizeChanges by remember { mutableIntStateOf(0) }

    fun textSize(steps: Int) {
        app.container.stepTextSize(steps)
        textSizeChanges++
    }

    // Behind another window a card can still be read, but not in the taskbar or the tray.
    LaunchedEffect(Unit) {
        snapshotFlow { visible && !state.isMinimized }.collect { seen ->
            if (seen) app.container.answerClock.goOn() else app.container.answerClock.stop()
        }
    }

    // A click on a reminder brings the window back, from the tray or the taskbar.
    DisposableEffect(app.notifier) {
        app.notifier.onClick = ::show
        onDispose { app.notifier.onClick = {} }
    }

    // OuiLearn opened a second time asks this copy to show itself, from the tray if it is there.
    LaunchedEffect(Unit) {
        while (true) {
            if (withContext(Dispatchers.IO) { SingleInstance.showRequested(app.folder) }) show()
            delay(500)
        }
    }

    // macOS puts About, Settings and Quit in the app's own menu; they open the same screens here,
    // and Quit closes the app the same way as from the File menu elsewhere.
    LaunchedEffect(Unit) {
        if (!Desktop.isDesktopSupported()) return@LaunchedEffect
        val desktop = Desktop.getDesktop()
        if (desktop.isSupported(Desktop.Action.APP_ABOUT)) desktop.setAboutHandler { open(Launch.About) }
        if (desktop.isSupported(Desktop.Action.APP_PREFERENCES)) desktop.setPreferencesHandler { open(Launch.Page(SETTINGS_TAB)) }
        if (desktop.isSupported(Desktop.Action.APP_QUIT_HANDLER)) {
            // Only the key is answered with a question. Otherwise macOS waits for the app to end, and
            // cancelQuit would call off the log-out, restart or shutdown that asked for it. Quit in the
            // menu and in the Dock can't be told from those.
            desktop.setQuitHandler { _, response ->
                if (quitKey.asked() && !app.container.forms.saveNow()) {
                    response.cancelQuit()
                    quit()
                } else {
                    exitApplication()
                }
            }
        }
    }

    // Java's menus take their colours as they are made, so these come before the window.
    val settings by app.container.settingsState.collectAsState()
    val systemDark = deviceInDarkTheme()
    val colours = remember(settings, systemDark) { (settings ?: Settings()).let { colorScheme(it, isDark(it, systemDark), dynamic = null) } }
    if (!mac) remember(colours) { MenuLook.apply(colours, LinuxScale.rest) }

    // The menus and the tray's menu change language with the screens.
    InterfaceLanguage(app.languages.shown) {
        if (trayOn) {
            AppTray(
                notifier = app.notifier,
                entries = listOf(
                    TrayEntry(stringResource(Res.string.desktop_open), ::show),
                    TrayEntry(stringResource(Res.string.desktop_study_now)) { open(Launch.Study) },
                    TrayEntry(stringResource(Res.string.sidebar_search)) { open(Launch.Find) },
                    TrayEntry(null),
                    TrayEntry(stringResource(Res.string.desktop_quit), ::quit),
                ),
                onOpen = ::show,
            )
        }

        if (mac) DockMenu(onStudy = { open(Launch.Study) }, onSearch = { open(Launch.Find) })

        AppWindow(
            ground = colours.background,
            onCloseRequest = ::close,
            state = state,
            visible = visible,
            title = title,
        ) {
            WindowIcon()
            LaunchedEffect(Unit) { window.minimumSize = WindowPlace.smallest(screens(), LinuxScale.rest) }
            LaunchedEffect(visible, raise) {
                if (!visible) return@LaunchedEffect
                window.toFront()
                val was = hidden ?: return@LaunchedEffect
                // Minimised and hidden at once, a window on Linux can come back still minimised, or smaller
                // than the maximised one it was. The system only listens once the window is there.
                delay(CHANGING_PLACEMENT)
                if (linux) window.extendedState = window.extendedState and Frame.ICONIFIED.inv()
                state.placement = was
                hidden = null
            }
            if (!mac) {
                LaunchedEffect(colours) { window.jMenuBar?.let(SwingUtilities::updateComponentTreeUI) }
            }
            // The mouse's back button goes back, as in a browser.
            DisposableEffect(window) {
                val listener = AWTEventListener { event ->
                    if (event !is MouseEvent || event.id != MouseEvent.MOUSE_RELEASED || !isBackButton(event.button)) return@AWTEventListener
                    val clicked = event.component as? AwtWindow ?: SwingUtilities.getWindowAncestor(event.component)
                    if (clicked != null && (clicked == window || clicked.owner == window)) backAsEsc(clicked)
                }
                Toolkit.getDefaultToolkit().addAWTEventListener(listener, AWTEvent.MOUSE_EVENT_MASK)
                onDispose { Toolkit.getDefaultToolkit().removeAWTEventListener(listener) }
            }
            DisposableEffect(window) {
                val keys = WindowKeys(linux, mac, quitKey, ::textSize)
                val manager = KeyboardFocusManager.getCurrentKeyboardFocusManager()
                manager.addKeyEventDispatcher(keys)
                onDispose { manager.removeKeyEventDispatcher(keys) }
            }
            // Back from the computer's settings, the app asks at once what may have changed there.
            DisposableEffect(window) {
                val listener = object : WindowAdapter() {
                    override fun windowActivated(event: WindowEvent) = app.cameToFront()
                }
                window.addWindowListener(listener)
                onDispose { window.removeWindowListener(listener) }
            }
            // A trackpad's pinch, which a Mac gives to the window and not to Compose.
            if (mac) {
                DisposableEffect(window) {
                    val stop = listenForPinch(window.rootPane, ::textSize)
                    onDispose { stop?.invoke() }
                }
            }
            // With the tray icon, minimising hides the window there instead of in the taskbar.
            LaunchedEffect(state) {
                snapshotFlow { state.isMinimized }.collect { minimized ->
                    if (minimized && trayOn) {
                        // On its way back it can still count as minimised for a moment.
                        if (hidden == null) hideToTray()
                        state.isMinimized = false
                    }
                }
            }
            LaunchedEffect(state) {
                val opened = OpenedWindow(place).takeIf { linux }
                snapshotFlow { Triple(state.placement, state.position, state.size) }.collectLatest {
                    delay(500)
                    if (opened?.putRight(state, place) != true && !state.widened()) savePlace(app, state)
                }
            }
            AppMenu(
                app = app,
                state = state,
                trayAvailable = trayAvailable,
                trayOn = trayOn,
                onTray = { on ->
                    trayWanted = on
                    app.tray = on
                },
                closeToTray = closeToTray,
                onCloseToTray = { on ->
                    closeToTray = on
                    app.closeToTray = on
                },
                open = ::open,
                onTextSize = ::textSize,
                onBack = { backAsEsc(window) },
                onClose = ::close,
                onQuit = ::quit,
            )
            CompositionLocalProvider(LocalWindowTitle provides setTitle, LocalOpenedBackup provides app.openedBackup) {
                AtFullScale {
                    Box(Modifier.fillMaxSize().scrollZoom(::textSize)) {
                        if (sized) Screens(app, pending, onLaunchHandled = { pending = null }, textSizeChanges = textSizeChanges, zooms = true) {
                            if (asksToClose) CloseQuestion(onClose = ::exitApplication, onCancel = { asksToClose = false })
                        }
                    }
                }
            }
        }
    }
}

/** Draws [content] as big as the desktop asks for, where Java alone draws it smaller ([LinuxScale]). */
@Composable
private fun AtFullScale(content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val rest = LinuxScale.rest
    if (rest == 1f) content() else CompositionLocalProvider(LocalDensity provides Density(density.density * rest, density.fontScale), content = content)
}

/** Asks before the app closes with something on a page that isn't saved, and whose draft couldn't be kept either, on a full disk say. */
@Composable
internal fun CloseQuestion(onClose: () -> Unit, onCancel: () -> Unit) = ConfirmDialog(
    title = stringResource(Res.string.edit_discard_title),
    text = stringResource(Res.string.desktop_unsaved),
    confirm = stringResource(Res.string.action_discard),
    cancel = stringResource(Res.string.action_cancel),
    onConfirm = onClose,
    onCancel = onCancel,
    destructive = true,
)

/**
 * A [Window] in the colour of its pages, [ground], from the moment it opens. Java would leave it grey, and
 * black in part on Linux, until the first page is drawn.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun AppWindow(
    ground: Color,
    onCloseRequest: () -> Unit,
    state: WindowState,
    title: String,
    visible: Boolean = true,
    resizable: Boolean = true,
    content: @Composable FrameWindowScope.() -> Unit,
) {
    val linuxCanvas = remember { LinuxCanvas.opened }
    SwingWindow(
        onCloseRequest = onCloseRequest,
        state = state,
        visible = visible,
        title = title,
        resizable = resizable,
        init = {
            it.colourAs(ground, opening = true)
            // Before the first frame, since the time of the animations must not go back.
            steadyAnimations(it)
        },
    ) {
        LaunchedEffect(ground) { window.colourAs(ground, opening = false) }
        if (linuxCanvas != null) {
            // It is empty again each time it comes back, from the taskbar or the tray.
            val shows = visible && !state.isMinimized
            LaunchedEffect(shows, ground) {
                if (shows) {
                    withFrameNanos {}
                    delay(UNTIL_DRAWN)
                    linuxCanvas.kept(window)
                } else {
                    linuxCanvas.clearedWith(window, ground)
                }
            }
        }
        content()
    }
}

/**
 * Gives the window and everything Java has in it [ground] as its background, except the menus, which have
 * their own ([MenuLook]). What Skia draws on only gets it as the window opens, since a change clears it.
 */
internal fun Container.colourAs(ground: Color, opening: Boolean) {
    if (this is SkiaLayer && !opening) return
    background = java.awt.Color(ground.toArgb())
    for (part in components) if (part is Container && part !is JMenuBar) part.colourAs(ground, opening)
}

/** A window's state at [place]. */
@Composable
private fun rememberPlace(place: WindowPlace): WindowState = rememberWindowState(
    placement = if (place.maximized) WindowPlacement.Maximized else WindowPlacement.Floating,
    position = if (place.x != null && place.y != null) WindowPosition(place.x.dp, place.y.dp) else WindowPosition(Alignment.Center),
    size = DpSize(place.width.dp, place.height.dp),
)

/** Gives the window what it asked for when it opened at [place], once; false when it already has it. */
private fun OpenedWindow.putRight(state: WindowState, place: WindowPlace): Boolean {
    if (state.placement == WindowPlacement.Fullscreen) return false
    if (maximizeAgain(state.placement == WindowPlacement.Maximized)) {
        state.placement = WindowPlacement.Maximized
        return true
    }
    if (state.placement != WindowPlacement.Floating) return false
    if (!resizeAgain(state.size.width.value.roundToInt(), state.size.height.value.roundToInt())) return false
    state.size = DpSize(place.width.dp, place.height.dp)
    return true
}

/**
 * Widens a window that was drawn in to less than a phone's width, where the last tab no longer fits; false
 * when it is wide enough. Java hands Windows the smallest size in the screen's own dots, so at 200% a
 * window can be made half as wide as it was told.
 */
private fun WindowState.widened(): Boolean {
    if (placement != WindowPlacement.Floating || size.width >= WindowPlace.PHONE_WIDTH.dp) return false
    size = size.copy(width = WindowPlace.PHONE_WIDTH.dp)
    return true
}

@Composable
private fun FrameWindowScope.AppMenu(
    app: DesktopApp,
    state: WindowState,
    trayAvailable: Boolean,
    trayOn: Boolean,
    onTray: (Boolean) -> Unit,
    closeToTray: Boolean,
    onCloseToTray: (Boolean) -> Unit,
    open: (Launch) -> Unit,
    onTextSize: (Int) -> Unit,
    onBack: () -> Unit,
    onClose: () -> Unit,
    onQuit: () -> Unit,
) {
    val container = app.container
    val settings by container.settingsState.collectAsState()
    val scope = rememberCoroutineScope()
    val keys = Mnemonics()

    fun backUp() = scope.launch {
        val message = when (container.autoBackupResult()) {
            AutoBackupResult.Saved -> Res.string.backup_exported
            AutoBackupResult.Incomplete -> Res.string.backup_incomplete
            AutoBackupResult.Kept -> Res.string.auto_backup_kept
            AutoBackupResult.Failed -> Res.string.auto_backup_failed
        }
        app.notifier.show("OuiLearn", getString(message))
    }

    MenuBar {
        val file = stringResource(Res.string.desktop_menu_file)
        Menu(file, mnemonic = keys.next(file)) {
            Item(ShortcutAction.StudyNow) { open(Launch.Study) }
            Item(
                stringResource(Res.string.auto_backup_now),
                enabled = settings?.autoBackupFolder?.isNotEmpty() == true,
                onClick = { backUp() },
            )
            Separator()
            Item(ShortcutAction.CloseWindow, onClose)
            if (!mac) Item(ShortcutAction.Quit, onQuit)
        }
        val view = stringResource(Res.string.desktop_menu_view)
        Menu(view, mnemonic = keys.next(view)) {
            Item(ShortcutAction.TextBigger) { onTextSize(1) }
            Item(ShortcutAction.TextSmaller) { onTextSize(-1) }
            Item(ShortcutAction.TextDefault) { onTextSize(0) }
            Separator()
            val fullScreen = AppShortcuts[ShortcutAction.FullScreen]
            // Leaving full screen goes back to the window it came from: maximised, or its size and place,
            // which Linux window managers don't all give back. Null when it wasn't this item that began it,
            // but a Mac's green button for one.
            var before by remember { mutableStateOf<WindowState?>(null) }
            var changing by remember { mutableStateOf<Job?>(null) }

            /** Makes the window an ordinary one, and then does [next]: the system ignores it while the window still changes. */
            fun floatThen(next: () -> Unit) {
                state.placement = WindowPlacement.Floating
                changing = scope.launch {
                    delay(CHANGING_PLACEMENT)
                    next()
                }
            }
            CheckboxItem(
                stringResource(fullScreen.label),
                checked = state.placement == WindowPlacement.Fullscreen,
                shortcut = fullScreen.menuKey(),
                onCheckedChange = { on ->
                    // Pressed again before the window has settled, it still came from the same one.
                    if (on && changing?.isActive != true) before = WindowState().also { it.take(state) }
                    changing?.cancel()
                    when {
                        !on -> floatThen {
                            before?.let(state::take)
                            before = null
                        }
                        // GNOME's window manager doesn't let a window out of full screen that went there maximised.
                        gnome && state.placement == WindowPlacement.Maximized -> floatThen { state.placement = WindowPlacement.Fullscreen }
                        else -> state.placement = WindowPlacement.Fullscreen
                    }
                },
            )
            if (trayAvailable) {
                CheckboxItem(stringResource(Res.string.desktop_show_in_tray), checked = trayOn, onCheckedChange = onTray)
                CheckboxItem(
                    stringResource(Res.string.desktop_close_to_tray),
                    checked = trayOn && closeToTray,
                    enabled = trayOn,
                    onCheckedChange = onCloseToTray,
                )
            }
        }
        val go = stringResource(Res.string.desktop_menu_go)
        Menu(go, mnemonic = keys.next(go)) {
            Item(ShortcutAction.Back, onBack)
            Separator()
            val pages = listOf(ShortcutAction.Today, ShortcutAction.Learn, ShortcutAction.Browse, ShortcutAction.Progress, ShortcutAction.Settings)
            pages.forEachIndexed { i, page -> Item(page) { open(Launch.Page(i)) } }
            Separator()
            Item(ShortcutAction.Search) { open(Launch.Find) }
        }
        // Java gives a Mac's menu bar no Window menu, which Mac apps have even with a single window.
        if (mac) {
            Menu(stringResource(Res.string.desktop_menu_window)) {
                Item(ShortcutAction.Minimize) { state.isMinimized = true }
                Item(
                    stringResource(Res.string.desktop_zoom),
                    enabled = state.placement != WindowPlacement.Fullscreen,
                    onClick = { state.placement = if (state.placement == WindowPlacement.Maximized) WindowPlacement.Floating else WindowPlacement.Maximized },
                )
            }
        }
        val help = stringResource(Res.string.desktop_menu_help)
        Menu(help, mnemonic = keys.next(help)) {
            Item(ShortcutAction.Shortcuts) { open(Launch.Shortcuts) }
            Item(stringResource(Res.string.settings_replay_tour), onClick = {
                container.scope.launch { container.settings.update { it.copy(tutorialSeen = false) } }
                open(Launch.Page(0))
            })
            if (!mac) Item(stringResource(Res.string.about_title), onClick = { open(Launch.About) })
        }
    }
}

/**
 * Takes the place and size of [other]; a maximised window keeps its own for when it is restored. A Mac
 * and Windows give them back by themselves.
 */
private fun WindowState.take(other: WindowState) {
    if (linux && other.placement == WindowPlacement.Floating) {
        position = other.position
        size = other.size
    }
    placement = other.placement
}

/**
 * A menu item named and keyed from the app's shortcut table, which the list of shortcuts (Help, or
 * Ctrl /) shows too, so the menu and the list always agree.
 */
@Composable
private fun MenuScope.Item(action: ShortcutAction, onClick: () -> Unit) {
    val shortcut = AppShortcuts[action]
    Item(stringResource(shortcut.label), shortcut = shortcut.menuKey(), onClick = onClick)
}

/** Shown where the app would be while there is a [StartProblem], until [onOpened]. */
@Composable
fun ApplicationScope.StartProblemWindow(start: DesktopStart, onOpened: (DesktopApp) -> Unit) {
    val prefs = remember { FileKeyValueStore(File(start.folder, "desktop.json").path) }
    var raise by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            if (withContext(Dispatchers.IO) { SingleInstance.showRequested(start.folder) }) raise++
            delay(500)
        }
    }
    val state = rememberPlace(remember { openingPlace(prefs) })
    AppWindow(plainColours().background, onCloseRequest = ::exitApplication, state = state, title = "OuiLearn") {
        WindowIcon()
        LaunchedEffect(Unit) { window.minimumSize = WindowPlace.smallest(screens(), LinuxScale.rest) }
        LaunchedEffect(raise) {
            state.isMinimized = false
            window.toFront()
        }
        AtFullScale { StartProblemPage(start, onOpened) }
    }
}

/** The colours of the windows that open without the learner's settings. */
@Composable
internal fun plainColours() = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()

/** Shown instead of the app when another copy already has the data open. */
@Composable
fun ApplicationScope.AlreadyOpenWindow() {
    AppWindow(
        ground = plainColours().background,
        onCloseRequest = ::exitApplication,
        state = rememberWindowState(size = DpSize(460.dp, 200.dp) * LinuxScale.rest, position = WindowPosition(Alignment.Center)),
        title = "OuiLearn",
        resizable = false,
    ) {
        WindowIcon()
        AtFullScale {
            MaterialTheme(colorScheme = plainColours()) {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                        Text(stringResource(if (mac) Res.string.desktop_already_open_mac else Res.string.desktop_already_open), style = MaterialTheme.typography.bodyLarge)
                        Button(onClick = ::exitApplication) { Text(stringResource(Res.string.action_close)) }
                    }
                }
            }
        }
    }
}

/**
 * The key a menu item shows and answers to: the shortcut's first key on this system, leaving out Esc,
 * which closes dialogs and panels before it goes back and must reach the screens first.
 */
internal fun Shortcut.menuKey(): KeyShortcut? = keys.firstOrNull { it.key != Key.Escape }?.let {
    KeyShortcut(it.key, ctrl = (it.command && !mac) || it.control, meta = it.command && mac, alt = it.alt)
}

/**
 * Whether a mouse button is the back button (the thumb button nearer the wrist). Java numbers it 4 on
 * Windows and macOS. On Linux, X11 numbers it 8 and Java reports it as 6, since it gives 4 and 5 to
 * sideways scrolling.
 */
internal fun isBackButton(button: Int, os: String = System.getProperty("os.name").orEmpty()): Boolean =
    if (os.startsWith("Windows") || os.startsWith("Mac")) button == 4 else button == 6

/** Makes the pages [steps] sizes bigger, or smaller below zero; zero is the default size again. */
private fun DesktopContainer.stepTextSize(steps: Int) = scope.launch {
    settings.update { it.copy(uiTextScale = steppedTextScale(it.uiTextScale, steps, LARGEST_PAGES)) }
}

/**
 * Ctrl and scrolling changes the text's size, as in a browser, and the page stays where it is.
 * Windows hands a pinch on a touchpad to the app the same way, so that zooms too. A Mac keeps Ctrl
 * and scrolling for the system's own zoom of the whole screen, so there it is Cmd and scrolling.
 */
private fun Modifier.scrollZoom(onSteps: (Int) -> Unit): Modifier = pointerInput(Unit) {
    val zoom = ScrollZoom()
    val macZoom = MacScrollZoom()
    awaitPointerEventScope {
        while (true) {
            // Before the page under the pointer scrolls with it.
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (event.type != PointerEventType.Scroll || !event.keyboardModifiers.zooms()) continue
            val change = event.changes.firstOrNull() ?: continue
            val steps = if (mac) {
                // Sideways scrolling, which a trackpad sends with the rest, leaves the size alone.
                val lines = when {
                    change.scrollDelta.y == 0f -> 0
                    else -> (event.awtEventOrNull as? MouseWheelEvent)?.wheelRotation ?: change.scrollDelta.y.sign.toInt()
                }
                macZoom.steps(lines, change.uptimeMillis)
            } else {
                zoom.steps(change.scrollDelta.y, change.uptimeMillis)
            }
            event.changes.forEach { it.consume() }
            if (steps != 0) onSteps(steps)
        }
    }
}

/** Whether these keys held while scrolling zoom: Cmd alone on a Mac, Ctrl elsewhere. */
private fun PointerKeyboardModifiers.zooms(): Boolean = if (mac) isMetaPressed && !isCtrlPressed else isCtrlPressed

/**
 * Goes back the way Esc does, by giving [window] an Esc press: a dialog, a panel or the question
 * before leaving a lesson half done each handles it first, exactly as with the key.
 */
private fun backAsEsc(window: AwtWindow) {
    val target = window.mostRecentFocusOwner ?: window
    val now = System.currentTimeMillis()
    target.dispatchEvent(KeyEvent(target, KeyEvent.KEY_PRESSED, now, 0, KeyEvent.VK_ESCAPE, KeyEvent.CHAR_UNDEFINED))
    target.dispatchEvent(KeyEvent(target, KeyEvent.KEY_RELEASED, now, 0, KeyEvent.VK_ESCAPE, KeyEvent.CHAR_UNDEFINED))
}

/** Keyboard letters for the menus (Alt F for File), each menu its own first free letter, in any language. */
private class Mnemonics {
    private val used = mutableSetOf<Char>()

    fun next(label: String): Char? = if (mac) null else label.firstOrNull { it.isLetter() && used.add(it.lowercaseChar()) }
}

/** The window's place, kept when it is moved or resized; a maximised window keeps the size it had before. */
private fun savePlace(app: DesktopApp, state: WindowState) {
    when (state.placement) {
        WindowPlacement.Maximized -> {
            val place = WindowPlace.read(app.prefs, LinuxScale.rest)
            val covered = state.position.takeIf { it.isSpecified }?.let { Rectangle(it.x.dps(), it.y.dps(), state.size.width.dps(), state.size.height.dps()) }
            (if (covered == null) place else place.onScreenOf(covered, screens())).copy(maximized = true).save(app.prefs)
        }
        WindowPlacement.Fullscreen -> Unit
        WindowPlacement.Floating -> {
            val position = state.position
            if (!position.isSpecified) return
            WindowPlace(
                x = position.x.dps(),
                y = position.y.dps(),
                width = state.size.width.dps(),
                height = state.size.height.dps(),
                maximized = false,
            ).save(app.prefs)
        }
    }
}

private fun Dp.dps() = value.roundToInt()

/** Where the window opens: where it was, on the screens there are now. */
private fun openingPlace(prefs: KeyValueStore) = WindowPlace.read(prefs, LinuxScale.rest).fitted(screens(), LinuxScale.rest)

/** The screens there are, the main one first, each without its taskbar or its Dock. */
private fun screens(): List<Rectangle> = try {
    val all = GraphicsEnvironment.getLocalGraphicsEnvironment()
    all.screenDevices.sortedBy { it != all.defaultScreenDevice }.map { screen ->
        val whole = screen.defaultConfiguration.bounds
        val bars = Toolkit.getDefaultToolkit().getScreenInsets(screen.defaultConfiguration)
        WindowPlace.usable(whole, bars)
    }
} catch (_: Exception) {
    emptyList()
}

/** The sizes of the window's icon (tools/make_desktop_icons.py), so that no small one is a big one scaled down. */
internal fun windowIcons(): List<BufferedImage> =
    trayImages() + DesktopApp::class.java.getResourceAsStream("/ouilearn.png")!!.use { ImageIO.read(it) }

/**
 * The icon in the title bar, on the taskbar, and among the open windows. A Mac takes the app's from its
 * package, and with one here it would show a minimised window as that icon instead of as a small picture.
 */
@Composable
private fun FrameWindowScope.WindowIcon() {
    if (!mac) remember(window) { window.iconImages = windowIcons() }
}

/** The app's own items in the menu of its icon in a Mac's Dock, which the tray's menu has on Linux and Windows. */
@Composable
private fun DockMenu(onStudy: () -> Unit, onSearch: () -> Unit) {
    val study = stringResource(Res.string.desktop_study_now)
    val search = stringResource(Res.string.sidebar_search)
    LaunchedEffect(study, search) {
        if (!Taskbar.isTaskbarSupported()) return@LaunchedEffect
        val dock = Taskbar.getTaskbar()
        if (!dock.isSupported(Taskbar.Feature.MENU)) return@LaunchedEffect
        dock.menu = PopupMenu().apply {
            add(MenuItem(study).apply { addActionListener { onStudy() } })
            add(MenuItem(search).apply { addActionListener { onSearch() } })
        }
    }
}
