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
    /** Saves every change the learner makes, here and in the repositories. */
    val writer = ProgressWriter(scope)
    val activity = ActivityProgress(db, writer, today)
    val lessons = LessonProgress(db, writer, onDone = activity::recordPassed)
    val gender = GenderHistory(db, writer)

    /** Reads every store from the database. With [keepUnsaved], what the learner did since is done again on top. */
    suspend fun load(keepUnsaved: Boolean = false) {
        lessons.load(keepUnsaved)
        gender.load(keepUnsaved)
        activity.load(keepUnsaved)
    }

    /**
     * Runs a change that writes the stores' tables itself, such as a restore inside its
     * transaction, once every earlier save is done and with no save in between, then reads the
     * stores back so the screens show what was written. [all] says that it replaces everything, as
     * a restore or a reset does; see [ProgressWriter.exclusive]. Otherwise what the learner does while
     * [block] runs stays, a lesson finished just then for one.
     */
    suspend fun <R> replacing(all: Boolean = false, block: suspend () -> R): R =
        // Only after it worked: a change that failed left the tables alone, and the stores can hold
        // something the tables still miss.
        writer.exclusive(replacesAll = all) { block().also { load(keepUnsaved = !all) } }

    /** Waits until every change so far is saved, or has been tried. */
    suspend fun flush() {
        writer.retry()
    }
}
