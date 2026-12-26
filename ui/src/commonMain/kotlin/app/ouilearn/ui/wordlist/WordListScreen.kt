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

package app.ouilearn.ui.wordlist

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import app.ouilearn.core.deck.Articles
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.Gender
import app.ouilearn.core.deck.Region
import app.ouilearn.core.notes.NoteLimits
import app.ouilearn.core.wordlist.ListItem
import app.ouilearn.core.wordlist.ListMatch
import app.ouilearn.core.wordlist.ListProblem
import app.ouilearn.core.wordlist.WordList
import app.ouilearn.data.WordPlace
import app.ouilearn.ui.AskBeforeLeaving
import app.ouilearn.ui.components.ChoiceChip
import app.ouilearn.ui.components.ConfirmDialog
import app.ouilearn.ui.components.GroupHeading
import app.ouilearn.ui.components.LazyScrollCueBox
import app.ouilearn.ui.components.LocalRegion
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.ui.components.PageColumn
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.Panel
import app.ouilearn.ui.components.PastedErrors
import app.ouilearn.ui.components.ReadableWidth
import app.ouilearn.ui.components.RegionTag
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.ShownError
import app.ouilearn.ui.components.TWO_PANE_WIDTH
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.grouped
import app.ouilearn.ui.components.largeText
import app.ouilearn.ui.components.panelOutline
import app.ouilearn.ui.components.posLabel
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.readingScale
import app.ouilearn.ui.components.saidInFrench
import app.ouilearn.ui.components.tabLeavesField
import app.ouilearn.ui.notes.LocalOpenNotes
import app.ouilearn.ui.platform.BackHandler
import app.ouilearn.ui.platform.hasHardwareKeyboard
import app.ouilearn.ui.platform.rememberOpenDocument
import app.ouilearn.ui.reading.CloseBar
import app.ouilearn.ui.reading.FieldsOverFoot
import app.ouilearn.ui.reading.Foot
import app.ouilearn.ui.reading.footStays
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_cancel
import app.ouilearn.ui.res.action_discard
import app.ouilearn.ui.res.edit_discard_title
import app.ouilearn.ui.res.edit_english
import app.ouilearn.ui.res.edit_gender_ask
import app.ouilearn.ui.res.gender_feminine
import app.ouilearn.ui.res.gender_masculine
import app.ouilearn.ui.res.list_add
import app.ouilearn.ui.res.list_added
import app.ouilearn.ui.res.list_all_among
import app.ouilearn.ui.res.list_among
import app.ouilearn.ui.res.list_among_line
import app.ouilearn.ui.res.list_back
import app.ouilearn.ui.res.list_check
import app.ouilearn.ui.res.list_checking
import app.ouilearn.ui.res.list_comes
import app.ouilearn.ui.res.list_comes_days
import app.ouilearn.ui.res.list_differs
import app.ouilearn.ui.res.list_error_french
import app.ouilearn.ui.res.list_error_long
import app.ouilearn.ui.res.list_field
import app.ouilearn.ui.res.list_field_help
import app.ouilearn.ui.res.list_has
import app.ouilearn.ui.res.list_ignored
import app.ouilearn.ui.res.list_left_out
import app.ouilearn.ui.res.list_look
import app.ouilearn.ui.res.list_mine
import app.ouilearn.ui.res.list_name
import app.ouilearn.ui.res.list_near
import app.ouilearn.ui.res.list_new
import app.ouilearn.ui.res.list_new_unchecked
import app.ouilearn.ui.res.list_none
import app.ouilearn.ui.res.list_note
import app.ouilearn.ui.res.list_nothing_yet
import app.ouilearn.ui.res.list_open
import app.ouilearn.ui.res.list_out
import app.ouilearn.ui.res.list_preview
import app.ouilearn.ui.res.list_replaced
import app.ouilearn.ui.res.list_several
import app.ouilearn.ui.res.list_swap
import app.ouilearn.ui.res.list_theirs
import app.ouilearn.ui.res.list_title
import app.ouilearn.ui.res.list_too_long
import app.ouilearn.ui.res.list_too_many
import app.ouilearn.ui.res.list_unused
import app.ouilearn.ui.res.list_waiting
import app.ouilearn.ui.res.list_yours
import app.ouilearn.ui.res.own_discard
import app.ouilearn.ui.routine.Quiet
import app.ouilearn.ui.theme.LocalCardFont
import app.ouilearn.ui.theme.Spacing
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The page that makes cards from a list of words, pasted or read from a file. Each line shows the card
 * it gives before any is added. On a wide page the list stands beside them, and on a narrow one they
 * come after it. With [received] it opens on a list shared from another app. [onDone] has the ID of the
 * note that keeps the list.
 */
