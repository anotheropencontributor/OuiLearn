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
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import app.ouilearn.core.srs.CardState
import app.ouilearn.data.Settings
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.NoteEntity
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.db.ReviewEntity
import app.ouilearn.ui.Launch
import app.ouilearn.ui.components.DamagedPage
import app.ouilearn.ui.platform.LocalOpenedBackup
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.file.Files
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/** What the app says when it can't open, where it used to end without a window, and the ways on from there. */
@OptIn(ExperimentalTestApi::class)
class StartProblemTest {
    private val before = Locale.getDefault()
    private val folder = Files.createTempDirectory("ouilearn-start").toFile()
    private val data = File(folder, "data")
    private val database = File(data, OuiDatabase.NAME)

    @BeforeTest
    fun english() = Locale.setDefault(Locale.UK)

    @AfterTest
    fun restore() {
        Locale.setDefault(before)
        folder.deleteRecursively()
    }

    /** The database stays open: a page on screen can be reading from it, and SQLite ends the process if it closes then. */
    private fun DesktopApp.close() {
        notifier.close()
        container.quit()
    }

    private fun ComposeUiTest.waitFor(text: String) =
        waitUntil(timeoutMillis = 60_000) { onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }

    /** A learner with a note and a backup of it, whose database is then damaged. */
    private fun damagedLearner(): File = learner().also { RandomAccessFile(database, "rw").use { it.write(ByteArray(4096) { 7 }) } }

    /** A learner with a review and a note, and a backup of them. */
    private fun learner(): File = runBlocking {
        val backup = File(folder, "mine.ouilearn")
        // In a folder of its own: this process can open the settings of each folder only once.
        val earlier = File(folder, "earlier")
        val start = DesktopStart(earlier, "test", storeCopy = false)
        start.open()!!.apply {
            container.deckReady.first { it }
            container.settings.update { it.copy(onboarded = true, tutorialSeen = true, movedSeen = true) }
            container.data.database.notes().upsert(listOf(NoteEntity("lx-chat-noun", "à revoir", 1700)))
            container.data.database.reviews().insert(ReviewEntity(entryId = "lx-chat-noun", direction = Direction.Recognition, reviewedAt = 1700, rating = 3, stateBefore = CardState.New, intervalMinutes = 1, durationMs = 1))
            container.backups.export(backup.path, null)
            close()
            // Its files are copied below. No page was opened, so nothing reads it any more.
            container.data.database.close()
        }
        start.release()
        earlier.copyRecursively(data)
        backup
    }

    @Test
    fun aDamagedDatabaseGivesWayToABackupOnceTheLearnerPicksOne() = runComposeUiTest {
        val backup = damagedLearner()
        val damaged = database.readBytes()
        val start = DesktopStart(data, "test", storeCopy = false)
        assertNull(start.open())
        assertEquals(StartProblem.Damaged, start.problem)

        // As the window does it: the page, then the app with the backup to ask about.
        var app by mutableStateOf<DesktopApp?>(null)
        var launch by mutableStateOf<Launch?>(Launch.Page(4))
        setContent {
            val opened = app
            if (opened == null) StartProblemPage(start) { app = it } else {
                CompositionLocalProvider(LocalOpenedBackup provides opened.openedBackup) { Screens(opened, launch, onLaunchHandled = { launch = null }) }
            }
        }
        waitFor("Nothing has been deleted.")
        onNodeWithText("Try again").performClick()
        waitFor("The file still can’t be read.")
        assertContentEquals(damaged, database.readBytes())
        assertEquals(listOf(database.name), data.list()!!.filter { "db" in it && !it.endsWith(".lck") })

        // The file picker is the system's own, so the backup is handed over as the page does once one is picked.
        app = assertNotNull(start.openWithoutDamaged(backup.path))
        val opened = app!!
        val kept = data.listFiles()!!.single { it.name.startsWith("ouilearn-damaged-") }
        assertContentEquals(damaged, kept.readBytes())
        waitFor("Replace progress on this device?")
        onNodeWithText("Replace").performClick()
        waitFor("Backup restored")
        assertEquals("à revoir", runBlocking { opened.container.data.database.notes().all() }.single().text)
        opened.close()
        start.release()
    }

