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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EventRepeat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import app.ouilearn.core.routine.Course
import app.ouilearn.core.routine.CourseWeek
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineStep
import app.ouilearn.data.FirstWeeksOffer
import app.ouilearn.data.Settings
import app.ouilearn.data.hasRoomToUse
import app.ouilearn.ui.components.ComeInWith
import app.ouilearn.ui.components.GroupHeading
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.ui.components.PLACE_INSET
import app.ouilearn.ui.components.PageColumn
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.PlaceDivider
import app.ouilearn.ui.components.ReadableWidth
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.TWO_PANE_WIDTH
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.bleed
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.readingScale
import app.ouilearn.ui.notes.LocalOpenNotes
import app.ouilearn.ui.reading.CloseBar
import app.ouilearn.ui.reading.Foot
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.first_weeks_body
import app.ouilearn.ui.res.first_weeks_no
import app.ouilearn.ui.res.first_weeks_show
import app.ouilearn.ui.res.first_weeks_title
import app.ouilearn.ui.res.routine_first_weeks
import app.ouilearn.ui.res.routine_first_weeks_intro
import app.ouilearn.ui.res.routine_first_weeks_more
import app.ouilearn.ui.res.routine_first_weeks_note
import app.ouilearn.ui.res.routine_first_weeks_rhythm
import app.ouilearn.ui.res.routine_first_weeks_start
import app.ouilearn.ui.res.routine_new
import app.ouilearn.ui.res.routine_weeks_have
import app.ouilearn.ui.res.routines_full
import app.ouilearn.ui.theme.Spacing
import org.jetbrains.compose.resources.stringResource

/**
 * The plan for the first two weeks with every step of it, before anything changes. It is made on the day
 * it is shown and begins on that day, so unlike a routine someone sent it can't be saved for later.
 */
