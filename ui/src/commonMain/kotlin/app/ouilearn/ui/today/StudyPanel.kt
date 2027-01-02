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

package app.ouilearn.ui.today

import androidx.compose.animation.core.Animatable
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.LastBaseline
import androidx.compose.ui.layout.layout
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import app.ouilearn.data.BackFromBreak
import app.ouilearn.data.Settings
import app.ouilearn.data.TodayProgress
import app.ouilearn.ui.browse.SlippingWord
import app.ouilearn.ui.components.EmphasizedDecelerateEasing
import app.ouilearn.ui.components.Panel
import app.ouilearn.ui.components.ProgressSaver
import app.ouilearn.ui.components.SideBySideOrStacked
import app.ouilearn.ui.components.WordAndMeaning
import app.ouilearn.ui.components.arrowsStartHere
import app.ouilearn.ui.components.bleed
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.grouped
import app.ouilearn.ui.components.headlineMargins
import app.ouilearn.ui.components.panelOutline
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.saidInFrench
import app.ouilearn.ui.platform.nowMillis
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.browse_slipping
import app.ouilearn.ui.res.celebrate_streak
import app.ouilearn.ui.res.interval_spoken_minutes
import app.ouilearn.ui.res.progress_practise
import app.ouilearn.ui.res.streak_days
import app.ouilearn.ui.res.study_wait_go
import app.ouilearn.ui.res.today_all_started
import app.ouilearn.ui.res.today_back_all
import app.ouilearn.ui.res.today_back_all_short
import app.ouilearn.ui.res.today_back_last
import app.ouilearn.ui.res.today_back_left
import app.ouilearn.ui.res.today_back_line
import app.ouilearn.ui.res.today_back_max
import app.ouilearn.ui.res.today_back_more
import app.ouilearn.ui.res.today_back_new
import app.ouilearn.ui.res.today_back_new_wait
import app.ouilearn.ui.res.today_back_start
import app.ouilearn.ui.res.today_back_study
import app.ouilearn.ui.res.today_back_title
import app.ouilearn.ui.res.today_back_today
import app.ouilearn.ui.res.today_back_tomorrow
import app.ouilearn.ui.res.today_back_yesterday
import app.ouilearn.ui.res.today_change
import app.ouilearn.ui.res.today_choose_more
import app.ouilearn.ui.res.today_count_of
import app.ouilearn.ui.res.today_done_cards
import app.ouilearn.ui.res.today_done_goal
import app.ouilearn.ui.res.today_done_title
import app.ouilearn.ui.res.today_first_line
import app.ouilearn.ui.res.today_first_note
import app.ouilearn.ui.res.today_first_title
import app.ouilearn.ui.res.today_first_waiting
import app.ouilearn.ui.res.today_goal_left
import app.ouilearn.ui.res.today_goal_more
import app.ouilearn.ui.res.today_goal_progress
import app.ouilearn.ui.res.today_goal_reached
import app.ouilearn.ui.res.today_goal_start
import app.ouilearn.ui.res.today_goal_title
import app.ouilearn.ui.res.today_held
import app.ouilearn.ui.res.today_keep_studying
import app.ouilearn.ui.res.today_learn_more
import app.ouilearn.ui.res.today_learn_new
import app.ouilearn.ui.res.today_left
import app.ouilearn.ui.res.today_loading_line
import app.ouilearn.ui.res.today_loading_title
import app.ouilearn.ui.res.today_max_line
import app.ouilearn.ui.res.today_max_title
import app.ouilearn.ui.res.today_minutes
import app.ouilearn.ui.res.today_nothing_title
import app.ouilearn.ui.res.today_paused_line
import app.ouilearn.ui.res.today_paused_title
import app.ouilearn.ui.res.today_ready
import app.ouilearn.ui.res.today_review_more
import app.ouilearn.ui.res.today_review_more_short
import app.ouilearn.ui.res.today_spread_left
import app.ouilearn.ui.res.today_spread_new
import app.ouilearn.ui.res.today_spread_stop
import app.ouilearn.ui.res.today_steps_later
import app.ouilearn.ui.res.today_steps_line
import app.ouilearn.ui.res.today_steps_note
import app.ouilearn.ui.res.today_steps_title
import app.ouilearn.ui.res.today_steps_waiting
import app.ouilearn.ui.res.today_streak
import app.ouilearn.ui.res.today_study_button
import app.ouilearn.ui.res.today_study_new
import app.ouilearn.ui.res.today_study_reviews
import app.ouilearn.ui.res.today_study_split
import app.ouilearn.ui.res.today_tomorrow
import app.ouilearn.ui.res.today_tomorrow_more
import app.ouilearn.ui.theme.ExampleStyle
import app.ouilearn.ui.theme.LocalAnimations
import app.ouilearn.ui.theme.LocalCardFont
import app.ouilearn.ui.theme.LocalHighContrast
import app.ouilearn.ui.theme.Spacing
import app.ouilearn.ui.theme.animMs
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Where the learner stands with the day's cards. Each has its own words and button in the study panel. */
enum class StudyState {
    /** The first start: the cards are being put in place. */
    Loading,

