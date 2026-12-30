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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import app.ouilearn.data.hasRoomToUse
import app.ouilearn.ui.components.BarButton
import app.ouilearn.ui.components.Chevron
import app.ouilearn.ui.components.ClosesSide
import app.ouilearn.ui.components.ComeInWith
import app.ouilearn.ui.components.GroupHeading
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.ui.components.MenuItem
import app.ouilearn.ui.components.MoreButton
import app.ouilearn.ui.components.PLACE_INSET
import app.ouilearn.ui.components.PageColumn
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.PlaceDivider
import app.ouilearn.ui.components.ReadableWidth
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.StillReading
import app.ouilearn.ui.components.TWO_PANE_WIDTH
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.components.bleed
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.readingScale
import app.ouilearn.ui.components.rememberFoldColumns
import app.ouilearn.ui.mistakes.BackBar
import app.ouilearn.ui.notes.LocalOpenNotes
import app.ouilearn.ui.platform.BackHandler
import app.ouilearn.ui.reading.Foot
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_delete
import app.ouilearn.ui.res.routine_rename
import app.ouilearn.ui.res.routine_screen_title
import app.ouilearn.ui.res.routine_share
import app.ouilearn.ui.res.routine_share_body
import app.ouilearn.ui.res.routine_share_unnamed
import app.ouilearn.ui.res.routine_use_week
import app.ouilearn.ui.res.routine_week
import app.ouilearn.ui.res.routine_week_changes
import app.ouilearn.ui.res.routine_week_off
import app.ouilearn.ui.res.routine_week_off_rest
import app.ouilearn.ui.res.routine_week_share
import app.ouilearn.ui.res.routine_week_subject
import app.ouilearn.ui.res.routine_week_subject_field
import app.ouilearn.ui.res.routine_week_used
import app.ouilearn.ui.res.routine_weeks_open
import app.ouilearn.ui.res.routine_weeks_share_how
import app.ouilearn.ui.res.routine_weeks_stay
import app.ouilearn.ui.res.routines_full
import app.ouilearn.ui.res.routines_unnamed
import app.ouilearn.ui.theme.Spacing
import org.jetbrains.compose.resources.stringResource

/** Where the pages of a routine in weeks lead. Each has the number of a week, and [share] none for all of them. [named] is the lesson or text that a step asks for. */
data class CourseLinks(val week: (Int) -> Unit, val step: (Int, RoutineStep) -> Unit, val add: (Int) -> Unit, val share: (Int?) -> Unit, val named: (RoutineStep) -> Unit)

/**
 * The routine in weeks kept under [id]: its weeks, and the one to use now. A wide page has one of them
 * beside the others, and with more room one of its steps beside that.
 */
@Composable
fun CourseScreen(id: String, onBack: () -> Unit, open: CourseLinks) {
    val naming = rememberNaming()
    CoursePages(id, onBack, open, naming)
    NamingDialog(id, naming)
}

