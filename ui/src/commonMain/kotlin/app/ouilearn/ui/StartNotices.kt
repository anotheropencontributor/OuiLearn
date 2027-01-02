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

package app.ouilearn.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import app.ouilearn.data.Settings
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.notes.NoteMessage
import app.ouilearn.ui.notes.OpenNotes
import app.ouilearn.ui.platform.SpeechEnd
import app.ouilearn.ui.platform.SystemSettings
import app.ouilearn.ui.platform.rememberBackupFolderPicker
import app.ouilearn.ui.platform.rememberNotificationPermission
import app.ouilearn.ui.platform.rememberSystemSettings
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_allow_notifications
import app.ouilearn.ui.res.action_open_settings
import app.ouilearn.ui.res.auto_backup_failed
import app.ouilearn.ui.res.backup_folder_lost
import app.ouilearn.ui.res.listen_busy
import app.ouilearn.ui.res.listen_voice_failed
import app.ouilearn.ui.res.reminder_permission_denied
import app.ouilearn.ui.res.reminders_not_allowed
import app.ouilearn.ui.res.store_backup_choose
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Says [why] some French wasn't read aloud, unless someone stopped it. */
internal fun OpenNotes.sayUnread(why: SpeechEnd, system: SystemSettings) {
    val message = when (why) {
        SpeechEnd.Finished, SpeechEnd.Stopped -> return
        SpeechEnd.Busy -> return say(NoteMessage(Res.string.listen_busy))
        SpeechEnd.Failed -> Res.string.listen_voice_failed
        SpeechEnd.NoVoice -> system.noVoice
    }
    say(if (system.hasSpeechSettings) NoteMessage(message, Res.string.action_open_settings) { system.openSpeechSettings() } else NoteMessage(message))
}

/**
 * Says at the foot of the page what the device doesn't let the app do, with a button that puts it
 * right: read French aloud, or, after a move to a new device, back up and remind. [ready] is when
 * nothing else has a question for the learner.
 */
@Composable
internal fun StartNotices(settings: Settings?, ready: Boolean, notes: OpenNotes) {
    val container = appContainer()
    val system = rememberSystemSettings()
    var voiceSaid by rememberSaveable { mutableStateOf(false) }
    var busySaid by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(container) {
        container.speaker.unread.collect { why ->
            val busy = why == SpeechEnd.Busy
            if (if (busy) busySaid else voiceSaid) return@collect
            if (busy) busySaid = true else voiceSaid = true
            notes.sayUnread(why, system)
        }
    }

    // One at a time, and noted as said only once it is: leaving the page while another message stands
    // there ends the wait, and the notice then comes on the next page that has room for it.
    val turn = remember { Mutex() }
    suspend fun sayOnce(what: String, which: String, message: NoteMessage) = turn.withLock {
        notes.message.first { it == null }
        if (container.told.first(what, which)) notes.say(message)
    }

    var choose by remember { mutableStateOf<() -> Unit>({}) }
    fun notSaved() = notes.say(NoteMessage(Res.string.auto_backup_failed, Res.string.store_backup_choose) { withContext(Dispatchers.Main) { choose() } })
    val folders = rememberBackupFolderPicker(
        previous = { container.settingsState.value?.autoBackupFolder.orEmpty() },
        onPicked = { folder, lost ->
            container.scope.launch {
                val saved = try {
                    container.settings.update { it.withAutoBackupIn(folder, lost) }
                    container.autoBackupNow()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    false
                }
                if (!saved) notSaved()
            }
        },
        onFailed = { notSaved() },
    )
    SideEffect { choose = { folders.launch(Unit) } }
    val folder = settings?.autoBackupFolder.takeIf { settings?.autoBackup == true }.orEmpty()
    LaunchedEffect(ready, folder) {
        if (!ready || folder.isEmpty()) return@LaunchedEffect
        delay(SETTLED_MS)
        if (container.backupFolderLost()) {
            sayOnce("backup_folder", folder, NoteMessage(Res.string.backup_folder_lost, Res.string.store_backup_choose) { withContext(Dispatchers.Main) { choose() } })
        }
    }
    val permission = rememberNotificationPermission { granted ->
        if (granted) return@rememberNotificationPermission
        container.scope.launch { container.settings.update { it.copy(remindersEnabled = false) } }
        // Android refuses by itself, without asking, where it was refused before.
        notes.say(
            NoteMessage(Res.string.reminder_permission_denied, Res.string.action_open_settings) {
                container.settings.update { it.copy(remindersEnabled = true) }
                withContext(Dispatchers.Main) { system.openNotificationSettings() }
            },
        )
    }
    val reminds = settings?.remindersEnabled == true
    LaunchedEffect(ready, reminds) {
        if (!ready || !reminds) return@LaunchedEffect
        delay(SETTLED_MS)
        snapshotFlow { permission.neverAsked() }.first { it }
        sayOnce("reminders", "off", NoteMessage(Res.string.reminders_not_allowed, Res.string.action_allow_notifications) { permission.ask() })
    }
}

/** Time for the page to come in. */
private const val SETTLED_MS = 1_000L
