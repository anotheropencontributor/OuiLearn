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

import app.ouilearn.data.db.OuiDatabase
import kotlinx.coroutines.CoroutineScope

/**
 * The learner's progress outside flashcards: lesson scores, missed genders and practice counts.
 * Each store answers from memory and saves in the background through one [ProgressWriter].
 */
class Progress(db: OuiDatabase, scope: CoroutineScope, today: () -> Long = { todayEpochDay() }) {
    private val writer = ProgressWriter(scope)
    val lessons = LessonProgress(db, writer)
    val gender = GenderHistory(db, writer)
    val activity = ActivityProgress(db, writer, today)

    /** Reads every store from the database. */
    suspend fun load() {
        lessons.load()
        gender.load()
        activity.load()
    }

    /**
     * Runs a change that writes the stores' tables itself, such as a restore inside its
     * transaction, once every earlier save is done and with no save in between, then reads the
     * stores back so the screens show what was written.
     */
    suspend fun <R> replacing(block: suspend () -> R): R = writer.exclusive {
        try {
            block()
        } finally {
            load()
        }
    }

    /** Waits until every change so far is saved. */
    suspend fun flush() = writer.flush()

    /** True while a change couldn't be saved yet (a full disk, say) and is waiting to be tried again. */
    val unsaved = writer.unsaved
}