    /** Cards are ready, on the very first study day. */
    FirstWords,
    Ready,

    /** Cards are ready, and the day's goal is met already. */
    GoalReached,

    /** Cards are ready for a learner back from a break: as many as the daily goal, or all of them. */
    AfterBreak,

    /** Cards are ready for a learner who has the reviews of a break spread over several days: the day's part of them. */
    Spread,

    /** Reviews are ready, and new cards wait because there are more than the daily maximum. */
    Paused,

    /** The reviews of the day are done, and the daily maximum or a spread holds back more. */
    MaxReached,

    /** Nothing is ready, but cards in their first steps come back today. */
    StepsLeft,

    /** The day is done and there is no new card left to start. */
    NoneLeft,
    Done,
}

fun studyState(ui: StudyUi): StudyState {
    val today = ui.today
    return when {
        ui.loading -> StudyState.Loading
        today.dueReady + today.newAvailable > 0 -> when {
            today.back?.spread != null -> StudyState.Spread
            today.back != null -> StudyState.AfterBreak
            today.newPaused -> StudyState.Paused
            today.streak.goalMetToday -> StudyState.GoalReached
            ui.firstDays == 0 -> StudyState.FirstWords
            else -> StudyState.Ready
        }
        today.reviewsHeld > 0 -> StudyState.MaxReached
        today.waiting > 0 -> StudyState.StepsLeft
        today.newNoneLeft -> StudyState.NoneLeft
        else -> StudyState.Done
    }
}

/** What the buttons of the study panel do. */
class StudyActions(
    /** Studies everything ready today, or after a break as many cards as the daily goal. */
    val study: () -> Unit,
    /** Studies everything ready today, after a break too. */
    val studyAll: () -> Unit,
    /** Studies new cards alone: the day's, waiting ones too, or a few past them once those are done. */
    val studyNew: (more: Boolean) -> Unit,
    /** Goes through the cards in their first steps now, before they are due. */
    val studyAhead: () -> Unit,
    /** Opens a few cards past the day's limits. */
    val more: () -> Unit,
    /** Free practice of the words with these IDs. */
    val practise: (List<String>) -> Unit,
    /** Opens the page of the word with this ID. */
    val openWord: (String) -> Unit,
    /** Settings, at the daily limits. */
    val changeLimits: () -> Unit,
    /** Settings, at what to study. */
    val chooseWords: () -> Unit,
    /** Has all the reviews of a break ready again at once. */
    val stopSpread: (BackFromBreak) -> Unit,
)

/** What the study panel's main button starts from the keyboard with Enter, or null while there is nothing to study. */
internal fun StudyActions.onEnter(state: StudyState): (() -> Unit)? = when (state) {
    StudyState.FirstWords, StudyState.Ready, StudyState.GoalReached, StudyState.AfterBreak, StudyState.Spread, StudyState.Paused -> study
    else -> null
}

/**
 * Studying, first on Today: what is ready, the one filled button of the page, and the day's goal. Once
 * the day is done it turns into a quiet panel ([DonePanel]), with the words still [slipping] unless
 * the page lists them elsewhere. Beside another panel it fills the height it is given ([spread]). Its
 * buttons have [room] to stand side by side in. Without [note] it leaves out the words that a
 * first day can do without, and [tight] is for a phone with no height to spare.
 */