@Composable
fun WordListScreen(received: Boolean, onClose: () -> Unit, onDone: (String) -> Unit) {
    val open = LocalOpenNotes.current
    val data = appContainer()
    val vm = appViewModel(key = "word-list") { WordListViewModel(it, if (received) open?.takeReceived() else null) }
    rememberSaveable(saver = Saver<Unit, List<String>>(save = { vm.kept() }, restore = { vm.restore(it) })) { }
    var discard by rememberSaveable { mutableStateOf(false) }
    val resumed = LocalLifecycleOwner.current.lifecycle.currentStateAsState().value.isAtLeast(Lifecycle.State.RESUMED)
    val note = stringResource(Res.string.list_note)
    val add = { check: ListCheck ->
        vm.add(check, note) { added ->
            open?.say(Res.string.list_added) { data.lookUps.removeCards(data.deck.lists.undo(added)) }
            onDone(added.noteId)
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val columns = LocalWideLayout.current && maxWidth >= TWO_PANE_WIDTH * readingScale()
        val second = vm.shown && !columns
        val close = { if (second) vm.shown = false else if (vm.changed) discard = true else onClose() }
        BackHandler(enabled = resumed && (second || vm.changed), onBack = close)
        AskBeforeLeaving(vm.changed, inFront = resumed) { discard = true }
        PageColumn(if (columns) WIDEST else ReadableWidth) {
            PageScaffold(topBar = { CloseBar(stringResource(if (second) Res.string.list_check else Res.string.list_title), close, back = second) }) { padding ->
                val modifier = Modifier.padding(padding).consumeWindowInsets(padding).fillMaxSize().imePadding()
                when {
                    columns -> Row(modifier.padding(start = Spacing.l, end = Spacing.l), horizontalArrangement = Arrangement.spacedBy(Spacing.xl)) {
                        // A screen reader reads one column to its end before the other.
                        val scroll = rememberScrollState()
                        ScrollCueBox(scroll, MaterialTheme.colorScheme.background, Modifier.weight(LIST_SHARE).fillMaxHeight().semantics { isTraversalGroup = true }) {
                            Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(top = Spacing.s, bottom = Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.l)) {
                                Fields(vm, WIDE_LINES)
                            }
                        }
                        Checked(vm, onBack = null, add, Modifier.weight(1f).fillMaxHeight().semantics { isTraversalGroup = true })
                    }
                    second -> Checked(vm, onBack = close, add, modifier)
                    else -> FieldsOverFoot(
                        modifier,
                        foot = {
                            Button({ vm.shown = true }, enabled = vm.canCheck, shapes = pressShapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                                Text(stringResource(Res.string.list_check), textAlign = TextAlign.Center)
                            }
                            Quiet(stringResource(Res.string.list_nothing_yet), align = TextAlign.Center)
                        },
                    ) { Fields(vm, NARROW_LINES) }
                }
            }
        }
    }
    if (discard) {
        ConfirmDialog(
            title = stringResource(Res.string.edit_discard_title),
            text = stringResource(Res.string.own_discard),
            confirm = stringResource(Res.string.action_discard),
            cancel = stringResource(Res.string.action_cancel),
            onConfirm = {
                discard = false
                onClose()
            },
            onCancel = { discard = false },
            destructive = true,
        )
    }
}

