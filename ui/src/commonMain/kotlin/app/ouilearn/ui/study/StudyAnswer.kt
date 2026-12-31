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

package app.ouilearn.ui.study

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.ouilearn.core.answer.DiffWord
import app.ouilearn.core.answer.SentenceDiff
import app.ouilearn.core.answer.Verdict
import app.ouilearn.core.deck.Region
import app.ouilearn.data.TypedWord
import app.ouilearn.data.db.Direction
import app.ouilearn.ui.components.AnswerInView
import app.ouilearn.ui.components.KeysAndButtons
import app.ouilearn.ui.components.LocalFold
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.components.TonalIconButton
import app.ouilearn.ui.components.VerdictIcon
import app.ouilearn.ui.components.WithoutWordsOffered
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.entrance
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.isCommandPress
import app.ouilearn.ui.components.keepsScrollArrowOff
import app.ouilearn.ui.components.panelOutline
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.rememberArrival
import app.ouilearn.ui.components.verdictContainer
import app.ouilearn.ui.components.verdictInk
import app.ouilearn.ui.components.within
import app.ouilearn.ui.platform.pointsWithMouse
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.answer_flip
import app.ouilearn.ui.res.mistakes_you_answered
import app.ouilearn.ui.res.study_check
import app.ouilearn.ui.res.study_show_answer
import app.ouilearn.ui.res.study_type_answers
import app.ouilearn.ui.res.study_type_english
import app.ouilearn.ui.res.study_type_french
import app.ouilearn.ui.res.study_type_heard
import app.ouilearn.ui.res.verdict_accents
import app.ouilearn.ui.res.verdict_alternative
import app.ouilearn.ui.res.verdict_article
import app.ouilearn.ui.res.verdict_close
import app.ouilearn.ui.res.verdict_correct
import app.ouilearn.ui.res.verdict_gender
import app.ouilearn.ui.res.verdict_same_english
import app.ouilearn.ui.res.verdict_same_sound
import app.ouilearn.ui.res.verdict_typed_means
import app.ouilearn.ui.res.verdict_wrong
import app.ouilearn.ui.res.verdict_wrong_accents
import org.jetbrains.compose.resources.stringResource

/** An answer being typed: its field, and the accents and buttons under it, which a fold may keep apart. */
@Stable
internal class TypedCardAnswer {
    val focus = FocusRequester()

    /** With its cursor, so an accent button types at the cursor and the next letter goes after it. */
    var field by mutableStateOf(TextFieldValue())

    /** Whether something was typed in the field, which Ctrl Z then takes back first. */
    var edited = false
}

/** What is typed for the card in [state], with the cursor put in its field once for each card, and again as the phone is folded. */
@Composable
internal fun rememberTypedCardAnswer(state: StudyUiState): TypedCardAnswer {
    val keyboard = LocalSoftwareKeyboardController.current
    val fold = LocalFold.current
    val typed = remember(state.card?.entryId, state.card?.direction, state.cardToken) {
        TypedCardAnswer().apply { field = TextFieldValue(state.typed, TextRange(state.typed.length)) }
    }
    // Android opens the keyboard only for the window in front, which can still be a menu's as the field comes in.
    val inFront = LocalWindowInfo.current.isWindowFocused
    // Each new card puts the cursor in the answer field, so the keyboard is ready without a tap.
    var ready by remember(typed, fold) { mutableStateOf(false) }
    LaunchedEffect(typed, fold, inFront) {
        if (ready) return@LaunchedEffect
        val focused = runCatching { typed.focus.requestFocus() }.isSuccess
        if (inFront && focused) {
            ready = true
            keyboard?.show()
        }
    }
    return typed
}

/** Typing a listening card means writing down the French that was heard. */
private val StudyUiState.typesFrench: Boolean
    get() = card?.direction == Direction.Production || card?.direction == Direction.Listening

@Composable
internal fun TypedField(typed: TypedCardAnswer, state: StudyUiState, vm: StudyViewModel, inView: AnswerInView) {
    val keyboard = LocalSoftwareKeyboardController.current
    WithoutWordsOffered {
        OutlinedTextField(
            value = typed.field,
            onValueChange = {
                if (it.text != typed.field.text) typed.edited = true
                typed.field = it.within(typed.field.text)
                vm.onTyped(typed.field.text)
            },
            // A field keeps every Ctrl Z to itself. With nothing in it to take back, the key is for the last answer, as on the other cards.
            modifier = Modifier.fillMaxWidth().onPreviewKeyEvent { event ->
                val undoes = event.isCommandPress() && event.key == Key.Z && !typed.edited && typed.field.text.isEmpty() && state.canUndo
                if (undoes) vm.undo()
                undoes
            }.focusRequester(typed.focus).then(inView.field()).keepsScrollArrowOff(),
            singleLine = true,
            label = {
                Text(
                    stringResource(
                        when {
                            state.card?.direction == Direction.Production -> Res.string.study_type_french
                            state.typesFrench -> Res.string.study_type_heard
                            else -> Res.string.study_type_english
                        },
                    ),
                )
            },
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                imeAction = ImeAction.Done,
                hintLocales = LocaleList(if (!state.typesFrench) "en" else if (state.settings.region == Region.Quebec) "fr-CA" else "fr-FR"),
            ),
            keyboardActions = KeyboardActions(onDone = {
                keyboard?.hide()
                vm.check()
            }),
        )
    }
}

