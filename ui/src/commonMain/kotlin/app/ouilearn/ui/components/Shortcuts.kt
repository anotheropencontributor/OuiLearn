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

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.ouilearn.ui.platform.commandIsMeta
import app.ouilearn.ui.platform.hasHardwareKeyboard
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.key_cmd
import app.ouilearn.ui.res.key_ctrl
import org.jetbrains.compose.resources.stringResource

/**
 * The keys screens listen for while they are shown. The app's root holds the keyboard focus when
 * nothing else does and passes each key it gets here, so a screen can react to keys without
 * holding the focus itself. A text field that has the focus keeps the keys it types.
 */
class KeyHandlers {
    private val handlers = mutableStateListOf<(KeyEvent) -> Boolean>()

    internal fun add(handler: (KeyEvent) -> Boolean) { handlers.add(handler) }

    internal fun remove(handler: (KeyEvent) -> Boolean) { handlers.remove(handler) }

    /** Offers [event] to the screen shown last first; true when one of them used it. */
    fun handle(event: KeyEvent): Boolean = handlers.asReversed().any { it(event) }
}

val LocalKeyHandlers = staticCompositionLocalOf<KeyHandlers?> { null }

/** True while a physical keyboard is attached and the keyboard hints setting is on: buttons then show the keys that work for them. */
val LocalShowShortcuts = staticCompositionLocalOf { false }

/**
 * Listens for keys while this is shown and [enabled]; [onKey] returns true for a key it used. A page that
 * is sliding away for the next one no longer does: a 3 pressed then would grade a card already left.
 */
@Composable
fun KeyHandler(enabled: Boolean = true, onKey: (KeyEvent) -> Boolean) {
    val handlers = LocalKeyHandlers.current ?: return
    val current by rememberUpdatedState(onKey)
    val page = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(handlers, enabled, page) {
        if (!enabled) return@DisposableEffect onDispose {}
        // Told by the pause, since a page sliding in isn't resumed yet either, and its keys work already.
        var left = false
        val watch = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) left = true
            if (event == Lifecycle.Event.ON_RESUME) left = false
        }
        val handler: (KeyEvent) -> Boolean = { !left && current(it) }
        page.addObserver(watch)
        handlers.add(handler)
        onDispose {
            handlers.remove(handler)
            page.removeObserver(watch)
        }
    }
}

/** A key pressed down with no modifier keys held. */
fun KeyEvent.isPlainPress(): Boolean =
    type == KeyEventType.KeyDown && !isCtrlPressed && !isMetaPressed && !isAltPressed

/** In a field of several lines, Tab goes on to the next control, and Shift Tab back, instead of writing a tab nobody can leave by. */
@Composable
fun Modifier.tabLeavesField(): Modifier {
    val focus = LocalFocusManager.current
    return onPreviewKeyEvent { event ->
        (event.key == Key.Tab && event.isPlainPress()).also { if (it) focus.moveFocus(if (event.isShiftPressed) FocusDirection.Previous else FocusDirection.Next) }
    }
}

/** With a keyboard, the cursor goes into this field as the page opens, [wanted] it is there to be written or pasted in straight away. */
@Composable
fun Modifier.focusedWithKeyboard(wanted: Boolean = true): Modifier {
    val field = remember { FocusRequester() }
    val keyboard = hasHardwareKeyboard()
    LaunchedEffect(Unit) {
        if (!keyboard || !wanted) return@LaunchedEffect
        withFrameNanos {}
        val _ = runCatching { field.requestFocus() }
    }
    return focusRequester(field)
}

/**
 * A key pressed down with Ctrl, or with Cmd on a Mac. On a Mac, Ctrl is left to text fields, where
 * Ctrl K and Ctrl A move the cursor.
 */
fun KeyEvent.isCommandPress(): Boolean {
    if (type != KeyEventType.KeyDown || isAltPressed) return false
    return if (commandIsMeta()) isMetaPressed && !isCtrlPressed else isCtrlPressed || isMetaPressed
}

/** How a shortcut with the command key reads: "Ctrl K", or "⌘K" on a Mac. */
@Composable
fun commandKey(key: String): String = stringResource(if (commandIsMeta()) Res.string.key_cmd else Res.string.key_ctrl, key)

/** The key for an action, in small type beside or under its label, shown only with a keyboard attached. */
@Composable
fun ShortcutHint(
    keys: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    if (!LocalShowShortcuts.current) return
    Text(keys, style = MaterialTheme.typography.labelMedium, color = color, modifier = Modifier.goneWithoutRoom().then(modifier))
}

/** A button's tooltip, with its key beside it while a keyboard is attached. */
@Composable
fun withKeys(label: String, action: ShortcutAction): String {
    if (!LocalShowShortcuts.current) return label
    val keys = AppShortcuts[action].keys.map { keyLabel(it) }
    return if (keys.isEmpty()) label else "$label (${keys.joinToString(", ")})"
}
