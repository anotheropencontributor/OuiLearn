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
import app.ouilearn.core.backup.BackupLesson
import app.ouilearn.core.lessons.LessonRecord
import app.ouilearn.core.lessons.LessonScore

/**
 * How progress filed under two IDs becomes one when an old ID is [renamed][IdTable.renamed] to an ID
 * the learner has also studied. It works on the backup records, the one form of progress every
 * platform shares, so every version of the app merges the same way.
 */
object ProgressMerge {

    /**
     * The card to keep when [moved] (from the old ID) lands on [current] (the same direction of the new
     * ID). A card the learner never touched gives way to one they did. Between two studied cards, the
     * one reviewed last wins, since it holds the newest memory state; then the one reviewed more often;
     * then [current]. Either way, a priority set on either card is kept, since the learner asked for
     * the word.
     */
    fun card(current: BackupCard, moved: BackupCard): BackupCard {
        val winner = when {
            !moved.touched -> current
            !current.touched -> moved
            (moved.lastReview ?: Long.MIN_VALUE) != (current.lastReview ?: Long.MIN_VALUE) ->
                if ((moved.lastReview ?: Long.MIN_VALUE) > (current.lastReview ?: Long.MIN_VALUE)) moved else current
            moved.reps > current.reps -> moved
            moved.flag != NO_FLAG && current.flag == NO_FLAG && current.state == NEW -> moved
            else -> current
        }
        return winner.copy(
            entryId = current.entryId,
            direction = current.direction,
            priority = maxOf(current.priority, moved.priority),
        )
    }

    /** Both notes, the current one first, so nothing the learner wrote is lost. One if it holds the other. */
    fun note(current: String, moved: String): String {
        val a = current.trim()
        val b = moved.trim()
        return when {
            holds(a, b) -> a
            holds(b, a) -> b
            else -> "$a\n\n$b"
        }
    }

    /**
     * Whether all of [short] is in [long]: as it is, or each of its paragraphs somewhere. Two devices
     * that join the same two notes can have them the other way round.
     */
    fun holds(long: String, short: String): Boolean {
        val wanted = short.trim()
        if (wanted in long) return true
        val paragraphs = long.paragraphs().toSet()
        return wanted.paragraphs().all { it in paragraphs }
    }

    private fun String.paragraphs(): List<String> = split(EMPTY_LINE).map { it.trim() }.filter { it.isNotEmpty() }

    private val EMPTY_LINE = Regex("""\n\s*\n""")

    /**
     * The better best score of the two, or the longer one of two as good, the most points, every run of both, the
     * latest run, and the first date it was done. Which of the two is [current] makes no difference.
     */
    fun lesson(current: BackupLesson, moved: BackupLesson): BackupLesson {
        val here = current.record.best
        val there = moved.record.best
        val best = if (there.beats(here) || (!here.beats(there) && there.total > here.total)) there else here
        val points = maxOf(current.record.points, moved.record.points)
        return current.copy(
            correct = best.correct,
            total = best.total,
            points = if (points > best.points) points else 0,
            runs = current.runs + moved.runs,
            lastRun = maxOf(current.lastRun, moved.lastRun),
            doneAt = when {
                !current.passed -> moved.doneAt
                !moved.passed -> current.doneAt
                else -> firstDone(current.doneAt, moved.doneAt)
            },
        )
    }

    private val BackupLesson.record: LessonRecord get() = LessonRecord(LessonScore(correct, total), runs, lastRun, kept = points)

    private val BackupLesson.passed: Boolean get() = record.passed

    /**
     * When something done twice was first done. One without a date was done before the app kept them, so
     * the other's date would be wrong.
     */
    fun firstDone(a: Long?, b: Long?): Long? = if (a == null || b == null) null else minOf(a, b)

    /** Started, flagged or prioritised, like `CardDao.touchedAmong` in the app. */
    val BackupCard.touched: Boolean
        get() = state != NEW || flag != NO_FLAG || priority != 0

    private const val NEW = "New"
    private const val NO_FLAG = "None"
}
