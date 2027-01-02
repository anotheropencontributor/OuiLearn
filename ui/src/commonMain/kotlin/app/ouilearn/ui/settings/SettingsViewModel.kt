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

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.ouilearn.core.backup.BackupException
import app.ouilearn.core.deck.Level
import app.ouilearn.data.BackupLook
import app.ouilearn.data.BackupManager
import app.ouilearn.data.CopyNotSavedException
import app.ouilearn.data.HandedOver
import app.ouilearn.data.RestoreCopy
import app.ouilearn.data.RestoreNotSavedException
import app.ouilearn.data.Settings
import app.ouilearn.data.SettingsRepository
import app.ouilearn.ui.platform.AutoBackupResult
import app.ouilearn.ui.platform.Sounds
import app.ouilearn.ui.platform.Speaker
import app.ouilearn.ui.platform.SpeechEnd
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface BackupPrompt {
    data class ImportPassword(val uri: String, val wrong: Boolean = false) : BackupPrompt
    data class ConfirmImport(val uri: String, val password: CharArray?, val look: BackupLook) : BackupPrompt

    /** The progress here couldn't be saved first, so nothing was changed yet. */
    data class NoCopy(val source: RestoreSource) : BackupPrompt
}

/** Where progress is restored from. */
sealed interface RestoreSource {
    class File(val uri: String, val password: CharArray?) : RestoreSource
    class Copy(val copy: RestoreCopy) : RestoreSource
}

/** What the Settings screen tells the learner after a backup, restore or check. The screen picks the words. */
enum class SettingsMessage {
    BackupExported,

    /** The backup lacks the latest changes, which the device can't save yet. */
    BackupIncomplete,
    AnkiExported,

    /** The line about the app, where the device has no share menu. */
    MessageCopied,
    BackupImported,

    /** The progress from before a restore is back. */
    WentBack,
    BackupFailed,
    BackupUnreadable,
    BackupUnsupported,
    BackupNewer,
    BackupDamaged,

    /** The device had no room for the restore, and nothing was changed. */
    RestoreNotSaved,
    ResetFailed,
    AutoBackupFailed,

    /** There was no progress to save, and the folder's earlier backups were left as they are. */
    AutoBackupKept,
    VoiceUnavailable,

    /** Nothing on the device can read French aloud. */
    NoFrenchVoice,

    /** There is a French voice, and it didn't read. */
    VoiceFailed,

    /** The device keeps its sound for something else, such as a call. */
    SoundInUse,

    /** The computer didn't let the app start by itself, or stop doing so. */
    StartRefused,
}

