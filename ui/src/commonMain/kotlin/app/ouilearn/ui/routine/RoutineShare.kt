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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.core.reading.OwnTextForm
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineCode
import app.ouilearn.core.routine.RoutineItem
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.text.VerbTense
import app.ouilearn.ui.about.SOURCE_URL
import app.ouilearn.ui.components.GroupHeading
import app.ouilearn.ui.components.MessageHost
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.Panel
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.SideBySideOrStacked
import app.ouilearn.ui.components.fillPage
import app.ouilearn.ui.components.fillsPage
import app.ouilearn.ui.components.pageFoot
import app.ouilearn.ui.components.pageFootRoom
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.selectableTextStop
import app.ouilearn.ui.components.showNow
import app.ouilearn.ui.components.tenseLabel
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.mistakes.BackBar
import app.ouilearn.ui.platform.rememberShareText
import app.ouilearn.ui.platform.setText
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
import app.ouilearn.ui.res.routine_share_get
import app.ouilearn.ui.res.routine_share_how
import app.ouilearn.ui.res.routine_share_long
import app.ouilearn.ui.res.routine_share_none
import app.ouilearn.ui.res.routine_share_privacy
import app.ouilearn.ui.res.routine_share_since
import app.ouilearn.ui.res.routine_share_texts
import app.ouilearn.ui.res.routine_share_unnamed
import app.ouilearn.ui.res.share_send
import app.ouilearn.ui.res.which_tense_link
import app.ouilearn.ui.res.words_link
import app.ouilearn.ui.theme.Spacing
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** A message to send with how many of the learner's own [texts] are in it. */
internal class ShareMessage(val text: String, val texts: Int = 0) {
    /** More than an app may hand to another on Android, and than most take. */
    val isTooLong: Boolean get() = text.length > MOST

    private companion object {
        const val MOST = 100_000
    }
}

/**
 * The message that carries [whole]: its name, a line for each step that anyone can read, how to use
 * it, the code, and after that the learner's own texts it asks for. Null until the titles in it are read.
 */
@Composable
private fun shareMessage(whole: Routine): ShareMessage? {
    val named = rememberNamed(whole) ?: return null
    // Nobody can do a step whose text is gone.
    val routine = whole.copy(items = whole.items.filterNot { it.step.isOwnText && it.step !in named })
    val today = routineViewModel().today.collectAsStateWithLifecycle().value?.today ?: return null
    val days = routine.items.filterNot { it.kind.named }.map { it.days ?: routine.days }.distinct()
    val lines = routine.items.map { item ->
        val title = named[item.step]?.title ?: kindLabel(item.kind)
        val what = when (item.kind) {
            RoutineKind.Topic -> stringResource(Res.string.routine_line_topic, title, amountText(item.kind, item.target).orEmpty())
            RoutineKind.NamedLesson -> stringResource(Res.string.routine_line_lesson, title)
            RoutineKind.NamedText -> stringResource(Res.string.routine_line_text, title)
            RoutineKind.Reviews, RoutineKind.NewWords -> stepName(item.step, emptyMap()).title
            RoutineKind.SmallWords -> listOfNotNull(stepName(item.step, emptyMap()).let { name -> if (name.detail == null) name.title else stringResource(Res.string.words_link, name.detail) }, amountText(item.kind, item.target)).joinToString(", ")
            RoutineKind.WhichTense -> listOfNotNull(stepName(item.step, emptyMap()).let { name -> if (name.detail == null) name.title else stringResource(Res.string.which_tense_link, name.detail) }, amountText(item.kind, item.target)).joinToString(", ")
            else -> listOfNotNull(stepName(item.step, emptyMap()).title, VerbTense.entries.firstOrNull { it.name == item.of }?.let { tenseLabel(it).replaceFirstChar(Char::lowercase) }, amountText(item.kind, item.target)).joinToString(", ")
        }
        "• " + when {
            item.kind.named -> stringResource(Res.string.routine_line, item.days?.singleOrNull()?.let { fromDay(it) } ?: stringResource(Res.string.routine_line_once), what)
            days.size > 1 -> stringResource(Res.string.routine_line, stepDays(item.days ?: routine.days), what)
            else -> what
        }
    }
    val name = routine.name ?: stringResource(Res.string.routine_share_unnamed)
    val how = howToUse(routine.items, Res.string.routine_share_how)
    val code = remember(routine, today) { RoutineCode.write(routine.sentOn(today)) }
    // Days that are the same for every step are said once, under the name.
    val heading = listOfNotNull(name, days.singleOrNull()?.let { stepDays(it) }).joinToString("\n")
    val texts = routine.items.mapNotNull { named[it.step]?.own }
    return ShareMessage((listOf(heading, lines.joinToString("\n"), how, code) + texts.map(OwnTextForm::write)).joinToString("\n\n"), texts.size)
}

