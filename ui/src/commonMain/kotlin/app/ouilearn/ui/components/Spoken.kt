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

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.focused
import androidx.compose.ui.semantics.requestFocus
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.text
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import app.ouilearn.ui.platform.hearsStatesOnly
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.folder_collapsed
import app.ouilearn.ui.res.folder_expanded
import org.jetbrains.compose.resources.stringResource

/**
 * [words] in place of what is drawn, for a part of a row or a tile that is read as one. Given as
 * text and not as a `contentDescription`: on a computer a description replaces every other word of
 * the row, its name included.
 */
fun Modifier.readAs(words: String): Modifier = clearAndSetSemantics { text = AnnotatedString(words) }

/** A question whose [french] has a [gap] to fill. A screen reader pauses for the gap, and doesn't read its underscores out. */
@Composable
fun GapText(text: String, gap: String, style: TextStyle, french: String = text) {
    val spoken = saidInFrench(text.replace(gap, "…"), french.replace(gap, "…"))
    Text(text, style = style, modifier = Modifier.clearAndSetSemantics { this.text = spoken })
}

/** Keeps the room of words that aren't read yet: while it is [waiting] nothing is drawn there, and a screen reader hears nothing. */
fun Modifier.heldBack(waiting: Boolean): Modifier = if (waiting) alpha(0f).clearAndSetSemantics {} else this

/** Whether a row that unfolds what is under it is [open], and the way to open and fold it. */
@Composable
fun Modifier.unfolds(open: Boolean, onToggle: () -> Unit): Modifier {
    val state = stringResource(if (open) Res.string.folder_expanded else Res.string.folder_collapsed)
    return semantics {
        stateDescription = state
        if (hearsStatesOnly()) {
            if (open) collapse { onToggle(); true } else expand { onToggle(); true }
        }
    }
}

/** What a chip that is [selected] needs besides Material's own semantics to be heard as ticked on a computer. */
fun Modifier.heardAsTicked(selected: Boolean): Modifier =
    if (hearsStatesOnly()) semantics { toggleableState = ToggleableState(selected) } else this

/**
 * Replaces everything a control says with [properties], for a Material one whose own role is the
 * wrong one. It keeps the keyboard focus, which goes with the rest and which a screen reader follows.
 */
@Composable
fun Modifier.saysInstead(properties: SemanticsPropertyReceiver.() -> Unit): Modifier {
    val requester = remember { FocusRequester() }
    var hasFocus by remember { mutableStateOf(false) }
    // Read here and not in the block: once a list has dropped the control, a change that only the block reads crashes.
    val now = hasFocus
    return focusRequester(requester).onFocusChanged { hasFocus = it.isFocused }.clearAndSetSemantics {
        focused = now
        requestFocus { requester.requestFocus() }
        properties()
    }
}
