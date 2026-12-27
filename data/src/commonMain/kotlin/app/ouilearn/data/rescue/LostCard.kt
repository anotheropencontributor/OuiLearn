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

package app.ouilearn.data.rescue

import app.ouilearn.core.srs.CardState
import app.ouilearn.core.srs.Fsrs
import app.ouilearn.core.srs.Memory
import app.ouilearn.core.srs.Rating
import app.ouilearn.data.StudyRepository
import app.ouilearn.data.StudyRepository.Companion.MASTERED_STABILITY
import app.ouilearn.data.StudyRepository.Companion.SHAKY_SPREAD_DAYS
import app.ouilearn.data.StudyRepository.Companion.SHAKY_STABILITY
import app.ouilearn.data.db.CardEntity
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.Flag
import app.ouilearn.data.db.ReviewEntity

/**
 * What the indexes still hold of a card whose own row is damaged, or from [before] the learner started it. They
 * have it under its [number]. Null for what can't be read there either.
 */
internal class LostCard(
    val entryId: String,
    val direction: Direction,
    var state: CardState? = null,
    var due: Long? = null,
    var introducedAt: Long? = null,
    val before: CardEntity? = null,
    val number: Long? = null,
) {
    val started: Boolean get() = state != null && state != CardState.New

    /**
     * The card as its [reviews] leave it: the scheduler goes through them once more, from the first. Without
     * any, a started card can only have been marked by the learner, and [other], the word's card in another
     * direction, has the same mark. Null for one that has nothing to say, and then starts as new.
     */
    fun rebuilt(reviews: List<ReviewEntity>, other: CardEntity?, fsrs: Fsrs, now: Long): CardEntity? =
        started(reviews, other, fsrs, now)?.copy(priority = before?.priority ?: 0)

    private fun started(reviews: List<ReviewEntity>, other: CardEntity?, fsrs: Fsrs, now: Long): CardEntity? {
        val mark = other?.flag ?: Flag.None
        if (reviews.isNotEmpty()) return answered(reviews.inOrder(), fsrs).copy(flag = mark)
        if (!started) return if (mark == Flag.None || before != null) null else CardEntity(entryId, direction, flag = mark)
        val due = due ?: now
        // A word marked as known comes back after half a year, and one marked Not sure within days.
        val known = if (mark == Flag.None) due - now > (SHAKY_SPREAD_DAYS + 1) * Fsrs.DAY_MS else mark == Flag.Mastered
        val stability = if (known) MASTERED_STABILITY else SHAKY_STABILITY
        return CardEntity(
            entryId = entryId,
            direction = direction,
            state = CardState.Review,
            stability = stability,
            difficulty = if (known) 2.0 else 6.0,
            due = due,
            lastReview = (due - (stability * Fsrs.DAY_MS).toLong()).coerceIn(0, now),
            flag = if (known) Flag.Mastered else Flag.Shaky,
            introducedAt = introducedAt,
        )
    }

    private fun answered(reviews: List<ReviewEntity>, fsrs: Fsrs): CardEntity {
        val last = reviews.last()
        val memory = reviews.fold(Memory()) { memory, review ->
            fsrs.review(memory, Rating.entries.first { it.grade == review.rating }, review.reviewedAt, fuzz = false).memory
        }
        return CardEntity(entryId, direction, introducedAt = introducedAt ?: reviews.first().reviewedAt.takeIf { reviews.first().stateBefore == CardState.New })
            .withMemory(memory.copy(due = due?.takeIf { it >= last.reviewedAt } ?: last.nextTime))
    }
}

/**
 * This card as the [later] answers leave it, for one that a page from earlier still has as it was before
 * them. The indexes have it in [state] and come back at [due], which is right also where the learner marked
 * the word after the last answer. Null where they can't say.
 */
internal fun CardEntity.after(later: List<ReviewEntity>, state: CardState?, due: Long?, fsrs: Fsrs): CardEntity {
    val answers = later.inOrder()
    val last = answers.last()
    val answered = answers.fold(this) { card, review ->
        val rating = Rating.entries.first { it.grade == review.rating }
        StudyRepository.answered(card, fsrs.review(card.memory(), rating, review.reviewedAt, fuzz = false).memory, rating)
    }
    if (due == null || due < last.reviewedAt) return answered.copy(due = last.nextTime)
    val isMarked = due - last.nextTime !in -MINUTE..MINUTE && state == CardState.Review
    return if (isMarked) answered.copy(state = CardState.Review, step = 0, due = due) else answered.copy(due = due)
}

/** Each once: a page from before a restore has answers that are elsewhere too. */
private fun List<ReviewEntity>.inOrder() = sortedBy { it.reviewedAt }.distinctBy { it.reviewedAt }

/** The interval that was given is in the review, so a card is due when the learner was told. */
private val ReviewEntity.nextTime: Long get() = reviewedAt + intervalMinutes * MINUTE

private const val MINUTE = 60_000L