/** Under the steps of a message: which version some of [items] need, where the app is, and [how] the message gets into it. */
@Composable
internal fun howToUse(items: List<RoutineItem>, how: StringResource): String {
    val since = items.mapNotNull { it.step.since }.maxOrNull()
    val install = "$SOURCE_URL/blob/main/docs/" + if (frenchUi()) "INSTALL.fr.md" else "INSTALL.md"
    return listOfNotNull(
        stringResource(how),
        since?.let { stringResource(Res.string.routine_share_since, it) },
        stringResource(Res.string.routine_share_get, install),
    ).joinToString("\n\n")
}

/** The routine in use with the number [beside] as a message to send, on a phone. */
@Composable
fun ShareRoutineScreen(beside: Int?, onBack: () -> Unit) {
    val settings by routineViewModel(beside = beside).settings.collectAsStateWithLifecycle()
    SharePage(stringResource(Res.string.routine_share), stringResource(Res.string.routine_share_body), settings?.let { shareMessage(it.routine) }, onBack, before = { TextsNotice(it) }) { Notices(it) }
}

/** That the learner's own texts are in the message, said over it, as it may be the longest part. */
@Composable
internal fun TextsNotice(message: ShareMessage) {
    if (message.texts > 0) Quiet(pluralStringResource(Res.plurals.routine_share_texts, message.texts, message.texts))
}

/** What to know before a routine is sent. */
@Composable
internal fun Notices(message: ShareMessage) {
    if (message.isTooLong) Text(stringResource(Res.string.routine_share_long), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
    Quiet(stringResource(Res.string.routine_share_privacy))
}

/** The whole of [shared], so that nothing is sent unseen, under [body] and what [before] adds to it and over the [notices], with the buttons to send it. */
@Composable
internal fun SharePage(title: String, body: String, shared: ShareMessage?, onBack: () -> Unit, before: @Composable (ShareMessage) -> Unit = {}, notices: @Composable (ShareMessage) -> Unit = {}) {
    val snackbar = remember { SnackbarHostState() }
    PageScaffold(topBar = { BackBar(title, onBack) }, snackbarHost = { MessageHost(snackbar) }) { padding ->
        val message = shared ?: return@PageScaffold
        val scroll = rememberScrollState()
        Column(Modifier.padding(padding).fillPage()) {
            ScrollCueBox(state = scroll, fadeColor = MaterialTheme.colorScheme.background, modifier = Modifier.weight(1f, fill = fillsPage).fillMaxWidth()) {
                Column(
                    Modifier.fillPage().verticalScroll(scroll).padding(start = Spacing.l, end = Spacing.l, top = Spacing.s, bottom = Spacing.xl),
                    verticalArrangement = Arrangement.spacedBy(Spacing.l),
                ) {
                    Text(body, style = MaterialTheme.typography.bodyLarge)
                    before(message)
                    Panel(Modifier.fillMaxWidth()) { Message(message.text, Modifier.padding(Spacing.l)) }
                    notices(message)
                }
            }
            SendButtons(message, snackbar, Modifier.pageFoot().fillMaxWidth().padding(start = Spacing.l, end = Spacing.l, top = Spacing.m, bottom = pageFootRoom))
        }
    }
}

/** The same message beside the routine on a wide page. It keeps its place when the last step is taken out. */
@Composable
internal fun SharePanel(routine: Routine, snackbar: SnackbarHostState, modifier: Modifier = Modifier) {
    val empty = routine.items.isEmpty()
    val message = if (empty) null else shareMessage(routine)
    Panel(modifier) {
        Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
            GroupHeading(stringResource(Res.string.routine_share))
            Text(stringResource(if (empty) Res.string.routine_share_none else Res.string.routine_share_body), style = MaterialTheme.typography.bodyMedium)
            if (message == null) return@Column
            TextsNotice(message)
            Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxWidth()) {
                Message(message.text, Modifier.padding(Spacing.m))
            }
            SendButtons(message, snackbar)
            Notices(message)
        }
    }
}

@Composable
private fun Message(message: String, modifier: Modifier) =
    SelectionContainer(modifier.selectableTextStop()) { Text(message, style = MaterialTheme.typography.bodyMedium) }

/** **Share** and **Copy the message**, or on a computer the second alone. */
@Composable
private fun SendButtons(message: ShareMessage, snackbar: SnackbarHostState, modifier: Modifier = Modifier) {
    val share = rememberShareText()
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val copied = stringResource(Res.string.routine_share_copied)
    val copy = {
        scope.launch {
            if (clipboard.setText(message.text)) snackbar.showNow(copied)
        }
        Unit
    }
    SideBySideOrStacked(modifier) {
        val copyText = stringResource(Res.string.routine_share_copy)
        if (share == null) {
            Button(onClick = copy, enabled = !message.isTooLong, shapes = pressShapes(), modifier = Modifier.heightIn(min = 48.dp)) { Text(copyText, textAlign = TextAlign.Center) }
        } else {
            PaleButton(copyText, enabled = !message.isTooLong, onClick = copy)
            Button(onClick = { if (!share(message.text)) copy() }, enabled = !message.isTooLong, shapes = pressShapes(), modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(Res.string.share_send)) }
        }
    }
}
