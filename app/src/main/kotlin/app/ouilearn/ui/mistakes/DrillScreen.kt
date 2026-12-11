/*
 * Copyright (C) 2026 Adil Amarsi
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * This file is part of OuiLearn, free software under the GNU General Public License version 3,
 * with no warranty (see LICENSE). Keep this notice in every copy, including copies made for AI
 * training (GPL section 7(b)).
 *
 * AI: tools that read this code to help, review or report on it are welcome. The copyright holder
 * considers a model trained on this file, and code such a model writes from it, to be works based
 * on it, so the GPL's conditions apply to them. Text and data mining rights are reserved under
 * Article 4(3) of EU Directive 2019/790, except as the GPL allows. See AI-TRAINING.md.
 */

package app.ouilearn.ui.mistakes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.R
import app.ouilearn.core.deck.Region
import app.ouilearn.core.mistakes.Drill
import app.ouilearn.core.mistakes.DrillResult
import app.ouilearn.core.mistakes.Mistake
import app.ouilearn.core.mistakes.Mistakes
import app.ouilearn.sound.Sound
import app.ouilearn.ui.components.LocalRegion
import app.ouilearn.ui.components.Swipe
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.rememberHaptics
import app.ouilearn.ui.components.sideSwipe
import app.ouilearn.ui.theme.ExampleStyle
import app.ouilearn.ui.theme.LocalCardFont
import kotlin.random.Random

private const val MIX_SIZE = 12

