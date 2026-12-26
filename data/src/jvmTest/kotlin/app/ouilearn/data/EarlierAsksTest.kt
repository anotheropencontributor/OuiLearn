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

import app.ouilearn.core.backup.Backup
import app.ouilearn.core.backup.BackupActivity
import app.ouilearn.core.backup.BackupCodec
import app.ouilearn.data.db.ASKED
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.LISTED
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Words asked for before there were lists come before a list's, and a list's never come up among them. */
class EarlierAsksTest {
    @Test
    fun wordsAskedForBeforeListsComeFirstOnce() = runBlocking {
        val folder = tempDir()
        val app = AppData(
            database = memoryDatabase(), settingsStore = testSettingsStore(), assets = SourceAssets(), files = PathFiles, versionName = "test",
            store = { name -> FileKeyValueStore(File(folder, "$name.json").path) }, log = { message, e -> throw AssertionError(message, e) },
        )
        suspend fun card(id: String) = app.database.cards().forEntry(id).single { it.direction == Direction.Recognition }
        fun file(name: String) = File(folder, name).path
        try {
            app.start().join()
            assertTrue(app.progress.activity.asksRaised())
            val (asked, listed) = "lx-fromage-noun" to "lx-renard-noun"

            // From before 2.1.0: one priority, and no word about it.
            val old = Backup(createdAt = 1L, appVersion = "2.0.1", cards = listOf(card(asked).copy(priority = LISTED).toBackup()), reviews = emptyList(), activity = BackupActivity(genderRight = 4))
            File(file("old.ouilearn")).writeBytes(BackupCodec().encode(old))
            app.restore(file("old.ouilearn"), null)
            assertEquals(ASKED, card(asked).priority)

            // A list's word keeps its own place after another start, and in a backup made now.
            app.database.cards().upsertAll(listOf(card(listed).copy(priority = LISTED)))
            app.start().join()
            app.backups.export(file("new.ouilearn"), null)
            app.restore(file("new.ouilearn"), null)
            assertEquals(listOf(ASKED, LISTED), listOf(card(asked).priority, card(listed).priority))

            app.resetEverything()
            app.database.cards().upsertAll(listOf(card(listed).copy(priority = LISTED)))
            app.start().join()
            assertEquals(LISTED, card(listed).priority)
        } finally {
            app.quit()
            app.database.close()
        }
    }
}
