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

package app.ouilearn.ui.study

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.lessons.Lesson
import app.ouilearn.core.lessons.NextStep
import app.ouilearn.data.BackFromBreak
import app.ouilearn.data.Extra
import app.ouilearn.data.Pitfall
import app.ouilearn.data.StudyMode
import app.ouilearn.data.SuggestedText
import app.ouilearn.data.TodayProgress
import app.ouilearn.data.db.Direction
import app.ouilearn.ui.components.AppLink
import app.ouilearn.ui.components.Confetti
import app.ouilearn.ui.components.EndButton
import app.ouilearn.ui.components.EndLinks
import app.ouilearn.ui.components.EndPage
import app.ouilearn.ui.components.EndTitle
import app.ouilearn.ui.components.LinkKind
import app.ouilearn.ui.components.LookOut
import app.ouilearn.ui.components.PageRow
import app.ouilearn.ui.components.Panel
import app.ouilearn.ui.components.ReviewItem
import app.ouilearn.ui.components.WordBlock
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.balancedLines
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.entrance
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.grouped
import app.ouilearn.ui.components.listedFor
import app.ouilearn.ui.components.rememberEntrance
import app.ouilearn.ui.components.rememberHaptics
import app.ouilearn.ui.components.springProgress
import app.ouilearn.ui.components.studyToday
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.platform.nowMillis
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_done
import app.ouilearn.ui.res.celebrate_goal
import app.ouilearn.ui.res.celebrate_more
import app.ouilearn.ui.res.celebrate_record
import app.ouilearn.ui.res.celebrate_streak
import app.ouilearn.ui.res.lesson_next_short
import app.ouilearn.ui.res.section_mixed_up
import app.ouilearn.ui.res.study_batch_done
import app.ouilearn.ui.res.study_batch_rest
import app.ouilearn.ui.res.study_done_body
import app.ouilearn.ui.res.study_done_met
import app.ouilearn.ui.res.study_done_mistake
import app.ouilearn.ui.res.study_done_new
import app.ouilearn.ui.res.study_done_reviews
import app.ouilearn.ui.res.study_done_slipping
import app.ouilearn.ui.res.study_done_turned
import app.ouilearn.ui.res.study_done_title
import app.ouilearn.ui.res.study_done_today
import app.ouilearn.ui.res.study_more_new
import app.ouilearn.ui.res.study_more_new_note
import app.ouilearn.ui.res.study_more_reviews
import app.ouilearn.ui.res.study_more_reviews_note
import app.ouilearn.ui.res.study_more_spread_note
import app.ouilearn.ui.res.study_next_new
import app.ouilearn.ui.res.study_next_reviews
import app.ouilearn.ui.res.study_nothing_due
import app.ouilearn.ui.res.study_practice_done_body
import app.ouilearn.ui.res.study_practice_empty
import app.ouilearn.ui.res.study_practise_direction
import app.ouilearn.ui.res.study_practise_direction_empty
import app.ouilearn.ui.res.study_practise_slipped
import app.ouilearn.ui.res.study_practise_slipped_note
import app.ouilearn.ui.res.study_text_words
import app.ouilearn.ui.res.study_wait_body
import app.ouilearn.ui.res.study_wait_break
import app.ouilearn.ui.res.study_wait_go
import app.ouilearn.ui.res.study_wait_later
import app.ouilearn.ui.res.study_wait_title
import app.ouilearn.ui.res.today_back_more
import app.ouilearn.ui.res.today_goal_left
import app.ouilearn.ui.res.today_goal_met
import app.ouilearn.ui.res.today_goal_progress
import app.ouilearn.ui.routine.activity
import app.ouilearn.ui.theme.LocalAnimations
import app.ouilearn.ui.theme.Spacing
import app.ouilearn.ui.theme.animSpring
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The day's goal is reached. With cards still [left] in the session, it also says that stopping
 * here or going on are both fine. The end screens have [GoalPanel] instead.
 */
