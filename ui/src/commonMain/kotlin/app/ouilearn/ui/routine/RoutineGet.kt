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
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import app.ouilearn.core.notes.noteFirstLine
import app.ouilearn.core.reading.OwnText
import app.ouilearn.core.reading.OwnTextForm
import app.ouilearn.core.routine.CourseForm
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineCode
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.routine.RoutineStep
import app.ouilearn.core.routine.SharedRoutine
import app.ouilearn.core.text.withLineEnds
import app.ouilearn.data.FormKind
import app.ouilearn.data.freeNumber
import app.ouilearn.data.goesBeside
import app.ouilearn.data.ownRoutine
import app.ouilearn.ui.DraftBar
import app.ouilearn.ui.FormKeeper
import app.ouilearn.ui.HeldKeeper
import app.ouilearn.ui.Written
import app.ouilearn.ui.components.BarTitle
import app.ouilearn.ui.components.ChoiceChip
import app.ouilearn.ui.components.InWindow
import app.ouilearn.ui.components.LocalPageWindow
import app.ouilearn.ui.components.PLACE_INSET
import app.ouilearn.ui.components.PageColumn
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.PageWindowBar
import app.ouilearn.ui.components.Panel
import app.ouilearn.ui.components.PlaceDivider
import app.ouilearn.ui.components.ReadableWidth
import app.ouilearn.ui.components.ScreenBar
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.SideBySideOrStacked
import app.ouilearn.ui.components.SideSteps
import app.ouilearn.ui.components.StillReading
import app.ouilearn.ui.components.Tag
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.components.WindowSize
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.bleed
import app.ouilearn.ui.components.fillPage
import app.ouilearn.ui.components.focusedWithKeyboard
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.heldWhile
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.tabLeavesField
import app.ouilearn.ui.mistakes.BackBar
import app.ouilearn.ui.notes.LocalOpenNotes
import app.ouilearn.ui.platform.BackHandler
import app.ouilearn.ui.platform.text
import app.ouilearn.ui.reading.CloseBar
import app.ouilearn.ui.reading.ScrollsOverFoot
import app.ouilearn.ui.rememberKeeping
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_close
import app.ouilearn.ui.res.own_keep_both
import app.ouilearn.ui.res.routine_add_to_mine
import app.ouilearn.ui.res.routine_again_lesson
import app.ouilearn.ui.res.routine_again_text
import app.ouilearn.ui.res.routine_code_damaged
import app.ouilearn.ui.res.routine_code_newer
import app.ouilearn.ui.res.routine_code_none
import app.ouilearn.ui.res.routine_full
import app.ouilearn.ui.res.routine_get_note
import app.ouilearn.ui.res.routine_get_off
import app.ouilearn.ui.res.routine_have
import app.ouilearn.ui.res.routine_included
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
import app.ouilearn.ui.res.routine_texts_come
import app.ouilearn.ui.res.routine_texts_missing
import app.ouilearn.ui.theme.Spacing
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** The message on the page. It can be longer than what Android lets a page save, as texts can come with a routine. */
class RoutineMessage(message: String?) : ViewModel() {
    /** The message the page opened with, which is still where it came from. */
    val arrived = message.orEmpty().let(::withLineEnds)

    /** What the learner sees and can change. */
    var text by mutableStateOf(arrived)

    /** What the page says something about, or null while the message is still to be pasted. */
    var asked by mutableStateOf(message?.let(::withLineEnds))
        private set

    /** The message whose wrong lines are to be left out. */
    private var without by mutableStateOf<String?>(null)

    /** This message was on the page before it was made again, after a rotation say, so it is newer than what was saved. */
    private var live = false
    val isLeftOut: Boolean get() = asked != null && without == asked

    fun write(message: String) {
        text = withLineEnds(message.take(LONGEST))
        asked = null
    }

    /** Changes the message without asking about it yet. */
    fun correct(message: String) {
        text = withLineEnds(message.take(LONGEST))
    }

    fun check(message: String = text) {
        asked = withLineEnds(message.take(LONGEST))
    }

    fun leaveOut() {
        without = asked
    }

    /** Back to the page where it is pasted, with what is there. */
    fun close() {
        asked = null
    }

