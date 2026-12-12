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

package app.ouilearn.ui.conjugation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.ouilearn.AppContainer
import app.ouilearn.R
import app.ouilearn.core.conjugation.ConjugationDrill
import app.ouilearn.core.conjugation.ConjugationMode
import app.ouilearn.core.conjugation.ConjugationQuestion
import app.ouilearn.core.conjugation.ConjugationResult
import app.ouilearn.core.conjugation.ConjugationSession
import app.ouilearn.core.conjugation.ConjugationVerb
import app.ouilearn.core.conjugation.SessionQuestion
import app.ouilearn.core.conjugation.TranslationDirection
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.text.VerbTense
import app.ouilearn.data.ConjugationChoices
import app.ouilearn.data.Settings
import app.ouilearn.sound.Sound
import app.ouilearn.ui.components.FeatureInfo
import app.ouilearn.ui.components.FrenchAccentBar
import app.ouilearn.ui.components.InfoButton
import app.ouilearn.ui.components.LocalRegion
import app.ouilearn.ui.components.RewardsButton
import app.ouilearn.ui.components.Tag
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.insertAccent
import app.ouilearn.ui.components.rememberHaptics
import app.ouilearn.ui.components.tenseLabel
import app.ouilearn.ui.mistakes.BackBar
import app.ouilearn.ui.theme.ExampleStyle
import app.ouilearn.ui.theme.LocalCardFont
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** The question on screen, numbered so each one gets fresh input state. */
data class AskedQuestion(val asked: SessionQuestion, val number: Int) {
    val question: ConjugationQuestion get() = asked.question
    /** False when it came back after a miss: it earns no point. */
    val firstTry: Boolean get() = asked.firstTry
}

/** How the learner answered: [right] after any override, and what they typed, if they typed. */
data class Answer(val result: ConjugationResult, val right: Boolean, val typed: String?)

class ConjugationViewModel(private val container: AppContainer) : ViewModel() {
    val choices: StateFlow<ConjugationChoices> = container.conjugationSetup.choices

    private val _verbs = MutableStateFlow<List<ConjugationVerb>?>(null)
    val verbs: StateFlow<List<ConjugationVerb>?> = _verbs.asStateFlow()
    private var verbsKey: String? = null

    private var session: ConjugationSession? = null
    private val _asked = MutableStateFlow<AskedQuestion?>(null)
    val asked: StateFlow<AskedQuestion?> = _asked.asStateFlow()
    private val _answer = MutableStateFlow<Answer?>(null)
    val answer: StateFlow<Answer?> = _answer.asStateFlow()
    private val _score = MutableStateFlow(0 to 0)
    val score: StateFlow<Pair<Int, Int>> = _score.asStateFlow()
    private val _started = MutableStateFlow(false)
    val started: StateFlow<Boolean> = _started.asStateFlow()
    private val _ranOut = MutableStateFlow(false)
    val ranOut: StateFlow<Boolean> = _ranOut.asStateFlow()

    /** Forms the learner made cards for in this session, by their French text. */
    private val _made = MutableStateFlow<Set<String>>(emptySet())
    val made: StateFlow<Set<String>> = _made.asStateFlow()
    private var askedCount = 0

    fun loadVerbs(settings: Settings) {
        val key = settings.levels.sorted().joinToString() + "/" + settings.region
        if (key == verbsKey) return
        verbsKey = key
        viewModelScope.launch {
            container.deckReady.first { it }
            _verbs.value = container.deck.conjugationVerbs(settings)
        }
    }

    fun update(change: (ConjugationChoices) -> ConjugationChoices) = container.conjugationSetup.update(change)

    fun start() {
        val verbs = _verbs.value.orEmpty()
        if (verbs.isEmpty()) return
        val c = choices.value
        session = ConjugationSession(ConjugationDrill(verbs, c.tenses, c.mode, c.direction))
        _score.value = 0 to 0
        _started.value = true
        askedCount = 0
        advance()
    }

    fun stop() {
        _started.value = false
        _asked.value = null
        _answer.value = null
        session = null
    }

    fun submit(typed: String, strictAccents: Boolean) {
        val current = _asked.value ?: return
        if (_answer.value != null) return
        val result = ConjugationDrill.check(current.question, typed, strictAccents)
        record(Answer(result, result != ConjugationResult.Wrong, typed))
    }

    /** Flip cards: the learner says whether they knew it. */
    fun selfGrade(knew: Boolean) {
        if (_answer.value != null) return
        record(Answer(if (knew) ConjugationResult.Correct else ConjugationResult.Wrong, knew, null))
    }

