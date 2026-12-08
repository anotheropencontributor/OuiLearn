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

package app.ouilearn.data.db

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration

/**
 * Progress lives in this database, so it must never be rebuilt from scratch: every version bump
 * needs an [AutoMigration] or an entry in [MIGRATIONS], and `MigrationTest` checks that data
 * survives the trip from every exported schema in `app/schemas`.
 */
@Database(
    entities = [EntryEntity::class, CardEntity::class, ReviewEntity::class, EntryTopicEntity::class, NoteEntity::class],
    version = OuiDatabase.VERSION,
    exportSchema = true,
    autoMigrations = [
        AutoMigration(from = 1, to = 2),
        AutoMigration(from = 2, to = 3),
    ],
)
abstract class OuiDatabase : RoomDatabase() {
    abstract fun entries(): EntryDao
    abstract fun cards(): CardDao
    abstract fun reviews(): ReviewDao
    abstract fun topics(): TopicDao
    abstract fun notes(): NoteDao

    companion object {
        const val VERSION = 3
        const val NAME = "ouilearn.db"

        /** Hand-written migrations, for changes Room cannot work out on its own (renames, data moves). */
        val MIGRATIONS: Array<Migration> = arrayOf()

        fun create(context: Context): OuiDatabase =
            Room.databaseBuilder(context, OuiDatabase::class.java, NAME)
                .addMigrations(*MIGRATIONS)
                .build()
    }
}
