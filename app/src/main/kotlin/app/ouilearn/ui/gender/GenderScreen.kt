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

package app.ouilearn.ui.gender

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.R
import app.ouilearn.core.gender.EndingRule
import app.ouilearn.core.gender.GenderFile
import app.ouilearn.core.gender.GenderQuestion
import app.ouilearn.core.gender.GenderTrainer
import app.ouilearn.core.gender.NounGender
import app.ouilearn.core.gender.Strength
import app.ouilearn.data.Autoplay
import app.ouilearn.data.Settings
import app.ouilearn.sound.Sound
import app.ouilearn.ui.components.FeatureInfo
import app.ouilearn.ui.components.InfoButton
import app.ouilearn.ui.components.Swipe
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.rememberHaptics
import app.ouilearn.ui.components.sideSwipe
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.mistakes.BackBar
import app.ouilearn.ui.theme.ExampleStyle
import app.ouilearn.ui.theme.LocalCardFont
import kotlin.random.Random
import kotlinx.coroutines.flow.first

private const val ROUND_SIZE = 20

/** A wrong answer comes back this many questions later, once. */
private const val COME_BACK_AFTER = 3

@Composable
private fun genderFile(): GenderFile? {
    val container = appContainer()
    val file by produceState<GenderFile?>(null) { value = container.deck.genderFile() }
    return file
}

/** The lesson: endings that give the gender away, their exceptions, and the words that change meaning. */
@Composable
fun GenderScreen(onBack: () -> Unit, onPractise: () -> Unit) {
    val file = genderFile()
    val french = frenchUi()
    Scaffold(topBar = { BackBar(stringResource(R.string.gender_title), onBack) { InfoButton(FeatureInfo.Gender) } }) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.gender_intro), style = MaterialTheme.typography.bodyLarge)
            Button(onClick = onPractise, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                Text(stringResource(R.string.gender_start))
            }
            if (file == null) return@Column
            Section(stringResource(R.string.gender_feminine_endings))
            file.endings.filter { it.gender == NounGender.Feminine }.forEach { RuleRow(it) }
            Section(stringResource(R.string.gender_masculine_endings))
            file.endings.filter { it.gender == NounGender.Masculine }.forEach { RuleRow(it) }

            Section(stringResource(R.string.gender_doubles))
            Text(stringResource(R.string.gender_doubles_body), style = MaterialTheme.typography.bodyMedium)
            file.doubles.forEach { d ->
                Column(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("le ${d.term} · ${if (french) d.masculine.fr else d.masculine.en}", style = MaterialTheme.typography.bodyLarge)
                    Text("la ${d.term} · ${if (french) d.feminine.fr else d.feminine.en}", style = MaterialTheme.typography.bodyLarge)
                }
                HorizontalDivider()
            }

            Section(stringResource(R.string.gender_elision))
            Text(stringResource(R.string.gender_elision_body), style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = onPractise, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                Text(stringResource(R.string.gender_start))
            }
        }
    }
}

@Composable
private fun Section(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 12.dp).semantics { heading() },
    )
}

@Composable
private fun RuleRow(rule: EndingRule) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("-${rule.ending}", style = MaterialTheme.typography.titleLarge.copy(fontFamily = LocalCardFont.current), fontWeight = FontWeight.Medium)
                Spacer(Modifier.width(12.dp))
                Text(
                    stringResource(if (rule.strength == Strength.Always) R.string.gender_always else R.string.gender_usually),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(rule.examples.joinToString(", ") { GenderTrainer.withArticle(it, rule.gender) }, style = MaterialTheme.typography.bodyLarge)
            if (rule.exceptions.isNotEmpty()) {
                Text(
                    stringResource(R.string.gender_exceptions, rule.exceptions.joinToString(", ") { GenderTrainer.withArticle(it.term, it.gender) }),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }
        }
    }
}