@Composable
private fun Fields(vm: WordListViewModel, lines: Int) {
    // With a keyboard, an empty list is there to be written or pasted straight away.
    val field = remember { FocusRequester() }
    val keyboard = hasHardwareKeyboard()
    LaunchedEffect(Unit) {
        if (!keyboard || vm.changed) return@LaunchedEffect
        withFrameNanos {}
        val _ = runCatching { field.requestFocus() }
    }
    OutlinedTextField(
        value = vm.typed,
        onValueChange = vm::write,
        label = { Text(stringResource(Res.string.list_field)) },
        textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = LocalCardFont.current),
        isError = vm.tooManyLines || vm.tooLong,
        supportingText = {
            Text(
                when {
                    vm.tooManyLines -> stringResource(Res.string.list_too_many, grouped(vm.list.size), grouped(WordList.LINES))
                    vm.tooLong -> stringResource(Res.string.list_too_long, grouped(vm.typed.length), grouped(WordList.LENGTH))
                    else -> stringResource(Res.string.list_field_help)
                },
            )
        },
        keyboardOptions = KeyboardOptions(hintLocales = LocaleList(if (LocalRegion.current == Region.Quebec) "fr-CA" else "fr-FR")),
        minLines = lines,
        maxLines = lines + 4,
        modifier = Modifier.fillMaxWidth().focusRequester(field).tabLeavesField(),
    )
    OutlinedTextField(vm.name, { vm.name = it.take(NoteLimits.TITLE) }, Modifier.fillMaxWidth(), label = { Text(stringResource(Res.string.list_name)) }, singleLine = true)
    val open = LocalOpenNotes.current
    val files = rememberOpenDocument { file -> file?.let { vm.open(it) { undo -> open?.say(Res.string.list_replaced) { undo() } } } }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        // Any kind: a list exported by another program can have any type, and what can't be read is said.
        IconButtonWithText(Icons.Outlined.FolderOpen, stringResource(Res.string.list_open)) { files.launch(listOf("*/*")) }
        vm.fileProblem?.let { Text(stringResource(it), Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error) }
        if (vm.leftOut > 0) Quiet(pluralStringResource(Res.plurals.list_left_out, vm.leftOut, vm.leftOut))
    }
}

@Composable
private fun IconButtonWithText(icon: ImageVector, text: String, onClick: () -> Unit) =
    FilledTonalButton(onClick, shapes = pressShapes(), border = panelOutline(), modifier = Modifier.heightIn(min = 48.dp)) {
        Icon(icon, contentDescription = null, modifier = Modifier.padding(end = Spacing.s).size(18.dp))
        Text(text)
    }

/** What each line gives, with the button that adds the cards under it. [onBack] leads to the list where it isn't beside this. */
@Composable
private fun Checked(vm: WordListViewModel, onBack: (() -> Unit)?, onAdd: (ListCheck) -> Unit, modifier: Modifier) {
    // The answers stay in sight while a letter is typed in the list beside them.
    val wide = onBack == null
    val check = if (wide) vm.check?.takeIf { vm.canCheck } else vm.current
    val side = if (wide) 0.dp else Spacing.l
    if (check == null) {
        Quiet(stringResource(if (vm.canCheck) Res.string.list_checking else Res.string.list_preview), modifier.padding(horizontal = side, vertical = Spacing.l).semantics { liveRegion = LiveRegionMode.Polite })
        return
    }
    val cards = vm.cards(check)
    val add = @Composable add@{ modifier: Modifier ->
        if (cards.new == 0 && onBack != null) return@add Button(onBack, shapes = pressShapes(), modifier = modifier.heightIn(min = 48.dp)) { Text(stringResource(Res.string.list_back), textAlign = TextAlign.Center) }
        Button({ vm.current?.let(onAdd) }, enabled = cards.new > 0 && vm.current != null, shapes = pressShapes(), modifier = modifier.heightIn(min = 48.dp)) {
            Text(pluralStringResource(Res.plurals.list_add, cards.new, cards.new), textAlign = TextAlign.Center)
        }
    }
    val days = vm.days(cards.new)
    val comes = when {
        cards.new == 0 && cards.waiting == 0 && cards.all.isNotEmpty() -> stringResource(Res.string.list_all_among)
        cards.new == 0 -> null
        days == null || days < 2 -> stringResource(Res.string.list_comes)
        else -> pluralStringResource(Res.plurals.list_comes_days, days, days)
    }
    val waiting = if (cards.waiting > 0) pluralStringResource(Res.plurals.list_waiting, cards.waiting, cards.waiting) else null
    val foot = @Composable { edge: Dp ->
        Foot(edge) {
            add(Modifier.fillMaxWidth())
            val said = listOfNotNull(comes, waiting).joinToString(" ")
            if (said.isNotEmpty()) Quiet(said, align = TextAlign.Center)
        }
    }
    val list = rememberLazyListState()
    BoxWithConstraints(modifier) {
        val stays = footStays()
        Column(Modifier.fillMaxSize()) {
            LazyScrollCueBox(list, MaterialTheme.colorScheme.background, Modifier.weight(1f).fillMaxWidth()) {
                LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = PaddingValues(start = side, end = side, top = Spacing.s, bottom = Spacing.xl)) {
                    groups(vm, check)
                    if (!stays) item(key = "foot") { foot(0.dp) }
                }
            }
            if (stays) foot(side)
        }
    }
}

