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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineItem
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.routine.RoutineStep
import app.ouilearn.core.smallwords.WordGroup
import app.ouilearn.core.text.VerbTense
import app.ouilearn.core.whichtense.TenseGroup
import app.ouilearn.data.Settings
import app.ouilearn.ui.components.BarButton
import app.ouilearn.ui.components.ComeInWith
import app.ouilearn.ui.components.EndOrUnder
import app.ouilearn.ui.components.GroupHeading
import app.ouilearn.ui.components.InWindow
import app.ouilearn.ui.components.LocalPageWindow
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.Panel
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.SideSteps
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.components.WindowSize
import app.ouilearn.ui.components.bleed
import app.ouilearn.ui.components.detailLine
import app.ouilearn.ui.components.fillPage
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.pageFootRoom
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.tenseHint
import app.ouilearn.ui.components.tenseLabel
import app.ouilearn.ui.mistakes.BackBar
import app.ouilearn.ui.notes.LocalOpenNotes
import app.ouilearn.ui.platform.BackHandler
import app.ouilearn.ui.platform.DayNameStyle
import app.ouilearn.ui.platform.dayName
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_close
import app.ouilearn.ui.res.action_save
import app.ouilearn.ui.res.routine_about_answers
import app.ouilearn.ui.res.routine_about_culture
import app.ouilearn.ui.res.routine_about_lesson
import app.ouilearn.ui.res.routine_about_lessons
import app.ouilearn.ui.res.routine_about_phrases
import app.ouilearn.ui.res.routine_about_rounds
import app.ouilearn.ui.res.routine_about_tense
import app.ouilearn.ui.res.routine_about_text
import app.ouilearn.ui.res.routine_about_text_check
import app.ouilearn.ui.res.routine_about_texts
import app.ouilearn.ui.res.routine_about_topic
import app.ouilearn.ui.res.routine_about_which_tense
import app.ouilearn.ui.res.routine_about_words
import app.ouilearn.ui.res.routine_all_tenses
import app.ouilearn.ui.res.routine_all_words
import app.ouilearn.ui.res.routine_cards_hint
import app.ouilearn.ui.res.routine_change
import app.ouilearn.ui.res.routine_days
import app.ouilearn.ui.res.routine_days_hint
import app.ouilearn.ui.res.routine_each_day
import app.ouilearn.ui.res.routine_every_day
import app.ouilearn.ui.res.routine_first_day
import app.ouilearn.ui.res.routine_first_day_new
import app.ouilearn.ui.res.routine_first_day_none
import app.ouilearn.ui.res.routine_first_day_waits
import app.ouilearn.ui.res.routine_full
import app.ouilearn.ui.res.routine_how_much
import app.ouilearn.ui.res.routine_label_answers
import app.ouilearn.ui.res.routine_label_phrases
import app.ouilearn.ui.res.routine_label_rounds
import app.ouilearn.ui.res.routine_label_words
import app.ouilearn.ui.res.routine_lesson_finished
import app.ouilearn.ui.res.routine_open_lesson
import app.ouilearn.ui.res.routine_open_text
import app.ouilearn.ui.res.routine_right_away
import app.ouilearn.ui.res.routine_step_in
import app.ouilearn.ui.res.routine_step_in_unnamed
import app.ouilearn.ui.res.routine_step_in_week
import app.ouilearn.ui.res.routine_step_in_week_unnamed
import app.ouilearn.ui.res.routine_step_remove
import app.ouilearn.ui.res.routine_tense
import app.ouilearn.ui.res.routine_text_read
import app.ouilearn.ui.res.routine_topic
import app.ouilearn.ui.res.routine_until_finished
import app.ouilearn.ui.res.routine_until_read
import app.ouilearn.ui.res.routine_week_again_lesson
import app.ouilearn.ui.res.routine_week_again_text
import app.ouilearn.ui.res.routine_week_cards
import app.ouilearn.ui.res.routine_week_first_none
import app.ouilearn.ui.res.routine_words
import app.ouilearn.ui.res.settings_daily_goal
import app.ouilearn.ui.res.settings_new_per_day
import app.ouilearn.ui.res.today_lesson
import app.ouilearn.ui.res.today_text
import app.ouilearn.ui.smallwords.help
import app.ouilearn.ui.smallwords.title
import app.ouilearn.ui.theme.Spacing
import app.ouilearn.ui.whichtense.title
import kotlinx.datetime.DayOfWeek
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * What is open on the pages of a routine: the [number] of the one shown, or of its week, what the routine is
 * [called] and what it [asks] for, the [key] of a step, and whether another is being chosen for that step. A page keeps it for all its layouts, or folding a phone
 * would show the step that was open before.
 */
