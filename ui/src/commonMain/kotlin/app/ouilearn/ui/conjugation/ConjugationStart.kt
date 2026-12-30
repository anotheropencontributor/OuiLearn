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

package app.ouilearn.ui.conjugation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.core.answer.AnswerChecker
import app.ouilearn.core.conjugation.ConjugationDrill
import app.ouilearn.core.conjugation.ConjugationMode
import app.ouilearn.core.conjugation.ConjugationVerb
import app.ouilearn.core.conjugation.TenseExample
import app.ouilearn.core.conjugation.TranslationDirection
import app.ouilearn.core.conjugation.VerbOfTheDay
import app.ouilearn.core.conjugation.VerbSource
import app.ouilearn.core.deck.Level
import app.ouilearn.core.notes.NoteLinkKind
import app.ouilearn.core.text.ConjugatedLine
import app.ouilearn.core.text.VerbTense
import app.ouilearn.data.Choosing
import app.ouilearn.data.ConjugationChoices
import app.ouilearn.data.NotePage
import app.ouilearn.data.Settings
import app.ouilearn.data.Trainer
import app.ouilearn.ui.EnglishChoice
import app.ouilearn.ui.components.AppLink
import app.ouilearn.ui.components.AppSheet
import app.ouilearn.ui.components.CheckRow
import app.ouilearn.ui.components.Chevron
import app.ouilearn.ui.components.ExampleTile
import app.ouilearn.ui.components.ExampleTileGrid
import app.ouilearn.ui.components.FrenchHeading
import app.ouilearn.ui.components.FrenchText
import app.ouilearn.ui.components.LazyScrollCueBox
import app.ouilearn.ui.components.LinkKind
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.ui.components.NotePanel
import app.ouilearn.ui.components.NotePanelToCome
import app.ouilearn.ui.components.OptionRow
import app.ouilearn.ui.components.PageRow
import app.ouilearn.ui.components.Panel
import app.ouilearn.ui.components.PressRow
import app.ouilearn.ui.components.SetupPage
import app.ouilearn.ui.components.SetupTitle
import app.ouilearn.ui.components.SheetTitle
import app.ouilearn.ui.components.SwitchOption
import app.ouilearn.ui.components.TrainerCard
import app.ouilearn.ui.components.TrainerHeading
import app.ouilearn.ui.components.TrainerLayout
import app.ouilearn.ui.components.TrainerPage
import app.ouilearn.ui.components.WholeText
import app.ouilearn.ui.components.WindowSize
import app.ouilearn.ui.components.answerStyle
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.collectOnceInPlace
import app.ouilearn.ui.components.detailLine
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.saidInFrench
import app.ouilearn.ui.components.studyToday
import app.ouilearn.ui.components.tenseHelp
import app.ouilearn.ui.components.tenseLabel
import app.ouilearn.ui.components.within
import app.ouilearn.ui.notes.PinButton
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.conj_all_tenses
import app.ouilearn.ui.res.conj_all_tenses_line
import app.ouilearn.ui.res.conj_answer_card
import app.ouilearn.ui.res.conj_answer_card_help
import app.ouilearn.ui.res.conj_answer_choose
import app.ouilearn.ui.res.conj_answer_choose_help
import app.ouilearn.ui.res.conj_answer_title
import app.ouilearn.ui.res.conj_answer_typing
import app.ouilearn.ui.res.conj_answer_typing_help
import app.ouilearn.ui.res.conj_card_both_ways
import app.ouilearn.ui.res.conj_card_choose
import app.ouilearn.ui.res.conj_card_common
import app.ouilearn.ui.res.conj_card_endless
import app.ouilearn.ui.res.conj_card_every_tense
import app.ouilearn.ui.res.conj_card_flip
import app.ouilearn.ui.res.conj_card_levels
import app.ouilearn.ui.res.conj_card_more
import app.ouilearn.ui.res.conj_card_three
import app.ouilearn.ui.res.conj_card_two
import app.ouilearn.ui.res.conj_card_typed
import app.ouilearn.ui.res.conj_common_verbs
import app.ouilearn.ui.res.conj_common_verbs_help
import app.ouilearn.ui.res.conj_direction_both
import app.ouilearn.ui.res.conj_direction_title
import app.ouilearn.ui.res.conj_direction_to_english
import app.ouilearn.ui.res.conj_direction_to_french
import app.ouilearn.ui.res.conj_fewer_tenses
import app.ouilearn.ui.res.conj_look_up
import app.ouilearn.ui.res.conj_look_up_field
import app.ouilearn.ui.res.conj_look_up_none
import app.ouilearn.ui.res.conj_mode_conjugate
import app.ouilearn.ui.res.conj_mode_conjugate_help
import app.ouilearn.ui.res.conj_mode_title
import app.ouilearn.ui.res.conj_mode_translate
import app.ouilearn.ui.res.conj_mode_translate_help
import app.ouilearn.ui.res.conj_no_verbs
import app.ouilearn.ui.res.conj_one_tense
import app.ouilearn.ui.res.conj_tenses_for_level
import app.ouilearn.ui.res.conj_tenses_help
import app.ouilearn.ui.res.conj_tenses_title
import app.ouilearn.ui.res.conj_verb_common
import app.ouilearn.ui.res.conj_verb_irregular
import app.ouilearn.ui.res.conj_verb_own
import app.ouilearn.ui.res.conj_verbs_title
import app.ouilearn.ui.res.conj_when_line
import app.ouilearn.ui.res.phrase_round_size
import app.ouilearn.ui.res.phrase_round_title
import app.ouilearn.ui.res.round_keep_going
import app.ouilearn.ui.res.round_keep_going_help
import app.ouilearn.ui.res.trainer_recommended
import app.ouilearn.ui.res.which_tense_title
import app.ouilearn.ui.theme.ExampleStyle
import app.ouilearn.ui.theme.LocalCardFont
import app.ouilearn.ui.theme.Spacing
import kotlinx.coroutines.flow.first
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Conjugation's first page: what the learner practised last, single tenses to start at once, and a
 * verb written out in full, another one each day.
 */