    /** A typed answer the check didn't accept that the learner says was right, such as another translation. */
    fun overrule() {
        val current = _asked.value ?: return
        val previous = _answer.value ?: return
        if (previous.right) return
        session?.overrule(current.asked)
        _answer.value = previous.copy(right = true)
        if (current.firstTry) container.activityProgress.recordConjugationRight()
        _score.value = (_score.value.first + if (current.firstTry) 1 else 0) to _score.value.second
    }

    private fun record(answer: Answer) {
        val current = _asked.value ?: return
        session?.record(current.asked, answer.right)
        _answer.value = answer
        if (answer.right && current.firstTry) container.activityProgress.recordConjugationRight()
        _score.value = (_score.value.first + if (answer.right && current.firstTry) 1 else 0) to (_score.value.second + 1)
    }

    fun next() {
        if (_answer.value == null) return
        advance()
    }

    private fun advance() {
        val s = session ?: return
        val question = s.next()
        _answer.value = null
        if (question == null) {
            _asked.value = null
            _ranOut.value = true
            return
        }
        _ranOut.value = false
        askedCount++
        _asked.value = AskedQuestion(question, askedCount)
    }

    fun studyVerb(id: String) {
        viewModelScope.launch { container.study.prioritise(id) }
    }

    fun makeCard(question: ConjugationQuestion, note: String) {
        if (question.french in _made.value) return
        _made.value = _made.value + question.french
        val level = _verbs.value?.firstOrNull { it.id == question.verbId }?.level ?: Level.A1
        viewModelScope.launch {
            val exists = container.deck.customEntries().any { it.term == question.french }
            if (exists) return@launch
            val id = container.deck.saveCustom(
                Entry(
                    id = "",
                    type = EntryType.Expression,
                    term = question.french,
                    en = listOf(question.english),
                    level = level,
                    pos = "verbe",
                    notes = note,
                ),
            )
            container.study.prioritise(id)
        }
    }
}

/** Endless conjugation practice: a setup screen, then one question after another until the learner stops. */
@Composable
fun ConjugationScreen(onBack: () -> Unit) {
    val container = appContainer()
    val vm = appViewModel { ConjugationViewModel(it) }
    val settings by container.settings.settings.collectAsStateWithLifecycle(null)
    val started by vm.started.collectAsStateWithLifecycle()
    LaunchedEffect(settings?.levels, settings?.region) { settings?.let { vm.loadVerbs(it) } }

    Scaffold(
        topBar = {
            BackBar(stringResource(R.string.conj_title), onBack = { if (started) vm.stop() else onBack() }) {
                RewardsButton()
                InfoButton(FeatureInfo.Conjugation)
            }
        },
    ) { padding ->
        val s = settings ?: return@Scaffold
        Column(Modifier.padding(padding).fillMaxSize().imePadding()) {
            if (started) Drill(vm, s) else Setup(vm, onStart = vm::start)
        }
    }
    androidx.activity.compose.BackHandler(enabled = started) { vm.stop() }
}