@Stable
internal class OpenStep(number: Int?, key: String?, picking: Boolean = false, called: String? = null, asks: String? = null, adding: Boolean = false) {
    var number by mutableStateOf(number)
    var called by mutableStateOf(called)
    var asks by mutableStateOf(asks)
    var key by mutableStateOf(key)
    var picking by mutableStateOf(picking)

    /** Whether a step is being added to the week instead. */
    var adding by mutableStateOf(adding)
    val step: RoutineStep? get() = key?.let(RoutineStep::ofKey)

    fun replace(new: RoutineStep) {
        key = new.key
        picking = false
    }
}

@Composable
internal fun rememberOpenStep(number: Int?, key: String?): OpenStep =
    rememberSaveable(saver = listSaver({ listOf(it.number, it.key, it.picking, it.called, it.asks, it.adding) }, { OpenStep(it[0] as Int?, it[1] as String?, it[2] as Boolean, it[3] as String?, it[4] as String?, it.getOrNull(5) == true) })) { OpenStep(number, key) }

/** The step that is open [at] the routine, or in a [week] that is kept: what it asks for, how much of it, and what counts. [onOpen] opens its lesson or text. */
@Composable
internal fun RoutineStepScreen(at: OpenStep, onBack: () -> Unit, week: WeekOf? = null, beside: Int? = null, onOpen: (RoutineStep) -> Unit) {
    val vm = routineViewModel(week, beside)
    // Choosing another tense or lesson makes it another step, on the same page.
    val open = at.step ?: return
    week?.let { BackWhenGone(vm, it, onBack) }
    SideSteps(if (at.picking) 1 else 0, open, "step") { shown, step ->
        if (shown == 1) ReplaceStepPage(step, vm, onBack = { at.picking = false }, at::replace)
        else StepPage(step, vm, onBack, week, onPick = { at.picking = true }, onOpen)
    }
}

@Composable
private fun StepPage(step: RoutineStep, vm: RoutineViewModel, onBack: () -> Unit, week: WeekOf?, onPick: () -> Unit, onOpen: (RoutineStep) -> Unit) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val own by vm.own.collectAsStateWithLifecycle()
    val notes = LocalOpenNotes.current
    ComeInWith(ready = settings != null && own != null)
    PageScaffold(
        topBar = {
            BackBar(settings?.let { stepTitle(it, step) }.orEmpty(), onBack) {
                val remove = stringResource(Res.string.routine_step_remove)
                val act = {
                    vm.remove(step, notes)
                    onBack()
                }
                BarButton(remove, "trash", onClick = act) {
                    Tip(remove) { IconButton(onClick = act) { Icon(Icons.Outlined.Delete, contentDescription = remove) } }
                }
            }
        },
    ) { padding ->
        val s = settings ?: return@PageScaffold
        val scroll = rememberScrollState()
        ScrollCueBox(state = scroll, fadeColor = MaterialTheme.colorScheme.background, modifier = Modifier.padding(padding).fillMaxSize()) {
            Column(
                Modifier.fillMaxSize().verticalScroll(scroll).padding(start = Spacing.l, end = Spacing.l, top = Spacing.s, bottom = Spacing.xl),
                verticalArrangement = Arrangement.spacedBy(Spacing.xl),
            ) {
                Quiet(stepPlace(s.routine, vm))
                StepParts(s, step, vm, inPanel = false, onOpen, onPick)
            }
        }
    }
}

/**
 * A step that is being set up, as [item] has it so far. It is in the routine only once it is saved, so [onChange]
 * keeps every choice until then. [onPick] chooses another tense, topic, lesson, or text.
 */