/** A round of le or la questions, with the reason after each answer. */
@Composable
fun GenderDrillScreen(onBack: () -> Unit) {
    val container = appContainer()
    val settings by container.settings.settings.collectAsStateWithLifecycle(null)
    val file = genderFile()
    val english = !frenchUi()
    val pool by produceState<List<GenderQuestion>?>(null, settings?.levels, settings?.region) {
        val current = settings ?: return@produceState
        container.deckReady.first { it }
        value = container.deck.genderWords(current)
    }
    DisposableEffect(Unit) {
        onDispose { container.speaker.stop() }
    }
    var round by rememberSaveable { mutableIntStateOf(0) }
    val seed by rememberSaveable(round) { mutableIntStateOf(Random.nextInt()) }
    // The missed words are read once per round and saved with it: answering changes them, so reading
    // them again after a rotation would build a different round under the saved order and index.
    val missedBefore by rememberSaveable(round) { mutableStateOf(container.genderHistory.missed().joinToString("\n")) }
    val first = remember(file, pool, seed, missedBefore, english) {
        if (file == null || pool == null) null
        else GenderTrainer.round(file, pool.orEmpty(), missedBefore.split("\n").filter { it.isNotEmpty() }.toSet(), ROUND_SIZE, Random(seed), english)
    }
    // The order can grow as missed words come back, so it's kept as ids that survive rotation.
    var order by rememberSaveable(round) { mutableStateOf("") }
    var index by rememberSaveable(round) { mutableIntStateOf(0) }
    var score by rememberSaveable(round) { mutableIntStateOf(0) }
    var missedIds by rememberSaveable(round) { mutableStateOf("") }

    Scaffold(topBar = { BackBar(stringResource(R.string.gender_title), onBack) }) { padding ->
        val s = settings ?: return@Scaffold
        val questions = first ?: return@Scaffold
        if (questions.isEmpty()) {
            Text(stringResource(R.string.gender_empty), Modifier.padding(padding).padding(20.dp), style = MaterialTheme.typography.bodyLarge)
            return@Scaffold
        }
        val byId = remember(questions) { questions.associateBy { it.id } }
        val ids = order.ifEmpty { questions.joinToString("\n") { it.id } }
            .split("\n")
            .filter { it in byId }
            .ifEmpty { questions.map { it.id } }
        val missed = missedIds.split("\n").filter { it in byId }
        Column(Modifier.padding(padding).fillMaxSize()) {
            LinearProgressIndicator(progress = { (index.toFloat() / ids.size.coerceAtLeast(1)).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
            if (index >= ids.size) {
                Finished(score, questions.size, missed.mapNotNull { byId[it] }, onAgain = { round++ }, onDone = onBack)
            } else {
                val currentIndex = index
                Question(
                    file = file ?: return@Column,
                    question = byId.getValue(ids[currentIndex]),
                    key = "$round-$currentIndex",
                    settings = s,
                    cameBack = ids.take(currentIndex).contains(ids[currentIndex]),
                    onAnswered = { correct ->
                        val q = ids[currentIndex]
                        val firstTry = !ids.take(currentIndex).contains(q)
                        if (firstTry) container.genderHistory.record(q, correct)
                        if (correct) {
                            if (firstTry) score++
                            container.sounds.play(Sound.Correct, s)
                        } else if (firstTry) {
                            missedIds = (missed + q).joinToString("\n")
                            val at = minOf(ids.size, currentIndex + 1 + COME_BACK_AFTER)
                            order = (ids.take(at) + q + ids.drop(at)).joinToString("\n")
                        }
                    },
                    onNext = {
                        if (index != currentIndex) return@Question
                        index++
                        if (index >= ids.size) container.sounds.play(Sound.Done, s)
                    },
                )
            }
        }
    }
}

@Composable
private fun Question(
    file: GenderFile,
    question: GenderQuestion,
    key: String,
    settings: Settings,
    cameBack: Boolean,
    onAnswered: (Boolean) -> Unit,
    onNext: () -> Unit,
) {
    val container = appContainer()
    var picked by rememberSaveable(key) { mutableStateOf<NounGender?>(null) }
    val haptics = rememberHaptics(settings.haptics)

    fun answer(gender: NounGender) {
        if (picked != null) return
        picked = gender
        val right = gender == question.gender
        onAnswered(right)
        haptics.answer(right)
        // Spoken only after answering, because the article gives the answer away.
        if (settings.autoplay != Autoplay.Never) container.speaker.speak(GenderTrainer.withArticle(question.term, question.gender), settings)
    }

    Column(
        Modifier
            .fillMaxSize()
            // Once answered, a swipe to the left is the same as Next.
            .sideSwipe(accepts = { it == Swipe.Next && picked != null }) { onNext() }
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Spacer(Modifier.height(12.dp))
        Text(
            fr(question.term),
            style = MaterialTheme.typography.displaySmall.copy(fontFamily = LocalCardFont.current),
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
        if (question.kind == GenderQuestion.Kind.Double) {
            Text(
                stringResource(R.string.gender_double_question),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        }
        if (question.meaning.isNotBlank()) {
            Text(
                question.meaning,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            for (gender in NounGender.entries) {
                val label = stringResource(if (gender == NounGender.Masculine) R.string.gender_pick_m else R.string.gender_pick_f)
                val name = stringResource(if (gender == NounGender.Masculine) R.string.gender_masculine else R.string.gender_feminine)
                val colors = when {
                    picked != null && gender == question.gender -> ButtonDefaults.outlinedButtonColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    picked == gender -> ButtonDefaults.outlinedButtonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    )
                    else -> ButtonDefaults.outlinedButtonColors()
                }
                OutlinedButton(
                    onClick = { answer(gender) },
                    colors = colors,
                    modifier = Modifier.weight(1f).heightIn(min = 72.dp).semantics { contentDescription = "$name, $label" },
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(label, style = MaterialTheme.typography.titleLarge)
                        Text(name, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
        picked?.let { p ->
            Feedback(file, question, right = p == question.gender, cameBack = cameBack)
            Button(onClick = onNext, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                Text(stringResource(R.string.action_next))
            }
        }
    }
}

@Composable
private fun Feedback(file: GenderFile, question: GenderQuestion, right: Boolean, cameBack: Boolean) {
    val french = frenchUi()
    Surface(
        color = if (right) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer,
        contentColor = if (right) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onErrorContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(if (right) R.string.mistakes_correct else R.string.mistakes_incorrect), style = MaterialTheme.typography.titleSmall)
            Text(GenderTrainer.withArticle(question.term, question.gender), style = ExampleStyle.copy(fontFamily = LocalCardFont.current))
            Text(reason(file, question, french), style = MaterialTheme.typography.bodyMedium)
            // h is left out: before an aspirated h (le héros) the article stays whole.
            if (GenderTrainer.elides(question.term) && !question.term.trim().startsWith('h', ignoreCase = true)) {
                Text(stringResource(R.string.gender_elision_hint, GenderTrainer.withArticle(question.term, question.gender)), style = MaterialTheme.typography.bodyMedium)
            }
            if (!right && !cameBack) Text(stringResource(R.string.gender_comes_back), style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** Why the word has its gender: the ending rule, the exception to it, or the meaning for a double. */
@Composable
private fun reason(file: GenderFile, question: GenderQuestion, french: Boolean): String {
    if (question.kind == GenderQuestion.Kind.Double) {
        val d = file.doubles.firstOrNull { it.term == question.term } ?: return stringResource(R.string.gender_no_rule)
        return stringResource(
            R.string.gender_double_hint,
            d.term,
            if (french) d.masculine.fr else d.masculine.en,
            if (french) d.feminine.fr else d.feminine.en,
        )
    }
    val hint = GenderTrainer.hint(file, question.term, question.gender) ?: return stringResource(R.string.gender_no_rule)
    val rule = hint.rule
    return when {
        !hint.follows && question.gender == NounGender.Masculine -> stringResource(R.string.gender_exception_m, rule.ending)
        !hint.follows -> stringResource(R.string.gender_exception_f, rule.ending)
        rule.gender == NounGender.Masculine && rule.strength == Strength.Always -> stringResource(R.string.gender_rule_always_m, rule.ending)
        rule.gender == NounGender.Masculine -> stringResource(R.string.gender_rule_usually_m, rule.ending)
        rule.strength == Strength.Always -> stringResource(R.string.gender_rule_always_f, rule.ending)
        else -> stringResource(R.string.gender_rule_usually_f, rule.ending)
    }
}

@Composable
private fun Finished(score: Int, total: Int, missed: List<GenderQuestion>, onAgain: () -> Unit, onDone: () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.mistakes_score, score, total), style = MaterialTheme.typography.headlineSmall)
        if (missed.isEmpty()) {
            Text(stringResource(R.string.mistakes_score_perfect), style = MaterialTheme.typography.bodyLarge)
        } else {
            Text(stringResource(R.string.gender_to_review), style = MaterialTheme.typography.titleMedium)
            missed.forEach { q ->
                Text(
                    GenderTrainer.withArticle(q.term, q.gender) + if (q.meaning.isNotBlank()) " · ${q.meaning}" else "",
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Button(onClick = onAgain, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(stringResource(R.string.mistakes_again)) }
        OutlinedButton(onClick = onDone, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(stringResource(R.string.action_done)) }
    }
}
