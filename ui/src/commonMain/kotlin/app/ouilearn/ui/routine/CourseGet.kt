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

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.core.reading.OwnText
import app.ouilearn.core.routine.Course
import app.ouilearn.core.routine.CourseForm
import app.ouilearn.core.routine.ReadCourse
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.datesKeptIn
import app.ouilearn.core.routine.isUnderWay
import app.ouilearn.core.routine.numbersIn
import app.ouilearn.core.routine.startingOn
import app.ouilearn.data.ArrivingCourse
import app.ouilearn.data.freeNumber
import app.ouilearn.data.weekInUse
import app.ouilearn.ui.components.ErrorButtons
import app.ouilearn.ui.components.GroupHeading
import app.ouilearn.ui.components.LocalPageWindow
import app.ouilearn.ui.components.LocalStepLeaves
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.ui.components.MOST_LINES
import app.ouilearn.ui.components.MessageHost
import app.ouilearn.ui.components.PageColumn
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.PastedErrors
import app.ouilearn.ui.components.ReadableWidth
import app.ouilearn.ui.components.ShownError
import app.ouilearn.ui.components.SideBySideOrStacked
import app.ouilearn.ui.components.TWO_PANE_WIDTH
import app.ouilearn.ui.components.errorButtonsStack
import app.ouilearn.ui.components.errorsAsText
import app.ouilearn.ui.components.fillPage
import app.ouilearn.ui.components.heldWhile
import app.ouilearn.ui.components.readingScale
import app.ouilearn.ui.components.rememberFoldColumns
import app.ouilearn.ui.components.tabLeavesField
import app.ouilearn.ui.notes.LocalOpenNotes
import app.ouilearn.ui.reading.CloseBar
import app.ouilearn.ui.reading.Foot
import app.ouilearn.ui.reading.ScrollsOverFoot
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_save
import app.ouilearn.ui.res.errors_count
import app.ouilearn.ui.res.errors_paste_again
import app.ouilearn.ui.res.routine_check_again
import app.ouilearn.ui.res.routine_errors_copy
import app.ouilearn.ui.res.routine_errors_copy_end
import app.ouilearn.ui.res.routine_errors_rest
import app.ouilearn.ui.res.routine_errors_send
import app.ouilearn.ui.res.routine_errors_send_or
import app.ouilearn.ui.res.routine_new
import app.ouilearn.ui.res.routine_paste_field
import app.ouilearn.ui.res.routine_save_later
import app.ouilearn.ui.res.routine_start_offered
import app.ouilearn.ui.res.routine_texts_come
import app.ouilearn.ui.res.routine_weeks_have
import app.ouilearn.ui.res.routine_weeks_same
import app.ouilearn.ui.res.routine_weeks_stay
import app.ouilearn.ui.res.routine_weeks_whole
import app.ouilearn.ui.theme.Spacing
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Whether lines of it are wrong, and the learner hasn't left them out. */
internal fun ArrivingCourse.hasErrors(message: RoutineMessage): Boolean = read.errors.isNotEmpty() && !(message.isLeftOut && read.course != null)

/**
 * A routine in weeks that someone sent: what is wrong with it, or its weeks with the ways to use or keep
 * it. [onOpen] opens a week of it once it is kept, with its ID.
 */