    @Test
    fun startingWithoutABackupIsAskedAboutAndKeepsTheFile() = runComposeUiTest {
        damagedLearner()
        val start = DesktopStart(data, "test", storeCopy = false)
        assertNull(start.open())
        var app by mutableStateOf<DesktopApp?>(null)
        setContent { if (app == null) StartProblemPage(start) { app = it } }
        waitFor("Start without a backup")
        onNodeWithText("Start without a backup").performClick()
        onNodeWithText("Cancel").performClick()
        waitForIdle()
        assertNull(app)
        onNodeWithText("Start without a backup").performClick()
        onNodeWithText("Start").performClick()
        waitUntil(timeoutMillis = 60_000) { app != null }
        assertEquals(1, data.list()!!.count { it.startsWith("ouilearn-damaged-") })
        assertNull(app!!.openedBackup.file)
        // The settings were never damaged.
        assertTrue(runBlocking { app!!.container.settings.current() }.onboarded)
        waitUntil(timeoutMillis = 60_000) { app!!.container.deckReady.value }
        app!!.close()
        start.release()
    }

    /** The backup chosen first is forgotten once the learner starts without one, or Settings would ask about it later. */
    @Test
    fun theLastChoiceCounts() {
        val backup = damagedLearner()
        val start = DesktopStart(data, "test", storeCopy = false)
        assertNull(start.open())
        // Something is in the way of the move the first time.
        val blocked = File(data, "damage-moving.tmp").apply { mkdirs() }
        assertNull(start.openWithoutDamaged(backup.path))
        assertEquals(StartProblem.Damaged, start.problem)
        assertTrue(database.exists())
        blocked.delete()
        val opened = assertNotNull(start.openWithoutDamaged(null))
        assertNull(opened.openedBackup.file)
        runBlocking { opened.container.deckReady.first { it } }
        opened.close()
        start.release()
    }

    /**
     * The start of the file is whole, and the page that Room reads next isn't. Room leaves its connection open
     * then, and Windows moves no file that is open.
     */
    @Test
    fun aFileThatFailsWhileRoomOpensItIsClosedAndCanBeMoved() {
        val backup = learner()
        val page = BundledSQLiteDriver().open(database.path).use { db ->
            db.prepare("SELECT rootpage FROM sqlite_master WHERE name = 'room_master_table'").use { it.step(); it.getLong(0) }
        }
        RandomAccessFile(database, "rw").use {
            it.seek((page - 1) * 4096)
            it.write(ByteArray(4096) { 7 })
        }
        val start = DesktopStart(data, "test", storeCopy = false)
        repeat(2) { assertNull(start.open()) }
        assertEquals(StartProblem.Damaged, start.problem)
        // Only Linux says which files are open. Windows would fail at the move below.
        val open = File("/proc/self/fd").listFiles().orEmpty()
            .mapNotNull { runCatching { Files.readSymbolicLink(it.toPath()).toString() }.getOrNull() }
            .filter { it.startsWith(database.path) }
        assertEquals(emptyList(), open)

        val opened = assertNotNull(start.openWithoutDamaged(backup.path))
        assertEquals(backup.path, opened.openedBackup.file)
        assertEquals(1, data.list()!!.count { it.startsWith("ouilearn-damaged-") })
        runBlocking { opened.container.deckReady.first { it } }
        opened.close()
        start.release()
    }

    /** The app of a store and one from an archive can share the folder, and only one of them be up to date. */
    @Test
    fun aDatabaseOfANewerVersionIsLeftAlone() = runComposeUiTest {
        learner()
        // The number is at this place in each SQLite file.
        RandomAccessFile(database, "rw").use {
            it.seek(60)
            it.writeInt(OuiDatabase.VERSION + 1)
        }
        val before = database.readBytes()
        val start = DesktopStart(data, "test", storeCopy = false)
        assertNull(start.open())
        assertEquals(StartProblem.Newer, start.problem)
        setContent { StartProblemPage(start) { error("opened") } }
        waitFor("This progress is from a newer OuiLearn")
        onNodeWithText(data.path, substring = true).assertExists()
        onNodeWithText("Try again").assertDoesNotExist()
        assertContentEquals(before, database.readBytes())
        start.release()
    }

