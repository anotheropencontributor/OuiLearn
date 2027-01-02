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

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import app.ouilearn.core.reading.OwnText
import app.ouilearn.core.reading.OwnTextForm
import app.ouilearn.core.routine.Course
import app.ouilearn.core.routine.CourseWeek
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineStep
import app.ouilearn.data.KeptCourse
import app.ouilearn.data.Settings
import app.ouilearn.data.usedAs
import app.ouilearn.data.weekInUse
import app.ouilearn.ui.components.BarButton
import app.ouilearn.ui.components.Chevron
import app.ouilearn.ui.components.ClosesSide
import app.ouilearn.ui.components.ComeInWith
import app.ouilearn.ui.components.EndOrUnder
import app.ouilearn.ui.components.GroupHeading
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.ui.components.MenuItem
import app.ouilearn.ui.components.MoreButton
import app.ouilearn.ui.components.PLACE_INSET
import app.ouilearn.ui.components.PageColumn
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.PlaceDivider
import app.ouilearn.ui.components.ReadableWidth
import app.ouilearn.ui.components.SideSteps
import app.ouilearn.ui.components.StillReading
import app.ouilearn.ui.components.TWO_PANE_WIDTH
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.components.bleed
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.heldWhile
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.readingScale
import app.ouilearn.ui.components.rememberFoldColumns
import app.ouilearn.ui.mistakes.BackBar
import app.ouilearn.ui.notes.LocalOpenNotes
import app.ouilearn.ui.platform.BackHandler
import app.ouilearn.ui.reading.ScrollsOverFoot
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_delete
import app.ouilearn.ui.res.action_done
import app.ouilearn.ui.res.action_edit
import app.ouilearn.ui.res.routine_rename
import app.ouilearn.ui.res.routine_screen_title
import app.ouilearn.ui.res.routine_share
import app.ouilearn.ui.res.routine_share_body
import app.ouilearn.ui.res.routine_share_unnamed
import app.ouilearn.ui.res.routine_week
import app.ouilearn.ui.res.routine_week_add
import app.ouilearn.ui.res.routine_week_changes
import app.ouilearn.ui.res.routine_week_duplicate
import app.ouilearn.ui.res.routine_week_off
import app.ouilearn.ui.res.routine_week_off_rest
import app.ouilearn.ui.res.routine_week_remove
import app.ouilearn.ui.res.routine_week_share
import app.ouilearn.ui.res.routine_week_subject
import app.ouilearn.ui.res.routine_week_subject_field
import app.ouilearn.ui.res.routine_week_used
import app.ouilearn.ui.res.routine_weeks_dates
import app.ouilearn.ui.res.routine_weeks_full
import app.ouilearn.ui.res.routine_weeks_move
import app.ouilearn.ui.res.routine_weeks_open
import app.ouilearn.ui.res.routine_weeks_share_how
import app.ouilearn.ui.res.routine_weeks_stay
import app.ouilearn.ui.res.routines_unnamed
import app.ouilearn.ui.share.ShareCourseProgress
import app.ouilearn.ui.share.ShareWeekProgress
import app.ouilearn.ui.share.routineOf
import app.ouilearn.ui.theme.Spacing
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** Where the pages of a routine in weeks lead. Each has the number of a week, and [share] none for all of them. [progress] is the picture of what the learner has done, with the same number. [named] is the lesson or text that a step asks for. */
data class CourseLinks(val week: (Int) -> Unit, val step: (Int, RoutineStep) -> Unit, val add: (Int) -> Unit, val share: (Int?) -> Unit, val progress: (Int?) -> Unit, val named: (RoutineStep) -> Unit)

/**
 * The routine in weeks kept under [id]: its weeks, and the one to use now. A wide page has one of them
 * beside the others, and with more room one of its steps beside that.
 */
@Composable
fun CourseScreen(id: String, onBack: () -> Unit, open: CourseLinks) {
    val naming = rememberNaming()
    CoursePages(id, onBack, open, naming, rememberOpenStep(null, null))
    NamingDialog(id, naming)
}