    /** Back to an empty page, to paste a message again. */
    fun again() = write("")

    /** What was written or pasted here, for a draft; null while there is only what the page opened with. */
    val unsaved: Written? get() = if (text.isBlank() || text == arrived) null else Written(noteFirstLine(text), mapOf(TEXT to text, ASKED to (asked != null).toString()))

    /** Puts a draft in the field. A page made [again] also shows what it said about it. */
    fun fillIn(fields: Map<String, String>, again: Boolean = false) {
        text = fields[TEXT].orEmpty()
        asked = if (again && fields[ASKED].toBoolean()) text else null
    }

    /** The page as it opened. */
    fun reset() {
        text = arrived
        asked = arrived.ifEmpty { null }
    }

    /** Of a very long message only the routine is kept, which then says that its texts are missing. */
    internal fun kept(): List<String> {
        live = true
        val written = short(text)
        val shown = asked?.let(::short).orEmpty()
        // Both are most often the same, and together they could be more than Android keeps.
        return listOf(written, if (shown == written) SAME else shown, isLeftOut.toString())
    }

    private fun short(message: String) = when {
        message.length <= SAVED -> message
        CourseForm.isIn(message) -> CourseForm.only(message)?.takeIf { it.length <= SAVED_LINES }.orEmpty()
        else -> RoutineCode.find(message) ?: message.take(SAVED)
    }

    internal fun restore(kept: List<String>) {
        if (live || kept.size < 3) return
        text = kept[0]
        asked = kept[1].let { if (it == SAME) text else it }.ifEmpty { null }
        if (kept[2].toBoolean()) without = asked
    }

    private companion object {
        // The names of the fields in a draft. They are stored.
        const val TEXT = "text"
        const val ASKED = "asked"
        const val SAVED = 10_000

        /** A routine in weeks is all lines, with no short code to find it by. */
        const val SAVED_LINES = 40_000
        const val SAME = "="

        /** Room for a routine with as many texts as it can name. */
        const val LONGEST = 600_000
    }
}

/**
 * A routine someone sent. With a [code], which came as a shared text, it is shown at once, and [received]
 * says that its whole message was handed over too, and [listed] that it is one of those on the page of
 * routines. Without one the learner pastes the message first.
 * [onDone] leaves once the routine is used or its steps are added, with the number of the routine in use
 * that has them, [onOpen] opens a week of one in weeks that was kept, and [onText] opens a message that
 * holds a text for Reading and no routine.
 */