@Composable
internal fun ConjugationStart(vm: ConjugationViewModel, verbs: List<ConjugationVerb>?, beginning: Boolean, padding: PaddingValues, settings: Settings, onChange: () -> Unit, onOpenEntry: (String) -> Unit, onOpenLink: (AppLink) -> Unit) {
    val choices by vm.choices.collectAsStateWithLifecycle()
    val level by vm.level.collectAsStateWithLifecycle()
    val written by vm.written.collectOnceInPlace()
    val tenses = choices.tensesFor(level, beginning)
    val day = studyToday()
    var lookingUp by rememberSaveable { mutableStateOf(false) }
    // All 17 can be open here, and leave the verb's panel as it is.
    var allTenses by rememberSaveable { mutableStateOf(false) }
    // What the panel needs on top of its own height to end level with the tenses beside it.
    var spare by remember { mutableIntStateOf(0) }
    val mostSpare = with(LocalDensity.current) { MOST_SPARE.roundToPx() }
    LaunchedEffect(verbs, level, day) { if (verbs != null) vm.writeVerb(day) }

    TrainerPage(
        padding,
        card = {
            TrainerCard(
                title = tenseNames(tenses),
                lines = listOfNotNull(if (choices.tensesPicked) null else stringResource(Res.string.trainer_recommended, level.name), detailLine(
                    if (choices.mode == ConjugationMode.Translate) directionName(choices.direction) else null,
                    stringResource(if (choices.commonVerbsFirst(level)) Res.string.conj_card_common else Res.string.conj_card_levels),
                    stringResource(if (!choices.typing) Res.string.conj_card_flip else if (vm.choosesFirst) Res.string.conj_card_choose else Res.string.conj_card_typed),
                    lengthName(vm.length),
                )),
                onStart = { vm.start() },
                onChange = onChange,
                result = settings.trainerResults[Trainer.Conjugation],
                ready = !verbs.isNullOrEmpty(),
                loading = verbs == null,
                problem = if (verbs?.isEmpty() == true) stringResource(Res.string.conj_no_verbs) else null,
            )
        },
        choices = { layout ->
            SingleTenses(level, layout, allTenses, { allTenses = !allTenses }, enabled = verbs?.isEmpty() != true) { vm.start(setOf(it)) }
            Spacer(Modifier.height(Spacing.m))
            PageRow(
                Icons.Outlined.HourglassEmpty,
                stringResource(Res.string.which_tense_title),
                { onOpenLink(AppLink(LinkKind.WhichTense, "", "")) },
                detail = stringResource(Res.string.conj_when_line),
            )
        },
        worth = { layout ->
            val columns = layout != TrainerLayout.One
            val verb = written
            if (verb != null) {
                TrainerHeading(
                    stringResource(
                        when (verb.source) {
                            VerbSource.Own -> Res.string.conj_verb_own
                            VerbSource.Common -> Res.string.conj_verb_common
                            VerbSource.Irregular -> Res.string.conj_verb_irregular
                        },
                    ),
                    stringResource(Res.string.conj_look_up),
                ) { lookingUp = true }
                VerbPanel(verb, VerbOfTheDay.tense(tenses, day), if (columns) VerbOfTheDay.secondTense(tenses, day) else null, settings, if (columns) spare else 0)
            } else if (verbs?.isEmpty() != true) {
                // Where the verb comes from isn't known yet either.
                Box(Modifier.clearAndSetSemantics {}) { TrainerHeading("") }
                NotePanelToCome(if (columns) TWO_TENSES_HEIGHT else TENSE_HEIGHT)
            }
        },
        onHeights = { left, right -> if (!allTenses && written != null) spare = (spare + right - left).coerceIn(0, mostSpare) },
    )
    if (lookingUp) {
        VerbSheet(vm.everyVerb, onDismiss = { lookingUp = false }) {
            lookingUp = false
            onOpenEntry(it)
        }
    }
}

