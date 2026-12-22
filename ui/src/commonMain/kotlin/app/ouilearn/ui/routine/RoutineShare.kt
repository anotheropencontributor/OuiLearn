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

package app.ouilearn.ui.routine

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineCode
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.text.VerbTense
import app.ouilearn.ui.components.GroupHeading
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.Panel
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.SideBySideOrStacked
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.tenseLabel
import app.ouilearn.ui.mistakes.BackBar
import app.ouilearn.ui.platform.rememberShareText
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.routine_line
import app.ouilearn.ui.res.routine_line_lesson
import app.ouilearn.ui.res.routine_line_once
import app.ouilearn.ui.res.routine_line_text
import app.ouilearn.ui.res.routine_line_topic
import app.ouilearn.ui.res.routine_share
import app.ouilearn.ui.res.routine_share_body
import app.ouilearn.ui.res.routine_share_copied
import app.ouilearn.ui.res.routine_share_copy
import app.ouilearn.ui.res.routine_share_how
import app.ouilearn.ui.res.routine_share_privacy
import app.ouilearn.ui.res.routine_share_unnamed
import app.ouilearn.ui.res.share_send
import app.ouilearn.ui.theme.Spacing
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/**
 * The message that carries [routine]: its name, a line for each step that anyone can read, how to use
 * it, and the code. Null until the titles in it are read.
 */
@Composable
private fun shareMessage(routine: Routine): String? {
    val named = rememberNamed(routine) ?: return null
    val today = routineViewModel().today.collectAsStateWithLifecycle().value?.today ?: return null
    val days = routine.items.filterNot { it.kind.named }.map { it.days ?: routine.days }.distinct()
    val lines = routine.items.map { item ->
        val title = named[item.step]?.title ?: kindLabel(item.kind)
        val what = when (item.kind) {
            RoutineKind.Topic -> stringResource(Res.string.routine_line_topic, title, amountText(item.kind, item.target).orEmpty())
            RoutineKind.NamedLesson -> stringResource(Res.string.routine_line_lesson, title)
            RoutineKind.NamedText -> stringResource(Res.string.routine_line_text, title)
            RoutineKind.Reviews, RoutineKind.NewWords -> stepName(item.step, emptyMap()).title
            else -> listOfNotNull(stepName(item.step, emptyMap()).title, VerbTense.entries.firstOrNull { it.name == item.of }?.let { tenseLabel(it).replaceFirstChar(Char::lowercase) }, amountText(item.kind, item.target)).joinToString(", ")
        }
        "• " + when {
            item.kind.named -> stringResource(Res.string.routine_line, item.days?.singleOrNull()?.let { fromDay(it) } ?: stringResource(Res.string.routine_line_once), what)
            days.size > 1 -> stringResource(Res.string.routine_line, stepDays(item.days ?: routine.days), what)
            else -> what
        }
    }
    val name = routine.name ?: stringResource(Res.string.routine_share_unnamed)
    val how = stringResource(Res.string.routine_share_how)
    val code = remember(routine, today) { RoutineCode.write(routine.sentOn(today)) }
    // Days that are the same for every step are said once, under the name.
    val heading = listOfNotNull(name, days.singleOrNull()?.let { stepDays(it) }).joinToString("\n")
    return "$heading\n\n${lines.joinToString("\n")}\n\n$how\n\n$code"
}

/** The routine as a message to send, on a phone. */
@Composable
fun ShareRoutineScreen(onBack: () -> Unit) {
    val vm = routineViewModel()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    PageScaffold(topBar = { BackBar(stringResource(Res.string.routine_share), onBack) }, snackbarHost = { SnackbarHost(snackbar) }) { padding ->
        val s = settings ?: return@PageScaffold
        val message = shareMessage(s.routine) ?: return@PageScaffold
        val scroll = rememberScrollState()
        Column(Modifier.padding(padding).fillMaxSize()) {
            ScrollCueBox(state = scroll, fadeColor = MaterialTheme.colorScheme.background, modifier = Modifier.weight(1f).fillMaxWidth()) {
                Column(
                    Modifier.fillMaxSize().verticalScroll(scroll).padding(start = Spacing.l, end = Spacing.l, top = Spacing.s, bottom = Spacing.xl),
                    verticalArrangement = Arrangement.spacedBy(Spacing.l),
                ) {
                    Text(stringResource(Res.string.routine_share_body), style = MaterialTheme.typography.bodyLarge)
                    Panel(Modifier.fillMaxWidth()) { Message(message, Modifier.padding(Spacing.l)) }
                    Quiet(stringResource(Res.string.routine_share_privacy))
                }
            }
            SendButtons(message, snackbar, Modifier.fillMaxWidth().padding(horizontal = Spacing.l, vertical = Spacing.m))
        }
    }
}

/** The same message beside the routine on a wide page. */
@Composable
internal fun SharePanel(routine: Routine, snackbar: SnackbarHostState, modifier: Modifier = Modifier) {
    val message = shareMessage(routine)
    Panel(modifier) {
        Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
            GroupHeading(stringResource(Res.string.routine_share))
            Text(stringResource(Res.string.routine_share_body), style = MaterialTheme.typography.bodyMedium)
            if (message == null) return@Column
            Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxWidth()) {
                Message(message, Modifier.padding(Spacing.m))
            }
            SendButtons(message, snackbar)
            Quiet(stringResource(Res.string.routine_share_privacy))
        }
    }
}

@Composable
private fun Message(message: String, modifier: Modifier) =
    SelectionContainer(modifier) { Text(message, style = MaterialTheme.typography.bodyMedium) }

/** **Share** and **Copy the message**, or on a computer the second alone. */
@Composable
private fun SendButtons(message: String, snackbar: SnackbarHostState, modifier: Modifier = Modifier) {
    val share = rememberShareText()
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val copied = stringResource(Res.string.routine_share_copied)
    val copy = {
        clipboard.setText(AnnotatedString(message))
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(copied)
        }
        Unit
    }
    SideBySideOrStacked(modifier) {
        val copyText = stringResource(Res.string.routine_share_copy)
        if (share == null) {
            Button(onClick = copy, shapes = pressShapes(), modifier = Modifier.heightIn(min = 48.dp)) { Text(copyText) }
        } else {
            PaleButton(copyText, onClick = copy)
            Button(onClick = { if (!share(message)) copy() }, shapes = pressShapes(), modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(Res.string.share_send)) }
        }
    }
}
