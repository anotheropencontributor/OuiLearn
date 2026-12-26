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

package app.ouilearn.ui.entry

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.Region
import app.ouilearn.core.srs.CardState
import app.ouilearn.data.SameCards
import app.ouilearn.data.Settings
import app.ouilearn.data.StudyDay
import app.ouilearn.data.db.CardEntity
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.Flag
import app.ouilearn.data.known
import app.ouilearn.data.mark
import app.ouilearn.ui.components.ChoiceMenu
import app.ouilearn.ui.components.Panel
import app.ouilearn.ui.components.SideBySideOrStacked
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.headwordFor
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.regionLabel
import app.ouilearn.ui.platform.DateStyle
import app.ouilearn.ui.platform.nowMillis
import app.ouilearn.ui.platform.rememberDateFormatter
import app.ouilearn.ui.platform.rememberDayAndMonth
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.card_not_started
import app.ouilearn.ui.res.card_summary
import app.ouilearn.ui.res.direction_en_fr
import app.ouilearn.ui.res.direction_fr_en
import app.ouilearn.ui.res.direction_listening
import app.ouilearn.ui.res.entry_exclude_again
import app.ouilearn.ui.res.entry_excluded
import app.ouilearn.ui.res.entry_excluded_included
import app.ouilearn.ui.res.entry_excluded_paused
import app.ouilearn.ui.res.entry_flags_help
import app.ouilearn.ui.res.entry_include_word
import app.ouilearn.ui.res.entry_join
import app.ouilearn.ui.res.entry_reset
import app.ouilearn.ui.res.entry_same_in_deck
import app.ouilearn.ui.res.entry_same_own
import app.ouilearn.ui.res.entry_unlisted
import app.ouilearn.ui.res.entry_unlisted_keep
import app.ouilearn.ui.res.entry_unlisted_paused
import app.ouilearn.ui.res.status_ignored
import app.ouilearn.ui.res.status_mastered
import app.ouilearn.ui.res.status_shaky
import app.ouilearn.ui.res.word_add
import app.ouilearn.ui.res.word_back_on
import app.ouilearn.ui.res.word_back_today
import app.ouilearn.ui.res.word_back_tomorrow
import app.ouilearn.ui.res.word_first_new
import app.ouilearn.ui.res.word_in_cards
import app.ouilearn.ui.res.word_last_on
import app.ouilearn.ui.res.word_last_today
import app.ouilearn.ui.res.word_mark_known_help
import app.ouilearn.ui.res.word_mark_none
import app.ouilearn.ui.res.word_mark_none_help
import app.ouilearn.ui.res.word_mark_unsure_help
import app.ouilearn.ui.res.word_marks
import app.ouilearn.ui.res.word_out_of_study
import app.ouilearn.ui.res.word_seen
import app.ouilearn.ui.res.word_you_know
import app.ouilearn.ui.theme.Spacing
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.plus
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Where the word stands in the learner's cards. One they haven't met has the button that adds it and
 * a menu of marks beside it. Any other has a panel that says how it is going, and opens the same menu;
 * a card of the learner's [own] is one of their cards from the start.
 */