@Composable
internal fun NewStepPage(item: RoutineItem, vm: RoutineViewModel, onChange: (RoutineItem) -> Unit, onBack: () -> Unit, onPick: () -> Unit, onOpen: (RoutineStep) -> Unit, onSave: () -> Unit) {
    val resumed = LocalLifecycleOwner.current.lifecycle.currentStateAsState().value.isAtLeast(Lifecycle.State.RESUMED)
    BackHandler(enabled = resumed, onBack = onBack)
    InWindow(typed = true, inner = true, size = WindowSize.Regular)
    val settings by vm.settings.collectAsStateWithLifecycle()
    val today by vm.today.collectAsStateWithLifecycle()
    val inUse = vm.own.collectAsStateWithLifecycle().value?.routinesInUse.orEmpty()
    // The page is still in sight while it leaves, when the routine has the step already.
    var saved by remember { mutableStateOf(false) }
    val routine = settings?.routine
    val room = saved || routine == null || routine.items.size < Routine.MAX_ITEMS || routine.items.any { it.step == item.step }
    val step = item.step
    // Another page over a window closes it, and what was chosen here with it.
    val canOpen = LocalPageWindow.current == null
    PageScaffold(
        topBar = { BackBar(settings?.let { stepTitle(it, step) }.orEmpty(), onBack) },
        bottomBar = {
            Button(
                onClick = {
                    if (!saved) {
                        saved = true
                        onSave()
                    }
                },
                enabled = routine != null && room,
                shapes = pressShapes(),
                modifier = Modifier.navigationBarsPadding().padding(start = Spacing.l, end = Spacing.l, top = Spacing.m, bottom = pageFootRoom).fillMaxWidth().heightIn(min = 48.dp),
            ) { Text(stringResource(Res.string.action_save)) }
        },
    ) { padding ->
        val s = settings ?: return@PageScaffold
        val scroll = rememberScrollState()
        ScrollCueBox(state = scroll, fadeColor = MaterialTheme.colorScheme.background, modifier = Modifier.padding(padding).fillPage()) {
            Column(
                Modifier.fillPage().verticalScroll(scroll).padding(start = Spacing.l, end = Spacing.l, top = Spacing.s, bottom = Spacing.l),
                verticalArrangement = Arrangement.spacedBy(Spacing.xl),
            ) {
                if (!room) Quiet(stringResource(Res.string.routine_full, Routine.MAX_ITEMS))
                // With one routine in use there is no other that it could go to.
                if (vm.week != null || s.routine.name != null || inUse.size > 1) Quiet(stepPlace(s.routine, vm))
                val days = s.routine.daysOf(item)
                val changes = StepChanges(
                    amount = { onChange(item.copy(target = stepper(item.kind).next(item.target, it))) },
                    day = { onChange(item.copy(days = days.toggled(it))) },
                    everyDay = { onChange(item.copy(days = Routine.ALL_DAYS)) },
                    startOn = { day ->
                        // Today is no day to wait for, except in a week, which can be used on any.
                        val now = today?.today.takeIf { vm.week == null }
                        val waits = if (day == null || now == null) day else item.startingOn(day, now).waitsFor(now)
                        onChange(item.copy(days = waits?.let(::setOf)))
                    },
                    again = { onChange(item.copy(again = it)) },
                )
                StepFields(s, item, days, item.days?.singleOrNull(), finished = false, inWeek = vm.week != null, inPanel = false, changes, onOpen = if (canOpen) ({ onOpen(step) }) else null, onPick, atOnce = Res.string.routine_first_day_new)
            }
        }
    }
}

/** The [routine] on the pages of [vm] that a step is in, or the week of it. */
@Composable
private fun stepPlace(routine: Routine, vm: RoutineViewModel): String {
    val inUse = vm.own.collectAsStateWithLifecycle().value?.routinesInUse.orEmpty()
    val name = routine.name
    val week = vm.week
    return when {
        week != null -> if (name != null) fr(stringResource(Res.string.routine_step_in_week, week.week, name)) else stringResource(Res.string.routine_step_in_week_unnamed, week.week)
        name != null || inUse.count { it.name == null } > 1 -> fr(stringResource(Res.string.routine_step_in, routineName(routine, inUse)))
        else -> stringResource(Res.string.routine_step_in_unnamed)
    }
}

