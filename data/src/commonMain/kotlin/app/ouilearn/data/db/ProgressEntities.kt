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

package app.ouilearn.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

// Progress outside flashcards, in the database since version 4 (1.0.0-rc.12). Before, each lived in
// an Android preferences file; ProgressMove copies them over on the first start. Table and column
// names, and the names in activity_counts, are stored names: see docs/DATA.md.

/** The best run of a finished lesson. */
@Entity(tableName = "lesson_records")
data class LessonRecordEntity(
    @PrimaryKey val lessonId: String,
    val correct: Int,
    val total: Int,
    val runs: Int,
    val lastRun: Long,
    /** When the first run good enough to finish it ended. Null for one finished before version 7. */
    val doneAt: Long? = null,
    /** The points of an earlier best run that gave more than this one. Null without one, and before version 9. */
    val points: Int? = null,
)

/** A lesson marked done or not done by hand, over what its runs say. */
@Entity(tableName = "lesson_marks")
data class LessonMarkEntity(
    @PrimaryKey val lessonId: String,
    val done: Boolean,
    /** When it was marked. Null for one marked before version 7. */
    val markedAt: Long? = null,
)

/**
 * A noun answered wrong in Le or la, until it is answered right. [seq] orders them, newest highest,
 * and the oldest go first past the limit.
 */
@Entity(tableName = "gender_missed")
data class GenderMissEntity(
    @PrimaryKey val entryId: String,
    val seq: Long,
)

/** A text read to the end or marked read. */
@Entity(tableName = "readings_done")
data class ReadingDoneEntity(
    @PrimaryKey val readingId: String,
    /** When it was marked as read. Null for texts read before version 7. */
    val doneAt: Long? = null,
)

/** A text opened on the study day in activity_counts' `read_today_day`, so it counts once for the routine. */
@Entity(tableName = "readings_today")
data class ReadingTodayEntity(
    @PrimaryKey val readingId: String,
)

/** A study day (an epoch day) on which the whole routine was done. */
@Entity(tableName = "routine_days")
data class RoutineDayEntity(
    @PrimaryKey val day: Long,
)

/**
 * A study day (an epoch day) on which the daily goal was met, kept as it happened, so changing the
 * goal later doesn't rewrite the streak. Days up to activity_counts' `goal_checked` are complete.
 */
@Entity(tableName = "goal_days")
data class GoalDayEntity(
    @PrimaryKey val day: Long,
)

/**
 * A study day (an epoch day) on which the routine asked for nothing, kept as it happened, so changing
 * the routine later doesn't rewrite the routine's streak. Days up to activity_counts' `rest_checked`
 * are complete.
 */
@Entity(tableName = "rest_days")
data class RestDayEntity(
    @PrimaryKey val day: Long,
)

/** A named number: practice totals, today's routine counts and the day they are for. */
@Entity(tableName = "activity_counts")
data class ActivityCountEntity(
    @PrimaryKey val name: String,
    val value: Long,
)