@Composable
private fun Setup(vm: ConjugationViewModel, onStart: () -> Unit) {
    val choices by vm.choices.collectAsStateWithLifecycle()
    val verbs by vm.verbs.collectAsStateWithLifecycle()
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        SectionTitle(stringResource(R.string.conj_mode_title))
        OptionRow(stringResource(R.string.conj_mode_conjugate), stringResource(R.string.conj_mode_conjugate_help), choices.mode == ConjugationMode.Conjugate) {
            vm.update { it.copy(mode = ConjugationMode.Conjugate) }
        }
        OptionRow(stringResource(R.string.conj_mode_translate), stringResource(R.string.conj_mode_translate_help), choices.mode == ConjugationMode.Translate) {
            vm.update { it.copy(mode = ConjugationMode.Translate) }
        }
        if (choices.mode == ConjugationMode.Translate) {
            SectionTitle(stringResource(R.string.conj_direction_title))
            listOf(
                TranslationDirection.ToEnglish to R.string.conj_direction_to_english,
                TranslationDirection.ToFrench to R.string.conj_direction_to_french,
                TranslationDirection.Both to R.string.conj_direction_both,
            ).forEach { (direction, label) ->
                OptionRow(stringResource(label), null, choices.direction == direction) { vm.update { it.copy(direction = direction) } }
            }
        }
        SectionTitle(stringResource(R.string.conj_answer_title))
        OptionRow(stringResource(R.string.conj_answer_typing), stringResource(R.string.conj_answer_typing_help), choices.typing) {
            vm.update { it.copy(typing = true) }
        }
        OptionRow(stringResource(R.string.conj_answer_card), stringResource(R.string.conj_answer_card_help), !choices.typing) {
            vm.update { it.copy(typing = false) }
        }
        SectionTitle(stringResource(R.string.conj_tenses_title))
        Text(stringResource(R.string.conj_tenses_help), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        VerbTense.entries.forEach { tense ->
            val checked = tense in choices.tenses
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    // The last tense can't be unticked: a drill needs one.
                    .toggleable(value = checked, enabled = !checked || choices.tenses.size > 1, role = Role.Checkbox) { on ->
                        vm.update { it.copy(tenses = if (on) it.tenses + tense else it.tenses - tense) }
                    }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(checked = checked, onCheckedChange = null, enabled = !checked || choices.tenses.size > 1)
                Column(Modifier.weight(1f).padding(start = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(tenseLabel(tense), style = MaterialTheme.typography.titleSmall)
                    Text(tenseHelp(tense), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        val count = verbs?.size
        if (count == 0) {
            Text(stringResource(R.string.conj_no_verbs), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
        }
        Button(
            onClick = onStart,
            enabled = count != null && count > 0,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        ) { Text(stringResource(R.string.conj_start)) }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 12.dp, bottom = 2.dp).semantics { heading() },
    )
}

@Composable
private fun OptionRow(title: String, summary: String?, selected: Boolean, onSelect: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Column(Modifier.weight(1f).padding(start = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            summary?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

@Composable
private fun tenseHelp(tense: VerbTense): String = stringResource(
    when (tense) {
        VerbTense.Present -> R.string.tense_present_help
        VerbTense.PasseCompose -> R.string.tense_passe_compose_help
        VerbTense.Imparfait -> R.string.tense_imparfait_help
        VerbTense.FuturProche -> R.string.tense_futur_proche_help
        VerbTense.FuturSimple -> R.string.tense_futur_simple_help
        VerbTense.PlusQueParfait -> R.string.tense_plus_que_parfait_help
        VerbTense.Conditionnel -> R.string.tense_conditionnel_help
        VerbTense.ConditionnelPasse -> R.string.tense_conditionnel_passe_help
        VerbTense.FuturAnterieur -> R.string.tense_futur_anterieur_help
        VerbTense.Subjonctif -> R.string.tense_subjonctif_help
        VerbTense.SubjonctifPasse -> R.string.tense_subjonctif_passe_help
        VerbTense.Imperatif -> R.string.tense_imperatif_help
        VerbTense.PasseRecent -> R.string.tense_passe_recent_help
        VerbTense.PasseSimple -> R.string.tense_passe_simple_help
    },
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Drill(vm: ConjugationViewModel, settings: Settings) {
    val container = appContainer()
    val choices by vm.choices.collectAsStateWithLifecycle()
    val asked by vm.asked.collectAsStateWithLifecycle()
    val answer by vm.answer.collectAsStateWithLifecycle()
    val score by vm.score.collectAsStateWithLifecycle()
    val ranOut by vm.ranOut.collectAsStateWithLifecycle()
    val made by vm.made.collectAsStateWithLifecycle()
    val inQueue by container.study.observeInQueue().collectAsStateWithLifecycle(emptySet())
    val feedback = rememberHaptics(settings.haptics)

    LaunchedEffect(answer) {
        val a = answer ?: return@LaunchedEffect
        feedback.answer(a.right)
        if (a.right) container.sounds.play(Sound.Correct, settings)
    }

    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.gender_infinite_status, score.first, score.second),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = vm::stop, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.conj_change_setup)) }
    }
    HorizontalDivider()

    if (ranOut) {
        Text(stringResource(R.string.conj_none_left), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(20.dp))
        return
    }
    val current = asked ?: return
    val q = current.question
    val key = current.number
    var field by rememberSaveable(key, stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue("")) }
    var revealed by rememberSaveable(key) { mutableStateOf(false) }
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val speak: (String) -> Unit = { container.speaker.speak(it, settings) }

    fun submit() {
        if (field.text.isBlank() || answer != null) return
        keyboard?.hide()
        vm.submit(field.text, settings.strictAccents)
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Prompt(current, choices.mode, onSpeak = speak)

        if (choices.typing) {
            OutlinedTextField(
                value = field,
                onValueChange = { if (answer == null) field = it },
                label = { Text(stringResource(if (q.answerInEnglish) R.string.conj_type_english else R.string.conj_type_french)) },
                singleLine = true,
                readOnly = answer != null,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.None,
                    autoCorrectEnabled = false,
                    imeAction = ImeAction.Done,
                    hintLocales = if (q.answerInEnglish) LocaleList("en") else LocaleList(if (LocalRegion.current == Region.Quebec) "fr-CA" else "fr-FR"),
                ),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                modifier = Modifier.fillMaxWidth(),
            )
            if (answer == null) {
                if (!q.answerInEnglish) FrenchAccentBar(onInsert = { field = insertAccent(field, it) })
                Button(onClick = { submit() }, enabled = field.text.isNotBlank(), modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                    Text(stringResource(R.string.study_check))
                }
                TextButton(onClick = { vm.selfGrade(knew = false) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.conj_show_answer))
                }
            }
        } else if (answer == null) {
            if (!revealed) {
                Button(onClick = { revealed = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                    Text(stringResource(R.string.conj_show_answer))
                }
            } else {
                ExpectedAnswer(q, onSpeak = speak)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = { vm.selfGrade(knew = false) }, modifier = Modifier.weight(1f).heightIn(min = 52.dp)) {
                        Text(stringResource(R.string.conj_not_yet))
                    }
                    Button(onClick = { vm.selfGrade(knew = true) }, modifier = Modifier.weight(1f).heightIn(min = 52.dp)) {
                        Text(stringResource(R.string.conj_knew_it))
                    }
                }
            }
        }

        answer?.let { a ->
            Feedback(q, a, typedMode = choices.typing, firstTry = current.firstTry, onSpeak = speak, onOverrule = vm::overrule)
            val note = "${q.infinitive} · ${tenseLabel(q.tense)}"
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val verbQueued = q.verbId in inQueue
                FilledTonalButton(onClick = { vm.studyVerb(q.verbId) }, enabled = !verbQueued, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(if (verbQueued) stringResource(R.string.gender_in_fsrs) else stringResource(R.string.conj_study_verb, q.infinitive))
                }
                val cardMade = q.french in made
                FilledTonalButton(onClick = { vm.makeCard(q, note) }, enabled = !cardMade, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(if (cardMade) stringResource(R.string.conj_form_added) else stringResource(R.string.conj_add_form, fr(q.french)))
                }
            }
            Button(onClick = vm::next, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                Text(stringResource(R.string.action_next))
            }
        }
    }
}

