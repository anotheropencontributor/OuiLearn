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

package app.ouilearn.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import app.ouilearn.ui.components.BarButton
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_leave_links
import org.jetbrains.compose.resources.stringResource

/** From this many pages opened one from the other, a page offers the way back to where they began. */
private const val LEAVE_FROM = 3

/**
 * How many pages opened one from the other are kept. Each stays in memory with its place, and Android
 * lets an app put only about a megabyte aside when it closes it.
 */
const val MOST_LINKED = 40

/** Whether this is the page of a word or of a grammar point, whose links lead to more of the same without end. */
val Any.isLinkedPage: Boolean get() = this is EntryRoute || this is GrammarWordRoute || this is GrammarPointRoute

/** The place of [route] in a row of linked pages, when it is opened from a page at place [from]. 0 is no linked page. */
fun linkedPlace(route: Any, from: Int): Int = if (route.isLinkedPage) (from + 1).coerceAtMost(MOST_LINKED) else 0

/** Leaves a whole row of linked pages for the page it began on. Null while Back is as quick. */
val LocalLeaveLinks = staticCompositionLocalOf<(() -> Unit)?> { null }

/** What [LocalLeaveLinks] holds on a page at place [linked]. */
fun leaveLinks(linked: Int, leave: () -> Unit): (() -> Unit)? = leave.takeIf { linked >= LEAVE_FROM }

/** The button for it. It comes first among a bar's buttons, so the others stay where they were. */
@Composable
fun LeaveLinksButton() {
    val leave = LocalLeaveLinks.current ?: return
    val label = stringResource(Res.string.action_leave_links)
    BarButton(label, "xmark", onClick = leave) {
        Tip(label) {
            IconButton(onClick = leave) { Icon(Icons.Outlined.Close, contentDescription = label) }
        }
    }
}
