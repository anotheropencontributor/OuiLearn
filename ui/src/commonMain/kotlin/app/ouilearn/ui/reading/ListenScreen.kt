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

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.ouilearn.ui.components.FeatureInfo
import app.ouilearn.ui.components.InfoButton
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.mistakes.BackBar
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.listen_to_text
import app.ouilearn.ui.theme.Spacing
import org.jetbrains.compose.resources.stringResource

/** The reading list, with each text opening to be read aloud. */
@Composable
fun ListenScreen(onBack: () -> Unit, onSearch: () -> Unit, onOpen: (String) -> Unit) {
    PageScaffold(topBar = { BackBar(stringResource(Res.string.listen_to_text), onBack) { InfoButton(FeatureInfo.Reading) } }) { padding ->
        ReadingList(
            onSearch = onSearch,
            onOpen = onOpen,
            contentPadding = PaddingValues(start = Spacing.l, top = Spacing.s, end = Spacing.l, bottom = 32.dp),
            modifier = Modifier.padding(padding),
            listen = true,
        )
    }
}
