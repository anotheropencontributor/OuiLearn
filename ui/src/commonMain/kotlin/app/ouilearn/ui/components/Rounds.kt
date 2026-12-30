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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import app.ouilearn.core.practice.Aside
import app.ouilearn.core.practice.Mixed
import app.ouilearn.core.practice.Round

/** The places in this round of the questions from the level above, which [Round.next] keeps from coming right after a miss. */
internal val List<Aside?>.harder: Set<Int> get() = indices.filterTo(HashSet()) { this[it]?.harder == true }

/** The rounds played one after another on a page that keeps them on the screen. */
@Stable
internal class Rounds(number: Int = 0, only: List<String> = emptyList()) {
    /** Goes up with each round, so a new one starts with nothing of the last. */
    var number by mutableIntStateOf(number)
        private set

    /** The questions to ask, in a round of what the one before got wrong: their keys, or lines of [Mixed.write]. Empty in a whole round. */
    var only by mutableStateOf(only)
        private set

    val ofMissed: Boolean get() = only.isNotEmpty()

    fun again() {
        only = emptyList()
        number++
    }

    /** A round of the questions [missed], by keys that find them again when Android has closed the app. */
    fun practise(missed: List<String>) {
        only = missed
        number++
    }
}

@Composable
internal fun rememberRounds(): Rounds = rememberSaveable(
    saver = listSaver<Rounds, String>(save = { listOf(it.number.toString()) + it.only }, restore = { Rounds(it.first().toInt(), it.drop(1)) }),
) { Rounds() }

/**
 * A [Round] of [size] questions that survives a rotation, for a trainer that keeps its round on the
 * screen. Another [key] starts a new one. Call it once the questions are there: a saved round for
 * another number of questions is dropped.
 */
@Composable
internal fun rememberRound(key: Any, size: Int, comeBackAfter: Int? = null): MutableState<Round> {
    val saver = remember(size, comeBackAfter) {
        // For the state itself: a stateSaver that drops a value leaves null in the state instead of a new one.
        listSaver<MutableState<Round>, List<Int>>(
            save = { state -> state.value.let { listOf(listOf(it.size, it.index, it.right), it.order, it.missed, it.putRight) } },
            restore = { (at, order, missed, putRight) ->
                if (at[0] == size) mutableStateOf(Round(size, comeBackAfter, order, at[1], at[2], missed, putRight)) else null
            },
        )
    }
    return rememberSaveable(key, size, saver = saver) { mutableStateOf(Round(size, comeBackAfter)) }
}

/**
 * Keeps a round that a view model holds while Android has closed the app: [saved] writes it as text
 * when the page is put away, and [restore] gets that back when the page returns. The view model
 * outlives a rotation and another page on top, so it ignores what it still has.
 */
@Composable
internal fun KeepRound(saved: () -> List<String>, restore: (List<String>) -> Unit) {
    val kept = rememberSaveable(saver = listSaver<MutableState<List<String>>, String>(save = { saved() }, restore = { mutableStateOf(it) })) {
        mutableStateOf(emptyList())
    }
    LaunchedEffect(Unit) { if (kept.value.isNotEmpty()) restore(kept.value) }
}
