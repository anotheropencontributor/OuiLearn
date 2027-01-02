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

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.core.routine.Course
import app.ouilearn.core.routine.ReadyMade
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineCode
import app.ouilearn.core.routine.RoutineStep
import app.ouilearn.data.KeptCourse
import app.ouilearn.data.Settings
import app.ouilearn.data.freeNumber
import app.ouilearn.data.weekInUse
import app.ouilearn.ui.components.Chevron
import app.ouilearn.ui.components.ComeInWith
import app.ouilearn.ui.components.GroupHeading
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.ui.components.PLACE_INSET
import app.ouilearn.ui.components.PageColumn
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.Panel
import app.ouilearn.ui.components.PanelButtons
import app.ouilearn.ui.components.PlaceDivider
import app.ouilearn.ui.components.ReadableWidth
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.StillReading
import app.ouilearn.ui.components.TWO_PANE_WIDTH
import app.ouilearn.ui.components.WholeWords
import app.ouilearn.ui.components.bleed
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.middleDrop
import app.ouilearn.ui.components.panelOutline
import app.ouilearn.ui.components.readingScale
import app.ouilearn.ui.components.rememberFoldColumns
import app.ouilearn.ui.components.shownAtFirst
import app.ouilearn.ui.mistakes.BackBar
import app.ouilearn.ui.notes.LocalOpenNotes
import app.ouilearn.ui.notes.OpenNotes
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_delete
import app.ouilearn.ui.res.routine_empty
import app.ouilearn.ui.res.routine_first_weeks
import app.ouilearn.ui.res.routine_first_weeks_line
import app.ouilearn.ui.res.routine_in_use
import app.ouilearn.ui.res.routine_more_steps
import app.ouilearn.ui.res.routine_new
import app.ouilearn.ui.res.routine_off
import app.ouilearn.ui.res.routine_paste
import app.ouilearn.ui.res.routine_pause
import app.ouilearn.ui.res.routine_put_first
import app.ouilearn.ui.res.routine_ready_expressions
import app.ouilearn.ui.res.routine_ready_gender
import app.ouilearn.ui.res.routine_ready_small_words
import app.ouilearn.ui.res.routine_ready_texts
import app.ouilearn.ui.res.routine_ready_verbs
import app.ouilearn.ui.res.routine_rename
import app.ouilearn.ui.res.routine_steps_count
import app.ouilearn.ui.res.routine_title
import app.ouilearn.ui.res.routine_week
import app.ouilearn.ui.res.routines_active
import app.ouilearn.ui.res.routines_full
import app.ouilearn.ui.res.routines_more
import app.ouilearn.ui.res.routines_most_mine
import app.ouilearn.ui.res.routines_none
import app.ouilearn.ui.res.routines_none_saved
import app.ouilearn.ui.res.routines_note
import app.ouilearn.ui.res.routines_off
import app.ouilearn.ui.res.routines_ready
import app.ouilearn.ui.res.routines_saved
import app.ouilearn.ui.res.routines_step_days
import app.ouilearn.ui.res.routines_title
import app.ouilearn.ui.res.routines_together
import app.ouilearn.ui.res.routines_unnamed
import app.ouilearn.ui.theme.Spacing
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The routine in use, the saved ones, and a few to start from. A wide page has the last two side by side,
 * each routine with its steps, so that they can be compared without opening them.
 * [onOpen] shows one, from its code, before anything changes, [onCourse] one in weeks, from its ID, and
 * [onFirstWeeks] the plan for the first two weeks. [onInUse] opens the page of one in use, by its number.
 */
