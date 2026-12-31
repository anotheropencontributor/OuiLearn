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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyShortcut
import androidx.compose.ui.window.FrameWindowScope
import androidx.compose.ui.window.MenuBar
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowState
import app.ouilearn.ui.Launch
import app.ouilearn.ui.components.AppShortcuts
import app.ouilearn.ui.components.KeyCombo
import app.ouilearn.ui.components.Shortcut
import app.ouilearn.ui.components.ShortcutAction
import app.ouilearn.ui.platform.AutoBackupResult
import app.ouilearn.ui.platform.autoBackupResult
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.about_title
import app.ouilearn.ui.res.auto_backup_failed
import app.ouilearn.ui.res.auto_backup_kept
import app.ouilearn.ui.res.auto_backup_now
import app.ouilearn.ui.res.backup_exported
import app.ouilearn.ui.res.backup_incomplete
import app.ouilearn.ui.res.desktop_close_to_tray
import app.ouilearn.ui.res.desktop_menu_file
import app.ouilearn.ui.res.desktop_menu_go
import app.ouilearn.ui.res.desktop_menu_help
import app.ouilearn.ui.res.desktop_menu_view
import app.ouilearn.ui.res.desktop_menu_window
import app.ouilearn.ui.res.desktop_show_in_tray
import app.ouilearn.ui.res.desktop_zoom
import app.ouilearn.ui.res.settings_replay_tour
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource

/** The menus of the app's window: File, View, Go, and Help, and on a Mac Window too. */
@Composable
internal fun appMenus(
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
): List<BarMenu> {
    val container = app.container
    val settings by container.settingsState.collectAsState()
    val scope = rememberCoroutineScope()
    val letters = Mnemonics()

    fun backUp() {
        scope.launch {
            val message = when (container.autoBackupResult()) {
                AutoBackupResult.Saved -> Res.string.backup_exported
                AutoBackupResult.Incomplete -> Res.string.backup_incomplete
                AutoBackupResult.Kept -> Res.string.auto_backup_kept
                AutoBackupResult.Failed -> Res.string.auto_backup_failed
            }
            app.notifier.show("OuiLearn", getString(message))
        }
    }

    // Leaving full screen goes back to the window it came from: maximised, or its size and place,
    // which Linux window managers don't all give back. Null when it wasn't the menu that began it,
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

    fun fullScreen(on: Boolean) {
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
    }

    val full = state.placement == WindowPlacement.Fullscreen
    val file = stringResource(Res.string.desktop_menu_file)
    val view = stringResource(Res.string.desktop_menu_view)
    val go = stringResource(Res.string.desktop_menu_go)
    val help = stringResource(Res.string.desktop_menu_help)
    val pages = listOf(ShortcutAction.Today, ShortcutAction.Learn, ShortcutAction.Browse, ShortcutAction.Progress, ShortcutAction.Settings)
    return listOfNotNull(
        BarMenu(
            file,
            letters.next(file),
            listOfNotNull(
                entry(ShortcutAction.StudyNow) { open(Launch.Study) },
                MenuEntry(stringResource(Res.string.auto_backup_now), enabled = settings?.autoBackupFolder?.isNotEmpty() == true, onClick = ::backUp),
            ) + null + listOfNotNull(
                entry(ShortcutAction.CloseWindow, onClick = onClose),
                if (mac) null else entry(ShortcutAction.Quit, onClick = onQuit),
            ),
        ),
        BarMenu(
            view,
            letters.next(view),
            listOf(
                entry(ShortcutAction.TextBigger) { onTextSize(1) },
                entry(ShortcutAction.TextSmaller) { onTextSize(-1) },
                entry(ShortcutAction.TextDefault) { onTextSize(0) },
                null,
                entry(ShortcutAction.FullScreen, checked = full) { fullScreen(!full) },
            ) + if (!trayAvailable) emptyList() else listOf(
                MenuEntry(stringResource(Res.string.desktop_show_in_tray), checked = trayOn) { onTray(!trayOn) },
                MenuEntry(stringResource(Res.string.desktop_close_to_tray), enabled = trayOn, checked = trayOn && closeToTray) { onCloseToTray(!closeToTray) },
            ),
        ),
        BarMenu(
            go,
            letters.next(go),
            listOf(entry(ShortcutAction.Back, onClick = onBack), null) +
                pages.mapIndexed { i, page -> entry(page) { open(Launch.Page(i)) } } +
                listOf(null, entry(ShortcutAction.Search) { open(Launch.Find) }),
        ),
        // Java gives a Mac's menu bar no Window menu, which Mac apps have even with a single window.
        if (!mac) null else BarMenu(
            stringResource(Res.string.desktop_menu_window),
            null,
            listOf(
                entry(ShortcutAction.Minimize) { state.isMinimized = true },
                MenuEntry(stringResource(Res.string.desktop_zoom), enabled = !full) {
                    state.placement = if (state.placement == WindowPlacement.Maximized) WindowPlacement.Floating else WindowPlacement.Maximized
                },
            ),
        ),
        BarMenu(
            help,
            letters.next(help),
            listOfNotNull(
                entry(ShortcutAction.Shortcuts) { open(Launch.Shortcuts) },
                MenuEntry(stringResource(Res.string.settings_replay_tour)) {
                    container.scope.launch { container.settings.update { it.copy(tutorialSeen = false) } }
                    open(Launch.Page(0))
                },
                if (mac) null else MenuEntry(stringResource(Res.string.about_title)) { open(Launch.About) },
            ),
        ),
    )
}

/**
 * A menu entry named and keyed from the app's shortcut table, which the list of shortcuts (Help, or
 * Ctrl /) shows too, so the menu and the list always agree.
 */
@Composable
private fun entry(action: ShortcutAction, checked: Boolean? = null, onClick: () -> Unit): MenuEntry {
    val shortcut = AppShortcuts[action]
    return MenuEntry(stringResource(shortcut.label), shortcut.menuKeys(), checked = checked, otherKeys = shortcut.otherKeys(), onClick = onClick)
}

/** The [menus] in the bar at the top of a Mac's screen. */
@Composable
internal fun FrameWindowScope.MacMenuBar(menus: List<BarMenu>) = MenuBar {
    for (menu in menus) {
        Menu(menu.name) {
            for (entry in menu.entries) {
                when {
                    entry == null -> Separator()
                    entry.checked == null -> Item(entry.name, enabled = entry.enabled, shortcut = entry.keys?.forMac(), onClick = entry.onClick)
                    else -> CheckboxItem(entry.name, checked = entry.checked, enabled = entry.enabled, shortcut = entry.keys?.forMac(), onCheckedChange = { entry.onClick() })
                }
            }
        }
    }
}

private fun KeyCombo.forMac() = KeyShortcut(key, ctrl = control, meta = command, alt = alt)

/**
 * The keys a menu entry shows and answers to: the shortcut's first on this system, leaving out Esc,
 * which closes dialogs and panels before it goes back and must reach the screens first.
 */
internal fun Shortcut.menuKeys(): KeyCombo? = keys.firstOrNull { it.key != Key.Escape }

/** The rest of them, for when a window over the page keeps the keys from it. */
internal fun Shortcut.otherKeys(): List<KeyCombo> = keys.filter { it.key != Key.Escape } - setOfNotNull(menuKeys())

/** Keyboard letters for the menus (Alt F for File), each menu its own first free letter, in any language. */
private class Mnemonics {
    private val used = mutableSetOf<Char>()

    fun next(label: String): Char? = if (mac) null else label.firstOrNull { it.isLetter() && used.add(it.lowercaseChar()) }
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
