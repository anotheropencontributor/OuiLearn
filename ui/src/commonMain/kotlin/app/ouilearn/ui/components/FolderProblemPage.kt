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

package app.ouilearn.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.runtime.Composable
import app.ouilearn.data.Settings
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.start_folder_still
import app.ouilearn.ui.res.start_folder_trying
import app.ouilearn.ui.res.unsaved_retry
import org.jetbrains.compose.resources.stringResource

/**
 * The [ProblemPage] for a folder that the app needs and can't use. [lines] name it and say what to do, and
 * [retry] looks again and says whether the app could open. It is null where that can't help.
 */
@Composable
fun FolderProblemPage(settings: Settings, title: String, lines: List<String>, retry: (suspend () -> Boolean)?) {
    val attempts = rememberAttempts()
    ProblemPage(settings, Icons.Outlined.FolderOpen, title, lines) {
        if (retry == null) return@ProblemPage
        val still = stringResource(Res.string.start_folder_still)
        AttemptLine(attempts, stringResource(Res.string.start_folder_trying))
        AttemptButton(stringResource(Res.string.unsaved_retry), attempts.running) { attempts.make(still, retry) }
    }
}
