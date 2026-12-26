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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import app.ouilearn.data.Settings
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.notes.NoteMessage
import app.ouilearn.ui.notes.OpenNotes
import app.ouilearn.ui.platform.rememberBackupFolderPicker
import app.ouilearn.ui.platform.rememberNotificationPermission
import app.ouilearn.ui.platform.rememberSystemSettings
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_allow_notifications
import app.ouilearn.ui.res.action_open_settings
import app.ouilearn.ui.res.backup_folder_lost
import app.ouilearn.ui.res.listen_no_voice
import app.ouilearn.ui.res.reminders_not_allowed
import app.ouilearn.ui.res.store_backup_choose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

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
    LaunchedEffect(container) {
        container.speaker.unread.collect {
            if (voiceSaid) return@collect
            voiceSaid = true
            notes.say(
                if (system.hasSpeechSettings) {
                    NoteMessage(Res.string.listen_no_voice, Res.string.action_open_settings) { system.openSpeechSettings() }
                } else {
                    NoteMessage(Res.string.listen_no_voice)
                },
            )
        }
    }

    suspend fun sayNext(message: NoteMessage) {
        notes.message.first { it == null }
        notes.say(message)
    }
    val folders = rememberBackupFolderPicker(
        previous = { container.settingsState.value?.autoBackupFolder.orEmpty() },
        onPicked = { folder, lost ->
            container.scope.launch {
                container.settings.update { it.withAutoBackupIn(folder, lost) }
                container.autoBackupNow()
            }
        },
        onFailed = {},
    )
    val folder = settings?.autoBackupFolder.takeIf { settings?.autoBackup == true }.orEmpty()
    LaunchedEffect(ready, folder) {
        if (!ready || folder.isEmpty()) return@LaunchedEffect
        delay(SETTLED_MS)
        if (container.backupFolderLost() && container.told.first("backup_folder", folder)) {
            sayNext(NoteMessage(Res.string.backup_folder_lost, Res.string.store_backup_choose) { folders.launch(Unit) })
        }
    }
    val permission = rememberNotificationPermission { granted ->
        if (!granted) container.scope.launch { container.settings.update { it.copy(remindersEnabled = false) } }
    }
    val reminds = settings?.remindersEnabled == true
    LaunchedEffect(ready, reminds) {
        if (!ready || !reminds) return@LaunchedEffect
        delay(SETTLED_MS)
        snapshotFlow { permission.neverAsked() }.first { it }
        if (container.told.first("reminders", "off")) {
            sayNext(NoteMessage(Res.string.reminders_not_allowed, Res.string.action_allow_notifications) { permission.ask() })
        }
    }
}

/** Time for the page to come in, and for iOS to say what it allows. */
private const val SETTLED_MS = 1_000L
