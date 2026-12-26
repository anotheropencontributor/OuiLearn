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
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type

// Phones and tablets keep touch's ways: actions on a row's page, a tap on a word for its meaning, and
// the thin scroll cue in place of a scrollbar. Text can't be selected there.

@Composable
actual fun RightClickMenu(actions: () -> List<MenuAction>, ofPage: Boolean, content: @Composable () -> Unit) = content()

actual fun KeyEvent.isMenuPress(): Boolean =
    type == KeyEventType.KeyDown && (key == Key.Menu || (key == Key.F10 && isShiftPressed))

actual fun KeyEvent.isFromKeyboard(): Boolean =
    key !in PHONE_BUTTONS && nativeKeyEvent.flags and android.view.KeyEvent.FLAG_SOFT_KEYBOARD == 0

private val PHONE_BUTTONS = setOf(Key.Back, Key.VolumeUp, Key.VolumeDown, Key.VolumeMute, Key.HeadsetHook, Key.MediaPlayPause, Key.MediaPlay, Key.MediaPause)

@Composable
actual fun SelectableText(parts: Boolean, copy: String?, content: @Composable () -> Unit) = content()

@Composable
internal actual fun BoxScope.Scrollbar(state: ScrollState) = Unit

@Composable
internal actual fun BoxScope.Scrollbar(state: LazyListState) = Unit

@Composable
actual fun BoxScope.Scrollbar(state: LazyGridState) = Unit