/** The page of [CourseScreen]. A wide one opens with the week [start], or the one to use, and with [startStep]. */
@Composable
private fun CoursePages(id: String, onBack: () -> Unit, open: CourseLinks, naming: Naming, start: Int? = null, startStep: RoutineStep? = null) {
    val vm = routineViewModel()
    val courses by vm.courses.collectAsStateWithLifecycle()
    val own by vm.own.collectAsStateWithLifecycle()
    val today by vm.today.collectAsStateWithLifecycle()
    val kept = courses?.firstOrNull { it.id == id }
    var opened by rememberSaveable { mutableStateOf(start) }
    var key by rememberSaveable { mutableStateOf(startStep?.key) }
    var picking by rememberSaveable { mutableStateOf(false) }
    var adding by rememberSaveable { mutableStateOf(false) }
    BackWhenGone(courses != null && kept == null, onBack)
    ComeInWith(ready = kept != null && own != null && today != null)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val s = own
        val day = today?.today
        if (kept == null || s == null || day == null) {
            PageScaffold(topBar = { BackBar("", onBack) }) {}
            return@BoxWithConstraints
        }
        val course = kept.course
        val at = standing(kept, s.routine, day)
        if (!isWide()) {
            PageColumn(ReadableWidth) { WeeksPage(kept, at, s, courses.orEmpty(), day, vm, onBack, open, naming) }
            return@BoxWithConstraints
        }
        val week = opened?.let(course::week) ?: at.next ?: course.weeks.first()
        val of = WeekOf(id, week.number)
        val weekVm = routineViewModel(of)
        val beside = maxWidth >= THREE_PANE_WIDTH * readingScale()
        val step = key?.let(RoutineStep::ofKey)?.takeIf { beside && week.items.any { item -> item.step == it } }
        if (adding) {
            val resumed = LocalLifecycleOwner.current.lifecycle.currentStateAsState().value.isAtLeast(Lifecycle.State.RESUMED)
            BackHandler(enabled = resumed) { adding = false }
            PageColumn(ReadableWidth) {
                AddStepScreen(onBack = { adding = false }, onAdded = { added ->
                    adding = false
                    if (beside) key = added.key else open.step(week.number, added)
                }, week = of)
            }
            return@BoxWithConstraints
        }
        if (picking && step != null) {
            PageColumn(ReadableWidth) {
                ReplaceStepPage(step, weekVm, onBack = { picking = false }) {
                    key = it.key
                    picking = false
                }
            }
            return@BoxWithConstraints
        }
        ClosesSide(open = step != null) { key = null }
        PageColumn(WIDEST) {
            PageScaffold(topBar = { BackBar(course.name?.let { fr(it) } ?: stringResource(Res.string.routines_unnamed), onBack) { CourseActions(kept, week, vm, naming, open.share) } }) { padding ->
                val sides = rememberFoldColumns(0.dp)
                Row(Modifier.padding(padding).fillMaxSize().then(sides.modifier), horizontalArrangement = Arrangement.spacedBy(sides.gap)) {
                    Scrolling(Modifier.weight(sides.first)) {
                        GroupHeading(weeksText(course), Modifier.padding(bottom = Spacing.xs))
                        Weeks(course, day, at.inUse, unfinished = unfinishedIn(course, at.inUse, vm), shown = week.number) {
                            opened = it
                            key = null
                        }
                    }
                    Scrolling(Modifier.weight(sides.second), start = Spacing.s) {
                        InUsePanel {
                            Column(Modifier.weight(1f).padding(end = Spacing.s), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(weekTitle(week), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
                                weekStart(week)?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                            }
                        }
                        WeekSteps(weekVm, dated = week.start != null, shown = step, onStep = { if (beside) key = it.key else open.step(week.number, it) }, onAdd = { adding = true })
                        Column(Modifier.padding(top = Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.m)) { UseWeek(kept, week, s, courses.orEmpty(), vm, Modifier) }
                        Quiet(stringResource(Res.string.routine_week_changes), Modifier.padding(top = Spacing.m))
                    }
                    if (step != null) {
                        val shown = weekVm.settings.collectAsStateWithLifecycle().value
                        Scrolling(Modifier.width(SIDE_WIDTH), start = Spacing.s) {
                            if (shown != null) key(week.number, step.key) { StepPanel(shown, step, weekVm, open.named, onPick = { picking = true }, onClose = { key = null }) }
                        }
                    }
                }
            }
        }
    }
}

/** One week of the routine kept under [id], which a wide page shows beside the others with [step] open. [onClose] leaves the routine, and [onBack] shows its weeks. */
@Composable
fun CourseWeekScreen(id: String, number: Int, onBack: () -> Unit, onClose: () -> Unit, open: CourseLinks, step: RoutineStep? = null) {
    val naming = rememberNaming()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (isWide()) CoursePages(id, onClose, open, naming, number, step)
        else PageColumn(ReadableWidth) { if (step == null) WeekPage(id, number, onBack, open, naming) else RoutineStepScreen(step, onBack, WeekOf(id, number), open.named) }
    }
    NamingDialog(id, naming)
}

@Composable
private fun BoxWithConstraintsScope.isWide() = LocalWideLayout.current && maxWidth >= TWO_PANE_WIDTH * readingScale()

/** Leaves a page of a routine that was deleted, or whose saving was undone. */
@Composable
private fun BackWhenGone(gone: Boolean, onBack: () -> Unit) {
    val back by rememberUpdatedState(onBack)
    LaunchedEffect(gone) { if (gone) back() }
}

/** The same for a page about one [week] of a routine, such as the one that adds a step to it. */
@Composable
internal fun BackWhenGone(vm: RoutineViewModel, week: WeekOf, onBack: () -> Unit) {
    val courses by vm.courses.collectAsStateWithLifecycle()
    BackWhenGone(courses?.none { it.id == week.course && it.course.week(week.week) != null } == true, onBack)
}

