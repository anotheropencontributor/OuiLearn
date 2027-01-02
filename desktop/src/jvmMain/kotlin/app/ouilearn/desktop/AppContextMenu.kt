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

import androidx.compose.foundation.ContextMenuItem
import androidx.compose.foundation.ContextMenuRepresentation
import androidx.compose.foundation.ContextMenuState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.window.rememberPopupPositionProviderAtPosition

/** The menu of a right-click, drawn like those of the menu bar. Compose's own has square corners and the system's letters. */
internal object AppContextMenu : ContextMenuRepresentation {
    @OptIn(ExperimentalComposeUiApi::class)
    @Composable
    override fun Representation(state: ContextMenuState, items: () -> List<ContextMenuItem>) {
        val open = state.status as? ContextMenuState.Status.Open ?: return
        val close = { state.status = ContextMenuState.Status.Closed }
        val shown = items()
        if (shown.isEmpty()) {
            SideEffect { close() }
            return
        }
        var focus by remember { mutableStateOf<FocusManager?>(null) }
        var input by remember { mutableStateOf<InputModeManager?>(null) }
        Popup(
            popupPositionProvider = rememberPopupPositionProviderAtPosition(open.rect.center),
            onDismissRequest = close,
            properties = PopupProperties(focusable = true),
            onKeyEvent = { event ->
                fun move(direction: FocusDirection) {
                    input?.requestInputMode(InputMode.Keyboard)
                    focus?.moveFocus(direction)
                }
                if (event.type == KeyEventType.KeyDown) {
                    when (event.key) {
                        Key.DirectionDown -> move(FocusDirection.Next)
                        Key.DirectionUp -> move(FocusDirection.Previous)
                        Key.Escape -> close()
                        else -> return@Popup false
                    }
                    true
                } else {
                    false
                }
            },
        ) {
            focus = LocalFocusManager.current
            input = LocalInputModeManager.current
            Panel(shown) { item ->
                close()
                item.onClick()
            }
        }
    }

    @Composable
    private fun Panel(items: List<ContextMenuItem>, pick: (ContextMenuItem) -> Unit) {
        val colors = MaterialTheme.colorScheme
        val shape = RoundedCornerShape(12.dp)
        Column(
            Modifier
                .shadow(6.dp, shape)
                .background(colors.surfaceContainer, shape)
                .border(1.dp, colors.outlineVariant, shape)
                .clip(shape)
                // scroll-cue: only in a window lower than the smallest does a menu scroll, and the row cut at its edge shows there is more.
                .verticalScroll(rememberScrollState())
                .padding(6.dp)
                .width(IntrinsicSize.Max)
                .widthIn(min = 120.dp, max = 360.dp),
        ) {
            for (item in items) Item(item) { pick(item) }
        }
    }

    @Composable
    private fun Item(item: ContextMenuItem, onClick: () -> Unit) {
        val colors = MaterialTheme.colorScheme
        val interactions = remember { MutableInteractionSource() }
        val hovered by interactions.collectIsHoveredAsState()
        val focused by interactions.collectIsFocusedAsState()
        val marked = item.enabled && (hovered || focused)
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(if (marked) colors.secondaryContainer else Color.Transparent)
                .clickable(interactions, indication = null, enabled = item.enabled, role = Role.Button, onClick = onClick)
                .heightIn(min = 32.dp)
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                item.label,
                style = MaterialTheme.typography.bodyMedium,
                color = when {
                    !item.enabled -> colors.onSurface.copy(alpha = 0.5f)
                    marked -> colors.onSecondaryContainer
                    else -> colors.onSurface
                },
            )
        }
    }
}
