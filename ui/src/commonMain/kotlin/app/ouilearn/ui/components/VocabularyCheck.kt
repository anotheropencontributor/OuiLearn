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

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.ouilearn.core.deck.Level
import app.ouilearn.core.placement.VocabularyCheck
import app.ouilearn.core.placement.VocabularyCheckFile
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_back
import app.ouilearn.ui.res.selfcheck_hide
import app.ouilearn.ui.res.selfcheck_open
import app.ouilearn.ui.res.selfcheck_restart
import app.ouilearn.ui.res.selfcheck_result
import app.ouilearn.ui.res.selfcheck_result_hint
import app.ouilearn.ui.res.vocabcheck_intro
import app.ouilearn.ui.res.vocabcheck_no
import app.ouilearn.ui.res.vocabcheck_progress
import app.ouilearn.ui.res.vocabcheck_start
import app.ouilearn.ui.res.vocabcheck_title
import app.ouilearn.ui.res.vocabcheck_yes
import kotlin.random.Random
import org.jetbrains.compose.resources.stringResource

/**
 * Check your vocabulary, beside the self-check in setup: single French words one at a time, from
 * easy to hard, and the learner says which they know. The suggested level is applied through
 * [onSuggest], like the self-check's. See [VocabularyCheck] for how it is worked out.
 */
@Composable
fun VocabularyCheckCard(load: suspend () -> VocabularyCheckFile, onSuggest: (Level) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    Surface(
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier.padding(start = 14.dp, end = 14.dp, bottom = if (open) 12.dp else 0.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable(role = Role.Button) { open = !open }
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(Res.string.vocabcheck_title), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f).padding(end = 12.dp))
                Text(
                    stringResource(if (open) Res.string.selfcheck_hide else Res.string.selfcheck_open),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Unfold(open) { VocabularyCheckSteps(load, onSuggest) }
        }
    }
}

@Composable
private fun VocabularyCheckSteps(load: suspend () -> VocabularyCheckFile, onSuggest: (Level) -> Unit) {
    // The words come back the same after rotation from the seed; the answers are kept as "1" and "0".
    var seed by rememberSaveable { mutableIntStateOf(Random.nextInt()) }
    var started by rememberSaveable { mutableStateOf(false) }
    var answers by rememberSaveable { mutableStateOf("") }
    val file by produceState<VocabularyCheckFile?>(null) { value = runCatching { load() }.getOrNull() }
    val items = remember(file, seed) { file?.let { VocabularyCheck.pick(it, Random(seed)) }.orEmpty() }

    if (!started || items.isEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(Res.string.vocabcheck_intro), style = MaterialTheme.typography.bodyMedium)
            Button(onClick = { started = true }, shapes = pressShapes(), enabled = items.isNotEmpty(), modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(Res.string.vocabcheck_start))
            }
        }
        return
    }

    // The check ends as soon as the answers settle the level, so a beginner isn't asked 48 words.
    val settled = remember(answers, items) { VocabularyCheck.settled(items, answers.map { it == '1' }) }
    if (settled != null) {
        val level = settled
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                stringResource(Res.string.selfcheck_result, level.name),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                stringResource(Res.string.selfcheck_result_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        answers = ""
                        seed = Random.nextInt()
                    },
                    shapes = pressShapes(),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(stringResource(Res.string.selfcheck_restart))
                }
                // A slip on the last word can be taken back, since that word may have ended the check.
                TextButton(onClick = { answers = answers.dropLast(1) }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(Res.string.action_back))
                }
            }
        }
        return
    }

    val item = items[answers.length]
    fun answer(knows: Boolean) {
        answers += if (knows) "1" else "0"
        VocabularyCheck.settled(items, answers.map { it == '1' })?.let(onSuggest)
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            stringResource(Res.string.vocabcheck_progress, answers.length + 1, items.size),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LinearProgressIndicator(progress = springProgress(answers.length.toFloat() / items.size), modifier = Modifier.fillMaxWidth(), drawStopIndicator = {})
        Text(
            fr(item.term),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
            // TalkBack stays on the button just pressed, so it reads out the next word as it comes.
            modifier = Modifier.fillMaxWidth().entrance(rememberArrival(answers.length), rise = 12.dp).padding(vertical = 8.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
        )
        // 1 is No and 2 is Yes, in the order the buttons read.
        AnswerKeys(count = 2, choosing = true, onChoose = { answer(it == 1) }, onNext = null)
        SideBySideOrStacked(Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = { answer(false) }, shapes = pressShapes(), modifier = Modifier.heightIn(min = 48.dp)) {
                ChoiceKeyHint(0, Modifier.padding(end = 10.dp))
                Text(stringResource(Res.string.vocabcheck_no))
            }
            Button(onClick = { answer(true) }, shapes = pressShapes(), modifier = Modifier.heightIn(min = 48.dp)) {
                ChoiceKeyHint(1, Modifier.padding(end = 10.dp))
                Text(stringResource(Res.string.vocabcheck_yes))
            }
        }
        if (answers.isNotEmpty()) {
            TextButton(onClick = { answers = answers.dropLast(1) }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(Res.string.action_back))
            }
        }
    }
}
