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

package app.ouilearn.ui.settings

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.deck.idiomsFollowExpressions
import app.ouilearn.data.AfterBreak
import app.ouilearn.data.AnswerMode
import app.ouilearn.data.Autoplay
import app.ouilearn.data.DeckRepository
import app.ouilearn.data.NewCardOrder
import app.ouilearn.data.Settings
import app.ouilearn.data.StudyDirections
import app.ouilearn.data.TextSpeeds
import app.ouilearn.data.VoiceAccent
import app.ouilearn.ui.AppLanguage
import app.ouilearn.ui.EnglishChoice
import app.ouilearn.ui.LanguageSettings
import app.ouilearn.ui.appLanguageLabel
import app.ouilearn.ui.components.ReminderChanges
import app.ouilearn.ui.components.ReminderTimesRow
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.interfaceLocale
import app.ouilearn.ui.components.levelTitle
import app.ouilearn.ui.components.pointerWording
import app.ouilearn.ui.components.regionLabel
import app.ouilearn.ui.components.speedLabel
import app.ouilearn.ui.components.typeLabel
import app.ouilearn.ui.englishChoiceLabel
import app.ouilearn.ui.lookedup.LookUpsKeptRow
import app.ouilearn.ui.platform.NotificationPermission
import app.ouilearn.ui.platform.StartWithComputer
import app.ouilearn.ui.platform.SystemSettings
import app.ouilearn.ui.platform.is24HourClock
import app.ouilearn.ui.platform.nowMillis
import app.ouilearn.ui.platform.percent
import app.ouilearn.ui.platform.installedFrom
import app.ouilearn.ui.platform.pointsWithMouse
import app.ouilearn.ui.platform.rememberTimeFormatter
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.answer_flip
import app.ouilearn.ui.res.answer_type
import app.ouilearn.ui.res.deck_core
import app.ouilearn.ui.res.deck_frequency
import app.ouilearn.ui.res.order_frequency
import app.ouilearn.ui.res.order_level
import app.ouilearn.ui.res.order_random
import app.ouilearn.ui.res.selfcheck_title
import app.ouilearn.ui.res.settings_add_voice
import app.ouilearn.ui.res.settings_answer_mode
import app.ouilearn.ui.res.settings_auto_mark_readings
import app.ouilearn.ui.res.settings_auto_mark_readings_help
import app.ouilearn.ui.res.settings_autoplay
import app.ouilearn.ui.res.settings_autoplay_help
import app.ouilearn.ui.res.settings_daily_goal
import app.ouilearn.ui.res.settings_day_start
import app.ouilearn.ui.res.settings_decks
import app.ouilearn.ui.res.settings_directions
import app.ouilearn.ui.res.settings_easier_follows
import app.ouilearn.ui.res.settings_easier_own
import app.ouilearn.ui.res.settings_easier_per_day
import app.ouilearn.ui.res.settings_english
import app.ouilearn.ui.res.settings_english_help
import app.ouilearn.ui.res.settings_gender_advanced
import app.ouilearn.ui.res.settings_gender_advanced_help
import app.ouilearn.ui.res.settings_gender_typing
import app.ouilearn.ui.res.settings_gender_typing_help
import app.ouilearn.ui.res.settings_keep_screen_on
import app.ouilearn.ui.res.settings_language
import app.ouilearn.ui.res.settings_lesson_cards
import app.ouilearn.ui.res.settings_lesson_cards_help
import app.ouilearn.ui.res.settings_lesson_rewards
import app.ouilearn.ui.res.settings_lesson_rewards_summary
import app.ouilearn.ui.res.settings_lesson_translations
import app.ouilearn.ui.res.settings_lesson_translations_help
import app.ouilearn.ui.res.settings_lesson_typed_gaps
import app.ouilearn.ui.res.settings_lesson_typed_gaps_help
import app.ouilearn.ui.res.settings_level_check_summary
import app.ouilearn.ui.res.settings_levels
import app.ouilearn.ui.res.settings_limits
import app.ouilearn.ui.res.settings_listening_cards
import app.ouilearn.ui.res.settings_listening_cards_help
import app.ouilearn.ui.res.settings_mark_words
import app.ouilearn.ui.res.settings_mark_words_summary
import app.ouilearn.ui.res.settings_max_reviews
import app.ouilearn.ui.res.settings_mix_easier
import app.ouilearn.ui.res.settings_mix_easier_help
import app.ouilearn.ui.res.settings_mix_levels
import app.ouilearn.ui.res.settings_mix_levels_help
import app.ouilearn.ui.res.settings_new_per_day
import app.ouilearn.ui.res.settings_new_wait
import app.ouilearn.ui.res.settings_new_wait_help
import app.ouilearn.ui.res.settings_new_wait_off
import app.ouilearn.ui.res.settings_order
import app.ouilearn.ui.res.settings_order_help
import app.ouilearn.ui.res.settings_pause_new
import app.ouilearn.ui.res.settings_pause_new_help
import app.ouilearn.ui.res.settings_phrase_every
import app.ouilearn.ui.res.settings_phrase_every_value
import app.ouilearn.ui.res.settings_region_primary
import app.ouilearn.ui.res.settings_reminder_enabled
import app.ouilearn.ui.res.settings_reminder_time
import app.ouilearn.ui.res.settings_start_with_computer
import app.ouilearn.ui.res.settings_start_with_computer_help
import app.ouilearn.ui.res.settings_update_reminder
import app.ouilearn.ui.res.settings_update_reminder_help
import app.ouilearn.ui.res.settings_reminders
import app.ouilearn.ui.res.settings_retention
import app.ouilearn.ui.res.settings_retention_help
import app.ouilearn.ui.res.settings_review_mastered
import app.ouilearn.ui.res.settings_review_mastered_help
import app.ouilearn.ui.res.settings_share_phrases
import app.ouilearn.ui.res.settings_share_phrases_help
import app.ouilearn.ui.res.settings_show_articles
import app.ouilearn.ui.res.settings_show_articles_help
import app.ouilearn.ui.res.settings_show_examples
import app.ouilearn.ui.res.settings_show_explicit
import app.ouilearn.ui.res.settings_show_explicit_help
import app.ouilearn.ui.res.settings_show_intervals
import app.ouilearn.ui.res.settings_show_other_region
import app.ouilearn.ui.res.settings_show_other_region_help
import app.ouilearn.ui.res.settings_show_register
import app.ouilearn.ui.res.settings_show_register_help
import app.ouilearn.ui.res.settings_sound_volume
import app.ouilearn.ui.res.settings_sounds
import app.ouilearn.ui.res.settings_sounds_help
import app.ouilearn.ui.res.settings_speech_rate
import app.ouilearn.ui.res.settings_speech_rate_help
import app.ouilearn.ui.res.settings_stagger
import app.ouilearn.ui.res.settings_stagger_help
import app.ouilearn.ui.res.settings_start_level
import app.ouilearn.ui.res.settings_strict_accents
import app.ouilearn.ui.res.settings_strict_accents_help
import app.ouilearn.ui.res.settings_strict_accents_search
import app.ouilearn.ui.res.settings_strict_accents_search_help
import app.ouilearn.ui.res.settings_study_days
import app.ouilearn.ui.res.settings_study_days_help
import app.ouilearn.ui.res.settings_study_other_region
import app.ouilearn.ui.res.settings_study_other_region_help
import app.ouilearn.ui.res.settings_swipe
import app.ouilearn.ui.res.settings_swipe_help
import app.ouilearn.ui.res.settings_test_sound
import app.ouilearn.ui.res.settings_test_voice
import app.ouilearn.ui.res.settings_text_rate
import app.ouilearn.ui.res.settings_text_rate_help
import app.ouilearn.ui.res.settings_text_rate_level
import app.ouilearn.ui.res.settings_text_rate_words
import app.ouilearn.ui.res.settings_topic_practice_counts
import app.ouilearn.ui.res.settings_topic_practice_counts_help
import app.ouilearn.ui.res.settings_topics_summary
import app.ouilearn.ui.res.settings_triage_summary
import app.ouilearn.ui.res.settings_tts_system
import app.ouilearn.ui.res.settings_tts_system_help
import app.ouilearn.ui.res.settings_types
import app.ouilearn.ui.res.settings_types_help
import app.ouilearn.ui.res.settings_voice
import app.ouilearn.ui.res.settings_voice_source
import app.ouilearn.ui.res.settings_voice_source_help
import app.ouilearn.ui.res.today_triage_title
import app.ouilearn.ui.res.topics_title
import app.ouilearn.ui.res.voice_computer
import app.ouilearn.ui.res.voice_siwis
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** Language, English spelling, region, gestures and reminders. */
@Composable
internal fun GeneralFolder(
    languages: LanguageSettings,
    deck: DeckRepository,
    s: Settings,
    vm: SettingsViewModel,
    notificationPermission: NotificationPermission,
    systemSettings: SystemSettings,
    editingReminderIndexState: MutableState<Int?>,
    reminders: ReminderChanges,
    englishState: MutableState<EnglishChoice>,
    languageState: MutableState<AppLanguage>,
) {
    var editingReminderIndex by editingReminderIndexState
    var english by englishState
    var language by languageState
    val system = remember { languages.systemLanguage() }
    ChoiceRow(
        stringResource(Res.string.settings_language),
        AppLanguage.shown(language, system),
        AppLanguage.offered,
        { appLanguageLabel(it) },
    ) { l ->
        language = AppLanguage.choose(l, system)
        languages.setLanguage(language)
    }
    ChoiceRow(
        stringResource(Res.string.settings_english),
        EnglishChoice.shown(english),
        EnglishChoice.offered,
        { englishChoiceLabel(it) },
        help = stringResource(Res.string.settings_english_help),
    ) { e ->
        english = e
        languages.setEnglish(e, deck::spellingChanged)
    }
    ChoiceRow(
        stringResource(Res.string.settings_region_primary),
        s.region,
        listOf(Region.France, Region.Quebec),
        { regionLabel(it) },
    ) { r -> vm.update { it.copy(region = r) } }
    SwitchRow(
        stringResource(Res.string.settings_show_other_region),
        s.showOtherRegion,
        { v -> vm.update { it.copy(showOtherRegion = v) } },
        stringResource(Res.string.settings_show_other_region_help),
    )
    SwitchRow(
        stringResource(Res.string.settings_study_other_region),
        s.studyOtherRegion,
        { v -> vm.update { it.copy(studyOtherRegion = v) } },
        stringResource(Res.string.settings_study_other_region_help),
    )
    SwitchRow(
        stringResource(Res.string.settings_strict_accents_search),
        s.strictAccentsSearch,
        { v -> vm.update { it.copy(strictAccentsSearch = v) } },
        stringResource(Res.string.settings_strict_accents_search_help),
    )
    LookUpsKeptRow(s.lookUpsKept) { v -> vm.update { it.copy(lookUpsKept = v) } }
    // A mouse doesn't swipe, and a computer goes by its own power settings.
    if (!pointsWithMouse()) {
        SwitchRow(
            stringResource(Res.string.settings_swipe),
            s.swipeGestures,
            { v -> vm.update { it.copy(swipeGestures = v) } },
            stringResource(Res.string.settings_swipe_help),
        )
        SwitchRow(
            stringResource(Res.string.settings_keep_screen_on),
            s.keepScreenOn,
            { v -> vm.update { it.copy(keepScreenOn = v) } },
        )
    }
    SectionHeader(stringResource(Res.string.settings_reminders))
    val routine = s.routine.enabled
    SwitchRow(
        stringResource(Res.string.settings_reminder_enabled),
        s.remindersEnabled,
        { v ->
            if (v && notificationPermission.needsAsking()) {
                notificationPermission.ask()
            } else {
                vm.update { it.copy(remindersEnabled = v) }
            }
        },
        reminderHelp(routine),
    )
    if (s.remindersEnabled) RemindersOff(notificationPermission, systemSettings)
    if (s.remindersEnabled && visible(stringResource(Res.string.settings_reminder_time))) {
        ReminderTimesRow(
            times = s.reminderTimes,
            onEdit = { editingReminderIndex = it },
            onRemove = { reminders.remove(s.reminderTimes[it]) },
            onAdd = { editingReminderIndex = -1 },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        )
    }
    appContainer().startsWithComputer?.let { StartWithComputerRow(it) { vm.showMessage(SettingsMessage.StartRefused) } }
    if (installedFrom()?.updatedByHand == true) {
        SwitchRow(
            stringResource(Res.string.settings_update_reminder),
            s.updateReminder,
            { v -> vm.update { it.copy(updateReminder = v) } },
            stringResource(Res.string.settings_update_reminder_help),
        )
    }
}

