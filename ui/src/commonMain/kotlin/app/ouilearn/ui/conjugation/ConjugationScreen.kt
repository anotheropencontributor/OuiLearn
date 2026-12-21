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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import app.ouilearn.core.conjugation.ConjugationDrill
import app.ouilearn.core.conjugation.ConjugationMode
import app.ouilearn.core.conjugation.ConjugationQuestion
import app.ouilearn.core.conjugation.ConjugationResult
import app.ouilearn.core.conjugation.ConjugationSession
import app.ouilearn.core.conjugation.ConjugationSlip
import app.ouilearn.core.conjugation.ConjugationVerb
import app.ouilearn.core.conjugation.SessionQuestion
import app.ouilearn.core.conjugation.TranslationDirection
import app.ouilearn.core.conjugation.VerbMeanings
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.text.VerbAuxiliary
import app.ouilearn.core.text.VerbTense
import app.ouilearn.data.ActivityProgress
import app.ouilearn.data.ConjugationChoices
import app.ouilearn.data.ConjugationSetup
import app.ouilearn.data.DeckRepository
import app.ouilearn.data.Settings
import app.ouilearn.data.StudyRepository
import app.ouilearn.ui.EnglishChoice
import app.ouilearn.ui.components.CentredColumn
import app.ouilearn.ui.components.FeatureInfo
import app.ouilearn.ui.components.FrenchAccentBar
import app.ouilearn.ui.components.InfoButton
import app.ouilearn.ui.components.LocalRegion
import app.ouilearn.ui.components.Panel
import app.ouilearn.ui.components.RewardsButton
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.Swipe
import app.ouilearn.ui.components.Tag
import app.ouilearn.ui.components.answerField
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.entrance
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.insertAccent
import app.ouilearn.ui.components.keepsScrollArrowOff
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.ChoiceKeyHint
import app.ouilearn.ui.components.KeyHandler
import app.ouilearn.ui.components.KeyHint
import app.ouilearn.ui.components.NextKeyHint
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.RoundOverview
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.components.choiceNumber
import app.ouilearn.ui.components.cornerOverview
import app.ouilearn.ui.components.isNextKey
import app.ouilearn.ui.components.sideSwipe
import app.ouilearn.ui.res.key_space
import app.ouilearn.ui.components.rememberArrival
import app.ouilearn.ui.components.rememberHaptics
import app.ouilearn.ui.components.roundScore
import app.ouilearn.ui.components.tenseLabel
import app.ouilearn.ui.components.tenseLabelWithHint
import app.ouilearn.ui.entry.ReportButton
import app.ouilearn.ui.feedback.CardProblem
import app.ouilearn.ui.mistakes.BackBar
import app.ouilearn.ui.platform.Sound
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_listen
import app.ouilearn.ui.res.action_next
import app.ouilearn.ui.res.action_open_entry
import app.ouilearn.ui.res.conj_add_form
import app.ouilearn.ui.res.conj_again_badge
import app.ouilearn.ui.res.conj_also_right
import app.ouilearn.ui.res.conj_answer_card
import app.ouilearn.ui.res.conj_answer_card_help
import app.ouilearn.ui.res.conj_answer_title
import app.ouilearn.ui.res.conj_answer_typing
import app.ouilearn.ui.res.conj_answer_typing_help
import app.ouilearn.ui.res.conj_change_setup
import app.ouilearn.ui.res.conj_comes_back
import app.ouilearn.ui.res.conj_common_verbs
import app.ouilearn.ui.res.conj_common_verbs_help
import app.ouilearn.ui.res.conj_count_right
import app.ouilearn.ui.res.conj_direction_both
import app.ouilearn.ui.res.conj_direction_title
import app.ouilearn.ui.res.conj_direction_to_english
import app.ouilearn.ui.res.conj_direction_to_french
import app.ouilearn.ui.res.conj_form_added
import app.ouilearn.ui.res.conj_knew_it
import app.ouilearn.ui.res.conj_mode_conjugate
import app.ouilearn.ui.res.conj_mode_conjugate_help
import app.ouilearn.ui.res.conj_mode_title
import app.ouilearn.ui.res.conj_mode_translate
import app.ouilearn.ui.res.conj_mode_translate_help
import app.ouilearn.ui.res.conj_no_verbs
import app.ouilearn.ui.res.conj_none_left
import app.ouilearn.ui.res.conj_not_yet
import app.ouilearn.ui.res.conj_show_answer
import app.ouilearn.ui.res.conj_slip_avoir
import app.ouilearn.ui.res.conj_slip_etre
import app.ouilearn.ui.res.conj_slip_etre_object
import app.ouilearn.ui.res.conj_slip_subject
import app.ouilearn.ui.res.conj_slip_tense
import app.ouilearn.ui.res.conj_start
import app.ouilearn.ui.res.conj_study_verb
import app.ouilearn.ui.res.conj_tenses_for_level
import app.ouilearn.ui.res.conj_tenses_help
import app.ouilearn.ui.res.conj_tenses_title
import app.ouilearn.ui.res.conj_title
import app.ouilearn.ui.res.conj_type_english
import app.ouilearn.ui.res.conj_type_french
import app.ouilearn.ui.res.conj_verbs_title
import app.ouilearn.ui.res.gender_in_fsrs
import app.ouilearn.ui.res.gender_infinite_status
import app.ouilearn.ui.res.mistakes_accent
import app.ouilearn.ui.res.mistakes_correct
import app.ouilearn.ui.res.mistakes_incorrect
import app.ouilearn.ui.res.mistakes_you_answered
import app.ouilearn.ui.res.phrase_loading
import app.ouilearn.ui.res.report_title_question
import app.ouilearn.ui.res.study_check
import app.ouilearn.ui.res.tense_conditionnel_help
import app.ouilearn.ui.res.tense_conditionnel_passe_help
import app.ouilearn.ui.res.tense_futur_anterieur_help
import app.ouilearn.ui.res.tense_futur_proche_help
import app.ouilearn.ui.res.tense_futur_simple_help
import app.ouilearn.ui.res.tense_imparfait_help
import app.ouilearn.ui.res.tense_imperatif_help
import app.ouilearn.ui.res.tense_passe_anterieur_help
import app.ouilearn.ui.res.tense_passe_compose_help
import app.ouilearn.ui.res.tense_passe_recent_help
import app.ouilearn.ui.res.tense_passe_simple_help
import app.ouilearn.ui.res.tense_plus_que_parfait_help
import app.ouilearn.ui.res.tense_present_help
import app.ouilearn.ui.res.tense_subjonctif_help
import app.ouilearn.ui.res.tense_subjonctif_imparfait_help
import app.ouilearn.ui.res.tense_subjonctif_passe_help
import app.ouilearn.ui.res.tense_subjonctif_plus_que_parfait_help
import app.ouilearn.ui.theme.ExampleStyle
import app.ouilearn.ui.theme.LocalCardFont
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** The question on screen, numbered so each one gets fresh input state. */
data class AskedQuestion(val asked: SessionQuestion, val number: Int) {
    val question: ConjugationQuestion get() = asked.question
    /** False when it came back after a miss: it earns no point. */
    val firstTry: Boolean get() = asked.firstTry
}

