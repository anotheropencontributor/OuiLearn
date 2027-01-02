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

package app.ouilearn.ui.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import app.ouilearn.data.AssetLoader
import app.ouilearn.data.BackupManager
import app.ouilearn.data.ContentRepository
import app.ouilearn.data.CopyNotSavedException
import app.ouilearn.data.DeckRepository
import app.ouilearn.data.DocumentFiles
import app.ouilearn.data.HandedOver
import app.ouilearn.data.Progress
import app.ouilearn.data.RestoreNotSavedException
import app.ouilearn.data.Settings
import app.ouilearn.data.SettingsRepository
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.ui.MainThread
import app.ouilearn.ui.platform.AutoBackupResult
import app.ouilearn.ui.platform.Sound
import app.ouilearn.ui.platform.Sounds
import app.ouilearn.ui.platform.Speaker
import app.ouilearn.ui.platform.SpeechEnd
import java.io.File
import java.nio.file.Files
import java.util.zip.GZIPInputStream
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** A file picked for a backup is written even when another backup was still running as it was picked. */
class SettingsExportTest {
    @get:Rule
    val main = MainThread()
    private lateinit var db: OuiDatabase
    private lateinit var folder: File
    private lateinit var vm: SettingsViewModel
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var folderBackup = CompletableDeferred<AutoBackupResult>()

    /** What becomes of an export once it is written: its place is picked before, but on iOS after. */
    private var handOver: suspend () -> HandedOver = { HandedOver.Saved }

    private object NoSounds : Sounds {
        override fun play(sound: Sound, settings: Settings) = Unit

        override fun preview(volume: Float) = Unit
    }

    /** The file before whose restore no copy can be saved. */
    private var noCopy: String? = null

    private var resets = 0
    private var full = false

    /** How the voice does when it is tried. */
    private var voice = SpeechEnd.NoVoice

    private inner class Mute : Speaker {
        override val speaking: StateFlow<String?> = MutableStateFlow(null)

        override fun say(text: String, settings: Settings) = Unit

        override suspend fun read(texts: List<String>, settings: Settings, onStart: (Int) -> Unit) = voice

        override fun stop() = Unit
    }

    private object NoAssets : AssetLoader {
        override fun read(path: String): String = error("not used: $path")
    }

    private object PathFiles : DocumentFiles<String> {
        override fun readStart(file: String, limit: Int): ByteArray = File(file).inputStream().use { it.readNBytes(limit) }

        override fun write(file: String, bytes: ByteArray) = File(file).writeBytes(bytes)
    }

    @Before
    fun setUp() {
        db = OuiDatabase.configure(Room.inMemoryDatabaseBuilder<OuiDatabase>())
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()
        folder = Files.createTempDirectory("ouilearn").toFile().apply { deleteOnExit() }
        val settings = SettingsRepository(PreferenceDataStoreFactory.create(produceFile = { File(folder, "settings.preferences_pb") }))
        val deck = DeckRepository(db, settings, ContentRepository(NoAssets))
        val backups = BackupManager(PathFiles, db, deck, settings, "test", MutableStateFlow(true), Progress(db, scope))
        vm = main.model(SettingsViewModel(
            settingsRepo = settings,
            backups = backups,
            speaker = Mute(),
            sounds = NoSounds,
            autoBackup = { folderBackup.await() },
            // Opens the file with the password. A whole restore needs the decks, and is tested with the data.
            restore = { file, password, withoutCopy ->
                if (file == noCopy && !withoutCopy) {
                    // As the real one does once it has read the file.
                    password?.fill(' ')
                    throw CopyNotSavedException()
                }
                if (file == "full") throw RestoreNotSavedException(IllegalStateException())
                if (file != "any") backups.readNotes(file, password)
                3
            },
            resetAll = { if (full) error("no room") else resets++ },
            handOver = { handOver() },
        ))
    }

    @After
    fun tearDown() = runBlocking {
        main.stopModels()
        scope.coroutineContext.job.cancelAndJoin()
        db.close()
    }

    @Test
    fun anExportPickedDuringAnotherBackupIsWrittenOnceThatOneEnds() = runBlocking(Dispatchers.Main) {
        // The system's picker has made the file by the time it hands it over.
        val picked = File(folder, "picked.ouilearn").apply { writeBytes(ByteArray(0)) }
        vm.backupNow()
        assertTrue(vm.busy.value)

        vm.export(picked.path)
        delay(300)
        assertEquals(0L, picked.length())

        folderBackup.complete(AutoBackupResult.Saved)
        withTimeout(30_000) { while (picked.length() == 0L || vm.busy.value) delay(20) }
        // Compressed, as backups are by default.
        assertTrue(GZIPInputStream(picked.inputStream()).use { it.readBytes() }.decodeToString().contains("ouilearn-backup"))
        assertEquals(SettingsMessage.BackupExported, vm.message.value)
        assertFalse(vm.busy.value)
    }