/** The page of [CourseScreen]. A wide one shows the week that is open [at] it, or else the one to use. */
@Composable
private fun CoursePages(id: String, onBack: () -> Unit, open: CourseLinks, naming: Naming, at: OpenStep) {
    val vm = routineViewModel()
    val courses by vm.courses.collectAsStateWithLifecycle()
    val own by vm.own.collectAsStateWithLifecycle()
    val today by vm.today.collectAsStateWithLifecycle()
    // The weeks are saved first and the one in use after them. In between, the page would offer to use that one.
    val saving = remember { mutableStateOf(false) }
    val kept = heldWhile(saving.value, courses?.firstOrNull { it.id == id })
    var moving by remember { mutableStateOf(false) }
    // A second step begins anew, even while the page of the first is still going.
    var adds by rememberSaveable { mutableIntStateOf(0) }
    BackWhenGone(courses != null && kept == null, onBack)
    ComeInWith(ready = kept != null && own != null && today != null)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val s = heldWhile(saving.value, own)
        val day = today?.today
        if (kept == null || s == null || day == null) {
            PageScaffold(topBar = { BackBar("", onBack) }) {}
            return@BoxWithConstraints
        }
        val course = kept.course
        val standing = standing(kept, s, day)
        val week = at.number?.let(course::week) ?: standing.next ?: course.weeks.first()
        val of = WeekOf(id, week.number)
        val wide = isWide()
        val beside = hasThreePanes()
        val opened = at.step?.takeIf { wide && beside && week.items.any { item -> item.step == it } }
        val choosing = at.picking && opened != null
        SideSteps(if (at.adding || choosing) 1 else 0, Triple(at.adding, choosing, opened), "course") { _, (adding, picking, step) ->
            // First, so that a phone folded meanwhile keeps the step as it is so far.
            if (adding) {
                val resumed = LocalLifecycleOwner.current.lifecycle.currentStateAsState().value.isAtLeast(Lifecycle.State.RESUMED)
                BackHandler(enabled = resumed) { at.adding = false }
                PageColumn(ReadableWidth) { key(adds) { AddStepScreen(onBack = { at.adding = false }, onSaved = { at.adding = false }, open.named, week = of) } }
                return@SideSteps
            }
            if (!wide) {
                PageColumn(ReadableWidth) { WeeksPage(kept, standing, s, courses.orEmpty(), day, vm, onBack, open, naming, saving, moving) { moving = it } }
                return@SideSteps
            }
            val weekVm = routineViewModel(of)
            if (picking && step != null) {
                PageColumn(ReadableWidth) { ReplaceStepPage(step, weekVm, onBack = { at.picking = false }, at::replace) }
                return@SideSteps
            }
            ClosesSide(open = step != null) { at.key = null }
            val changes = weekChanges(kept, vm, saving, onMoved = { numbers -> at.number = numbers[week.number] }, onAdded = {
                at.number = it
                at.key = null
            }, onRemoved = { number ->
                // The next one has its number now, and after the last there is only the one before.
                val left = course.weeks.map { it.number } - number
                at.number = if (week.number > number) left.lastOrNull { it < week.number } else if (week.number == number && left.none { it > number }) left.last() else week.number
                if (week.number == number) at.key = null
            })
            EndsMoving(moving) { moving = false }
            PageColumn(WIDEST) {
                PageScaffold(topBar = { BackBar(course.name?.let { fr(it) } ?: stringResource(Res.string.routines_unnamed), onBack) { CourseActions(kept, week, vm, naming, open.share, changes) } }) { padding ->
                    val sides = rememberFoldColumns(0.dp)
                    Row(Modifier.padding(padding).fillMaxSize().then(sides.modifier), horizontalArrangement = Arrangement.spacedBy(sides.gap)) {
                        val scroll = rememberScrollState()
                        Scrolling(Modifier.weight(sides.first), scroll = scroll) {
                            StartRow(course, day) { naming.start = true }
                            ShareProgressIn(kept, null, s, vm, open.progress, Modifier)
                            WithEdit(course, moving, { moving = it }) { GroupHeading(courseText(course, today = null)) }
                            if (moving) MovingHint(course)
                            WeeksToOpen(course, day, standing.inUse, unfinishedIn(course, standing.inUse, vm), scroll, s.haptics, changes.takeIf { moving }, shown = week.number) {
                                at.number = it
                                at.key = null
                            }
                            AddWeek(course) { changes.add(course.weeks.last().number, false) }
                        }
                        Scrolling(Modifier.weight(sides.second), start = Spacing.s) {
                            InUsePanel {
                                Column(Modifier.weight(1f).padding(end = Spacing.s), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(weekTitle(week), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
                                    weekStart(week)?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                                }
                            }
                            WeekSteps(weekVm, dated = week.start != null, shown = step, onStep = { if (beside) at.key = it.key else open.step(week.number, it) }, onAdd = {
                                at.number = week.number
                                adds++
                                at.adding = true
                            })
                            ShareProgressIn(kept, week.number, s, vm, open.progress, Modifier.padding(top = Spacing.s))
                            Column(Modifier.padding(top = Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.m)) { UseWeek(kept, week, s, courses.orEmpty(), vm, Modifier) }
                            Quiet(stringResource(Res.string.routine_week_changes), Modifier.padding(top = Spacing.m))
                        }
                        if (step != null) {
                            val shown = weekVm.settings.collectAsStateWithLifecycle().value
                            Scrolling(Modifier.width(SIDE_WIDTH), start = Spacing.s) {
                                if (shown != null) key(week.number, step.key) { StepPanel(shown, step, weekVm, open.named, onPick = { at.picking = true }, onClose = { at.key = null }) }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** One week of the routine kept under [id], which a wide page shows beside the others. A [step] of it has a page of its own until there is room for a third column. [onClose] leaves the routine, and [onBack] shows its weeks. */
@Composable
fun CourseWeekScreen(id: String, number: Int, onBack: () -> Unit, onClose: () -> Unit, open: CourseLinks, step: RoutineStep? = null) {
    val naming = rememberNaming()
    val at = rememberOpenStep(number, step?.key)
    val shown = at.number ?: number
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val stepAlone = step != null && at.step != null && !hasThreePanes()
        when {
            at.adding || (isWide() && !stepAlone) -> CoursePages(id, onClose, open, naming, at)
            stepAlone -> PageColumn(ReadableWidth) { RoutineStepScreen(at, onBack, WeekOf(id, shown), onOpen = open.named) }
            else -> PageColumn(ReadableWidth) { WeekPage(id, shown, onBack, open, naming) }
        }
    }
    NamingDialog(id, naming)
}

@Composable
private fun BoxWithConstraintsScope.isWide() = LocalWideLayout.current && maxWidth >= TWO_PANE_WIDTH * readingScale()

@Composable
private fun BoxWithConstraintsScope.hasThreePanes() = LocalWideLayout.current && maxWidth >= THREE_PANE_WIDTH * readingScale()

/** Leaves a page of a routine that was deleted, or whose saving was undone. */
@Composable
private fun BackWhenGone(gone: Boolean, onBack: () -> Unit) {
    val back by rememberUpdatedState(onBack)
    LaunchedEffect(gone) { if (gone) back() }
}

/** The same for the page that adds a step to the routine in use with the number [beside], which an **Undo** can take out of use meanwhile. */
@Composable
internal fun BackWhenGone(own: Settings?, beside: Int?, onBack: () -> Unit) = BackWhenGone(own != null && own.usedAs(beside) == null, onBack)

/** The same for a page about one [week] of a routine, such as the one that adds a step to it. */
@Composable
internal fun BackWhenGone(vm: RoutineViewModel, week: WeekOf, onBack: () -> Unit) {
    val courses by vm.courses.collectAsStateWithLifecycle()
    BackWhenGone(courses?.none { it.id == week.course && it.course.week(week.week) != null } == true, onBack)
}

@Composable
private fun WeeksPage(
    kept: KeptCourse, at: CourseStanding, s: Settings, courses: List<KeptCourse>, today: Long, vm: RoutineViewModel, onBack: () -> Unit, open: CourseLinks, naming: Naming,
    saving: MutableState<Boolean>, moving: Boolean, onMoving: (Boolean) -> Unit,
) {
    val stays = weekChanges(kept, vm, saving)
    val changes = weekChanges(kept, vm, saving, onAdded = open.week)
    EndsMoving(moving) { onMoving(false) }
    PageScaffold(topBar = { BackBar(stringResource(Res.string.routine_screen_title), onBack) { CourseActions(kept, null, vm, naming, open.share) } }) { padding ->
        val scroll = rememberScrollState()
        val done by vm.done.collectAsStateWithLifecycle()
        val next = at.next
        val foot: (@Composable ColumnScope.() -> Unit)? = if (next == null || (next.items.isEmpty() && next.number != at.inUse)) null else {
            { UseWeek(kept, next, s, courses, vm, Modifier.fillMaxWidth(), stringResource(Res.string.routine_weeks_stay)) }
        }
        ScrollsOverFoot(Modifier.padding(padding).fillMaxSize(), scroll, foot) {
            CourseName(kept.course)
            StartRow(kept.course, today, Modifier.padding(top = Spacing.xs)) { naming.start = true }
            ShareProgressIn(kept, null, s, vm, open.progress, Modifier)
            WithEdit(kept.course, moving, onMoving) { Quiet(courseText(kept.course, today = null)) }
            if (moving) MovingHint(kept.course) else Quiet(stringResource(Res.string.routine_weeks_open), Modifier.padding(bottom = Spacing.s))
            WeeksToOpen(kept.course, today, at.inUse, unfinishedIn(kept.course, at.inUse, vm), scroll, s.haptics, stays.takeIf { moving }, shown = null, open.week)
            AddWeek(kept.course) { (if (moving) stays else changes).add(kept.course.weeks.last().number, false) }
            ScrolledNote(stringResource(Res.string.routine_weeks_stay))
            at.next?.takeIf { it.items.isNotEmpty() }?.let { ScrolledFullestDay(s, it.toUse(kept.course.name, kept.id), done.orEmpty()) }
        }
    }
}

/** How many lessons and texts are left in each week of [course] before the one [inUse]. A routine that isn't in use, such as a teacher's own, has nothing to finish. */
@Composable
private fun unfinishedIn(course: Course, inUse: Int?, vm: RoutineViewModel): Map<Int, Int> {
    val done = vm.done.collectAsStateWithLifecycle().value
    return if (inUse == null || done == null) emptyMap() else course.unfinished(inUse, done)
}

/** The way to the picture of what the learner has done in [kept], or in one [week] of it. */
@Composable
private fun ShareProgressIn(kept: KeptCourse, week: Int?, s: Settings, vm: RoutineViewModel, onOpen: (Int?) -> Unit, modifier: Modifier) {
    val done = vm.done.collectAsStateWithLifecycle().value
    if (week == null) ShareCourseProgress(kept, s.routineOf(kept.id), done, { onOpen(null) }, modifier)
    else ShareWeekProgress(kept, week, s.routineOf(kept.id), done, { onOpen(week) }, modifier)
}

/** The name of a routine in weeks, how many there are, and that they open, when each [opens]. */
@Composable
internal fun CourseHeading(course: Course, opens: Boolean = true) {
    CourseName(course)
    Quiet(if (opens) courseText(course, today = null) + ". " + stringResource(Res.string.routine_weeks_open) else weeksText(course), Modifier.padding(top = Spacing.xs))
}

@Composable
private fun CourseName(course: Course) =
    Text(course.name?.let { fr(it) } ?: stringResource(Res.string.routine_share_unnamed), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })

/** [main] with **Edit** at its end, or **Done** while the weeks are [moving]. One week alone has nothing to move. */
@Composable
private fun WithEdit(course: Course, moving: Boolean, onMoving: (Boolean) -> Unit, main: @Composable () -> Unit) {
    if (course.weeks.size < 2 && !moving) return Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.CenterStart) { main() }
    // The last word ends where the rows do.
    EndOrUnder(
        end = { TextButton(onClick = { onMoving(!moving) }, shapes = pressShapes()) { Text(stringResource(if (moving) Res.string.action_done else Res.string.action_edit)) } },
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        under = 0.dp,
        reach = Spacing.l,
        main = main,
    )
}

/** How the weeks are moved, and what becomes of the dates when there are any. */
@Composable
private fun MovingHint(course: Course) = Quiet(
    listOfNotNull(Res.string.routine_weeks_move, Res.string.routine_weeks_dates.takeIf { course.weeks.any { it.start != null } }).map { stringResource(it) }.joinToString(" "),
    Modifier.padding(bottom = Spacing.s),
)

/** The weeks, to open one of them, or to move them while there are [changes] to make. */
@Composable
private fun WeeksToOpen(course: Course, today: Long, inUse: Int?, unfinished: Map<Int, Int>, scroll: ScrollState, haptics: Boolean, changes: WeekChanges?, shown: Int?, onOpen: (Int) -> Unit) {
    if (changes == null) Weeks(course, today, inUse, unfinished = unfinished, shown = shown, onOpen = onOpen)
    else MovingWeeks(course, today, inUse, scroll, haptics, shown, changes)
}

@Composable
private fun AddWeek(course: Course, onAdd: () -> Unit) {
    if (course.weeks.size < Course.MAX_WEEKS) AddRow(stringResource(Res.string.routine_week_add), onAdd)
    else Quiet(stringResource(Res.string.routine_weeks_full, Course.MAX_WEEKS), Modifier.padding(vertical = Spacing.m))
}

/** Back ends moving the weeks before it leaves the page. */
@Composable
private fun EndsMoving(moving: Boolean, onEnd: () -> Unit) {
    val resumed = LocalLifecycleOwner.current.lifecycle.currentStateAsState().value.isAtLeast(Lifecycle.State.RESUMED)
    BackHandler(enabled = moving && resumed, onBack = onEnd)
}

/** The changes to the weeks of [kept], each saved at once. A page that shows one of them follows with [onMoved], [onAdded], and [onRemoved], and [saving] is true until a move is saved. */
@Composable
private fun weekChanges(kept: KeptCourse, vm: RoutineViewModel, saving: MutableState<Boolean>? = null, onMoved: (Map<Int, Int>) -> Unit = {}, onAdded: (Int) -> Unit = {}, onRemoved: (Int) -> Unit = {}): WeekChanges {
    val notes = LocalOpenNotes.current
    val scope = rememberCoroutineScope()
    return WeekChanges(
        move = { number, by ->
            saving?.value = true
            val numbers = try {
                vm.moveWeek(kept.id, number, by, notes)
            } finally {
                saving?.value = false
            }
            numbers?.also(onMoved) != null
        },
        add = { after, copy -> scope.launch { vm.addWeek(kept.id, after, copy, notes)?.let(onAdded) } },
        remove = { number -> scope.launch { if (vm.removeWeek(kept.id, number, notes)) onRemoved(number) } },
    )
}

@Composable
private fun WeekPage(id: String, number: Int, onBack: () -> Unit, open: CourseLinks, naming: Naming) {
    val vm = routineViewModel()
    val courses by vm.courses.collectAsStateWithLifecycle()
    val own by vm.own.collectAsStateWithLifecycle()
    // What is removed stays on the page while that closes, since the next week has its number by then.
    var removed by remember { mutableStateOf<KeptCourse?>(null) }
    val kept = removed ?: courses?.firstOrNull { it.id == id }
    val week = kept?.course?.week(number)
    val notes = LocalOpenNotes.current
    BackWhenGone(courses != null && week == null, onBack)
    ComeInWith(ready = kept != null && own != null)
    PageScaffold(topBar = { BackBar(stringResource(Res.string.routine_week, number), onBack) {
        if (kept != null && week != null) {
            val changes = weekChanges(kept, vm, onAdded = open.week)
            WeekActions(kept.course, week, naming, open.share, WeekChanges(changes.move, changes.add) {
                removed = kept
                vm.removeWeekLater(id, number, notes)
                onBack()
            })
        }
    } }) { padding ->
        val s = own ?: return@PageScaffold
        if (kept == null || week == null) return@PageScaffold StillReading(padding)
        val scroll = rememberScrollState()
        ScrollsOverFoot(
            Modifier.padding(padding).fillMaxSize(),
            foot = {
                UseWeek(kept, week, s, courses.orEmpty(), vm, Modifier.fillMaxWidth())
                FootNote(stringResource(Res.string.routine_week_changes))
            },
        ) {
            val name = kept.course.name?.let { fr(it) }
            Text(week.about?.let { fr(it) } ?: name ?: stringResource(Res.string.routine_week, number), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
            val under = listOfNotNull(name.takeIf { week.about != null }, weekStart(week)).joinToString(" · ")
            if (under.isNotEmpty()) Quiet(under, Modifier.padding(top = Spacing.xs))
            WeekSteps(routineViewModel(WeekOf(id, number)), dated = week.start != null, shown = null, removed = week.takeIf { removed != null }?.routine(kept.course.name), onStep = { open.step(number, it) }, onAdd = { open.add(number) })
            ShareProgressIn(kept, number, s, vm, open.progress, Modifier.padding(top = Spacing.s))
            ScrolledNote(stringResource(Res.string.routine_week_changes))
            if (week.items.isNotEmpty()) ScrolledFullestDay(s, week.toUse(kept.course.name, kept.id), vm.done.collectAsStateWithLifecycle().value.orEmpty())
        }
    }
}

/** The steps of the week that [vm] is about, and **Add a step**. Only a week off that is [dated] is known to the streak. */
@Composable
private fun WeekSteps(vm: RoutineViewModel, dated: Boolean, shown: RoutineStep?, removed: Routine? = null, onStep: (RoutineStep) -> Unit, onAdd: () -> Unit) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val done by vm.done.collectAsStateWithLifecycle()
    val routine = removed ?: settings?.routine ?: return
    val names = rememberNamed(routine) ?: return
    val finished = done ?: return
    if (routine.items.isEmpty()) Quiet(stringResource(if (dated) Res.string.routine_week_off_rest else Res.string.routine_week_off), Modifier.padding(top = Spacing.l))
    Column(Modifier.bleed(PLACE_INSET).padding(top = Spacing.m)) {
        routine.items.forEachIndexed { i, item ->
            if (i > 0) PlaceDivider()
            val presses = remember { MutableInteractionSource() }
            StepLine(
                item.kind.stepIcon,
                stepName(item.step, names.mapValues { it.value.title }).shown(),
                stepDetail(item, names, mine = false, done = item.step in finished && !item.again),
                Modifier.clip(MaterialTheme.shapes.medium)
                    .background(if (item.step == shown) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
                    .clickable(presses, LocalIndication.current, role = Role.Button) { onStep(item.step) }
                    .semantics { if (shown != null) selected = item.step == shown },
                days = itemDays(item, routine.days, null),
            ) { Chevron(presses = presses) }
        }
    }
    AddStep(routine, onAdd)
}

/** **Use week 3**, or that it is the one in use. A week off has nothing to use. */
@Composable
private fun UseWeek(kept: KeptCourse, week: CourseWeek, s: Settings, courses: List<KeptCourse>, vm: RoutineViewModel, modifier: Modifier, note: String? = null) {
    val notes = LocalOpenNotes.current
    val done by vm.done.collectAsStateWithLifecycle()
    val used = s.weekInUse(kept.id)?.takeIf { s.routine.enabled && it.week == week.number }
    if (used != null && week.has(used)) {
        Text(stringResource(Res.string.routine_week_used, week.number), modifier, style = MaterialTheme.typography.titleMedium, textAlign = if (modifier == Modifier) null else TextAlign.Center)
        if (note != null) FootNote(note)
    } else if (week.items.isNotEmpty()) {
        UseButtons(s, week.toUse(kept.course.name, kept.id), courses, done.orEmpty(), note, week.number, fill = modifier != Modifier) { beside -> vm.useWeek(kept, week, notes, beside) }
    }
}

/** **Share this routine**, and what else can be done with [kept], and on a wide page with the [week] beside its weeks. */
@Composable
private fun CourseActions(kept: KeptCourse, week: CourseWeek?, vm: RoutineViewModel, naming: Naming, onShare: (Int?) -> Unit, changes: WeekChanges? = null) {
    val notes = LocalOpenNotes.current
    val share = stringResource(Res.string.routine_share)
    BarButton(share, "square.and.arrow.up", onClick = { onShare(null) }) {
        Tip(share) { IconButton(onClick = { onShare(null) }) { Icon(Icons.Outlined.Share, contentDescription = share) } }
    }
    MoreButton(
        (if (week == null || changes == null) emptyList() else weekItems(kept.course, week, onShare, changes) { naming.week = week.number }) +
            MenuItem(stringResource(Res.string.routine_rename), "pencil") { naming.course = true } +
            MenuItem(stringResource(Res.string.action_delete), "trash") { vm.deleteCourse(kept.id, notes) },
    )
}

@Composable
private fun WeekActions(course: Course, week: CourseWeek, naming: Naming, onShare: (Int?) -> Unit, changes: WeekChanges) = MoreButton(weekItems(course, week, onShare, changes) { naming.week = week.number })

/** What the learner is giving words to: the name of the routine in weeks, or the subject of one [week]. And whether they choose its [start]. */
private class Naming(course: MutableState<Boolean>, week: MutableState<Int?>, start: MutableState<Boolean>) {
    var start by start
    var course by course
    var week by week
}

@Composable
private fun rememberNaming(): Naming {
    val course = rememberSaveable { mutableStateOf(false) }
    val week = rememberSaveable { mutableStateOf<Int?>(null) }
    val start = rememberSaveable { mutableStateOf(false) }
    return remember { Naming(course, week, start) }
}

/** The dialog for [naming]. It stands outside the pages, which change with the width, so that a phone can be turned while it is open. */
@Composable
private fun NamingDialog(id: String, naming: Naming) {
    val vm = routineViewModel()
    val courses by vm.courses.collectAsStateWithLifecycle()
    val kept = courses?.firstOrNull { it.id == id } ?: return
    if (naming.course) {
        RenameDialog(kept.course.name.orEmpty(), onDismiss = { naming.course = false }) { name ->
            naming.course = false
            vm.renameCourse(kept.id, name)
        }
    }
    val day = vm.today.collectAsStateWithLifecycle().value?.today
    if (naming.start && day != null) {
        val notes = LocalOpenNotes.current
        StartSheet(kept.course, day, onDismiss = { naming.start = false }) { start, ofClass ->
            vm.startCourse(kept.id, start, ofClass, notes)
        }
    }
    naming.week?.let(kept.course::week)?.let { week -> DescribeDialog(kept, week, vm) { naming.week = null } }
}

@Composable
private fun weekItems(course: Course, week: CourseWeek, onShare: (Int?) -> Unit, changes: WeekChanges, onDescribe: () -> Unit): List<MenuItem> = listOfNotNull(
    MenuItem(stringResource(Res.string.routine_week_share), "square.and.arrow.up") { onShare(week.number) },
    MenuItem(stringResource(Res.string.routine_week_subject), "pencil", onDescribe),
    MenuItem(stringResource(Res.string.routine_week_duplicate), "plus.square.on.square") { changes.add(week.number, true) }.takeIf { course.weeks.size < Course.MAX_WEEKS },
    // The only one goes with the routine.
    MenuItem(stringResource(Res.string.routine_week_remove), "minus.circle") { changes.remove(week.number) }.takeIf { course.weeks.size > 1 },
)

@Composable
private fun DescribeDialog(kept: KeptCourse, week: CourseWeek, vm: RoutineViewModel, onDone: () -> Unit) =
    RenameDialog(week.about.orEmpty(), onDone, stringResource(Res.string.routine_week, week.number), stringResource(Res.string.routine_week_subject_field)) { about ->
        onDone()
        vm.describe(WeekOf(kept.id, week.number), about)
    }

/** The routine in weeks [id] as a message to send, or one [week] of it. */
@Composable
fun ShareCourseScreen(id: String, week: Int?, onBack: () -> Unit) {
    val vm = routineViewModel()
    val courses by vm.courses.collectAsStateWithLifecycle()
    val whole = courses?.firstOrNull { it.id == id }?.course
    BackWhenGone(courses != null && whole == null, onBack)
    val sent = whole?.let { course -> week?.let { number -> course.copy(weeks = course.weeks.filter { it.number == number }) } ?: course }?.takeIf { it.weeks.isNotEmpty() }
    val lines by produceState<Pair<String, List<OwnText>>?>(null, sent) { value = sent?.let { vm.message(it, whole = week == null) } }
    val message = lines?.let { (code, texts) ->
        val name = sent?.name ?: stringResource(Res.string.routine_share_unnamed)
        val about = sent?.let { course -> course.weeks.singleOrNull()?.let { weekTitle(it) } ?: weeksText(course) }.orEmpty()
        ShareMessage((listOf("$name\n$about", howToUse(sent?.weeks.orEmpty().flatMap { it.items }, Res.string.routine_weeks_share_how), code) + texts.map(OwnTextForm::write)).joinToString("\n\n"), texts.size)
    }
    SharePage(stringResource(if (week == null) Res.string.routine_share else Res.string.routine_week_share), stringResource(Res.string.routine_share_body), message, onBack, before = { TextsNotice(it) }) { Notices(it) }
}

/** Room for the weeks, one of them, and one of its steps. */
internal val THREE_PANE_WIDTH = 1_120.dp
