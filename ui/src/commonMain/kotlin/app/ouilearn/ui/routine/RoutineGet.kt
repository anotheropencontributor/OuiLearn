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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineCode
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.routine.RoutineStep
import app.ouilearn.core.routine.SharedRoutine
import app.ouilearn.data.hasRoomToUse
import app.ouilearn.ui.components.BarTitle
import app.ouilearn.ui.components.ChoiceChip
import app.ouilearn.ui.components.PLACE_INSET
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.Panel
import app.ouilearn.ui.components.PlaceDivider
import app.ouilearn.ui.components.ScreenBar
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.SideBySideOrStacked
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.components.bleed
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.tabLeavesField
import app.ouilearn.ui.mistakes.BackBar
import app.ouilearn.ui.notes.LocalOpenNotes
import app.ouilearn.ui.platform.BackHandler
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_close
import app.ouilearn.ui.res.routine_add_to_mine
import app.ouilearn.ui.res.routine_again_lesson
import app.ouilearn.ui.res.routine_again_text
import app.ouilearn.ui.res.routine_code_damaged
import app.ouilearn.ui.res.routine_code_newer
import app.ouilearn.ui.res.routine_code_none
import app.ouilearn.ui.res.routine_full
import app.ouilearn.ui.res.routine_get_note
import app.ouilearn.ui.res.routine_get_off
import app.ouilearn.ui.res.routine_kept
import app.ouilearn.ui.res.routine_left_out
import app.ouilearn.ui.res.routine_new
import app.ouilearn.ui.res.routine_paste
import app.ouilearn.ui.res.routine_paste_body
import app.ouilearn.ui.res.routine_paste_button
import app.ouilearn.ui.res.routine_paste_empty
import app.ouilearn.ui.res.routine_paste_field
import app.ouilearn.ui.res.routine_paste_show
import app.ouilearn.ui.res.routine_room
import app.ouilearn.ui.res.routine_same
import app.ouilearn.ui.res.routine_save_later
import app.ouilearn.ui.res.routine_screen_title
import app.ouilearn.ui.res.routine_share_unnamed
import app.ouilearn.ui.res.routine_use
import app.ouilearn.ui.res.routines_full
import app.ouilearn.ui.theme.Spacing
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * A routine someone sent. With a [code], which came as a shared text, it is shown at once. Without one the
 * learner pastes the message first. [onDone] leaves once the routine is used or its steps are added.
 */
@Composable
fun RoutineGetScreen(code: String?, onBack: () -> Unit, onDone: () -> Unit, onSaved: () -> Unit = onDone) {
    val vm = routineViewModel()
    var text by rememberSaveable { mutableStateOf(code.orEmpty()) }
    var asked by rememberSaveable { mutableStateOf(code) }
    val read by produceState<SharedRoutine?>(null, asked) { value = asked?.let { vm.read(it) } }
    val found = read as? SharedRoutine.Read
    if (found != null) {
        val back = if (code != null) onBack else ({ asked = null })
        val resumed = LocalLifecycleOwner.current.lifecycle.currentStateAsState().value.isAtLeast(Lifecycle.State.RESUMED)
        BackHandler(enabled = resumed && code == null, onBack = back)
        Preview(found, vm, back, onDone, onSaved)
        return
    }
    PasteScreen(
        text,
        onText = {
            text = kept(it)
            asked = null
        },
        problem = when (read) {
            SharedRoutine.None -> Res.string.routine_code_none
            SharedRoutine.Damaged -> Res.string.routine_code_damaged
            SharedRoutine.Newer -> Res.string.routine_code_newer
            else -> null
        },
        onShow = { asked = kept(it) },
        onBack = onBack,
    )
}

/** The page saves what is typed on it, and Android closes an app that saves too much. Of a very long text only the code is kept. */
private fun kept(text: String): String = if (text.length <= LONGEST) text else RoutineCode.find(text) ?: text.take(LONGEST)

private const val LONGEST = 20_000

