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

package app.ouilearn.ui.reading

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import androidx.lifecycle.viewModelScope
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.notes.noteFirstLine
import app.ouilearn.core.reading.OwnText
import app.ouilearn.core.reading.OwnTextForm
import app.ouilearn.core.reading.ReadingLibrary
import app.ouilearn.core.reading.ReadingText
import app.ouilearn.core.reading.SharedText
import app.ouilearn.core.routine.RoutineCode
import app.ouilearn.core.text.cut
import app.ouilearn.core.text.plainLine
import app.ouilearn.data.DataServices
import app.ouilearn.data.FormKind
import app.ouilearn.ui.DraftBar
import app.ouilearn.ui.FormKeeper
import app.ouilearn.ui.Written
import app.ouilearn.ui.components.BarTitle
import app.ouilearn.ui.components.ErrorButtons
import app.ouilearn.ui.components.LazyScrollCueBox
import app.ouilearn.ui.components.LevelChips
import app.ouilearn.ui.components.LocalPageWindow
import app.ouilearn.ui.components.LocalRegion
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.ui.components.MOST_FOOT
import app.ouilearn.ui.components.MessageHost
import app.ouilearn.ui.components.PageColumn
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.PageWindowBar
import app.ouilearn.ui.components.Panel
import app.ouilearn.ui.components.PanelButtons
import app.ouilearn.ui.components.PastedErrors
import app.ouilearn.ui.components.ReadableWidth
import app.ouilearn.ui.components.ScreenBar
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.StillReading
import app.ouilearn.ui.components.TWO_PANE_WIDTH
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.errorsAsText
import app.ouilearn.ui.components.fillPage
import app.ouilearn.ui.components.fillsPage
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.grouped
import app.ouilearn.ui.components.onOneLine
import app.ouilearn.ui.components.pageFoot
import app.ouilearn.ui.components.pageFootRoom
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.readingScale
import app.ouilearn.ui.components.rememberFoldColumns
import app.ouilearn.ui.components.rememberListFold
import app.ouilearn.ui.components.saidInFrench
import app.ouilearn.ui.components.tabLeavesField
import app.ouilearn.ui.notes.LocalOpenNotes
import app.ouilearn.ui.platform.BackHandler
import app.ouilearn.ui.platform.hasHardwareKeyboard
import app.ouilearn.ui.rememberKeeping
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_back
import app.ouilearn.ui.res.action_close
import app.ouilearn.ui.res.action_save
import app.ouilearn.ui.res.errors_copy_text
import app.ouilearn.ui.res.errors_count
import app.ouilearn.ui.res.errors_rest
import app.ouilearn.ui.res.own_add
import app.ouilearn.ui.res.own_add_button
import app.ouilearn.ui.res.own_change
import app.ouilearn.ui.res.own_field
import app.ouilearn.ui.res.own_field_english
import app.ouilearn.ui.res.own_field_help
import app.ouilearn.ui.res.own_from
import app.ouilearn.ui.res.own_keep_both
import app.ouilearn.ui.res.own_level
import app.ouilearn.ui.res.own_new
import app.ouilearn.ui.res.own_newer
import app.ouilearn.ui.res.own_open
import app.ouilearn.ui.res.own_paragraphs
import app.ouilearn.ui.res.own_preview
import app.ouilearn.ui.res.own_replace
import app.ouilearn.ui.res.own_replaced
import app.ouilearn.ui.res.own_same
import app.ouilearn.ui.res.own_same_title
import app.ouilearn.ui.res.own_show
import app.ouilearn.ui.res.own_stays
import app.ouilearn.ui.res.own_title
import app.ouilearn.ui.res.own_title_en
import app.ouilearn.ui.res.own_too_long
import app.ouilearn.ui.res.own_unchecked
import app.ouilearn.ui.res.routine_paste_show
import app.ouilearn.ui.routine.PaleButton
import app.ouilearn.ui.routine.Quiet
import app.ouilearn.ui.theme.LocalCardFont
import app.ouilearn.ui.theme.Spacing
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * What the page for a text of the learner's own holds: a new one, the text [id] to change, or a
 * [received] message or text. It outlives a window that is turned or resized, which a saved state as long as
 * a text can be wouldn't.
 */
