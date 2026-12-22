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

package app.ouilearn.ui.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.deck.Topic
import app.ouilearn.data.AnswerMode
import app.ouilearn.data.Autoplay
import app.ouilearn.data.Settings
import app.ouilearn.data.StudyDirections
import app.ouilearn.data.ThemeMode
import app.ouilearn.ui.AppLanguage
import app.ouilearn.ui.EnglishChoice
import app.ouilearn.ui.appLanguageLabel
import app.ouilearn.ui.components.CHOSEN_OUTLINE
import app.ouilearn.ui.components.ChoiceChip
import app.ouilearn.ui.components.FocusWidth
import app.ouilearn.ui.components.KeyCap
import app.ouilearn.ui.components.KeyHandler
import app.ouilearn.ui.components.LocalShowShortcuts
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.ui.components.Readable
import app.ouilearn.ui.components.Swipe
import app.ouilearn.ui.components.TextInfoButton
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.isPlainPress
import app.ouilearn.ui.components.levelSummary
import app.ouilearn.ui.components.levelTitle
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.sideStep
import app.ouilearn.ui.components.sideSwipe
import app.ouilearn.ui.components.springProgress
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.platform.BackHandler
import app.ouilearn.ui.platform.interfaceInCanada
import app.ouilearn.ui.platform.phoneInCanada
import app.ouilearn.ui.platform.pointsWithMouse
import app.ouilearn.ui.platform.rememberNotificationPermission
import app.ouilearn.ui.rememberLanguageSettings
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_back
import app.ouilearn.ui.res.action_next
import app.ouilearn.ui.res.answer_flip
import app.ouilearn.ui.res.answer_type
import app.ouilearn.ui.res.app_name
import app.ouilearn.ui.res.direction_en_fr
import app.ouilearn.ui.res.direction_fr_en
import app.ouilearn.ui.res.directions_both
import app.ouilearn.ui.res.key_enter
import app.ouilearn.ui.res.key_esc
import app.ouilearn.ui.res.mix_everything
import app.ouilearn.ui.res.mix_everything_summary
import app.ouilearn.ui.res.mix_words
import app.ouilearn.ui.res.mix_words_summary
import app.ouilearn.ui.res.onboarding_answer
import app.ouilearn.ui.res.onboarding_appearance
import app.ouilearn.ui.res.onboarding_autoplay
import app.ouilearn.ui.res.onboarding_autoplay_summary
import app.ouilearn.ui.res.onboarding_body
import app.ouilearn.ui.res.onboarding_both_summary
import app.ouilearn.ui.res.onboarding_clear_all
import app.ouilearn.ui.res.onboarding_customize_hint
import app.ouilearn.ui.res.onboarding_directions
import app.ouilearn.ui.res.onboarding_en_fr_summary
import app.ouilearn.ui.res.onboarding_flip_summary
import app.ouilearn.ui.res.onboarding_fr_en_summary
import app.ouilearn.ui.res.onboarding_france_summary
import app.ouilearn.ui.res.onboarding_how_1
import app.ouilearn.ui.res.onboarding_how_1_title
import app.ouilearn.ui.res.onboarding_how_2
import app.ouilearn.ui.res.onboarding_how_2_title
import app.ouilearn.ui.res.onboarding_language
import app.ouilearn.ui.res.onboarding_last
import app.ouilearn.ui.res.onboarding_later
import app.ouilearn.ui.res.onboarding_level
import app.ouilearn.ui.res.onboarding_level_cefr
import app.ouilearn.ui.res.onboarding_level_help
import app.ouilearn.ui.res.onboarding_mix
import app.ouilearn.ui.res.onboarding_mix_help
import app.ouilearn.ui.res.onboarding_pace
import app.ouilearn.ui.res.onboarding_pace_help
import app.ouilearn.ui.res.onboarding_quebec_summary
import app.ouilearn.ui.res.onboarding_region
import app.ouilearn.ui.res.onboarding_region_help
import app.ouilearn.ui.res.onboarding_remind
import app.ouilearn.ui.res.onboarding_select_all
import app.ouilearn.ui.res.onboarding_set_up
import app.ouilearn.ui.res.onboarding_skip_setup
import app.ouilearn.ui.res.onboarding_start
import app.ouilearn.ui.res.onboarding_start_triage
import app.ouilearn.ui.res.onboarding_step_customize
import app.ouilearn.ui.res.onboarding_step_french
import app.ouilearn.ui.res.onboarding_study_other
import app.ouilearn.ui.res.onboarding_title
import app.ouilearn.ui.res.onboarding_title_english
import app.ouilearn.ui.res.onboarding_topics
import app.ouilearn.ui.res.onboarding_topics_help
import app.ouilearn.ui.res.onboarding_topics_how
import app.ouilearn.ui.res.onboarding_triage
import app.ouilearn.ui.res.onboarding_triage_body
import app.ouilearn.ui.res.onboarding_type_summary
import app.ouilearn.ui.res.pace_intense
import app.ouilearn.ui.res.pace_intense_summary
import app.ouilearn.ui.res.pace_light
import app.ouilearn.ui.res.pace_light_summary
import app.ouilearn.ui.res.pace_steady
import app.ouilearn.ui.res.pace_steady_summary
import app.ouilearn.ui.res.region_france
import app.ouilearn.ui.res.region_quebec
import app.ouilearn.ui.res.settings_colours
import app.ouilearn.ui.res.settings_english
import app.ouilearn.ui.res.settings_folder_appearance
import app.ouilearn.ui.res.settings_haptics
import app.ouilearn.ui.res.settings_haptics_help
import app.ouilearn.ui.res.settings_reminder_help_open
import app.ouilearn.ui.res.settings_sounds
import app.ouilearn.ui.res.settings_sounds_help
import app.ouilearn.ui.res.settings_theme
import app.ouilearn.ui.res.theme_dark
import app.ouilearn.ui.res.theme_follow_system
import app.ouilearn.ui.res.theme_light
import app.ouilearn.ui.res.topics_first
import app.ouilearn.ui.res.topics_first_help
import app.ouilearn.ui.res.topics_first_help_several
import app.ouilearn.ui.res.topics_first_several
import app.ouilearn.ui.res.topics_mixed
import app.ouilearn.ui.res.topics_mixed_help
import app.ouilearn.ui.res.topics_mixed_help_several
import app.ouilearn.ui.res.topics_mixed_several
import app.ouilearn.ui.settings.AppearanceSheet
import app.ouilearn.ui.settings.ColourDots
import app.ouilearn.ui.settings.colourChoices
import app.ouilearn.ui.settings.pickColour
import app.ouilearn.ui.settings.selectedColour
import app.ouilearn.ui.theme.LocalAnimationSpeed
import app.ouilearn.ui.theme.LocalAnimations
import app.ouilearn.ui.theme.animSpring
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private enum class Pace(val newPerDay: Int, val goal: Int, val title: StringResource, val summary: StringResource) {
    Light(8, 15, Res.string.pace_light, Res.string.pace_light_summary),
    Steady(15, 25, Res.string.pace_steady, Res.string.pace_steady_summary),
    Intense(30, 50, Res.string.pace_intense, Res.string.pace_intense_summary),
}