/** Asked again each time the learner comes back to the page, since the computer's own settings can change it too. */
@Composable
fun StartWithComputerRow(start: StartWithComputer, onRefused: () -> Unit) {
    val on by start.on.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    // The computer can take seconds, or ask a question of its own first.
    var asked by remember { mutableStateOf<Boolean?>(null) }
    LifecycleResumeEffect(start) {
        val look = scope.launch { start.look() }
        onPauseOrDispose { look.cancel() }
    }
    SwitchRow(
        stringResource(Res.string.settings_start_with_computer),
        asked ?: on ?: return,
        { wanted ->
            if (asked == null) {
                asked = wanted
                scope.launch {
                    if (!start.choose(wanted)) onRefused()
                    asked = null
                }
            }
        },
        stringResource(Res.string.settings_start_with_computer_help),
    )
}

/** How reviews and new cards are asked. */
@Composable
internal fun StudyFolder(
    s: Settings,
    vm: SettingsViewModel,
    limits: Modifier = Modifier,
) {
    ChoiceRow(
        stringResource(Res.string.settings_directions),
        s.directions,
        StudyDirections.entries,
        { directionsLabel(it) },
    ) { d -> vm.update { it.copy(directions = d) } }
    if (s.directions == StudyDirections.Both) {
        SwitchRow(
            stringResource(Res.string.settings_stagger),
            s.staggerDirections,
            { v -> vm.update { it.copy(staggerDirections = v) } },
            stringResource(Res.string.settings_stagger_help),
        )
    }
    SwitchRow(
        stringResource(Res.string.settings_listening_cards),
        s.listeningCards,
        { v -> vm.setListeningCards(v) },
        stringResource(Res.string.settings_listening_cards_help),
    )
    ChoiceRow(
        stringResource(Res.string.settings_answer_mode),
        s.answerMode,
        AnswerMode.entries,
        { stringResource(if (it == AnswerMode.Flip) Res.string.answer_flip else Res.string.answer_type) },
    ) { m -> vm.update { it.copy(answerMode = m) } }
    // Shown when cards are flipped too: lessons, mistakes, and the trainers have typed answers of their own.
    SwitchRow(
        stringResource(Res.string.settings_strict_accents),
        s.strictAccents,
        { v -> vm.update { it.copy(strictAccents = v) } },
        stringResource(Res.string.settings_strict_accents_help),
    )
    if (s.answerMode == AnswerMode.Type) {
        SwitchRow(
            stringResource(Res.string.settings_gender_typing),
            s.genderWhenTyping,
            { v -> vm.update { it.copy(genderWhenTyping = v) } },
            stringResource(Res.string.settings_gender_typing_help),
        )
    }
    SwitchRow(
        stringResource(Res.string.settings_show_articles),
        s.showArticles,
        { v -> vm.update { it.copy(showArticles = v) } },
        stringResource(Res.string.settings_show_articles_help),
    )
    SliderRow(
        stringResource(Res.string.settings_retention),
        s.desiredRetention,
        0.80f..0.97f,
        16,
        { percent(it.toDouble()) },
        summary = stringResource(Res.string.settings_retention_help),
    ) { v -> vm.update { it.copy(desiredRetention = (v * 100).roundToInt() / 100f) } }
    SwitchRow(
        stringResource(Res.string.settings_study_days),
        s.studyDayIntervals,
        { v -> vm.update { it.copy(studyDayIntervals = v) } },
        stringResource(Res.string.settings_study_days_help),
    )
    SectionHeader(stringResource(Res.string.settings_limits), limits)
    SliderRow(stringResource(Res.string.settings_new_per_day), s.newPerDay.toFloat(), 0f..60f, 59, { "${it.roundToInt()}" }) { v ->
        vm.update { it.withNewPerDay(v.roundToInt()) }
    }
    SliderRow(stringResource(Res.string.settings_daily_goal), s.dailyGoal.toFloat(), 5f..200f, 38, { "${it.roundToInt()}" }) { v ->
        vm.update { it.copy(dailyGoal = v.roundToInt()) }
    }
    SliderRow(stringResource(Res.string.settings_max_reviews), s.maxReviewsPerDay.toFloat(), 50f..1000f, 18, { "${it.roundToInt()}" }) { v ->
        vm.update { it.copy(maxReviewsPerDay = v.roundToInt()) }
    }
    SwitchRow(
        stringResource(Res.string.settings_pause_new),
        s.pauseNewWhenBehind,
        { v -> vm.update { it.copy(pauseNewWhenBehind = v) } },
        stringResource(Res.string.settings_pause_new_help),
    )
    // Off for someone who hasn't been asked yet, since new words come as they did for them. Turning it on is an answer.
    SwitchRow(
        stringResource(Res.string.settings_new_wait),
        s.pauseNewWhenBehind && s.newWaitAfterBreak == true,
        { v -> vm.update { AfterBreak.choose(it, wait = v, nowMillis()) } },
        stringResource(if (s.pauseNewWhenBehind) Res.string.settings_new_wait_help else Res.string.settings_new_wait_off),
        enabled = s.pauseNewWhenBehind,
    )
    val time = rememberTimeFormatter(is24HourClock())
    SliderRow(
        stringResource(Res.string.settings_day_start),
        s.dayStartHour.toFloat(),
        0f..8f,
        7,
        { time(it.roundToInt() * 60) },
    ) { v ->
        vm.update { it.copy(dayStartHour = v.roundToInt()) }
    }
}