class OwnTextViewModel(private val data: DataServices, private val id: String?, received: String?, draft: String? = null) : ViewModel() {
    val keeper = FormKeeper(data.forms, FormKind.Text, id, received, draft)
    var field by mutableStateOf(received.orEmpty())
        private set
    var title by mutableStateOf("")
    var titleEn by mutableStateOf("")
    var from by mutableStateOf("")
    var level by mutableStateOf<Level?>(null)

    /** Whether the message in the field is shown as what it says, on a page too narrow to have both. */
    var shown by mutableStateOf(received != null && OwnTextForm.isIn(received))

    /** Whether the lines that can't be used are to be left out. */
    var leftOut by mutableStateOf(false)

    /** The text as it was before it is changed, which is nothing for a new one. */
    var before by mutableStateOf<OwnText?>(null)
        private set
    var ready by mutableStateOf(id == null)
        private set
    private var read = id == null
    private var saving = false

    /** The message that the fields were filled from last. */
    private var filled: OwnText? = null

    /** The message in the field, when it is one. */
    val message: SharedText? by derivedStateOf { if (id == null && OwnTextForm.isIn(field)) OwnTextForm.read(field) else null }

    /** Whether the field has a message with a routine, which has a page of its own. */
    val isRoutine: Boolean by derivedStateOf { id == null && RoutineCode.isIn(field) }

    /** The text as the page has it, or null while there is none that can be saved. */
    val text: OwnText? by derivedStateOf {
        val sent = message
        when {
            sent is SharedText.Read -> sent.text?.let { it.copy(title = plainLine(title).ifEmpty { it.title }, level = level) }
            sent != null -> null
            else -> written.takeIf { it.isNotEmpty() }?.let { paragraphs ->
                OwnText(
                    plainLine(title).ifEmpty { titleFound }, paragraphs,
                    plainLine(titleEn).ifEmpty { heading?.en }, level, plainLine(from).ifEmpty { null }, before?.later.orEmpty(),
                )
            }
        }
    }

    /** The heading of what was pasted, which is the title while the learner gives none, and then isn't in the text too. */
    private val heading by derivedStateOf { if (id == null && plainLine(title).isEmpty()) OwnTextForm.headingOf(field) else null }

    private val written by derivedStateOf { OwnTextForm.ofField(field, joined = id == null).let { if (heading != null) it.drop(1) else it } }

    /** What it would take to save the text, when that is more than a text can have. */
    val tooLong: Int? by derivedStateOf { if (message != null) null else text?.let { OwnTextForm.saved(it).length }?.takeIf { it > OwnText.LENGTH } }

    /** The title used when the learner gives none. */
    val titleFound: String by derivedStateOf { if (message == null) heading?.fr ?: OwnText.titleOf(written) else "" }

    val changed: Boolean by derivedStateOf { if (id == null) field.isNotBlank() || title.isNotBlank() else ready && text != before }

    /** What is written, for a draft; null while there is nothing to lose. */
    val unsaved: Written? get() = if (!changed) null else Written(plainLine(title).ifEmpty { titleFound }.ifEmpty { noteFirstLine(this.field) }, fields(), base)

    /** The fields of the text as it was before. A long one isn't written out again for each letter. */
    private val base by derivedStateOf { before?.let(::fieldsOf) }

    private fun fields() = mapOf(FIELD to field, TITLE to title, TITLE_ENGLISH to titleEn, FROM to from, LEVEL to level?.name.orEmpty())

    private fun fieldsOf(text: OwnText) = mapOf(
        FIELD to OwnTextForm.toField(text), TITLE to text.title, TITLE_ENGLISH to text.titleEn.orEmpty(), FROM to text.from.orEmpty(), LEVEL to text.level?.name.orEmpty(),
    )

    /** Puts the fields of a draft on the page. */
    fun fillIn(fields: Map<String, String>) {
        field = fields[FIELD].orEmpty()
        title = fields[TITLE].orEmpty()
        titleEn = fields[TITLE_ENGLISH].orEmpty()
        from = fields[FROM].orEmpty()
        level = Level.entries.firstOrNull { it.name == fields[LEVEL] }
        shown = false
        leftOut = false
        filled = (message as? SharedText.Read)?.text
    }