    /** The automatic backup's folder can be in a slow cloud, and the learner has confirmed by then. */
    @Test
    fun aRestoreOrAResetConfirmedDuringABackupIsDoneOnceItEnds() = runBlocking(Dispatchers.Main) {
        vm.backupNow()
        vm.import("any", "bonjour".toCharArray())
        // Pressed twice.
        vm.import("any", "bonjour".toCharArray())
        assertEquals(0, vm.notesKept.value)
        folderBackup.complete(AutoBackupResult.Saved)
        withTimeout(30_000) { vm.message.first { it == SettingsMessage.BackupImported } }
        withTimeout(30_000) { vm.busy.first { !it } }

        folderBackup = CompletableDeferred()
        vm.backupNow()
        vm.resetEverything()
        vm.resetEverything()
        assertEquals(0, resets)
        folderBackup.complete(AutoBackupResult.Saved)
        withTimeout(30_000) { vm.resetDone.first { it } }
        delay(100)
        assertEquals(1, resets)
    }

    @Test
    fun aRestoreSaysHowManyNotesItKept() = runBlocking(Dispatchers.Main) {
        vm.import("any", null)
        withTimeout(30_000) { while (vm.busy.value || vm.message.value == null) delay(20) }
        assertEquals(SettingsMessage.BackupImported, vm.message.value)
        assertEquals(3, vm.notesKept.value)
    }

    @Test
    fun aRestoreWithoutRoomSaysThatNothingChanged() = runBlocking(Dispatchers.Main) {
        vm.import("full", null)
        withTimeout(10_000) { while (vm.busy.value || vm.message.value == null) delay(20) }
        assertEquals(SettingsMessage.RestoreNotSaved, vm.message.value)
    }

    @Test
    fun aResetWithoutRoomSaysThatItFailed() = runBlocking(Dispatchers.Main) {
        full = true
        vm.resetEverything()
        withTimeout(10_000) { vm.message.first { it != null } }
        assertEquals(SettingsMessage.ResetFailed, vm.message.value)
        assertFalse(vm.resetDone.value)
    }

    /** The end of a restore can come in the moment the message before it leaves. */
    @Test
    fun aMessageThatLeavesDoesNotTakeTheNextWithIt() = runBlocking(Dispatchers.Main) {
        vm.showMessage(SettingsMessage.BackupImported)
        vm.showMessage(SettingsMessage.WentBack)
        vm.messageShown(SettingsMessage.BackupImported)
        assertEquals(SettingsMessage.WentBack, vm.message.value)
        vm.messageShown(SettingsMessage.WentBack)
        assertNull(vm.message.value)
    }

    /** The password isn't asked for a second time. */
    @Test
    fun aRestoreWithoutACopyIsAskedAboutFirst() = runBlocking(Dispatchers.Main) {
        suspend fun done() = withTimeout(30_000) { vm.busy.first { !it } }
        val file = File(folder, "locked.ouilearn").path
        vm.setExportPassword("bonjour".toCharArray())
        vm.export(file, expectEncrypted = true)
        done()
        vm.messageShown()
        noCopy = file
        vm.import(file, "bonjour".toCharArray())
        done()
        assertNull(vm.message.value)
        val asked = vm.prompt.value as BackupPrompt.NoCopy
        vm.restoreWithoutCopy(asked.source)
        done()
        assertEquals(SettingsMessage.BackupImported, vm.message.value)
        assertNull(vm.prompt.value)

        vm.messageShown()
        vm.import(file, "bonjour".toCharArray())
        done()
        val password = ((vm.prompt.value as BackupPrompt.NoCopy).source as RestoreSource.File).password!!
        vm.dismissPrompt()
        assertEquals("       ", password.concatToString())
        assertNull(vm.prompt.value)
    }

    @Test
    fun aVoiceThatIsntThereOrFailsSaysSo() = runBlocking(Dispatchers.Main) {
        vm.testVoice()
        assertEquals(SettingsMessage.NoFrenchVoice, withTimeout(10_000) { vm.message.first { it != null } })
        vm.messageShown()
        voice = SpeechEnd.Failed
        vm.testVoice()
        assertEquals(SettingsMessage.VoiceFailed, withTimeout(10_000) { vm.message.first { it != null } })
    }

