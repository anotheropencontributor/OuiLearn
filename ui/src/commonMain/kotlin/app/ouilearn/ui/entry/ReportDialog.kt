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

package app.ouilearn.ui.entry

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.data.DeckRepository
import app.ouilearn.ui.components.BarButton
import app.ouilearn.ui.components.MOST_IN_A_REPORT
import app.ouilearn.ui.components.MOST_LINES
import app.ouilearn.ui.components.MenuItem
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.arrowsMove
import app.ouilearn.ui.components.bleed
import app.ouilearn.ui.components.keepsTyped
import app.ouilearn.ui.components.panelOutline
import app.ouilearn.ui.components.tabLeavesField
import app.ouilearn.ui.components.within
import app.ouilearn.ui.feedback.CardProblem
import app.ouilearn.ui.feedback.rememberFeedback
import app.ouilearn.ui.platform.pointsWithMouse
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_cancel
import app.ouilearn.ui.res.report_comment
import app.ouilearn.ui.res.report_github_account
import app.ouilearn.ui.res.report_send
import app.ouilearn.ui.res.report_title
import app.ouilearn.ui.theme.Spacing
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun ReportDialog(
    onDismiss: () -> Unit,
    onSend: (CardProblem, String) -> Unit,
    title: StringResource = Res.string.report_title,
    problems: List<CardProblem> = CardProblem.forCards,
) {
    var problem by rememberSaveable { mutableStateOf<CardProblem?>(null) }
    var comment by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        modifier = Modifier.arrowsMove(),
        onDismissRequest = onDismiss,
        properties = keepsTyped(problem != null || comment.isNotBlank()),
        title = { Text(stringResource(title)) },
        text = {
            val cueScroll = androidx.compose.foundation.rememberScrollState()
            ScrollCueBox(state = cueScroll, fadeColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
                // With a mouse, the end padding leaves the scroll bar its own strip, clear of the note's tinted box.
                Column(Modifier.verticalScroll(cueScroll).padding(end = if (pointsWithMouse()) 12.dp else 0.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    GitHubAccountNote()
                    Column(Modifier.selectableGroup()) {
                        problems.forEach { p ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .bleed(Spacing.s)
                                    .clip(MaterialTheme.shapes.medium)
                                    .heightIn(min = 48.dp)
                                    .selectable(selected = p == problem, role = Role.RadioButton) { problem = p }
                                    .padding(horizontal = Spacing.s, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(selected = p == problem, onClick = null)
                                Text(stringResource(p.label), Modifier.padding(start = 12.dp))
                            }
                        }
                    }
                    OutlinedTextField(
                        comment, { comment = it.within(comment, MOST_IN_A_REPORT) },
                        modifier = Modifier.fillMaxWidth().tabLeavesField(),
                        label = { Text(stringResource(Res.string.report_comment)) },
                        minLines = 2,
                        maxLines = MOST_LINES,
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = { problem?.let { onSend(it, comment) } }, enabled = problem != null) { Text(stringResource(Res.string.report_send)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_cancel)) } },
    )
}

/**
 * Said before anything else in a report dialog: reports are GitHub issues, and GitHub only takes them
 * from a signed-in account, so someone without one knows before leaving the app. It says too that
 * nothing is sent yet, where a phone shows it without scrolling.
 */
@Composable
fun GitHubAccountNote() {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = MaterialTheme.shapes.small,
        border = panelOutline(),
        modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
    ) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(
                Icons.Outlined.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Text(
                stringResource(Res.string.report_github_account),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
    }
}

/** Whether the learner wants report flags on pages. False until the settings have loaded at the start of the app, so a hidden flag never flashes. */
@Composable
fun reportButtonsOn(): Boolean {
    val settings by appContainer().settingsState.collectAsStateWithLifecycle()
    return settings?.reportButtons == true
}

/**
 * A flag that opens [ReportDialog], then a pre-filled GitHub issue about a piece of content: [kind]
 * is what it is in English (Lesson, Reading…), [title] its name for the maintainer, [id] what they
 * look it up by. Hidden while **Report buttons** is off. Until the content is read [title] is null, and
 * the flag keeps its place without doing anything, so that the buttons before it don't move under a finger.
 */
@Composable
fun ReportButton(
    kind: String,
    title: String?,
    id: String,
    dialogTitle: StringResource,
    problems: List<CardProblem> = CardProblem.forTexts,
) {
    val item = reportItem(kind, title.orEmpty(), id, dialogTitle, problems) ?: return
    BarButton(item.label, item.symbol, onClick = item.onClick, enabled = title != null) {
        Tip(item.label) {
            IconButton(onClick = item.onClick, enabled = title != null) {
                Icon(Icons.Outlined.Flag, contentDescription = item.label)
            }
        }
    }
}

/**
 * The same as an entry of a page's ⋮ menu, or null while **Report buttons** is off. It shows the dialog itself.
 * A card of the learner's own has none, as a report is public and nobody else can correct the card. **Le or la?** asks for those too.
 */
@Composable
fun reportItem(
    kind: String,
    title: String,
    id: String,
    dialogTitle: StringResource,
    problems: List<CardProblem> = CardProblem.forTexts,
): MenuItem? {
    if (!reportButtonsOn() || id.startsWith(DeckRepository.CUSTOM_PREFIX)) return null
    val feedback = rememberFeedback()
    var open by rememberSaveable { mutableStateOf(false) }
    if (open) {
        ReportDialog(
            onDismiss = { open = false },
            onSend = { problem, comment ->
                open = false
                feedback.reportItem(kind, title, id, problem.english, comment)
            },
            title = dialogTitle,
            problems = problems,
        )
    }
    return MenuItem(stringResource(dialogTitle), "flag") { open = true }
}
