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

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import app.ouilearn.ui.platform.hasHardwareKeyboard
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.key_enter
import org.jetbrains.compose.resources.stringResource

private val NUMBER_KEYS = listOf(
    Key.One to Key.NumPad1, Key.Two to Key.NumPad2, Key.Three to Key.NumPad3,
    Key.Four to Key.NumPad4, Key.Five to Key.NumPad5, Key.Six to Key.NumPad6,
    Key.Seven to Key.NumPad7, Key.Eight to Key.NumPad8, Key.Nine to Key.NumPad9,
)

/** The key of the number pad with the digit of [key] on the number row, from 1 to 9. */
internal fun padKey(key: Key): Key? = NUMBER_KEYS.firstOrNull { (row, _) -> row == key }?.second

/** Which choice, from 0, a number key from 1 to [count] picks, or null for any other key. */
fun KeyEvent.choiceNumber(count: Int): Int? {
    if (!isPlainPress()) return null
    val index = NUMBER_KEYS.indexOfFirst { (row, pad) -> key == row || key == pad }
    return index.takeIf { it in 0 until minOf(count, NUMBER_KEYS.size) }
}

/** Space or Enter, the keys that go on to the next question. */
fun KeyEvent.isNextKey(): Boolean =
    isPlainPress() && (key == Key.Spacebar || key == Key.Enter || key == Key.NumPadEnter)

/**
 * Keys for a question answered by picking: while [choosing], 1 to [count] pick a choice, on the
 * number row or the keypad; once answered, Space or Enter go on with [onNext]. Where several are
 * picked before the answer is checked, Enter checks them with [onCheck]. A text field with the focus
 * keeps the keys it types.
 */
@Composable
fun AnswerKeys(count: Int, choosing: Boolean, onChoose: (Int) -> Unit, onNext: (() -> Unit)?, enabled: Boolean = true, onCheck: (() -> Unit)? = null) {
    // A choice clicked with the mouse, or reached with Tab, keeps the keyboard focus and would take
    // Space and Enter for itself. Once the question is answered, those keys belong to Next.
    val focus = LocalFocusManager.current
    val letGo = enabled && !choosing && count > 0 && onNext != null
    LaunchedEffect(letGo) { if (letGo) focus.clearFocus() }
    KeyHandler(enabled = enabled) { event ->
        if (choosing) {
            // Space and Enter have nothing to do yet, but Undo or Listen clicked before would take them, without a frame.
            val picked = event.choiceNumber(count) ?: return@KeyHandler (count > 0 && event.isNextKey()).also { if (it && event.key != Key.Spacebar) onCheck?.invoke() }
            onChoose(picked)
            true
        } else if (onNext != null && event.isNextKey()) {
            onNext()
            true
        } else {
            false
        }
    }
}

/**
 * Puts the cursor in the answer field of the question named by [key] while it is [open], so with a
 * keyboard attached each answer can be typed without clicking the field first. Without one the field
 * waits for a tap: the on-screen keyboard would cover part of the question. As the phone is folded or
 * opened, a field that was being typed in takes its cursor and the keyboard back.
 */
@Composable
fun Modifier.answerField(key: Any?, open: Boolean): Modifier {
    val focus = remember { FocusRequester() }
    val keyboard = hasHardwareKeyboard()
    LaunchedEffect(key, open, keyboard) {
        if (open && keyboard) { val _ = runCatching { focus.requestFocus() } }
    }
    val cursor = LocalAnswerCursor.current
    val keys = LocalSoftwareKeyboardController.current
    LaunchedEffect(cursor) {
        if (cursor == null || !cursor.comesBack) return@LaunchedEffect
        cursor.comesBack = false
        if (open && runCatching { focus.requestFocus() }.isSuccess) keys?.show()
    }
    return focusRequester(focus).onFocusChanged { cursor?.onMove(it.isFocused) }
}

/**
 * The cursor of an answer field on a page that a fold or a wide window splits. The field loses it as it moves to the other
 * layout, so the page tells the field that it [comesBack], and the field says as it comes and goes ([onMove]).
 */
internal class AnswerCursor(var comesBack: Boolean, val onMove: (inField: Boolean) -> Unit)

internal val LocalAnswerCursor = compositionLocalOf<AnswerCursor?> { null }

/**
 * A key's name in a small outlined cap, in the colour of the text beside it, shown only while a
 * keyboard is attached. Screen readers skip it: the button already says what it does. Where large
 * text leaves too little room for it beside the button's words, it isn't shown.
 */
@Composable
fun KeyHint(key: String, modifier: Modifier = Modifier) {
    if (!LocalShowShortcuts.current) return
    val color = LocalContentColor.current
    Box(
        Modifier
            .goneWithoutRoom()
            .then(modifier)
            .clearAndSetSemantics {}
            .defaultMinSize(minWidth = 22.dp)
            .border(1.dp, color.copy(alpha = 0.4f), MaterialTheme.shapes.extraSmall)
            .padding(horizontal = 6.dp, vertical = 1.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(key, style = MaterialTheme.typography.labelSmall, color = color.copy(alpha = 0.8f))
    }
}

/** Takes itself out where it would wrap: the key is a help, and the button beside it has the name. */
internal fun Modifier.goneWithoutRoom() = layout { measurable, constraints ->
    if (measurable.maxIntrinsicWidth(constraints.maxHeight) > constraints.maxWidth) return@layout layout(0, 0) {}
    val placeable = measurable.measure(constraints)
    layout(placeable.width, placeable.height) { placeable.place(0, 0) }
}

/** The number key that picks the choice at [index] (from 0). */
@Composable
fun ChoiceKeyHint(index: Int, modifier: Modifier = Modifier) = KeyHint("${index + 1}", modifier)

/** Enter, beside a Next or Continue button's label. */
@Composable
fun NextKeyHint(modifier: Modifier = Modifier) = KeyHint(stringResource(Res.string.key_enter), modifier)