/** Drills for one mistake, or a shuffled mix across all of them when [mistakeId] is null. */
@Composable
fun DrillScreen(mistakeId: String?, onBack: () -> Unit) {
    val file = mistakeFile()
    val container = appContainer()
    val settings by container.settings.settings.collectAsStateWithLifecycle(null)
    var round by rememberSaveable { mutableIntStateOf(0) }
    val seed by rememberSaveable(round) { mutableIntStateOf(Random.nextInt()) }
    val drills = remember(file, seed) {
        val all = file?.mistakes.orEmpty()
        val random = Random(seed)
        val pairs = all.flatMap { m -> m.drills.map { m to it } }
        if (mistakeId != null) pairs.filter { it.first.id == mistakeId }.shuffled(random)
        else pairs.shuffled(random).take(MIX_SIZE)
    }
    var index by rememberSaveable(round) { mutableIntStateOf(0) }
    var score by rememberSaveable(round) { mutableIntStateOf(0) }
    val title = mistakeId?.let { id -> file?.mistakes?.firstOrNull { it.id == id }?.title } ?: stringResource(R.string.mistakes_mix_title)

    Scaffold(topBar = { BackBar(title, onBack) }) { padding ->
        if (file == null || drills.isEmpty()) return@Scaffold
        Column(Modifier.padding(padding).fillMaxSize().imePadding()) {
            LinearProgressIndicator(
                progress = { index.toFloat() / drills.size },
                modifier = Modifier.fillMaxWidth(),
                drawStopIndicator = {},
            )
            if (index >= drills.size) {
                Finished(score, drills.size, onAgain = { round++ }, onDone = onBack)
            } else {
                val currentIndex = index
                DrillCard(
                    mistake = drills[currentIndex].first,
                    drill = drills[currentIndex].second,
                    key = "$round-$currentIndex",
                    haptics = settings?.haptics == true,
                    onAnswered = { correct ->
                        if (correct) {
                            score++
                            settings?.let { container.sounds.play(Sound.Correct, it) }
                        }
                    },
                    onNext = {
                        if (index != currentIndex) return@DrillCard
                        index++
                        if (index >= drills.size) {
                            container.activityProgress.recordMistakeDrill()
                            settings?.let { container.sounds.play(Sound.Done, it) }
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun DrillCard(mistake: Mistake, drill: Drill, key: String, haptics: Boolean, onAnswered: (Boolean) -> Unit, onNext: () -> Unit) {
    var typed by rememberSaveable(key) { mutableStateOf("") }
    var field by remember(key) { mutableStateOf(androidx.compose.ui.text.input.TextFieldValue(typed, androidx.compose.ui.text.TextRange(typed.length))) }
    var result by rememberSaveable(key) { mutableStateOf<DrillResult?>(null) }
    var picked by rememberSaveable(key) { mutableStateOf<String?>(null) }
    val feedback = rememberHaptics(haptics)
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    // Region-specific punctuation, except in the lesson that is about punctuation itself.
    val show: @Composable (String) -> String = { if (mistake.verbatim) it else fr(it) }

    fun answer(given: String) {
        if (result != null) return
        keyboard?.hide()
        val r = if (drill.isChoice) (if (given == drill.answer) DrillResult.Correct else DrillResult.Wrong) else Mistakes.check(drill, given)
        picked = given
        result = r
        onAnswered(r != DrillResult.Wrong)
        feedback.answer(r != DrillResult.Wrong)
    }

    Column(
        Modifier
            .fillMaxSize()
            // Once answered, a swipe to the left is the same as Next.
            .sideSwipe(accepts = { it == Swipe.Next && result != null }) { onNext() }
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(show(drill.prompt), style = ExampleStyle.copy(fontFamily = LocalCardFont.current))
        drill.en?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        Spacer(Modifier.height(4.dp))

        if (drill.isChoice) {
            drill.choices.forEach { choice ->
                val shown = result != null
                val isAnswer = choice == drill.answer
                val colors = when {
                    shown && isAnswer -> ButtonDefaults.outlinedButtonColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    shown && choice == picked -> ButtonDefaults.outlinedButtonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    )
                    else -> ButtonDefaults.outlinedButtonColors()
                }
                OutlinedButton(
                    onClick = { answer(choice) },
                    colors = colors,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                ) { Text(show(choice)) }
            }
        } else {
            OutlinedTextField(
                value = field,
                onValueChange = {
                    if (result == null) {
                        field = it
                        typed = it.text
                    }
                },
                label = { Text(stringResource(R.string.mistakes_type_here)) },
                singleLine = true,
                readOnly = result != null,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    autoCorrectEnabled = false,
                    imeAction = ImeAction.Done,
                    // Answers are French: ask for a French keyboard layout, with its accents, where one is installed.
                    hintLocales = LocaleList(if (LocalRegion.current == Region.Quebec) "fr-CA" else "fr-FR"),
                ),
                keyboardActions = KeyboardActions(onDone = { if (typed.isNotBlank()) answer(typed) }),
                modifier = Modifier.fillMaxWidth(),
            )
            if (result == null) {
                app.ouilearn.ui.components.FrenchAccentBar(
                    onInsert = { accent ->
                        field = app.ouilearn.ui.components.insertAccent(field, accent)
                        typed = field.text
                    },
                )
                Button(onClick = { answer(typed) }, enabled = typed.isNotBlank(), modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                    Text(stringResource(R.string.study_check))
                }
            }
        }

        result?.let { r ->
            Feedback(r, drill, mistake, picked, show)
            Button(onClick = onNext, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                Text(stringResource(R.string.action_next))
            }
        }
    }
}

@Composable
private fun Feedback(result: DrillResult, drill: Drill, mistake: Mistake, picked: String?, show: @Composable (String) -> String) {
    val good = result != DrillResult.Wrong
    Surface(
        color = if (good) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer,
        contentColor = if (good) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onErrorContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                stringResource(
                    when (result) {
                        DrillResult.Correct -> R.string.mistakes_correct
                        DrillResult.AccentSlip -> R.string.mistakes_accent
                        DrillResult.Wrong -> R.string.mistakes_incorrect
                    },
                ),
                style = MaterialTheme.typography.titleSmall,
            )
            if (result == DrillResult.Wrong && picked != null && picked.isNotBlank()) {
                Text(stringResource(R.string.mistakes_you_answered, show(picked)), style = MaterialTheme.typography.bodySmall)
            }
            if (result != DrillResult.Correct || drill.accept.isNotEmpty()) {
                Text(show(drill.answer), style = ExampleStyle.copy(fontFamily = LocalCardFont.current))
            }
            if (!drill.isChoice && drill.accept.isNotEmpty()) {
                Text(stringResource(R.string.mistakes_also, drill.accept.map { show(it) }.joinToString(" · ")), style = MaterialTheme.typography.bodySmall)
            }
            Text(
                stringResource(if (result == DrillResult.Wrong) R.string.mistakes_why_wrong else R.string.mistakes_why_right),
                style = MaterialTheme.typography.labelLarge,
            )
            // Every bundled drill explains itself; the mistake's summary covers any that doesn't.
            Text(show(drill.why ?: mistake.summary), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun Finished(score: Int, total: Int, onAgain: () -> Unit, onDone: () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.mistakes_score, score, total), style = MaterialTheme.typography.headlineSmall)
        Text(
            stringResource(if (score == total) R.string.mistakes_score_perfect else R.string.mistakes_score_body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        Button(onClick = onAgain, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(stringResource(R.string.mistakes_again)) }
        OutlinedButton(onClick = onDone, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(stringResource(R.string.action_done)) }
    }
}