/** The step that is open beside the routine on a wide page. */
@Composable
internal fun StepPanel(s: Settings, step: RoutineStep, vm: RoutineViewModel, onOpen: (RoutineStep) -> Unit, onPick: () -> Unit, onClose: () -> Unit) {
    val notes = LocalOpenNotes.current
    val title = stepTitle(s, step)
    Panel(Modifier.fillMaxWidth().semantics { paneTitle = title }) {
        Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.l)) {
            Row(Modifier.bleed(Spacing.s).padding(start = Spacing.s), verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f).semantics { heading() })
                val remove = stringResource(Res.string.routine_step_remove)
                val removes = {
                    vm.remove(step, notes)
                    onClose()
                }
                Tip(remove) { IconButton(onClick = removes) { Icon(Icons.Outlined.Delete, contentDescription = remove) } }
                val close = stringResource(Res.string.action_close)
                Tip(close) { IconButton(onClick = onClose) { Icon(Icons.Outlined.Close, contentDescription = close) } }
            }
            if (vm.week != null) Quiet(stepPlace(s.routine, vm))
            StepParts(s, step, vm, inPanel = true, onOpen, onPick)
        }
    }
}

/** The list to choose another tense, topic, lesson, or text from, for [step]. */
@Composable
internal fun ReplaceStepPage(step: RoutineStep, vm: RoutineViewModel, onBack: () -> Unit, onReplaced: (RoutineStep) -> Unit) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val done by vm.done.collectAsStateWithLifecycle()
    PickPage(
        step.kind,
        taken = settings?.routine?.items.orEmpty().mapTo(HashSet()) { it.step },
        done = done.orEmpty(),
        onBack = onBack,
    ) { new ->
        vm.replace(step, new)
        onReplaced(new)
    }
}

/** [step] as the routine has it, with the daily goal in it. One that was just taken out stays as it was named while its page closes. */
private fun itemOf(s: Settings, step: RoutineStep): RoutineItem =
    s.routine.withLinked(s.dailyGoal, s.newPerDay).items.firstOrNull { it.step == step } ?: RoutineItem(step.kind, of = step.of)

@Composable
private fun stepTitle(s: Settings, step: RoutineStep): String =
    stepName(step, rememberNamed(Routine(items = listOf(itemOf(s, step)))).orEmpty().mapValues { it.value.title }).title

@Composable
private fun StepParts(s: Settings, step: RoutineStep, vm: RoutineViewModel, inPanel: Boolean, onOpen: (RoutineStep) -> Unit, onPick: () -> Unit) {
    val done by vm.done.collectAsStateWithLifecycle()
    val today by vm.today.collectAsStateWithLifecycle()
    // What was just taken out keeps its numbers and days too, or they would jump back to where they began.
    val last = remember(step) { arrayOfNulls<Pair<RoutineItem, Set<Int>>>(1) }
    val there = s.routine.items.any { it.step == step }
    val (item, days) = last[0]?.takeUnless { there } ?: itemOf(s, step).let { it to s.routine.daysOf(it) }.also { last[0] = it }
    val finished = vm.week == null && !item.again && step in done.orEmpty()
    val first = if (vm.week != null) item.days?.singleOrNull() else today?.let { item.waitsFor(it.today, s.routine.course != null) }
    val changes = StepChanges({ vm.nudge(step, it) }, { vm.toggleDay(step, it) }, { vm.everyDay(step) }, { vm.startOn(step, it) }, { vm.again(step, it) })
    StepFields(s, item, days, first, finished, inWeek = vm.week != null, inPanel, changes, onOpen = { onOpen(step) }, onPick)
}

/** What can be changed in a step: one more or less, a day on or off, every day, the day it waits for, and whether to do it again. */
private class StepChanges(val amount: (up: Boolean) -> Unit, val day: (Int) -> Unit, val everyDay: () -> Unit, val startOn: (Int?) -> Unit, val again: (Boolean) -> Unit)