@Composable
fun RoutineGetScreen(
    code: String?,
    onBack: () -> Unit,
    onDone: (beside: Int?) -> Unit,
    onSaved: () -> Unit = { onDone(null) },
    received: Boolean = false,
    listed: Boolean = false,
    onOpen: (id: String, week: Int) -> Unit = { _, _ -> },
    onText: (String) -> Unit = {},
) {
    val vm = routineViewModel()
    val open = LocalOpenNotes.current
    // The code of a routine in weeks is only its start, which says nothing without the message.
    val message = appViewModel(key = "message-$code") { RoutineMessage((if (received) open?.takeReceived() else null) ?: code?.takeUnless(CourseForm::isIn)) }
    rememberSaveable(saver = Saver<Unit, List<String>>(save = { message.kept() }, restore = { message.restore(it) })) { }
    var draft by rememberSaveable { mutableStateOf<String?>(null) }
    val keeper = appViewModel(key = "message-draft-$code") { services ->
        HeldKeeper(FormKeeper(services.forms, FormKind.Routine, given = message.arrived, id = draft).also { new -> new.begin()?.let { message.fillIn(it, new.again) } })
    }.keeper
    SideEffect { draft = keeper.id }
    val leave = rememberKeeping(keeper, { message.fillIn(it) }) { message.unsaved }
    val close = {
        leave()
        onBack()
    }
    val done = { beside: Int? ->
        keeper.done()
        onDone(beside)
    }
    val saved = {
        keeper.done()
        onSaved()
    }
    val opened = { id: String, week: Int ->
        keeper.done()
        onOpen(id, week)
    }
    val resumed = LocalLifecycleOwner.current.lifecycle.currentStateAsState().value.isAtLeast(Lifecycle.State.RESUMED)
    val asked = message.asked
    val read by produceState<GotRoutine?>(null, asked) { value = asked?.let { vm.read(it) } }
    val got = read
    val found = got?.shared as? SharedRoutine.Read
    val course = got?.course
    val shows = asked != null && got != null && (found != null || course != null)
    val back = if (code != null) close else message::close
    val wrong = course != null && course.hasErrors(message)
    if (shows) {
        BackHandler(enabled = resumed && (code == null || message.unsaved != null), onBack = back)
        InWindow(
            typed = message.unsaved != null,
            inner = code == null,
            // The message to correct needs room beside what is wrong with it.
            size = if (wrong) WindowSize.Full else null,
            leave = close,
        )
    } else if (code != null && asked != null && got == null) {
        // Just after the app starts this takes a moment, and the page to paste a message would look as if none had come.
        PageColumn(ReadableWidth) { NotReadYet(close) }
        return
    } else {
        BackHandler(enabled = resumed && message.unsaved != null, onBack = close)
        InWindow(typed = message.unsaved != null)
    }
    SideSteps(if (shows) 1 else 0, got to wrong, "message") { step, (read, isWrong) ->
        if (step == 1) {
            val weeks = read?.course
            val one = read?.shared as? SharedRoutine.Read
            if (weeks != null) CourseGet(message, weeks, isWrong, vm, back, done, saved, opened)
            else if (one != null) PageColumn(ReadableWidth) { Preview(one, read.texts, read.missing, sent = !listed, vm, back, done, saved) }
            return@SideSteps
        }
        PageColumn(ReadableWidth) {
            PasteScreen(
                message.text,
                onText = message::write,
                problem = when (read?.shared) {
                    SharedRoutine.None -> Res.string.routine_code_none
                    SharedRoutine.Damaged -> Res.string.routine_code_damaged
                    SharedRoutine.Newer -> Res.string.routine_code_newer
                    else -> null
                },
                onShow = {
                    if (!RoutineCode.isIn(it) && OwnTextForm.isIn(it)) {
                        keeper.done()
                        onText(it)
                    } else {
                        message.check(it)
                    }
                },
                onBack = close,
            ) { DraftBar(keeper, reset = message::reset) }
        }
    }
}

/** The page of a routine until it has been read. */
@Composable
private fun NotReadYet(onClose: () -> Unit) =
    PageScaffold(topBar = { CloseBar(stringResource(Res.string.routine_new), onClose) }) { padding -> StillReading(padding) }

