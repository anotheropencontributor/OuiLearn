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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import app.ouilearn.core.practice.Round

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