@Composable
internal fun StudyPanel(ui: StudyUi, state: StudyState, slipping: List<SlippingWord>, actions: StudyActions, modifier: Modifier = Modifier, spread: Boolean = false, inset: Dp = Spacing.l, room: Dp = 0.dp, note: Boolean = true, tight: Boolean = false) {
    if (state == StudyState.Done) {
        DonePanel(ui, slipping, actions, modifier, spread, inset)
        return
    }
    val today = ui.today
    val fresh = today.newAvailable
    val total = today.dueReady + fresh
    val held = today.reviewsHeld
    val fewMore = today.more().fresh
    // On a phone with no height to spare, more new words wait until these cards are done unless both buttons fit on a line.
    val learnsMore = stepsForGoal(state, today) && fewMore > 0 && (!tight || stepsWidth(today.waiting, fewMore) <= room)
    val colors = MaterialTheme.colorScheme
    Card(
        modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(colors.primaryContainer, colors.onPrimaryContainer),
        border = panelOutline(),
    ) {
        val fill = if (spread) Modifier.weight(1f) else Modifier
        // On a phone the gaps around the panel and under its title come first.
        val usual = if (LocalRoomToSpare.current.measured) Spacing.m else Spacing.l
        // The large title has more room of its own over its letters than the last line has under it.
        Column(fill.padding(headlineMargins(inset))) {
            when (state) {
                StudyState.Loading -> {
                    Heading(stringResource(Res.string.today_loading_title), stringResource(Res.string.today_loading_line))
                    Spacer(Modifier.height(Spacing.l))
                    LinearProgressIndicator(Modifier.fillMaxWidth().height(BAR), color = colors.primary, trackColor = trackColor())
                    return@Column
                }
                StudyState.FirstWords -> Heading(
                    stringResource(Res.string.today_first_title),
                    if (today.waiting > 0) pluralStringResource(Res.plurals.today_first_waiting, total, grouped(total), grouped(today.waiting))
                    else pluralStringResource(Res.plurals.today_first_line, total, grouped(total)),
                )
                StudyState.Ready -> Heading(pluralStringResource(Res.plurals.today_ready, total, grouped(total)), readyLine(ui))
                StudyState.GoalReached -> Heading(stringResource(Res.string.today_goal_title), pluralStringResource(Res.plurals.today_left, total, grouped(total)))
                StudyState.AfterBreak -> Heading(backTitle(today), backLine(today))
                StudyState.Spread -> Heading(pluralStringResource(Res.plurals.today_ready, total, grouped(total)), spreadLine(today))
                StudyState.Paused -> {
                    val most = ui.settings.maxReviewsPerDay
                    Heading(
                        pluralStringResource(Res.plurals.today_paused_title, total, grouped(total)),
                        pluralStringResource(Res.plurals.today_held, held, grouped(held)) + " " + pluralStringResource(Res.plurals.today_paused_line, most, grouped(most)),
                    )
                }
                StudyState.MaxReached -> {
                    val most = ui.settings.maxReviewsPerDay
                    if (today.back?.spread != null) Heading(stringResource(Res.string.today_done_title), spreadLine(today))
                    else Heading(
                        if (most > 0) pluralStringResource(Res.plurals.today_max_title, most, grouped(most)) else stringResource(Res.string.today_done_title),
                        stringResource(Res.string.today_max_line) + " " + pluralStringResource(Res.plurals.today_held, held, grouped(held)),
                    )
                }
                StudyState.StepsLeft -> Heading(stepsTitle(today), stringResource(Res.string.today_steps_line).takeIf { !tight })
                StudyState.NoneLeft, StudyState.Done -> Heading(
                    stringResource(Res.string.today_done_title),
                    listOfNotNull(
                        stringResource(Res.string.today_all_started),
                        ui.tomorrow.takeIf { it > 0 }?.let { pluralStringResource(Res.plurals.today_back_tomorrow, it, grouped(it)) },
                    ).joinToString(" "),
                )
            }
            if (spread) Spacer(Modifier.weight(1f).heightIn(min = Spacing.l)) else Gap(Spacing.m, usual, PANEL_GAP)
            if (state == StudyState.AfterBreak && today.dueNow + fresh > today.offered.cards) BackButtons(today, actions, room)
            else SideBySideOrStacked(Modifier.fillMaxWidth(), lead = true) {
                MainButton(state, today, actions)
                newCards(state, today)?.let { NewButton(it, actions) }
                if (learnsMore) LearnMore(fewMore, actions)
            }
            Gap(Spacing.m, usual, PANEL_GAP)
            GoalMeter(ui.settings, today, counted = state == StudyState.GoalReached)
            when (state) {
                StudyState.FirstWords -> if (note) Note(stringResource(Res.string.today_first_note))
                StudyState.AfterBreak -> backNote(ui)?.let { Note(it) }
                StudyState.StepsLeft -> if (!tight && !today.more().none && !stepsForGoal(state, today)) Note(stringResource(Res.string.today_steps_note))
                StudyState.MaxReached -> if (today.waiting > 0) Note(pluralStringResource(Res.plurals.today_steps_waiting, today.waiting, today.waiting))
                StudyState.Paused -> PanelLink(stringResource(Res.string.today_change), actions.changeLimits)
                else -> Unit
            }
            today.back?.takeIf { it.spread != null }?.let { back -> PanelLink(stringResource(Res.string.today_spread_stop)) { actions.stopSpread(back) } }
        }
    }
}

