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

package app.ouilearn

import android.app.Activity
import android.content.Intent
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.work.ListenableWorker
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import app.ouilearn.data.AutoBackupWorker
import app.ouilearn.data.SettingsRepository
import app.ouilearn.data.databaseFile
import app.ouilearn.data.db.CardEntity
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.NoteEntity
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.openDatabase
import app.ouilearn.data.settingsStore
import app.ouilearn.reminders.ReminderWorker
import java.io.File
import java.util.Locale
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A phone whose database is damaged. Android's own SQLite deletes such a file and starts an empty one. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [26, 36], qualifiers = "en-rGB-w412dp-h915dp-xhdpi", application = DamagedApp::class)
class DamagedDatabaseTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val app = RuntimeEnvironment.getApplication() as DamagedApp
    private val file = app.getDatabasePath(OuiDatabase.NAME)

    init {
        Locale.setDefault(Locale.UK)
    }

    private fun shows(text: String) = compose.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()

    private fun kept(): List<File> = app.noBackupFilesDir.listFiles()!!.filter { it.name.startsWith("ouilearn-damaged-") }.sorted()

    @Test
    fun theFileStaysUntilTheLearnerChoosesAndIsKeptAfter() {
        val damaged = file.readBytes()
        assertTrue(damaged.isNotEmpty())
        ActivityScenario.launch(OuiLearnActivity::class.java).use { scenario ->
            compose.waitUntil(10_000) { shows("Nothing has been deleted.") }
            compose.onNodeWithText("Try again").performClick()
            compose.waitUntil(10_000) { shows("The file still can’t be read.") }
            // Nothing that runs by itself may open an empty database, or give up for good.
            runBlocking {
                assertEquals(ListenableWorker.Result.success(), TestListenableWorkerBuilder<ReminderWorker>(app).build().doWork())
                assertEquals(ListenableWorker.Result.failure(), TestListenableWorkerBuilder<AutoBackupWorker>(app).build().doWork())
            }
            assertNull(app.opened.value)
            assertArrayEquals(damaged, file.readBytes())
            assertEquals(emptyList<File>(), kept())

            compose.onNodeWithText("Start without a backup").performClick()
            compose.onNodeWithText("Start").performClick()
            compose.waitUntil(60_000) { app.opened.value != null && !shows("Nothing has been deleted.") }
            assertArrayEquals(damaged, kept().single().readBytes())
            runBlocking { assertEquals(0, app.container.data.database.notes().all().size) }
            scenario.recreate()
            compose.waitUntil(10_000) { !shows("Nothing has been deleted.") }
        }
    }

    /** The first page is lost, and the note stands on another. */
    @Test
    fun whatCanStillBeReadIsWhatTheAppGoesOnWith() {
        val damaged = file.readBytes()
        ActivityScenario.launch(OuiLearnActivity::class.java).use { scenario ->
            compose.waitUntil(20_000) { shows("Nothing seems to be missing.") }
            assertTrue(shows("Your notes and the texts you added to Reading"))
            scenario.recreate()
            compose.waitUntil(10_000) { shows("Nothing seems to be missing.") }
            assertArrayEquals(damaged, file.readBytes())
            assertEquals(emptyList<File>(), kept())

            compose.onNodeWithText("Continue with this progress").performClick()
            compose.waitUntil(60_000) { app.opened.value != null && !shows("Nothing has been deleted.") }
            assertArrayEquals(damaged, kept().single().readBytes())
            assertEquals(emptyList<String>(), app.noBackupFilesDir.list()!!.filter { "rescu" in it || it.startsWith("damage-") })
            runBlocking { assertEquals("à revoir", app.container.data.database.notes().all().single().text) }
        }
    }

    /** Room runs the check and the repair through Android's own SQLite here, and through the bundled one elsewhere. */
    @Test
    fun anIndexThatDoesNotFitItsTableIsMadeAgain() {
        val index = "index_cards_state"
        fun onFile(use: (SQLiteDatabase) -> Unit) = SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use(use)
        val databaseFile = databaseFile(app)
        assertTrue(databaseFile.setAside())
        runBlocking {
            val db = openDatabase(app, databaseFile)
            repeat(50) { db.cards().upsert(CardEntity("w$it", Direction.Recognition)) }
            db.close()
        }
        var made = ""
        var root = 0L
        onFile { db ->
            db.rawQuery("SELECT sql, rootpage FROM sqlite_master WHERE name = '$index'", null).use { it.moveToFirst(); made = it.getString(0); root = it.getLong(1) }
            db.execSQL("PRAGMA writable_schema = ON")
            db.execSQL("DELETE FROM sqlite_master WHERE name = '$index'")
        }
        onFile { it.execSQL("UPDATE cards SET rowid = 9000 WHERE rowid = (SELECT min(rowid) FROM cards)") }
        onFile {
            it.execSQL("PRAGMA writable_schema = ON")
            it.execSQL("INSERT INTO sqlite_master(type, name, tbl_name, rootpage, sql) VALUES ('index', '$index', 'cards', $root, '$made')")
        }

        databaseFile.suspect()
        val opened = runBlocking { app.openAgain() }
        assertNotNull(opened)
        assertFalse(databaseFile.suspected)
        onFile { db -> db.rawQuery("PRAGMA integrity_check(1)", null).use { it.moveToFirst(); assertEquals("ok", it.getString(0)) } }
    }

    @Test
    fun aBackupChosenOnThePageIsAskedAboutInSettings() {
        ActivityScenario.launch(OuiLearnActivity::class.java).use { scenario ->
            compose.waitUntil(10_000) { shows("Nothing has been deleted.") }
            compose.onNodeWithText("Choose a backup").performClick()
            compose.waitForIdle()
            val picked = File(app.filesDir, "mine.ouilearn").apply { writeText("""{"format":"ouilearn-backup","version":1,"createdAt":1,"appVersion":"2.0.1","cards":[],"reviews":[],"notes":{"lx-chat":"mon chat"}}""") }
            scenario.onActivity { activity ->
                val asked = shadowOf(activity).nextStartedActivityForResult
                assertEquals(Intent.ACTION_OPEN_DOCUMENT, asked.intent.action)
                shadowOf(activity).receiveResult(asked.intent, Activity.RESULT_OK, Intent().setData(Uri.fromFile(picked)))
            }
            compose.waitUntil(60_000) { shows("Replace progress on this device?") }
            assertEquals(1, kept().size)
            compose.onNodeWithText("Replace").performClick()
            compose.waitUntil(60_000) { shows("Backup restored") }
            runBlocking { assertEquals("mon chat", app.container.data.database.notes().all().single().text) }
        }
    }
}

/** The app of a learner who has set it up, on a database whose first page was overwritten. */
class DamagedApp : OuiLearnApp() {
    override fun onCreate() {
        WorkManagerTestInitHelper.initializeTestWorkManager(this)
        runBlocking {
            SettingsRepository(settingsStore).update { it.copy(onboarded = true, tutorialSeen = true, movedSeen = true) }
            val db = openDatabase(this@DamagedApp, databaseFile(this@DamagedApp))
            db.notes().upsert(listOf(NoteEntity("lx-chien", "à revoir", 5L)))
            db.close()
        }
        val file = getDatabasePath(OuiDatabase.NAME)
        val bytes = file.readBytes()
        for (i in 0 until 4096) bytes[i] = 0x2A
        file.writeBytes(bytes)
        super.onCreate()
    }
}