/** Levels, topics and which words come up. */
@Composable
internal fun ContentFolder(
    s: Settings,
    vm: SettingsViewModel,
    onTopics: () -> Unit,
    onTriage: () -> Unit,
    levelCheckDialogState: MutableState<Boolean>,
) {
    var levelCheckDialog by levelCheckDialogState
    ChoiceRow(
        stringResource(Res.string.settings_start_level),
        s.startLevel,
        Level.entries,
        { "${it.name} · ${levelTitle(it)}" },
    ) { l -> vm.update { it.withStartLevel(l) } }
    ActionRow(
        stringResource(Res.string.selfcheck_title),
        stringResource(Res.string.settings_level_check_summary),
    ) { levelCheckDialog = true }
    ActionRow(stringResource(Res.string.topics_title), stringResource(Res.string.settings_topics_summary), onTopics)
    SwitchRow(
        stringResource(Res.string.settings_topic_practice_counts),
        s.topicPracticeCounts,
        { v -> vm.update { it.copy(topicPracticeCounts = v) } },
        stringResource(Res.string.settings_topic_practice_counts_help),
    )
    SwitchRow(
        stringResource(Res.string.settings_gender_advanced),
        s.genderAdvancedExceptionsOn,
        { v -> vm.update { it.copy(genderAdvancedExceptions = v) } },
        stringResource(Res.string.settings_gender_advanced_help),
    )
    SwitchRow(
        stringResource(Res.string.settings_mix_levels),
        s.mixLevels,
        { v -> vm.update { it.copy(mixLevels = v) } },
        stringResource(Res.string.settings_mix_levels_help),
    )
    if (s.startLevel > Level.A1) {
        ActionRow(stringResource(Res.string.today_triage_title), stringResource(Res.string.settings_triage_summary), onTriage)
        SwitchRow(
            stringResource(Res.string.settings_mix_easier),
            s.mixEasierWords,
            { v -> vm.update { it.copy(mixEasierWords = v) } },
            stringResource(Res.string.settings_mix_easier_help),
        )
        if (s.mixEasierWords) {
            SliderRow(
                stringResource(Res.string.settings_easier_per_day),
                s.easierShown.toFloat(),
                1f..20f,
                18,
                { "${it.roundToInt()}" },
                summary = stringResource(if (s.easierFollowsPace == true) Res.string.settings_easier_follows else Res.string.settings_easier_own),
            ) { v -> vm.update { it.withEasierPerDay(v.roundToInt()) } }
        }
    }
    LevelsRow(stringResource(Res.string.settings_levels), s.levels) { v ->
        vm.update { it.copy(levels = v) }
    }
    ChipsRow(
        stringResource(Res.string.settings_decks),
        listOf("core", "frequency"),
        s.decks,
        { stringResource(if (it == "core") Res.string.deck_core else Res.string.deck_frequency) },
    ) { v -> vm.update { it.copy(decks = v) } }
    ChipsRow(stringResource(Res.string.settings_types), EntryType.categories, s.types, { typeLabel(it) }, stringResource(Res.string.settings_types_help)) { v ->
        vm.update { it.copy(types = v.idiomsFollowExpressions()) }
    }
    ChoiceRow(
        stringResource(Res.string.settings_order),
        s.newCardOrder,
        NewCardOrder.entries,
        {
            stringResource(
                when (it) {
                    NewCardOrder.ByLevel -> Res.string.order_level
                    NewCardOrder.ByFrequency -> Res.string.order_frequency
                    NewCardOrder.Random -> Res.string.order_random
                },
            )
        },
        help = stringResource(Res.string.settings_order_help),
    ) { o -> vm.update { it.copy(newCardOrder = o) } }
    if (s.newCardOrder != NewCardOrder.Random) {
        SwitchRow(
            stringResource(Res.string.settings_share_phrases),
            s.sharesPhrases,
            { v -> vm.update { it.copy(sharePhrases = v) } },
            stringResource(Res.string.settings_share_phrases_help),
        )
    }
    if (s.newCardOrder != NewCardOrder.Random && !s.sharesPhrases) {
        val oneIn = (2..10).associateWith { stringResource(Res.string.settings_phrase_every_value, it) }
        SliderRow(
            stringResource(Res.string.settings_phrase_every),
            s.phraseEvery.toFloat(),
            2f..10f,
            7,
            { oneIn.getValue(it.roundToInt().coerceIn(2, 10)) },
        ) { v -> vm.update { it.withPhraseEvery(v.roundToInt()) } }
    }
    SwitchRow(
        stringResource(Res.string.settings_review_mastered),
        s.reviewMastered,
        { v -> vm.update { it.copy(reviewMastered = v) } },
        stringResource(Res.string.settings_review_mastered_help),
    )
}

