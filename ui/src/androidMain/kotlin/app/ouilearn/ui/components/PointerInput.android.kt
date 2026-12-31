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

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.round
import app.ouilearn.ui.platform.setText
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.word_copy_french
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

// A finger keeps its ways: actions on a row's page, a tap on a word for its meaning, and a fade with an
// arrow in place of a scrollbar. Text can't be selected. A mouse or a keyboard brings the menus.

@Composable
actual fun RightClickMenu(actions: () -> List<MenuAction>, ofPage: Boolean, byHolding: Boolean, content: @Composable () -> Unit) {
    val latest by rememberUpdatedState(actions)
    var shown by remember { mutableStateOf(emptyList<MenuAction>()) }
    var open by remember { mutableStateOf(false) }
    var at by remember { mutableStateOf(IntOffset.Zero) }
    var height by remember { mutableIntStateOf(0) }
    fun openAt(place: IntOffset) {
        shown = latest()
        at = place
        open = shown.isNotEmpty()
    }
    val menuKey: (KeyEvent) -> Boolean = { event ->
        // From the keyboard the menu opens near the start of the row, where its text begins.
        event.isMenuPress().also { if (it) openAt(IntOffset(MENU_KEY_X, height / 2)) }
    }
    KeyHandler(enabled = ofPage, onKey = menuKey)
    Box(
        Modifier
            .onSizeChanged { height = it.height }
            .onKeyEvent(menuKey)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val press = awaitPointerEvent(PointerEventPass.Initial)
                        if (press.type != PointerEventType.Press || !press.buttons.isSecondaryPressed) continue
                        // The button on a pen's side counts as a right button too, and a pen taps as a finger does.
                        val mouse = press.changes.first()
                        if (mouse.type != PointerType.Mouse) continue
                        openAt(mouse.position.round())
                        // Android's buttons and rows take the right button for a tap like any other.
                        var event = press
                        while (true) {
                            event.changes.forEach { it.consume() }
                            if (event.changes.none { it.pressed }) break
                            event = awaitPointerEvent(PointerEventPass.Initial)
                        }
                    }
                }
            },
        propagateMinConstraints = true,
    ) {
        content()
        if (shown.isNotEmpty()) {
            Box(Modifier.matchParentSize()) {
                Box(Modifier.offset { at }) {
                    DropdownMenu(expanded = open, onDismissRequest = { open = false }, shape = MaterialTheme.shapes.large) {
                        shown.forEach { action ->
                            DropdownMenuItem({ Text(action.label) }, {
                                open = false
                                action.onClick()
                            })
                        }
                    }
                }
            }
        }
    }
}

/** How far from the start of a row its menu opens when a key asks for it, in pixels. */
private const val MENU_KEY_X = 48

actual fun KeyEvent.isMenuPress(): Boolean =
    type == KeyEventType.KeyDown && (key == Key.Menu || (key == Key.F10 && isShiftPressed))

actual fun KeyEvent.isFromKeyboard(): Boolean =
    key !in PHONE_BUTTONS && nativeKeyEvent.flags and android.view.KeyEvent.FLAG_SOFT_KEYBOARD == 0

private val PHONE_BUTTONS = setOf(Key.Back, Key.VolumeUp, Key.VolumeDown, Key.VolumeMute, Key.HeadsetHook, Key.MediaPlayPause, Key.MediaPlay, Key.MediaPause)

@Composable
actual fun SelectableText(parts: Boolean, copy: String?, content: @Composable () -> Unit) {
    if (copy == null) return content()
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val label = stringResource(Res.string.word_copy_french)
    RightClickMenu(actions = { listOf(MenuAction(label) { scope.launch { val _ = clipboard.setText(copy) } }) }, content = content)
}

@Composable
internal actual fun BoxScope.Scrollbar(state: ScrollState) = Unit

@Composable
internal actual fun BoxScope.Scrollbar(state: LazyListState) = Unit

@Composable
actual fun BoxScope.Scrollbar(state: LazyGridState) = Unit