@Composable
private fun Prompt(asked: AskedQuestion, mode: ConjugationMode, onSpeak: (String) -> Unit) {
    val q = asked.question
    val cardStyle = MaterialTheme.typography.headlineSmall.copy(fontFamily = LocalCardFont.current)
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Tag(tenseLabel(q.tense), MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                if (!asked.firstTry) {
                    Tag(stringResource(R.string.conj_again_badge), MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
                }
            }
            when {
                q.answerInEnglish -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(fr(q.french), style = cardStyle, modifier = Modifier.weight(1f))
                    ListenButton { onSpeak(q.french) }
                }
                mode == ConjugationMode.Translate -> {
                    Text(q.english, style = cardStyle)
                    Text("${q.subject} …", style = ExampleStyle.copy(fontFamily = LocalCardFont.current), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                else -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(q.infinitive, style = cardStyle, modifier = Modifier.weight(1f))
                        ListenButton { onSpeak(q.infinitive) }
                    }
                    Text(q.gloss, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${q.subject} …", style = ExampleStyle.copy(fontFamily = LocalCardFont.current))
                }
            }
        }
    }
}

@Composable
private fun ListenButton(onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = stringResource(R.string.action_listen))
    }
}

@Composable
private fun ExpectedAnswer(q: ConjugationQuestion, onSpeak: (String) -> Unit) {
    val style = ExampleStyle.copy(fontFamily = LocalCardFont.current)
    if (q.answerInEnglish) {
        Text(q.english, style = style)
    } else {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(fr(q.french), style = style, modifier = Modifier.weight(1f))
            ListenButton { onSpeak(q.french) }
        }
    }
}

@Composable
private fun Feedback(
    q: ConjugationQuestion,
    answer: Answer,
    typedMode: Boolean,
    firstTry: Boolean,
    onSpeak: (String) -> Unit,
    onOverrule: () -> Unit,
) {
    val good = answer.right
    Surface(
        color = if (good) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer,
        contentColor = if (good) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onErrorContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                stringResource(
                    when {
                        answer.result == ConjugationResult.AccentSlip -> R.string.mistakes_accent
                        good -> R.string.mistakes_correct
                        else -> R.string.mistakes_incorrect
                    },
                ),
                style = MaterialTheme.typography.titleSmall,
            )
            val typed = answer.typed
            if (!good && !typed.isNullOrBlank()) {
                Text(stringResource(R.string.mistakes_you_answered, typed), style = MaterialTheme.typography.bodySmall)
            }
            if (typedMode || !good) ExpectedAnswer(q, onSpeak)
            if (!good && firstTry) {
                Text(stringResource(R.string.conj_comes_back), style = MaterialTheme.typography.bodySmall)
            }
            if (!good && !typed.isNullOrBlank()) {
                TextButton(onClick = onOverrule, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.conj_count_right))
                }
            }
        }
    }
}