@Composable
internal fun CourseGet(message: RoutineMessage, got: ArrivingCourse, wrong: Boolean, vm: RoutineViewModel, onClose: () -> Unit, onDone: (Int?) -> Unit, onSaved: () -> Unit, onOpen: (String, Int) -> Unit) {
    val read = got.read
    if (!wrong) {
        read.course?.let { course -> PageColumn(ReadableWidth) { CoursePreview(course, read.whole, got.texts, read.leftOut, vm, onClose, onDone, onSaved, onOpen) } }
        return
    }
    val errors = shownErrors(read.errors)
    val all = errorsAsText(pluralStringResource(Res.plurals.routine_errors_copy, read.wrong, read.wrong), errors, stringResource(Res.string.routine_errors_copy_end))
    val leaveOut = if (read.course == null) null else ({ message.leaveOut() })
    val snackbar = remember { SnackbarHostState() }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val scale = readingScale()
        val beside = (LocalWideLayout.current || LocalPageWindow.current != null) && maxWidth >= TWO_PANE_WIDTH * scale
        // Three buttons one above the other leave a small screen too little for the errors with a note under them.
        val noteBelow = noteScrolls() || errorButtonsStack(maxWidth)
        val columns = beside && maxWidth >= THREE_PANE_WIDTH * scale
        PageColumn(if (beside) WIDEST else ReadableWidth) {
            PageScaffold(topBar = { CloseBar(stringResource(Res.string.routine_new), onClose) }, snackbarHost = { MessageHost(snackbar) }) { padding ->
                val page = Modifier.padding(padding).consumeWindowInsets(padding).fillMaxSize().imePadding()
                if (!beside) {
                    ScrollsOverFoot(
                        page,
                        foot = {
                            ErrorButtons(all, snackbar, onLeaveOut = leaveOut, onAgain = message::again)
                            FootNote(stringResource(Res.string.routine_errors_send), noteBelow)
                        },
                    ) {
                        read.course?.let { CourseHeading(it, opens = false) }
                        ErrorList(errors, read.wrong, Modifier.padding(top = if (read.course == null) 0.dp else Spacing.l))
                        Rest(read, vm, Modifier.padding(top = Spacing.xl))
                        ScrolledNote(stringResource(Res.string.routine_errors_send), noteBelow)
                    }
                } else {
                    val sides = rememberFoldColumns(0.dp)
                    val two = !(columns && read.course != null)
                    Row(page.then(sides.modifier), horizontalArrangement = Arrangement.spacedBy(if (two) sides.gap else 0.dp)) {
                        Column(Modifier.weight(if (two) sides.first else 1f).fillMaxHeight().semantics { isTraversalGroup = true }) {
                            Scrolling(Modifier.weight(1f).fillMaxWidth()) { MessageLines(message, read.errors.mapNotNullTo(HashSet()) { it.line }) }
                            Foot {
                                SideBySideOrStacked {
                                    PaleButton(stringResource(Res.string.routine_check_again), enabled = message.text != message.asked) { message.check() }
                                    PaleButton(stringResource(Res.string.errors_paste_again), onClick = message::again)
                                }
                            }
                        }
                        Column(Modifier.weight(if (two) sides.second else 1f).fillMaxHeight().semantics { isTraversalGroup = true }) {
                            Scrolling(Modifier.weight(1f).fillMaxWidth()) {
                                ErrorList(errors, read.wrong)
                                if (!columns) RestNamed(read, vm, Modifier.padding(top = Spacing.xl))
                                ScrolledNote(stringResource(Res.string.routine_errors_send_or))
                            }
                            Foot {
                                ErrorButtons(all, snackbar, onLeaveOut = leaveOut, onAgain = null)
                                FootNote(stringResource(Res.string.routine_errors_send_or))
                            }
                        }
                        if (!two && read.course != null) {
                            Scrolling(Modifier.weight(1f).fillMaxHeight().semantics { isTraversalGroup = true }) { RestNamed(read, vm) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ErrorList(errors: List<ShownError>, wrong: Int, modifier: Modifier = Modifier) {
    GroupHeading(pluralStringResource(Res.plurals.errors_count, wrong, wrong), modifier.padding(bottom = Spacing.m))
    PastedErrors(errors)
}

/** The weeks as they are without the lines that can't be used. They don't open yet, since nothing is kept. */
@Composable
private fun Rest(read: ReadCourse, vm: RoutineViewModel, modifier: Modifier = Modifier) {
    val course = read.course ?: return
    val today = vm.today.collectAsStateWithLifecycle().value?.today ?: return
    GroupHeading(stringResource(Res.string.routine_errors_rest), modifier.padding(bottom = Spacing.xs))
    Weeks(course, today, inUse = null, leftOut = read.leftOut, onOpen = null)
}

/** The same under the name of the routine, on a page that doesn't start with it. */
@Composable
private fun RestNamed(read: ReadCourse, vm: RoutineViewModel, modifier: Modifier = Modifier) = Column(modifier) {
    read.course?.let { CourseHeading(it, opens = false) }
    Rest(read, vm, Modifier.padding(top = Spacing.l))
}

@Composable
private fun CoursePreview(
    arrived: Course,
    isWhole: Boolean,
    texts: Map<String, OwnText>,
    leftOut: Map<Int, Int>,
    vm: RoutineViewModel,
    onClose: () -> Unit,
    onDone: (Int?) -> Unit,
    onSaved: () -> Unit,
    onOpen: (String, Int) -> Unit,
) {
    // One press keeps it, however quickly another follows.
    var pressed by remember { mutableStateOf(false) }
    val own = heldWhile(pressed, vm.own.collectAsStateWithLifecycle().value)
    val courses = heldWhile(pressed, vm.courses.collectAsStateWithLifecycle().value)
    val today by vm.today.collectAsStateWithLifecycle()
    val done by vm.done.collectAsStateWithLifecycle()
    val notes = LocalOpenNotes.current
    val scope = rememberCoroutineScope()
    var both by rememberSaveable { mutableStateOf(false) }
    var dates by rememberSaveable { mutableStateOf(Dates.Its) }
    PageScaffold(topBar = { CloseBar(stringResource(Res.string.routine_new), onClose) }) { padding ->
        val s = own ?: return@PageScaffold
        val all = courses ?: return@PageScaffold
        val day = today?.today ?: return@PageScaffold
        // The one that is here stays as it was found, also while this page closes after keeping a new one.
        val here = remember(arrived) { all.like(arrived) }
        val isKept = here?.course?.let { it.isSameAs(if (isWhole) it.replacedBy(arrived) else it.updatedBy(arrived)) } == true
        // Whoever has it may have moved its dates, and whoever comes late may be learning alone.
        val options = buildMap {
            put(Dates.Its, arrived)
            if (here != null && !both) here.course.datesKeptIn(arrived)?.let { put(Dates.Mine, it) }
            else if (!isKept && arrived.isUnderWay(day)) put(Dates.FromNow, arrived.startingOn(Routine.mondayFor(day)).copy(ofClass = false))
        }
        val course = options[dates] ?: arrived
        val whole = here?.course?.let { if (isWhole) it.replacedBy(course) else it.updatedBy(course) }
        val gone = here?.course?.weeks.orEmpty().count { whole?.week(it.number) == null }
        val same = here != null && whole != null && whole.isSameAs(here.course)
        val onto = here?.takeUnless { both && !same }
        val sent = if (onto == null) course else whole ?: course
        val used = s.weekInUse(onto?.id)?.takeIf { s.routine.enabled }
        val inUse = used?.week?.let { number -> onto?.course?.numbersIn(sent)?.get(number) ?: number }
        val next = (if (onto == null) course.nextFor(day, inUse) else onto.course.nextOf(course, sent, day, inUse))?.takeIf { it.items.isNotEmpty() }
        val open: (Int) -> Unit = { number ->
            if (!pressed) {
                pressed = true
                if (same && onto != null) onOpen(onto.id, number) else scope.launch { onOpen(vm.saveSent(sent, texts, onto?.id, notes), number) }
            }
        }
        val uses = next != null && !(same && next.number == inUse && used != null && next.has(used))
        val foot: (@Composable ColumnScope.() -> Unit)? = if (!uses && same) null else {
            {
                val later: @Composable () -> Unit = {
                    // The weeks go into the routine in use at once, so nothing waits for later.
                    PaleButton(stringResource(if (!uses && inUse != null) Res.string.action_save else Res.string.routine_save_later), Modifier.fillMaxWidth()) {
                        if (!pressed) {
                            pressed = true
                            scope.launch {
                                vm.saveSent(sent, texts, onto?.id, notes)
                                onSaved()
                            }
                        }
                    }
                }
                val early = !same && inUse == null && course.start.let { it != null && it > day }
                val note = stringResource(if (early) Res.string.routine_start_offered else Res.string.routine_weeks_stay)
                if (uses) UseButtons(s, next.toUse(sent.name, onto?.id.orEmpty()), all, done.orEmpty(), note, next.number, more = if (same) emptyList() else listOf(later)) { beside ->
                    if (!pressed) {
                        pressed = true
                        vm.useSent(sent, texts, onto?.id, next.number, notes, beside)
                        onDone(if (beside) s.freeNumber else used?.beside)
                    }
                } else {
                    later()
                    FootNote(note)
                }
            }
        }
        ScrollsOverFoot(Modifier.padding(padding).fillPage(), foot = foot) {
            CourseHeading(course)
            StartRow(course, day, Modifier.padding(top = Spacing.xs))
            if (here != null && !same) {
                val said = if (gone == 0) stringResource(Res.string.routine_weeks_have) else pluralStringResource(Res.plurals.routine_weeks_whole, gone, gone)
                SameName(said, both, Modifier.padding(top = Spacing.m)) { both = !both }
            }
            DatesChoice(options, if (dates in options) dates else Dates.Its, day, Modifier.padding(top = Spacing.m)) { dates = it }
            Weeks(course, day, inUse, Modifier.padding(top = Spacing.m), leftOut, onOpen = open)
            if (!same) ScrolledNote(stringResource(Res.string.routine_weeks_stay))
            if (next != null) ScrolledFullestDay(s, next.toUse(sent.name, onto?.id.orEmpty()), done.orEmpty())
            Column(Modifier.padding(top = Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
                if (texts.isNotEmpty()) Quiet(pluralStringResource(Res.plurals.routine_texts_come, texts.size, texts.size))
                if (same) {
                    Text(stringResource(Res.string.routine_weeks_same), style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}

/**
 * The message to correct, each line of the routine in it with its number. The lines that are [wrong] stand
 * out, and once something is changed those that still say the same.
 */
@Composable
private fun MessageLines(message: RoutineMessage, wrong: Set<Int>) {
    val scheme = MaterialTheme.colorScheme
    val leaves = LocalStepLeaves.current
    val text = heldWhile(leaves, message.text)
    val asked = heldWhile(leaves, message.asked.orEmpty())
    val before = remember(asked, wrong) { linesOf(asked).filter { it.number in wrong }.mapTo(HashSet()) { asked.substring(it.start, it.end) } }
    val lines = remember(text, before) { linesOf(text).map { it to if (text == asked) it.number in wrong else text.substring(it.start, it.end) in before } }
    val style = MaterialTheme.typography.bodyMedium.copy(color = scheme.onSurface)
    val measurer = rememberTextMeasurer(NUMBERS_KEPT)
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val presses = remember { MutableInteractionSource() }
    val label = @Composable { Text(stringResource(Res.string.routine_paste_field)) }
    val bold = VisualTransformation { shown ->
        TransformedText(
            buildAnnotatedString {
                append(shown.text)
                lines.forEach { (line, isWrong) -> if (isWrong && line.end <= shown.length) addStyle(SpanStyle(fontWeight = FontWeight.Bold), line.start, line.end) }
            },
            OffsetMapping.Identity,
        )
    }
    BasicTextField(
        value = text,
        onValueChange = message::correct,
        textStyle = style,
        cursorBrush = SolidColor(scheme.primary),
        maxLines = NUMBERED_LINES,
        visualTransformation = bold,
        onTextLayout = { layout = it },
        interactionSource = presses,
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, capitalization = KeyboardCapitalization.None),
        modifier = Modifier.fillMaxWidth().tabLeavesField(),
        decorationBox = { field ->
            OutlinedTextFieldDefaults.DecorationBox(
                value = text,
                innerTextField = {
                    val gutter = GUTTER * readingScale()
                    Box(
                        Modifier.fillMaxWidth().drawBehind {
                            // The numbers don't scroll with the lines of a field that has more than it shows.
                            val placed = layout?.takeIf { it.layoutInput.text.length == text.length && it.lineCount <= NUMBERED_LINES } ?: return@drawBehind
                            lines.forEach { (line, isWrong) ->
                                val first = placed.getLineForOffset(line.start)
                                val top = placed.getLineTop(first)
                                if (isWrong) {
                                    // Up to the outline of the field, and not over it.
                                    val edge = (Spacing.m - 1.dp).toPx()
                                    val bottom = placed.getLineBottom(placed.getLineForOffset(line.end))
                                    drawRect(scheme.surfaceContainerHigh, Offset(-gutter.toPx() - edge, top), Size(size.width + gutter.toPx() + 2 * edge, bottom - top))
                                }
                                val number = measurer.measure(
                                    line.number.toString(),
                                    if (isWrong) style.copy(color = scheme.error, fontWeight = FontWeight.Bold) else style.copy(color = scheme.onSurfaceVariant),
                                )
                                drawText(number, topLeft = Offset(-NUMBER_GAP.toPx() - number.size.width, placed.getLineBaseline(first) - number.firstBaseline))
                            }
                        },
                        propagateMinConstraints = true,
                    ) { field() }
                },
                enabled = true,
                singleLine = false,
                visualTransformation = VisualTransformation.None,
                interactionSource = presses,
                label = label,
                contentPadding = OutlinedTextFieldDefaults.contentPaddingWithoutLabel(start = Spacing.m + GUTTER * readingScale(), end = Spacing.m),
            )
        },
    )
}

/** Where a line of the routine is in the message, and its [number] in the errors. */
private class MessageLine(val number: Int, val start: Int, val end: Int)

/** The lines of the routine in [message], up to its end. What stands before and after it has no numbers. */
private fun linesOf(message: String): List<MessageLine> {
    val routine = CourseForm.only(message) ?: return emptyList()
    var at = message.indexOf(routine)
    val out = ArrayList<MessageLine>()
    val lines = routine.split('\n')
    val end = CourseForm.endOf(lines)
    for (line in if (end < 0) lines else lines.take(end + 1)) {
        out += MessageLine(out.size + 1, at, at + line.length)
        at += line.length + 1
    }
    return out
}

/** Room for the numbers beside the message, and between them and it. */
private val GUTTER = 36.dp
private val NUMBER_GAP = 12.dp

/** As [MOST_LINES], with smaller lines. A routine of forty weeks still has all its numbers. */
private const val NUMBERED_LINES = 1_000

/** The numbers of a page stay measured while it is typed in. */
private const val NUMBERS_KEPT = 200