    /** Setup starts again, but it must not look as if everything were gone, nor put a backup over it without asking. */
    @Test
    fun lostSettingsDoNotLookLikeLostProgress() = runComposeUiTest {
        val backup = learner()
        File(data, "settings.preferences_pb").writeText("not settings")
        val start = DesktopStart(data, "test", storeCopy = false)
        val opened = assertNotNull(start.open())
        setContent { CompositionLocalProvider(LocalOpenedBackup provides opened.openedBackup) { Screens(opened, null, onLaunchHandled = {}) } }
        waitFor("Your cards and progress are still here.")
        runBlocking { opened.container.data.database.notes().upsert(listOf(NoteEntity("lx-chat-noun", "newer", 1800))) }
        opened.openedBackup.file = backup.path
        waitFor("Replace progress on this device?")
        onNodeWithText("Cancel").performClick()
        waitForIdle()
        assertEquals("newer", runBlocking { opened.container.data.database.notes().all() }.single().text)
        waitUntil(timeoutMillis = 60_000) { opened.container.deckReady.value }
        opened.close()
        start.release()
    }

    /** Notes and finished lessons are progress too, without a single card answered. */
    @Test
    fun notesAloneAreNotReplacedWithoutAsking() = runComposeUiTest {
        val backup = learner()
        File(data, "settings.preferences_pb").writeText("not settings")
        val start = DesktopStart(data, "test", storeCopy = false)
        val opened = assertNotNull(start.open())
        runBlocking { opened.container.data.database.reviews().deleteAll() }
        setContent { CompositionLocalProvider(LocalOpenedBackup provides opened.openedBackup) { Screens(opened, null, onLaunchHandled = {}) } }
        waitFor("Your cards and progress are still here.")
        opened.openedBackup.file = backup.path
        waitFor("Replace progress on this device?")
        waitUntil(timeoutMillis = 60_000) { opened.container.deckReady.value }
        opened.close()
        start.release()
    }

    @Test
    fun aFileThatCannotBeMovedIsSaid() = runComposeUiTest {
        setContent { DamagedPage(Settings(autoBackupFolder = "/home/lea/OuiLearn"), retry = { false }, replace = { false }) }
        onNodeWithText("Your automatic backups are in /home/lea/OuiLearn.").assertExists()
        onNodeWithText("Start without a backup").performClick()
        onNodeWithText("Start").performClick()
        waitFor("The damaged file couldn’t be moved.")
    }

    @Test
    fun aFolderThatCannotBeMadeIsNamedAndTriedAgain() = runComposeUiTest {
        // A file stands where the folder's parent should be.
        val parent = File(folder, "blocked").apply { writeText("") }
        val start = DesktopStart(File(parent, "ouilearn"), "test", storeCopy = false)
        assertNull(start.open())
        assertEquals(StartProblem.Folder, start.problem)
        var app by mutableStateOf<DesktopApp?>(null)
        setContent { if (app == null) StartProblemPage(start) { app = it } }
        waitFor(start.folder.path)
        onNodeWithText("OuiLearn can’t use its folder").assertExists()
        onNodeWithText("Try again").performClick()
        waitFor("The folder still can’t be used.")
        assertTrue(parent.delete())
        onNodeWithText("Try again").performClick()
        waitUntil(timeoutMillis = 60_000) { app != null }
        waitUntil(timeoutMillis = 60_000) { app!!.container.deckReady.value }
        app!!.close()
        start.release()
    }

    /** Two copies writing the same data without knowing of each other would be worse than not opening. */
    @Test
    fun aDriveWithoutLocksIsSaidAndNothingOpens() = runComposeUiTest {
        val start = DesktopStart(data, "test", storeCopy = false, lock = { throw NoLocksException(IOException("No locks available")) })
        assertNull(start.open())
        setContent { StartProblemPage(start) { error("opened") } }
        waitFor("Your progress isn’t safe in this folder")
        assertFalse(database.exists())
    }

    @Test
    fun aCopyThatIsOpenAlreadyIsNoProblemWithTheFolder() {
        val lock = assertNotNull(SingleInstance.acquire(data))
        val start = DesktopStart(data, "test", storeCopy = false)
        assertNull(start.open())
        assertEquals(StartProblem.AlreadyOpen, start.problem)
        lock.release()
    }

    @Test
    fun theLibraryGoesToTheDataFolderWhereTheTemporaryOneTakesNoPrograms() {
        assertTrue(runsPrograms(folder))
        assertFalse(runsPrograms(File(folder, "missing")))
        val property = "androidx.sqlite.driver.bundled.path"
        try {
            assertTrue(SqliteLibrary.unpackTo(folder))
            assertEquals(folder.absolutePath, System.getProperty(property))
            assertTrue(File(folder, System.mapLibraryName("sqliteJni")).length() > 1_000_000)
        } finally {
            System.clearProperty(property)
        }
        assertFalse(SqliteLibrary.unpackTo(File(folder, "missing")))
        assertNull(System.getProperty(property))
    }
}