@Composable
internal fun CelebrationBanner(c: Celebration, left: Int, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    LaunchedEffect(c) {
        delay(if (left > 0) 6_000 else 4_000)
        onDismiss()
    }
    Surface(
        onClick = onDismiss,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shape = MaterialTheme.shapes.large,
        shadowElevation = 4.dp,
        modifier = modifier.padding(16.dp).semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(Res.string.celebrate_goal), style = MaterialTheme.typography.titleMedium)
            if (c.streak > 1) {
                Text(
                    if (c.record) stringResource(Res.string.celebrate_record) + " · " + pluralStringResource(Res.plurals.celebrate_streak, c.streak, grouped(c.streak))
                    else pluralStringResource(Res.plurals.celebrate_streak, c.streak, grouped(c.streak)),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (left > 0) {
                Text(
                    pluralStringResource(Res.plurals.celebrate_more, left, left),
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/**
 * What an end screen offers besides stopping: the rest of the day's cards when the session took
 * only a part ([next]), or cards past the day's limits ([extra]). Those join this session, unless
 * they belong in another one ([extraIn]). [spread] says that the reviews among them were left for another
 * day by the learner's word. After a break it is the next [batch] instead.
 */
internal data class Onward(val next: Pair<StudyMode, Int>? = null, val extra: Extra = Extra(), val extraIn: StudyMode? = null, val batch: Batch? = null, val spread: Boolean = false)

/** The next [cards] of the day's own, and how many of those are [left] in all: more than the next ones only after a break. */
internal data class Batch(val cards: Int, val left: Int)

/** Whether the app offers as many cards as the daily goal at a time, as after a break whose reviews aren't spread. */
private val BackFromBreak?.inBatches: Boolean get() = this != null && spread == null

/** Whether nothing of the day's own queue has been answered yet: at the end of a session of everything, a new study day has begun. */
internal fun TodayProgress.untouched(mode: StudyMode): Boolean = mode == StudyMode.All && reviewedToday == 0 && dueReady + newAvailable > 0

/**
 * How many of the day's cards are there for a [mode] session that has done all of its own. That happens when
 * the reviews held back are done and the paused new cards return, when a word marked **I know it** leaves
 * its place to another, or when a new study day has begun since. After a break the day has its own rules,
 * unless its reviews are spread.
 * A session that waits for its cards in a learning step ([waiting]) shows those itself once they are ready.
 */
internal fun TodayProgress.restOfDay(mode: StudyMode, waiting: Boolean = false): Int = when {
    back.inBatches || mode == StudyMode.ReviewsOnly -> 0
    mode == StudyMode.NewOnly -> if (dueReady > 0) 0 else newAlone
    else -> newAvailable + if (waiting) 0 else dueReady
}

/**
 * [inBatches] is for a session that began after a break. It goes on with all that is left once the break
 * is over, as does any other that has done its own cards while the day still has some. New cards studied
 * alone after a break lead to such a session, and not to hundreds of reviews.
 */
internal fun onwardFrom(mode: StudyMode, today: TodayProgress, noMore: Boolean, inBatches: Boolean = false, dailyGoal: Int = 1, waiting: Boolean = false): Onward {
    val ready = today.dueReady + today.newAvailable
    if ((inBatches || today.untouched(mode)) && ready > 0 && !noMore) {
        val back = today.back.inBatches
        return Onward(batch = Batch(if (back) minOf(ready, dailyGoal.coerceAtLeast(1)) else ready, left = if (back) today.dueNow + today.reviewsHeld + today.newAvailable else ready))
    }
    val rest = today.restOfDay(mode, waiting)
    if (rest > 0 && !noMore) return Onward(batch = Batch(rest, left = rest))
    if (mode == StudyMode.NewOnly && today.back.inBatches && today.dueReady > 0 && !noMore) {
        return Onward(batch = Batch(minOf(ready, dailyGoal.coerceAtLeast(1)), today.dueNow + today.reviewsHeld + today.newAvailable), extraIn = StudyMode.All)
    }
    val next = when (mode) {
        // The whole queue rather than new cards only, so the cards in their steps come back in it.
        StudyMode.ReviewsOnly -> today.newAvailable.takeIf { it > 0 }?.let { StudyMode.All to it }
        StudyMode.NewOnly -> today.dueReady.takeIf { it > 0 }?.let { StudyMode.ReviewsOnly to it }
        StudyMode.All -> null
    }
    if (next != null || noMore) return Onward(next)
    val here = today.more(mode)
    val spread = today.back?.spread != null
    if (!here.none) return Onward(extra = here, spread = spread)
    if (mode == StudyMode.ReviewsOnly) {
        val all = today.more(StudyMode.All)
        if (!all.none) return Onward(extra = all, extraIn = StudyMode.All, spread = spread)
    }
    return Onward()
}

/**
 * What follows a session in one direction, or practice of one, in a session of everything: the day's other cards,
 * or once those are done, some past the day's limits. After a break the first are as many as the daily goal at a time.
 * A session of reviews or of new cards alone leads to the others of those first, and then on as it does in both directions.
 */
internal fun onwardFromDirection(today: TodayProgress, dailyGoal: Int, mode: StudyMode = StudyMode.All): Onward {
    if (mode != StudyMode.All) {
        val same = if (mode == StudyMode.ReviewsOnly) today.dueReady else today.newAlone
        if (same > 0) return Onward(batch = Batch(same, left = same), extraIn = mode)
        return onwardFrom(mode, today, noMore = false, dailyGoal = dailyGoal).let { if (it.batch == null && it.extra.none) it else it.copy(extraIn = it.extraIn ?: mode) }
    }
    val ready = today.dueReady + today.newAvailable
    if (ready <= 0) return today.more().let { if (it.none) Onward() else Onward(extra = it, extraIn = StudyMode.All, spread = today.back?.spread != null) }
    val back = today.back.inBatches
    return Onward(
        batch = Batch(if (back) minOf(ready, dailyGoal.coerceAtLeast(1)) else ready, left = if (back) today.dueNow + today.reviewsHeld + today.newAvailable else ready),
        extraIn = StudyMode.All,
    )
}

/**
 * The day's goal on an end screen, as Today's panel shows it: reached, with the streak, or how many
 * cards it still takes, over the same bar.
 */
@Composable
private fun GoalPanel(today: TodayProgress, dailyGoal: Int, modifier: Modifier = Modifier) {
    val goal = dailyGoal.coerceAtLeast(1)
    val met = today.streak.goalMetToday
    val streak = today.streak.current
    val text = when {
        met && streak > 1 -> stringResource(Res.string.today_goal_met) + " · " + pluralStringResource(Res.plurals.celebrate_streak, streak, grouped(streak))
        met -> stringResource(Res.string.today_goal_met)
        else -> (goal - today.reviewedToday).coerceAtLeast(1).let { pluralStringResource(Res.plurals.today_goal_left, it, grouped(it)) }
    }
    val reviewed = pluralStringResource(Res.plurals.today_goal_progress, goal, grouped(today.reviewedToday), grouped(goal))
    Panel(modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = Spacing.l, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Outlined.LocalFireDepartment,
                    contentDescription = null,
                    tint = if (met) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(Spacing.s))
                // Announced, as the banner is during a session.
                Text(text, style = MaterialTheme.typography.titleSmall, modifier = if (met) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier)
            }
            LinearProgressIndicator(
                progress = springProgress(today.reviewedToday.toFloat() / goal),
                modifier = Modifier.fillMaxWidth().height(6.dp).semantics { contentDescription = reviewed },
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                strokeCap = StrokeCap.Round,
                gapSize = 0.dp,
                drawStopIndicator = {},
            )
        }
    }
}

/** The ways to carry on from an end screen, as [EndLinks] shows them. */
@Composable
private fun onwardLinks(onward: Onward, onNext: (StudyMode) -> Unit, onMore: () -> Unit): List<Pair<String, () -> Unit>> = buildList {
    onward.next?.let { (nextMode, count) ->
        val label = pluralStringResource(if (nextMode == StudyMode.ReviewsOnly) Res.plurals.study_next_reviews else Res.plurals.study_next_new, count, count)
        add(label to { onNext(nextMode) })
    }
    onward.batch?.let { add(pluralStringResource(Res.plurals.today_back_more, it.cards, grouped(it.cards)) to onMore) }
    val extra = onward.extra
    if (!extra.none) {
        val reviews = extra.reviews > 0
        val count = if (reviews) extra.reviews else extra.fresh
        add(pluralStringResource(if (reviews) Res.plurals.study_more_reviews else Res.plurals.study_more_new, count, count) to onMore)
    }
}

/** Says what the extra cards are, under the buttons: they go past a limit the learner set. */
@Composable
private fun OnwardNote(onward: Onward) {
    if (onward.extra.none) return
    EndNote(
        stringResource(
            when {
                onward.extra.reviews == 0 -> Res.string.study_more_new_note
                onward.spread -> Res.string.study_more_spread_note
                else -> Res.string.study_more_reviews_note
            },
        ),
    )
}

@Composable
private fun EndNote(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().balancedLines(text),
    )
}

/**
 * Only cards in their learning steps are left, and none is due yet. The learner can go through them
 * now, carry on with other cards while they wait, or stop; the next one shows by itself when due.
 */
@Composable
internal fun Waiting(
    until: Long,
    left: Int,
    goalDay: TodayProgress?,
    dailyGoal: Int,
    onward: Onward,
    onStudyNow: () -> Unit,
    onNext: (StudyMode) -> Unit,
    onMore: () -> Unit,
    onClose: () -> Unit,
    words: @Composable () -> Unit,
) {
    var now by remember { mutableLongStateOf(nowMillis()) }
    LaunchedEffect(until) {
        while (true) {
            now = nowMillis()
            delay(1_000)
        }
    }
    val seconds = ((until - now) / 1000).coerceAtLeast(0)
    EndPage(
        foot = {
            EndButton(pluralStringResource(Res.plurals.study_wait_go, left), onStudyNow)
            EndLinks(*(onwardLinks(onward, onNext, onMore) + (stringResource(Res.string.study_wait_later) to onClose)).toTypedArray())
            OnwardNote(onward)
        },
    ) {
        Box(Modifier.entrance(rememberEntrance(0))) {
            EndTitle(
                stringResource(if (left > ALMOST_NONE) Res.string.study_wait_break else Res.string.study_wait_title),
                pluralStringResource(Res.plurals.study_wait_body, left, left, "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"),
            )
        }
        goalDay?.let { GoalPanel(it, dailyGoal, Modifier.entrance(rememberEntrance(1))) }
        words()
    }
}

/** With more cards than this to come back, the day isn't « Almost done » yet. */
private const val ALMOST_NONE = 5

/**
 * What the session was about: the words met for the first time, the ones that slipped, and those whose new card
 * asked them in another direction, so that all the day's new cards have a name. Each opens its
 * page. One that slipped and is often got wrong says how, with the way to the words or the mistake.
 * They are the [last] thing on the page while the session waits.
 */
@Composable
internal fun SessionWords(state: StudyUiState, onOpenEntry: (String) -> Unit, onOpenLink: (AppLink) -> Unit, last: Boolean = false) {
    @Composable
    fun items(entries: List<Entry>) = entries.map {
        ReviewItem(AnnotatedString(fr(it.listedFor(state.settings))), it.en.take(PROMPT_GLOSSES).map { gloss -> en(gloss) }.joinToString("; "), onOpen = { onOpenEntry(it.id) }, lookOut = state.pitfalls[it.id]?.let { found -> lookOut(found, onOpenLink) })
    }
    Box(Modifier.entrance(rememberEntrance(2))) {
        WordBlock(
            stringResource(Res.string.study_done_met) to items(state.metWords),
            stringResource(Res.string.study_done_slipping) to items(state.slippedWords),
            stringResource(Res.string.study_done_turned) to items(state.turnedWords),
            last = last,
        )
    }
}

@Composable
private fun lookOut(pitfall: Pitfall, onOpen: (AppLink) -> Unit): LookOut = when (pitfall) {
    is Pitfall.MixedUp -> LookOut(stringResource(Res.string.section_mixed_up), fr(pitfall.text), pitfall.others.map { AppLink(LinkKind.Word, it.id, it.term) }, onOpen)
    is Pitfall.Common -> pitfall.mistake.let { LookOut(stringResource(Res.string.study_done_mistake), null, listOf(AppLink(LinkKind.Mistake, it.id, it.title, asWritten = it.verbatim)), onOpen) }
}

/**
 * A text to read next that uses some of the session's words, or the next lesson for someone who has barely
 * begun. It comes in with the page or not at all, so that nothing moves under a finger, and nothing stands
 * here when no unread text at the learner's level fits.
 */
@Composable
internal fun WhatNext(state: StudyUiState, onOpenText: (String) -> Unit, onOpenLesson: (String) -> Unit) {
    val container = appContainer()
    val totals by container.activityProgress.totals.collectAsStateWithLifecycle(null)
    val read = totals?.readingsDone
    val level = state.settings.startLevel
    val day = studyToday()
    var lesson by remember { mutableStateOf<Lesson?>(null) }
    val found by produceState<SuggestedText?>(null, state.answeredWords, read == null) {
        if (read == null) return@produceState
        val done = container.lessonProgress.finished().keys
        if (NextStep.beginning(level, done.size + read.size)) {
            lesson = NextStep.lesson(container.content.lessons().lessons, level, done) { 0f }
            return@produceState
        }
        value = withContext(Dispatchers.Default) {
            withTimeoutOrNull(TEXT_WAIT_MS) { container.deck.finder.textWith(state.answeredWords, level, read, state.settings.region, day) }
        }
    }
    lesson?.let {
        PageRow(
            requireNotNull(LinkKind.Lesson.routine?.activity?.icon),
            fr(it.title(frenchUi())),
            { onOpenLesson(it.id) },
            Modifier.entrance(rememberEntrance(3)),
            detail = stringResource(Res.string.lesson_next_short),
        )
    }
    val suggested = found ?: return
    PageRow(
        requireNotNull(LinkKind.Reading.routine?.activity?.icon),
        fr(suggested.text.title),
        { onOpenText(suggested.text.id) },
        Modifier.entrance(rememberEntrance(3)),
        detail = pluralStringResource(Res.plurals.study_text_words, suggested.words, suggested.words),
    )
}

/** How long the end of a session waits for its text: no longer than its parts take to come in. */
private const val TEXT_WAIT_MS = 400L

@Composable
internal fun Finished(
    reviewed: Int,
    /** The cards behind [reviewed], some of which were asked more than once. */
    cardsDone: Int,
    mode: app.ouilearn.data.StudyMode,
    practice: Boolean,
    /** The session was the day's own queue, not a topic's or free practice. */
    dayQueue: Boolean,
    celebrations: Boolean,
    hapticsEnabled: Boolean,
    goalDay: TodayProgress?,
    dailyGoal: Int,
    onward: Onward,
    onClose: () -> Unit,
    onNext: (StudyMode) -> Unit,
    onMore: () -> Unit,
    /** How many words slipped, which [onPractise] goes over once more. */
    slipped: Int,
    onPractise: () -> Unit,
    /** The one direction the session asked, and the way to practise it freely where there are words for that. */
    direction: Direction? = null,
    practiseDirection: (() -> Unit)? = null,
    words: @Composable () -> Unit,
) {
    // A check mark that springs into place beside the summary, with confetti when cards were completed.
    // Once per session: turning the device shows the summary in place, without a second buzz.
    val animate = LocalAnimations.current
    var played by rememberSaveable { mutableStateOf(false) }
    val badge = remember { Animatable(if (animate && !played) 0f else 1f) }
    val bounce = animSpring<Float>(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow)
    val haptics = rememberHaptics(hapticsEnabled)
    LaunchedEffect(Unit) {
        if (!played) {
            played = true
            if (reviewed > 0) haptics.confirm()
            badge.animateTo(1f, bounce)
        }
    }
    // Cards of the day are still waiting, so what is done is this batch.
    val batch = onward.batch?.takeIf { !practice }
    val titleRes = when {
        reviewed == 0 -> Res.string.study_done_title
        mode == app.ouilearn.data.StudyMode.ReviewsOnly -> Res.string.study_done_reviews
        mode == app.ouilearn.data.StudyMode.NewOnly -> Res.string.study_done_new
        dayQueue -> Res.string.study_done_today
        else -> Res.string.study_done_title
    }
    Box(Modifier.fillMaxSize()) {
        if (reviewed > 0 && celebrations) {
            Confetti(trigger = "study-finished-${mode.name}-$reviewed")
        }
        EndPage(
            foot = {
                EndButton(stringResource(Res.string.action_done), onClose)
                val practise = if (slipped > 0) pluralStringResource(Res.plurals.study_practise_slipped, slipped, slipped) to onPractise else null
                val way = if (direction != null && practiseDirection != null) stringResource(Res.string.study_practise_direction, stringResource(direction.label)) to practiseDirection else null
                val links = listOfNotNull(practise) + onwardLinks(onward, onNext, onMore) + listOfNotNull(way)
                if (links.isNotEmpty()) EndLinks(*links.toTypedArray())
                if (practise != null || way != null) EndNote(stringResource(Res.string.study_practise_slipped_note))
                OnwardNote(onward)
            },
        ) {
            Box(Modifier.entrance(rememberEntrance(0))) {
                EndTitle(
                    if (batch != null && cardsDone > 0) pluralStringResource(Res.plurals.study_batch_done, cardsDone, grouped(cardsDone)) else stringResource(titleRes),
                    when {
                        batch != null -> pluralStringResource(Res.plurals.study_batch_rest, batch.left, grouped(batch.left))
                        practice && reviewed == 0 -> stringResource(if (direction != null) Res.string.study_practise_direction_empty else Res.string.study_practice_empty)
                        practice -> pluralStringResource(Res.plurals.study_practice_done_body, reviewed, reviewed)
                        reviewed == 0 -> stringResource(Res.string.study_nothing_due)
                        else -> pluralStringResource(Res.plurals.study_done_body, reviewed, grouped(reviewed))
                    },
                ) {
                    Icon(
                        Icons.Outlined.TaskAlt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(48.dp).graphicsLayer {
                            scaleX = badge.value
                            scaleY = badge.value
                            alpha = badge.value.coerceIn(0f, 1f)
                        },
                    )
                }
            }
            goalDay?.let { GoalPanel(it, dailyGoal, Modifier.entrance(rememberEntrance(1))) }
            words()
        }
    }
}
