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

package app.ouilearn.ui.onboarding

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.currentStateAsState
import app.ouilearn.R
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.deck.Topic
import app.ouilearn.data.AnswerMode
import app.ouilearn.data.Autoplay
import app.ouilearn.data.StudyDirections
import app.ouilearn.reminders.Reminders
import app.ouilearn.ui.AppLanguage
import app.ouilearn.ui.components.Swipe
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.levelSummary
import app.ouilearn.ui.components.levelTitle
import app.ouilearn.ui.components.sideStep
import app.ouilearn.ui.components.sideSwipe
import app.ouilearn.ui.findActivity
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.theme.LocalAnimations
import app.ouilearn.ui.theme.animMs
import kotlinx.coroutines.launch

private enum class Pace(val newPerDay: Int, val goal: Int, val title: Int, val summary: Int) {
    Light(8, 15, R.string.pace_light, R.string.pace_light_summary),
    Steady(15, 25, R.string.pace_steady, R.string.pace_steady_summary),
    Intense(30, 50, R.string.pace_intense, R.string.pace_intense_summary),
}

/** What the daily flashcards are made of. Lessons, reading and Common mistakes stay available either way. */
private enum class CardMix(val types: Set<EntryType>, val title: Int, val summary: Int) {
    Everything(EntryType.entries.toSet(), R.string.mix_everything, R.string.mix_everything_summary),
    WordsOnly(setOf(EntryType.Word), R.string.mix_words, R.string.mix_words_summary),
}

private enum class Step { Welcome, French, Start, Customize }

private const val DEFAULT_STEPS = 3

private val CANADIAN_TIME_ZONES = setOf(
    "America/Atikokan", "America/Blanc-Sablon", "America/Cambridge_Bay", "America/Creston",
    "America/Dawson", "America/Dawson_Creek", "America/Edmonton", "America/Fort_Nelson",
    "America/Glace_Bay", "America/Goose_Bay", "America/Halifax", "America/Inuvik",
    "America/Iqaluit", "America/Moncton", "America/Montreal", "America/Nipigon",
    "America/Pangnirtung", "America/Rainy_River", "America/Rankin_Inlet", "America/Regina",
    "America/Resolute", "America/St_Johns", "America/Swift_Current", "America/Thunder_Bay",
    "America/Toronto", "America/Vancouver", "America/Whitehorse", "America/Winnipeg",
    "America/Yellowknife",
)

private fun hasCanadaLocale(list: android.os.LocaleList): Boolean =
    (0 until list.size()).any { list[it].country.equals("CA", ignoreCase = true) }

private fun systemInCanada(): Boolean {
    if (hasCanadaLocale(android.content.res.Resources.getSystem().configuration.locales)) return true
    val tz = java.util.TimeZone.getDefault().id
    return tz.startsWith("Canada/") || tz in CANADIAN_TIME_ZONES
}

