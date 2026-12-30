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

package app.ouilearn.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import app.ouilearn.ui.platform.commandIsMeta
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_back
import app.ouilearn.ui.res.action_undo
import app.ouilearn.ui.res.desktop_close_window
import app.ouilearn.ui.res.desktop_full_screen
import app.ouilearn.ui.res.desktop_minimize
import app.ouilearn.ui.res.desktop_quit
import app.ouilearn.ui.res.desktop_study_now
import app.ouilearn.ui.res.desktop_text_bigger
import app.ouilearn.ui.res.desktop_text_default
import app.ouilearn.ui.res.desktop_text_smaller
import app.ouilearn.ui.res.key_alt
import app.ouilearn.ui.res.key_cmd
import app.ouilearn.ui.res.key_ctrl
import app.ouilearn.ui.res.key_ctrl_cmd
import app.ouilearn.ui.res.key_end
import app.ouilearn.ui.res.key_enter
import app.ouilearn.ui.res.key_esc
import app.ouilearn.ui.res.key_home
import app.ouilearn.ui.res.key_page_down
import app.ouilearn.ui.res.key_page_up
import app.ouilearn.ui.res.key_space
import app.ouilearn.ui.res.listen_whole
import app.ouilearn.ui.res.nav_browse
import app.ouilearn.ui.res.nav_phrasebook
import app.ouilearn.ui.res.nav_progress
import app.ouilearn.ui.res.nav_settings
import app.ouilearn.ui.res.nav_today
import app.ouilearn.ui.res.rate_again
import app.ouilearn.ui.res.rate_easy
import app.ouilearn.ui.res.rate_good
import app.ouilearn.ui.res.rate_hard
import app.ouilearn.ui.res.reading_page_next
import app.ouilearn.ui.res.reading_page_previous
import app.ouilearn.ui.res.shortcuts_anywhere
import app.ouilearn.ui.res.shortcuts_browse
import app.ouilearn.ui.res.shortcuts_next_question
import app.ouilearn.ui.res.shortcuts_next_word
import app.ouilearn.ui.res.shortcuts_other_side
import app.ouilearn.ui.res.shortcuts_pick_answer
import app.ouilearn.ui.res.shortcuts_practice
import app.ouilearn.ui.res.shortcuts_previous_word
import app.ouilearn.ui.res.shortcuts_read_back
import app.ouilearn.ui.res.shortcuts_read_on
import app.ouilearn.ui.res.shortcuts_reading
import app.ouilearn.ui.res.shortcuts_screen_down
import app.ouilearn.ui.res.shortcuts_screen_up
import app.ouilearn.ui.res.shortcuts_scrolling
import app.ouilearn.ui.res.shortcuts_study
import app.ouilearn.ui.res.shortcuts_title
import app.ouilearn.ui.res.shortcuts_to_end
import app.ouilearn.ui.res.shortcuts_to_top
import app.ouilearn.ui.res.shortcuts_window
import app.ouilearn.ui.res.sidebar_search
import app.ouilearn.ui.res.study_show_answer
import app.ouilearn.ui.res.study_type_answers
import app.ouilearn.ui.res.today_study_button
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** What a shortcut does. The menu bar, the key handling and the list of shortcuts all name it the same way. */
enum class ShortcutAction {
    StudyNow, Search, Today, Learn, Browse, Progress, Settings, Back, Shortcuts, StartCards,
    TextBigger, TextSmaller, TextDefault, FullScreen, Minimize, CloseWindow, Quit,
    ShowAnswer, Again, Hard, Good, Easy, Undo, TypeAnswers, PickAnswer, NextQuestion, NextWord, PreviousWord, OtherSide,
    NextPage, PreviousPage, ReadOn, ReadBack, Listen, ScreenDown, ScreenUp, ToTop, ToEnd,
}

/**
 * One key combination. [command] is Ctrl, or Cmd on a Mac; [control] is the Control key itself, which
 * only the Mac's full-screen shortcut takes beside Cmd. [mac] limits it to a Mac (true) or to Linux
 * and Windows (false). [name] is how the key is written when it is a plain character.
 */
