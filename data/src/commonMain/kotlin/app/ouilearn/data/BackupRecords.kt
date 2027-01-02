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

import app.ouilearn.core.backup.Backup
import app.ouilearn.core.backup.BackupCard
import app.ouilearn.core.backup.BackupReview
import app.ouilearn.core.srs.CardState
import app.ouilearn.data.db.CardEntity
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.Flag
import app.ouilearn.data.db.ReviewEntity

// Between the database rows and the backup records, which are the form of progress every platform
// shares (docs/DATA.md). An unknown name from a damaged or newer file falls back to a safe value.

internal fun CardEntity.toBackup() = BackupCard(
    entryId = entryId,
    direction = direction.key,
    state = state.name,
    step = step,
    stability = stability,
    difficulty = difficulty,
    due = due,
    lastReview = lastReview,
    reps = reps,
    lapses = lapses,
    flag = flag.name,
    introducedAt = introducedAt,
    priority = priority,
)

/** How many words a learner with this backup had started. */
internal val Backup.wordsStarted: Int get() = cards.filter { it.isStarted }.distinctBy { it.entryId }.size

/** Whether the card has been answered or sorted, as the counts of words started go by. */
internal val BackupCard.isStarted: Boolean get() = state != CardState.New.name || flag == Flag.Mastered.name

internal fun BackupCard.toEntityOrNull(): CardEntity? {
    val dir = Direction.entries.firstOrNull { it.key == direction } ?: return null
    return CardEntity(
        entryId = entryId,
        direction = dir,
        state = CardState.entries.firstOrNull { it.name == state } ?: CardState.New,
        step = step.coerceAtLeast(0),
        // A hand-edited or damaged file must not give the scheduler a negative or infinite memory.
        stability = if (stability.isFinite()) stability.coerceAtLeast(0.0) else 0.0,
        difficulty = if (difficulty.isFinite()) difficulty.coerceIn(0.0, 10.0) else 0.0,
        due = due,
        lastReview = lastReview,
        reps = reps.coerceAtLeast(0),
        lapses = lapses.coerceAtLeast(0),
        flag = Flag.entries.firstOrNull { it.name == flag } ?: Flag.None,
        introducedAt = introducedAt,
        priority = priority.coerceAtLeast(0),
    )
}

internal fun ReviewEntity.toBackup() = BackupReview(
    entryId = entryId,
    direction = direction.key,
    reviewedAt = reviewedAt,
    rating = rating,
    stateBefore = stateBefore.name,
    intervalMinutes = intervalMinutes,
    durationMs = durationMs,
)

internal fun BackupReview.toEntityOrNull(): ReviewEntity? {
    val dir = Direction.entries.firstOrNull { it.key == direction } ?: return null
    return ReviewEntity(
        entryId = entryId,
        direction = dir,
        reviewedAt = reviewedAt,
        rating = rating.coerceIn(1, 4),
        stateBefore = CardState.entries.firstOrNull { it.name == stateBefore } ?: CardState.Review,
        intervalMinutes = intervalMinutes,
        // The minutes studied are a sum of these, and one too large would keep Today and Progress from opening.
        durationMs = durationMs.coerceIn(0, MOST_MS),
    )
}

/** A day. No answer takes longer. */
private const val MOST_MS = 86_400_000L