/** How the learner answered: [right] after any override, and what they typed, if they typed. */
data class Answer(val result: ConjugationResult, val right: Boolean, val typed: String?)

class ConjugationViewModel(
    private val activityProgress: ActivityProgress,
    private val conjugationSetup: ConjugationSetup,
    private val deck: DeckRepository,
    private val deckReady: StateFlow<Boolean>,
    private val appScope: CoroutineScope,
    private val study: StudyRepository,
) : ViewModel() {
    val choices: StateFlow<ConjugationChoices> = conjugationSetup.choices

    private val _verbs = MutableStateFlow<List<ConjugationVerb>?>(null)
    val verbs: StateFlow<List<ConjugationVerb>?> = _verbs.asStateFlow()
    private var verbsKey: String? = null
    private var allVerbs: List<ConjugationVerb>? = null
    private var meanings = VerbMeanings.NONE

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

    private val _level = MutableStateFlow(Level.A1)
    /** The learner's level, which sets the tenses ticked until they pick their own. */
    val level: StateFlow<Level> = _level.asStateFlow()

    fun loadVerbs(settings: Settings) {
        _level.value = settings.startLevel
        val key = settings.levels.sorted().joinToString() + "/" + settings.region
        if (key == verbsKey) return
        verbsKey = key
        viewModelScope.launch {
            deckReady.first { it }
            allVerbs = deck.conjugationVerbs(settings, allLevels = true)
            meanings = deck.verbMeanings(settings)
            _verbs.value = deck.conjugationVerbs(settings)
        }
    }

    fun update(change: (ConjugationChoices) -> ConjugationChoices) = conjugationSetup.update(change)

    /**
     * Starts asking. [tenses], from a lesson's or a mistake's "Practise it" link, stand in for the
     * learner's ticked tenses until they stop; their own choice is left as it was.
     */
    fun start(tenses: Set<VerbTense>? = null) {
        val c = choices.value
        val common = c.commonVerbsFirst(_level.value)
        val verbs = (if (common) allVerbs else null) ?: _verbs.value.orEmpty()
        if (verbs.isEmpty()) return
        session = ConjugationSession(ConjugationDrill(verbs, tenses ?: c.tensesFor(_level.value), c.mode, c.direction, common, EnglishChoice.variant, meanings))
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
        if (current.firstTry) activityProgress.recordConjugationRight()
        _score.value = (_score.value.first + if (current.firstTry) 1 else 0) to _score.value.second
    }

    private fun record(answer: Answer) {
        val current = _asked.value ?: return
        session?.record(current.asked, answer.right)
        _answer.value = answer
        if (answer.right && current.firstTry) activityProgress.recordConjugationRight()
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
        appScope.launch { study.prioritise(id) }
    }

    fun makeCard(question: ConjugationQuestion, note: String) {
        if (question.french in _made.value) return
        _made.value = _made.value + question.french
        // Common verbs first also asks about verbs outside the learner's levels.
        val level = (allVerbs ?: _verbs.value)?.firstOrNull { it.id == question.verbId }?.level ?: Level.A1
        // In the app's scope, so stopping or leaving straight away still saves the card.
        appScope.launch {
            val exists = deck.customEntries().any { it.term == question.french }
            if (exists) return@launch
            val id = deck.saveCustom(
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
            study.prioritise(id)
        }
    }
}

/** Endless conjugation practice: a setup screen, then one question after another until the learner stops. */
@Composable
fun ConjugationScreen(onBack: () -> Unit, onOpenEntry: (String) -> Unit = {}, preset: Set<VerbTense> = emptySet()) {
    val container = appContainer()
    val vm = appViewModel { ConjugationViewModel(it.activityProgress, it.conjugationSetup, it.deck, it.deckReady, it.scope, it.study) }
    val settings by container.settings.settings.collectAsStateWithLifecycle(null)
    val started by vm.started.collectAsStateWithLifecycle()
    val asked by vm.asked.collectAsStateWithLifecycle()
    LaunchedEffect(settings?.levels, settings?.region) { settings?.let { vm.loadVerbs(it) } }
    // Opened from a "Practise it" link: start at once with its tenses, the first time only.
    val verbs by vm.verbs.collectAsStateWithLifecycle()
    var presetUsed by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(verbs, preset) {
        if (!presetUsed && preset.isNotEmpty() && !verbs.isNullOrEmpty()) {
            presetUsed = true
            vm.start(preset)
        }
    }

    PageScaffold(
        topBar = {
            BackBar(stringResource(Res.string.conj_title), onBack = { if (started) vm.stop() else onBack() }) {
                asked?.question?.takeIf { started }?.let { q ->
                    ReportButton(
                        "Conjugation",
                        "${q.infinitive}, ${q.tense.name}, ${q.subject} → ${q.french} (${q.english})",
                        q.key,
                        Res.string.report_title_question,
                        CardProblem.forQuestions,
                    )
                }
                RewardsButton()
                InfoButton(FeatureInfo.Conjugation)
            }
        },
    ) { padding ->
        val s = settings ?: return@PageScaffold
        CentredColumn(padding, Modifier.imePadding(), overview = if (started) { { DrillStatus(vm) } } else null) {
            if (started) Drill(vm, s, onOpenEntry) else Setup(vm, onStart = { vm.start() })
        }
    }
    app.ouilearn.ui.platform.BackHandler(enabled = started) { vm.stop() }
}

@Composable
private fun Setup(vm: ConjugationViewModel, onStart: () -> Unit) {
    val choices by vm.choices.collectAsStateWithLifecycle()
    val level by vm.level.collectAsStateWithLifecycle()
    val tenses = choices.tensesFor(level)
    val verbs by vm.verbs.collectAsStateWithLifecycle()
    val count = verbs?.size
    // The same button at the top and the bottom: someone happy with last time's choices starts at
    // once, and someone who changed them doesn't have to scroll back up.
    val startButton: @Composable () -> Unit = {
        Button(
            onClick = onStart,
            shapes = pressShapes(),
            enabled = count != null && count > 0,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).keepsScrollArrowOff(),
        ) {
            // The verbs take a moment to load the first time; the button says why it can't be pressed yet.
            Text(stringResource(if (count == null) Res.string.phrase_loading else Res.string.conj_start))
        }
    }
    val scroll = rememberScrollState()
    ScrollCueBox(state = scroll, fadeColor = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(scroll).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            startButton()
            Spacer(Modifier.height(8.dp))
            SectionTitle(stringResource(Res.string.conj_mode_title))
            OptionRow(stringResource(Res.string.conj_mode_conjugate), stringResource(Res.string.conj_mode_conjugate_help), choices.mode == ConjugationMode.Conjugate) {
                vm.update { it.copy(mode = ConjugationMode.Conjugate) }
            }
            OptionRow(stringResource(Res.string.conj_mode_translate), stringResource(Res.string.conj_mode_translate_help), choices.mode == ConjugationMode.Translate) {
                vm.update { it.copy(mode = ConjugationMode.Translate) }
            }
            if (choices.mode == ConjugationMode.Translate) {
                SectionTitle(stringResource(Res.string.conj_direction_title))
                listOf(
                    TranslationDirection.ToEnglish to Res.string.conj_direction_to_english,
                    TranslationDirection.ToFrench to Res.string.conj_direction_to_french,
                    TranslationDirection.Both to Res.string.conj_direction_both,
                ).forEach { (direction, label) ->
                    OptionRow(stringResource(label), null, choices.direction == direction) { vm.update { it.copy(direction = direction) } }
                }
            }
            SectionTitle(stringResource(Res.string.conj_answer_title))
            OptionRow(stringResource(Res.string.conj_answer_typing), stringResource(Res.string.conj_answer_typing_help), choices.typing) {
                vm.update { it.copy(typing = true) }
            }
            OptionRow(stringResource(Res.string.conj_answer_card), stringResource(Res.string.conj_answer_card_help), !choices.typing) {
                vm.update { it.copy(typing = false) }
            }
            SectionTitle(stringResource(Res.string.conj_verbs_title))
            SwitchOption(
                title = stringResource(Res.string.conj_common_verbs),
                summary = stringResource(Res.string.conj_common_verbs_help),
                checked = choices.commonVerbsFirst(level),
                onChange = { on -> vm.update { it.copy(commonVerbs = on) } },
            )
            SectionTitle(stringResource(Res.string.conj_tenses_title))
            Text(stringResource(Res.string.conj_tenses_help), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            VerbTense.entries.forEach { tense ->
                val checked = tense in tenses
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        // The last tense can't be unticked: a drill needs one.
                        .toggleable(value = checked, enabled = !checked || tenses.size > 1, role = Role.Checkbox) { on ->
                            vm.update { it.copy(tenses = if (on) tenses + tense else tenses - tense, tensesPicked = true) }
                        }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = checked, onCheckedChange = null, enabled = !checked || tenses.size > 1)
                    Column(Modifier.weight(1f).padding(start = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(tenseLabel(tense), style = MaterialTheme.typography.titleSmall)
                        Text(tenseHelp(tense), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (choices.tensesPicked && tenses != ConjugationDrill.defaultTenses(level)) {
                TextButton(
                    onClick = { vm.update { it.copy(tensesPicked = false) } },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(stringResource(Res.string.conj_tenses_for_level, level.name)) }
            }
            Spacer(Modifier.height(12.dp))
            if (count == 0) {
                Text(stringResource(Res.string.conj_no_verbs), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            }
            startButton()
            // Room for the scroll cue, so it never covers the button at the end.
            Spacer(Modifier.height(56.dp))
        }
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

/** A switch among these options, in their type, starting at the page's edge like the headings. */
@Composable
private fun SwitchOption(title: String, summary: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun tenseHelp(tense: VerbTense): String = stringResource(
    when (tense) {
        VerbTense.Present -> Res.string.tense_present_help
        VerbTense.PasseCompose -> Res.string.tense_passe_compose_help
        VerbTense.Imparfait -> Res.string.tense_imparfait_help
        VerbTense.FuturProche -> Res.string.tense_futur_proche_help
        VerbTense.FuturSimple -> Res.string.tense_futur_simple_help
        VerbTense.PlusQueParfait -> Res.string.tense_plus_que_parfait_help
        VerbTense.Conditionnel -> Res.string.tense_conditionnel_help
        VerbTense.ConditionnelPasse -> Res.string.tense_conditionnel_passe_help
        VerbTense.FuturAnterieur -> Res.string.tense_futur_anterieur_help
        VerbTense.Subjonctif -> Res.string.tense_subjonctif_help
        VerbTense.SubjonctifPasse -> Res.string.tense_subjonctif_passe_help
        VerbTense.Imperatif -> Res.string.tense_imperatif_help
        VerbTense.PasseRecent -> Res.string.tense_passe_recent_help
        VerbTense.PasseSimple -> Res.string.tense_passe_simple_help
        VerbTense.PasseAnterieur -> Res.string.tense_passe_anterieur_help
        VerbTense.SubjonctifImparfait -> Res.string.tense_subjonctif_imparfait_help
        VerbTense.SubjonctifPlusQueParfait -> Res.string.tense_subjonctif_plus_que_parfait_help
    },
)

/** The score in the corner panel of a wide page, with the way back to the setup. */
@Composable
private fun DrillStatus(vm: ConjugationViewModel) {
    val score by vm.score.collectAsStateWithLifecycle()
    RoundOverview(roundScore(score.first, score.second)) {
        OutlinedButton(onClick = vm::stop, shapes = pressShapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(stringResource(Res.string.conj_change_setup))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Drill(vm: ConjugationViewModel, settings: Settings, onOpenEntry: (String) -> Unit) {
    val container = appContainer()
    val choices by vm.choices.collectAsStateWithLifecycle()
    val asked by vm.asked.collectAsStateWithLifecycle()
    val answer by vm.answer.collectAsStateWithLifecycle()
    val score by vm.score.collectAsStateWithLifecycle()
    val ranOut by vm.ranOut.collectAsStateWithLifecycle()
    val made by vm.made.collectAsStateWithLifecycle()
    val inQueue by container.study.observeInQueue().collectAsStateWithLifecycle(emptySet())
    val feedback = rememberHaptics(settings.haptics)

    // Once per answer, and again only when "Count it as right" changes it: not each time the
    // question comes back on screen, after the verb's page or a rotation.
    var cued by rememberSaveable(asked?.number) { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(answer) {
        val a = answer ?: return@LaunchedEffect
        if (cued == a.right) return@LaunchedEffect
        cued = a.right
        feedback.answer(a.right)
        if (a.right) container.sounds.play(Sound.Correct, settings)
    }

    // On a wide page the corner panel has the score and the way back to the setup.
    if (!cornerOverview()) {
        // The button goes under the score when the two don't fit side by side, so the score stays on one line.
        FlowRow(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(Res.string.gender_infinite_status, score.first, score.second),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 12.dp),
            )
            TextButton(onClick = vm::stop, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(Res.string.conj_change_setup)) }
        }
        HorizontalDivider()
    }

    if (ranOut) {
        Text(stringResource(Res.string.conj_none_left), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(20.dp))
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

    // With a keyboard, as on a study card: Space or Enter shows the answer, 1 is Not yet and 2 is I
    // knew it, then Space or Enter goes on. A typed answer lets go of its field once checked.
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    LaunchedEffect(answer != null) { if (answer != null && choices.typing) focus.clearFocus() }
    KeyHandler { event ->
        when {
            answer != null -> event.isNextKey().also { if (it) vm.next() }
            choices.typing -> false
            !revealed -> event.isNextKey().also { if (it) revealed = true }
            else -> when (event.choiceNumber(2)) {
                0 -> { vm.selfGrade(knew = false); true }
                1 -> { vm.selfGrade(knew = true); true }
                else -> false
            }
        }
    }

    val cueScroll = rememberScrollState()
    ScrollCueBox(
        state = cueScroll,
        fadeColor = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxSize()
            // Once answered, a swipe to the left is the same as Next.
            .sideSwipe(accepts = { it == Swipe.Next && answer != null }) { vm.next() },
    ) {
        Column(
            Modifier.fillMaxSize().entrance(rememberArrival(key), rise = 16.dp).verticalScroll(cueScroll).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Prompt(current, choices.mode, onSpeak = speak)

            if (choices.typing) {
                OutlinedTextField(
                    value = field,
                    onValueChange = { if (answer == null) field = it },
                    label = { Text(stringResource(if (q.answerInEnglish) Res.string.conj_type_english else Res.string.conj_type_french)) },
                    singleLine = true,
                    readOnly = answer != null,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.None,
                        autoCorrectEnabled = false,
                        imeAction = ImeAction.Done,
                        hintLocales = if (q.answerInEnglish) LocaleList("en") else LocaleList(if (LocalRegion.current == Region.Quebec) "fr-CA" else "fr-FR"),
                    ),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    modifier = Modifier.fillMaxWidth().answerField(key, open = answer == null),
                )
                if (answer == null) {
                    if (!q.answerInEnglish) FrenchAccentBar(onInsert = { field = insertAccent(field, it) })
                    Button(onClick = { submit() }, shapes = pressShapes(), enabled = field.text.isNotBlank(), modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                        Text(stringResource(Res.string.study_check))
                    }
                    TextButton(onClick = { vm.selfGrade(knew = false) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text(stringResource(Res.string.conj_show_answer))
                    }
                }
            } else if (answer == null) {
                if (!revealed) {
                    Button(onClick = { revealed = true }, shapes = pressShapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                        Text(stringResource(Res.string.conj_show_answer))
                        KeyHint(stringResource(Res.string.key_space), Modifier.padding(start = 10.dp))
                    }
                } else {
                    ExpectedAnswer(q, onSpeak = speak)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton(onClick = { vm.selfGrade(knew = false) }, shapes = pressShapes(), modifier = Modifier.weight(1f).heightIn(min = 52.dp)) {
                            ChoiceKeyHint(0, Modifier.padding(end = 10.dp))
                            Text(stringResource(Res.string.conj_not_yet))
                        }
                        Button(onClick = { vm.selfGrade(knew = true) }, shapes = pressShapes(), modifier = Modifier.weight(1f).heightIn(min = 52.dp)) {
                            ChoiceKeyHint(1, Modifier.padding(end = 10.dp))
                            Text(stringResource(Res.string.conj_knew_it))
                        }
                    }
                }
            }

            answer?.let { a ->
                Feedback(q, a, typedMode = choices.typing, firstTry = current.firstTry, onSpeak = speak, onOverrule = vm::overrule)
                val note = "${q.infinitive} · ${tenseLabel(q.tense)}"
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val verbQueued = q.verbId in inQueue
                    FilledTonalButton(onClick = { vm.studyVerb(q.verbId) }, shapes = pressShapes(), enabled = !verbQueued, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(if (verbQueued) stringResource(Res.string.gender_in_fsrs) else stringResource(Res.string.conj_study_verb, fr(q.infinitive)))
                    }
                    val cardMade = q.french in made
                    FilledTonalButton(onClick = { vm.makeCard(q, note) }, shapes = pressShapes(), enabled = !cardMade, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(if (cardMade) stringResource(Res.string.conj_form_added) else stringResource(Res.string.conj_add_form, fr(q.french)))
                    }
                    // The verb's own page; the drill keeps its place.
                    OutlinedButton(onClick = { onOpenEntry(q.verbId) }, shapes = pressShapes(), modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(stringResource(Res.string.action_open_entry))
                    }
                }
                Button(onClick = vm::next, shapes = pressShapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                    Text(stringResource(Res.string.action_next))
                    NextKeyHint(Modifier.padding(start = 10.dp))
                }
            }
        }
    }
}

@Composable
private fun Prompt(asked: AskedQuestion, mode: ConjugationMode, onSpeak: (String) -> Unit) {
    val q = asked.question
    val cardStyle = MaterialTheme.typography.headlineSmall.copy(fontFamily = LocalCardFont.current)
    Panel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Tag(tenseLabelWithHint(q.tense), MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                if (!asked.firstTry) {
                    Tag(stringResource(Res.string.conj_again_badge), MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
                }
            }
            when {
                q.answerInEnglish -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(fr(q.french), style = cardStyle, modifier = Modifier.weight(1f))
                    ListenButton { onSpeak(q.french) }
                }
                mode == ConjugationMode.Translate -> {
                    Text(en(q.english), style = cardStyle)
                    Text("${q.subject} …", style = ExampleStyle.copy(fontFamily = LocalCardFont.current), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                else -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(fr(q.infinitive), style = cardStyle, modifier = Modifier.weight(1f))
                        ListenButton { onSpeak(q.infinitive) }
                    }
                    Text(en(q.gloss), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${q.subject} …", style = ExampleStyle.copy(fontFamily = LocalCardFont.current))
                }
            }
        }
    }
}

@Composable
private fun ListenButton(onClick: () -> Unit) {
    Tip(stringResource(Res.string.action_listen)) {
        IconButton(onClick = onClick) {
            Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = stringResource(Res.string.action_listen))
        }
    }
}

@Composable
private fun ExpectedAnswer(q: ConjugationQuestion, onSpeak: (String) -> Unit) {
    val style = ExampleStyle.copy(fontFamily = LocalCardFont.current)
    if (q.answerInEnglish) {
        Text(en(q.english), style = style)
    } else {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(fr(q.french), style = style, modifier = Modifier.weight(1f))
            ListenButton { onSpeak(q.french) }
        }
    }
}

/** What a wrong answer got wrong, in a sentence, or null when the drill couldn't tell. */
@Composable
private fun slipText(slip: ConjugationSlip?): String? = when (slip) {
    null -> null
    is ConjugationSlip.Auxiliary -> stringResource(
        when {
            slip.needed == VerbAuxiliary.Avoir -> Res.string.conj_slip_avoir
            slip.withObject -> Res.string.conj_slip_etre_object
            else -> Res.string.conj_slip_etre
        },
    )
    is ConjugationSlip.OtherSubject -> stringResource(Res.string.conj_slip_subject, slip.subjects.joinToString(", "))
    is ConjugationSlip.OtherTense -> stringResource(Res.string.conj_slip_tense, tenseLabelWithHint(slip.tense))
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
        modifier = Modifier.fillMaxWidth().entrance(rememberArrival(), rise = 12.dp).semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                stringResource(
                    when {
                        answer.result == ConjugationResult.AccentSlip -> Res.string.mistakes_accent
                        good -> Res.string.mistakes_correct
                        else -> Res.string.mistakes_incorrect
                    },
                ),
                style = MaterialTheme.typography.titleSmall,
            )
            val typed = answer.typed
            // Both conjugate the verb many times, so they run once per answer, not on every recomposition.
            val slip = remember(q, typed, good) { if (!good && !typed.isNullOrBlank()) ConjugationDrill.diagnose(q, typed) else null }
            val otherForm = remember(q, typed, answer.result) {
                answer.result != ConjugationResult.Wrong && !typed.isNullOrBlank() && ConjugationDrill.isOtherForm(q, typed)
            }
            if (!good && !typed.isNullOrBlank()) {
                Text(stringResource(Res.string.mistakes_you_answered, typed), style = MaterialTheme.typography.bodySmall)
                slipText(slip)?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            }
            // « je paye » was right and the form below is « je paie »: say so, or it reads as a correction.
            if (otherForm) {
                Text(stringResource(Res.string.conj_also_right), style = MaterialTheme.typography.bodySmall)
            }
            if (typedMode || !good) ExpectedAnswer(q, onSpeak)
            if (!good && firstTry) {
                Text(stringResource(Res.string.conj_comes_back), style = MaterialTheme.typography.bodySmall)
            }
            if (!good && !typed.isNullOrBlank()) {
                TextButton(onClick = onOverrule, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(Res.string.conj_count_right))
                }
            }
        }
    }
}