@Composable
internal fun EntryStanding(state: EntryUi, entry: Entry, own: Boolean, onAdd: () -> Unit, onMark: (Flag) -> Unit) {
    val cards = state.cards
    val mark = cards.mark()
    var marking by remember { mutableStateOf(false) }
    if (!own && mark == Flag.None && cards.all { it.state == CardState.New && it.priority == 0 }) {
        SideBySideOrStacked(Modifier.fillMaxWidth(), spacing = Spacing.m, lead = true, wrap = true) {
            Button(onClick = onAdd, shapes = pressShapes(), modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(Res.string.word_add), textAlign = TextAlign.Center)
            }
            Box(propagateMinConstraints = true) {
                val marks = stringResource(Res.string.word_marks)
                OutlinedButton(
                    onClick = { marking = true },
                    shapes = pressShapes(),
                    modifier = Modifier.heightIn(min = 48.dp).semantics { onClick(marks, null) },
                ) {
                    Text(stringResource(Res.string.status_mastered))
                    Spacer(Modifier.width(Spacing.xs))
                    Icon(Icons.Outlined.ExpandMore, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                MarkMenu(marking, mark, onDismiss = { marking = false }, onMark)
            }
        }
        return
    }
    val title = stringResource(
        when {
            mark == Flag.Ignored -> Res.string.status_ignored
            mark == Flag.Shaky -> Res.string.status_shaky
            cards.known() -> Res.string.word_you_know
            else -> Res.string.word_in_cards
        },
    )
    val marks = stringResource(Res.string.word_marks)
    Box {
        Panel(onClick = { marking = true }, modifier = Modifier.fillMaxWidth().semantics { onClick(marks, null) }) {
            Row(Modifier.padding(start = Spacing.l, end = Spacing.l, top = Spacing.m, bottom = Spacing.m), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    Text(standing(cards, state.settings, paused = entry.leftOut(state)), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.Outlined.ExpandMore, contentDescription = null)
            }
        }
        MarkMenu(marking, mark, onDismiss = { marking = false }, onMark)
    }
}

@Composable
private fun MarkMenu(open: Boolean, mark: Flag, onDismiss: () -> Unit, onMark: (Flag) -> Unit) {
    val marks = listOf(Flag.Mastered, Flag.Shaky, Flag.Ignored)
    ChoiceMenu(
        expanded = open,
        onDismissRequest = onDismiss,
        options = if (mark == Flag.None) marks else marks + Flag.None,
        selected = mark,
        label = {
            stringResource(
                when (it) {
                    Flag.Mastered -> Res.string.status_mastered
                    Flag.Shaky -> Res.string.status_shaky
                    Flag.Ignored -> Res.string.status_ignored
                    Flag.None -> Res.string.word_mark_none
                },
            )
        },
        onSelect = { if (it != mark) onMark(it) },
        help = {
            stringResource(
                when (it) {
                    Flag.Mastered -> Res.string.word_mark_known_help
                    Flag.Shaky -> Res.string.word_mark_unsure_help
                    Flag.Ignored -> Res.string.word_out_of_study
                    Flag.None -> Res.string.word_mark_none_help
                },
            )
        },
    )
}

/**
 * When study brings a word back, or null when it doesn't: its cards wait in a direction the learner
 * doesn't study, or it is marked I know it and those aren't reviewed.
 */
internal fun comesBack(cards: List<CardEntity>, settings: Settings): Long? = cards
    .filter { it.state != CardState.New && it.direction in settings.studyDirections && (settings.reviewMastered || it.flag != Flag.Mastered) }
    .minOfOrNull { it.due }

/** « Seen 6 times · comes back on 9 January », or what keeps the word waiting. [paused] is for a word [EntryLeftOut] speaks of. */
@Composable
internal fun standing(cards: List<CardEntity>, settings: Settings, paused: Boolean): String {
    if (cards.mark() == Flag.Ignored) return stringResource(Res.string.word_out_of_study)
    val started = cards.filter { it.state != CardState.New }
    if (started.isEmpty()) return stringResource(if (cards.any { it.priority > 0 }) Res.string.word_first_new else Res.string.card_not_started)
    val seen = started.sumOf { it.reps }
    val times = if (seen > 0) pluralStringResource(Res.plurals.word_seen, seen, seen) else null
    val due = comesBack(cards, settings).takeUnless { paused } ?: return times ?: stringResource(Res.string.word_out_of_study)
    val day = remember(settings.dayStartHour) { StudyDay(settings.dayStartHour) }
    val today = day.date(nowMillis())
    val back = day.date(due)
    val comesBack = when {
        back <= today -> stringResource(Res.string.word_back_today)
        back == today.plus(1, DateTimeUnit.DAY) -> stringResource(Res.string.word_back_tomorrow)
        // A word known well can wait for years, and a day alone would then be read as the next one.
        back >= today.plus(1, DateTimeUnit.YEAR) -> stringResource(Res.string.word_back_on, rememberDateFormatter(DateStyle.Medium)(back))
        else -> stringResource(Res.string.word_back_on, rememberDayAndMonth()(back))
    }
    return if (times == null) comesBack.replaceFirstChar { it.uppercaseChar() } else "$times · $comesBack"
}

/** « Last review on 21 December », for the row that opens each card's figures. Null for a word that was only marked. */
@Composable
internal fun lastReview(state: EntryUi): String? {
    if (state.cards.all { it.state == CardState.New }) return stringResource(Res.string.card_not_started)
    // Marking a card moves the date it keeps itself, so that one only stands in for a word with no reviews on record.
    val last = state.lastReview ?: state.cards.filter { it.reps > 0 }.mapNotNull { it.lastReview }.maxOrNull() ?: return null
    val dayStartHour = state.settings.dayStartHour
    val day = remember(dayStartHour) { StudyDay(dayStartHour) }
    val today = day.date(nowMillis())
    val date = day.date(last)
    return when {
        date >= today -> stringResource(Res.string.word_last_today)
        date.year == today.year -> stringResource(Res.string.word_last_on, rememberDayAndMonth()(date))
        else -> stringResource(Res.string.word_last_on, rememberDateFormatter(DateStyle.Medium)(date))
    }
}

private fun Entry.fromElsewhere(settings: Settings): Boolean = region != Region.All && region !in settings.regionsToStudy

/** True for a word study passes over until the learner asks for it: see [EntryLeftOut]. */
private fun Entry.leftOut(state: EntryUi): Boolean = (unlisted || fromElsewhere(state.settings)) && state.cards.none { it.priority > 0 }

/**
 * Why a word the lists leave out isn't in study, and the button that changes that: one kept out of
 * every list, or one from the region the learner doesn't study. Adding it gives it a priority, as
 * **Add to my cards** does.
 */
@Composable
internal fun EntryLeftOut(state: EntryUi, entry: Entry, onLearn: () -> Unit, onExclude: () -> Unit) {
    val started = state.cards.any { it.state != CardState.New }
    val asked = state.cards.any { it.priority > 0 }
    if (entry.unlisted && !asked) {
        LeftOut(
            stringResource(if (started) Res.string.entry_unlisted_paused else Res.string.entry_unlisted),
            if (started) stringResource(Res.string.entry_unlisted_keep) else null,
            onLearn,
        )
    }
    if (entry.fromElsewhere(state.settings)) {
        LeftOut(
            stringResource(
                when {
                    asked -> Res.string.entry_excluded_included
                    started -> Res.string.entry_excluded_paused
                    else -> Res.string.entry_excluded
                },
                regionLabel(entry.region),
            ),
            when {
                asked -> stringResource(Res.string.entry_exclude_again)
                started -> stringResource(Res.string.entry_include_word)
                else -> null
            },
            if (asked) onExclude else onLearn,
        )
    }
}

/**
 * That there are two cards for one word, the learner's [own] and the deck's, and the button that makes
 * them one. It says what the other card means, since that is what tells whether they are the same.
 */
@Composable
internal fun EntrySame(state: EntryUi, own: Boolean, onJoin: (SameCards) -> Unit) {
    val same = state.same ?: return
    val other = if (own) same.deck else same.own
    val offer = stringResource(if (own) Res.string.entry_same_in_deck else Res.string.entry_same_own, fr(other.headwordFor(state.settings)), other.en.joinToString("; ") { en(it) })
    LeftOut(offer, stringResource(Res.string.entry_join)) { onJoin(same) }
}

@Composable
private fun LeftOut(why: String, button: String?, onClick: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        Text(why, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (button != null) {
            OutlinedButton(onClick = onClick, shapes = pressShapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(button, textAlign = TextAlign.Center)
            }
        }
    }
}

/** Each card of the word with its reviews, what the marks do, and the way to start over. */
@Composable
internal fun EntryCards(state: EntryUi, onReset: () -> Unit) {
    // A listening card shows only while listening cards are on, or once it has been studied.
    state.cards
        .filter { it.direction != Direction.Listening || state.settings.listeningCards || it.state != CardState.New }
        .sortedBy { it.direction }
        .forEach { CardSummary(it, state.settings.dayStartHour) }
    Text(stringResource(Res.string.entry_flags_help), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (state.cards.any { it.state != CardState.New || it.flag != Flag.None || it.priority > 0 }) {
        OutlinedButton(onClick = onReset, shapes = pressShapes(), modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(Res.string.entry_reset)) }
    }
}

@Composable
private fun CardSummary(card: CardEntity, dayStartHour: Int) {
    val direction = stringResource(
        when (card.direction) {
            Direction.Recognition -> Res.string.direction_fr_en
            Direction.Production -> Res.string.direction_en_fr
            Direction.Listening -> Res.string.direction_listening
        },
    )
    val detail = when (card.state) {
        CardState.New -> stringResource(Res.string.card_not_started)
        else -> stringResource(
            Res.string.card_summary,
            // The study day the card comes up on: one due at 2 a.m. belongs to the evening before.
            rememberDateFormatter(DateStyle.Medium)(StudyDay(dayStartHour).date(card.due)),
            card.reps,
            card.lapses,
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(direction, style = MaterialTheme.typography.titleSmall)
        Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
