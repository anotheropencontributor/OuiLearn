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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import app.ouilearn.data.Opening
import app.ouilearn.data.Settings
import app.ouilearn.data.SettingsRepository
import app.ouilearn.data.rescue.RescueResult
import app.ouilearn.ui.components.DamagedPage
import app.ouilearn.ui.components.DeviceFullPage
import app.ouilearn.ui.components.FolderProblemPage
import app.ouilearn.ui.components.InterfaceLanguage
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.start_blocked_advice
import app.ouilearn.ui.res.start_blocked_body
import app.ouilearn.ui.res.start_folder_advice
import app.ouilearn.ui.res.start_folder_body
import app.ouilearn.ui.res.start_folder_title
import app.ouilearn.ui.res.start_library_advice
import app.ouilearn.ui.res.start_library_body
import app.ouilearn.ui.res.start_library_title
import app.ouilearn.ui.res.start_locks_advice
import app.ouilearn.ui.res.start_locks_body
import app.ouilearn.ui.res.start_locks_title
import app.ouilearn.ui.res.start_newer_advice
import app.ouilearn.ui.res.start_newer_body
import app.ouilearn.ui.res.start_newer_title
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** What [StartProblemWindow] shows, in the learner's language and look as far as they can be read. */
@Composable
fun StartProblemPage(start: DesktopStart, onOpened: (DesktopApp) -> Unit) {
    val settings by produceState<Settings?>(null) { value = SettingsRepository(start.settingsStore).currentOrDefaults() }
    val s = settings ?: return

    suspend fun open(opening: () -> DesktopApp?): Boolean {
        val app = withContext(Dispatchers.IO) { opening() } ?: return false
        onOpened(app)
        return true
    }

    InterfaceLanguage(start.languages.shown) {
        AppLook(s) {
            when (val problem = start.problem) {
                StartProblem.Damaged -> DamagedPage(
                    settings = s,
                    retry = { open(start::open) },
                    replace = { backup ->
                        open { start.openWithoutDamaged(backup) } || start.problem != StartProblem.Damaged
                    },
                    look = { again -> start.look(s, again) },
                    goOn = { shown ->
                        withContext(Dispatchers.IO) { start.openRescued(s, shown) }.also { result ->
                            ((result as? RescueResult.Went)?.opening as? Opening.Opened)?.let { onOpened(it.data) }
                        }
                    },
                )
                StartProblem.Newer -> FolderPage(s, start.folder, Res.string.start_newer_title, Res.string.start_newer_body, Res.string.start_newer_advice)
                StartProblem.Folder -> FolderPage(s, start.folder, Res.string.start_folder_title, Res.string.start_folder_body, Res.string.start_folder_advice) { open(start::open) }
                StartProblem.NoLocks -> FolderPage(s, start.folder, Res.string.start_locks_title, Res.string.start_locks_body, Res.string.start_locks_advice) { open(start::open) }
                is StartProblem.Library -> FolderPage(s, problem.temporary, Res.string.start_library_title, Res.string.start_library_body, Res.string.start_library_advice) { open(start::open) }
                is StartProblem.Blocked -> FolderPage(s, problem.folder, Res.string.start_library_title, Res.string.start_blocked_body, Res.string.start_blocked_advice)
                else -> DeviceFullPage(
                    settings = s,
                    computer = true,
                    // Elsewhere the learner's folder stays when the app goes.
                    warnOfUninstalling = start.storeCopy,
                    first = remember { start.isFirst() },
                    retry = { open(start::open) },
                )
            }
        }
    }
}

/** What is wrong with a [folder] the app needs, named in [body], and a button that looks again where [retry] can help. */
@Composable
private fun FolderPage(settings: Settings, folder: File, title: StringResource, body: StringResource, advice: StringResource, retry: (suspend () -> Boolean)? = null) =
    FolderProblemPage(settings, stringResource(title), listOf(stringResource(body, folder.path), stringResource(advice)), retry)