/** What [item] asks for, how much of it, its [days] or the one it waits for [first], and what counts. [atOnce] says that a lesson or text waits for none. */
@Composable
private fun StepFields(
    s: Settings, item: RoutineItem, days: Set<Int>, first: Int?, finished: Boolean, inWeek: Boolean, inPanel: Boolean, changes: StepChanges, onOpen: (() -> Unit)?, onPick: () -> Unit,
    atOnce: StringResource = Res.string.routine_first_day_none,
) {
    val step = item.step
    val named = rememberNamed(Routine(items = listOf(item)))
    if (step.kind.takesOf || step.kind.needsOf) {
        What(step, named?.get(step), finished, inPanel, onOpen, onChange = onPick)
    }
    // The daily goal and the new cards a day are the learner's own, whatever the week.
    val theirs = inWeek && step.kind.linked
    if (!step.kind.named) {
        if (!theirs) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
                GroupHeading(stringResource(Res.string.routine_how_much))
                Amount(amountLabel(step.kind), stringResource(Res.string.routine_each_day).takeIf { !step.kind.linked }, item.target, stepper(step.kind), onNudge = changes.amount)
            }
        }
        StepDays(days, onToggle = changes.day, onAll = changes.everyDay)
    } else if (inWeek) {
        FirstDay(first, Res.string.routine_week_first_none, changes.startOn)
        val again = if (step.kind == RoutineKind.NamedLesson) Res.string.routine_week_again_lesson else Res.string.routine_week_again_text
        SwitchRow(stringResource(again), item.again, onChange = changes.again)
    } else if (!finished) {
        FirstDay(first, atOnce, changes.startOn)
    }
    Part(inPanel) { Text(stringResource(if (theirs) Res.string.routine_week_cards else about(step, s.autoMarkReadings)), Modifier.padding(Spacing.l), style = MaterialTheme.typography.bodyLarge) }
}

/** A panel, or on another panel a sheet in the colour of the page. */
@Composable
private fun Part(inPanel: Boolean, content: @Composable () -> Unit) {
    if (inPanel) Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.background, content = content)
    else Panel(Modifier.fillMaxWidth()) { content() }
}

@Composable
private fun StepDays(days: Set<Int>, onToggle: (Int) -> Unit, onAll: () -> Unit) {
    Column {
        DaysPart(Res.string.routine_days, Res.string.routine_every_day.takeIf { days != Routine.ALL_DAYS }, onAll, days, onToggle, stepDaysInFull(days))
        Quiet(stringResource(Res.string.routine_days_hint), Modifier.padding(top = Spacing.xs))
    }
}

/** The [day] that a lesson or text waits for, or null when it is asked for at once, as [none] says. */
@Composable
private fun FirstDay(day: Int?, none: StringResource, onPick: (Int?) -> Unit) = DaysPart(
    Res.string.routine_first_day,
    Res.string.routine_right_away.takeIf { day != null },
    onReset = { onPick(null) },
    days = setOfNotNull(day),
    onDay = { onPick(it.takeIf { picked -> picked != day }) },
    said = if (day == null) stringResource(none) else fr(stringResource(Res.string.routine_first_day_waits, dayName(DayOfWeek(day), DayNameStyle.Full))),
)

@Composable
private fun DaysPart(title: StringResource, reset: StringResource?, onReset: () -> Unit, days: Set<Int>, onDay: (Int) -> Unit, said: String) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        EndOrUnder(
            end = {
                if (reset != null) {
                    TextButton(onClick = onReset, contentPadding = PaddingValues(0.dp), modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(stringResource(reset), style = MaterialTheme.typography.titleMedium)
                    }
                }
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            under = 0.dp,
        ) { GroupHeading(stringResource(title)) }
        DayButtons(days, Modifier.bleed(DAY_INSET), fill = true, onToggle = onDay)
        Text(said, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    }
}

