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

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_listen
import kotlin.math.ceil
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.stringResource

/**
 * A French word or sentence in the middle of the page, on one line or more, and right after its last line the
 * button that reads it aloud. Where that line leaves no room for the button, it goes under the word, [gap] below
 * its letters. [word] draws [text] in [style]. It is as tall as what is drawn, so the button's touch area
 * reaches a little past it.
 */
@Composable
internal fun WordAndSpeaker(text: String, style: TextStyle, onSpeak: () -> Unit, gap: Dp = WORD_GAP, word: @Composable () -> Unit) {
    val measurer = rememberTextMeasurer()
    val speaker = @Composable {
        val listen = stringResource(Res.string.action_listen)
        Tip(listen) { IconButton(onClick = onSpeak) { Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = listen) } }
    }
    Layout(listOf(word, speaker), Modifier.fillMaxWidth()) { (words, speakers), constraints ->
        val width = constraints.maxWidth
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val drawn = words.single().measure(loose)
        val button = speakers.single().measure(loose)
        val lines = measurer.measure(text, style.copy(textAlign = TextAlign.Center), constraints = Constraints(minWidth = width, maxWidth = width))
        val last = lines.lineCount - 1
        val end = ceil(lines.getLineRight(last)).toInt()
        val beside = end + button.width <= width
        // The middle of the low letters, where the eye puts the middle of a line.
        val middle = (lines.getLineBaseline(last) - 0.27f * style.fontSize.toPx()).roundToInt()
        val inset = (button.height - SPEAKER_ICON.roundToPx()) / 2
        val top = lines.lettersTop()
        val bottom = lines.lettersBottom()
        val at = if (beside) middle - button.height / 2 else bottom + gap.roundToPx() - inset
        layout(width, if (beside) bottom - top else at + button.height - inset - top) {
            drawn.place((width - drawn.width) / 2, -top)
            button.place(if (beside) end else (width - button.width) / 2, at - top)
        }
    }
}

/** Between a word on a page and what stands over and under it. */
internal val WORD_GAP = 16.dp

/** The same where the word is larger, with half of the screen to itself. */
internal val LARGER_WORD_GAP = 20.dp

/** The height of the speaker that is drawn in its button. */
private val SPEAKER_ICON = 18.dp

/** How much of a line [WordAndSpeaker]'s button takes. */
internal val SPEAKER_WIDTH = 48.dp