@Composable
fun RoutinesScreen(onBack: () -> Unit, onOpen: (code: String) -> Unit, onCourse: (id: String) -> Unit, onPaste: () -> Unit, onFirstWeeks: () -> Unit, onInUse: (Int?) -> Unit) {
    val vm = routineViewModel()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val courses by vm.courses.collectAsStateWithLifecycle()
    // The one being renamed, by the ID of one in weeks, the [inUseKey] of one in use, or the [renameKey] of another. The dialog stands
    // outside the columns, or a phone turned while a name is typed would empty it.
    var renamed by rememberSaveable { mutableStateOf<String?>(null) }
    // The page waits for the names of topics, lessons, and texts, rather than changing them under the eyes.
    val firstWeeks = stringResource(Res.string.routine_first_weeks)
    val kept = courses?.like(Course(firstWeeks, emptyList()))?.course?.weeks?.flatMap { it.items }
    val plans = remember(settings?.savedRoutines, settings?.routinesInUse, settings?.startLevel, courses != null, kept) {
        settings?.takeIf { courses != null }?.let { s ->
            Routine(items = (s.savedRoutines + s.routinesInUse).flatMap { it.items } + kept.orEmpty() + ReadyMade.of(s.startLevel).flatMap { it.routine(s.startLevel, "").items })
        }
    }
    val named = plans?.let { rememberNamed(it) }
    val titles = named?.mapValues { it.value.title }
    // Once the learner has the plan, it is among the saved ones. One from another level leaves room for one at this level.
    val offersPlan = kept == null || kept.none { named?.get(it.step)?.level == settings?.startLevel }
    ComeInWith(ready = settings != null && courses != null && titles != null)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val columns = LocalWideLayout.current && maxWidth >= TWO_PANE_WIDTH * readingScale()
        PageColumn(if (columns) WIDEST else ReadableWidth) {
            PageScaffold(topBar = { BackBar(stringResource(Res.string.routines_title), onBack) }) { padding ->
                val s = settings ?: return@PageScaffold
                val weeks = courses ?: return@PageScaffold StillReading(padding)
                val names = titles ?: return@PageScaffold StillReading(padding)
                val scroll = rememberScrollState()
                ScrollCueBox(state = scroll, fadeColor = MaterialTheme.colorScheme.background, modifier = Modifier.padding(padding).fillMaxSize()) {
                    Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(start = Spacing.l, end = Spacing.l, top = Spacing.s, bottom = Spacing.xl)) {
                        if (s.besideRoutines.isEmpty()) InUseNow(s.routine)
                        else SeveralInUse(s, names, vm, columns, onInUse) { one -> renamed = one.course?.takeIf { id -> weeks.any { it.id == id } } ?: one.inUseKey }
                        if (columns) {
                            val sides = rememberFoldColumns(Spacing.xxl)
                            Row(Modifier.padding(top = Spacing.xl).then(sides.modifier), horizontalArrangement = Arrangement.spacedBy(sides.gap)) {
                                Saved(s, weeks, names, vm, columns, onBack, onOpen, onCourse, onPaste, onInUse, { renamed = it }, Modifier.weight(sides.first))
                                Ready(s, offersPlan, names, columns, onOpen, onFirstWeeks, Modifier.weight(sides.second))
                            }
                        } else {
                            Saved(s, weeks, names, vm, columns, onBack, onOpen, onCourse, onPaste, onInUse, { renamed = it }, Modifier.padding(top = Spacing.xl))
                            Ready(s, offersPlan, names, columns, onOpen, onFirstWeeks, Modifier.padding(top = Spacing.l))
                        }
                        Quiet(stringResource(Res.string.routines_note), Modifier.padding(top = Spacing.l))
                    }
                }
            }
        }
    }
    renamed?.let { key ->
        val course = courses?.firstOrNull { it.id == key }
        val used = settings?.routinesInUse?.firstOrNull { it.inUseKey == key }
        val routine = settings?.savedRoutines?.firstOrNull { it.renameKey == key }
        if (course == null && used == null && routine == null) return@let
        RenameDialog((if (course != null) course.course.name else (used ?: routine)?.name).orEmpty(), onDismiss = { renamed = null }) { name ->
            renamed = null
            if (course != null) vm.renameCourse(course.id, name) else if (used != null) vm.renameInUse(used, name) else if (routine != null) vm.rename(routine, name)
        }
    }
}