/** What the daily flashcards are made of. Lessons, reading and Common mistakes stay available either way. */
private enum class CardMix(val types: Set<EntryType>, val title: StringResource, val summary: StringResource) {
    Everything(EntryType.studied, Res.string.mix_everything, Res.string.mix_everything_summary),
    WordsOnly(setOf(EntryType.Word), Res.string.mix_words, Res.string.mix_words_summary),
}

private enum class Step { Welcome, French, Start, Customize }

private const val DEFAULT_STEPS = 3

/** The tallest the first setup page grows; a phone's screen is about this tall. */
private val WELCOME_HEIGHT = 720.dp

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(onDone: () -> Unit, onTriage: () -> Unit = {}) {
    val container = appContainer()
    val scope = rememberCoroutineScope()
    var step by rememberSaveable { mutableIntStateOf(0) }
    var level by rememberSaveable { mutableStateOf(Level.A1) }
    // People in Canada most likely want Québec French; everyone else starts on France. Either can be changed.
    val inCanadaBySystem = phoneInCanada()
    val inCanada = interfaceInCanada() || inCanadaBySystem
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
    val topics by produceState(emptyList<Topic>()) { value = container.content.topics() }

    val permission = rememberNotificationPermission { remind = it }

    var finishing by remember { mutableStateOf(false) }
    var appearance by rememberSaveable { mutableStateOf(false) }
    if (appearance) {
        AppearanceSheet(onDismiss = { appearance = false })
    }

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

    // Opening "Check" saves the chosen level/region without finishing setup, so swiping back
    // from Easier words returns right here instead of flashing Today or destroying Onboarding.
    fun openTriage() = saveAndGo(complete = false, after = onTriage)

    val lifecycleState by androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val resumed = lifecycleState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)
    BackHandler(enabled = step > 0 && resumed && !finishing) { step-- }
    val animate = LocalAnimations.current
    val speed = LocalAnimationSpeed.current
    val totalSteps = if (step >= DEFAULT_STEPS) Step.entries.size else DEFAULT_STEPS

    fun next() {
        if (finishing) return
        when (Step.entries[step]) {
            Step.Welcome, Step.French -> step++
            Step.Start, Step.Customize -> finish()
        }
    }
    // Enter does what the main button does, unless a focused button or field takes it first.
    KeyHandler(enabled = resumed && !finishing && !appearance) { event ->
        if (event.isPlainPress() && (event.key == Key.Enter || event.key == Key.NumPadEnter)) {
            next()
            true
        } else {
            false
        }
    }

    // Steps slide sideways, and a swipe moves between them like the Back and Next buttons.
    // The last step needs a button press, so setup never finishes by accident.
    val pages: @Composable (Modifier, Dp) -> Unit = { pagesModifier, edge ->
        AnimatedContent(
            targetState = step,
            transitionSpec = {
                if (animate) sideStep(targetState > initialState, speed) else EnterTransition.None togetherWith ExitTransition.None
            },
            label = "setup step",
            modifier = pagesModifier
                .sideSwipe(accepts = { !finishing && if (it == Swipe.Next) step < DEFAULT_STEPS - 1 else step > 0 }) {
                    if (it == Swipe.Next) step++ else step--
                },
        ) { shown ->
            val scroll = rememberScrollState()
            val page = Step.entries[shown]
            app.ouilearn.ui.components.ScrollCueBox(
                state = scroll,
                fadeColor = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxSize(),
            ) {
                // On a tall tablet the first page keeps a phone's height, centred, rather than
                // leaving the language choice alone at the foot of the screen.
                BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = if (page == Step.Welcome) Alignment.Center else Alignment.TopStart) {
                val viewport = maxHeight
                Column(
                    Modifier
                        .fillMaxWidth()
                        .verticalScroll(scroll)
                        // The first page fills the screen, so its choices can sit at the bottom.
                        .heightIn(min = if (page == Step.Welcome) minOf(viewport, WELCOME_HEIGHT) else 0.dp)
                        .padding(horizontal = edge),
                    verticalArrangement = Arrangement.spacedBy(
                        when (page) {
                            Step.Welcome -> 16.dp
                            Step.French -> 6.dp
                            else -> 12.dp
                        },
                    ),
                ) {
                when (page) {
                    Step.Welcome -> {
                        // Setup opens before the language is picked, so the greeting is in both
                        // languages, the English smaller. A screen reader reads the two as one heading,
                        // each in its own language's voice.
                        val french = if (region == Region.Quebec) "fr-CA" else "fr-FR"
                        Column(Modifier.padding(top = 8.dp).semantics(mergeDescendants = true) { heading() }) {
                            Text(
                                AnnotatedString(stringResource(Res.string.onboarding_title), SpanStyle(localeList = LocaleList(french))),
                                style = MaterialTheme.typography.headlineMedium,
                            )
                            Text(
                                AnnotatedString(stringResource(Res.string.onboarding_title_english), SpanStyle(localeList = LocaleList("en"))),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Hint(stringResource(Res.string.onboarding_body))
                        Point(stringResource(Res.string.onboarding_how_1_title), stringResource(Res.string.onboarding_how_1))
                        Point(stringResource(Res.string.onboarding_how_2_title), stringResource(Res.string.onboarding_how_2))
                        Spacer(Modifier.weight(1f))
                        // How the app is shown, picked before anything else and applied at once, so the
                        // rest of setup already looks the way the learner wants.
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            LanguagePicker(
                                onPick = { lang ->
                                    if (!regionTouched) {
                                        if (lang == AppLanguage.QuebecFrench) region = Region.Quebec
                                        else if (lang == AppLanguage.French && !inCanadaBySystem) region = Region.France
                                    }
                                },
                            )
                            EnglishPicker()
                            LookPicker()
                        }
                    }
                    Step.French -> {
                        Title(stringResource(Res.string.onboarding_step_french))
                        Question(
                            stringResource(Res.string.onboarding_region),
                            info = listOf(stringResource(Res.string.onboarding_region_help)),
                        )
                        Options(
                            listOf(Region.France, Region.Quebec),
                            region,
                            {
                                region = it
                                regionTouched = true
                            },
                        ) { r ->
                            if (r == Region.France) stringResource(Res.string.region_france) to stringResource(Res.string.onboarding_france_summary)
                            else stringResource(Res.string.region_quebec) to stringResource(Res.string.onboarding_quebec_summary)
                        }
                        Toggle(stringResource(Res.string.onboarding_study_other), studyOther) { studyOther = it }
                        Question(
                            stringResource(Res.string.onboarding_level),
                            info = listOf(stringResource(Res.string.onboarding_level_cefr), stringResource(Res.string.onboarding_level_help)),
                        )
                        app.ouilearn.ui.components.LevelCheckCard(onSuggest = { level = it })
                        app.ouilearn.ui.components.VocabularyCheckCard(load = { container.content.vocabularyCheck() }, onSuggest = { level = it })
                        Options(Level.entries, level, { level = it }) { l -> levelTitle(l) to levelSummary(l) }
                    }
                    Step.Start -> {
                        Title(stringResource(Res.string.onboarding_pace))
                        Options(Pace.entries, pace, { pace = it }) { p -> stringResource(p.title) to stringResource(p.summary) }
                        Hint(stringResource(Res.string.onboarding_pace_help))
                        Toggle(
                            stringResource(Res.string.onboarding_remind),
                            remind,
                            if (container.remindersNeedApp) stringResource(Res.string.settings_reminder_help_open) else null,
                        ) { on ->
                            if (on && permission.needsAsking()) {
                                permission.ask()
                            } else {
                                remind = on
                            }
                        }
                        if (level > Level.A1) {
                            PlanRow(
                                title = stringResource(Res.string.onboarding_triage),
                                hint = stringResource(Res.string.onboarding_triage_body, level.name),
                            ) {
                                OutlinedButton(onClick = ::openTriage, shapes = pressShapes(), enabled = !finishing) {
                                    Text(stringResource(Res.string.onboarding_start_triage))
                                }
                            }
                        }
                        MoreRow(
                            title = stringResource(Res.string.onboarding_step_customize),
                            hint = stringResource(Res.string.onboarding_customize_hint),
                            enabled = !finishing,
                        ) { step = Step.Customize.ordinal }
                        MoreRow(
                            title = stringResource(Res.string.onboarding_appearance),
                            hint = stringResource(Res.string.settings_folder_appearance),
                            enabled = !finishing,
                        ) { appearance = true }
                    }
                    Step.Customize -> {
                        Title(stringResource(Res.string.onboarding_step_customize))
                        Question(stringResource(Res.string.onboarding_topics))
                        Hint(stringResource(Res.string.onboarding_topics_help))
                        val all = topics.map { it.id }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { focus = all }, shapes = pressShapes(), enabled = focus.size < all.size) {
                                Text(stringResource(Res.string.onboarding_select_all))
                            }
                            OutlinedButton(onClick = { focus = emptyList() }, shapes = pressShapes(), enabled = focus.isNotEmpty()) {
                                Text(stringResource(Res.string.onboarding_clear_all))
                            }
                        }
                        // A topic's name can take two lines at large text sizes. Two such chips would touch, and
                        // the name would fill its chip from edge to edge: a one-line chip is taller than its text.
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            topics.forEach { t ->
                                ChoiceChip(
                                    selected = t.id in focus,
                                    onClick = { focus = if (t.id in focus) focus - t.id else focus + t.id },
                                    label = { Text(fr(t.title(frenchUi())), Modifier.padding(vertical = 4.dp)) },
                                )
                            }
                        }
                        if (focus.isNotEmpty()) {
                            Question(stringResource(Res.string.onboarding_topics_how))
                            Options(listOf(false, true), topicsFirst, { topicsFirst = it }) { first ->
                                val one = focus.size == 1
                                if (first) {
                                    stringResource(if (one) Res.string.topics_first else Res.string.topics_first_several) to
                                        stringResource(if (one) Res.string.topics_first_help else Res.string.topics_first_help_several)
                                } else {
                                    stringResource(if (one) Res.string.topics_mixed else Res.string.topics_mixed_several) to
                                        stringResource(if (one) Res.string.topics_mixed_help else Res.string.topics_mixed_help_several)
                                }
                            }
                        }
                        Question(stringResource(Res.string.onboarding_mix))
                        Options(CardMix.entries, mix, { mix = it }) { m -> stringResource(m.title) to stringResource(m.summary) }
                        Hint(stringResource(Res.string.onboarding_mix_help))
                        Question(stringResource(Res.string.onboarding_directions))
                        Options(StudyDirections.entries, directions, { directions = it }) { d ->
                            when (d) {
                                StudyDirections.Both -> stringResource(Res.string.directions_both) to stringResource(Res.string.onboarding_both_summary)
                                StudyDirections.FrenchToEnglish -> stringResource(Res.string.direction_fr_en) to stringResource(Res.string.onboarding_fr_en_summary)
                                StudyDirections.EnglishToFrench -> stringResource(Res.string.direction_en_fr) to stringResource(Res.string.onboarding_en_fr_summary)
                            }
                        }
                        Question(stringResource(Res.string.onboarding_answer))
                        Options(AnswerMode.entries, mode, { mode = it }) { m ->
                            if (m == AnswerMode.Flip) stringResource(Res.string.answer_flip) to stringResource(Res.string.onboarding_flip_summary)
                            else stringResource(Res.string.answer_type) to stringResource(Res.string.onboarding_type_summary)
                        }
                        Question(stringResource(Res.string.onboarding_last))
                        Toggle(stringResource(Res.string.onboarding_autoplay), autoplay, stringResource(Res.string.onboarding_autoplay_summary)) { autoplay = it }
                        Toggle(stringResource(Res.string.settings_sounds), sounds, stringResource(Res.string.settings_sounds_help)) { sounds = it }
                        if (!pointsWithMouse()) Toggle(stringResource(Res.string.settings_haptics), vibration, stringResource(Res.string.settings_haptics_help)) { vibration = it }
                        Hint(stringResource(Res.string.onboarding_later))
                    }
                }
                Spacer(Modifier.height(if (page == Step.Welcome) 4.dp else 24.dp))
            }
            }
            }
        }
    }

    val nextLabel = stringResource(
        when (Step.entries[step]) {
            Step.Welcome -> Res.string.onboarding_set_up
            Step.French -> Res.string.action_next
            Step.Start, Step.Customize -> Res.string.onboarding_start
        },
    )
    // The secondary button on the left gives way first, so the main button never breaks mid-word.
    val buttons: @Composable (Dp) -> Unit = { edge ->
        Row(
            Modifier.fillMaxWidth().padding(horizontal = edge, vertical = 24.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val secondary = Modifier.weight(1f, fill = false).padding(end = 12.dp)
            if (step == 0) {
                TextButton(onClick = ::finish, enabled = !finishing, modifier = secondary) { Text(stringResource(Res.string.onboarding_skip_setup)) }
            } else {
                TextButton(onClick = { step-- }, enabled = !finishing, modifier = secondary) { Text(stringResource(Res.string.action_back)) }
            }
            Button(onClick = ::next, shapes = pressShapes(), enabled = !finishing, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(nextLabel)
            }
        }
    }

    val stepNames = listOf(
        stringResource(Res.string.onboarding_title),
        stringResource(Res.string.onboarding_step_french),
        stringResource(Res.string.onboarding_pace),
        stringResource(Res.string.onboarding_step_customize),
    ).take(totalSteps)
    Surface(Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.safeDrawingPadding().fillMaxSize()) {
            if (LocalWideLayout.current && maxWidth >= TWO_PANE_MIN_WIDTH && maxHeight >= TWO_PANE_MIN_HEIGHT) {
                SetupCard(stepNames, step, nextLabel, onStep = { if (!finishing) step = it }, pages = pages, buttons = buttons)
            } else {
                Readable(FocusWidth) {
                    Surface(Modifier.fillMaxSize()) {
                        Column {
                            LinearProgressIndicator(
                                progress = springProgress((step + 1f) / totalSteps),
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp),
                                drawStopIndicator = {},
                            )
                            pages(Modifier.weight(1f), 24.dp)
                            buttons(24.dp)
                        }
                    }
                }
            }
        }
    }
}