class KeyCombo(
    val key: Key,
    val name: String = "",
    val nameRes: StringResource? = null,
    val command: Boolean = false,
    val control: Boolean = false,
    val alt: Boolean = false,
    val mac: Boolean? = null,
) {
    /** The same digit on the number pad. */
    private val onPad: Key? = padKey(key)

    /** Whether this combination is used on this computer. */
    fun applies(): Boolean = mac == null || mac == commandIsMeta()

    /**
     * Whether [event] is this combination pressed. Away from a Mac the command key is Ctrl or Meta,
     * since keyboards made for Macs send Meta for Cmd on Linux, Windows and Android. Shift is let
     * through with the command key, where some layouts need it for the key itself.
     */
    fun matches(event: KeyEvent): Boolean {
        if (event.type != KeyEventType.KeyDown || event.isAltPressed != alt) return false
        val ctrl = event.isCtrlPressed
        val meta = event.isMetaPressed
        // « / » is Shift and 3 on a Québec keyboard, and Shift and : on a French one, so it counts by what it writes.
        val slash = command && event.utf16CodePoint == '/'.code
        val same = if (key == Key.Slash) slash || event.key == key else !slash && (event.key == key || event.key == onPad)
        if (!same) return false
        return when {
            command && control -> ctrl && meta
            command && commandIsMeta() -> meta && !ctrl
            command -> ctrl || meta
            control -> ctrl && !meta && !event.isShiftPressed
            // On a French keyboard the number row writes its digits with Shift.
            else -> !ctrl && !meta && (!event.isShiftPressed || event.utf16CodePoint.let { it in '1'.code..'9'.code && it == name.first().code })
        }
    }
}

/** A shortcut as the list shows it: what it does and every key combination for it on this computer. */
class Shortcut(
    val action: ShortcutAction,
    val label: StringResource,
    keys: List<KeyCombo>,
    /** Only the desktop app has it, from its window or menu bar. */
    val desktopOnly: Boolean = false,
) {
    val keys: List<KeyCombo> = keys.filter { it.applies() }
}

class ShortcutGroup(val title: StringResource, val shortcuts: List<Shortcut>)

/**
 * Every keyboard shortcut in the app, in one table: the desktop menu bar takes its keys from here,
 * the app's keys are matched against it, and the list of shortcuts (Ctrl /) shows it, so none of the
 * three can say something different.
 */
object AppShortcuts {
    private fun cmd(key: Key, name: String) = KeyCombo(key, name, command = true)
    private fun plain(key: Key, name: String) = KeyCombo(key, name)
    private fun KeyCombo.macOnly() = KeyCombo(key, name, nameRes, command, control, alt, mac = true)