    /** The page without its draft: empty, or with the text as it is saved. */
    fun reset() = fillIn(before?.let(::fieldsOf).orEmpty())

    init {
        fill()
        if (id == null) keeper.begin()?.let(::fillIn)
    }

    /** Reads the text that is changed, once. */
    suspend fun open() {
        if (id == null || read) return
        val old = data.texts.get(id)?.own
        if (old != null && !ready) fillIn(fieldsOf(old))
        before = old
        // A page the system closed may have its fields back already, from less than the draft holds.
        keeper.begin(old?.let(::fieldsOf))?.let(::fillIn)
        ready = true
        read = true
    }

    fun write(text: String) {
        field = text.cut(LONGEST)
        leftOut = false
        fill()
    }

    /** The title and level of a message go to their fields, where they can be changed. A change there stays until the message has others. */
    private fun fill() {
        val sent = (message as? SharedText.Read)?.text ?: return if (message == null) unfill() else Unit
        if (sent.title != filled?.title) title = sent.title
        if (filled == null || sent.level != filled?.level) level = sent.level
        filled = sent
    }

    /** What the last message put in the other fields goes along with it, as the next text isn't called that. */
    private fun unfill() {
        val sent = filled ?: return
        if (title == sent.title) title = ""
        if (level == sent.level) level = null
        filled = null
    }

    /** Back to an empty page, to paste a message again. */
    fun again() {
        shown = false
        field = ""
        title = ""
        level = null
        leftOut = false
        filled = null
    }

    /** The learner's own text that has the title of [text], the same one if there is one. */
    suspend fun like(text: OwnText): ReadingText? {
        val name = ReadingLibrary.normalise(text.title)
        val named = data.texts.all().filter { ReadingLibrary.normalise(it.title) == name }
        return named.firstOrNull { it.own?.isSameAs(text) == true } ?: named.firstOrNull()
    }

    /** Saves [text], in place of [old] if there is one and it is still [was], and calls [then] with its ID. A second press does nothing. */
    fun save(text: OwnText, old: String? = id, was: OwnText? = before, then: (String) -> Unit) {
        if (saving) return
        saving = true
        viewModelScope.launch {
            try {
                // It is saved whole also when the page closes meanwhile.
                then(keeper.saving { if (old == null) data.texts.add(text) else data.texts.change(old, text, was) })
            } catch (e: Throwable) {
                saving = false
                throw e
            }
        }
    }

    /** What the system may close the app with. Android refuses to keep more than this for a page. */
    internal fun kept(): List<String> = if (field.length > SAVED) emptyList() else listOf(field, title, titleEn, from, level?.name.orEmpty(), shown.toString(), leftOut.toString())

    internal fun restore(kept: List<String>) {
        if (kept.size < 7) return
        // The draft has what was written, and not which of the two pages showed.
        if (keeper.again) {
            shown = kept[5].toBoolean()
            leftOut = kept[6].toBoolean()
        }
        // The window was only turned, and all of it is still here.
        if (field.isNotEmpty()) return
        field = kept[0]
        title = kept[1]
        titleEn = kept[2]
        from = kept[3]
        level = Level.entries.firstOrNull { it.name == kept[4] }
        shown = kept[5].toBoolean()
        leftOut = kept[6].toBoolean()
        filled = (message as? SharedText.Read)?.text
        ready = true
    }

    override fun onCleared() = keeper.close()

    private companion object {
        // The names of the fields in a draft. They are stored.
        const val FIELD = "text"
        const val TITLE = "title"
        const val TITLE_ENGLISH = "titleEnglish"
        const val FROM = "from"
        const val LEVEL = "level"
        const val SAVED = 20_000

        /** More than any message with one text has. Longer ones would only be slow to say so. */
        const val LONGEST = 300_000
    }
}

/**
 * The page to add a text to Reading, or to change the text [id]. With [received] it opens with a text
 * that came as a message from another app. On a wide page what is written stands beside how it will look.
 * [onDone] has the ID of the text that was saved, and [onRoutine] opens a message that is a routine.
 */