    @Test
    fun aBackupWithAPasswordIsAskedForItUntilItIsRight() = runBlocking(Dispatchers.Main) {
        suspend fun done() = withTimeout(30_000) { vm.busy.first { !it } }
        val file = File(folder, "locked.ouilearn").path
        vm.setExportPassword("bonjour".toCharArray())
        vm.export(file, expectEncrypted = true)
        done()
        assertEquals(SettingsMessage.BackupExported, vm.message.value)
        vm.messageShown()

        vm.pickedImport(file)
        assertEquals(BackupPrompt.ImportPassword(file), withTimeout(30_000) { vm.prompt.first { it != null } })
        done()
        vm.import(file, "bonsoir".toCharArray())
        done()
        assertEquals(BackupPrompt.ImportPassword(file, wrong = true), vm.prompt.value)
        assertNull(vm.message.value)
        vm.import(file, "bonjour".toCharArray())
        done()
        assertEquals(SettingsMessage.BackupImported, vm.message.value)
        assertNull(vm.prompt.value)
    }

    /** A wrong password and a file that can't be restored are said before the question, not after the learner has agreed to it. */
    @Test
    fun aBackupIsReadBeforeTheQuestion() = runBlocking(Dispatchers.Main) {
        suspend fun done() = withTimeout(30_000) { vm.busy.first { !it } }
        val file = File(folder, "locked.ouilearn").path
        vm.setExportPassword("bonjour".toCharArray())
        vm.export(file, expectEncrypted = true)
        done()
        vm.messageShown()
        val wrong = "bonsoir".toCharArray()
        vm.confirmPassword(file, wrong)
        assertEquals(BackupPrompt.ImportPassword(file, wrong = true), withTimeout(30_000) { vm.prompt.first { it != null } })
        done()
        assertEquals("       ", wrong.concatToString())
        vm.confirmPassword(file, "bonjour".toCharArray())
        val asked = withTimeout(30_000) { vm.prompt.first { it != null } } as BackupPrompt.ConfirmImport
        assertEquals("bonjour", asked.password?.concatToString())
        assertEquals(0 to 0, asked.look.words to asked.look.wordsHere)
        vm.dismissPrompt()
        assertEquals("       ", asked.password?.concatToString())

        val whole = File(file).readBytes()
        val said = mapOf("no backup" to SettingsMessage.BackupUnsupported, "" to SettingsMessage.BackupDamaged, """{"format":"ouilearn-backup","version":9}""" to SettingsMessage.BackupNewer)
        for ((text, message) in said) {
            vm.pickedImport(File(folder, "other.ouilearn").apply { writeText(text) }.path)
            assertEquals(message, withTimeout(30_000) { vm.message.first { it != null } })
            done()
            assertNull(vm.prompt.value)
            vm.messageShown()
        }
        assertTrue(whole.contentEquals(File(file).readBytes()))
    }

    /** The password was typed before the file was picked, and Android can close the app in between. */
    @Test
    fun anExportThatLostItsPasswordWritesNothing() = runBlocking(Dispatchers.Main) {
        val file = File(folder, "open.ouilearn")
        vm.export(file.path, expectEncrypted = true)
        assertEquals(SettingsMessage.BackupFailed, vm.message.value)
        assertFalse(file.exists())
    }

    /** iOS asks for the place once the file is written, and an export nobody kept isn't called saved. */
    @Test
    fun anExportIsSavedOnlyOnceItHasAPlace() = runBlocking(Dispatchers.Main) {
        val said = mapOf(HandedOver.Saved to SettingsMessage.BackupExported, HandedOver.Cancelled to null, HandedOver.Failed to SettingsMessage.BackupFailed)
        for ((how, message) in said) {
            val place = CompletableDeferred<HandedOver>()
            var asked = false
            handOver = { asked = true; place.await() }
            vm.export(File(folder, "$how.ouilearn").path)
            withTimeout(30_000) { while (!asked) delay(20) }
            assertNull(vm.message.value)
            // The sheet can stay open for long, and nothing else has to wait for it.
            withTimeout(30_000) { vm.busy.first { !it } }
            place.complete(how)
            // One that was cancelled says nothing, now or a moment later.
            if (message == null) delay(100) else withTimeout(30_000) { vm.message.first { it != null } }
            assertEquals(message, vm.message.value)
            vm.messageShown()
        }
    }
}