    val groups: List<ShortcutGroup> = listOf(
        ShortcutGroup(
            Res.string.shortcuts_anywhere,
            listOf(
                Shortcut(ShortcutAction.StudyNow, Res.string.desktop_study_now, listOf(KeyCombo(Key.Enter, nameRes = Res.string.key_enter, command = true)), desktopOnly = true),
                Shortcut(ShortcutAction.Search, Res.string.sidebar_search, listOf(cmd(Key.K, "K"), cmd(Key.F, "F"))),
                Shortcut(ShortcutAction.Today, Res.string.nav_today, listOf(cmd(Key.One, "1"))),
                Shortcut(ShortcutAction.Learn, Res.string.nav_phrasebook, listOf(cmd(Key.Two, "2"))),
                Shortcut(ShortcutAction.Browse, Res.string.nav_browse, listOf(cmd(Key.Three, "3"))),
                Shortcut(ShortcutAction.Progress, Res.string.nav_progress, listOf(cmd(Key.Four, "4"))),
                Shortcut(ShortcutAction.Settings, Res.string.nav_settings, listOf(cmd(Key.Five, "5"), cmd(Key.Comma, ","))),
                // Alt Left goes back in browsers on Linux and Windows; on a Mac it moves the cursor a
                // word, and Cmd [ goes back instead, as in Safari and the Finder.
                Shortcut(
                    ShortcutAction.Back,
                    Res.string.action_back,
                    listOf(
                        KeyCombo(Key.Escape, nameRes = Res.string.key_esc),
                        KeyCombo(Key.DirectionLeft, "←", alt = true, mac = false),
                        KeyCombo(Key.LeftBracket, "[", command = true, mac = true),
                    ),
                    desktopOnly = true,
                ),
                // F1 too, for keyboards that have no / at all.
                Shortcut(ShortcutAction.Shortcuts, Res.string.shortcuts_title, listOf(cmd(Key.Slash, "/"), KeyCombo(Key.F1, "F1", mac = false))),
            ),
        ),
        ShortcutGroup(
            Res.string.nav_today,
            listOf(Shortcut(ShortcutAction.StartCards, Res.string.today_study_button, listOf(KeyCombo(Key.Enter, nameRes = Res.string.key_enter)))),
        ),
        ShortcutGroup(
            Res.string.shortcuts_study,
            listOf(
                Shortcut(ShortcutAction.ShowAnswer, Res.string.study_show_answer, listOf(KeyCombo(Key.Spacebar, nameRes = Res.string.key_space), KeyCombo(Key.Enter, nameRes = Res.string.key_enter))),
                Shortcut(ShortcutAction.Again, Res.string.rate_again, listOf(plain(Key.One, "1"))),
                Shortcut(ShortcutAction.Hard, Res.string.rate_hard, listOf(plain(Key.Two, "2"))),
                Shortcut(ShortcutAction.Good, Res.string.rate_good, listOf(plain(Key.Three, "3"))),
                Shortcut(ShortcutAction.Easy, Res.string.rate_easy, listOf(plain(Key.Four, "4"))),
                Shortcut(ShortcutAction.Undo, Res.string.action_undo, listOf(cmd(Key.Z, "Z"))),
                Shortcut(ShortcutAction.TypeAnswers, Res.string.study_type_answers, listOf(cmd(Key.T, "T"))),
            ),
        ),
        // The same keys as studying, on the screens that ask a question with choices: Le or la, the
        // trainers, lessons, Reading, Common mistakes, Conjugation and Easier words.
        ShortcutGroup(
            Res.string.shortcuts_practice,
            listOf(
                Shortcut(ShortcutAction.PickAnswer, Res.string.shortcuts_pick_answer, listOf(plain(Key.One, "1 – 4"))),
                Shortcut(ShortcutAction.NextQuestion, Res.string.shortcuts_next_question, listOf(KeyCombo(Key.Enter, nameRes = Res.string.key_enter), KeyCombo(Key.Spacebar, nameRes = Res.string.key_space))),
            ),
        ),
        ShortcutGroup(
            Res.string.shortcuts_browse,
            listOf(
                Shortcut(ShortcutAction.NextWord, Res.string.shortcuts_next_word, listOf(plain(Key.DirectionDown, "↓"))),
                Shortcut(ShortcutAction.PreviousWord, Res.string.shortcuts_previous_word, listOf(plain(Key.DirectionUp, "↑"))),
                Shortcut(ShortcutAction.OtherSide, Res.string.shortcuts_other_side, listOf(plain(Key.F6, "F6"))),
            ),
        ),
        // Home and End go to the top and the end of the page, as in a web browser, and so do
        // Ctrl Home and Ctrl End away from a Mac. A Mac laptop has no such keys: Fn with the arrows
        // sends them, and Cmd ↑ and Cmd ↓ do the same in Safari.
        ShortcutGroup(
            Res.string.shortcuts_scrolling,
            listOf(
                Shortcut(ShortcutAction.ScreenDown, Res.string.shortcuts_screen_down, listOf(KeyCombo(Key.PageDown, nameRes = Res.string.key_page_down))),
                Shortcut(ShortcutAction.ScreenUp, Res.string.shortcuts_screen_up, listOf(KeyCombo(Key.PageUp, nameRes = Res.string.key_page_up))),
                Shortcut(ShortcutAction.ToTop, Res.string.shortcuts_to_top, listOf(KeyCombo(Key.MoveHome, nameRes = Res.string.key_home), cmd(Key.DirectionUp, "↑").macOnly(), KeyCombo(Key.MoveHome, nameRes = Res.string.key_home, command = true, mac = false))),
                Shortcut(ShortcutAction.ToEnd, Res.string.shortcuts_to_end, listOf(KeyCombo(Key.MoveEnd, nameRes = Res.string.key_end), cmd(Key.DirectionDown, "↓").macOnly(), KeyCombo(Key.MoveEnd, nameRes = Res.string.key_end, command = true, mac = false))),
            ),
        ),
        // Left and right turn the pages, as in an e-book. Page Down and Page Up read on through the
        // pages, so a page taller than the window is never skipped.
        ShortcutGroup(
            Res.string.shortcuts_reading,
            listOf(
                Shortcut(ShortcutAction.NextPage, Res.string.reading_page_next, listOf(plain(Key.DirectionRight, "→"))),
                Shortcut(ShortcutAction.PreviousPage, Res.string.reading_page_previous, listOf(plain(Key.DirectionLeft, "←"))),
                Shortcut(ShortcutAction.ReadOn, Res.string.shortcuts_read_on, listOf(KeyCombo(Key.PageDown, nameRes = Res.string.key_page_down))),
                Shortcut(ShortcutAction.ReadBack, Res.string.shortcuts_read_back, listOf(KeyCombo(Key.PageUp, nameRes = Res.string.key_page_up))),
                // Every word of a text takes the focus on the way to the button.
                Shortcut(ShortcutAction.Listen, Res.string.listen_whole, listOf(plain(Key.L, "L"))),
            ),
        ),
        ShortcutGroup(
            Res.string.shortcuts_window,
            listOf(
                Shortcut(ShortcutAction.TextBigger, Res.string.desktop_text_bigger, listOf(cmd(Key.Equals, "+")), desktopOnly = true),
                Shortcut(ShortcutAction.TextSmaller, Res.string.desktop_text_smaller, listOf(cmd(Key.Minus, "−")), desktopOnly = true),
                Shortcut(ShortcutAction.TextDefault, Res.string.desktop_text_default, listOf(cmd(Key.Zero, "0")), desktopOnly = true),
                Shortcut(
                    ShortcutAction.FullScreen,
                    Res.string.desktop_full_screen,
                    listOf(KeyCombo(Key.F11, "F11", mac = false), KeyCombo(Key.F, "F", command = true, control = true, mac = true)),
                    desktopOnly = true,
                ),
                // Elsewhere the system has its own keys for it, and no menu of ours names it.
                Shortcut(ShortcutAction.Minimize, Res.string.desktop_minimize, listOf(cmd(Key.M, "M").macOnly()), desktopOnly = true),
                Shortcut(ShortcutAction.CloseWindow, Res.string.desktop_close_window, listOf(cmd(Key.W, "W")), desktopOnly = true),
                Shortcut(ShortcutAction.Quit, Res.string.desktop_quit, listOf(cmd(Key.Q, "Q")), desktopOnly = true),
            ),
        ),
    )