private fun isInCanada(appLocales: android.os.LocaleList): Boolean =
    hasCanadaLocale(appLocales) || systemInCanada()

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(onDone: () -> Unit, onTriage: () -> Unit = {}) {
    val container = appContainer()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var step by rememberSaveable { mutableIntStateOf(0) }
    var level by rememberSaveable { mutableStateOf(Level.A1) }
    // People in Canada most likely want Québec French; everyone else starts on France. Either can be changed.
    val inCanada = isInCanada(LocalConfiguration.current.locales)
    val inCanadaBySystem = systemInCanada()
    var region by rememberSaveable { mutableStateOf(if (inCanada) Region.Quebec else Region.France) }
    var regionTouched by rememberSaveable { mutableStateOf(false) }
    var studyOther by rememberSaveable { mutableStateOf(true) }
    var pace by rememberSaveable { mutableStateOf(Pace.Steady) }
    var directions by rememberSaveable { mutableStateOf(StudyDirections.Both) }
    var mode by rememberSaveable { mutableStateOf(AnswerMode.Flip) }
    var mix by rememberSaveable { mutableStateOf(CardMix.Everything) }
    var autoplay by rememberSaveable { mutableStateOf(true) }
    var sounds by rememberSaveable { mutableStateOf(true) }
    var vibration by rememberSaveable { mutableStateOf(true) }
    var remind by rememberSaveable { mutableStateOf(false) }
    var focus by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var topicsFirst by rememberSaveable { mutableStateOf(false) }
    val topics by produceState(emptyList<Topic>()) { value = container.deck.topics() }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { remind = it }

    var finishing by remember { mutableStateOf(false) }

    fun saveAndGo(complete: Boolean, after: () -> Unit) {
        if (finishing) return
        finishing = true
        scope.launch {
            try {
                container.settings.update {
                    it.copy(
                        onboarded = complete,
                        startLevel = level,
                        levels = Level.entries.toSet(),
                        region = region,
                        studyOtherRegion = studyOther,
                        newPerDay = pace.newPerDay,
                        dailyGoal = pace.goal,
                        directions = directions,
                        answerMode = mode,
                        types = mix.types,
                        autoplay = if (autoplay) Autoplay.WhenShown else Autoplay.Never,
                        soundEffects = sounds,
                        haptics = vibration,
                        remindersEnabled = remind,
                        topics = focus.toSet(),
                        firstTopics = if (topicsFirst) focus.toSet() else emptySet(),
                    )
                }
                after()
            } finally {
                finishing = false
            }
        }
    }

    fun finish() = saveAndGo(complete = true, after = onDone)

    // Opening "Check them" saves the chosen level/region without finishing setup, so swiping back
    // from Easier words returns right here instead of flashing Today or destroying Onboarding.
    fun openTriage() = saveAndGo(complete = false, after = onTriage)

    val lifecycleState by androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val resumed = lifecycleState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)
    BackHandler(enabled = step > 0 && resumed && !finishing) { step-- }
    val animate = LocalAnimations.current
    val ms = animMs(300)
    val totalSteps = if (step >= DEFAULT_STEPS) Step.entries.size else DEFAULT_STEPS

    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding().fillMaxSize()) {
            LinearProgressIndicator(
                progress = { (step + 1f) / totalSteps },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp),
            )
            // Steps slide sideways, and a swipe moves between them like the Back and Next buttons.
            // The last step needs a button press, so setup never finishes by accident.
            AnimatedContent(
                targetState = step,
                transitionSpec = {
                    if (animate) sideStep(targetState > initialState, ms) else EnterTransition.None togetherWith ExitTransition.None
                },
                label = "setup step",
                modifier = Modifier
                    .weight(1f)
                    .sideSwipe(accepts = { !finishing && if (it == Swipe.Next) step < DEFAULT_STEPS - 1 else step > 0 }) {
                        if (it == Swipe.Next) step++ else step--
                    },
            ) { shown ->
                val scroll = rememberScrollState()
                app.ouilearn.ui.components.ScrollCueBox(
                    state = scroll,
                    fadeColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Column(
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(scroll)
                            .padding(horizontal = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                    when (Step.entries[shown]) {
                        Step.Welcome -> {
                            Title(stringResource(R.string.onboarding_title))
                            Hint(stringResource(R.string.onboarding_body))
                            Spacer(Modifier.height(4.dp))
                            Point(stringResource(R.string.onboarding_how_1_title), stringResource(R.string.onboarding_how_1))
                            Point(stringResource(R.string.onboarding_how_2_title), stringResource(R.string.onboarding_how_2))
                            Point(stringResource(R.string.onboarding_how_3_title), stringResource(R.string.onboarding_how_3))
                            LanguagePicker(
                                onPick = { lang ->
                                    if (!regionTouched) {
                                        if (lang == AppLanguage.QuebecFrench) region = Region.Quebec
                                        else if (lang == AppLanguage.French && !inCanadaBySystem) region = Region.France
                                    }
                                },
                            )
                        }
                        Step.French -> {
                            Title(stringResource(R.string.onboarding_step_french))
                            Question(stringResource(R.string.onboarding_region))
                            Options(
                                listOf(Region.France, Region.Quebec),
                                region,
                                {
                                    region = it
                                    regionTouched = true
                                },
                            ) { r ->
                                if (r == Region.France) stringResource(R.string.region_france) to stringResource(R.string.onboarding_france_summary)
                                else stringResource(R.string.region_quebec) to stringResource(R.string.onboarding_quebec_summary)
                            }
                            Hint(stringResource(R.string.onboarding_region_help))
                            Toggle(stringResource(R.string.onboarding_study_other), studyOther) { studyOther = it }
                            Question(stringResource(R.string.onboarding_level))
                            Hint(stringResource(R.string.onboarding_level_cefr))
                            SelfCheck(onSuggest = { level = it })
                            Options(Level.entries, level, { level = it }) { l -> levelTitle(l) to levelSummary(l) }
                            Hint(stringResource(R.string.onboarding_level_help))
                        }
                        Step.Start -> {
                            Title(stringResource(R.string.onboarding_pace))
                            Options(Pace.entries, pace, { pace = it }) { p -> stringResource(p.title) to stringResource(p.summary) }
                            Hint(stringResource(R.string.onboarding_pace_help))
                            Toggle(stringResource(R.string.onboarding_remind), remind, stringResource(R.string.onboarding_remind_summary)) { on ->
                                if (on && !Reminders.canNotify(context) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    remind = on
                                }
                            }
                            if (level > Level.A1) {
                                Surface(
                                    shape = MaterialTheme.shapes.medium,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(stringResource(R.string.onboarding_triage), style = MaterialTheme.typography.titleSmall)
                                        Hint(stringResource(R.string.onboarding_triage_body, level.name))
                                        OutlinedButton(onClick = ::openTriage, enabled = !finishing) {
                                            Text(stringResource(R.string.onboarding_start_triage))
                                        }
                                    }
                                }
                            }
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = !finishing, role = Role.Button) { step = Step.Customize.ordinal }
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(stringResource(R.string.onboarding_customize_more), style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            stringResource(R.string.onboarding_customize_hint),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Text(
                                        stringResource(R.string.selfcheck_open),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                            Hint(stringResource(R.string.onboarding_tour))
                        }
                        Step.Customize -> {
                            Title(stringResource(R.string.onboarding_step_customize))
                            Question(stringResource(R.string.onboarding_topics))
                            Hint(stringResource(R.string.onboarding_topics_help))
                            val all = topics.map { it.id }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { focus = all }, enabled = focus.size < all.size) {
                                    Text(stringResource(R.string.onboarding_select_all))
                                }
                                OutlinedButton(onClick = { focus = emptyList() }, enabled = focus.isNotEmpty()) {
                                    Text(stringResource(R.string.onboarding_clear_all))
                                }
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                topics.forEach { t ->
                                    FilterChip(
                                        selected = t.id in focus,
                                        onClick = { focus = if (t.id in focus) focus - t.id else focus + t.id },
                                        label = { Text(t.title(frenchUi())) },
                                    )
                                }
                            }
                            if (focus.isNotEmpty()) {
                                Question(stringResource(R.string.onboarding_topics_how))
                                Options(listOf(false, true), topicsFirst, { topicsFirst = it }) { first ->
                                    val one = focus.size == 1
                                    if (first) {
                                        stringResource(if (one) R.string.topics_first else R.string.topics_first_several) to
                                            stringResource(if (one) R.string.topics_first_help else R.string.topics_first_help_several)
                                    } else {
                                        stringResource(if (one) R.string.topics_mixed else R.string.topics_mixed_several) to
                                            stringResource(if (one) R.string.topics_mixed_help else R.string.topics_mixed_help_several)
                                    }
                                }
                            }
                            Question(stringResource(R.string.onboarding_mix))
                            Options(CardMix.entries, mix, { mix = it }) { m -> stringResource(m.title) to stringResource(m.summary) }
                            Hint(stringResource(R.string.onboarding_mix_help))
                            Question(stringResource(R.string.onboarding_directions))
                            Options(StudyDirections.entries, directions, { directions = it }) { d ->
                                when (d) {
                                    StudyDirections.Both -> stringResource(R.string.directions_both) to stringResource(R.string.onboarding_both_summary)
                                    StudyDirections.FrenchToEnglish -> stringResource(R.string.direction_fr_en) to stringResource(R.string.onboarding_fr_en_summary)
                                    StudyDirections.EnglishToFrench -> stringResource(R.string.direction_en_fr) to stringResource(R.string.onboarding_en_fr_summary)
                                }
                            }
                            Question(stringResource(R.string.onboarding_answer))
                            Options(AnswerMode.entries, mode, { mode = it }) { m ->
                                if (m == AnswerMode.Flip) stringResource(R.string.answer_flip) to stringResource(R.string.onboarding_flip_summary)
                                else stringResource(R.string.answer_type) to stringResource(R.string.onboarding_type_summary)
                            }
                            Question(stringResource(R.string.onboarding_last))
                            Toggle(stringResource(R.string.onboarding_autoplay), autoplay, stringResource(R.string.onboarding_autoplay_summary)) { autoplay = it }
                            Toggle(stringResource(R.string.settings_sounds), sounds, stringResource(R.string.settings_sounds_help)) { sounds = it }
                            Toggle(stringResource(R.string.settings_haptics), vibration, stringResource(R.string.settings_haptics_help)) { vibration = it }
                            Hint(stringResource(R.string.onboarding_later))
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                }
                }
            }

            // The secondary button on the left gives way first, so the main button never breaks mid-word.
            Row(
                Modifier.fillMaxWidth().padding(24.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val secondary = Modifier.weight(1f, fill = false).padding(end = 12.dp)
                if (step == 0) {
                    TextButton(onClick = ::finish, enabled = !finishing, modifier = secondary) { Text(stringResource(R.string.onboarding_skip_setup)) }
                } else {
                    TextButton(onClick = { step-- }, enabled = !finishing, modifier = secondary) { Text(stringResource(R.string.action_back)) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    when (Step.entries[step]) {
                        Step.Welcome -> Button(onClick = { step++ }, enabled = !finishing, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(stringResource(R.string.onboarding_set_up))
                        }
                        Step.French -> Button(onClick = { step++ }, enabled = !finishing, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(stringResource(R.string.action_next))
                        }
                        Step.Start, Step.Customize -> Button(onClick = ::finish, enabled = !finishing, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(stringResource(R.string.onboarding_start))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun <T> Options(options: List<T>, selected: T, onSelect: (T) -> Unit, text: @Composable (T) -> Pair<String, String>) {
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { option ->
            val (title, summary) = text(option)
            val isSelected = option == selected
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = if (isSelected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
                border = if (isSelected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .selectable(isSelected, role = Role.RadioButton) { onSelect(option) },
            ) {
                Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = isSelected, onClick = null)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(title, style = MaterialTheme.typography.titleSmall)
                        Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun Point(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private val canDo = listOf(
    R.string.selfcheck_a1,
    R.string.selfcheck_a2,
    R.string.selfcheck_b1,
    R.string.selfcheck_b2,
    R.string.selfcheck_c1,
    R.string.selfcheck_c2,
)

/**
 * Six "I can…" statements, one per level, roughly as the CEFR describes them. The suggested
 * starting level is the first one the learner can't yet do, so ticking nothing suggests A1.
 */
@Composable
private fun SelfCheck(onSuggest: (Level) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    var ticked by rememberSaveable { mutableStateOf(emptyList<Int>()) }
    Surface(
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable(role = Role.Button) { open = !open }
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.selfcheck_title), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Text(
                    stringResource(if (open) R.string.selfcheck_hide else R.string.selfcheck_open),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            if (open) {
                Text(
                    stringResource(R.string.selfcheck_intro),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
                canDo.forEachIndexed { i, text ->
                    val checked = i in ticked
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .toggleable(checked, role = Role.Checkbox) {
                                ticked = if (checked) ticked - i else ticked + i
                                val reached = (0..canDo.lastIndex).takeWhile { it in ticked }.size
                                onSuggest(Level.entries[reached.coerceAtMost(Level.entries.lastIndex)])
                            }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = checked, onCheckedChange = null)
                        Spacer(Modifier.width(12.dp))
                        Text(stringResource(text), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun Toggle(title: String, checked: Boolean, summary: String? = null, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(checked, role = Role.Switch, onValueChange = onChange)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            summary?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun Title(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.headlineMedium,
        modifier = Modifier.padding(top = 8.dp).semantics { heading() },
    )
}

@Composable
private fun Question(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(top = 8.dp).semantics { heading() },
    )
}

@Composable
private fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** Shown on the first page so someone who prefers French can switch before reading further. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LanguagePicker(onPick: (AppLanguage) -> Unit) {
    val context = LocalContext.current
    var language by remember { mutableStateOf(AppLanguage.current(context)) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            stringResource(R.string.onboarding_language),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppLanguage.entries.forEach { option ->
                FilterChip(
                    selected = option == language,
                    onClick = {
                        language = option
                        onPick(option)
                        context.findActivity()?.let { AppLanguage.set(it, option) }
                    },
                    label = { Text(stringResource(option.label)) },
                )
            }
        }
    }
}
