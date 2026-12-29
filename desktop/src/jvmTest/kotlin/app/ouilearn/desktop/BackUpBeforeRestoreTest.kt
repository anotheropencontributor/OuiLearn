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

package app.ouilearn.desktop

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import app.ouilearn.data.db.NoteEntity
import app.ouilearn.ui.Launch
import app.ouilearn.ui.platform.LocalOpenedBackup
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking

/** A restore replaces the progress here, so the question about it leads to an export too. */
@OptIn(ExperimentalTestApi::class)
class BackUpBeforeRestoreTest {
    @Test
    fun theQuestionLeadsToAnExportAndNothingIsReplaced() = withDesktopApp { app ->
        val notes = app.container.data.database.notes()
        val backup = File(Files.createTempDirectory("ouilearn-backup").toFile(), "mine.ouilearn")
        runBlocking {
            notes.upsert(listOf(NoteEntity("lx-chat-noun", "older", 1700)))
            app.container.backups.export(backup.path, null)
            notes.upsert(listOf(NoteEntity("lx-chat-noun", "newer", 1800)))
        }
        runDesktopComposeUiTest(width = 412, height = 915) {
            app.openedBackup.file = backup.path
            setContent { CompositionLocalProvider(LocalOpenedBackup provides app.openedBackup) { Screens(app, Launch.Page(4), onLaunchHandled = {}) } }
            fun waitFor(text: String) = waitUntil(text, 30_000) { onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty() }
            waitFor("Replace progress on this device?")
            onNode(hasText("Export a backup first") and hasClickAction()).performClick()
            waitFor("Protect with a password")
            onNodeWithText("Choose file").assertExists()
            onNodeWithText("Replace progress on this device?").assertDoesNotExist()
            onNodeWithText("Cancel").performClick()
            waitForIdle()
            // The file is picked again for the restore.
            onNodeWithText("Replace progress on this device?").assertDoesNotExist()
            assertEquals("newer", runBlocking { notes.all() }.single().text)
        }
        backup.parentFile.deleteRecursively()
    }
}