private fun LazyListScope.groups(vm: WordListViewModel, check: ListCheck) {
    val (look, clear) = check.items.partition { it.asks }
    val (own, theirs) = clear.partition { it.match == ListMatch.None }
    val (among, has) = theirs.partition { check.placeOf(it.found) == WordPlace.Among }
    if (vm.offersSwap(check)) {
        item(key = "swap") { Row(Modifier.padding(bottom = Spacing.l)) { IconButtonWithText(Icons.Outlined.SwapHoriz, stringResource(Res.string.list_swap), vm::swap) } }
    }
    if (look.isNotEmpty()) {
        item(key = "look") { GroupHeading(stringResource(Res.string.list_look, grouped(look.size)), Modifier.padding(bottom = Spacing.m)) }
        itemsIndexed(look, key = { i, _ -> "look$i" }) { i, item ->
            Panel(Modifier.fillMaxWidth().padding(bottom = if (i == look.lastIndex) Spacing.xl else Spacing.m)) {
                Box(Modifier.padding(Spacing.l)) { LookAt(vm, check, item) }
            }
        }
    }
    if (has.isNotEmpty()) {
        item(key = "has") { GroupHeading(stringResource(Res.string.list_has, grouped(has.size)), Modifier.padding(bottom = Spacing.xs)) }
        itemsIndexed(has, key = { i, _ -> "has$i" }) { _, item ->
            val entry = item.found
            val ignored = check.placeOf(entry) == WordPlace.Ignored
            TickRow(vm, item, vm.cardOf(check, item) != null, entry, if (ignored) stringResource(Res.string.list_ignored) else null)
        }
        item(key = "hasEnd") { GroupEnd() }
    }
    if (own.isNotEmpty()) {
        item(key = "own") {
            Column(Modifier.padding(bottom = Spacing.xs)) {
                GroupHeading(stringResource(Res.string.list_new, grouped(own.size)))
                Quiet(stringResource(Res.string.list_new_unchecked))
            }
        }
        itemsIndexed(own, key = { i, _ -> "own$i" }) { _, item ->
            val card = vm.ownCard(item) ?: return@itemsIndexed
            val ticked = vm.cardOf(check, item) != null
            TickRow(vm, item, ticked, card, null)
            if (ticked) GenderChips(vm, item, card.en.joinToString("; "), Modifier.padding(start = TICK_WIDTH, bottom = Spacing.s))
        }
        item(key = "ownEnd") { GroupEnd() }
    }
    if (among.isNotEmpty()) {
        item(key = "among") {
            Column(Modifier.padding(bottom = Spacing.xl), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                GroupHeading(stringResource(Res.string.list_among, grouped(among.size)))
                Quiet(stringResource(Res.string.list_among_line, among.map { fr(it.found.withArticle()) }.joinToString(", ")))
            }
        }
    }
    if (check.list.errors.isNotEmpty()) {
        item(key = "errors") {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
                GroupHeading(stringResource(Res.string.list_unused, grouped(check.list.errors.size)))
                PastedErrors(check.list.errors.take(MOST_ERRORS).map { ShownError(it.line, it.at, reason(it.problem)) })
            }
        }
    }
}

@Composable
private fun GroupEnd() = Spacer(Modifier.padding(top = Spacing.l))

@Composable
private fun reason(problem: ListProblem): String = when (problem) {
    ListProblem.NoFrench -> stringResource(Res.string.list_error_french)
    is ListProblem.TooLong -> stringResource(Res.string.list_error_long, problem.length, problem.most)
}

/** The card of a word whose line leaves no question. */
private val ListItem.found: Entry get() = (match as ListMatch.One).entry

private fun Entry.withArticle(): String = Articles.withArticle(this) ?: shownTerm()