/** From this size a wide window shows setup as a card with its steps listed down the side. */
private val TWO_PANE_MIN_WIDTH = 840.dp
private val TWO_PANE_MIN_HEIGHT = 560.dp

/**
 * Setup on a wide window: a card in the middle with the steps down its side, like an installer,
 * rather than a phone's single column stretched across the screen. A step in the list can be
 * clicked to go to it.
 */
@Composable
private fun SetupCard(
    steps: List<String>,
    step: Int,
    nextLabel: String,
    onStep: (Int) -> Unit,
    pages: @Composable (Modifier, Dp) -> Unit,
    buttons: @Composable (Dp) -> Unit,
) {
    Box(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainer).padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 2.dp,
            modifier = Modifier.widthIn(max = 1040.dp).heightIn(max = 720.dp).fillMaxSize(),
        ) {
            Row {
                StepList(steps, step, nextLabel, onStep, Modifier.width(272.dp).fillMaxHeight())
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    pages(Modifier.weight(1f).padding(top = 24.dp), 40.dp)
                    buttons(40.dp)
                }
            }
        }
    }
}

@Composable
private fun StepList(steps: List<String>, step: Int, nextLabel: String, onStep: (Int) -> Unit, modifier: Modifier) {
    Column(
        modifier
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(horizontal = 16.dp, vertical = 32.dp),
    ) {
        Text(
            stringResource(Res.string.app_name),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 12.dp, bottom = 24.dp),
        )
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            steps.forEachIndexed { index, name ->
                StepItem(index, name, step) { onStep(index) }
            }
        }
        Spacer(Modifier.weight(1f))
        if (LocalShowShortcuts.current) {
            Column(Modifier.padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                KeyLine(stringResource(Res.string.key_enter), nextLabel)
                if (step > 0) KeyLine(stringResource(Res.string.key_esc), stringResource(Res.string.action_back))
            }
        }
    }
}