/** A choice about the day's cards, under everything else in the panel. */
@Composable
private fun PanelLink(label: String, onClick: () -> Unit) = TextButton(
    onClick = onClick,
    shapes = pressShapes(),
    contentPadding = PaddingValues(horizontal = Spacing.s),
    // The words stand level with the rest of the panel, and the press shows around them.
    modifier = Modifier.padding(top = Spacing.xs).offset(x = -Spacing.s).endsWithItsWords(MaterialTheme.typography.labelLarge.lineHeight).heightIn(min = 48.dp),
    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.primary),
) { Text(label) }

/** Lets the height a button has under its words, in lines of [line], reach into the margin there. Otherwise the panel would look deeper at its foot. */
private fun Modifier.endsWithItsWords(line: TextUnit): Modifier = layout { measurable, constraints ->
    val button = measurable.measure(constraints)
    val words = button[LastBaseline] - button[FirstBaseline] + line.roundToPx()
    layout(button.width, button.height - ((button.height - words) / 2).coerceAtLeast(0)) { button.place(0, 0) }
}

/** The reviews that a spread keeps for other days, about how many days they take, and that new words wait as long, unless a few are back already. */
@Composable
private fun spreadLine(today: TodayProgress): String {
    val days = today.back?.spread?.days ?: 0
    val left = pluralStringResource(Res.plurals.today_spread_left, days, days, grouped(today.reviewsHeld))
    return if (today.newPaused) left + " " + stringResource(Res.string.today_spread_new) else left
}

/** New cards to study alone: how [many], and whether they are [more] than the day has. */
internal data class NewCards(val many: Int, val more: Boolean)

/**
 * What the button beside Study starts, or null where it has no place: the very first day has one thing
 * to do, without reviews Study itself is the new cards, and a panel with a few more to offer says so
 * in its own button. Where that offers reviews past the daily maximum, new cards still get theirs.
 */
internal fun newCards(state: StudyState, today: TodayProgress): NewCards? = when {
    state !in WITH_NEW || today.dueReady == 0 && state != StudyState.MaxReached -> null
    today.newAlone > 0 -> NewCards(today.newAlone, more = false)
    today.newMore > 0 -> NewCards(today.newMore, more = true)
    else -> null
}

private val WITH_NEW = setOf(StudyState.Ready, StudyState.GoalReached, StudyState.AfterBreak, StudyState.Spread, StudyState.Paused, StudyState.MaxReached)

/**
 * Whether the cards in their first steps can still count for the day's goal, which the day's new cards alone may not
 * reach. They come before more new ones then, as on the page a session waits on.
 */
internal fun stepsForGoal(state: StudyState, today: TodayProgress): Boolean = state == StudyState.StepsLeft && !today.streak.goalMetToday

/** The room that **Study them now** and **Learn 5 more** need side by side. */
@Composable
private fun stepsWidth(waiting: Int, fresh: Int): Dp =
    buttonWidth(pluralStringResource(Res.plurals.study_wait_go, waiting), icon = true) + Spacing.s +
        buttonWidth(pluralStringResource(Res.plurals.today_learn_more, fresh, grouped(fresh)), icon = true)

@Composable
private fun LearnMore(fresh: Int, actions: StudyActions) =
    PaleButton(Icons.Outlined.Add, pluralStringResource(Res.plurals.today_learn_more, fresh, grouped(fresh)), actions.more)

@Composable
private fun NewButton(cards: NewCards, actions: StudyActions, modifier: Modifier = Modifier) {
    val said = pluralStringResource(Res.plurals.today_learn_new, cards.many, grouped(cards.many))
    PaleButton(
        Icons.Outlined.Add.takeIf { cards.more },
        pluralStringResource(Res.plurals.today_study_new, cards.many, grouped(cards.many)),
        { actions.studyNew(cards.more) },
        modifier,
        said = said,
    )
}

/**
 * As many cards as the daily goal, everything the day has, or new cards alone. They share a line where
 * they fit in [room]. Elsewhere the first has a line to itself and the others go under it.
 */
