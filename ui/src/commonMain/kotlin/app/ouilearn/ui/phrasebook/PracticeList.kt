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

package app.ouilearn.ui.phrasebook

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.ouilearn.core.lessons.Lesson
import app.ouilearn.core.lessons.NextStep
import app.ouilearn.core.lessons.Practice
import app.ouilearn.core.reading.ReadingLibrary
import app.ouilearn.core.reading.ReadingText
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.smallwords.WordChoice
import app.ouilearn.core.search.SearchPlace
import app.ouilearn.core.text.VerbTense
import app.ouilearn.core.today.TodayTile
import app.ouilearn.data.ActivityTotals
import app.ouilearn.data.DataServices
import app.ouilearn.ui.ReadingRoute
import app.ouilearn.ui.components.AppLink
import app.ouilearn.ui.components.ComeInWith
import app.ouilearn.ui.components.GroupHeading
import app.ouilearn.ui.components.LocalTabBarClearance
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.ui.components.PanelButtons
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.ScrollToTopOnReselect
import app.ouilearn.ui.components.SearchDoor
import app.ouilearn.ui.components.SquareTiles
import app.ouilearn.ui.components.StillReading
import app.ouilearn.ui.components.Tile
import app.ouilearn.ui.components.TitledMargins
import app.ouilearn.ui.components.WholeText
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.grouped
import app.ouilearn.ui.components.keepsScrollArrowOff
import app.ouilearn.ui.components.panelOutline
import app.ouilearn.ui.components.practiceLinks
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.browse_home_search
import app.ouilearn.ui.res.compare_tenses_line
import app.ouilearn.ui.res.gender_mode_round
import app.ouilearn.ui.res.gender_title
import app.ouilearn.ui.res.grammar_title
import app.ouilearn.ui.res.interval_spoken_minutes
import app.ouilearn.ui.res.practice_all
import app.ouilearn.ui.res.practice_conjugation_examples
import app.ouilearn.ui.res.practice_constructions_examples
import app.ouilearn.ui.res.practice_expressions_examples
import app.ouilearn.ui.res.practice_count_answers
import app.ouilearn.ui.res.practice_count_rounds
import app.ouilearn.ui.res.practice_from_lesson
import app.ouilearn.ui.res.practice_from_routine
import app.ouilearn.ui.res.practice_gender_examples
import app.ouilearn.ui.res.practice_listening
import app.ouilearn.ui.res.practice_listening_examples
import app.ouilearn.ui.res.practice_mistakes_examples
import app.ouilearn.ui.res.practice_next
import app.ouilearn.ui.res.practice_phrases
import app.ouilearn.ui.res.practice_situations_examples
import app.ouilearn.ui.res.practice_small_words_examples
import app.ouilearn.ui.res.practice_which_tense_examples
import app.ouilearn.ui.res.trainer_start
import app.ouilearn.ui.routine.activity
import app.ouilearn.ui.routine.amountText
import app.ouilearn.ui.search.look
import app.ouilearn.ui.theme.LocalCardFont
import app.ouilearn.ui.theme.Spacing
import app.ouilearn.ui.today.Drill
import app.ouilearn.ui.today.Step
import app.ouilearn.ui.today.dayPlan
import app.ouilearn.ui.today.leftWithNewWeek
import app.ouilearn.ui.today.place
import app.ouilearn.ui.today.practiceStep
import app.ouilearn.ui.today.routineState
import app.ouilearn.ui.today.route
import app.ouilearn.ui.today.title
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * What Learn suggests to practise: today's first exercise [ofRoutine] that is still to do (of its new week while that
 * waits to be used), or else the practice of [suggested], a finished lesson, if there is one. [totals] is what the
 * learner has practised so far.
 */
data class PracticeUi(val ofRoutine: Step?, val suggested: Lesson?, val totals: ActivityTotals)