@Composable
private fun PasteScreen(text: String, onText: (String) -> Unit, problem: StringResource?, onShow: (String) -> Unit, onBack: () -> Unit) {
    val clipboard = LocalClipboardManager.current
    var nothing by remember { mutableStateOf(false) }
    val said = if (nothing) Res.string.routine_paste_empty else problem
    PageScaffold(topBar = { BackBar(stringResource(Res.string.routine_paste), onBack) }) { padding ->
        val scroll = rememberScrollState()
        ScrollCueBox(state = scroll, fadeColor = MaterialTheme.colorScheme.background, modifier = Modifier.padding(padding).fillMaxSize().imePadding()) {
            Column(
                Modifier.fillMaxSize().verticalScroll(scroll).padding(start = Spacing.l, end = Spacing.l, top = Spacing.s, bottom = Spacing.xl),
                verticalArrangement = Arrangement.spacedBy(Spacing.l),
            ) {
                Text(stringResource(Res.string.routine_paste_body), style = MaterialTheme.typography.bodyLarge)
                OutlinedTextField(
                    value = text,
                    onValueChange = {
                        nothing = false
                        onText(it)
                    },
                    label = { Text(stringResource(Res.string.routine_paste_field)) },
                    isError = said != null,
                    supportingText = said?.let { { Text(stringResource(it), Modifier.semantics { liveRegion = LiveRegionMode.Polite }) } },
                    minLines = 5,
                    maxLines = 10,
                    // The code must stay as it was written.
                    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, capitalization = KeyboardCapitalization.None),
                    modifier = Modifier.fillMaxWidth().tabLeavesField(),
                )
                SideBySideOrStacked {
                    PaleButton(stringResource(Res.string.routine_paste_button)) {
                        val copied = clipboard.getText()?.text.orEmpty()
                        nothing = copied.isBlank()
                        if (!nothing) {
                            onText(copied)
                            onShow(copied)
                        }
                    }
                    Button(onClick = { nothing = false; onShow(text) }, enabled = text.isNotBlank(), shapes = pressShapes(), modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(stringResource(Res.string.routine_paste_show))
                    }
                }
            }
        }
    }
}

