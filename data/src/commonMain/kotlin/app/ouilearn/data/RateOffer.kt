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

package app.ouilearn.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/** The one time the app says that it can be rated, on a card over the list in Settings. It waits until the learner has had a week with the app. */
object RateOffer {
    /** Kept in [Settings.declinedOffers] once the card is closed or the store was opened. Stored, so it must never change. */
    const val KEY = "rate"

    /** The study days since the first answer. */
    const val DAYS = 7

    fun answered(settings: Settings): Settings = settings.copy(declinedOffers = settings.declinedOffers + KEY)

    fun isOpen(settings: Settings): Boolean = settings.onboarded && KEY !in settings.declinedOffers
}

/** Whether to show the card. Progress that can't be read is no reason for Settings not to open. */
@OptIn(ExperimentalCoroutinesApi::class)
fun DataServices.offersRating(): Flow<Boolean> =
    settings.settings.map(RateOffer::isOpen).distinctUntilChanged().flatMapLatest { open ->
        if (!open) return@flatMapLatest flowOf(false)
        flow {
            val time = try {
                stats.hasStudiedSince(RateOffer.DAYS)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                false
            }
            emit(time)
        }
    }.distinctUntilChanged()