@Composable
fun OwnTextScreen(id: String?, received: Boolean, onClose: () -> Unit, onDone: (String) -> Unit, onRoutine: (String) -> Unit) {
    val open = LocalOpenNotes.current
    var draft by rememberSaveable { mutableStateOf<String?>(null) }
    val vm = appViewModel(key = "own-text-$id") { OwnTextViewModel(it, id, if (received) open?.takeReceived() else null, draft) }
    // Read here, since another draft can take the place of this one while the page is open.
    val draftNow = vm.keeper.id
    SideEffect { draft = draftNow }
    rememberSaveable(saver = Saver<Unit, List<String>>(save = { vm.kept() }, restore = { vm.restore(it) })) { }
    val resumed = LocalLifecycleOwner.current.lifecycle.currentStateAsState().value.isAtLeast(Lifecycle.State.RESUMED)
    LaunchedEffect(vm) { vm.open() }
    val result = vm.shown && vm.message != null
    // A message opened from another app can be opened from there again.
    val keeps = vm.changed && !(received && result)
    val leave = rememberKeeping(vm.keeper, vm::fillIn, vm.ready) { vm.unsaved?.takeUnless { received && vm.shown && vm.message != null } }
    val close = {
        if (result && !received) {
            vm.shown = false
        } else {
            leave()
            onClose()
        }
    }
    BackHandler(enabled = resumed && (keeps || (result && !received)), onBack = close)
    val toRoutine = { message: String ->
        vm.keeper.done()
        onRoutine(message)
    }
    if (result) PageColumn(ReadableWidth) { ReceivedPage(vm, close, onDone) } else FormPage(vm, id, close, onDone, toRoutine)
}

/** The bar of a page that is closed rather than left. On its second step, [back] goes to the first. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CloseBar(title: String, onClose: () -> Unit, back: Boolean = false) {
    LocalPageWindow.current?.let { window -> return PageWindowBar(window, title, onClose) }
    ScreenBar(title, {}, onClose) { actions ->
        TopAppBar(
            title = { BarTitle(title) },
            actions = actions,
            navigationIcon = {
                val close = stringResource(if (back) Res.string.action_back else Res.string.action_close)
                Tip(close) { IconButton(onClick = onClose) { Icon(if (back) Icons.AutoMirrored.Outlined.ArrowBack else Icons.Outlined.Close, contentDescription = close) } }
            },
        )
    }
}

@Composable
private fun FormPage(vm: OwnTextViewModel, id: String?, onClose: () -> Unit, onDone: (String) -> Unit, onRoutine: (String) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val columns = LocalWideLayout.current && maxWidth >= TWO_PANE_WIDTH * readingScale()
        PageColumn(if (columns) WIDEST else ReadableWidth) {
            PageScaffold(topBar = { CloseBar(stringResource(if (id == null) Res.string.own_add else Res.string.own_change), onClose) }) { padding ->
                if (!vm.ready) return@PageScaffold StillReading(padding)
                val modifier = Modifier.padding(padding).consumeWindowInsets(padding).fillMaxSize().imePadding()
                FormPageLayout(
                    modifier,
                    columns,
                    foot = {
                        FormButton(vm, id, Modifier.fillMaxWidth(), onDone, onRoutine)
                        if (id == null) Quiet(stringResource(Res.string.own_stays), align = TextAlign.Center)
                    },
                    beside = { Beside(vm, id, onDone, onRoutine, Modifier.padding(bottom = Spacing.l).fillMaxSize()) },
                ) {
                    DraftBar(vm.keeper, reset = vm::reset)
                    Fields(vm, lines = if (columns) WIDE_LINES else NARROW_LINES)
                }
            }
        }
    }
}

/**
 * The [fields] of a form. In two [columns] they scroll [beside] the other one, and have [share] of its
 * width. A narrow page has a [foot] under them, which comes after them in what scrolls where it would
 * leave them no room. The fields keep their place in the composition through all of it: a device turned
 * or folded, or a keyboard that makes the page low, takes neither the cursor nor the keyboard away.
 */