/** What a card shows. */
@Composable
internal fun CardsFolder(
    s: Settings,
    vm: SettingsViewModel,
    /** Goes on the switch for explicit meanings, when a page led to that one. */
    explicitRow: Modifier = Modifier,
) {
    SwitchRow(stringResource(Res.string.settings_show_examples), s.showExamples, { v -> vm.update { it.copy(showExamples = v) } })
    SwitchRow(
        stringResource(Res.string.settings_show_register),
        s.showRegister,
        { v -> vm.update { it.copy(showRegister = v) } },
        stringResource(Res.string.settings_show_register_help),
    )
    SwitchRow(
        stringResource(Res.string.settings_show_explicit),
        s.showExplicit,
        { v -> vm.update { it.copy(showExplicit = v) } },
        stringResource(Res.string.settings_show_explicit_help),
        modifier = explicitRow,
    )
    SwitchRow(stringResource(Res.string.settings_show_intervals), s.showIntervals, { v -> vm.update { it.copy(showIntervals = v) } })
    SwitchRow(
        stringResource(Res.string.settings_lesson_rewards),
        s.lessonRewards,
        { v -> vm.update { it.copy(lessonRewards = v) } },
        stringResource(Res.string.settings_lesson_rewards_summary),
    )
    SwitchRow(
        stringResource(Res.string.settings_lesson_cards),
        s.lessonCards,
        { v -> vm.setLessonCards(v) },
        stringResource(Res.string.settings_lesson_cards_help),
    )
    SwitchRow(
        stringResource(Res.string.settings_lesson_translations),
        s.lessonTranslations,
        { v -> vm.update { it.copy(lessonTranslations = v) } },
        stringResource(pointerWording(Res.string.settings_lesson_translations_help)),
    )
    SwitchRow(
        stringResource(Res.string.settings_lesson_typed_gaps),
        s.lessonTypedGaps,
        { v -> vm.update { it.copy(lessonTypedGaps = v) } },
        stringResource(Res.string.settings_lesson_typed_gaps_help),
    )
    SwitchRow(
        stringResource(Res.string.settings_mark_words),
        s.markHardWords,
        { v -> vm.update { it.copy(markHardWords = v) } },
        stringResource(pointerWording(Res.string.settings_mark_words_summary)),
    )
    SwitchRow(
        stringResource(Res.string.settings_auto_mark_readings),
        s.autoMarkReadings,
        { v -> vm.update { it.copy(autoMarkReadings = v) } },
        stringResource(Res.string.settings_auto_mark_readings_help),
    )
}