/** The accents, and the buttons that end the answer, all [in one row][oneRow] where the page is wide and low. */
@Composable
internal fun TypedKeys(typed: TypedCardAnswer, state: StudyUiState, vm: StudyViewModel, inView: AnswerInView? = null, oneRow: Boolean = false) {
    val keyboard = LocalSoftwareKeyboardController.current
    val beside = LocalFold.current?.across == false
    val accents = @Composable {
        app.ouilearn.ui.components.FrenchAccentBar(
            onInsert = { accent ->
                typed.field = app.ouilearn.ui.components.insertAccent(typed.field, accent)
                vm.onTyped(typed.field.text)
            },
            wrap = beside || (pointsWithMouse() && !oneRow),
        )
    }
    val show = @Composable {
        TextButton(onClick = {
            keyboard?.hide()
            vm.reveal()
        }) {
            Text(stringResource(Res.string.study_show_answer))
        }
    }
    val check = @Composable {
        BesideTyping(state, vm, least = 48.dp, fill = !oneRow) { place ->
            Button(
                onClick = {
                    keyboard?.hide()
                    vm.check()
                },
                shapes = pressShapes(),
                enabled = state.typed.isNotBlank(),
                modifier = place,
            ) {
                Text(stringResource(Res.string.study_check))
            }
        }
    }
    KeysAndButtons(accents.takeIf { state.typesFrench }, show, check, inView?.end() ?: Modifier, oneRow)
}

/**
 * The [button] that goes on with a card, and to its right a round one as tall that goes over to typing the answers,
 * or back to turning the cards over, for the next cards too. Its icon and its name say which of them it leads to. With large text it grows in height alone, so the
 * [button] keeps its words. A card whose answer can't be typed has the first alone.
 */
@Composable
internal fun BesideTyping(state: StudyUiState, vm: StudyViewModel, least: Dp, fill: Boolean = true, button: @Composable (Modifier) -> Unit) {
    val keyboard = LocalSoftwareKeyboardController.current
    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        button((if (fill) Modifier.weight(1f) else Modifier).fillMaxHeight().heightIn(min = least))
        if (state.canType) {
            val label = stringResource(if (state.typing) Res.string.answer_flip else Res.string.study_type_answers)
            Tip(label) {
                TonalIconButton(
                    onClick = {
                        if (state.typing) keyboard?.hide()
                        vm.setTyping(!state.typing)
                    },
                    modifier = Modifier.width(least).fillMaxHeight(),
                ) {
                    Icon(if (state.typing) Icons.Outlined.Style else Icons.Outlined.Keyboard, contentDescription = label)
                }
            }
        }
    }
}

@Composable
internal fun TypedAnswer(typed: TypedCardAnswer, state: StudyUiState, vm: StudyViewModel, inView: AnswerInView, oneRow: Boolean = false) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TypedField(typed, state, vm, inView)
        TypedKeys(typed, state, vm, inView, oneRow)
    }
}

@Composable
internal fun VerdictBanner(verdict: Verdict, matched: String?, typed: String, sentence: String? = null, accentsOnly: Boolean = false, typedWord: TypedWord? = null) {
    val good = verdict.countsAsRight()
    // The answer as the card shows it; what was typed stays as typed.
    val answer = fr(matched.orEmpty())
    val text = when (verdict) {
        Verdict.Correct -> stringResource(Res.string.verdict_correct)
        Verdict.CorrectWithAccentSlip -> stringResource(Res.string.verdict_accents, answer)
        Verdict.WrongGender -> stringResource(Res.string.verdict_gender)
        Verdict.MissingArticle -> stringResource(Res.string.verdict_article, answer)
        Verdict.Alternative -> stringResource(Res.string.verdict_alternative, answer)
        Verdict.SameEnglish -> stringResource(Res.string.verdict_same_english, answer)
        Verdict.SameSound -> stringResource(Res.string.verdict_same_sound, answer)
        Verdict.Close -> stringResource(Res.string.verdict_close, answer)
        Verdict.Wrong -> if (accentsOnly) stringResource(Res.string.verdict_wrong_accents, answer) else stringResource(Res.string.verdict_wrong)
    }
    Surface(
        color = verdictContainer(good),
        contentColor = verdictInk(good),
        shape = MaterialTheme.shapes.medium,
        border = panelOutline(),
        modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp).entrance(rememberArrival(), rise = 12.dp).semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                VerdictIcon(good)
                Text(text, style = MaterialTheme.typography.bodyLarge)
            }
            // What was typed stays visible, so the learner can compare it with the answer below.
            if (verdict != Verdict.Correct && typed.isNotBlank()) {
                val answered = stringResource(Res.string.mistakes_you_answered, typed.trim())
                // In a sentence, the words that differ from the card's are underlined, so ten words
                // don't have to be compared by eye.
                val marks = if (sentence == null || verdict.countsAsRight()) emptyList() else SentenceDiff.typed(typed, matched ?: sentence)
                Text(markWords(answered, typed.trim(), marks), style = MaterialTheme.typography.bodyMedium)
            }
            typedWord?.let {
                val about = it.difference?.let { line -> fr(line) }
                    ?: stringResource(Res.string.verdict_typed_means, fr(it.term), en(it.meanings.joinToString(", ")))
                Text(about, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/** [text] with the words of [marks] that didn't match, found in order inside [typed], in bold and underlined. */
private fun markWords(text: String, typed: String, marks: List<DiffWord>): androidx.compose.ui.text.AnnotatedString =
    androidx.compose.ui.text.buildAnnotatedString {
        append(text)
        var at = text.indexOf(typed).coerceAtLeast(0)
        for (word in marks) {
            val start = text.indexOf(word.text, at)
            if (start < 0) break
            if (!word.matched) {
                addStyle(
                    androidx.compose.ui.text.SpanStyle(
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                        textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline,
                    ),
                    start,
                    start + word.text.length,
                )
            }
            at = start + word.text.length
        }
    }