@Composable
internal fun FormPageLayout(
    modifier: Modifier,
    columns: Boolean,
    foot: @Composable ColumnScope.() -> Unit,
    beside: @Composable () -> Unit,
    share: Float = 1f,
    fields: @Composable ColumnScope.() -> Unit,
) {
    val scroll = rememberScrollState()
    val sides = rememberFoldColumns(Spacing.xl)
    BoxWithConstraints(modifier.then(sides.modifier)) {
        val stays = !columns && footStays()
        Layout(
            content = {
                // A screen reader reads one column to its end before the other.
                Box(Modifier.semantics { isTraversalGroup = columns }) {
                    ScrollCueBox(scroll, MaterialTheme.colorScheme.background, Modifier.fillMaxSize()) {
                        Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
                            Column(
                                // Beside the other column the scrollbar stands in the room between the two.
                                Modifier.fillMaxWidth().padding(
                                    start = Spacing.l,
                                    end = if (columns) Spacing.xl - Spacing.s else Spacing.l,
                                    top = Spacing.s,
                                    bottom = if (columns) Spacing.l else if (stays) Spacing.xl else Spacing.s,
                                ),
                                verticalArrangement = Arrangement.spacedBy(Spacing.l),
                                content = fields,
                            )
                            if (!columns && !stays) Foot(stays = false, content = foot)
                        }
                    }
                }
                Box(Modifier.semantics { isTraversalGroup = columns }) {
                    if (columns) Box(Modifier.padding(end = Spacing.l)) { beside() } else if (stays) Foot(content = foot)
                }
            },
        ) { (form, other), constraints ->
            val width = constraints.maxWidth
            val height = constraints.maxHeight
            if (columns) {
                val edge = Spacing.l.roundToPx()
                val between = sides.gap.roundToPx()
                val left = if (sides.meetAtFold) sides.first.roundToInt() + between else edge + between + ((width - edge * 2 - between) * share / (share + 1)).roundToInt()
                // The form ends in the scrollbar, which takes the last of the gap but for a little.
                val first = form.measure(Constraints.fixed(left - between + (Spacing.xl - Spacing.s).roundToPx(), height))
                val second = other.measure(Constraints.fixed(width - left, height))
                layout(width, height) {
                    first.placeRelative(0, 0)
                    second.placeRelative(left, 0)
                }
            } else {
                val under = other.measure(Constraints(minWidth = width, maxWidth = width, maxHeight = height))
                val first = form.measure(Constraints.fixed(width, height - under.height))
                layout(width, height) {
                    first.placeRelative(0, 0)
                    under.placeRelative(0, first.height)
                }
            }
        }
    }
}

/** Whether the page is tall enough for its foot to stay in view, which it isn't with the keyboard up at a large text size. */
@Composable
internal fun BoxWithConstraintsScope.footStays(): Boolean = maxHeight / LocalDensity.current.fontScale >= LOW_PAGE

/** What stands at the foot of the page, under what scrolls, or as the end of that where it doesn't [stay][stays]. */
@Composable
internal fun Foot(side: Dp = Spacing.l, stays: Boolean = true, content: @Composable ColumnScope.() -> Unit) = Column(
    (if (stays) Modifier.pageFoot() else Modifier).fillMaxWidth().padding(start = side, end = side, top = Spacing.m, bottom = pageFootRoom),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(Spacing.s),
    content = content,
)

/**
 * A page with [content] that scrolls over its [foot]. Where the foot would take half of the page or more, as
 * at a large text size on a small phone, it scrolls along as the end of [content].
 */
@Composable
internal fun ScrollsOverFoot(modifier: Modifier, scroll: ScrollState = rememberScrollState(), foot: (@Composable ColumnScope.() -> Unit)?, content: @Composable ColumnScope.() -> Unit) {
    var page by remember { mutableIntStateOf(0) }
    var footHeight by remember { mutableIntStateOf(0) }
    val along = footHeight > page * MOST_FOOT
    val end = @Composable { stays: Boolean -> if (foot != null) Box(Modifier.onSizeChanged { footHeight = it.height }) { Foot(stays = stays, content = foot) } }
    Column(modifier.onSizeChanged { page = it.height }) {
        ScrollCueBox(state = scroll, fadeColor = MaterialTheme.colorScheme.background, modifier = Modifier.weight(1f, fill = fillsPage).fillMaxWidth()) {
            Column(Modifier.fillPage().verticalScroll(scroll)) {
                Column(Modifier.fillMaxWidth().padding(start = Spacing.l, end = Spacing.l, top = Spacing.s, bottom = if (along && foot != null) Spacing.s else Spacing.xl), content = content)
                if (along) end(false)
            }
        }
        if (!along) end(true)
    }
}