@Composable
private fun InUseNow(routine: Routine) {
    InUsePanel {
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(fr(routine.name ?: stringResource(Res.string.routine_title)), style = MaterialTheme.typography.headlineSmall)
            val steps = routine.items.size
            Text(
                listOfNotNull(
                    routine.week?.let { stringResource(Res.string.routine_week, it) },
                    stringResource(if (routine.enabled) Res.string.routine_in_use else Res.string.routine_off),
                    if (steps == 0) stringResource(Res.string.routine_empty) else pluralStringResource(Res.plurals.routine_steps_count, steps, steps),
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        if (routine.enabled) Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.offset(y = IN_USE_MARGINS.middleDrop).padding(Spacing.m))
    }
}

/** The routines in use, as rows of one panel or on a wide page side by side with their steps, and how many there can be. */
@Composable
private fun SeveralInUse(s: Settings, titles: Map<RoutineStep, String>, vm: RoutineViewModel, columns: Boolean, onOpen: (Int?) -> Unit, onRename: (Routine) -> Unit) {
    val inUse = s.routinesInUse
    GroupHeading(stringResource(if (s.routine.enabled) Res.string.routines_active else Res.string.routines_off), Modifier.padding(bottom = Spacing.s))
    if (columns) {
        // Four stand two by two, so that none is alone in a row.
        val most = if (inUse.size == 4) 2 else IN_A_ROW
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
            inUse.withIndex().chunked(most).forEach { row ->
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
                    row.forEach { (at, one) -> OneInUse(one, routineName(one, inUse), at, titles, vm, Modifier.weight(1f).fillMaxHeight(), { onOpen(one.beside) }) { onRename(one) } }
                    if (inUse.size > most) repeat(most - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    } else {
        val scheme = MaterialTheme.colorScheme
        Card(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(scheme.primaryContainer, scheme.onPrimaryContainer), border = panelOutline()) {
            inUse.forEachIndexed { at, one ->
                if (at > 0) HorizontalDivider(Modifier.padding(horizontal = Spacing.l), color = scheme.onPrimaryContainer.copy(alpha = LINE_ON_BLUE))
                NameInUse(one, routineName(one, inUse), at, vm, Modifier.clickable(role = Role.Button) { onOpen(one.beside) }) { onRename(one) }
            }
        }
    }
    Quiet(stringResource(if (inUse.size < Routine.MAX_IN_USE) Res.string.routines_together else Res.string.routines_most_mine, Routine.MAX_IN_USE), Modifier.padding(top = Spacing.m))
}

/** One of several routines in use with its steps, as a panel. A press opens it. */
@Composable
private fun OneInUse(routine: Routine, name: String, at: Int, titles: Map<RoutineStep, String>, vm: RoutineViewModel, modifier: Modifier, onOpen: () -> Unit, onRename: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Card(onOpen, modifier.semantics { role = Role.Button }, shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(scheme.primaryContainer, scheme.onPrimaryContainer), border = panelOutline()) {
        NameInUse(routine, name, at, vm, onRename = onRename)
        if (routine.items.isNotEmpty()) FirstSteps(routine, titles, STEPS_IN_USE, LocalContentColor.current, LocalContentColor.current, Modifier.padding(start = Spacing.l, end = Spacing.l, bottom = Spacing.l))
    }
}

/** The [name] of a routine in use, the one [at] this place among them, with its week, its number of steps, and the menu that puts it first, pauses, or renames it. */
@Composable
private fun NameInUse(routine: Routine, name: String, at: Int, vm: RoutineViewModel, modifier: Modifier = Modifier, onRename: () -> Unit) {
    val notes = LocalOpenNotes.current
    Row(modifier.padding(start = Spacing.l, end = Spacing.xs, top = Spacing.m, bottom = Spacing.m), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(name, style = MaterialTheme.typography.titleLarge)
            val count = routine.items.size
            Text(
                listOfNotNull(
                    routine.week?.let { stringResource(Res.string.routine_week, it) },
                    if (count == 0) stringResource(Res.string.routine_empty) else pluralStringResource(Res.plurals.routine_steps_count, count, count),
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        PlanMenu(
            name,
            listOfNotNull(
                if (at > 0) stringResource(Res.string.routine_put_first) to { vm.putFirst(routine) } else null,
                stringResource(Res.string.routine_pause) to { vm.pause(routine, notes) },
                stringResource(Res.string.routine_rename) to onRename,
            ),
        )
    }
}

/** The saved routines, and the ways to a new one. */
@Composable
private fun Saved(
    s: Settings,
    courses: List<KeptCourse>,
    titles: Map<RoutineStep, String>,
    vm: RoutineViewModel,
    panels: Boolean,
    onBack: () -> Unit,
    onOpen: (code: String) -> Unit,
    onCourse: (id: String) -> Unit,
    onPaste: () -> Unit,
    onInUse: (Int?) -> Unit,
    onRename: (String) -> Unit,
    modifier: Modifier,
) {
    val notes = LocalOpenNotes.current
    Column(modifier) {
        GroupHeading(stringResource(Res.string.routines_saved), Modifier.padding(bottom = Spacing.xs))
        val several = s.besideRoutines.isNotEmpty()
        // Of several in use, each has its own panel over these.
        val waiting = if (several) courses.filter { s.weekInUse(it.id) == null } else courses
        if (s.savedRoutines.isEmpty() && waiting.isEmpty()) Quiet(stringResource(if (several) Res.string.routines_none_saved else Res.string.routines_none), Modifier.padding(vertical = Spacing.s))
        // Those in weeks come first: the learner goes back to them every week.
        Plans(waiting.map { SavedOne(it, null) } + s.savedRoutines.map { SavedOne(null, it) }, panels) { one ->
            if (one.course != null) SavedCourse(one.course, panels, vm, notes, onRename = { onRename(one.course.id) }) { onCourse(one.course.id) }
            else if (one.routine != null) SavedPlan(one.routine, titles, panels, vm, notes, onRename = { onRename(one.routine.renameKey) }) { onOpen(RoutineCode.write(one.routine)) }
        }
        if (s.savedRoutines.size + s.besideRoutines.size >= Routine.MAX_SAVED) {
            Quiet(stringResource(Res.string.routines_full, Routine.MAX_SAVED), Modifier.padding(vertical = Spacing.m))
        }
        PanelButtons(Modifier.padding(vertical = Spacing.m), equal = true) {
            val new = Routine()
            // The learner's own takes the place of the one before it. A routine from someone else goes on beside it.
            val joins = s.routine.enabled && (several || s.routine.course != null)
            val same = s.routine.enabled && s.routinesInUse.any { it.samePlanAs(new) }
            PaleButton(stringResource(Res.string.routine_new), enabled = same || courses.haveRoom(s, new, beside = joins)) {
                if (!same) vm.use(new, emptySet(), notes, beside = joins)
                if (joins) onInUse(if (same) s.routinesInUse.first { it.samePlanAs(new) }.beside else s.freeNumber) else onBack()
            }
            PaleButton(stringResource(Res.string.routine_paste), onClick = onPaste)
        }
    }
}

/** The routines that come with the app, for the learner's level. */
@Composable
private fun Ready(s: Settings, offersPlan: Boolean, titles: Map<RoutineStep, String>, panels: Boolean, onOpen: (code: String) -> Unit, onFirstWeeks: () -> Unit, modifier: Modifier) {
    val plan = stringResource(Res.string.routine_first_weeks)
    Column(modifier) {
        GroupHeading(stringResource(Res.string.routines_ready, s.startLevel.name), Modifier.padding(bottom = Spacing.xs))
        val plans = if (offersPlan) listOf(null) + ReadyMade.of(s.startLevel) else ReadyMade.of(s.startLevel)
        Plans(plans, panels) { ready ->
            if (ready == null) return@Plans InWeeks(fr(plan), listOf(stringResource(Res.string.routine_first_weeks_line)), panels, onFirstWeeks) { Chevron() }
            val routine = ready.routine(s.startLevel, fr(stringResource(ready.label)))
            Plan(routine, titles, panels, onOpen = { onOpen(RoutineCode.write(routine)) }) { Chevron() }
        }
    }
}

/** [plans] under each other, as [panels] or as rows with a line between them. */
@Composable
private fun <T> Plans(plans: List<T>, panels: Boolean, plan: @Composable (T) -> Unit) {
    if (panels) {
        Column(Modifier.padding(top = Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.m)) { plans.forEach { plan(it) } }
    } else {
        Column(Modifier.bleed(PLACE_INSET)) {
            plans.forEachIndexed { i, it ->
                if (i > 0) PlaceDivider()
                plan(it)
            }
        }
    }
}

private val ReadyMade.label: StringResource
    get() = when (this) {
        ReadyMade.Verbs -> Res.string.routine_ready_verbs
        ReadyMade.Texts -> Res.string.routine_ready_texts
        ReadyMade.GenderAndTopic -> Res.string.routine_ready_gender
        ReadyMade.ExpressionsAndLinking -> Res.string.routine_ready_expressions
        ReadyMade.SmallWords -> Res.string.routine_ready_small_words
    }

/** Its name and its code, since the code can leave a name out. */
private val Routine.renameKey: String get() = "$name\n${RoutineCode.write(this)}"

/** No name or ID has a line break in front. */
private val Routine.inUseKey: String get() = "\n${beside ?: 0}"

/** One of the learner's saved routines, in weeks or not. */
private class SavedOne(val course: KeptCourse?, val routine: Routine?)

/** A saved routine: a tap shows it, and the menu renames or deletes it. */
@Composable
private fun SavedPlan(saved: Routine, titles: Map<RoutineStep, String>, panel: Boolean, vm: RoutineViewModel, notes: OpenNotes?, onRename: () -> Unit, onOpen: () -> Unit) =
    Plan(saved, titles, panel, onOpen) { SavedMenu(saved.name, onRename, onDelete = { vm.delete(saved, notes) }) }

/** A routine in weeks: its name, how many weeks it has, and the one to use now. */
@Composable
private fun SavedCourse(kept: KeptCourse, panel: Boolean, vm: RoutineViewModel, notes: OpenNotes?, onRename: () -> Unit, onOpen: () -> Unit) {
    val own by vm.own.collectAsStateWithLifecycle()
    val today by vm.today.collectAsStateWithLifecycle()
    val at = own?.let { s -> today?.let { standing(kept, s, it.today) } }
    val week = at?.inUse?.let(kept.course::week) ?: at?.next
    val name = kept.course.name?.let { fr(it) } ?: stringResource(Res.string.routines_unnamed)
    InWeeks(name, listOfNotNull(courseText(kept.course, today?.today), week?.let { weekTitle(it) }), panel, onOpen) {
        SavedMenu(kept.course.name, onRename, onDelete = { vm.deleteCourse(kept.id, notes) })
    }
}

/** A routine in weeks called [name], with [lines] about it. [end] stands at the right of its name. */
@Composable
private fun InWeeks(name: String, lines: List<String>, panel: Boolean, onOpen: () -> Unit, end: @Composable () -> Unit) {
    val words = @Composable { modifier: Modifier ->
        Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(name, style = MaterialTheme.typography.titleMedium)
            lines.forEach { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
    if (panel) {
        Panel(onOpen, Modifier.fillMaxWidth().semantics { role = Role.Button }) {
            Row(Modifier.padding(start = Spacing.l, top = Spacing.xs, bottom = Spacing.m)) {
                words(Modifier.weight(1f).padding(top = Spacing.m))
                PlanEnd(end)
            }
        }
    } else {
        Row(
            Modifier.clip(MaterialTheme.shapes.medium).clickable(role = Role.Button, onClick = onOpen)
                .fillMaxWidth().heightIn(min = 68.dp).padding(start = PLACE_INSET, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            words(Modifier.weight(1f))
            PlanEnd(end)
        }
    }
}

/** **Rename** and **Delete** for the saved routine called [name]. */
@Composable
private fun SavedMenu(name: String?, onRename: () -> Unit, onDelete: () -> Unit) =
    PlanMenu(name ?: stringResource(Res.string.routines_unnamed), listOf(stringResource(Res.string.routine_rename) to onRename, stringResource(Res.string.action_delete) to onDelete))

/** What can be done with the routine called [name], behind three dots. */
@Composable
private fun PlanMenu(name: String, items: List<Pair<String, () -> Unit>>) {
    var menu by remember { mutableStateOf(false) }
    Box {
        val more = stringResource(Res.string.routines_more, name)
        IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreVert, contentDescription = more) }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, shape = MaterialTheme.shapes.large) {
            items.forEach { (label, act) ->
                DropdownMenuItem(text = { Text(label) }, onClick = {
                    if (menu) {
                        menu = false
                        act()
                    }
                })
            }
        }
    }
}

/** A routine that isn't in use, as a panel or as a row. [end] stands at the right of its name. */
@Composable
private fun Plan(plan: Routine, titles: Map<RoutineStep, String>, panel: Boolean, onOpen: () -> Unit, end: @Composable () -> Unit) {
    if (panel) PlanPanel(plan, titles, onOpen, end) else PlanLine(plan, titles, onOpen, end)
}

/** The name of [plan], and its steps in one or two lines. */
@Composable
private fun PlanLine(plan: Routine, titles: Map<RoutineStep, String>, onOpen: () -> Unit, end: @Composable () -> Unit) {
    Row(
        Modifier.clip(MaterialTheme.shapes.medium).clickable(role = Role.Button, onClick = onOpen)
            .fillMaxWidth().heightIn(min = 68.dp).padding(start = PLACE_INSET, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            PlanName(plan)
            Text(fr(planText(plan, titles)), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
        PlanEnd(end)
    }
}

/** The name of [plan], and a line for each of its first steps with the days of that step. */
@Composable
private fun PlanPanel(plan: Routine, titles: Map<RoutineStep, String>, onOpen: () -> Unit, end: @Composable () -> Unit) {
    Panel(onOpen, Modifier.fillMaxWidth().semantics { role = Role.Button }) {
        Column(Modifier.padding(start = Spacing.l, top = Spacing.xs, bottom = Spacing.l)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { PlanName(plan) }
                PlanEnd(end)
            }
            FirstSteps(plan, titles, STEPS_SHOWN, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onSurfaceVariant, Modifier.padding(end = Spacing.l))
        }
    }
}

/** The first steps of [plan], up to [most], each with its days, and how many more there are. */
@Composable
private fun FirstSteps(plan: Routine, titles: Map<RoutineStep, String>, most: Int, icons: Color, quiet: Color, modifier: Modifier) {
    val today by routineViewModel().today.collectAsStateWithLifecycle()
    val shown = shownAtFirst(plan.items.size, most)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        plan.items.take(shown).forEach { item ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
                Icon(item.kind.stepIcon, contentDescription = null, tint = icons, modifier = Modifier.size(20.dp))
                Text(shortName(item.step, titles), style = MaterialTheme.typography.bodyMedium, autoSize = WholeWords(min = 11.sp, max = MaterialTheme.typography.bodyMedium.fontSize), modifier = Modifier.weight(1f))
                itemDays(item, plan.days, today?.today)?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = quiet) }
            }
        }
        val more = plan.items.size - shown
        if (more > 0) {
            Text(pluralStringResource(Res.plurals.routine_more_steps, more, more), style = MaterialTheme.typography.bodyMedium, color = quiet, modifier = Modifier.padding(start = 20.dp + Spacing.m))
        }
    }
}

@Composable
private fun PlanName(plan: Routine) = Text(listOfNotNull(fr(plan.name ?: stringResource(Res.string.routines_unnamed)), plan.week?.let { stringResource(Res.string.routine_week, it) }).joinToString(" · "), style = MaterialTheme.typography.titleMedium)

/** An arrow is centred where the dots of a menu are, so that both lists have the same edge. */
@Composable
private fun PlanEnd(end: @Composable () -> Unit) = Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) { end() }

/** The name of [step] alone, which for one tense or one group of a trainer is that one. */
@Composable
private fun shortName(step: RoutineStep, titles: Map<RoutineStep, String>): String {
    val name = stepName(step, titles)
    return if (step.kind.takesOf && name.detail != null) name.detail else name.title
}

/** The steps of [plan] in a line, each with its days when they aren't all of them: "Flashcards · Reading (Mon, Wed, Fri)". */
@Composable
private fun planText(plan: Routine, titles: Map<RoutineStep, String>): String = plan.items.map { item ->
    val title = shortName(item.step, titles)
    val days = if (item.kind.named || plan.daysOf(item) == Routine.ALL_DAYS) null else routineDaysText(plan.daysOf(item))
    if (days == null) title else stringResource(Res.string.routines_step_days, title, days)
}.joinToString("\u00A0· ")

private const val STEPS_SHOWN = 4

/** One in use shows one more, as there are only a few of them. */
private const val STEPS_IN_USE = 5

/** How many routines in use stand side by side. */
private const val IN_A_ROW = 3

/** Of a line between two of them, which has to show on the blue in light and dark. */
private const val LINE_ON_BLUE = 0.16f