/** The voice and when it speaks. */
@Composable
internal fun PronunciationFolder(
    system: SystemSettings,
    offersComputerVoice: Boolean,
    s: Settings,
    vm: SettingsViewModel,
) {
    ChoiceRow(
        stringResource(Res.string.settings_autoplay),
        s.autoplay,
        Autoplay.entries,
        { autoplayLabel(it) },
        help = stringResource(Res.string.settings_autoplay_help),
    ) { a -> vm.update { it.copy(autoplay = a) } }
    if (offersComputerVoice) {
        ChoiceRow(
            stringResource(Res.string.settings_voice_source),
            s.computerVoice,
            listOf(false, true),
            { stringResource(if (it) Res.string.voice_computer else Res.string.voice_siwis) },
            help = stringResource(Res.string.settings_voice_source_help),
        ) { v -> vm.update { it.copy(computerVoice = v) } }
    }
    ChoiceRow(
        stringResource(Res.string.settings_voice),
        s.voiceAccent,
        VoiceAccent.entries,
        { voiceLabel(it, s.region) },
    ) { a -> vm.update { it.copy(voiceAccent = a) } }
    val french = interfaceLocale().language == "fr"
    SliderRow(
        stringResource(Res.string.settings_speech_rate),
        s.speechRate,
        0.5f..1.5f,
        9,
        { speedLabel(it, french) },
        stringResource(Res.string.settings_speech_rate_help),
    ) { v ->
        vm.update { it.copy(speechRate = (v * 10).roundToInt() / 10f) }
    }
    SliderRow(
        stringResource(Res.string.settings_text_rate),
        s.textSpeed,
        TextSpeeds.ALL.first()..TextSpeeds.ALL.last(),
        TextSpeeds.ALL.size - 2,
        { speedLabel(it, french) },
        stringResource(
            when {
                s.textRate != null -> Res.string.settings_text_rate_help
                s.slowerAtFirst -> Res.string.settings_text_rate_level
                else -> Res.string.settings_text_rate_words
            },
        ),
    ) { v ->
        vm.update { it.copy(textRate = TextSpeeds.nearest(v)) }
    }
    ActionRow(stringResource(Res.string.settings_test_voice)) { vm.testVoice() }
    if (system.hasSpeechSettings) {
        // A computer has no engine to choose.
        val (title, help) = if (pointsWithMouse()) Res.string.settings_add_voice to system.voiceSteps else Res.string.settings_tts_system to Res.string.settings_tts_system_help
        ActionRow(stringResource(title), stringResource(help)) {
            if (!system.openSpeechSettings()) vm.showMessage(SettingsMessage.VoiceUnavailable)
        }
    }
    SwitchRow(
        stringResource(Res.string.settings_sounds),
        s.soundEffects,
        { v ->
            vm.update { it.copy(soundEffects = v) }
            if (v) vm.previewSound(s.soundVolume)
        },
        stringResource(pointerWording(Res.string.settings_sounds_help)),
    )
    if (s.soundEffects) {
        SliderRow(stringResource(Res.string.settings_sound_volume), s.soundVolume, 0.1f..1f, 8, { percent(it.toDouble()) }) { v ->
            val volume = (v * 10).roundToInt() / 10f
            vm.update { it.copy(soundVolume = volume) }
            vm.previewSound(volume)
        }
        ActionRow(stringResource(Res.string.settings_test_sound)) { vm.previewSound(s.soundVolume) }
    }
}
