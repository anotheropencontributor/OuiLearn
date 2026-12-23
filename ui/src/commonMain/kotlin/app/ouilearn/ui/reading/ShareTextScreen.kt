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

package app.ouilearn.ui.reading

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import app.ouilearn.core.reading.OwnText
import app.ouilearn.core.reading.OwnTextForm
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.own_share
import app.ouilearn.ui.res.own_share_body
import app.ouilearn.ui.res.own_share_how
import app.ouilearn.ui.res.own_share_rights
import app.ouilearn.ui.routine.Quiet
import app.ouilearn.ui.routine.ShareMessage
import app.ouilearn.ui.routine.SharePage
import org.jetbrains.compose.resources.stringResource

/** The learner's own text [id] as a message to send, all of it to see first. */
@Composable
fun ShareTextScreen(id: String, onBack: () -> Unit) {
    val texts = appContainer().texts
    var text by remember(id) { mutableStateOf<OwnText?>(null) }
    LaunchedEffect(id) { text = texts.get(id)?.own ?: return@LaunchedEffect onBack() }
    val how = stringResource(Res.string.own_share_how)
    SharePage(
        stringResource(Res.string.own_share),
        stringResource(Res.string.own_share_body),
        text?.let { ShareMessage("$how\n\n${OwnTextForm.write(it)}", texts = 1) },
        onBack,
        before = { Quiet(stringResource(Res.string.own_share_rights)) },
    )
}
