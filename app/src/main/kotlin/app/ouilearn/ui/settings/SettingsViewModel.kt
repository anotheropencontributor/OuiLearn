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

package app.ouilearn.ui.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.ouilearn.AppContainer
import app.ouilearn.R
import app.ouilearn.core.backup.BackupException
import app.ouilearn.data.AutoBackup
import app.ouilearn.data.Settings
import app.ouilearn.sound.Sound
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface BackupPrompt {
    data class ImportPassword(val uri: Uri, val wrong: Boolean = false) : BackupPrompt
    data class ConfirmImport(val uri: Uri, val password: CharArray?) : BackupPrompt
}

class SettingsViewModel(private val container: AppContainer) : ViewModel() {
    val settings: StateFlow<Settings?> = container.settings.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _message = MutableStateFlow<Int?>(null)
    val message: StateFlow<Int?> = _message.asStateFlow()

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

    fun update(transform: (Settings) -> Settings) = viewModelScope.launch { container.settings.update(transform) }

    fun showMessage(message: Int) {
        _message.value = message
    }

    /** Saves the chosen folder, then writes a first backup into it, so the learner sees it works. */
    fun setAutoBackupFolder(uri: String) {
        val chosen = { s: Settings -> s.copy(autoBackup = true, autoBackupFolder = uri) }
        val started = runBusy {
            _message.value = try {
                // Saved first: the backup reads the folder from settings.
                container.settings.update(chosen)
                if (AutoBackup.run(container.context, container)) R.string.backup_exported else R.string.auto_backup_failed
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                R.string.auto_backup_failed
            }
        }
        // Something else is running: keep the folder, and the daily backup will use it.
        if (!started) update(chosen)
    }

    /** Writes an automatic backup right away, so the learner sees the folder works. */
    fun backupNow() = runBusy {
        _message.value = try {
            if (AutoBackup.run(container.context, container)) R.string.backup_exported else R.string.auto_backup_failed
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            R.string.auto_backup_failed
        }
    }

    fun resetEverything() = runBusy {
        try {
            container.resetEverything()
            _resetDone.value = true
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            _message.value = R.string.backup_failed
        }
    }

    fun resetHandled() {
        _resetDone.value = false
    }

    fun messageShown() {
        _message.value = null
    }

    fun dismissPrompt() {
        (_prompt.value as? BackupPrompt.ConfirmImport)?.password?.fill(' ')
        _prompt.value = null
    }

    fun testVoice() = viewModelScope.launch {
        container.speaker.speak("Bonjour ! On se voit demain matin.", container.settings.current())
    }

    /** Plays the right-answer sound at [volume], so the learner hears the volume they picked. */
    fun previewSound(volume: Float) = viewModelScope.launch {
        container.sounds.play(Sound.Correct, container.settings.current().copy(soundEffects = true, soundVolume = volume))
    }

    fun export(uri: Uri, expectEncrypted: Boolean = false) {
        val password = exportPassword
        exportPassword = null
        if (expectEncrypted && password == null) {
            _message.value = R.string.backup_failed
            return
        }
        val started = work {
            container.backups.export(uri, password)
            R.string.backup_exported
        }
        // Once started, the export wipes the password itself.
        if (!started) password?.fill(' ')
    }

    fun exportAnki(uri: Uri) {
        work {
            container.backups.exportAnki(uri, onlyStarted = false)
            R.string.anki_exported
        }
    }

    fun pickedImport(uri: Uri) {
        if (_busy.value) return
        viewModelScope.launch {
            _prompt.value = try {
                if (container.backups.isEncrypted(uri)) BackupPrompt.ImportPassword(uri) else BackupPrompt.ConfirmImport(uri, null)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _message.value = R.string.backup_unreadable
                null
            }
        }
    }

    fun confirmPassword(uri: Uri, password: CharArray) {
        _prompt.value = BackupPrompt.ConfirmImport(uri, password)
    }

    fun import(uri: Uri, password: CharArray?) {
        _prompt.value = null
        val started = runBusy {
            _message.value = try {
                container.restore(uri, password)
                R.string.backup_imported
            } catch (e: CancellationException) {
                throw e
            } catch (e: BackupException.WrongPassword) {
                _prompt.value = BackupPrompt.ImportPassword(uri, wrong = true)
                null
            } catch (e: BackupException) {
                R.string.backup_unsupported
            } catch (e: Exception) {
                R.string.backup_unreadable
            }
        }
        // Once started, the restore wipes the password itself.
        if (!started) password?.fill(' ')
    }

    /** Runs [block] unless another backup, restore or reset is still going. Returns false if it didn't start. */
    private fun work(block: suspend () -> Int): Boolean = runBusy {
        _message.value = try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            R.string.backup_failed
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

    override fun onCleared() {
        container.speaker.stop()
        setExportPassword(null)
        (_prompt.value as? BackupPrompt.ConfirmImport)?.password?.fill(' ')
    }
}
