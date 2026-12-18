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

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * True on a wide screen (a tablet, or a phone on its side) while the Wide layout setting is on:
 * the tabs go down the side, Today shows two columns and other pages keep to [Readable]'s width.
 */
val LocalWideLayout = staticCompositionLocalOf { false }

/** From this width (in dp) a screen counts as wide; Material's medium window size starts here. */
const val WIDE_SCREEN_DP = 600

/** True when the five pages sit beside the full sidebar, which shows the day's progress and streak at its foot. */
val LocalSidebar = staticCompositionLocalOf { false }

/** Lines longer than this are hard to read, and lists this wide leave the eye a long way to travel. */
val ReadableWidth = 840.dp

/**
 * One thing at a time, such as a setup step, a card or a question with its answers, keeps to this
 * width on a wide layout, so answer buttons stay a size a thumb or an eye can take in at once.
 */
val FocusWidth = 640.dp

/** Centres [content] at no more than [maxWidth] on a wide layout; elsewhere it fills the screen. */
@Composable
fun Readable(maxWidth: Dp = ReadableWidth, content: @Composable () -> Unit) {
    if (!LocalWideLayout.current) {
        content()
        return
    }
    Box(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(Modifier.widthIn(max = maxWidth).fillMaxSize()) { content() }
    }
}
