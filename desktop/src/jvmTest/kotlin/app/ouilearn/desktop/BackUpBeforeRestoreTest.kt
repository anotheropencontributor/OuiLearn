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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.runDesktopComposeUiTest
import app.ouilearn.core.lessons.LessonScore
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineItem
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.data.db.NoteEntity
import app.ouilearn.ui.Launch
import app.ouilearn.ui.platform.LocalOpenedBackup
import app.ouilearn.ui.platform.SystemScreenReader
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
            onNode(hasText("In the backup") and hasText("0 words started", substring = true)).assertExists()
            onNode(hasText("On this device") and hasText("0 words started")).assertExists()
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

    /** A double-click on a file while a session is open, and then on another before the first is answered. */
    @Test
    fun aBackupOpenedDuringASessionIsAskedAboutOnce() = withDesktopApp { app ->
        val notes = app.container.data.database.notes()
        val folder = Files.createTempDirectory("ouilearn-backup").toFile()
        val (first, second) = listOf("first", "second").map { name ->
            runBlocking {
                notes.upsert(listOf(NoteEntity("lx-chat-noun", name, 1700)))
                File(folder, "$name.ouilearn").also { app.container.backups.export(it.path, null) }
            }
        }
        runBlocking { notes.upsert(listOf(NoteEntity("lx-chat-noun", "here", 1600))) }
        runDesktopComposeUiTest(width = 412, height = 915) {
            var launch by mutableStateOf<Launch?>(Launch.Study)
            setContent { CompositionLocalProvider(LocalOpenedBackup provides app.openedBackup) { Screens(app, launch, onLaunchHandled = { launch = null }) } }
            fun shows(text: String) = onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()
            waitUntil("the session", 30_000) { shows("Show answer") }
            for (file in listOf(first, second)) {
                app.openedBackup.file = file.path
                launch = Launch.Page(4)
                waitUntil("the question", 30_000) { app.openedBackup.file == null && shows("Replace progress on this device?") }
                waitForIdle()
            }
            assertEquals("here", runBlocking { notes.all() }.single().text)
            onNodeWithText("Cancel").performClick()
            waitForIdle()
            onNodeWithText("Replace progress on this device?").assertDoesNotExist()
            assertEquals("here", runBlocking { notes.all() }.single().text)
        }
        folder.deleteRecursively()
    }

    /** From a restore back to what was there before it, by the row that comes with the first copy. */
    @Test
    fun settingsLeadBackToBeforeARestore() = withDesktopApp { app ->
        val notes = app.container.data.database.notes()
        val lessons = app.container.lessonProgress
        val backup = File(Files.createTempDirectory("ouilearn-backup").toFile(), "mine.ouilearn")
        runBlocking {
            notes.upsert(listOf(NoteEntity("lx-chat-noun", "a note", 1700)))
            app.container.backups.export(backup.path, null)
            lessons.record("a1-greetings", LessonScore(correct = 5, total = 5))
        }
        runDesktopComposeUiTest(width = 412, height = 915) {
            app.openedBackup.file = backup.path
            setContent { CompositionLocalProvider(LocalOpenedBackup provides app.openedBackup) { Screens(app, Launch.Page(4), onLaunchHandled = {}) } }
            fun waitFor(text: String) = waitUntil(text, 30_000) { onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty() }
            waitFor("Replace progress on this device?")
            onNodeWithText("Replace").performClick()
            waitUntil("restored", 60_000) { lessons.passed.isEmpty() && app.container.restoreCopies.value.size == 1 }
            onNode(hasText("Backups and data") and hasClickAction()).performScrollTo().performClick()
            waitFor("Go back to before a restore")
            onNode(hasText("Go back to before a restore") and hasClickAction()).performScrollTo().performClick()
            onNodeWithText("Bring it back").performClick()
            waitUntil("back again", 60_000) { lessons.passed == setOf("a1-greetings") }
            waitFor("Your earlier progress is back")
            assertEquals(2, app.container.restoreCopies.value.size)
        }
        backup.parentFile.deleteRecursively()
    }

    /** An **Undo** from before the restore would put the routines from then into what came back. */
    @Test
    fun aRestoreLeavesNoWayBackForWhatWasDoneBefore() = withDesktopApp { app ->
        val backup = File(Files.createTempDirectory("ouilearn-backup").toFile(), "mine.ouilearn")
        fun names() = runBlocking { app.container.settings.current() }.routinesInUse.map { it.name }
        runBlocking {
            app.container.settings.update { it.copy(routine = Routine(name = "Then", items = listOf(RoutineItem(RoutineKind.LeOuLa, 5)))) }
            app.container.backups.export(backup.path, null)
            app.container.settings.update { it.copy(routine = Routine(name = "Now", items = listOf(RoutineItem(RoutineKind.SmallWords, 5)))) }
            checkNotNull(app.container.routines.useBeside(Routine(name = "Club", items = listOf(RoutineItem(RoutineKind.Constructions, 5)))))
        }
        // With a screen reader the message stays until it is answered, and so it does here.
        SystemScreenReader.on = true
        try {
            runDesktopComposeUiTest(width = 412, height = 1600) {
                setContent { CompositionLocalProvider(LocalOpenedBackup provides app.openedBackup) { Screens(app, Launch.Page(4), onLaunchHandled = {}) } }
                fun waitFor(text: String) = waitUntil(text, 30_000) { onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty() }
                fun click(text: String) {
                    val button = (hasText(text) or hasContentDescription(text)) and hasClickAction()
                    waitUntil(text, 30_000) { onAllNodes(button).fetchSemanticsNodes().isNotEmpty() }
                    onAllNodes(button).onFirst().performClick()
                }
                listOf("Routine", "More options", "Pause").forEach(::click)
                waitFor("Undo")
                assertEquals(listOf<String?>("Club"), names())
                click("Back")
                app.openedBackup.file = backup.path
                waitFor("Replace progress on this device?")
                click("Replace")
                waitFor("Backup restored")
                waitUntil("nothing to undo", 5_000) { onAllNodes(hasText("Undo")).fetchSemanticsNodes().isEmpty() }
                assertEquals(listOf<String?>("Then"), names())
            }
        } finally {
            SystemScreenReader.on = false
        }
        backup.parentFile.deleteRecursively()
    }
}
