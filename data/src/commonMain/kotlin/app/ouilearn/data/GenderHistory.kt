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

import app.ouilearn.core.progress.IdTable
import app.ouilearn.data.db.GenderMissEntity
import app.ouilearn.data.db.OuiDatabase

/**
 * Words missed in the le or la trainer, so the next round brings them back. A word leaves the
 * list once it is answered right. The trainer keeps nothing else: it never touches flashcards.
 * Kept in the database (gender_missed), oldest first, and in memory for the trainer.
 */
class GenderHistory(private val db: OuiDatabase, private val writer: ProgressWriter) {
    /** Missed IDs, oldest first. */
    private var missed: List<String> = emptyList()

    /** The answers in [missed] that aren't in the database yet, oldest first. */
    private val unsaved = ArrayList<(List<String>) -> List<String>>()

    /** Reads what is saved; see [ActivityProgress.load]. */
    suspend fun load(keepUnsaved: Boolean = false) {
        val saved = read()
        locked(this) {
            if (!keepUnsaved) unsaved.clear()
            missed = unsaved.fold(saved) { ids, next -> next(ids) }
        }
    }

    fun missed(): Set<String> = locked(this) { missed.toSet() }

    fun record(id: String, correct: Boolean) {
        if (id.isNotBlank()) change { ids -> if (correct) ids - id else (ids - id + id).takeLast(MAX) }
    }

    /** Files a miss of the word [from] under [to], once their two cards are one. False when there is none. */
    fun move(from: String, to: String): Boolean = change { ids -> if (from in ids) ids.map { if (it == from) to else it }.distinct() else ids }

    /** False when it changes nothing. */
    private fun change(answer: (List<String>) -> List<String>): Boolean = locked(this) {
        val next = answer(missed)
        if (next == missed) return@locked false
        missed = next
        unsaved += answer
        writer.write("gender") {
            val (now, changes) = locked(this) { missed to unsaved.size }
            db.progress().replaceGenderMissed(now.toRows())
            locked(this) { unsaved.subList(0, changes).clear() }
        }
        true
    }

    /** Clears the list in the database only; call it through [Progress.replacing]. */
    suspend fun clear() = db.progress().replaceGenderMissed(emptyList())

    /** Replaces the whole list with a backup's, in the database only; see [clear]. */
    suspend fun replace(ids: Collection<String>) {
        db.progress().replaceGenderMissed(ids.filter { it.isNotBlank() }.distinct().takeLast(MAX).toRows())
    }

    /** Files missed words under the current IDs of renamed entries, in the database only; see [clear]. */
    suspend fun rename(table: IdTable) {
        val ids = read()
        if (ids.any(table::isOld)) replace(ids.map(table::current))
    }

    /**
     * Adds [copies] of missed words (the word to its copy) right after each, as far as there is room, so
     * that none pushes out an older miss. In the database only; see [clear].
     */
    suspend fun copy(copies: Map<String, String>) {
        val ids = read()
        val added = ids.mapNotNull { copies[it] }.distinct().filter { it !in ids }.take((MAX - ids.size).coerceAtLeast(0))
        if (added.isNotEmpty()) replace(ids.flatMap { listOfNotNull(it, copies[it]?.takeIf { to -> to in added }) })
    }

    private suspend fun read(): List<String> = db.progress().genderMissed().map { it.entryId }

    companion object {
        const val MAX = 200

        fun List<String>.toRows() = mapIndexed { i, id -> GenderMissEntity(id, i.toLong()) }
    }
}