@Composable
private fun PasteScreen(text: String, onText: (String) -> Unit, problem: StringResource?, onShow: (String) -> Unit, onBack: () -> Unit, draft: @Composable () -> Unit) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var nothing by remember { mutableStateOf(false) }
    val said = if (nothing) Res.string.routine_paste_empty else problem
    PageScaffold(topBar = { BackBar(stringResource(Res.string.routine_paste), onBack) }) { padding ->
        val scroll = rememberScrollState()
        ScrollCueBox(state = scroll, fadeColor = MaterialTheme.colorScheme.background, modifier = Modifier.padding(padding).fillPage().imePadding()) {
            Column(
                Modifier.fillPage().verticalScroll(scroll).padding(start = Spacing.l, end = Spacing.l, top = Spacing.s, bottom = Spacing.xl),
                verticalArrangement = Arrangement.spacedBy(Spacing.l),
            ) {
                draft()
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
                    modifier = Modifier.fillMaxWidth().focusedWithKeyboard(text.isEmpty()).tabLeavesField(),
                )
                SideBySideOrStacked {
                    PaleButton(stringResource(Res.string.routine_paste_button)) {
                        scope.launch {
                            val copied = clipboard.text().orEmpty()
                            nothing = copied.isBlank()
                            if (!nothing) {
                                onText(copied)
                                onShow(copied)
                            }
                        }
                    }
                    Button(onClick = { nothing = false; onShow(text) }, enabled = text.isNotBlank(), shapes = pressShapes(), modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(stringResource(Res.string.routine_paste_show), textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}

@Composable
private fun Preview(shared: SharedRoutine.Read, texts: Map<RoutineStep, OwnText>, missing: Int, sent: Boolean, vm: RoutineViewModel, onClose: () -> Unit, onDone: (Int?) -> Unit, onSaved: () -> Unit) {
    // One press counts, however quickly another follows.
    var pressed by remember { mutableStateOf(false) }
    val settings = heldWhile(pressed, vm.settings.collectAsStateWithLifecycle().value)
    val done by vm.done.collectAsStateWithLifecycle()
    val today by vm.today.collectAsStateWithLifecycle()
    val courses by vm.courses.collectAsStateWithLifecycle()
    val notes = LocalOpenNotes.current
    val once = { leave: () -> Unit ->
        if (!pressed) {
            pressed = true
            leave()
        }
    }
    val names = rememberNamed(shared.routine)
    // Null until the learner chooses: a saved routine can have steps that were still to be done again.
    var both by rememberSaveable { mutableStateOf(false) }
    var chosen by rememberSaveable { mutableStateOf<List<String>?>(null) }
    // A saved routine is shown on this page too, and isn't new.
    val own = settings?.let { s -> (s.savedRoutines + s.routinesInUse).any { it.samePlanAs(shared.routine) } }
    val heading = own?.let { stringResource(if (it) Res.string.routine_screen_title else Res.string.routine_new) }.orEmpty()
    PageScaffold(topBar = {
        LocalPageWindow.current?.let { window -> return@PageScaffold PageWindowBar(window, heading, onClose) }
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
        val named = (names ?: return@PageScaffold) + texts.mapValues { (_, it) -> Named(fr(it.title), it.level, it) }
        val day = today?.today ?: return@PageScaffold
        // A topic, lesson, or text this version doesn't have can't be a step here.
        val plan = shared.routine.copy(items = shared.routine.items.filter { !it.kind.needsOf || it.step in named }).sanitized()
        val leftOut = shared.unknown + shared.routine.items.size - plan.items.size - missing
        val coming = plan.items.count { it.step in texts }
        val mine = s.ownRoutine
        val used = s.routinesInUse.firstOrNull { it.samePlanAs(plan) }
        val new = plan.items.count { item -> mine.items.none { it.step == item.step } }
        val room = Routine.MAX_ITEMS - mine.items.size
        val same = s.routine.enabled && used != null
        val saved = s.savedRoutines.firstOrNull { it.samePlanAs(plan) }
        val left = saved ?: used
        // One sent again under the same name is a newer version, as the weeks of a routine are.
        val older = s.routinesInUse.indexOfFirst { it.course == null && it.items.isNotEmpty() && isSameName(it.name, plan.name) }
        val newer = sent && !same && saved == null && s.routine.enabled && older >= 0
        val replaces = newer && !both
        // The one from last week may wait in My routines, where a copy for each week would pile up.
        val stored = if (sent && !same && saved == null && !newer) s.savedRoutines.firstOrNull { it.course == null && isSameName(it.name, plan.name) } else null
        val replaced = stored.takeUnless { both }
        // A newer version leaves what was still to be done once more as it was.
        val before = left ?: if (replaces) s.routinesInUse[older] else replaced
        val again = chosen ?: before?.items.orEmpty().filter { old -> old.again && plan.items.any { it.step == old.step } }.map { it.step.key }
        val repeats = again.mapNotNullTo(HashSet()) { RoutineStep.ofKey(it) }
        val foot: (@Composable ColumnScope.() -> Unit)? = if (same || plan.items.isEmpty()) null else {
            {
                val adds = new > 0 && room > 0
                val saves = saved == null && (replaced != null || s.savedRoutines.size + s.besideRoutines.size < Routine.MAX_SAVED)
                UseButtons(
                    s, plan, courses.orEmpty(), finished, stringResource(Res.string.routine_kept).takeIf { !replaces }, replaces = replaces,
                    more = listOfNotNull<@Composable () -> Unit>(
                        if (!adds) null else {
                            {
                                PaleButton(stringResource(Res.string.routine_add_to_mine)) {
                                    once {
                                        vm.addAll(plan, repeats, notes, texts)
                                        onDone(mine.beside)
                                    }
                                }
                            }
                        },
                        if (!saves) null else {
                            {
                                PaleButton(stringResource(Res.string.routine_save_later)) {
                                    once {
                                        vm.save(plan, notes, texts, replaced)
                                        onSaved()
                                    }
                                }
                            }
                        },
                    ),
                ) { beside ->
                    once {
                        vm.use(plan, repeats, notes, texts, replaces, at = if (replaces) older else 0, beside = beside, older = replaced)
                        onDone(if (beside) s.freeNumber else if (replaces) s.routinesInUse[older].beside else null)
                    }
                }
                if (new > room) Quiet(if (room > 0) pluralStringResource(Res.plurals.routine_room, room, room) else stringResource(Res.string.routine_full, Routine.MAX_ITEMS))
            }
        }
        ScrollsOverFoot(Modifier.padding(padding).fillPage(), foot = foot) {
            Text(fr(plan.name ?: stringResource(Res.string.routine_share_unnamed)), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
            if (newer || stored != null) SameName(stringResource(Res.string.routine_have), both, Modifier.padding(top = Spacing.m)) { both = !both }
            Column(Modifier.bleed(PLACE_INSET).padding(top = Spacing.m)) {
                plan.items.forEachIndexed { i, item ->
                    if (i > 0) PlaceDivider()
                    val name = stepName(item.step, named.mapValues { it.value.title })
                    // As it is now, or will be once the routine is used: a day that has passed means at once.
                    val then = used?.items?.firstOrNull { same && it.step == item.step } ?: item.resumedOn(day, left?.items?.firstOrNull { it.step == item.step })
                    StepLine(
                        item.kind.stepIcon,
                        name.shown(),
                        stepDetail(item, named, mine = false, done = item.step in finished),
                        days = itemDays(then, plan.days, day),
                    ) {
                        if (item.step in texts) Tag(stringResource(Res.string.routine_included), MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
                    }
                    if (item.step in finished && !same) {
                        val on = item.step in repeats
                        val label = stringResource(if (item.kind == RoutineKind.NamedLesson) Res.string.routine_again_lesson else Res.string.routine_again_text)
                        ChoiceChip(
                            selected = on,
                            onClick = { chosen = if (on) again - item.step.key else again + item.step.key },
                            label = { Text(label) },
                            // Several can stand on the page, so a screen reader hears which one this is.
                            modifier = Modifier.padding(start = PLACE_INSET + 36.dp, bottom = Spacing.s).semantics { contentDescription = "$label, ${name.title}" },
                            tick = true,
                        )
                    }
                }
            }
            Column(Modifier.padding(top = Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
                if (coming > 0) Quiet(pluralStringResource(Res.plurals.routine_texts_come, coming, coming))
                if (missing > 0) Quiet(pluralStringResource(Res.plurals.routine_texts_missing, missing, missing))
                if (leftOut > 0) Quiet(pluralStringResource(Res.plurals.routine_left_out, leftOut, leftOut))
                if (same) {
                    Text(stringResource(Res.string.routine_same), style = MaterialTheme.typography.bodyLarge)
                } else {
                    if (!s.routine.enabled) Quiet(stringResource(Res.string.routine_get_off))
                    Panel(Modifier.fillMaxWidth()) { Text(stringResource(Res.string.routine_get_note), Modifier.padding(Spacing.l), style = MaterialTheme.typography.bodyMedium) }
                }
            }
            if (!same && !replaces && plan.items.isNotEmpty()) {
                if (s.goesBeside(plan)) ScrolledFullestDay(s, plan, finished) else ScrolledNote(stringResource(Res.string.routine_kept))
            }
        }
    }
}

/** That the learner already has a routine of this name, which the one that came replaces, and **Keep both**. */
@Composable
internal fun SameName(note: String, both: Boolean, modifier: Modifier = Modifier, onBoth: () -> Unit) {
    Panel(modifier.fillMaxWidth()) {
        Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            Text(note, style = MaterialTheme.typography.bodyMedium)
            ChoiceChip(selected = both, onClick = onBoth, label = { Text(stringResource(Res.string.own_keep_both)) }, tick = true)
        }
    }
}