@Composable
private fun BackButtons(today: TodayProgress, actions: StudyActions, room: Dp) {
    val everything = today.dueNow + today.newAvailable
    val all = pluralStringResource(if (today.reviewsHeld > 0) Res.plurals.today_back_study else Res.plurals.today_back_all, everything, grouped(everything))
    val short = stringResource(Res.string.today_back_all_short)
    val fresh = newCards(StudyState.AfterBreak, today)
    val start = buttonWidth(studyLabel(StudyState.AfterBreak, today), icon = true)
    val whole = buttonWidth(all)
    val new = fresh?.let { buttonWidth(pluralStringResource(Res.plurals.today_study_new, it.many, grouped(it.many)), icon = it.more) }
    val oneLine = start + whole + Spacing.s + (new?.plus(Spacing.s) ?: 0.dp) <= room
    val underneath: @Composable () -> Unit = {
        // The number gives way first where the two don't fit side by side. The title has it too.
        val label = if (new != null && whole + Spacing.s + new > room && buttonWidth(short) + Spacing.s + new <= room && today.reviewsHeld == 0) short else all
        PaleButton(null, label, actions.studyAll)
        fresh?.let { NewButton(it, actions) }
    }
    if (oneLine) {
        SideBySideOrStacked(Modifier.fillMaxWidth(), uneven = true) {
            MainButton(StudyState.AfterBreak, today, actions)
            underneath()
        }
    } else {
        MainButton(StudyState.AfterBreak, today, actions)
        Spacer(Modifier.height(Spacing.s))
        SideBySideOrStacked(Modifier.fillMaxWidth(), uneven = true, content = underneath)
    }
}

/** How wide a button of the panel is with [label] on one line. */
@Composable
private fun buttonWidth(label: String, icon: Boolean = false): Dp {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelLarge
    val density = LocalDensity.current
    val text = remember(label, style, density) { with(density) { measurer.measure(label, style, maxLines = 1, softWrap = false).size.width.toDp() } }
    // The button's own sides, the icon with its gap, and a rounded pixel.
    return text + Spacing.xl * 2 + (if (icon) 20.dp + Spacing.s else 0.dp) + 1.dp
}

@Composable
private fun backTitle(today: TodayProgress): String {
    if (today.back?.away == true) return stringResource(Res.string.today_back_title)
    val left = today.dueNow + today.reviewsHeld + today.newAvailable
    return pluralStringResource(Res.plurals.today_back_left, left, grouped(left))
}

/** On the first day back what came due meanwhile, and from the first answer on what the learner has done of it. */
@Composable
private fun backLine(today: TodayProgress): String {
    val left = today.dueNow + today.reviewsHeld
    val before = today.back?.lastStudied
    val (text, count) = when {
        today.back?.away == true -> Res.plurals.today_back_line to left
        today.reviewedToday > 0 || before == null -> Res.plurals.today_back_today to today.reviewedToday
        else -> (if (before.daysAgo == 1) Res.plurals.today_back_yesterday else Res.plurals.today_back_last) to before.cards
    }
    return pluralStringResource(text, count, grouped(count))
}

/** What keeps cards back after a break, the daily maximum or the wait for new words, or how many of the cards are new. */
@Composable
private fun backNote(ui: StudyUi): String? {
    val today = ui.today
    val most = ui.settings.maxReviewsPerDay
    val goal = ui.settings.dailyGoal
    return listOfNotNull(
        pluralStringResource(Res.plurals.today_back_max, most, grouped(most)).takeIf { today.reviewsHeld > 0 },
        when {
            // The line above counts the reviews that came due, and the button the new cards too.
            !today.newPaused -> today.newAvailable.takeIf { it > 0 && today.back?.away == true }?.let {
                pluralStringResource(Res.plurals.today_back_new, it, grouped(it), grouped(today.dueNow + it))
            }
            ui.settings.newWaitAfterBreak == true -> pluralStringResource(Res.plurals.today_back_new_wait, goal, grouped(goal))
            // They wait for the maximum's sake alone, as at any other time.
            else -> pluralStringResource(Res.plurals.today_paused_line, most, grouped(most))
        },
    ).ifEmpty { null }?.joinToString(" ")
}

/** What is ready and, once the app knows the learner's pace, about how long it takes: "41 to review and 11 new · about 10 minutes". */
@Composable
private fun readyLine(ui: StudyUi): String {
    val due = ui.today.dueReady
    val fresh = ui.today.newAvailable
    val split = when {
        due > 0 && fresh > 0 -> pluralStringResource(Res.plurals.today_study_split, fresh, grouped(due), grouped(fresh))
        due > 0 -> pluralStringResource(Res.plurals.today_study_reviews, due, grouped(due))
        else -> pluralStringResource(Res.plurals.today_study_new, fresh, grouped(fresh))
    }
    val minutes = ui.pace?.minutes(due, fresh) ?: return split
    return split + " · " + pluralStringResource(Res.plurals.today_minutes, minutes, grouped(minutes))
}