@Composable
private fun StepItem(index: Int, name: String, step: Int, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val current = index == step
    val done = index < step
    val change = animSpring<Color>(stiffness = Spring.StiffnessMediumLow)
    val motion = if (LocalAnimations.current) change else snap()
    val fill by animateColorAsState(if (current) scheme.secondaryContainer else scheme.surfaceContainerLow, motion, label = "step fill")
    val dot by animateColorAsState(if (current || done) scheme.primary else scheme.surfaceContainerLow, motion, label = "step dot")
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(MaterialTheme.shapes.extraLarge)
            .background(fill)
            .selectable(current, role = Role.Tab, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Surface(
            shape = CircleShape,
            color = dot,
            contentColor = if (current || done) scheme.onPrimary else scheme.onSurfaceVariant,
            border = if (current || done) null else BorderStroke(1.dp, scheme.outline),
            modifier = Modifier.size(28.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (done) {
                    Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                } else {
                    Text("${index + 1}", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        Text(
            name,
            style = MaterialTheme.typography.titleSmall,
            color = if (current) scheme.onSecondaryContainer else scheme.onSurface,
        )
    }
}

@Composable
private fun KeyLine(key: String, action: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        KeyCap(key)
        Text(action, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                border = if (isSelected) BorderStroke(CHOSEN_OUTLINE, MaterialTheme.colorScheme.primary) else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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

/** A question on a step, with an (i) after it when [info] has help to read. */
@Composable
private fun Question(text: String, info: List<String> = emptyList()) {
    Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f, fill = false).semantics { heading() },
        )
        if (info.isNotEmpty()) TextInfoButton(text, info)
    }
}

@Composable
private fun MoreRow(title: String, hint: String, enabled: Boolean, onClick: () -> Unit) {
    val presses = remember { MutableInteractionSource() }
    PlanRow(title, hint, Modifier.clickable(presses, ripple(), enabled = enabled, role = Role.Button, onClick = onClick)) {
        app.ouilearn.ui.components.Chevron(presses = presses)
    }
}

/** A row on the Plan page: a title and a line under it, with a chevron or a button at the end. */
@Composable
private fun PlanRow(title: String, hint: String, rowModifier: Modifier = Modifier, end: @Composable () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .then(rowModifier)
                .heightIn(min = 56.dp)
                .padding(start = 14.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            end()
        }
    }
}

@Composable
private fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/**
 * Under the language: how English is spelled in meanings and lessons (and the app, in English). The
 * heading says English, so each choice names only its country.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EnglishPicker() {
    val languages = rememberLanguageSettings()
    val deck = appContainer().deck
    var choice by remember { mutableStateOf(languages.english()) }
    PickerGroup(stringResource(Res.string.settings_english)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EnglishChoice.offered.forEach { option ->
                PickerChip(stringResource(option.shortLabel), option == EnglishChoice.shown(choice)) {
                    choice = option
                    languages.setEnglish(option, deck::spellingChanged)
                }
            }
        }
    }
}

/**
 * Shown on the first page so someone who prefers French can switch before reading further. The
 * three flow like the English spellings below, wrapping only when the line is full. The one that
 * matches the device is selected from the start and keeps following the device.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LanguagePicker(onPick: (AppLanguage) -> Unit) {
    val languages = rememberLanguageSettings()
    var language by remember { mutableStateOf(languages.language()) }
    LaunchedEffect(Unit) { if (languages.defaultOnFirstSetup()) language = AppLanguage.System }
    val system = remember { languages.systemLanguage() }
    val selected = AppLanguage.shown(language, system)
    PickerGroup(stringResource(Res.string.onboarding_language)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppLanguage.offered.forEach { option ->
                PickerChip(appLanguageLabel(option), option == selected) {
                    val kept = AppLanguage.choose(option, system)
                    language = kept
                    onPick(option)
                    languages.setLanguage(kept)
                }
            }
        }
    }
}

/**
 * The theme and the colours, on the first page: many people want the light theme on a computer set
 * to dark, or a colour of their own, and shouldn't have to find them under Change appearance.
 * Following the system is chosen from the start.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LookPicker() {
    val container = appContainer()
    val scope = rememberCoroutineScope()
    val settings by container.settings.settings.collectAsStateWithLifecycle(null)
    val s = settings ?: return
    fun update(transform: (Settings) -> Settings) {
        scope.launch { container.settings.update(transform) }
    }
    PickerGroup(stringResource(Res.string.settings_theme)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ThemeMode.entries.forEach { mode ->
                val label = stringResource(
                    when (mode) {
                        ThemeMode.System -> Res.string.theme_follow_system
                        ThemeMode.Light -> Res.string.theme_light
                        ThemeMode.Dark -> Res.string.theme_dark
                    },
                )
                PickerChip(label, s.theme == mode) { update { it.copy(theme = mode) } }
            }
        }
    }
    val colours = colourChoices()
    val selected = selectedColour(s, colours)
    val name = colours.firstOrNull { it.key == selected }?.label
    PickerGroup(listOfNotNull(stringResource(Res.string.settings_colours), name).joinToString(" · ")) {
        ColourDots(colours, selected, onSelect = { key -> update { pickColour(it, key) } }, modifier = Modifier.offset(x = (-4).dp))
    }
}

@Composable
private fun PickerGroup(label: String, content: @Composable () -> Unit) {
    Column {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 4.dp),
        )
        content()
    }
}

/** A chip for a setting picked on the first page, in plain text so the choices read as options rather than buttons. */
@Composable
private fun PickerChip(label: String, selected: Boolean, onClick: () -> Unit) {
    ChoiceChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Normal)) },
    )
}
