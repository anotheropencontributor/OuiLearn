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

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.dp
import app.ouilearn.core.deck.Region
import app.ouilearn.ui.platform.pointsWithMouse
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.conj_show_answer
import app.ouilearn.ui.res.study_check
import org.jetbrains.compose.resources.stringResource

/**
 * The answer to the question named by [key], typed in. While the question is [open] it has the
 * accent bar, unless the answer is in [english], and Check under it. Once checked it keeps what was
 * typed and lets go of the keyboard and the focus, so Space or Enter reach Next.
 */
@Composable
fun TypedAnswer(key: Any, label: String, open: Boolean, sentence: Boolean = false, english: Boolean = false, onCheck: (String) -> Unit) {
    var field by rememberSaveable(key, stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue("")) }
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = LocalFocusManager.current
    LaunchedEffect(open) { if (!open) focus.clearFocus() }
    val inView = rememberAnswerInView(key)

    fun check() {
        if (!open || field.text.isBlank()) return
        keyboard?.hide()
        onCheck(field.text)
    }
    WithoutWordsOffered {
        OutlinedTextField(
            value = field,
            onValueChange = { if (open) field = it },
            label = { Text(label) },
            singleLine = true,
            readOnly = !open,
            keyboardOptions = KeyboardOptions(
                capitalization = if (sentence) KeyboardCapitalization.Sentences else KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                imeAction = ImeAction.Done,
                // Asks for a keyboard layout in the answer's language, with its accents, where one is installed.
                hintLocales = LocaleList(if (english) "en" else if (LocalRegion.current == Region.Quebec) "fr-CA" else "fr-FR"),
            ),
            keyboardActions = KeyboardActions(onDone = { check() }),
            modifier = Modifier.fillMaxWidth().then(inView.field()).answerField(key, open).keepsScrollArrowOff(),
        )
    }
    if (open) {
        if (!english) FrenchAccentBar(onInsert = { field = insertAccent(field, it) }, wrap = pointsWithMouse())
        Button(
            onClick = ::check,
            shapes = pressShapes(),
            enabled = field.text.isNotBlank(),
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).then(inView.end()).keepsScrollArrowOff(),
        ) {
            Text(stringResource(Res.string.study_check))
        }
    }
}

/** Under a [TypedAnswer]: not knowing is an answer too. It counts as missed and shows what was asked. */
@Composable
fun ShowAnswer(onShow: () -> Unit) {
    TextButton(onClick = onShow, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).keepsScrollArrowOff()) {
        Text(stringResource(Res.string.conj_show_answer))
    }
}