/** When the next cards in their first steps come back, counted down while the page is open. */
@Composable
private fun stepsTitle(today: TodayProgress): String {
    var now by remember { mutableLongStateOf(nowMillis()) }
    LaunchedEffect(today.nextStepAt) {
        while (true) {
            now = nowMillis()
            delay(CLOCK_MS)
        }
    }
    val waiting = today.waiting
    val minutes = (((today.nextStepAt ?: now) - now + 59_999) / 60_000).coerceAtLeast(1)
    return if (minutes > SOON) {
        pluralStringResource(Res.plurals.today_steps_later, waiting, waiting)
    } else {
        pluralStringResource(Res.plurals.today_steps_title, waiting, waiting, pluralStringResource(Res.plurals.interval_spoken_minutes, minutes.toInt(), minutes.toInt()))
    }
}

private const val CLOCK_MS = 10_000L

/** Up to this many minutes ahead, the panel says how many. */
private const val SOON = 90

@Composable
private fun Heading(title: String, line: String?) {
    Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
    if (line != null) {
        if (LocalRoomToSpare.current.measured) Gap(0.dp, TITLE_GAP, Spacing.xs)
        Text(line, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun Note(text: String) = Text(text, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = Spacing.m))

/**
 * The panel's button. It is filled while cards are ready, and pale once it only offers more: a few cards
 * past the day's limits, or the choice of what to study.
 */
@Composable
private fun MainButton(state: StudyState, today: TodayProgress, actions: StudyActions, modifier: Modifier = Modifier) {
    val more = today.more()
    when {
        actions.onEnter(state) != null ->
            Button(onClick = actions.study, shapes = pressShapes(), modifier = modifier.arrowsStartHere().fillMaxWidth().heightIn(min = 52.dp)) {
                ButtonText(Icons.Outlined.PlayArrow, studyLabel(state, today))
            }
        stepsForGoal(state, today) -> PaleButton(Icons.Outlined.PlayArrow, pluralStringResource(Res.plurals.study_wait_go, today.waiting), actions.studyAhead)
        state == StudyState.NoneLeft -> PaleButton(Icons.Outlined.Add, stringResource(Res.string.today_choose_more), actions.chooseWords)
        // The title above has just counted reviews, so the button can leave the word out. A screen reader says it.
        more.reviews > 0 -> PaleButton(
            Icons.Outlined.Add,
            pluralStringResource(Res.plurals.today_review_more_short, more.reviews, grouped(more.reviews)),
            actions.more,
            said = pluralStringResource(Res.plurals.today_review_more, more.reviews, grouped(more.reviews)),
        )
        more.fresh > 0 -> LearnMore(more.fresh, actions)
        // Nothing more to offer: the session itself says when the cards are back, and can bring them forward.
        else -> PaleButton(Icons.Outlined.PlayArrow, stringResource(Res.string.today_study_button), actions.study)
    }
}

@Composable
private fun studyLabel(state: StudyState, today: TodayProgress): String = when (state) {
    StudyState.GoalReached -> stringResource(Res.string.today_keep_studying)
    StudyState.AfterBreak -> {
        val cards = today.offered.cards
        val label = when {
            today.back?.away == true -> Res.plurals.today_back_start
            today.reviewedToday > 0 -> Res.plurals.today_back_more
            else -> Res.plurals.today_back_study
        }
        pluralStringResource(label, cards, grouped(cards))
    }
    else -> stringResource(Res.string.today_study_button)
}

@Composable
private fun PaleButton(icon: ImageVector?, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, said: String? = null) {
    val colors = MaterialTheme.colorScheme
    FilledTonalButton(
        onClick = onClick,
        shapes = pressShapes(),
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = colors.primary.copy(alpha = 0.12f).compositeOver(colors.primaryContainer),
            contentColor = colors.onPrimaryContainer,
        ),
        border = panelOutline(),
        modifier = modifier.fillMaxWidth().heightIn(min = 52.dp).then(if (said != null) Modifier.semantics { contentDescription = said } else Modifier),
    ) { ButtonText(icon, label, if (said != null) Modifier.clearAndSetSemantics {} else Modifier) }
}

@Composable
private fun ButtonText(icon: ImageVector?, label: String, modifier: Modifier = Modifier) {
    if (icon != null) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(Spacing.s))
    }
    Text(label, modifier, textAlign = TextAlign.Center)
}

