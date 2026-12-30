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

/**
 * The questions Small words and the Common mistakes mix have asked at the learner's level, by key, and the
 * stories Which tense? has told at any level, by ID, with the latest at the end. It puts those not asked yet
 * first, and shows when a level has nothing new left. It says nothing about what the learner knows, so it
 * isn't in backups, and a restore starts it afresh.
 */
class AskedQuestions(private val prefs: KeyValueStore) {
    fun of(trainer: Trainer): List<String> = prefs.string(trainer.name)?.split('\n').orEmpty()

    fun add(trainer: Trainer, keys: Collection<String>): Unit = locked(this) {
        if (keys.isEmpty()) return@locked
        val now = keys.toSet()
        prefs.edit { putString(trainer.name, (of(trainer).filter { it !in now } + now).takeLast(MAX).joinToString("\n")) }
    }

    fun clear() = prefs.edit { clear() }

    companion object {
        /** More than any trainer asks at a level and the two beside it. */
        const val MAX = 2_000
    }
}
