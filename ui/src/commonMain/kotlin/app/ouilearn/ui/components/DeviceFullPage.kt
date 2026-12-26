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
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.ouilearn.data.FIRST_SPACE_NEEDED_MB
import app.ouilearn.data.SPACE_NEEDED_MB
import app.ouilearn.data.Settings
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.full_advice
import app.ouilearn.ui.res.full_advice_computer
import app.ouilearn.ui.res.full_body
import app.ouilearn.ui.res.full_body_first
import app.ouilearn.ui.res.full_still
import app.ouilearn.ui.res.full_storage_settings
import app.ouilearn.ui.res.full_title
import app.ouilearn.ui.res.full_title_computer
import app.ouilearn.ui.res.full_trying
import app.ouilearn.ui.res.full_warning
import app.ouilearn.ui.res.unsaved_retry
import org.jetbrains.compose.resources.stringResource

/**
 * The [ProblemPage] for a device that is too full to open the learner's data, with a button that tries
 * again. [retry] opens the data and says whether it could, and the caller then shows the app. The page
 * also tries by itself each time the learner comes back to it, from deleting something say.
 *
 * [computer] chooses the words, and so does [first], for a learner who has no progress yet. [warnOfUninstalling] is for a device where uninstalling deletes the
 * progress. [openStorageSettings] is null where the system has no such page.
 */
@Composable
fun DeviceFullPage(
    settings: Settings,
    computer: Boolean,
    warnOfUninstalling: Boolean,
    retry: suspend () -> Boolean,
    first: Boolean = false,
    openStorageSettings: (() -> Unit)? = null,
) {
    val attempts = rememberAttempts()

    // The page has only just shown when this first runs, right after the start failed.
    var returning by remember { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (returning) attempts.makeQuietly(retry)
        returning = true
    }

    ProblemPage(
        settings,
        Icons.Outlined.Storage,
        stringResource(if (computer) Res.string.full_title_computer else Res.string.full_title),
        listOfNotNull(
            if (first) stringResource(Res.string.full_body_first, FIRST_SPACE_NEEDED_MB) else stringResource(Res.string.full_body, SPACE_NEEDED_MB),
            stringResource(if (computer) Res.string.full_advice_computer else Res.string.full_advice),
            if (warnOfUninstalling && !first) stringResource(Res.string.full_warning) else null,
        ),
    ) {
        val still = stringResource(Res.string.full_still)
        AttemptLine(attempts, stringResource(Res.string.full_trying))
        AttemptButton(stringResource(Res.string.unsaved_retry), attempts.running) { attempts.make(still, retry) }
        openStorageSettings?.let { OtherWay(stringResource(Res.string.full_storage_settings), it) }
    }
}