private val BAR = 6.dp

/** The most room around the buttons of the panel. */
private val PANEL_GAP = 20.dp

/** Under the title on a phone with a little room. */
private val TITLE_GAP = 3.dp

@Composable
private fun trackColor() = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f).compositeOver(MaterialTheme.colorScheme.primaryContainer)

/** The day's goal as a line and a bar, with the streak it keeps. [counted] says how many of how many. */
@Composable
private fun ColumnScope.GoalMeter(settings: Settings, today: TodayProgress, counted: Boolean) {
    val goal = settings.dailyGoal.coerceAtLeast(1)
    val target = (today.reviewedToday.toFloat() / goal).coerceIn(0f, 1f)
    // The bar fills from empty the first time the screen shows, and from where it was after a
    // study session, so the progress just made is visible.
    val animate = LocalAnimations.current
    val progress = rememberSaveable(saver = ProgressSaver) { Animatable(0f) }
    val fillMs = animMs(800)
    LaunchedEffect(target, animate) {
        if (animate) progress.animateTo(target, tween(fillMs, easing = EmphasizedDecelerateEasing)) else progress.snapTo(target)
    }
    val left = (goal - today.reviewedToday).coerceAtLeast(1)
    val line = when {
        counted -> stringResource(Res.string.today_count_of, grouped(minOf(today.reviewedToday, goal)), grouped(goal))
        today.streak.goalMetToday -> stringResource(Res.string.today_goal_reached)
        today.reviewedToday == 0 -> pluralStringResource(Res.plurals.today_goal_start, left, grouped(left))
        else -> pluralStringResource(Res.plurals.today_goal_more, left, grouped(left))
    }
    val streak = today.streak.current
    val streakSaid = pluralStringResource(Res.plurals.streak_days, streak, grouped(streak))
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s), verticalAlignment = Alignment.CenterVertically) {
        Text(line, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        if (streak > 0) {
            Row(Modifier.clearAndSetSemantics { contentDescription = streakSaid }, verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.LocalFireDepartment, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(Spacing.xs))
                Text(pluralStringResource(Res.plurals.today_streak, streak, grouped(streak)), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
    Spacer(Modifier.height(Spacing.s))
    val reviewed = pluralStringResource(Res.plurals.today_goal_progress, goal, grouped(today.reviewedToday), grouped(goal))
    val outline = if (LocalHighContrast.current) Modifier.border(1.dp, MaterialTheme.colorScheme.onPrimaryContainer, CircleShape) else Modifier
    LinearProgressIndicator(
        progress = { if (animate) progress.value else target },
        modifier = Modifier.fillMaxWidth().height(BAR).then(outline).semantics { contentDescription = reviewed },
        color = MaterialTheme.colorScheme.primary,
        trackColor = trackColor(),
        strokeCap = StrokeCap.Round,
        gapSize = 0.dp,
        drawStopIndicator = {},
    )
}

/** The day's cards are done. The day isn't over for that: the words that slip and a few new ones stay on offer, at the foot where the panel is [spread]. */
@Composable
private fun DonePanel(ui: StudyUi, slipping: List<SlippingWord>, actions: StudyActions, modifier: Modifier, spread: Boolean, inset: Dp) {
    val today = ui.today
    val done = today.reviewedToday
    val streak = today.streak
    val fresh = today.more().fresh
    Panel(modifier.fillMaxWidth()) {
        Column((if (spread) Modifier.weight(1f) else Modifier).padding(headlineMargins(inset)), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
            val tomorrow = @Composable {
                if (ui.tomorrow > 0) {
                    Text(
                        pluralStringResource(if (fresh > 0) Res.plurals.today_tomorrow_more else Res.plurals.today_tomorrow, ui.tomorrow, grouped(ui.tomorrow)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
                Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(32.dp))
                Column {
                    Text(
                        stringResource(if (done > 0) Res.string.today_done_title else Res.string.today_nothing_title),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.semantics { heading() },
                    )
                    val line = listOfNotNull(
                        if (done > 0) pluralStringResource(Res.plurals.today_done_cards, done, grouped(done)) else null,
                        if (streak.goalMetToday) stringResource(Res.string.today_done_goal) else null,
                        if (streak.current > 0) pluralStringResource(Res.plurals.celebrate_streak, streak.current, grouped(streak.current)) else null,
                    )
                    if (line.isNotEmpty()) Text(line.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    // The cards can run out before the goal is met, and then the streak still needs a few more.
                    if (!streak.goalMetToday && fresh > 0) {
                        val left = (ui.settings.dailyGoal - done).coerceAtLeast(1)
                        Text(pluralStringResource(Res.plurals.today_goal_left, left, grouped(left)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (slipping.isNotEmpty()) {
                Column {
                    Text(stringResource(Res.string.browse_slipping), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    WordRows(slipping, actions.openWord)
                }
            }
            if (spread) {
                tomorrow()
                Spacer(Modifier.weight(1f))
            }
            if (slipping.isNotEmpty() || fresh > 0) {
                SideBySideOrStacked(Modifier.fillMaxWidth()) {
                    if (slipping.isNotEmpty()) PractiseButton(slipping, actions.practise)
                    if (fresh > 0) {
                        QuietButton(pluralStringResource(Res.plurals.today_learn_more, fresh, grouped(fresh)), actions.more)
                    }
                }
            }
            if (!spread) tomorrow()
        }
    }
}

/** [words], French on the left and English on the right. [spread] shares out the height given. */
@Composable
private fun WordRows(words: List<SlippingWord>, onOpen: (String) -> Unit, modifier: Modifier = Modifier, spread: Boolean = false) {
    Column(modifier) {
        words.forEachIndexed { i, word ->
            if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            WordRow(word, onOpen, if (spread) Modifier.weight(1f) else Modifier)
        }
    }
}

/** Read as one, and opens the word's page. */
@Composable
private fun WordRow(word: SlippingWord, onOpen: (String) -> Unit, modifier: Modifier) {
    WordAndMeaning(
        word = { Text(saidInFrench(fr(word.term)), style = ExampleStyle.copy(fontFamily = LocalCardFont.current), modifier = Modifier.padding(vertical = Spacing.xs)) },
        meaning = {
            Text(
                en(word.meaning),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
                modifier = Modifier.padding(vertical = Spacing.xs),
            )
        },
        modifier = modifier.fillMaxWidth().bleed(Spacing.s).clickable(role = Role.Button) { onOpen(word.id) }.heightIn(min = 48.dp).padding(horizontal = Spacing.s),
    )
}

@Composable
internal fun PractiseButton(words: List<SlippingWord>, onPractise: (List<String>) -> Unit, modifier: Modifier = Modifier) =
    QuietButton(pluralStringResource(Res.plurals.progress_practise, words.size, words.size), { onPractise(words.map { it.id }) }, modifier)

@Composable
private fun QuietButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    FilledTonalButton(onClick = onClick, shapes = pressShapes(), border = panelOutline(), modifier = modifier.heightIn(min = 48.dp)) {
        Text(label, textAlign = TextAlign.Center)
    }
}

/**
 * The words still slipping in a panel of their own, on a wide window. [columns] puts them side by side,
 * with the button by the title; otherwise the panel fills the height it is given, its button at the bottom.
 */
@Composable
internal fun SlippingPanel(words: List<SlippingWord>, columns: Boolean, onPractise: (List<String>) -> Unit, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
    Panel(modifier.fillMaxWidth()) {
        Column((if (columns) Modifier else Modifier.weight(1f)).padding(Spacing.l)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(Res.string.browse_slipping), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f).semantics { heading() })
                if (columns) PractiseButton(words, onPractise)
            }
            if (columns) {
                SideBySide(words, onOpen, Modifier.padding(top = Spacing.s))
            } else {
                WordRows(words, onOpen, Modifier.weight(1f).padding(top = Spacing.xs, bottom = Spacing.s), spread = true)
                PractiseButton(words, onPractise, Modifier.fillMaxWidth())
            }
        }
    }
}

/** The [words] the learner has so far in the first days, or on the very first day expressions to read, under [title]. [columns] puts them side by side. */
@Composable
internal fun FirstWordsPanel(title: String, words: List<SlippingWord>, columns: Boolean, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
    Panel(modifier.fillMaxWidth()) {
        // The rows have room of their own above and below their words.
        Column(Modifier.padding(start = Spacing.l, top = Spacing.l, end = Spacing.l, bottom = Spacing.s)) {
            Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
            if (columns && words.size > 1) SideBySide(words, onOpen) else WordRows(words, onOpen)
        }
    }
}

/** [words] in two columns, read across. The two of a pair are as tall as each other, so that the lines under them meet. */
@Composable
private fun SideBySide(words: List<SlippingWord>, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier) {
        words.chunked(2).forEachIndexed { i, pair ->
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Spacing.xxl)) {
                pair.forEach { word ->
                    Column(Modifier.weight(1f)) {
                        if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        WordRow(word, onOpen, Modifier.weight(1f))
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}