    private val all = groups.flatMap { it.shortcuts }

    operator fun get(action: ShortcutAction): Shortcut = all.first { it.action == action }

    /** The groups to list: those with a key on this computer, and on Android without the desktop's window and menu shortcuts. */
    fun shown(desktop: Boolean): List<ShortcutGroup> =
        groups.map { g -> ShortcutGroup(g.title, g.shortcuts.filter { it.keys.isNotEmpty() && (desktop || !it.desktopOnly) }) }.filter { it.shortcuts.isNotEmpty() }

    /** The shortcut among [actions] that [event] presses, if any. */
    fun match(event: KeyEvent, actions: Collection<ShortcutAction>): ShortcutAction? =
        actions.firstOrNull { a -> get(a).keys.any { it.matches(event) } }
}

/** How [combo] reads on this computer: "Ctrl K", "Alt ←", or "⌘K" on a Mac. */
@Composable
fun keyLabel(combo: KeyCombo): String {
    val key = combo.nameRes?.let { stringResource(it) } ?: combo.name
    return when {
        combo.command && combo.control -> stringResource(Res.string.key_ctrl_cmd, key)
        combo.command -> stringResource(if (commandIsMeta()) Res.string.key_cmd else Res.string.key_ctrl, key)
        combo.alt -> stringResource(Res.string.key_alt, key)
        else -> key
    }
}