/** About how high the panel of a verb is with one tense, and with two beside each other. */
private val TENSE_HEIGHT = 310.dp
private val TWO_TENSES_HEIGHT = 440.dp

/** « Présent and passé composé », « Présent, imparfait, and 4 more ». */
@Composable
private fun tenseNames(tenses: Set<VerbTense>): String {
    val names = VerbTense.entries.filter { it in tenses }.mapIndexed { i, tense -> tenseLabel(tense).let { if (i == 0) it else it.replaceFirstChar(Char::lowercase) } }
    return when {
        names.size == VerbTense.entries.size -> stringResource(Res.string.conj_card_every_tense)
        names.size > 3 -> stringResource(Res.string.conj_card_more, names[0], names[1], names.size - 2)
        names.size == 3 -> stringResource(Res.string.conj_card_three, names[0], names[1], names[2])
        names.size == 2 -> stringResource(Res.string.conj_card_two, names[0], names[1])
        else -> names.firstOrNull().orEmpty()
    }
}

@Composable
private fun directionName(direction: TranslationDirection): String = stringResource(
    when (direction) {
        TranslationDirection.ToEnglish -> Res.string.conj_direction_to_english
        TranslationDirection.ToFrench -> Res.string.conj_direction_to_french
        TranslationDirection.Both -> Res.string.conj_card_both_ways
    },
)

@Composable
private fun lengthName(length: Int): String =
    if (length == ConjugationChoices.KEEP_GOING) stringResource(Res.string.conj_card_endless) else pluralStringResource(Res.plurals.phrase_round_size, length, length)