@Composable
private fun Preview(shared: SharedRoutine.Read, vm: RoutineViewModel, onClose: () -> Unit, onDone: () -> Unit, onSaved: () -> Unit) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val done by vm.done.collectAsStateWithLifecycle()
    val today by vm.today.collectAsStateWithLifecycle()
    val notes = LocalOpenNotes.current
    val names = rememberNamed(shared.routine)
    // Null until the learner chooses: a saved routine can have steps that were still to be done again.
    var chosen by rememberSaveable { mutableStateOf<List<String>?>(null) }
    // A saved routine is shown on this page too, and isn't new.
    val own = settings?.let { s -> (s.savedRoutines + s.routine).any { it.samePlanAs(shared.routine) } }
    val heading = own?.let { stringResource(if (it) Res.string.routine_screen_title else Res.string.routine_new) }.orEmpty()
    PageScaffold(topBar = {
        ScreenBar(heading, {}, onClose) { actions ->
            TopAppBar(
                title = { BarTitle(heading) },
                actions = actions,
                navigationIcon = {
                    val close = stringResource(Res.string.action_close)
                    Tip(close) { IconButton(onClick = onClose) { Icon(Icons.Outlined.Close, contentDescription = close) } }
                },
            )
        }
    }) { padding ->
        val s = settings ?: return@PageScaffold
        val finished = done ?: return@PageScaffold
        val named = names ?: return@PageScaffold
        val day = today?.today ?: return@PageScaffold
        // A topic, lesson, or text this version doesn't have can't be a step here.
        val plan = shared.routine.copy(items = shared.routine.items.filter { !it.kind.needsOf || it.step in named }).sanitized()
        val leftOut = shared.unknown + shared.routine.items.size - plan.items.size
        val mine = s.routine
        val new = plan.items.count { item -> mine.items.none { it.step == item.step } }
        val room = Routine.MAX_ITEMS - mine.items.size
        val same = mine.enabled && mine.samePlanAs(plan)
        val saved = s.savedRoutines.firstOrNull { it.samePlanAs(plan) }
        val left = saved ?: mine.takeIf { it.samePlanAs(plan) }
        val again = chosen ?: left?.items.orEmpty().filter { it.again }.map { it.step.key }
        val repeats = again.mapNotNullTo(HashSet()) { RoutineStep.ofKey(it) }
        val full = !s.hasRoomToUse(plan)
        val scroll = rememberScrollState()
        Column(Modifier.padding(padding).fillMaxSize()) {
            ScrollCueBox(state = scroll, fadeColor = MaterialTheme.colorScheme.background, modifier = Modifier.weight(1f).fillMaxWidth()) {
                Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(start = Spacing.l, end = Spacing.l, top = Spacing.s, bottom = Spacing.xl)) {
                    Text(plan.name ?: stringResource(Res.string.routine_share_unnamed), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
                    Column(Modifier.bleed(PLACE_INSET).padding(top = Spacing.m)) {
                        plan.items.forEachIndexed { i, item ->
                            if (i > 0) PlaceDivider()
                            val title = stepName(item.step, named.mapValues { it.value.title }).title
                            // As it is now, or will be once the routine is used: a day that has passed means at once.
                            val then = mine.items.firstOrNull { same && it.step == item.step } ?: item.resumedOn(day, left?.items?.firstOrNull { it.step == item.step })
                            StepLine(
                                item.kind.stepIcon,
                                title,
                                stepDetail(item, named, mine = false, done = item.step in finished),
                                days = itemDays(then, plan.days, day),
                            )
                            if (item.step in finished && !same) {
                                val on = item.step in repeats
                                val label = stringResource(if (item.kind == RoutineKind.NamedLesson) Res.string.routine_again_lesson else Res.string.routine_again_text)
                                ChoiceChip(
                                    selected = on,
                                    onClick = { chosen = if (on) again - item.step.key else again + item.step.key },
                                    label = { Text(label) },
                                    // Several can stand on the page, so a screen reader hears which one this is.
                                    modifier = Modifier.padding(start = PLACE_INSET + 36.dp, bottom = Spacing.s).semantics { contentDescription = "$label, $title" },
                                    tick = true,
                                )
                            }
                        }
                    }
                    Column(Modifier.padding(top = Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
                        if (leftOut > 0) Quiet(pluralStringResource(Res.plurals.routine_left_out, leftOut, leftOut))
                        if (same) {
                            Text(stringResource(Res.string.routine_same), style = MaterialTheme.typography.bodyLarge)
                        } else {
                            if (!mine.enabled) Quiet(stringResource(Res.string.routine_get_off))
                            Panel(Modifier.fillMaxWidth()) { Text(stringResource(Res.string.routine_get_note), Modifier.padding(Spacing.l), style = MaterialTheme.typography.bodyMedium) }
                        }
                    }
                }
            }
            if (!same && plan.items.isNotEmpty()) {
                Column(Modifier.padding(horizontal = Spacing.l, vertical = Spacing.m), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    val adds = new > 0 && room > 0
                    val saves = saved == null && s.savedRoutines.size < Routine.MAX_SAVED
                    Button(
                        onClick = {
                            vm.use(plan, repeats, notes)
                            onDone()
                        },
                        enabled = !full,
                        shapes = pressShapes(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) { Text(stringResource(Res.string.routine_use)) }
                    if (adds || saves) {
                        SideBySideOrStacked {
                            if (adds) {
                                PaleButton(stringResource(Res.string.routine_add_to_mine)) {
                                    vm.addAll(plan, repeats, notes)
                                    onDone()
                                }
                            }
                            if (saves) {
                                PaleButton(stringResource(Res.string.routine_save_later)) {
                                    vm.save(plan, notes)
                                    onSaved()
                                }
                            }
                        }
                    }
                    if (new > room) Quiet(if (room > 0) pluralStringResource(Res.plurals.routine_room, room, room) else stringResource(Res.string.routine_full, Routine.MAX_ITEMS))
                    Quiet(if (full) stringResource(Res.string.routines_full, Routine.MAX_SAVED) else stringResource(Res.string.routine_kept))
                }
            }
        }
    }
}
