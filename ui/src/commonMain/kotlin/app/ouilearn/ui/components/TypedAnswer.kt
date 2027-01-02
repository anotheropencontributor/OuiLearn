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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.ouilearn.core.deck.Region
import app.ouilearn.ui.platform.pointsWithMouse
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.conj_show_answer
import app.ouilearn.ui.res.study_check
import org.jetbrains.compose.resources.stringResource

/**
 * The answer to the question named by [key], typed in. While the question is [open] it has the
 * accent bar with these [letters], unless the answer is in [english], and Check and Show answer under it. Once checked it
 * keeps what was typed and lets go of the keyboard and the focus, so Space or Enter reach Next. Not
 * knowing is an answer too: [onShow] counts the question as missed and shows what was asked. A [reply]
 * to what was typed, for another try, stands right under the field.
 */
@Composable
fun TypedAnswer(key: Any, label: String, open: Boolean, onShow: () -> Unit, sentence: Boolean = false, english: Boolean = false, letters: List<String> = FRENCH_ACCENTS, reply: (@Composable () -> Unit)? = null, onCheck: (String) -> Unit) {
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
            onValueChange = { if (open) field = it.within(field.text) },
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
    reply?.invoke()
    val fold = LocalFold.current
    val oneRow = fold?.across == true
    val accents: (@Composable () -> Unit)? = if (english) null else {
        { FrenchAccentBar(onInsert = { field = insertAccent(field, it) }, wrap = (pointsWithMouse() && !oneRow) || fold?.across == false, letters = letters) }
    }
    val check = @Composable { modifier: Modifier ->
        Button(onClick = { check() }, shapes = pressShapes(), enabled = field.text.isNotBlank(), modifier = modifier) {
            Text(stringResource(Res.string.study_check))
        }
    }
    val show = @Composable { modifier: Modifier ->
        TextButton(onClick = onShow, modifier = modifier) { Text(stringResource(Res.string.conj_show_answer), textAlign = TextAlign.Center) }
    }
    val underFold = LocalKeysUnderFold.current
    if (underFold != null) {
        SideEffect { underFold.keys = if (open) { { KeysAndButtons(accents, { show(Modifier) }, { check(Modifier) }) } } else null }
        DisposableEffect(underFold) { onDispose { underFold.keys = null } }
    } else if (open) {
        if (oneRow) {
            KeysAndButtons(accents, { show(Modifier) }, { check(Modifier) }, inView.end(), oneRow = true)
        } else {
            accents?.invoke()
            check(Modifier.fillMaxWidth().heightIn(min = 52.dp).then(inView.end()).keepsScrollArrowOff())
            show(Modifier.fillMaxWidth().heightIn(min = 48.dp).keepsScrollArrowOff())
        }
    }
}

/** The [accents] for an answer being typed, and the buttons that end it, all in [one row][oneRow] where there is width for that and little height. */
@Composable
internal fun KeysAndButtons(accents: (@Composable () -> Unit)?, show: @Composable () -> Unit, check: @Composable () -> Unit, modifier: Modifier = Modifier, oneRow: Boolean = false) {
    val place = modifier.fillMaxWidth().keepsScrollArrowOff()
    if (oneRow) {
        Row(place, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f)) { accents?.invoke() }
            show()
            check()
        }
        return
    }
    accents?.invoke()
    SideBySideOrStacked(place, trail = true) {
        show()
        check()
    }
}

/** Where a [TypedAnswer] above a fold leaves its keys for the page to draw below it. */
@Stable
internal class KeysUnderFold {
    var keys by mutableStateOf<(@Composable () -> Unit)?>(null)
}

internal val LocalKeysUnderFold = compositionLocalOf<KeysUnderFold?> { null }
