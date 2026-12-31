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

package app.ouilearn.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Stairs
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.ouilearn.core.deck.Level
import app.ouilearn.data.AfterBreak
import app.ouilearn.data.NextLevel
import app.ouilearn.data.Offer
import app.ouilearn.data.PausedCards
import app.ouilearn.data.SettingsRepository
import app.ouilearn.data.Spread
import app.ouilearn.data.StudyRepository
import app.ouilearn.ui.platform.nowMillis
import app.ouilearn.ui.platform.percent
import app.ouilearn.ui.platform.pointsWithMouse
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.offer_level_body
import app.ouilearn.ui.res.offer_level_dialog
import app.ouilearn.ui.res.offer_level_move
import app.ouilearn.ui.res.offer_level_stay
import app.ouilearn.ui.res.offer_level_title
import app.ouilearn.ui.res.offer_paused_dialog
import app.ouilearn.ui.res.offer_paused_heading
import app.ouilearn.ui.res.offer_paused_leave
import app.ouilearn.ui.res.offer_paused_review
import app.ouilearn.ui.theme.Spacing
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** The offer to show, and what happens to it. Shared by Today and the lesson list, which has no [paused] cards to ask about. */
class Offers(
    private val deckReady: StateFlow<Boolean>,
    private val settingsRepo: SettingsRepository,
    private val study: StudyRepository,
    private val scope: CoroutineScope,
    private val paused: PausedCards? = null,
) {
    private val _current = MutableStateFlow<Offer?>(null)
    val current: StateFlow<Offer?> = _current.asStateFlow()
    private var job: Job? = null

    /** Progress moves on between visits, so a screen asks again each time it shows. */
    fun refresh() {
        job?.cancel()
        job = scope.launch {
            deckReady.first { it }
            _current.value = paused?.offer() ?: study.offer(settingsRepo.current())
        }
    }

    fun moveUp(next: NextLevel) = change {
        study.moveUp(settingsRepo, next.to)
    }

    fun review(offer: Offer.PausedCards) = change {
        paused?.review(offer.cards.map { it.id })
    }

    fun decline(offer: Offer) = change {
        settingsRepo.update { it.copy(declinedOffers = it.declinedOffers + offer.answers) }
    }

    /** Whether new words wait after a break, for a learner who hadn't said ([app.ouilearn.data.Settings.newWaitAfterBreak]). */
    fun answerNewWait(wait: Boolean) = change {
        settingsRepo.update { AfterBreak.choose(it, wait, nowMillis()) }
    }

    /** Whether new words come back, a few a day, for a learner whose break they have waited out ([AfterBreak]). */
    fun answerNewBack(back: Boolean) = change {
        settingsRepo.update { if (back) it.copy(newWordsBack = it.afterBreak) else it.copy(newWordsLater = nowMillis()) }
    }

    /** Whether the reviews that waited after the break [from] are spread, [perDay] of them a day, or all ready at once for null ([Spread]). */
    fun answerSpread(from: Long, perDay: Int?) = change {
        settingsRepo.update { Spread.choose(it, from, perDay, nowMillis()) }
    }

    /** Takes back that the learner stopped a spread of [perDay] reviews, and leaves what they have said of new words since. */
    fun resumeSpread(from: Long, perDay: Int) = change {
        settingsRepo.update { it.copy(spreadAfter = from, spreadPerDay = perDay) }
    }

    private fun change(block: suspend () -> Unit) {
        scope.launch {
            withContext(NonCancellable) { block() }
            refresh()
        }
    }
}

/** A row that offers the next level; a tap explains it and asks. Tapping outside leaves it for later. */
@Composable
fun OfferRow(offer: Offer.HigherLevel, offers: Offers, modifier: Modifier = Modifier) {
    var asking by rememberSaveable(offer.key) { mutableStateOf(false) }
    val next = offer.next
    val title = stringResource(Res.string.offer_level_title, next.to.name)
    Panel(onClick = { asking = true }, modifier = modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Icon(Icons.Outlined.Stairs, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(
                    stringResource(Res.string.offer_level_body, percent(next.percent / 100.0), next.from.name),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    if (!asking) return
    MoveUpDialog(next.from, next.to, onMoveUp = { offers.moveUp(next) }, onStay = { offers.decline(offer) }, onClose = { asking = false })
}

/** Says what moving up from [from] to [to] changes, and asks. Tapping outside leaves it for later. */
@Composable
internal fun MoveUpDialog(from: Level, to: Level, onMoveUp: () -> Unit, onStay: () -> Unit, onClose: () -> Unit) = AlertDialog(
    modifier = Modifier.arrowsMove(),
    onDismissRequest = onClose,
    title = { Text(stringResource(Res.string.offer_level_title, to.name)) },
    text = { Text(stringResource(Res.string.offer_level_dialog, to.name, from.name)) },
    confirmButton = {
        TextButton(onClick = { onClose(); onMoveUp() }) { Text(stringResource(Res.string.offer_level_move, to.name)) }
    },
    dismissButton = {
        TextButton(onClick = { onClose(); onStay() }) { Text(stringResource(Res.string.offer_level_stay, from.name)) }
    },
)

/** The cards of [offer] by name, to have back in the reviews or to leave paused. Tapping outside leaves the question for later. */
@Composable
internal fun PausedCardsDialog(offer: Offer.PausedCards, offers: Offers, onClose: () -> Unit) {
    val count = offer.cards.size
    AlertDialog(
        modifier = Modifier.arrowsMove(),
        onDismissRequest = onClose,
        title = { Text(pluralStringResource(Res.plurals.offer_paused_heading, count, grouped(count))) },
        text = {
            val list = rememberLazyListState()
            LazyScrollCueBox(list, AlertDialogDefaults.containerColor, showArrow = false) {
                LazyColumn(state = list, contentPadding = PaddingValues(end = if (pointsWithMouse()) Spacing.s else 0.dp), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
                    item { Text(pluralStringResource(Res.plurals.offer_paused_dialog, count)) }
                    items(offer.cards, key = { it.id }) { card ->
                        Column(Modifier.semantics(mergeDescendants = true) {}) {
                            Text(fr(card.term), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                            Text(en(card.meaning), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onClose(); offers.review(offer) }) { Text(pluralStringResource(Res.plurals.offer_paused_review, count)) }
        },
        dismissButton = {
            TextButton(onClick = { onClose(); offers.decline(offer) }) { Text(pluralStringResource(Res.plurals.offer_paused_leave, count)) }
        },
    )
}