/** A card to add or leave out. The whole row takes the tick, and a screen reader hears it as one. */
@Composable
private fun TickRow(vm: WordListViewModel, item: ListItem, ticked: Boolean, card: Entry, note: String?) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .toggleable(ticked, role = Role.Checkbox) { vm.answer(item, vm.answer(item).copy(ticked = it)) }
            .heightIn(min = 56.dp)
            .padding(vertical = Spacing.s),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.l),
    ) {
        Checkbox(ticked, onCheckedChange = null)
        Column(Modifier.weight(1f)) {
            French(card.withArticle())
            Text(en(card.en.joinToString(", ")), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (note != null) Text(note, style = MaterialTheme.typography.bodyMedium)
        }
        RegionTag(card.region)
        if (card.id.isNotEmpty()) Text(card.level.name, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun French(text: String, modifier: Modifier = Modifier) =
    Text(saidInFrench(fr(text)), modifier, style = MaterialTheme.typography.titleMedium.copy(fontFamily = LocalCardFont.current))

/** A line that leaves something to decide, with the cards it could mean and one of the learner's own. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LookAt(vm: WordListViewModel, check: ListCheck, item: ListItem) {
    val match = item.match
    val answer = vm.answer(item)
    val card = vm.cardOf(check, item)
    Column(Modifier.semantics { isTraversalGroup = true }, verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        French(item.french.text, Modifier.semantics { heading() })
        Quiet(
            when (match) {
                is ListMatch.One -> stringResource(Res.string.list_differs, en(item.english.joinToString("; ")), en(match.entry.en.joinToString("; ")))
                is ListMatch.Several -> stringResource(Res.string.list_several)
                is ListMatch.Near -> stringResource(Res.string.list_near)
                ListMatch.None -> stringResource(Res.string.list_none)
            },
        )
        val choices = when (match) {
            is ListMatch.One -> listOf(match.entry to stringResource(if (match.entry.isOwn) Res.string.list_yours else Res.string.list_theirs))
            is ListMatch.Several -> match.entries.map { it to it.told(word = false) }
            is ListMatch.Near -> match.entries.map { it to it.told(word = true) }
            ListMatch.None -> emptyList()
        }
        val mine = answer.pick == WordListViewModel.MINE
        if (choices.isNotEmpty()) {
            FlowRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(Spacing.s), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                for ((entry, text) in choices) {
                    AnswerChip(text, card?.id == entry.id, entry.region) { vm.answer(item, answer.copy(pick = entry.id)) }
                }
                AnswerChip(stringResource(Res.string.list_mine), mine) { vm.answer(item, answer.copy(pick = WordListViewModel.MINE)) }
                AnswerChip(stringResource(Res.string.list_out), answer.pick == WordListViewModel.OUT) { vm.answer(item, answer.copy(pick = WordListViewModel.OUT)) }
            }
        }
        if (item.english.isEmpty() && (mine || match == ListMatch.None)) {
            OutlinedTextField(answer.english, { vm.answer(item, answer.copy(english = it.take(WordList.SIDE))) }, Modifier.fillMaxWidth(), label = { Text(stringResource(Res.string.edit_english)) }, singleLine = true)
        }
        if (card != null && card.id.isEmpty()) GenderChips(vm, item, card.en.joinToString("; "))
    }
}

/** One of the answers to a line, of which only one is chosen. With large text the tag of its [region] goes under its words, which would break beside it. */
@Composable
private fun AnswerChip(text: String, chosen: Boolean, region: Region = Region.All, onClick: () -> Unit) {
    val under = largeText()
    ChoiceChip(
        selected = chosen,
        onClick = onClick,
        label = {
            Column(Modifier.padding(vertical = CHIP_PADDING), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(text)
                if (under) RegionTag(region)
            }
        },
        modifier = Modifier.semantics { role = Role.RadioButton },
        trailingIcon = if (under || region == Region.All) null else ({ RegionTag(region) }),
    )
}

/** What tells a card from the others that a word could be: its meanings and its part of speech, after the [word] itself if it isn't written the same. */
@Composable
private fun Entry.told(word: Boolean): String {
    val meanings = en(this.en.take(MOST_MEANINGS).joinToString(", "))
    val kind = pos?.let { posLabel(it) }
    return (if (word) listOf(fr(withArticle()), meanings) else listOfNotNull(meanings, kind)).joinToString(" · ")
}

/** Asks for the gender of a card of the learner's own, when it may be a noun and its line doesn't say. A second press takes it back. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GenderChips(vm: WordListViewModel, item: ListItem, english: String, modifier: Modifier = Modifier) {
    if (!item.asksGender(english)) return
    val answer = vm.answer(item)
    Column(modifier) {
        Quiet(stringResource(Res.string.edit_gender_ask))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            for ((gender, name) in listOf(Gender.Masculine to Res.string.gender_masculine, Gender.Feminine to Res.string.gender_feminine)) {
                ChoiceChip(answer.gender == gender, { vm.answer(item, answer.copy(gender = gender.takeIf { answer.gender != it })) }, { Text(stringResource(name)) })
            }
        }
    }
}

private const val NARROW_LINES = 10
private const val WIDE_LINES = 16
private const val LIST_SHARE = 0.8f
private const val MOST_MEANINGS = 3

/** Enough to see what is wrong with a text that is no list. */
private const val MOST_ERRORS = 50
private val WIDEST = 1_200.dp
private val CHIP_PADDING = 6.dp

/** What a row keeps for its box, so what belongs to it lines up with its words. */
private val TICK_WIDTH = 40.dp