@Composable
fun FirstWeeksScreen(onClose: () -> Unit) {
    val vm = routineViewModel()
    val own by vm.own.collectAsStateWithLifecycle()
    val courses by vm.courses.collectAsStateWithLifecycle()
    val today = vm.today.collectAsStateWithLifecycle().value?.today
    val notes = LocalOpenNotes.current
    val name = stringResource(Res.string.routine_first_weeks)
    val about = listOf(stringResource(Res.string.routine_first_weeks_rhythm), stringResource(Res.string.routine_first_weeks_more))
    val plan by produceState<Course?>(null, today, name) { value = today?.let { vm.firstWeeks(it, name, about) } }
    val named = plan?.let { course -> rememberNamed(remember(course) { Routine(items = course.weeks.flatMap { it.items }) }) }
    // Whoever has seen it needn't be asked about it.
    LaunchedEffect(Unit) { vm.update(FirstWeeksOffer::answered) }
    ComeInWith(ready = named != null && own != null && courses != null)
    // One press keeps it, however quickly another follows.
    var pressed by remember { mutableStateOf(false) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val columns = LocalWideLayout.current && maxWidth >= TWO_PANE_WIDTH * readingScale()
        PageColumn(if (columns) WIDEST else ReadableWidth) {
            PageScaffold(topBar = { CloseBar(stringResource(Res.string.routine_new), onClose) }) { padding ->
                val s = own ?: return@PageScaffold
                val all = courses ?: return@PageScaffold
                val course = plan ?: return@PageScaffold
                val titles = named ?: return@PageScaffold
                // As it was found, also while the page closes after keeping a new one.
                val here = remember(course) { all.like(course)?.id }
                Column(Modifier.padding(padding).fillMaxSize()) {
                    Scrolling(Modifier.weight(1f).fillMaxWidth()) {
                        Text(fr(name), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
                        Quiet(stringResource(Res.string.routine_first_weeks_intro, s.startLevel.name), Modifier.padding(top = Spacing.xs))
                        if (here != null) Quiet(stringResource(Res.string.routine_weeks_have), Modifier.padding(top = Spacing.m))
                        if (columns) {
                            Row(Modifier.padding(top = Spacing.xl), horizontalArrangement = Arrangement.spacedBy(Spacing.xxl)) {
                                course.weeks.forEach { WeekPlan(it, titles, Modifier.weight(1f)) }
                            }
                        } else {
                            course.weeks.forEach { WeekPlan(it, titles, Modifier.padding(top = Spacing.xl)) }
                        }
                        ScrolledNote(stringResource(Res.string.routine_first_weeks_note))
                    }
                    Foot {
                        val room = s.hasRoomToUse(course.weeks.first().toUse(name, here.orEmpty()), all.hold(s.routine))
                        Button(
                            onClick = {
                                if (!pressed) {
                                    pressed = true
                                    vm.useSent(course, emptyMap(), here, course.weeks.first().number, notes)
                                    onClose()
                                }
                            },
                            enabled = room,
                            shapes = pressShapes(),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) { Text(stringResource(Res.string.routine_first_weeks_start), textAlign = TextAlign.Center) }
                        if (room) FootNote(stringResource(Res.string.routine_first_weeks_note)) else Quiet(stringResource(Res.string.routines_full, Routine.MAX_SAVED), align = TextAlign.Center)
                    }
                }
            }
        }
    }
}

/** What [week] is about and when it starts, and its steps with their days, in the order they come. */
@Composable
private fun WeekPlan(week: CourseWeek, named: Map<RoutineStep, Named>, modifier: Modifier) {
    val titles = named.mapValues { it.value.title }
    Column(modifier) {
        GroupHeading(weekTitle(week))
        weekStart(week)?.let { Quiet(it, Modifier.padding(top = 2.dp)) }
        Column(Modifier.bleed(PLACE_INSET).padding(top = Spacing.xs)) {
            week.items.forEachIndexed { i, item ->
                if (i > 0) PlaceDivider()
                StepLine(item.kind.stepIcon, stepName(item.step, titles).title, stepDetail(item, named, mine = false, done = false), days = itemDays(item, Routine.ALL_DAYS, today = null))
            }
        }
    }
}

/**
 * The one question about the plan, over Today and nowhere else, when [FirstWeeksOffer] says it's time. [onShow]
 * opens the plan. Either answer, or closing the dialog, ends the offer for good. The tour, the page about what
 * has moved, the offer of backups, and what was shared with the app all come before it.
 */
@Composable
internal fun FirstWeeksQuestion(settings: Settings, isTime: Boolean, onShow: () -> Unit, onAnswer: () -> Unit) {
    val container = appContainer()
    val notes = LocalOpenNotes.current
    val waiting by container.waitingTexts.current.collectAsStateWithLifecycle()
    val backups = container.backupOffer?.answered?.collectAsStateWithLifecycle()?.value ?: true
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    var answered by rememberSaveable { mutableStateOf(false) }
    val free = settings.tutorialSeen && settings.movedSeen && backups && waiting.isEmpty() && notes?.shared == null && notes?.notRead == null
    // Resumed is a page that has come in whole and has nothing over it.
    if (!isTime || answered || !free || !lifecycle.isAtLeast(Lifecycle.State.RESUMED)) return
    val answer = {
        answered = true
        onAnswer()
    }
    FirstWeeksDialog(settings.startLevel.name, onShow = { answer(); onShow() }, onNo = answer)
}

@Composable
private fun FirstWeeksDialog(level: String, onShow: () -> Unit, onNo: () -> Unit) {
    AlertDialog(
        onDismissRequest = onNo,
        icon = { Icon(Icons.Outlined.EventRepeat, contentDescription = null) },
        title = { Text(stringResource(Res.string.first_weeks_title)) },
        text = {
            val scroll = rememberScrollState()
            ScrollCueBox(state = scroll, fadeColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Column(Modifier.verticalScroll(scroll)) { Text(stringResource(Res.string.first_weeks_body, level)) }
            }
        },
        confirmButton = { TextButton(onClick = onShow) { Text(stringResource(Res.string.first_weeks_show)) } },
        dismissButton = { TextButton(onClick = onNo) { Text(stringResource(Res.string.first_weeks_no)) } },
    )
}
