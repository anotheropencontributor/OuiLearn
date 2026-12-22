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

import androidx.room.AutoMigration
import androidx.room.ConstructedBy
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.RoomDatabaseConstructor
import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.execSQL

/**
 * Progress lives in this database, so it must never be rebuilt from scratch: every version bump
 * needs an [AutoMigration] or an entry in [MIGRATIONS], and `MigrationTest` checks that data
 * survives the trip from every exported schema in `data/schemas`.
 *
 * The app builds it on Android with `Room.databaseBuilder` and the file name [NAME]; tests and other
 * platforms pass a driver of their own (see `OuiDatabase.configure`).
 */
@Database(
    entities = [
        EntryEntity::class, CardEntity::class, ReviewEntity::class, EntryTopicEntity::class, NoteEntity::class,
        LessonRecordEntity::class, LessonMarkEntity::class, GenderMissEntity::class, ReadingDoneEntity::class,
        ReadingTodayEntity::class, RoutineDayEntity::class, ActivityCountEntity::class, GoalDayEntity::class,
        RestDayEntity::class, FreeNoteEntity::class, NoteLinkEntity::class, NoteWordEntity::class,
        NoteVersionEntity::class, DeletedNoteEntity::class,
    ],
    version = OuiDatabase.VERSION,
    exportSchema = true,
    autoMigrations = [
        AutoMigration(from = 1, to = 2),
        AutoMigration(from = 2, to = 3),
        // Adds the progress tables. ProgressMove fills them from the old preferences files.
        AutoMigration(from = 3, to = 4),
        // Adds goal_days, the days the daily goal was met. It starts empty and is filled from the reviews.
        AutoMigration(from = 4, to = 5),
        // Drops the unused index on entries.searchText. No table changes.
        AutoMigration(from = 5, to = 6),
        // Adds the tables of the learner's free notes, and rest_days, all empty. Lessons, marks, and texts read
        // get a date, empty for what is there.
        AutoMigration(from = 6, to = 7),
    ],
)
@ConstructedBy(OuiDatabaseConstructor::class)
abstract class OuiDatabase : RoomDatabase() {
    abstract fun entries(): EntryDao
    abstract fun cards(): CardDao
    abstract fun reviews(): ReviewDao
    abstract fun topics(): TopicDao
    abstract fun notes(): NoteDao
    abstract fun freeNotes(): FreeNoteDao
    abstract fun progress(): ProgressDao

    companion object {
        const val VERSION = 7
        const val NAME = "ouilearn.db"

        /** Hand-written migrations, for changes Room cannot work out on its own (renames, data moves). */
        val MIGRATIONS: Array<Migration> = arrayOf()

        /**
         * The most the write-ahead log keeps on disk once its changes are in the database file. Without
         * it, SQLite keeps the log at its largest size: the first install writes about 14 MB, which then
         * stayed beside the database on the desktop and iOS. Android's own SQLite already uses 512 KB.
         */
        const val WAL_LIMIT_BYTES = 512 * 1024

        /** The settings every copy of the database is built with, whatever the platform. */
        fun configure(builder: RoomDatabase.Builder<OuiDatabase>): RoomDatabase.Builder<OuiDatabase> =
            builder.addMigrations(*MIGRATIONS)

        /**
         * [driver], setting [WAL_LIMIT_BYTES] on every connection it opens, for the platforms that open
         * the database with the bundled SQLite. The limit belongs to each connection, and the writer is
         * the one that shrinks the log; Room's open callback only sees the first connection it opens,
         * which is a reader when the app's first query is a read.
         */
        fun limitWal(driver: SQLiteDriver): SQLiteDriver = WalLimitDriver(driver)
    }

    private class WalLimitDriver(private val driver: SQLiteDriver) : SQLiteDriver by driver {
        override fun open(fileName: String): SQLiteConnection =
            driver.open(fileName).also { it.execSQL("PRAGMA journal_size_limit = $WAL_LIMIT_BYTES") }
    }
}

/** Room generates this for each platform. */
@Suppress("KotlinNoActualForExpect")
expect object OuiDatabaseConstructor : RoomDatabaseConstructor<OuiDatabase> {
    override fun initialize(): OuiDatabase
}