/** One tense at a time: four on a phone, nine where there is room, and the rest on asking. A large window has them all at once. */
@Composable
private fun SingleTenses(level: Level, layout: TrainerLayout, asked: Boolean, onAll: () -> Unit, enabled: Boolean, onStart: (VerbTense) -> Unit) {
    val wide = LocalWideLayout.current
    val large = layout == TrainerLayout.Large
    val columns = layout != TrainerLayout.One
    val all = asked || large
    val order = TenseExample.order(level)
    val shown = if (all) order else order.take(if (wide) TENSES_WIDE else TENSES_NARROW)
    val more = if (all) stringResource(Res.string.conj_fewer_tenses) else stringResource(Res.string.conj_all_tenses, order.size)
    // In two columns the odd place at the end of the grid holds it instead.
    TrainerHeading(stringResource(Res.string.conj_one_tense), more.takeUnless { columns }, top = if (columns) 0.dp else Spacing.m, onLink = onAll)
    ExampleTileGrid(
        shown.map { tense ->
            val example = TenseExample.of(tense)
            ExampleTile(
                fr(example.french),
                // English has no subjunctive to show, so it says where the French one goes.
                example.english?.let { en(it) } ?: tenseHelp(tense).substringAfter(" · ").substringBefore(","),
                tenseLabel(tense),
            ) { if (enabled) onStart(tense) }
        },
        columns = if (large) TENSES_ACROSS else if (columns || !wide) 2 else 3,
        minHeight = if (columns) 124.dp else 116.dp,
        last = if (!columns || large) null else { place ->
            Panel(onAll, place.semantics { role = Role.Button }) {
                Column(Modifier.weight(1f).padding(Spacing.l), verticalArrangement = Arrangement.Center) {
                    Text(more, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    Text(stringResource(Res.string.conj_all_tenses_line), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
    )
}

private const val TENSES_NARROW = 4
private const val TENSES_WIDE = 9
private const val TENSES_ACROSS = 3
private val MOST_SPARE = 200.dp

/**
 * [written] in [tense], a line for each person with what it means, or in [tense] and [second] side by
 * side with an example under them, [spare] pixels shared out between the lines. The speaker reads every
 * form in turn.
 */
@Composable
private fun VerbPanel(written: WrittenVerb, tense: VerbTense, second: VerbTense?, settings: Settings, spare: Int) {
    val container = appContainer()
    val (verb, table) = written
    val shown = listOfNotNull(tense, second)
    val lines = shown.map { table.tenses[it].orEmpty() }
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    // On a phone the meaning has the whole width under the verb; beside a second tense there is room next to it.
    val meaning = listOfNotNull(en(verb.gloss), if (second == null) tenseLabel(tense).replaceFirstChar(Char::lowercase) else null).joinToString(" · ")
    NotePanel(
        french = {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.m), itemVerticalAlignment = Alignment.CenterVertically) {
                FrenchHeading(fr(verb.infinitive))
                if (second != null) Text(meaning, style = MaterialTheme.typography.bodyMedium, color = quiet)
            }
        },
        onListen = { container.speaker.speak(lines.flatten().joinToString(". ") { it.spoken }, settings) },
        pin = {
            val forms = shown.mapIndexed { i, one -> (listOf(tenseLabel(one)) + lines[i].map { written.form(one, it).text }).joinToString("\n") }
            PinButton(verb.infinitive, (listOf(en(verb.gloss)) + forms).joinToString("\n\n"), NotePage(NoteLinkKind.Tense, tense.name))
        },
        under = {
            if (second == null) {
                Text(meaning, color = quiet, modifier = Modifier.padding(bottom = Spacing.m))
                FormLines(lines.first().mapIndexed { i, line -> written.form(tense, line) to VerbOfTheDay.english(verb.gloss, tense, i, EnglishChoice.variant)?.let { en(it) } })
            } else {
                // One gap over each person and one over the example. They are whole pixels, and the rest goes over
                // the table, so the panel grows by exactly what was asked and its height settles at once.
                val gaps = lines.first().size + if (written.example != null) 1 else 0
                val density = LocalDensity.current
                val gap = 6.dp + with(density) { (spare / gaps).toDp() }
                Row(Modifier.padding(top = Spacing.s + with(density) { (spare % gaps).toDp() }), horizontalArrangement = Arrangement.spacedBy(Spacing.l)) {
                    shown.forEachIndexed { i, one ->
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(gap)) {
                            Text(tenseLabel(one), color = quiet)
                            FormLines(lines[i].map { written.form(one, it) to null }, gap)
                        }
                    }
                }
                written.example?.let { example ->
                    Column(Modifier.padding(top = Spacing.s + gap)) {
                        FrenchText(fr(example.fr), ExampleStyle.copy(fontFamily = LocalCardFont.current), answered = true)
                        Text(en(example.en), color = quiet)
                    }
                }
            }
        },
    )
}

/** A line of the table with its subject, what changes in colour. */
@Composable
private fun WrittenVerb.form(tense: VerbTense, line: ConjugatedLine): AnnotatedString {
    val style = answerStyle()
    return buildAnnotatedString {
        append(fr(line.pronoun))
        if (!line.pronoun.endsWith('’')) append(' ')
        val start = length
        append(line.form)
        VerbOfTheDay.marked(table, tense, line).forEach { addStyle(style, start + it.first, start + it.last + 1) }
    }
}

/** Forms with their English at the end of the line, or under them all where one doesn't fit there. */
@Composable
private fun FormLines(lines: List<Pair<AnnotatedString, String?>>, gap: Dp = 2.dp) {
    val french = ExampleStyle.copy(fontFamily = LocalCardFont.current)
    val english = MaterialTheme.typography.bodySmall
    val measurer = rememberTextMeasurer()
    val between = with(LocalDensity.current) { Spacing.m.roundToPx() }
    BoxWithConstraints {
        val room = constraints.maxWidth
        val beside = remember(lines, room, french, english, measurer) {
            lines.all { (fr, en) -> en == null || measurer.measure(fr, french, softWrap = false).size.width + between + measurer.measure(en, english, softWrap = false).size.width <= room }
        }
        Column(verticalArrangement = Arrangement.spacedBy(if (beside) gap else Spacing.s)) {
            lines.forEach { (fr, en) ->
                if (beside) {
                    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
                        Text(saidInFrench(fr), Modifier.weight(1f), style = french)
                        if (en != null) Text(en, style = english, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    Column(Modifier.semantics(mergeDescendants = true) {}) {
                        Text(saidInFrench(fr), style = french)
                        if (en != null) Text(en, style = english, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

/** Every verb the trainer knows, to look one up by its French or its English. Its page has all of its tenses. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VerbSheet(verbs: List<ConjugationVerb>, onDismiss: () -> Unit, onOpen: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val found = remember(verbs, query) { findVerbs(verbs, query) }
    val list = rememberLazyListState()
    // What is found first stays in view as the search changes.
    LaunchedEffect(query) { list.scrollToItem(0) }
    AppSheet(onDismissRequest = onDismiss, title = stringResource(Res.string.conj_look_up), fullHeight = true, size = WindowSize.Compact, typed = query.isNotEmpty(), margin = 20.dp) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
            SheetTitle()
            OutlinedTextField(
                value = query,
                onValueChange = { query = it.within(query) },
                label = { Text(stringResource(Res.string.conj_look_up_field)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { found.singleOrNull()?.let { onOpen(it.id) } }),
                modifier = Modifier.fillMaxWidth(),
            )
            if (found.isEmpty()) Text(stringResource(Res.string.conj_look_up_none), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        LazyScrollCueBox(state = list, fadeColor = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxSize()) {
            LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = PaddingValues(vertical = Spacing.s)) {
                items(found, key = { it.id }) { verb ->
                    PressRow({ onOpen(verb.id) }, Modifier.padding(horizontal = Spacing.xs)) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            WholeText(saidInFrench(fr(verb.infinitive)), style = ExampleStyle.copy(fontFamily = LocalCardFont.current))
                            Text(en(verb.gloss), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Chevron()
                    }
                }
            }
        }
    }
}

/** The verbs that start like [query], accents apart, then those whose English has it. All of them, the most common first, for an empty one. */
internal fun findVerbs(verbs: List<ConjugationVerb>, query: String): List<ConjugationVerb> {
    fun plain(text: String) = AnswerChecker.normalize(text, accents = false)
    val wanted = plain(query.trim())
    if (wanted.isEmpty()) return verbs
    val (french, others) = verbs.partition { verb -> plain(verb.infinitive).let { it.startsWith(wanted) || it.removePrefix("se ").removePrefix("s'").startsWith(wanted) } }
    return french + others.filter { verb -> " $wanted" in " " + plain(verb.gloss) }
}

/** Every choice Conjugation has, behind **Change**. */
@Composable
internal fun ConjugationSetupPage(vm: ConjugationViewModel) {
    val choices by vm.choices.collectAsStateWithLifecycle()
    val level by vm.level.collectAsStateWithLifecycle()
    val beginning by vm.beginning.collectAsStateWithLifecycle()
    val tenses = choices.tensesFor(level, beginning)
    val verbs by vm.verbs.collectAsStateWithLifecycle()
    SetupPage(
        ready = !verbs.isNullOrEmpty(),
        onStart = { vm.start() },
        problem = if (verbs?.isEmpty() == true) stringResource(Res.string.conj_no_verbs) else null,
    ) {
        SetupTitle(stringResource(Res.string.conj_tenses_title))
        Text(stringResource(Res.string.conj_tenses_help), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        VerbTense.entries.forEach { tense ->
            val checked = tense in tenses
            // The last tense can't be unticked: a drill needs one.
            CheckRow(tenseLabel(tense), tenseHelp(tense), checked, enabled = !checked || tenses.size > 1) { on ->
                vm.update { it.copy(tenses = if (on) tenses + tense else tenses - tense, tensesPicked = true) }
            }
        }
        if (choices.tensesPicked && tenses != ConjugationDrill.defaultTenses(level, beginning)) {
            TextButton(
                onClick = { vm.update { it.copy(tensesPicked = false) } },
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(stringResource(Res.string.conj_tenses_for_level, level.name)) }
        }
        SetupTitle(stringResource(Res.string.conj_mode_title))
        OptionRow(stringResource(Res.string.conj_mode_conjugate), stringResource(Res.string.conj_mode_conjugate_help), choices.mode == ConjugationMode.Conjugate) {
            vm.update { it.copy(mode = ConjugationMode.Conjugate) }
        }
        OptionRow(stringResource(Res.string.conj_mode_translate), stringResource(Res.string.conj_mode_translate_help), choices.mode == ConjugationMode.Translate) {
            vm.update { it.copy(mode = ConjugationMode.Translate) }
        }
        if (choices.mode == ConjugationMode.Translate) {
            SetupTitle(stringResource(Res.string.conj_direction_title))
            listOf(
                TranslationDirection.ToEnglish to Res.string.conj_direction_to_english,
                TranslationDirection.ToFrench to Res.string.conj_direction_to_french,
                TranslationDirection.Both to Res.string.conj_direction_both,
            ).forEach { (direction, label) ->
                OptionRow(stringResource(label), null, choices.direction == direction) { vm.update { it.copy(direction = direction) } }
            }
        }
        SetupTitle(stringResource(Res.string.conj_answer_title))
        OptionRow(stringResource(Res.string.conj_answer_choose), stringResource(Res.string.conj_answer_choose_help), vm.choosesFirst) {
            vm.update { it.copy(typing = true, choosing = Choosing.On) }
        }
        OptionRow(stringResource(Res.string.conj_answer_typing), stringResource(Res.string.conj_answer_typing_help), choices.typing && !vm.choosesFirst) {
            vm.update { it.copy(typing = true, choosing = Choosing.Off) }
        }
        OptionRow(stringResource(Res.string.conj_answer_card), stringResource(Res.string.conj_answer_card_help), !choices.typing) {
            vm.update { it.copy(typing = false) }
        }
        SetupTitle(stringResource(Res.string.conj_verbs_title))
        SwitchOption(
            title = stringResource(Res.string.conj_common_verbs),
            summary = stringResource(Res.string.conj_common_verbs_help),
            checked = choices.commonVerbsFirst(level),
            onChange = { on -> vm.update { it.copy(commonVerbs = on) } },
        )
        SetupTitle(stringResource(Res.string.phrase_round_title))
        ConjugationChoices.LENGTHS.forEach { length ->
            val endless = length == ConjugationChoices.KEEP_GOING
            OptionRow(
                if (endless) stringResource(Res.string.round_keep_going) else pluralStringResource(Res.plurals.phrase_round_size, length, length),
                if (endless) stringResource(Res.string.round_keep_going_help) else null,
                vm.length == length,
            ) { vm.update { it.copy(length = length) } }
        }
    }
}
