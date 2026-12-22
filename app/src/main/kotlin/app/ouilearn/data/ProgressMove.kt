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

import android.content.Context
import android.content.SharedPreferences
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.data.GenderHistory.Companion.toRows
import app.ouilearn.data.db.ActivityCountEntity
import app.ouilearn.data.db.LessonMarkEntity
import app.ouilearn.data.db.LessonRecordEntity
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.db.ReadingDoneEntity
import app.ouilearn.data.db.ReadingTodayEntity
import app.ouilearn.data.db.RoutineDayEntity
import app.ouilearn.data.db.writeTransaction

/**
 * Copies lesson scores, missed genders and practice counts from the preferences files where
 * versions before 1.0.0-rc.12 kept them into the database, once, on the first start after the
 * update. The files are left as they were, with a flag saying they were copied, so a later start
 * never copies them again over newer progress.
 *
 * The flag lives in a different file from the database, so it can fail to save after the copy
 * did. The copy therefore also checks the database itself: it runs only while every progress
 * table is empty, which is only true before the first copy, since the copy and every later save
 * write in the same tables.
 */
class ProgressMove(private val context: Context, private val db: OuiDatabase) {
    /** Copies what has not been copied yet. Safe to run on every start: with nothing to copy it only reads three small files. */
    suspend fun run() {
        val lessons = prefs(LESSONS)
        val gender = prefs(GENDER)
        val activity = prefs(ACTIVITY)
        val pending = listOf(lessons, gender, activity).filter { it.all.isNotEmpty() && !it.getBoolean(MOVED, false) }
        if (pending.isEmpty()) return
        val dao = db.progress()
        db.writeTransaction {
            // Progress already in the database means the copy ran before and only its flag was
            // lost, or the learner has carried on since: either way the files are older.
            if (hasProgress()) return@writeTransaction
            // Each copy replaces its tables whole, so a copy cut short and run again gives the same result.
            if (lessons in pending) dao.replaceLessons(lessonRecords(lessons), lessonMarks(lessons))
            if (gender in pending) dao.replaceGenderMissed(missedGenders(gender).toRows())
            if (activity in pending) {
                val s = activityState(activity)
                dao.replaceActivity(
                    counts = ActivityProgress.toCounts(s).map { (name, value) -> ActivityCountEntity(name, value) },
                    readingsDone = s.totals.readingsDone.map { ReadingDoneEntity(it) },
                    readingsToday = s.readToday.map(::ReadingTodayEntity),
                    routineDays = s.routineDays.map(::RoutineDayEntity),
                    // Filled from the reviews on the first study day, like every database from before them.
                    goalDays = emptyList(),
                    restDays = emptyList(),
                )
            }
        }
        // Written at once, not in the background, so the next start can skip reading the database.
        // If it fails, that check above still keeps the files from being copied again.
        pending.forEach { prefs -> repeat(2) { if (prefs.edit().putBoolean(MOVED, true).commit()) return@forEach } }
    }

    private suspend fun hasProgress(): Boolean {
        val dao = db.progress()
        return dao.lessonRecords().isNotEmpty() || dao.lessonMarks().isNotEmpty() || dao.genderMissed().isNotEmpty() ||
            dao.activityCounts().isNotEmpty() || dao.readingsDone().isNotEmpty() || dao.readingsToday().isNotEmpty() ||
            dao.routineDays().isNotEmpty()
    }

    private fun prefs(name: String) = context.getSharedPreferences(name, Context.MODE_PRIVATE)

    internal companion object {
        // The files' names and keys are stored names: see docs/DATA.md.
        const val LESSONS = "lessons"
        const val GENDER = "gender"
        const val ACTIVITY = "activity_progress"
        const val MOVED = "moved_to_database"

        fun lessonRecords(prefs: SharedPreferences): List<LessonRecordEntity> =
            prefs.getString("records", null).orEmpty().lineSequence().mapNotNull { line ->
                val p = line.split('|')
                if (p.size != 5 || !LessonProgress.validId(p[0])) return@mapNotNull null
                val correct = p[1].toIntOrNull() ?: return@mapNotNull null
                val total = p[2].toIntOrNull() ?: return@mapNotNull null
                LessonRecordEntity(p[0], correct, total, p[3].toIntOrNull() ?: 1, p[4].toLongOrNull() ?: 0L)
            }.associateBy { it.lessonId }.values.toList()

        fun lessonMarks(prefs: SharedPreferences): List<LessonMarkEntity> =
            prefs.getString("marks", null).orEmpty().lineSequence().mapNotNull { line ->
                val p = line.split('|')
                if (p.size != 2 || !LessonProgress.validId(p[0])) null else LessonMarkEntity(p[0], p[1] == "1")
            }.associateBy { it.lessonId }.values.toList()

        fun missedGenders(prefs: SharedPreferences): List<String> =
            prefs.getStringSet("missed", emptySet()).orEmpty().filter { it.isNotBlank() }.sorted().takeLast(GenderHistory.MAX)

        fun activityState(prefs: SharedPreferences): ActivityProgress.State {
            // The counts were saved with the same names the database uses; only their types differ.
            val counts = buildMap {
                for (name in listOf(ActivityProgress.GENDER, ActivityProgress.MISTAKES, ActivityProgress.SITUATIONS, ActivityProgress.CONJUGATION)) {
                    put(name, prefs.getInt(name, 0).toLong())
                }
                RoutineKind.entries.forEach { put(ActivityProgress.DAY_PREFIX + it.name, prefs.getInt(ActivityProgress.DAY_PREFIX + it.name, 0).toLong()) }
                for (name in listOf(ActivityProgress.DAY, ActivityProgress.READ_TODAY_DAY, ActivityProgress.CELEBRATED)) {
                    if (prefs.contains(name)) put(name, prefs.getLong(name, Long.MIN_VALUE))
                }
            }
            return ActivityProgress.fromCounts(
                counts,
                readingsDone = prefs.getStringSet("readings", emptySet()).orEmpty().toSet(),
                readToday = prefs.getStringSet("read_today", emptySet()).orEmpty().toSet(),
                routineDays = prefs.getStringSet("routine_days", emptySet()).orEmpty().mapNotNullTo(HashSet()) { it.toLongOrNull() },
            )
        }
    }
}