class PracticeViewModel(data: DataServices) : ViewModel() {
    val state: StateFlow<PracticeUi?> = combine(data.lessonProgress.records, data.lessonProgress.marks, data.activityProgress.totals, data.routine.today, data.leftWithNewWeek()) { records, marks, totals, today, withNewWeek ->
        val left = dayPlan(today, today?.let(::routineState), withNewWeek).left
        PracticeUi(left.firstNotNullOfOrNull(::practiceStep), NextStep.practice(data.content.lessons().lessons, data.lessonProgress.finished(records, marks)), totals)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Texts to listen to at the learner's level, for a wide page. A phone's has no room for them, so it doesn't read them. */
    val texts: StateFlow<List<ReadingText>?> = combine(
        data.settings.settings.map { it.startLevel to it.region }.distinctUntilChanged(),
        data.activityProgress.totals.map { it.readingsDone }.distinctUntilChanged(),
    ) { (level, region), read ->
        ReadingLibrary.toHear(data.content.reading().texts, level, read, region).take(TEXTS)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private companion object {
        /** With the way to all of them, as many as the other groups have. */
        const val TEXTS = 3
    }
}

/** Everything to practise with but listening, named and drawn as on Today. */
private val GRAMMAR = listOf(TodayTile.Gender, TodayTile.SmallWords, TodayTile.Conjugation, TodayTile.WhichTense, TodayTile.Mistakes)
private val PHRASES = listOf(TodayTile.Expressions, TodayTile.Constructions, TodayTile.LinkingWords, TodayTile.SituationDrill)

/** What to practise next, and everything to practise with as tiles, which stand in groups on a wide page. */
@Composable
fun PracticeList(onSearch: () -> Unit, onOpen: (Any) -> Unit, onOpenLink: (AppLink) -> Unit, contentPadding: PaddingValues, modifier: Modifier = Modifier) {
    val vm = appViewModel { PracticeViewModel(it) }
    val ui by vm.state.collectAsStateWithLifecycle()
    val wide = LocalWideLayout.current
    val texts = if (wide) vm.texts.collectAsStateWithLifecycle().value else emptyList()
    // The words are being installed right after setup, which takes longer than a page can wait.
    val installing = !appContainer().deckReady.value
    ComeInWith(ready = ui != null && texts != null || installing)
    val shown = ui
    if (shown == null || texts == null) return Box(modifier) { StillReading(contentPadding) }
    val scroll = rememberScrollState()
    ScrollToTopOnReselect(scroll)
    ScrollCueBox(
        state = scroll,
        fadeColor = MaterialTheme.colorScheme.background,
        modifier = modifier.fillMaxSize(),
        bottomInset = LocalTabBarClearance.current,
    ) {
        BoxWithConstraints {
            val height = maxHeight - contentPadding.calculateTopPadding() - contentPadding.calculateBottomPadding()
            Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(contentPadding), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
                SearchDoor(stringResource(Res.string.browse_home_search), onSearch)
                NextPractice(shown.ofRoutine, shown.suggested, onOpen, onOpenLink)
                @Composable
                fun Group(title: StringResource, tiles: List<Tile>, room: Dp = Dp.Unspecified, alike: List<Tile> = tiles, row: Dp = Dp.Unspecified) {
                    GroupHeading(stringResource(title), Modifier.padding(top = Spacing.s))
                    SquareTiles(tiles, room, alike, row)
                }
                val grammar = GRAMMAR.map { it.toPractise(shown.totals, onOpen) }
                val phrases = PHRASES.map { it.toPractise(shown.totals, onOpen) }
                val listening = TodayTile.Listening.toPractise(shown.totals, onOpen)
                if (wide) {
                    // One group has more rows than the others, and the tiles of all of them are as tall.
                    val row = (height - ABOVE_THE_GROUPS) / (if (this@BoxWithConstraints.maxWidth >= FOUR_ACROSS) 4 else 6)
                    val hear = listOf(listening) + texts.map { it.toHear(onOpen) }
                    // With the page that compares the tenses, every row of this group is full too.
                    val compare = SearchPlace.CompareTenses.look
                    val rules = grammar + Tile(compare.icon, stringResource(compare.title), stringResource(Res.string.compare_tenses_line), french = true) { onOpen(compare.opens) }
                    val all = rules + phrases + hear
                    Group(Res.string.grammar_title, rules, alike = all, row = row)
                    Group(Res.string.practice_phrases, phrases, alike = all, row = row)
                    Group(Res.string.practice_listening, hear, alike = all, row = row)
                } else {
                    Group(Res.string.practice_all, grammar + phrases + listening, height - ABOVE_THE_TILES)
                }
            }
        }
    }
}

@Composable
private fun ReadingText.toHear(onOpen: (Any) -> Unit): Tile =
    Tile(Icons.AutoMirrored.Outlined.VolumeUp, fr(title), pluralStringResource(Res.plurals.interval_spoken_minutes, minutes, minutes), frenchName = true) { onOpen(ReadingRoute(id, listen = true)) }

/** The tile, with how much the learner has practised there once they have, and a few examples until then. */
@Composable
private fun TodayTile.toPractise(totals: ActivityTotals, onOpen: (Any) -> Unit): Tile {
    val look = place.look
    val right = when (this) {
        TodayTile.Gender -> totals.genderRight
        TodayTile.SmallWords -> totals.smallWordsRight
        TodayTile.WhichTense -> totals.whichTenseRight
        TodayTile.Conjugation -> totals.conjugationRight
        TodayTile.Expressions -> totals.expressionsRight
        TodayTile.Constructions -> totals.constructionsRight
        TodayTile.LinkingWords -> totals.linkingRight
        else -> 0
    }
    val rounds = when (this) {
        TodayTile.Mistakes -> totals.mistakeDrills
        TodayTile.SituationDrill -> totals.situationDrills
        else -> 0
    }
    val count = when {
        right > 0 -> pluralStringResource(Res.plurals.practice_count_answers, right, grouped(right))
        rounds > 0 -> pluralStringResource(Res.plurals.practice_count_rounds, rounds, grouped(rounds))
        else -> null
    }
    val examples = when (this) {
        TodayTile.Gender -> Res.string.practice_gender_examples
        TodayTile.SmallWords -> Res.string.practice_small_words_examples
        TodayTile.WhichTense -> Res.string.practice_which_tense_examples
        TodayTile.Conjugation -> Res.string.practice_conjugation_examples
        TodayTile.Mistakes -> Res.string.practice_mistakes_examples
        TodayTile.Expressions -> Res.string.practice_expressions_examples
        TodayTile.Constructions -> Res.string.practice_constructions_examples
        TodayTile.SituationDrill -> Res.string.practice_situations_examples
        TodayTile.Listening -> Res.string.practice_listening_examples
        else -> look.line
    }
    return Tile(look.icon, stringResource(title), count ?: examples?.let { stringResource(it) }, french = count == null && this != TodayTile.SituationDrill) { onOpen(look.opens) }
}

/** What a step of the routine is called here, as a lesson's practice is, and that the routine asks for it. */
@Composable
private fun plannedText(step: Step): Pair<String, String> {
    val kind = if (step is Step.ToDrill) step.drill.kind else (step as Step.ToActivity).step.kind
    val link = (step as? Step.ToDrill)?.drill?.let { practiceLinks(Practice(tenses = it.tenses.map(VerbTense::name), smallWords = it.words.map(WordChoice::toString), whichTense = it.groups.map { group -> group.id })).firstOrNull() }
    val left = if (step is Step.ToDrill) step.left else (step as Step.ToActivity).left
    return (link?.label ?: stringResource(kind.activity.title)) to
        listOfNotNull(stringResource(Res.string.practice_from_routine), left?.let { amountText(kind, it) }).joinToString(" · ")
}

/** About how high the search, the next practice, and the heading are, with the gaps under them. */
private val ABOVE_THE_TILES = 310.dp

/** About how wide the page is once four tiles stand side by side. */
private val FOUR_ACROSS = 940.dp

/** The height that isn't for tiles on a wide page, where there are three headings. */
private val ABOVE_THE_GROUPS = 360.dp

/**
 * The exercise that the routine asks for next today ([planned]), or else practice for the [lesson] finished last.
 * Before the first lesson it is a round of Le or la, as on Today.
 */
@Composable
private fun NextPractice(planned: Step?, lesson: Lesson?, onOpen: (Any) -> Unit, onOpenLink: (AppLink) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val link = lesson?.takeIf { planned == null }?.let { practiceLinks(it.practice).first() }
    val (title, line) = when {
        planned != null -> plannedText(planned)
        link != null && lesson != null -> link.label to stringResource(Res.string.practice_from_lesson, fr(lesson.title(frenchUi())))
        else -> stringResource(Res.string.gender_title) to stringResource(Res.string.gender_mode_round)
    }
    val say = @Composable { modifier: Modifier ->
        Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(Res.string.practice_next), style = MaterialTheme.typography.labelLarge)
            WholeText(
                title,
                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = LocalCardFont.current),
                modifier = Modifier.semantics { heading() },
            )
            Text(line, style = MaterialTheme.typography.bodyLarge)
        }
    }
    val start = @Composable {
        Button(
            onClick = { if (link == null) onOpen(planned?.route ?: Drill(RoutineKind.LeOuLa).route) else onOpenLink(link) },
            shapes = pressShapes(),
            modifier = Modifier.heightIn(min = 48.dp).widthIn(min = 104.dp).keepsScrollArrowOff(),
        ) { Text(stringResource(Res.string.trainer_start)) }
    }
    Surface(color = colors.primaryContainer, contentColor = colors.onPrimaryContainer, shape = MaterialTheme.shapes.large, border = panelOutline()) {
        if (LocalWideLayout.current) {
            Row(Modifier.fillMaxWidth().padding(Spacing.l), horizontalArrangement = Arrangement.spacedBy(Spacing.l), verticalAlignment = Alignment.CenterVertically) {
                say(Modifier.weight(1f))
                start()
            }
        } else {
            Column(Modifier.fillMaxWidth().padding(TitledMargins)) {
                say(Modifier)
                PanelButtons(Modifier.padding(top = Spacing.m)) { start() }
            }
        }
    }
}
