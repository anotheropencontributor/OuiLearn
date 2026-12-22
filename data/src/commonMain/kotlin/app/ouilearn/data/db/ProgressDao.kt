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

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

/**
 * Lesson scores, missed genders and practice counts. Each list is small (a few hundred rows at
 * most), so the stores save a whole list at once: one transaction, and the newest state always wins.
 */
@Dao
interface ProgressDao {
    @Query("SELECT * FROM lesson_records")
    suspend fun lessonRecords(): List<LessonRecordEntity>

    @Query("SELECT * FROM lesson_marks")
    suspend fun lessonMarks(): List<LessonMarkEntity>

    @Query("SELECT * FROM gender_missed ORDER BY seq, entryId")
    suspend fun genderMissed(): List<GenderMissEntity>

    @Query("SELECT * FROM readings_done")
    suspend fun readingsDone(): List<ReadingDoneEntity>

    @Query("SELECT readingId FROM readings_today")
    suspend fun readingsToday(): List<String>

    @Query("SELECT day FROM routine_days")
    suspend fun routineDays(): List<Long>

    @Query("SELECT * FROM activity_counts")
    suspend fun activityCounts(): List<ActivityCountEntity>

    @Query("SELECT day FROM goal_days")
    suspend fun goalDays(): List<Long>

    @Query("SELECT day FROM goal_days")
    fun observeGoalDays(): Flow<List<Long>>

    @Query("SELECT day FROM rest_days")
    suspend fun restDays(): List<Long>

    /** One of the named numbers in activity_counts, or null while it isn't set. */
    @Query("SELECT value FROM activity_counts WHERE name = :name")
    fun observeCount(name: String): Flow<Long?>

    @Insert
    suspend fun insertLessonRecords(rows: List<LessonRecordEntity>)

    @Insert
    suspend fun insertLessonMarks(rows: List<LessonMarkEntity>)

    @Insert
    suspend fun insertGenderMissed(rows: List<GenderMissEntity>)

    @Insert
    suspend fun insertReadingsDone(rows: List<ReadingDoneEntity>)

    @Insert
    suspend fun insertReadingsToday(rows: List<ReadingTodayEntity>)

    @Insert
    suspend fun insertRoutineDays(rows: List<RoutineDayEntity>)

    @Insert
    suspend fun insertActivityCounts(rows: List<ActivityCountEntity>)

    @Insert
    suspend fun insertGoalDays(rows: List<GoalDayEntity>)

    @Insert
    suspend fun insertRestDays(rows: List<RestDayEntity>)

    @Query("DELETE FROM lesson_records")
    suspend fun clearLessonRecords()

    @Query("DELETE FROM lesson_marks")
    suspend fun clearLessonMarks()

    @Query("DELETE FROM gender_missed")
    suspend fun clearGenderMissed()

    @Query("DELETE FROM readings_done")
    suspend fun clearReadingsDone()

    @Query("DELETE FROM readings_today")
    suspend fun clearReadingsToday()

    @Query("DELETE FROM routine_days")
    suspend fun clearRoutineDays()

    @Query("DELETE FROM activity_counts")
    suspend fun clearActivityCounts()

    @Query("DELETE FROM goal_days")
    suspend fun clearGoalDays()

    @Query("DELETE FROM rest_days")
    suspend fun clearRestDays()

    @Transaction
    suspend fun replaceLessons(records: List<LessonRecordEntity>, marks: List<LessonMarkEntity>) {
        clearLessonRecords()
        insertLessonRecords(records)
        clearLessonMarks()
        insertLessonMarks(marks)
    }

    @Transaction
    suspend fun replaceGenderMissed(rows: List<GenderMissEntity>) {
        clearGenderMissed()
        insertGenderMissed(rows)
    }

    @Transaction
    suspend fun replaceActivity(
        counts: List<ActivityCountEntity>,
        readingsDone: List<ReadingDoneEntity>,
        readingsToday: List<ReadingTodayEntity>,
        routineDays: List<RoutineDayEntity>,
        goalDays: List<GoalDayEntity>,
        restDays: List<RestDayEntity>,
    ) {
        clearActivityCounts()
        insertActivityCounts(counts)
        clearReadingsDone()
        insertReadingsDone(readingsDone)
        clearReadingsToday()
        insertReadingsToday(readingsToday)
        clearRoutineDays()
        insertRoutineDays(routineDays)
        clearGoalDays()
        insertGoalDays(goalDays)
        clearRestDays()
        insertRestDays(restDays)
    }
}
