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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.reading.ReadingText
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineItem
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.routine.RoutineStep
import app.ouilearn.core.search.NameSearch
import app.ouilearn.core.smallwords.WordGroup
import app.ouilearn.core.text.BrowseSearch
import app.ouilearn.core.text.VerbTense
import app.ouilearn.core.whichtense.TenseGroup
import app.ouilearn.ui.components.Chevron
import app.ouilearn.ui.components.ComeInWith
import app.ouilearn.ui.components.FlowColumns
import app.ouilearn.ui.components.GroupHeading
import app.ouilearn.ui.components.InWindow
import app.ouilearn.ui.components.LazyScrollCueBox
import app.ouilearn.ui.components.LevelChips
import app.ouilearn.ui.components.LocalPageWindow
import app.ouilearn.ui.components.PLACE_INSET
import app.ouilearn.ui.components.PageColumn
import app.ouilearn.ui.components.PageRow
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.PlaceDivider
import app.ouilearn.ui.components.ReadableWidth
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.SearchField
import app.ouilearn.ui.components.SideSteps
import app.ouilearn.ui.components.StillReading
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.bleed
import app.ouilearn.ui.components.detailLine
import app.ouilearn.ui.components.fillPage
import app.ouilearn.ui.components.focusedWithKeyboard
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.saidInFrench
import app.ouilearn.ui.components.tenseHint
import app.ouilearn.ui.components.tenseLabel
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.mistakes.BackBar
import app.ouilearn.ui.platform.BackHandler
import app.ouilearn.ui.reading.sort
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.own_yours
import app.ouilearn.ui.res.reading_card_written
import app.ouilearn.ui.res.reading_tag_quebec
import app.ouilearn.ui.res.routine_add_step
import app.ouilearn.ui.res.routine_all_taken
import app.ouilearn.ui.res.routine_all_tenses
import app.ouilearn.ui.res.routine_all_words
import app.ouilearn.ui.res.routine_any_culture
import app.ouilearn.ui.res.routine_any_lesson
import app.ouilearn.ui.res.routine_any_text
import app.ouilearn.ui.res.routine_detail_own_goal
import app.ouilearn.ui.res.routine_detail_own_new
import app.ouilearn.ui.res.routine_full
import app.ouilearn.ui.res.routine_group_read
import app.ouilearn.ui.res.routine_lesson_finished
import app.ouilearn.ui.res.routine_one_lesson
import app.ouilearn.ui.res.routine_one_text
import app.ouilearn.ui.res.routine_one_topic
import app.ouilearn.ui.res.routine_one_you_choose
import app.ouilearn.ui.res.routine_paste
import app.ouilearn.ui.res.routine_pick_lesson
import app.ouilearn.ui.res.routine_pick_tense
import app.ouilearn.ui.res.routine_pick_text
import app.ouilearn.ui.res.routine_pick_topic
import app.ouilearn.ui.res.routine_pick_words
import app.ouilearn.ui.res.routine_search_lessons
import app.ouilearn.ui.res.routine_search_texts
import app.ouilearn.ui.res.routine_step_cards
import app.ouilearn.ui.res.routine_text_read
import app.ouilearn.ui.res.sayit_tab_practice
import app.ouilearn.ui.res.search_none
import app.ouilearn.ui.smallwords.help
import app.ouilearn.ui.smallwords.title
import app.ouilearn.ui.theme.Spacing
import app.ouilearn.ui.whichtense.title
import kotlinx.serialization.json.Json
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource

/**
 * What a routine or a [week] of one can ask for, in groups. A step is set up on a page of its own first,
 * and [onSaved] comes once it is in the routine. [onOpen] opens its lesson or text. The learner's own routine can come from someone else too, with [onPaste], which stands
 * first until it has steps besides the flashcards.
 */