class SettingsViewModel(
    private val settingsRepo: SettingsRepository,
    private val backups: BackupManager<String>,
    private val speaker: Speaker,
    private val sounds: Sounds,
    /** Writes an automatic backup now. */
    private val autoBackup: suspend () -> AutoBackupResult,
    /** Restores a backup, and returns how many notes it didn't have, which are kept. The last one is whether to go on without a copy. */
    private val restore: suspend (String, CharArray?, Boolean) -> Int,
    private val resetAll: suspend () -> Unit,
    /** Adds the sentences of every lesson already passed, for when lesson sentences are turned on. */
    private val addPassedLessonSentences: suspend () -> Unit = {},
    /** Gives every word a listening card, for when listening cards are turned on. */
    private val addListeningCards: suspend () -> Unit = {},
    /** Keeps the words already started going when the learner's level or regions change. */
    private val scopeChanged: suspend (before: Settings, now: Settings) -> Unit = { _, _ -> },
    /** Notes that the learner chose to pause the cards of a region. */
    private val regionPaused: suspend () -> Unit = {},
    /** Notes that the learner chose fewer new cards a day. */
    private val newLowered: suspend () -> Unit = {},
    /** Brings an export that is written to the place the learner picks for it, where that comes last. */
    private val handOver: suspend (String) -> HandedOver = { HandedOver.Saved },
    offersRating: Flow<Boolean> = flowOf(false),
    /** The copies of progress made before a restore, the newest first. */
    val restoreCopies: StateFlow<List<RestoreCopy>> = MutableStateFlow(emptyList()),
    /** Restores one of them, as [restore] does a backup. */
    private val goBack: suspend (RestoreCopy, Boolean) -> Int = { _, _ -> 0 },
) : ViewModel() {
    val settings: StateFlow<Settings?> = settingsRepo.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Whether the card about rating the app is there, or null until that is known, which is never long. */
    val offersRating: StateFlow<Boolean?> = offersRating.inTime()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _message = MutableStateFlow<SettingsMessage?>(null)
    val message: StateFlow<SettingsMessage?> = _message.asStateFlow()

    private val _notesKept = MutableStateFlow(0)

    /** With [SettingsMessage.BackupImported] and [SettingsMessage.WentBack]: the notes that weren't in the backup and are still here. */
    val notesKept: StateFlow<Int> = _notesKept.asStateFlow()

    private val _prompt = MutableStateFlow<BackupPrompt?>(null)
    val prompt: StateFlow<BackupPrompt?> = _prompt.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _resetDone = MutableStateFlow(false)
    val resetDone: StateFlow<Boolean> = _resetDone.asStateFlow()

    /** Held from the export dialog until the file picker returns, then wiped. */
    private var exportPassword: CharArray? = null

    fun setExportPassword(password: CharArray?) {
        exportPassword?.fill(' ')
        exportPassword = password
    }

    /** A setting and the cards it changes are saved together, even if Settings closes meanwhile. */
    fun update(transform: (Settings) -> Settings) = viewModelScope.launch {
        withContext(NonCancellable) {
            val before = settingsRepo.current()
            settingsRepo.update(transform)
            val now = settingsRepo.current()
            scopeChanged(before, now)
            if (!now.regionsToStudy.containsAll(before.regionsToStudy)) regionPaused()
            if (now.newPerDay < before.newPerDay) newLowered()
        }
    }

    fun setLessonCards(on: Boolean) = viewModelScope.launch {
        withContext(NonCancellable) {
            settingsRepo.update { it.copy(lessonCards = on) }
            if (on) addPassedLessonSentences()
        }
    }

    fun setListeningCards(on: Boolean) = viewModelScope.launch {
        withContext(NonCancellable) {
            // The cards first, so a session started right after already finds them.
            if (on) addListeningCards()
            settingsRepo.update { it.copy(listeningCards = on) }
        }
    }

    fun showMessage(message: SettingsMessage) {
        _message.value = message
    }

    /** Saves the chosen folder, then writes a first backup into it, so the learner sees it works. */
    fun setAutoBackupFolder(uri: String, lost: Boolean) {
        val chosen = { s: Settings -> s.withAutoBackupIn(uri, lost) }
        val started = runBusy {
            _message.value = try {
                // Saved first: the backup reads the folder from settings.
                settingsRepo.update(chosen)
                autoBackupMessage()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                SettingsMessage.AutoBackupFailed
            }
        }
        // Something else is running: keep the folder, and the daily backup will use it.
        if (!started) update(chosen)
    }

    /** Writes an automatic backup right away, so the learner sees the folder works. */
    fun backupNow() = runBusy {
        _message.value = try {
            autoBackupMessage()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            SettingsMessage.AutoBackupFailed
        }
    }

    private suspend fun autoBackupMessage(): SettingsMessage = when (autoBackup()) {
        AutoBackupResult.Saved -> SettingsMessage.BackupExported
        AutoBackupResult.Incomplete -> SettingsMessage.BackupIncomplete
        AutoBackupResult.Kept -> SettingsMessage.AutoBackupKept
        AutoBackupResult.Failed -> SettingsMessage.AutoBackupFailed
    }

    fun resetEverything() = replacing {
        try {
            resetAll()
            _resetDone.value = true
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            _message.value = SettingsMessage.ResetFailed
        }
    }

    fun resetHandled() {
        _resetDone.value = false
    }

    /** Takes the message away once it was [shown]. One that came as the last was leaving has yet to be. */
    fun messageShown(shown: SettingsMessage? = message.value) {
        _message.update { if (it == shown) null else it }
    }

    fun dismissPrompt() {
        forgetPassword()
        _prompt.value = null
    }

    private fun forgetPassword() {
        when (val asked = _prompt.value) {
            is BackupPrompt.ConfirmImport -> asked.password
            is BackupPrompt.NoCopy -> (asked.source as? RestoreSource.File)?.password
            else -> null
        }?.fill(' ')
    }

    suspend fun offersComputerVoice(): Boolean = speaker.offersComputerVoice()

    /** Says a sentence, or why it can't. Asked for again meanwhile, it stops. */
    fun testVoice() {
        if (speaker.speaking.value != null) return speaker.stop()
        viewModelScope.launch {
            when (speaker.read(listOf("Bonjour ! On se voit demain matin."), settingsRepo.current()) {}) {
                SpeechEnd.NoVoice -> _message.value = SettingsMessage.NoFrenchVoice
                SpeechEnd.Failed -> _message.value = SettingsMessage.VoiceFailed
                SpeechEnd.Busy -> _message.value = SettingsMessage.SoundInUse
                SpeechEnd.Finished, SpeechEnd.Stopped -> Unit
            }
        }
    }

    /** Plays the right-answer sound at [volume], so the learner hears the volume they picked. */
    fun previewSound(volume: Float) {
        sounds.preview(volume)
    }

    fun export(uri: String, expectEncrypted: Boolean = false) {
        val password = exportPassword
        exportPassword = null
        if (expectEncrypted && password == null) {
            _message.value = SettingsMessage.BackupFailed
            return
        }
        // Once started, the export wipes the password itself.
        intoPickedFile(uri, dropped = { password?.fill(' ') }) {
            if (backups.export(uri, password)) SettingsMessage.BackupExported else SettingsMessage.BackupIncomplete
        }
    }

    fun exportAnki(uri: String) {
        intoPickedFile(uri) {
            backups.exportAnki(uri, onlyStarted = false)
            SettingsMessage.AnkiExported
        }
    }

    /**
     * Writes a file the learner has just picked. The picker has already made it, so if a backup or a
     * restore is still running the write waits for it, where dropping it would leave an empty file
     * and say nothing.
     */
    private fun intoPickedFile(uri: String, dropped: () -> Unit = {}, block: suspend () -> SettingsMessage) {
        if (writeOut(uri, block)) return
        viewModelScope.launch {
            var started = false
            try {
                _busy.first { !it }
                started = writeOut(uri, block)
            } finally {
                if (!started) dropped()
            }
        }
    }

    fun pickedImport(uri: String) = ask(uri, null)

    fun confirmPassword(uri: String, password: CharArray) {
        _prompt.value = null
        ask(uri, password)
    }

    /** Reads the backup, and asks about it once what is in it is known. One picked while a backup is still being written waits for that. */
    private fun ask(uri: String, password: CharArray?) {
        val read: suspend () -> Unit = {
            var question: BackupPrompt? = null
            try {
                question = question(uri, password)
                forgetPassword()
                _prompt.value = question
            } finally {
                if (question !is BackupPrompt.ConfirmImport) password?.fill(' ')
            }
        }
        viewModelScope.launch {
            var started = false
            try {
                while (!started) {
                    _busy.first { !it }
                    started = runBusy(read)
                }
            } finally {
                if (!started) password?.fill(' ')
            }
        }
    }

    private suspend fun question(uri: String, password: CharArray?): BackupPrompt? = try {
        // Reading it wipes the password it is given, and the restore needs it again.
        if (password == null && backups.isEncrypted(uri)) BackupPrompt.ImportPassword(uri) else BackupPrompt.ConfirmImport(uri, password, backups.look(uri, password?.copyOf()))
    } catch (e: CancellationException) {
        throw e
    } catch (e: BackupException.WrongPassword) {
        BackupPrompt.ImportPassword(uri, wrong = true)
    } catch (e: BackupException) {
        _message.value = e.toMessage()
        null
    } catch (e: Exception) {
        _message.value = SettingsMessage.BackupUnreadable
        null
    }

    fun import(uri: String, password: CharArray?) = restoreFrom(RestoreSource.File(uri, password))

    fun goBack(copy: RestoreCopy) = restoreFrom(RestoreSource.Copy(copy))

    /** Goes on after [BackupPrompt.NoCopy]. */
    fun restoreWithoutCopy(source: RestoreSource) = restoreFrom(source, withoutCopy = true)

    private fun restoreFrom(source: RestoreSource, withoutCopy: Boolean = false) {
        _prompt.value = null
        // Its own copy, so that a second press can't wipe the one in use.
        val password = (source as? RestoreSource.File)?.password?.let { given -> given.copyOf().also { given.fill(' ') } }
        val started = replacing {
            // The restore wipes the password it is given, and it is needed again if the learner goes on without a copy.
            val again = password?.copyOf()
            _message.value = try {
                when (source) {
                    is RestoreSource.File -> {
                        _notesKept.value = restore(source.uri, password, withoutCopy)
                        SettingsMessage.BackupImported
                    }
                    is RestoreSource.Copy -> {
                        _notesKept.value = goBack(source.copy, withoutCopy)
                        SettingsMessage.WentBack
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: CopyNotSavedException) {
                _prompt.value = BackupPrompt.NoCopy(if (source is RestoreSource.File) RestoreSource.File(source.uri, again?.copyOf()) else source)
                null
            } catch (e: BackupException.WrongPassword) {
                if (source is RestoreSource.File) _prompt.value = BackupPrompt.ImportPassword(source.uri, wrong = true)
                null
            } catch (e: BackupException) {
                e.toMessage()
            } catch (e: RestoreNotSavedException) {
                SettingsMessage.RestoreNotSaved
            } catch (e: Exception) {
                SettingsMessage.BackupUnreadable
            } finally {
                again?.fill(' ')
            }
        }
        // Once started, the restore wipes the password itself.
        if (!started) password?.fill(' ')
    }

    /**
     * Writes [uri] with [block] unless another backup, restore or reset is still going, and says so once
     * the file is where the learner wants it. Returns false if it didn't start.
     */
    private fun writeOut(uri: String, block: suspend () -> SettingsMessage): Boolean = runBusy {
        val written = try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            _message.value = SettingsMessage.BackupFailed
            return@runBusy
        }
        // On its own: the system's sheet can stay open for long, and nothing has to wait for it.
        viewModelScope.launch {
            _message.value = when (handOver(uri)) {
                HandedOver.Saved -> written
                HandedOver.Cancelled -> return@launch
                HandedOver.Failed -> SettingsMessage.BackupFailed
            }
        }
    }

    /**
     * One file or data operation at a time, so a second tap can't start a reset while a backup is
     * being written. Returns false if one is already running.
     */
    private fun runBusy(block: suspend () -> Unit): Boolean {
        if (_busy.value) return false
        _busy.value = true
        viewModelScope.launch {
            try {
                block()
            } finally {
                _busy.value = false
            }
        }
        return true
    }

    /** A restore or a reset is running, or waits for a backup to be written. */
    private var replacing = false

    /**
     * Runs a restore or a reset, which the learner has confirmed: one confirmed while a backup is being
     * written is done once that ends. Returns false if another one is already going.
     */
    private fun replacing(block: suspend () -> Unit): Boolean {
        if (replacing) return false
        replacing = true
        val once: suspend () -> Unit = {
            try {
                block()
            } finally {
                replacing = false
            }
        }
        if (!runBusy(once)) viewModelScope.launch {
            do _busy.first { !it } while (!runBusy(once))
        }
        return true
    }

    override fun onCleared() {
        speaker.stop()
        setExportPassword(null)
        forgetPassword()
    }
}

/** How long Settings waits to hear whether the card comes, while a busy database keeps it from answering. */
internal const val OFFER_WAIT_MILLIS = 1_000L

private fun BackupException.toMessage(): SettingsMessage = when (this) {
    is BackupException.Newer -> SettingsMessage.BackupNewer
    is BackupException.Damaged -> SettingsMessage.BackupDamaged
    else -> SettingsMessage.BackupUnsupported
}

/** No after [OFFER_WAIT_MILLIS] without an answer. After a no there is no yes, which would move the list under a finger. */
internal fun Flow<Boolean>.inTime(): Flow<Boolean> = flow {
    var shown: Boolean? = null
    val late = flow<Boolean?> {
        delay(OFFER_WAIT_MILLIS)
        emit(null)
    }
    merge(this@inTime, late).collect { offer ->
        val now = if (shown == null) offer == true else shown == true && offer != false
        shown = now
        emit(now)
    }
}