/** Saves the text, or on a narrow page shows what the message in the field says first. */
@Composable
private fun FormButton(vm: OwnTextViewModel, id: String?, modifier: Modifier, onDone: (String) -> Unit, onRoutine: (String) -> Unit) {
    val routine = vm.isRoutine
    val message = vm.message != null
    val text = vm.text
    Button(
        onClick = {
            when {
                routine -> onRoutine(vm.field)
                message -> vm.shown = true
                text != null -> vm.save(text, then = onDone)
            }
        },
        enabled = routine || message || (text != null && vm.tooLong == null && (id == null || vm.changed)),
        shapes = pressShapes(),
        modifier = modifier.heightIn(min = 48.dp),
    ) {
        Text(
            stringResource(
                when {
                    routine -> Res.string.routine_paste_show
                    message -> Res.string.own_show
                    id != null -> Res.string.action_save
                    else -> Res.string.own_add_button
                },
            ),
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun Fields(vm: OwnTextViewModel, lines: Int) {
    val french = KeyboardOptions(autoCorrectEnabled = false, hintLocales = LocaleList(if (LocalRegion.current == Region.Quebec) "fr-CA" else "fr-FR"))
    val long = vm.tooLong
    // With a keyboard, an empty field is there to be written or pasted into straight away.
    val field = remember { FocusRequester() }
    val keyboard = hasHardwareKeyboard()
    LaunchedEffect(Unit) {
        if (!keyboard || vm.field.isNotEmpty()) return@LaunchedEffect
        withFrameNanos {}
        val _ = runCatching { field.requestFocus() }
    }
    OutlinedTextField(
        value = vm.field,
        onValueChange = vm::write,
        label = { Text(stringResource(Res.string.own_field)) },
        textStyle = if (vm.message == null) MaterialTheme.typography.bodyLarge.copy(fontFamily = LocalCardFont.current) else MaterialTheme.typography.bodyLarge,
        isError = long != null,
        supportingText = {
            Text(
                when {
                    long != null -> stringResource(Res.string.own_too_long, grouped(long), grouped(OwnText.LENGTH))
                    vm.message == null && vm.text != null && !vm.isRoutine -> stringResource(Res.string.own_field_english)
                    else -> stringResource(Res.string.own_field_help)
                },
            )
        },
        keyboardOptions = french,
        minLines = lines,
        maxLines = lines + 2,
        modifier = Modifier.focusRequester(field).fillMaxWidth().tabLeavesField(),
    )
    val found = vm.titleFound
    OutlinedTextField(
        value = vm.title,
        onValueChange = { vm.title = it.onOneLine().cut(OwnText.TITLE) },
        label = { Text(stringResource(Res.string.own_title)) },
        // The title it gets if the learner writes none.
        placeholder = if (found.isEmpty()) null else ({ Text(fr(found), maxLines = 1) }),
        keyboardOptions = french,
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    // A new text stays short to fill in. These can be added to it later.
    if (vm.before != null) {
        OutlinedTextField(vm.titleEn, { vm.titleEn = it.onOneLine().cut(OwnText.TITLE) }, Modifier.fillMaxWidth(), label = { Text(stringResource(Res.string.own_title_en)) }, singleLine = true)
        OutlinedTextField(vm.from, { vm.from = it.onOneLine().cut(OwnText.FROM) }, Modifier.fillMaxWidth(), label = { Text(stringResource(Res.string.own_from)) }, singleLine = true)
    }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(stringResource(Res.string.own_level), Modifier.semantics { heading() }, style = MaterialTheme.typography.labelLarge)
        // A second press takes the level back.
        LevelChips(vm.level, onPick = { vm.level = it.takeIf { vm.level != it } }, maxWidth = ReadableWidth, tick = false)
    }
}

/** How the text will look, or what is wrong with the message, beside the form. */
@Composable
private fun Beside(vm: OwnTextViewModel, id: String?, onDone: (String) -> Unit, onRoutine: (String) -> Unit, modifier: Modifier) {
    val message = vm.message
    Column(modifier) {
        when {
            message is SharedText.Read -> Result(vm, message, panel = true, onDone = onDone, onAgain = null)
            message == SharedText.Newer -> Quiet(stringResource(Res.string.own_newer), Modifier.padding(Spacing.l))
            else -> {
                val text = vm.text
                val list = rememberLazyListState()
                Panel(Modifier.fillMaxWidth().weight(1f, fill = false)) {
                    if (text != null && !vm.isRoutine) {
                        LazyScrollCueBox(list, MaterialTheme.colorScheme.surfaceContainerLow, Modifier.weight(1f, fill = false)) {
                            LazyColumn(state = list, contentPadding = PaddingValues(Spacing.xl), verticalArrangement = Arrangement.spacedBy(Spacing.m)) { ownTextPreview(text) }
                        }
                    }
                    if (text == null) Quiet(stringResource(Res.string.own_preview), Modifier.padding(start = Spacing.xl, end = Spacing.xl, top = Spacing.xl))
                    PanelFoot(if (id != null) null else stringResource(if (vm.field.isBlank()) Res.string.own_stays else Res.string.own_unchecked)) { FormButton(vm, id, Modifier, onDone, onRoutine) }
                }
            }
        }
    }
}

/** The button of a panel with what is said beside it, or under it on half of a page, where there is no room. */
@Composable
private fun PanelFoot(said: String?, button: @Composable () -> Unit) {
    val around = Modifier.padding(start = Spacing.xl, end = Spacing.xl, top = Spacing.m, bottom = Spacing.xl)
    if (rememberListFold() != null) {
        Column(around, verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            button()
            if (said != null) Quiet(said)
        }
        return
    }
    Row(around, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.l)) {
        button()
        if (said != null) Quiet(said, Modifier.weight(1f))
    }
}

/** The page of a text that came as a message. */
@Composable
private fun ReceivedPage(vm: OwnTextViewModel, onClose: () -> Unit, onDone: (String) -> Unit) {
    val snackbar = remember { SnackbarHostState() }
    PageScaffold(topBar = { CloseBar(stringResource(Res.string.own_new), onClose) }, snackbarHost = { MessageHost(snackbar) }) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            when (val message = vm.message) {
                is SharedText.Read -> Result(vm, message, panel = false, onDone = onDone, onAgain = vm::again, onClose = onClose, snackbar = snackbar)
                else -> Text(stringResource(Res.string.own_newer), Modifier.padding(Spacing.l), style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

/**
 * What [message] says, with the buttons to add it, or what is wrong with it. It fills the page, or
 * with [panel] stands beside the form, where the message can be corrected.
 */
@Composable
private fun ColumnScope.Result(
    vm: OwnTextViewModel,
    message: SharedText.Read,
    panel: Boolean,
    onDone: (String) -> Unit,
    onAgain: (() -> Unit)?,
    onClose: (() -> Unit)? = null,
    snackbar: SnackbarHostState? = null,
) {
    val text = vm.text
    val wrong = message.errors.isNotEmpty() && !vm.leftOut
    val list = rememberLazyListState()
    LaunchedEffect(wrong) { list.scrollToItem(0) }
    val inside = PaddingValues(start = Spacing.l, end = Spacing.l, top = Spacing.s, bottom = Spacing.xl)
    val errors = shownErrors(message.errors)
    val fade = if (panel && !wrong) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.background
    val content: LazyListScope.() -> Unit = {
        if (wrong) {
            item(key = "errors") {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
                    if (text != null && !panel) {
                        Column {
                            Text(saidInFrench(fr(text.title)), style = MaterialTheme.typography.headlineSmall.copy(fontFamily = LocalCardFont.current), modifier = Modifier.semantics { heading() })
                            Quiet(pluralStringResource(Res.plurals.own_paragraphs, text.paragraphs.size, text.paragraphs.size))
                        }
                    }
                    Text(pluralStringResource(Res.plurals.errors_count, message.wrong, message.wrong), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = if (text != null && !panel) Spacing.s else 0.dp).semantics { heading() })
                    PastedErrors(errors)
                    if (text != null) Text(stringResource(Res.string.errors_rest), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = Spacing.m).semantics { heading() })
                }
            }
        }
        if (text != null) ownTextPreview(text)
    }
    val buttons: @Composable () -> Unit = {
        if (wrong) ErrorButtons(errorsAsText(pluralStringResource(Res.plurals.errors_copy_text, message.wrong, message.wrong), errors), snackbar, onLeaveOut = if (text == null) null else ({ vm.leftOut = true }), onAgain = onAgain)
        else if (text != null) AddButtons(vm, text, panel, onDone, onClose)
    }
    if (panel && !wrong) {
        Panel(Modifier.fillMaxWidth().weight(1f, fill = false)) {
            LazyScrollCueBox(list, fade, Modifier.weight(1f, fill = false)) {
                LazyColumn(state = list, contentPadding = PaddingValues(Spacing.xl), verticalArrangement = Arrangement.spacedBy(Spacing.m), content = content)
            }
            buttons()
        }
    } else {
        LazyScrollCueBox(list, fade, Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = inside, verticalArrangement = Arrangement.spacedBy(Spacing.m), content = content)
        }
        Foot { buttons() }
    }
}

/** Adds [text], or asks what to do when the learner has one with its title already. */
@Composable
private fun AddButtons(vm: OwnTextViewModel, text: OwnText, panel: Boolean, onDone: (String) -> Unit, onClose: (() -> Unit)?) {
    // Null until it is known, so that no text is added twice by a quick press.
    val like by produceState<List<ReadingText>?>(null, text) { value = listOfNotNull(vm.like(text)) }
    val old = (like ?: return).firstOrNull()
    val same = old?.own?.isSameAs(text) == true
    val open = LocalOpenNotes.current
    val texts = appContainer().texts
    val said = stringResource(
        when {
            old == null -> Res.string.own_unchecked
            same -> Res.string.own_same
            else -> Res.string.own_same_title
        },
    )
    val main: @Composable (Modifier) -> Unit = { modifier ->
        Button(
            onClick = {
                when {
                    old == null -> vm.save(text, then = onDone)
                    same -> {
                        vm.keeper.done()
                        onDone(old.id)
                    }
                    else -> vm.save(text, old.id, old.own) { id ->
                        // One that was changed meanwhile is still there, beside this one.
                        if (id == old.id) open?.say(Res.string.own_replaced) { old.own?.let { texts.change(id, it, text) } }
                        onDone(id)
                    }
                }
            },
            shapes = pressShapes(),
            modifier = modifier.heightIn(min = 48.dp),
        ) {
            Text(stringResource(if (old == null) Res.string.own_add_button else if (same) Res.string.own_open else Res.string.own_replace), textAlign = TextAlign.Center)
        }
    }
    val second: @Composable () -> Unit = {
        if (old != null && !same) PaleButton(stringResource(Res.string.own_keep_both), Modifier.then(if (panel) Modifier else Modifier.fillMaxWidth())) { vm.save(text, null, then = onDone) }
        else if (onClose != null) PaleButton(stringResource(Res.string.action_close), Modifier.fillMaxWidth(), onClick = onClose)
    }
    if (panel) {
        Column(Modifier.padding(start = Spacing.xl, end = Spacing.xl, top = Spacing.m, bottom = Spacing.xl), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
            Quiet(said)
            PanelButtons {
                main(Modifier)
                second()
            }
        }
    } else {
        Quiet(said, Modifier.fillMaxWidth().padding(bottom = Spacing.s))
        main(Modifier.fillMaxWidth())
        second()
    }
}

private val WIDEST = 1_200.dp
private const val NARROW_LINES = 10

/** A page lower than this, at the usual text size, keeps nothing at its foot: the keyboard leaves about 300 dp of a phone. */
private val LOW_PAGE = 260.dp
private const val WIDE_LINES = 16
