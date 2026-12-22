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

package app.ouilearn.core.progress

import app.ouilearn.core.backup.BackupCard
import kotlin.math.absoluteValue

/**
 * What a card of its own starts from when its word shared a card with another region's word until now
 * ([IdChanges.split]). The learner knows the word as well as the shared card says, so the copy keeps
 * its memory state, and it isn't a new card. It is no review either: nothing is added to the history.
 */
object CardSplit {
    /**
     * [from], a card of the shared entry, as the card of [entryId] in the same direction, or null when
     * there is nothing to copy. [today] is when the study day starts.
     *
     * A card still in its learning steps isn't copied: a few minutes of memory say nothing yet, and the
     * word comes as a new card. A mark that the learner knows the word, or doesn't want it, and one that
     * asks for it are copied whatever the state. Not sure means nothing on a new card, so it is left out.
     */
    fun copy(from: BackupCard, entryId: String, today: Long): BackupCard? {
        val learned = from.state == REVIEW || from.state == RELEARNING
        val flag = if (learned || from.flag != SHAKY) from.flag else NONE
        if (!learned && flag == NONE && from.priority == 0) return null
        if (!learned) {
            return BackupCard(
                entryId = entryId, direction = from.direction, state = NEW, step = 0, stability = 0.0, difficulty = 0.0,
                due = 0, lastReview = null, reps = 0, lapses = 0, flag = flag, introducedAt = null, priority = from.priority,
            )
        }
        return from.copy(
            entryId = entryId,
            state = REVIEW,
            step = 0,
            due = maxOf(from.due, today) + daysLater(from, entryId) * DAY,
            // It counts against the day's new cards of the day it names.
            introducedAt = null,
        )
    }

    /**
     * How many days after [from] the copy is due: one week for a card with a short interval, up to two
     * months for a long one, and spread over that time by the word, so a learner with fifty shared cards
     * doesn't find fifty more waiting tomorrow.
     */
    private fun daysLater(from: BackupCard, entryId: String): Long {
        val interval = from.lastReview?.let { (from.due - it) / DAY } ?: 0
        val within = (interval / 2).coerceIn(SHORTEST, LONGEST)
        return 1 + (entryId + from.direction).hashCode().toLong().absoluteValue % within
    }

    private const val DAY = 86_400_000L
    private const val SHORTEST = 7L
    private const val LONGEST = 60L
    private const val NEW = "New"
    private const val REVIEW = "Review"
    private const val RELEARNING = "Relearning"
    private const val NONE = "None"
    private const val SHAKY = "Shaky"
}
