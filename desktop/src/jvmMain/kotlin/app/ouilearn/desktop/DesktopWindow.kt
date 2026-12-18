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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyShortcut
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.ApplicationScope
import androidx.compose.ui.window.FrameWindowScope
import androidx.compose.ui.window.MenuBar
import androidx.compose.ui.window.MenuScope
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.WindowState
import androidx.compose.ui.window.isTraySupported
import androidx.compose.ui.window.rememberWindowState
import app.ouilearn.ui.Launch
import app.ouilearn.ui.LocalWindowTitle
import app.ouilearn.ui.components.AppShortcuts
import app.ouilearn.ui.components.Shortcut
import app.ouilearn.ui.components.ShortcutAction
import app.ouilearn.ui.platform.AutoBackupResult
import app.ouilearn.ui.platform.autoBackupResult
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.about_title
import app.ouilearn.ui.res.action_close
import app.ouilearn.ui.res.auto_backup_failed
import app.ouilearn.ui.res.auto_backup_kept
import app.ouilearn.ui.res.auto_backup_now
import app.ouilearn.ui.res.backup_exported
import app.ouilearn.ui.res.desktop_already_open
import app.ouilearn.ui.res.desktop_close_to_tray
import app.ouilearn.ui.res.desktop_menu_file
import app.ouilearn.ui.res.desktop_menu_go
import app.ouilearn.ui.res.desktop_menu_help
import app.ouilearn.ui.res.desktop_menu_view
import app.ouilearn.ui.res.desktop_open
import app.ouilearn.ui.res.desktop_show_in_tray
import app.ouilearn.ui.res.desktop_still_running
import app.ouilearn.ui.res.settings_replay_tour
import app.ouilearn.ui.res.desktop_study_now
import app.ouilearn.ui.res.desktop_quit
import app.ouilearn.ui.res.sidebar_search
import java.awt.AWTEvent
import java.awt.Desktop
import java.awt.Dimension
import java.awt.GraphicsEnvironment
import java.awt.Rectangle
import java.awt.Toolkit
import java.awt.Window as AwtWindow
import java.awt.event.AWTEventListener
import java.awt.event.KeyEvent
import java.awt.event.MouseEvent
import javax.swing.SwingUtilities
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.resources.decodeToImageBitmap
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import app.ouilearn.ui.components.InterfaceLanguage

private val mac = System.getProperty("os.name").orEmpty().startsWith("Mac")

/** Tray icons are for Linux (KDE) and Windows; macOS apps keep to the Dock. */
private val trayAvailable = !mac && isTraySupported

/**
 * OuiLearn's window: the shared screens under the system's own title bar, with a menu bar and the
 * window's size and place kept between runs. On Linux and Windows a tray icon (on unless turned
 * off) keeps the app and its reminders running while the window is minimised, and also while it is
 * closed if the learner chooses that; otherwise closing the window quits.
 */
@Composable
fun ApplicationScope.OuiLearnWindow(app: DesktopApp) {
    var pending by remember { mutableStateOf<Launch?>(null) }
    var visible by remember { mutableStateOf(true) }
    var trayOn by remember { mutableStateOf(app.tray && trayAvailable) }
    var closeToTray by remember { mutableStateOf(app.closeToTray) }
    var raise by remember { mutableStateOf(0) }
    var title by remember { mutableStateOf("OuiLearn") }
    val setTitle = remember { { page: String -> title = page } }
    val icon = remember { appIcon() }
    val place = remember { WindowPlace.read(app.prefs).fitted(screens()) }
    val state = rememberWindowState(
        placement = if (place.maximized) WindowPlacement.Maximized else WindowPlacement.Floating,
        position = if (place.x != null && place.y != null) WindowPosition(place.x.dp, place.y.dp) else WindowPosition(Alignment.Center),
        size = DpSize(place.width.dp, place.height.dp),
    )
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

    fun hideToTray() {
        visible = false
        if (!app.toldAboutTray) {
            app.toldAboutTray = true
            scope.launch { app.notifier.show("OuiLearn", getString(Res.string.desktop_still_running)) }
        }
    }

    fun close() {
        if (trayOn && closeToTray) hideToTray() else exitApplication()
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
        if (desktop.isSupported(Desktop.Action.APP_PREFERENCES)) desktop.setPreferencesHandler { open(Launch.Page(4)) }
        if (desktop.isSupported(Desktop.Action.APP_QUIT_HANDLER)) desktop.setQuitHandler { _, response ->
            response.cancelQuit()
            exitApplication()
        }
    }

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
                    TrayEntry(stringResource(Res.string.desktop_quit), ::exitApplication),
                ),
                onOpen = ::show,
            )
        }

        Window(
            onCloseRequest = ::close,
            state = state,
            visible = visible,
            title = title,
            icon = icon,
        ) {
            LaunchedEffect(Unit) { window.minimumSize = Dimension(WindowPlace.MIN_WIDTH, WindowPlace.MIN_HEIGHT) }
            LaunchedEffect(visible, raise) { if (visible) window.toFront() }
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
            // With the tray icon, minimising hides the window there instead of in the taskbar.
            LaunchedEffect(state) {
                snapshotFlow { state.isMinimized }.collect { minimized ->
                    if (minimized && trayOn) {
                        hideToTray()
                        state.isMinimized = false
                    }
                }
            }
            LaunchedEffect(state) {
                snapshotFlow { Triple(state.placement, state.position, state.size) }.collectLatest {
                    delay(500)
                    savePlace(app, state)
                }
            }
            AppMenu(
                app = app,
                state = state,
                trayOn = trayOn,
                onTray = { on ->
                    trayOn = on
                    app.tray = on
                },
                closeToTray = closeToTray,
                onCloseToTray = { on ->
                    closeToTray = on
                    app.closeToTray = on
                },
                open = ::open,
                onBack = { backAsEsc(window) },
                onClose = ::close,
                onQuit = ::exitApplication,
            )
            CompositionLocalProvider(LocalWindowTitle provides setTitle) {
                Screens(app, pending, onLaunchHandled = { pending = null })
            }
        }
    }
}