/** The tense, group, topic, lesson, or text of [step], and **Change**. A lesson or text can be opened from here too. */
@Composable
private fun What(step: RoutineStep, named: Named?, finished: Boolean, inPanel: Boolean, onOpen: (() -> Unit)?, onChange: () -> Unit) {
    val lesson = step.kind == RoutineKind.NamedLesson
    val (heading, title, detail) = when (step.kind) {
        RoutineKind.Conjugation -> {
            val tense = VerbTense.entries.firstOrNull { it.name == step.of }
            Triple(Res.string.routine_tense, tense?.let { tenseLabel(it) } ?: stringResource(Res.string.routine_all_tenses), tense?.let { tenseHint(it) }?.let { detailLine(it) })
        }
        RoutineKind.SmallWords -> {
            val group = WordGroup.of(step.of)
            Triple(Res.string.routine_words, stringResource(group?.title ?: Res.string.routine_all_words), group?.let { stringResource(it.help) })
        }
        RoutineKind.WhichTense -> {
            val group = TenseGroup.of(step.of)
            Triple(Res.string.routine_words, stringResource(group?.title ?: Res.string.routine_all_words), group?.let { fr(it.example.first) })
        }
        RoutineKind.Topic -> Triple(Res.string.routine_topic, named?.title ?: kindLabel(step.kind), null)
        else -> Triple(
            if (lesson) Res.string.today_lesson else Res.string.today_text,
            named?.title ?: kindLabel(step.kind),
            listOfNotNull(
                named?.level?.name,
                stringResource(
                    when {
                        finished -> if (lesson) Res.string.routine_lesson_finished else Res.string.routine_text_read
                        else -> if (lesson) Res.string.routine_until_finished else Res.string.routine_until_read
                    },
                ),
            ).joinToString(" · "),
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
        GroupHeading(stringResource(heading))
        Part(inPanel) {
            Column {
                Row(Modifier.padding(start = Spacing.l, end = Spacing.xs, top = Spacing.m, bottom = Spacing.m), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.titleMedium)
                        if (detail != null) Quiet(detail)
                    }
                    TextButton(onClick = onChange, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(Res.string.routine_change)) }
                }
                // A text whose name isn't known is gone, such as one of the learner's own that was deleted.
                if (step.kind.named && named != null && onOpen != null) {
                    PaleButton(stringResource(if (lesson) Res.string.routine_open_lesson else Res.string.routine_open_text), Modifier.padding(start = Spacing.l, end = Spacing.l, bottom = Spacing.l), onClick = onOpen)
                }
            }
        }
    }
}

@Composable
private fun amountLabel(kind: RoutineKind): String = when (kind) {
    RoutineKind.Reviews -> stringResource(Res.string.settings_daily_goal)
    RoutineKind.NewWords -> stringResource(Res.string.settings_new_per_day)
    RoutineKind.Topic -> stringResource(Res.string.routine_label_words)
    RoutineKind.Mistakes -> stringResource(Res.string.routine_label_rounds)
    RoutineKind.Situations -> stringResource(Res.string.routine_label_phrases)
    RoutineKind.Lessons, RoutineKind.Readings, RoutineKind.Culture, RoutineKind.NamedLesson, RoutineKind.NamedText -> kindLabel(kind)
    else -> stringResource(Res.string.routine_label_answers)
}

/** What counts for [step]. A text is read at its end, or with [marksTexts] off when the learner says so. */
private fun about(step: RoutineStep, marksTexts: Boolean): StringResource = when (step.kind) {
    RoutineKind.Reviews, RoutineKind.NewWords -> Res.string.routine_cards_hint
    RoutineKind.Conjugation -> if (step.of == null) Res.string.routine_about_answers else Res.string.routine_about_tense
    RoutineKind.SmallWords -> if (step.of == null) Res.string.routine_about_answers else Res.string.routine_about_words
    RoutineKind.WhichTense -> if (step.of == null) Res.string.routine_about_answers else Res.string.routine_about_which_tense
    RoutineKind.LeOuLa, RoutineKind.Expressions, RoutineKind.Constructions, RoutineKind.LinkingWords -> Res.string.routine_about_answers
    RoutineKind.Topic -> Res.string.routine_about_topic
    RoutineKind.Lessons -> Res.string.routine_about_lessons
    RoutineKind.Readings -> Res.string.routine_about_texts
    RoutineKind.Culture -> Res.string.routine_about_culture
    RoutineKind.Mistakes -> Res.string.routine_about_rounds
    RoutineKind.Situations -> Res.string.routine_about_phrases
    RoutineKind.NamedLesson -> Res.string.routine_about_lesson
    RoutineKind.NamedText -> if (marksTexts) Res.string.routine_about_text else Res.string.routine_about_text_check
}
