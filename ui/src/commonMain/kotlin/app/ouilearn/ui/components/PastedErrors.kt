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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.ouilearn.core.routine.KnownName
import app.ouilearn.ui.platform.setText
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.errors_copied
import app.ouilearn.ui.res.errors_copy
import app.ouilearn.ui.res.errors_copy_end
import app.ouilearn.ui.res.errors_leave_out
import app.ouilearn.ui.res.errors_line
import app.ouilearn.ui.res.errors_paste_again
import app.ouilearn.ui.routine.PaleButton
import app.ouilearn.ui.theme.Spacing
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** A line of a pasted text or routine that can't be used: its number, how it was written, and why, with the names it could have meant. */
@Immutable
data class ShownError(val line: Int?, val written: String, val reason: String, val close: List<KnownName> = emptyList())

/** [errors] in one panel, each with its line as it was written. */
@Composable
fun PastedErrors(errors: List<ShownError>, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Panel(modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = Spacing.l, vertical = Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
            errors.forEachIndexed { i, error ->
                if (i > 0) HorizontalDivider(color = colors.outlineVariant)
                // A screen reader hears a line, what it says, and what is wrong with it as one thing.
                Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    val number = error.line?.let { stringResource(Res.string.errors_line, it) }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                        Icon(Icons.Outlined.Close, contentDescription = null, tint = colors.error, modifier = Modifier.size(20.dp))
                        Text(number ?: error.reason, style = MaterialTheme.typography.titleSmall)
                    }
                    if (error.written.isNotEmpty()) {
                        Surface(shape = MaterialTheme.shapes.small, color = colors.background, border = panelOutline(), modifier = Modifier.fillMaxWidth()) {
                            Text(
                                error.written,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = WRITTEN_LINES,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = Spacing.m, vertical = Spacing.s),
                            )
                        }
                    }
                    if (number != null) Text(error.reason, style = MaterialTheme.typography.bodyMedium)
                    error.close.forEach { name ->
                        Text(
                            buildAnnotatedString {
                                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(name.id) }
                                withStyle(SpanStyle(color = colors.onSurfaceVariant)) { append("  " + name.title) }
                            },
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }
    }
}

/** [errors] as a message to whoever wrote the text, after [intro], which says what it is about, and before [end]. */
@Composable
fun errorsAsText(intro: String, errors: List<ShownError>, end: String = stringResource(Res.string.errors_copy_end)): String {
    val lines = errors.map { error ->
        val number = error.line?.let { stringResource(Res.string.errors_line, it) }
        val names = error.close.joinToString(", ") { "${it.id} (${it.title})" }
        val reason = if (names.isEmpty()) error.reason else "${error.reason} $names"
        if (number == null) reason else "$number: ${error.written}\n$reason"
    }
    return (listOf(intro) + lines + end).joinToString("\n\n")
}

/** **Copy the errors**, which copies [all], with the ways on from them: [onAgain] pastes a corrected message, and [onLeaveOut] goes on without those lines. */
@Composable
internal fun ErrorButtons(all: String, snackbar: SnackbarHostState?, onLeaveOut: (() -> Unit)?, onAgain: (() -> Unit)?) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val copied = stringResource(Res.string.errors_copied)
    var done by remember(all) { mutableStateOf(false) }
    val copy = @Composable {
        Button(
            onClick = {
                scope.launch {
                    done = clipboard.setText(all)
                    if (done && snackbar != null) {
                        snackbar.currentSnackbarData?.dismiss()
                        snackbar.showSnackbar(copied)
                    }
                }
            },
            shapes = pressShapes(),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
            Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.padding(end = Spacing.s).size(18.dp))
            Text(if (done && snackbar == null) copied else stringResource(Res.string.errors_copy))
        }
    }
    val leaveOut = @Composable { if (onLeaveOut != null) PaleButton(stringResource(Res.string.errors_leave_out), onClick = onLeaveOut) }
    if (onAgain == null) {
        SideBySideOrStacked {
            copy()
            leaveOut()
        }
    } else {
        copy()
        SideBySideOrStacked {
            PaleButton(stringResource(Res.string.errors_paste_again), onClick = onAgain)
            leaveOut()
        }
    }
}

/** Whether the two ways on in [ErrorButtons] stand one above the other on a page [width] wide, with a margin on both sides. */
@Composable
internal fun errorButtonsStack(width: Dp): Boolean {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelLarge
    val longest = listOf(stringResource(Res.string.errors_paste_again), stringResource(Res.string.errors_leave_out)).maxOf { measurer.measure(it, style, softWrap = false).size.width }
    val share = (width - Spacing.l * 2 - Spacing.s) / 2 - ButtonDefaults.ContentPadding.let { it.calculateLeftPadding(LayoutDirection.Ltr) + it.calculateRightPadding(LayoutDirection.Ltr) }
    return with(LocalDensity.current) { longest.toDp() } > share
}

/** Enough to know a line by. The rest of a long paragraph would only push the reason away. */
private const val WRITTEN_LINES = 3
