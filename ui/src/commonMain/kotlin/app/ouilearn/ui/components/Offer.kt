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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Stairs
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.unit.dp
import app.ouilearn.data.AfterBreak
import app.ouilearn.data.NextLevel
import app.ouilearn.data.Offer
import app.ouilearn.data.SettingsRepository
import app.ouilearn.data.Spread
import app.ouilearn.data.StudyRepository
import app.ouilearn.ui.platform.nowMillis
import app.ouilearn.ui.platform.percent
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.offer_known_body
import app.ouilearn.ui.res.offer_known_dialog
import app.ouilearn.ui.res.offer_known_keep
import app.ouilearn.ui.res.offer_known_show
import app.ouilearn.ui.res.offer_known_title
import app.ouilearn.ui.res.offer_level_body
import app.ouilearn.ui.res.offer_level_dialog
import app.ouilearn.ui.res.offer_level_move
import app.ouilearn.ui.res.offer_level_stay
import app.ouilearn.ui.res.offer_level_title
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

/** The offer to show, and what happens to it. Shared by Today and the lesson list. */
class Offers(
    private val deckReady: StateFlow<Boolean>,
    private val settingsRepo: SettingsRepository,
    private val study: StudyRepository,
    private val scope: CoroutineScope,
) {
    private val _current = MutableStateFlow<Offer?>(null)
    val current: StateFlow<Offer?> = _current.asStateFlow()
    private var job: Job? = null

    /** Progress moves on between visits, so a screen asks again each time it shows. */
    fun refresh() {
        job?.cancel()
        job = scope.launch {
            deckReady.first { it }
            _current.value = study.offer(settingsRepo.current())
        }
    }

    fun moveUp(next: NextLevel) = change {
        study.levelChanged(from = next.from, to = next.to)
        settingsRepo.update { it.copy(startLevel = next.to) }
    }

    fun decline(offer: Offer) = change {
        settingsRepo.update { it.copy(declinedOffers = it.declinedOffers + offer.key) }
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

/** A row that says what the app suggests; a tap explains it and asks. Tapping outside leaves it for later. */
@Composable
fun OfferRow(offer: Offer, offers: Offers, onShowWords: (level: String) -> Unit, modifier: Modifier = Modifier) {
    var asking by rememberSaveable(offer.key) { mutableStateOf(false) }
    val title = when (offer) {
        is Offer.HigherLevel -> stringResource(Res.string.offer_level_title, offer.next.to.name)
        is Offer.KnownWords -> stringResource(Res.string.offer_known_title, offer.known.level.name)
    }
    Panel(onClick = { asking = true }, modifier = modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Icon(
                if (offer is Offer.HigherLevel) Icons.Outlined.Stairs else Icons.Outlined.Checklist,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(
                    when (offer) {
                        is Offer.HigherLevel -> stringResource(Res.string.offer_level_body, percent(offer.next.percent / 100.0), offer.next.from.name)
                        is Offer.KnownWords -> stringResource(Res.string.offer_known_body)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    if (!asking) return
    AlertDialog(
        onDismissRequest = { asking = false },
        title = { Text(title) },
        text = {
            Text(
                when (offer) {
                    is Offer.HigherLevel -> stringResource(Res.string.offer_level_dialog, offer.next.to.name, offer.next.from.name)
                    is Offer.KnownWords -> stringResource(Res.string.offer_known_dialog, grouped(offer.known.left))
                },
            )
        },
        confirmButton = {
            TextButton(onClick = {
                asking = false
                when (offer) {
                    is Offer.HigherLevel -> offers.moveUp(offer.next)
                    is Offer.KnownWords -> onShowWords(offer.known.level.name)
                }
            }) {
                Text(
                    when (offer) {
                        is Offer.HigherLevel -> stringResource(Res.string.offer_level_move, offer.next.to.name)
                        is Offer.KnownWords -> stringResource(Res.string.offer_known_show)
                    },
                )
            }
        },
        dismissButton = {
            TextButton(onClick = { asking = false; offers.decline(offer) }) {
                Text(
                    when (offer) {
                        is Offer.HigherLevel -> stringResource(Res.string.offer_level_stay, offer.next.from.name)
                        is Offer.KnownWords -> stringResource(Res.string.offer_known_keep)
                    },
                )
            }
        },
    )
}