@Composable
private fun WeeksPage(kept: KeptCourse, at: CourseStanding, s: Settings, courses: List<KeptCourse>, today: Long, vm: RoutineViewModel, onBack: () -> Unit, open: CourseLinks, naming: Naming) {
    PageScaffold(topBar = { BackBar(stringResource(Res.string.routine_screen_title), onBack) { CourseActions(kept, null, vm, naming, open.share) } }) { padding ->
        val scroll = rememberScrollState()
        Column(Modifier.padding(padding).fillMaxSize()) {
            ScrollCueBox(state = scroll, fadeColor = MaterialTheme.colorScheme.background, modifier = Modifier.weight(1f).fillMaxWidth()) {
                Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(start = Spacing.l, end = Spacing.l, top = Spacing.s, bottom = Spacing.xl)) {
                    CourseHeading(kept.course)
                    Weeks(kept.course, today, at.inUse, Modifier.padding(top = Spacing.m), unfinished = unfinishedIn(kept.course, at.inUse, vm), onOpen = open.week)
                    ScrolledNote(stringResource(Res.string.routine_weeks_stay))
                }
            }
            val next = at.next
            if (next != null && (next.items.isNotEmpty() || next.number == at.inUse)) {
                Foot {
                    UseWeek(kept, next, s, courses, vm, Modifier.fillMaxWidth())
                    FootNote(stringResource(Res.string.routine_weeks_stay))
                }
            }
        }
    }
}

/** How many lessons and texts are left in each week of [course] before the one [inUse]. A routine that isn't in use, such as a teacher's own, has nothing to finish. */
@Composable
private fun unfinishedIn(course: Course, inUse: Int?, vm: RoutineViewModel): Map<Int, Int> {
    val done = vm.done.collectAsStateWithLifecycle().value
    return if (inUse == null || done == null) emptyMap() else course.unfinished(inUse, done)
}