@Composable
private fun FrameWindowScope.AppMenu(
    app: DesktopApp,
    state: WindowState,
    trayOn: Boolean,
    onTray: (Boolean) -> Unit,
    closeToTray: Boolean,
    onCloseToTray: (Boolean) -> Unit,
    open: (Launch) -> Unit,
    onBack: () -> Unit,
    onClose: () -> Unit,
    onQuit: () -> Unit,
) {
    val container = app.container
    val settings by container.settingsState.collectAsState()
    val scope = rememberCoroutineScope()
    val keys = Mnemonics()

    fun textSize(step: Int) = container.scope.launch {
        container.settings.update { s ->
            // The same 5 % steps and limits as the slider in Settings.
            val percent = if (step == 0) 100 else ((s.uiTextScale * 100).roundToInt() + step * 5).coerceIn(85, 140)
            s.copy(uiTextScale = percent / 100f)
        }
    }

    fun backUp() = scope.launch {
        val message = when (container.autoBackupResult()) {
            AutoBackupResult.Saved -> Res.string.backup_exported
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
            Item(ShortcutAction.TextBigger) { textSize(1) }
            Item(ShortcutAction.TextSmaller) { textSize(-1) }
            Item(ShortcutAction.TextDefault) { textSize(0) }
            Separator()
            val fullScreen = AppShortcuts[ShortcutAction.FullScreen]
            CheckboxItem(
                stringResource(fullScreen.label),
                checked = state.placement == WindowPlacement.Fullscreen,
                shortcut = fullScreen.menuKey(),
                onCheckedChange = { on -> state.placement = if (on) WindowPlacement.Fullscreen else WindowPlacement.Floating },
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
 * A menu item named and keyed from the app's shortcut table, which the list of shortcuts (Help, or
 * Ctrl /) shows too, so the menu and the list always agree.
 */
@Composable
private fun MenuScope.Item(action: ShortcutAction, onClick: () -> Unit) {
    val shortcut = AppShortcuts[action]
    Item(stringResource(shortcut.label), shortcut = shortcut.menuKey(), onClick = onClick)
}

/** Shown instead of the app when another copy already has the data open. */
@Composable
fun ApplicationScope.AlreadyOpenWindow() {
    Window(
        onCloseRequest = ::exitApplication,
        state = rememberWindowState(size = DpSize(460.dp, 200.dp), position = WindowPosition(Alignment.Center)),
        title = "OuiLearn",
        icon = remember { appIcon() },
        resizable = false,
    ) {
        MaterialTheme(colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
            Surface(Modifier.fillMaxSize()) {
                Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                    Text(stringResource(Res.string.desktop_already_open), style = MaterialTheme.typography.bodyLarge)
                    Button(onClick = ::exitApplication) { Text(stringResource(Res.string.action_close)) }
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
        WindowPlacement.Maximized -> app.prefs.edit { putBoolean("window_maximized", true) }
        WindowPlacement.Fullscreen -> Unit
        WindowPlacement.Floating -> {
            val position = state.position
            if (!position.isSpecified) return
            WindowPlace(
                x = position.x.value.roundToInt(),
                y = position.y.value.roundToInt(),
                width = state.size.width.value.roundToInt(),
                height = state.size.height.value.roundToInt(),
                maximized = false,
            ).save(app.prefs)
        }
    }
}

private fun screens(): List<Rectangle> = try {
    GraphicsEnvironment.getLocalGraphicsEnvironment().screenDevices.map { it.defaultConfiguration.bounds }
} catch (_: Exception) {
    emptyList()
}

/** The window's icon (tools/make_desktop_icons.py). */
@OptIn(ExperimentalResourceApi::class)
private fun appIcon(): Painter {
    val bytes = DesktopApp::class.java.getResourceAsStream("/ouilearn.png")!!.use { it.readBytes() }
    return BitmapPainter(bytes.decodeToImageBitmap())
}
