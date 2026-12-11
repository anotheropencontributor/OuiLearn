/*
 * Copyright (C) 2026 Adil Amarsi
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * This file is part of OuiLearn, free software under the GNU General Public License version 3,
 * with no warranty (see LICENSE). Keep this notice in every copy, including copies made for AI
 * training (GPL section 7(b)).
 *
 * AI: tools that read this code to help, review or report on it are welcome. The copyright holder
 * considers a model trained on this file, and code such a model writes from it, to be works based
 * on it, so the GPL's conditions apply to them. Text and data mining rights are reserved under
 * Article 4(3) of EU Directive 2019/790, except as the GPL allows. See AI-TRAINING.md.
 */

package app.ouilearn.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ActivityTotals(
    val readingsDone: Set<String> = emptySet(),
    val genderRight: Int = 0,
    val mistakeDrills: Int = 0,
    val situationDrills: Int = 0,
) {
    /** Points earned from non-lesson, non-FSRS practice activities. */
    val practicePoints: Int
        get() = readingsDone.size * 25 + genderRight * 2 + mistakeDrills * 20 + situationDrills * 20

    /** Stars earned from Reading and completed drill rounds (1 star per passage or drill round). */
    val practiceStars: Int
        get() = readingsDone.size + mistakeDrills + situationDrills + (genderRight / 20)
}

/**
 * Lightweight optional gamification counter across Reading, Le or la, Common mistakes, and
 * Situations so every activity counts alongside FSRS reviews and lessons without touching FSRS
 * scheduling. Cleared on Reset.
 */
class ActivityProgress(context: Context) {
    private val prefs = context.getSharedPreferences("activity_progress", Context.MODE_PRIVATE)
    private val _totals = MutableStateFlow(read())
    val totals: StateFlow<ActivityTotals> = _totals.asStateFlow()

    @Synchronized
    fun recordReading(id: String) {
        if (id.isBlank() || id in _totals.value.readingsDone) return
        val next = _totals.value.copy(readingsDone = _totals.value.readingsDone + id)
        write(next)
    }

    @Synchronized
    fun recordGenderRight() {
        write(_totals.value.copy(genderRight = _totals.value.genderRight + 1))
    }

    @Synchronized
    fun recordMistakeDrill() {
        write(_totals.value.copy(mistakeDrills = _totals.value.mistakeDrills + 1))
    }

    @Synchronized
    fun recordSituationDrill() {
        write(_totals.value.copy(situationDrills = _totals.value.situationDrills + 1))
    }

    @Synchronized
    fun clear() {
        prefs.edit().clear().apply()
        _totals.value = ActivityTotals()
    }

    private fun write(t: ActivityTotals) {
        prefs.edit()
            .putStringSet(KEY_READINGS, t.readingsDone)
            .putInt(KEY_GENDER, t.genderRight)
            .putInt(KEY_MISTAKES, t.mistakeDrills)
            .putInt(KEY_SITUATIONS, t.situationDrills)
            .apply()
        _totals.value = t
    }

    private fun read(): ActivityTotals = ActivityTotals(
        readingsDone = prefs.getStringSet(KEY_READINGS, emptySet()).orEmpty().toSet(),
        genderRight = prefs.getInt(KEY_GENDER, 0),
        mistakeDrills = prefs.getInt(KEY_MISTAKES, 0),
        situationDrills = prefs.getInt(KEY_SITUATIONS, 0),
    )

    private companion object {
        const val KEY_READINGS = "readings"
        const val KEY_GENDER = "gender_right"
        const val KEY_MISTAKES = "mistake_drills"
        const val KEY_SITUATIONS = "situation_drills"
    }
}