@Composable
fun AddStepScreen(onBack: () -> Unit, onSaved: () -> Unit, onOpen: (RoutineStep) -> Unit, week: WeekOf? = null, beside: Int? = null, onPaste: () -> Unit = {}) {
    val vm = routineViewModel(week, beside)
    val settings by vm.settings.collectAsStateWithLifecycle()
    val done by vm.done.collectAsStateWithLifecycle()
    var picking by rememberSaveable { mutableStateOf<RoutineKind?>(null) }
    val taken = settings?.routine?.items.orEmpty().mapTo(HashSet()) { it.step }
    // The step that is being set up. It outlives a look at its lesson, a fold, and Android closing the app.
    var new by rememberSaveable(stateSaver = NewItemSaver) { mutableStateOf<RoutineItem?>(null) }
    val lists = rememberSaveableStateHolder()
    val scroll = rememberScrollState()
    val window = LocalPageWindow.current
    val setUp = { step: RoutineStep ->
        val amount = when (step.kind) {
            RoutineKind.Reviews -> settings?.dailyGoal
            RoutineKind.NewWords -> settings?.newPerDay
            else -> null
        }
        // Another tense or lesson keeps the amount and the days that were chosen.
        new = new?.takeIf { it.kind == step.kind }?.copy(of = step.of, again = false) ?: RoutineItem(step.kind, amount ?: step.kind.suggested, step.of)
        picking = null
    }
    week?.let { BackWhenGone(vm, it, onBack) }
    // Read before a step opens, whose first line names the routine.
    val own by vm.own.collectAsStateWithLifecycle()
    if (week == null) BackWhenGone(own, beside, onBack)
    ComeInWith(ready = settings != null && own != null)
    SideSteps(if (picking != null) 1 else if (new != null) 2 else 0, picking to new, "add step") { _, (kind, item) ->
        if (kind != null) {
            val back = {
                if (new == null) lists.removeState(kind.name)
                picking = null
            }
            PageColumn { lists.SaveableStateProvider(kind.name) { PickPage(kind, taken, done.orEmpty(), onBack = back, onPick = setUp) } }
            return@SideSteps
        }
        if (item != null) {
            val back = {
                if (item.kind.chosen) picking = item.kind
                new = null
            }
            val save = {
                vm.add(item)
                if (window != null) window.close(onSaved) else onSaved()
            }
            PageColumn(ReadableWidth) { NewStepPage(item, vm, onChange = { new = it }, onBack = back, onPick = { picking = item.kind }, onOpen, onSave = save) }
            return@SideSteps
        }
        PageScaffold(topBar = { BackBar(stringResource(Res.string.routine_add_step), onBack) }) { padding ->
            val routine = settings?.routine ?: return@PageScaffold
            ScrollCueBox(state = scroll, fadeColor = MaterialTheme.colorScheme.background, modifier = Modifier.padding(padding).fillPage()) {
                Column(Modifier.fillPage().verticalScroll(scroll).padding(start = Spacing.l, end = Spacing.l, top = Spacing.s, bottom = Spacing.xl)) {
                    val paste = @Composable { modifier: Modifier -> PageRow(Icons.Outlined.ContentPaste, stringResource(Res.string.routine_paste), onPaste, modifier) }
                    if (week == null && routine.onlyFlashcards) paste(Modifier.padding(bottom = Spacing.l))
                    if (routine.items.size >= Routine.MAX_ITEMS) {
                        Quiet(stringResource(Res.string.routine_full, Routine.MAX_ITEMS))
                        return@Column
                    }
                    FlowColumns(minWidth = GROUP_WIDTH, most = GROUPS.size, gap = Spacing.xxl, spacing = Spacing.xl) {
                        GROUPS.forEach { (heading, kinds) ->
                            val free = kinds.filter { it.chosen || RoutineStep(it) !in taken }
                            if (free.isEmpty()) return@forEach
                            part {
                                Column {
                                    GroupHeading(stringResource(heading), Modifier.padding(bottom = Spacing.xs))
                                    Column(Modifier.bleed(PLACE_INSET)) {
                                        free.forEachIndexed { i, kind ->
                                            if (i > 0) PlaceDivider()
                                            AddRow(kind, if (kind == RoutineKind.Reviews) settings?.dailyGoal ?: 0 else if (kind == RoutineKind.NewWords) settings?.newPerDay ?: 0 else kind.suggested, mine = week == null) { if (kind.chosen) picking = kind else setUp(RoutineStep(kind)) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (week == null && !routine.onlyFlashcards) paste(Modifier.padding(top = Spacing.xl))
                }
            }
        }
    }
}

private val NewItemSaver = Saver<RoutineItem?, String>(save = { it?.let(Json::encodeToString) }, restore = { Json.decodeFromString<RoutineItem>(it) })

/** The narrowest a group gets beside another. */
private val GROUP_WIDTH = 400.dp

/** Asks which tense, group, topic, lesson, or text before it is added. */
private val RoutineKind.chosen: Boolean get() = takesOf || needsOf

private val GROUPS = listOf(
    Res.string.routine_step_cards to listOf(RoutineKind.Reviews, RoutineKind.NewWords),
    Res.string.sayit_tab_practice to listOf(
        RoutineKind.Conjugation, RoutineKind.WhichTense, RoutineKind.LeOuLa, RoutineKind.SmallWords, RoutineKind.Topic, RoutineKind.Expressions,
        RoutineKind.Constructions, RoutineKind.LinkingWords, RoutineKind.Mistakes, RoutineKind.Situations,
    ),
    Res.string.routine_group_read to listOf(RoutineKind.NamedLesson, RoutineKind.NamedText, RoutineKind.Lessons, RoutineKind.Readings, RoutineKind.Culture),
)

@Composable
private fun AddRow(kind: RoutineKind, amount: Int, mine: Boolean, onClick: () -> Unit) {
    val title = when (kind) {
        RoutineKind.Reviews -> kindLabel(kind)
        RoutineKind.Topic -> stringResource(Res.string.routine_one_topic)
        RoutineKind.NamedLesson -> stringResource(Res.string.routine_one_lesson)
        RoutineKind.NamedText -> stringResource(Res.string.routine_one_text)
        RoutineKind.Lessons -> stringResource(Res.string.routine_any_lesson)
        RoutineKind.Readings -> stringResource(Res.string.routine_any_text)
        RoutineKind.Culture -> stringResource(Res.string.routine_any_culture)
        else -> stringResource(kind.activity.title)
    }
    val detail = when {
        kind == RoutineKind.Conjugation -> stringResource(Res.string.routine_pick_tense)
        kind == RoutineKind.SmallWords || kind == RoutineKind.WhichTense -> stringResource(Res.string.routine_pick_words)
        kind.chosen -> stringResource(Res.string.routine_one_you_choose)
        !mine && kind.linked -> stringResource(if (kind == RoutineKind.Reviews) Res.string.routine_detail_own_goal else Res.string.routine_detail_own_new)
        else -> amountText(kind, amount).orEmpty()
    }
    val presses = remember { MutableInteractionSource() }
    StepLine(
        kind.stepIcon,
        AnnotatedString(title),
        detail,
        Modifier.clip(MaterialTheme.shapes.medium).clickable(presses, LocalIndication.current, role = Role.Button, onClick = onClick),
    ) { Chevron(presses = presses) }
}

/** [names] are what it is looked up by besides its title. */
private data class Choice(val step: RoutineStep, val title: String, val detail: String?, val level: Level?, val own: Boolean = false, val names: List<String> = emptyList(), val text: ReadingText? = null)

/** Which tense, group, topic, lesson, or text a step of [kind] asks for. Those in [taken] are in the routine already. */
@Composable
internal fun PickPage(kind: RoutineKind, taken: Set<RoutineStep>, done: Set<RoutineStep>, onBack: () -> Unit, onPick: (RoutineStep) -> Unit) {
    val resumed = LocalLifecycleOwner.current.lifecycle.currentStateAsState().value.isAtLeast(Lifecycle.State.RESUMED)
    BackHandler(enabled = resumed, onBack = onBack)
    var query by rememberSaveable { mutableStateOf("") }
    InWindow(typed = query.isNotEmpty(), inner = true)
    val choices = choices(kind)
    val container = appContainer()
    val settings by container.settingsState.collectAsStateWithLifecycle()
    var level by rememberSaveable { mutableStateOf<Level?>(null) }
    val title = when (kind) {
        RoutineKind.Conjugation -> Res.string.routine_pick_tense
        RoutineKind.SmallWords, RoutineKind.WhichTense -> Res.string.routine_pick_words
        RoutineKind.Topic -> Res.string.routine_pick_topic
        RoutineKind.NamedLesson -> Res.string.routine_pick_lesson
        else -> Res.string.routine_pick_text
    }
    PageScaffold(topBar = { BackBar(stringResource(title), onBack) }) { padding ->
        val s = settings ?: return@PageScaffold
        val all = choices ?: return@PageScaffold StillReading(padding)
        val shownLevel = level ?: s.startLevel
        val typed = query.trim()
        val names = remember(all, s.strictAccentsSearch) { NameSearch(all, s.strictAccentsSearch) { listOf(it.title) + it.names } }
        val found = remember(names, typed, shownLevel) {
            // A search goes through every level, so what is typed whole is always found. The learner's own texts are few, and always there.
            if (typed.isEmpty()) all.filter { it.own || it.level == null || it.level == shownLevel }
            else BrowseSearch(typed, s.strictAccentsSearch).let { search -> (names.search(typed) + all.filter { search.matchesText(it.title) }).distinct() }
        }
        val shown = remember(found, taken) { found.filter { it.step !in taken } }
        Column(Modifier.padding(padding).fillMaxSize()) {
            if (kind.named) {
                SearchField(
                    query,
                    { query = it },
                    stringResource(if (kind == RoutineKind.NamedLesson) Res.string.routine_search_lessons else Res.string.routine_search_texts),
                    Modifier.fillMaxWidth().padding(horizontal = Spacing.l).focusedWithKeyboard(),
                )
                if (typed.isEmpty()) LevelChips(shownLevel, { level = it }, Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s))
            }
            val list = rememberLazyListState()
            // Back from the page of a step, the list is where it was left.
            val asked = "$shownLevel $typed"
            var listed by rememberSaveable { mutableStateOf(asked) }
            LaunchedEffect(asked) {
                if (asked != listed) list.scrollToItem(0)
                listed = asked
            }
            LazyScrollCueBox(state = list, fadeColor = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                LazyColumn(state = list, contentPadding = PaddingValues(start = Spacing.l - PLACE_INSET, end = Spacing.l - PLACE_INSET, bottom = Spacing.xl), modifier = Modifier.fillMaxSize()) {
                    if (found.isNotEmpty() && shown.isEmpty()) {
                        item { Quiet(stringResource(Res.string.routine_all_taken), Modifier.padding(Spacing.m)) }
                    } else if (shown.isEmpty() && typed.isNotEmpty()) {
                        item { Quiet(stringResource(Res.string.search_none, typed), Modifier.padding(Spacing.m)) }
                    }
                    itemsIndexed(shown, key = { _, it -> it.step.key }) { i, choice ->
                        if (i > 0) PlaceDivider()
                        ChoiceRow(choice, choice.step in done, level = typed.isNotEmpty()) { onPick(choice.step) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChoiceRow(choice: Choice, done: Boolean, level: Boolean, onClick: () -> Unit) {
    val finished = when {
        !done -> null
        choice.step.kind == RoutineKind.NamedLesson -> detailLine(stringResource(Res.string.routine_lesson_finished))
        else -> detailLine(stringResource(Res.string.routine_text_read))
    }
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable(role = Role.Button, onClick = onClick).heightIn(min = 56.dp).padding(horizontal = PLACE_INSET, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        Column(Modifier.weight(1f)) {
            val title = fr(choice.title)
            Text(if (choice.step.kind == RoutineKind.NamedText) saidInFrench(title) else AnnotatedString(title), style = MaterialTheme.typography.titleMedium)
            val detail = (listOfNotNull(choice.detail.takeIf { choice.own }, choice.level?.name?.takeIf { level || choice.own }, choice.detail.takeIf { !choice.own }) + choice.text?.let { about(it) }.orEmpty())
                .joinToString(" · ").replaceFirstChar(Char::uppercase).let { listOfNotNull(it.ifEmpty { null }, finished) }.joinToString(" · ")
            if (detail.isNotEmpty()) Quiet(detail)
        }
        if (done) Icon(Icons.Outlined.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
    }
}

/** What sort of text it is, that it is about Québec, and how long it takes. */
@Composable
private fun about(text: ReadingText): List<String> = listOfNotNull(
    if (text.own == null) stringResource(text.sort) else null,
    if (text.region == Region.Quebec) stringResource(Res.string.reading_tag_quebec) else null,
    stringResource(Res.string.reading_card_written, text.minutes),
)

@Composable
private fun choices(kind: RoutineKind): List<Choice>? {
    val data = appContainer()
    val content = data.content
    val french = frenchUi()
    if (kind == RoutineKind.Conjugation) {
        return listOf(Choice(RoutineStep(kind), stringResource(Res.string.routine_all_tenses), null, null)) +
            VerbTense.entries.map { Choice(RoutineStep(kind, it.name), tenseLabel(it), tenseHint(it)?.let { hint -> detailLine(hint) }, null) }
    }
    if (kind == RoutineKind.SmallWords) {
        return listOf(Choice(RoutineStep(kind), stringResource(Res.string.routine_all_words), null, null)) +
            WordGroup.entries.map { Choice(RoutineStep(kind, it.id), stringResource(it.title), "${it.level.name} · ${stringResource(it.help)}", null) }
    }
    if (kind == RoutineKind.WhichTense) {
        return listOf(Choice(RoutineStep(kind), stringResource(Res.string.routine_all_words), null, null)) +
            TenseGroup.entries.map { Choice(RoutineStep(kind, it.id), stringResource(it.title), "${it.level.name} · ${fr(it.example.first)}", null) }
    }
    val yours = stringResource(Res.string.own_yours)
    val found by produceState<List<Choice>?>(null, kind, french) {
        value = when (kind) {
            RoutineKind.Topic -> content.topics().map { Choice(RoutineStep(kind, it.id), it.title(french), null, null) }
            RoutineKind.NamedLesson -> content.grammarPoints().let { points ->
                content.lessons().lessons.map { lesson ->
                    val point = points.of(lesson.id)
                    val title = lesson.title(french)
                    // The grammar it teaches, unless its title says that already.
                    val about = point?.name(french)?.takeUnless { title.contains(it, ignoreCase = true) }
                    Choice(RoutineStep(kind, lesson.id), title, about, lesson.level, names = listOfNotNull(lesson.title, lesson.titleFr, point?.hint) + point?.names.orEmpty())
                }
            }
            // The learner's own come first, and say so, as they are at no level or at one of the learner's choosing.
            else -> data.texts.all().map { Choice(RoutineStep(kind, it.id), it.title, yours, it.own?.level, own = true, names = listOf(it.titleEn), text = it) } +
                content.reading().texts.map { Choice(RoutineStep(kind, it.id), it.title, null, it.level, names = listOfNotNull(it.titleEn, it.author, getString(it.sort), if (it.region == Region.Quebec) getString(Res.string.reading_tag_quebec) else null), text = it) }
        }
    }
    return found
}