/** The name of a routine in weeks, how many there are, and that they open, when each [opens]. */
@Composable
internal fun CourseHeading(course: Course, opens: Boolean = true) {
    Text(course.name?.let { fr(it) } ?: stringResource(Res.string.routine_share_unnamed), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
    Quiet(if (opens) weeksText(course) + ". " + stringResource(Res.string.routine_weeks_open) else weeksText(course), Modifier.padding(top = Spacing.xs))
}

@Composable
private fun WeekPage(id: String, number: Int, onBack: () -> Unit, open: CourseLinks, naming: Naming) {
    val vm = routineViewModel()
    val courses by vm.courses.collectAsStateWithLifecycle()
    val own by vm.own.collectAsStateWithLifecycle()
    val kept = courses?.firstOrNull { it.id == id }
    val week = kept?.course?.week(number)
    BackWhenGone(courses != null && week == null, onBack)
    ComeInWith(ready = kept != null && own != null)
    PageScaffold(topBar = { BackBar(stringResource(Res.string.routine_week, number), onBack) { if (kept != null && week != null) WeekActions(week, naming, open.share) } }) { padding ->
        val s = own ?: return@PageScaffold
        if (kept == null || week == null) return@PageScaffold StillReading(padding)
        val scroll = rememberScrollState()
        Column(Modifier.padding(padding).fillMaxSize()) {
            ScrollCueBox(state = scroll, fadeColor = MaterialTheme.colorScheme.background, modifier = Modifier.weight(1f).fillMaxWidth()) {
                Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(start = Spacing.l, end = Spacing.l, top = Spacing.s, bottom = Spacing.xl)) {
                    val name = kept.course.name?.let { fr(it) }
                    Text(week.about?.let { fr(it) } ?: name ?: stringResource(Res.string.routine_week, number), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
                    val under = listOfNotNull(name.takeIf { week.about != null }, weekStart(week)).joinToString(" · ")
                    if (under.isNotEmpty()) Quiet(under, Modifier.padding(top = Spacing.xs))
                    WeekSteps(routineViewModel(WeekOf(id, number)), dated = week.start != null, shown = null, onStep = { open.step(number, it) }, onAdd = { open.add(number) })
                    ScrolledNote(stringResource(Res.string.routine_week_changes))
                }
            }
            Foot {
                UseWeek(kept, week, s, courses.orEmpty(), vm, Modifier.fillMaxWidth())
                FootNote(stringResource(Res.string.routine_week_changes))
            }
        }
    }
}

/** The steps of the week that [vm] is about, and **Add a step**. Only a week off that is [dated] is known to the streak. */
@Composable
private fun WeekSteps(vm: RoutineViewModel, dated: Boolean, shown: RoutineStep?, onStep: (RoutineStep) -> Unit, onAdd: () -> Unit) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val done by vm.done.collectAsStateWithLifecycle()
    val routine = settings?.routine ?: return
    val names = rememberNamed(routine) ?: return
    val finished = done ?: return
    if (routine.items.isEmpty()) Quiet(stringResource(if (dated) Res.string.routine_week_off_rest else Res.string.routine_week_off), Modifier.padding(top = Spacing.l))
    Column(Modifier.bleed(PLACE_INSET).padding(top = Spacing.m)) {
        routine.items.forEachIndexed { i, item ->
            if (i > 0) PlaceDivider()
            val presses = remember { MutableInteractionSource() }
            StepLine(
                item.kind.stepIcon,
                stepName(item.step, names.mapValues { it.value.title }).title,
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
private fun UseWeek(kept: KeptCourse, week: CourseWeek, s: Settings, courses: List<KeptCourse>, vm: RoutineViewModel, modifier: Modifier) {
    val notes = LocalOpenNotes.current
    val inUse = s.routine.enabled && s.routine.course == kept.id && s.routine.week == week.number
    if (inUse && week.has(s.routine)) {
        Text(stringResource(Res.string.routine_week_used, week.number), modifier, style = MaterialTheme.typography.titleMedium, textAlign = if (modifier == Modifier) null else TextAlign.Center)
    } else if (week.items.isNotEmpty()) {
        val room = s.hasRoomToUse(week.toUse(kept.course.name, kept.id), courses.hold(s.routine))
        Button(onClick = { vm.useWeek(kept, week, notes) }, enabled = room, shapes = pressShapes(), modifier = modifier.heightIn(min = 48.dp)) {
            Text(stringResource(Res.string.routine_use_week, week.number), textAlign = TextAlign.Center)
        }
        if (!room) Quiet(stringResource(Res.string.routines_full, Routine.MAX_SAVED), align = if (modifier == Modifier) null else TextAlign.Center)
    }
}

/** **Share this routine**, and what else can be done with [kept], and on a wide page with the [week] beside its weeks. */
@Composable
private fun CourseActions(kept: KeptCourse, week: CourseWeek?, vm: RoutineViewModel, naming: Naming, onShare: (Int?) -> Unit) {
    val notes = LocalOpenNotes.current
    val share = stringResource(Res.string.routine_share)
    BarButton(share, "square.and.arrow.up", onClick = { onShare(null) }) {
        Tip(share) { IconButton(onClick = { onShare(null) }) { Icon(Icons.Outlined.Share, contentDescription = share) } }
    }
    MoreButton(
        (if (week == null) emptyList() else weekItems(week, onShare) { naming.week = week.number }) +
            MenuItem(stringResource(Res.string.routine_rename), "pencil") { naming.course = true } +
            MenuItem(stringResource(Res.string.action_delete), "trash") { vm.deleteCourse(kept.id, notes) },
    )
}

@Composable
private fun WeekActions(week: CourseWeek, naming: Naming, onShare: (Int?) -> Unit) = MoreButton(weekItems(week, onShare) { naming.week = week.number })

/** What the learner is giving words to: the name of the routine in weeks, or the subject of one [week]. */
private class Naming(course: MutableState<Boolean>, week: MutableState<Int?>) {
    var course by course
    var week by week
}

@Composable
private fun rememberNaming(): Naming {
    val course = rememberSaveable { mutableStateOf(false) }
    val week = rememberSaveable { mutableStateOf<Int?>(null) }
    return remember { Naming(course, week) }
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
    naming.week?.let(kept.course::week)?.let { week -> DescribeDialog(kept, week, vm) { naming.week = null } }
}

@Composable
private fun weekItems(week: CourseWeek, onShare: (Int?) -> Unit, onDescribe: () -> Unit): List<MenuItem> = listOf(
    MenuItem(stringResource(Res.string.routine_week_share), "square.and.arrow.up") { onShare(week.number) },
    MenuItem(stringResource(Res.string.routine_week_subject), "pencil", onDescribe),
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
    val lines by produceState<Pair<String, List<OwnText>>?>(null, sent) { value = sent?.let { vm.message(it) } }
    val message = lines?.let { (code, texts) ->
        val name = sent?.name ?: stringResource(Res.string.routine_share_unnamed)
        val about = sent?.let { course -> course.weeks.singleOrNull()?.let { weekTitle(it) } ?: weeksText(course) }.orEmpty()
        ShareMessage((listOf("$name\n$about", howToUse(sent?.weeks.orEmpty().flatMap { it.items }, Res.string.routine_weeks_share_how), code) + texts.map(OwnTextForm::write)).joinToString("\n\n"), texts.size)
    }
    SharePage(stringResource(if (week == null) Res.string.routine_share else Res.string.routine_week_share), stringResource(Res.string.routine_share_body), message, onBack, before = { TextsNotice(it) }) { Notices(it) }
}

/** Room for the weeks, one of them, and one of its steps. */
internal val THREE_PANE_WIDTH = 1_120.dp
