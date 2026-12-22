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

package app.ouilearn.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.withIdiomsMerged
import app.ouilearn.core.routine.Routine
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/**
 * The learner's settings, in a DataStore of preferences. The store is handed in, so this class
 * needs nothing from Android: on Android it is [settingsStore], elsewhere a file the platform picks.
 */
class SettingsRepository(private val store: DataStore<Preferences>, private val saver: Saver = Saver.Once) {

    // Every read and write goes through Settings.sanitized, so a value from an older version, a
    // damaged file or a slider bug can't reach the scheduler or the layout out of range.
    val settings: Flow<Settings> = store.data.map(::read)

    suspend fun current(): Settings = settings.first()

    /**
     * Saves a choice the learner made. It finishes even when the screen that asked for it closes, so a
     * change made just before leaving sticks, and one that can't be saved is kept and tried again.
     */
    suspend fun update(transform: (Settings) -> Settings) = saver.save { edit(transform) }

    /**
     * Saves what the app notes for itself, such as the decks it installed. It fails at once when it
     * can't be saved: the step it belongs to runs again later, and must not keep the app waiting.
     */
    suspend fun record(transform: (Settings) -> Settings) = withContext(NonCancellable) { edit(transform) }

    private suspend fun edit(transform: (Settings) -> Settings) {
        store.edit { prefs -> write(prefs, transform(read(prefs)).sanitized()) }
    }

    suspend fun export(): Map<String, String> =
        store.data.first().asMap()
            // Deck versions and the backup folder belong to this device, not to the learner. A retired
            // key is only dropped from the store on the next write, so it is left out here too.
            .filterKeys { it.name !in DEVICE_ONLY && it.name !in RETIRED }
            .mapKeys { it.key.name }
            .mapValues { (_, value) -> if (value is Set<*>) value.joinToString(",") else value.toString() }

    suspend fun import(values: Map<String, String>) {
        val defaults = Settings()
        val imported = Settings(
            onboarded = true,
            tutorialSeen = true,
            region = values.enum(Keys.region.name, defaults.region),
            showOtherRegion = values.bool(Keys.showOtherRegion.name, defaults.showOtherRegion),
            studyOtherRegion = values.bool(Keys.studyOtherRegion.name, defaults.studyOtherRegion),
            directions = values.enum(Keys.directions.name, defaults.directions),
            staggerDirections = values.bool(Keys.staggerDirections.name, defaults.staggerDirections),
            answerMode = values.enum(Keys.answerMode.name, defaults.answerMode),
            strictAccents = values.bool(Keys.strictAccents.name, defaults.strictAccents),
            strictAccentsSearch = values.bool(Keys.strictAccentsSearch.name, defaults.strictAccentsSearch),
            newPerDay = values.int(Keys.newPerDay.name, defaults.newPerDay),
            maxReviewsPerDay = values.int(Keys.maxReviews.name, defaults.maxReviewsPerDay),
            dailyGoal = values.int(Keys.dailyGoal.name, defaults.dailyGoal),
            desiredRetention = values[Keys.retention.name]?.toFloatOrNull() ?: defaults.desiredRetention,
            levels = values.enumSet(Keys.levels.name, defaults.levels),
            startLevel = values.enum(Keys.startLevel.name, defaults.startLevel),
            types = values.enumSet(Keys.types.name, defaults.types).withIdiomsMerged(),
            newCardOrder = values.enum(Keys.newCardOrder.name, defaults.newCardOrder),
            phraseEvery = values.int(Keys.phraseEvery.name, defaults.phraseEvery),
            reviewMastered = values.bool(Keys.reviewMastered.name, defaults.reviewMastered),
            mixEasierWords = values.bool(Keys.mixEasierWords.name, defaults.mixEasierWords),
            easierPerDay = values.int(Keys.easierPerDay.name, defaults.easierPerDay),
            studyDayIntervals = values.bool(Keys.studyDayIntervals.name, defaults.studyDayIntervals),
            pauseNewWhenBehind = values.bool(Keys.pauseNewWhenBehind.name, defaults.pauseNewWhenBehind),
            lessonRewards = values.bool(Keys.lessonRewards.name, defaults.lessonRewards),
            autoMarkReadings = values.bool(Keys.autoMarkReadings.name, defaults.autoMarkReadings),
            reportButtons = values.bool(Keys.reportButtons.name, defaults.reportButtons),
            wideLayout = values.bool(Keys.wideLayout.name, defaults.wideLayout),
            railSide = values.enum(Keys.railSide.name, defaults.railSide),
            hideTabsOnScroll = values.bool(Keys.hideTabsOnScroll.name, defaults.hideTabsOnScroll),
            keyHints = values.bool(Keys.keyHints.name, defaults.keyHints),
            tabsFollowTextSize = values.bool(Keys.tabsFollowTextSize.name, defaults.tabsFollowTextSize),
            studyOverviewFolded = values.bool(Keys.studyOverviewFolded.name, defaults.studyOverviewFolded),
            topicPracticeCounts = values.bool(Keys.topicPracticeCounts.name, defaults.topicPracticeCounts),
            genderAdvancedExceptions = values[Keys.genderAdvancedExceptions.name]?.toBooleanStrictOrNull(),
            lessonTranslations = values.bool(Keys.lessonTranslations.name, defaults.lessonTranslations),
            lessonTypedGaps = values.bool(Keys.lessonTypedGaps.name, defaults.lessonTypedGaps),
            lessonCards = values.bool(Keys.lessonCards.name, defaults.lessonCards),
            showArticles = values.bool(Keys.showArticles.name, defaults.showArticles),
            // A backup from before this setting is from someone who studied without it.
            genderWhenTyping = values.bool(Keys.genderWhenTyping.name, false),
            listeningCards = values.bool(Keys.listeningCards.name, defaults.listeningCards),
            markHardWords = values.bool(Keys.markHardWords.name, defaults.markHardWords),
            firstTopics = values.set(Keys.firstTopics.name) ?: defaults.firstTopics,
            declinedOffers = values.set(Keys.declinedOffers.name) ?: defaults.declinedOffers,
            autoplay = values.enum(Keys.autoplay.name, defaults.autoplay),
            voiceAccent = values.enum(Keys.voiceAccent.name, defaults.voiceAccent),
            speechRate = values[Keys.speechRate.name]?.toFloatOrNull() ?: defaults.speechRate,
            showExamples = values.bool(Keys.showExamples.name, defaults.showExamples),
            showRegister = values.bool(Keys.showRegister.name, defaults.showRegister),
            showIntervals = values.bool(Keys.showIntervals.name, defaults.showIntervals),
            cardTextScale = values[Keys.cardTextScale.name]?.toFloatOrNull() ?: defaults.cardTextScale,
            dayStartHour = values.int(Keys.dayStartHour.name, defaults.dayStartHour),
            theme = values.enum(Keys.theme.name, defaults.theme),
            dynamicColor = values.bool(Keys.dynamicColor.name, defaults.dynamicColor),
            palette = values.enum(Keys.palette.name, defaults.palette),
            pureBlack = values.bool(Keys.pureBlack.name, defaults.pureBlack),
            highContrast = values.bool(Keys.highContrast.name, defaults.highContrast),
            uiTextScale = values[Keys.uiTextScale.name]?.toFloatOrNull() ?: defaults.uiTextScale,
            cardFont = values.enum(Keys.cardFont.name, defaults.cardFont),
            animations = values.bool(Keys.animations.name, defaults.animations),
            animationSpeed = values.enum(Keys.animationSpeed.name, defaults.animationSpeed),
            celebrations = values.bool(Keys.celebrations.name, defaults.celebrations),
            haptics = values.bool(Keys.haptics.name, defaults.haptics),
            soundEffects = values.bool(Keys.soundEffects.name, defaults.soundEffects),
            soundVolume = values[Keys.soundVolume.name]?.toFloatOrNull() ?: defaults.soundVolume,
            swipeGestures = values.bool(Keys.swipeGestures.name, defaults.swipeGestures),
            keepScreenOn = values.bool(Keys.keepScreenOn.name, defaults.keepScreenOn),
            compressBackups = values.bool(Keys.compressBackups.name, defaults.compressBackups),
            remindersEnabled = values.bool(Keys.remindersEnabled.name, defaults.remindersEnabled),
            reminderMinutes = values.int(Keys.reminderMinutes.name, defaults.reminderMinutes),
            reminderTimes = values.set(Keys.reminderTimes.name)
                ?.mapNotNull { it.toIntOrNull() }
                ?.distinct()
                ?.sorted()
                ?.ifEmpty { null }
                ?: listOf(values.int(Keys.reminderMinutes.name, defaults.reminderMinutes)),
            decks = values[Keys.decks.name]?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }?.toSet()?.ifEmpty { null } ?: defaults.decks,
            topics = values.set(Keys.topics.name) ?: defaults.topics,
            routine = values[Keys.routine.name]?.let(Routine::decode) ?: defaults.routine,
        )
        update {
            imported.sanitized().copy(
                deckVersions = it.deckVersions,
                autoBackup = it.autoBackup,
                autoBackupFolder = it.autoBackupFolder,
                lastAutoBackup = it.lastAutoBackup,
            )
        }
    }

    /** Back to a fresh install: setup runs again. Deck versions stay, since the decks are still installed. */
    suspend fun reset() {
        update { Settings(deckVersions = it.deckVersions) }
    }

    private fun read(p: Preferences): Settings {
        val d = Settings()
        return Settings(
            onboarded = p[Keys.onboarded] ?: d.onboarded,
            tutorialSeen = p[Keys.tutorialSeen] ?: d.tutorialSeen,
            region = p[Keys.region].toEnum(d.region),
            showOtherRegion = p[Keys.showOtherRegion] ?: d.showOtherRegion,
            studyOtherRegion = p[Keys.studyOtherRegion] ?: d.studyOtherRegion,
            directions = p[Keys.directions].toEnum(d.directions),
            staggerDirections = p[Keys.staggerDirections] ?: d.staggerDirections,
            answerMode = p[Keys.answerMode].toEnum(d.answerMode),
            strictAccents = p[Keys.strictAccents] ?: d.strictAccents,
            strictAccentsSearch = p[Keys.strictAccentsSearch] ?: d.strictAccentsSearch,
            newPerDay = p[Keys.newPerDay] ?: d.newPerDay,
            maxReviewsPerDay = p[Keys.maxReviews] ?: d.maxReviewsPerDay,
            dailyGoal = p[Keys.dailyGoal] ?: d.dailyGoal,
            desiredRetention = p[Keys.retention] ?: d.desiredRetention,
            startLevel = p[Keys.startLevel].toEnum(d.startLevel),
            levels = p[Keys.levels]?.mapNotNull { it.toEnumOrNull<Level>() }?.toSet()?.ifEmpty { null } ?: d.levels,
            types = (p[Keys.types]?.mapNotNull { it.toEnumOrNull<EntryType>() }?.toSet()?.ifEmpty { null } ?: d.types).withIdiomsMerged(),
            newCardOrder = p[Keys.newCardOrder].toEnum(d.newCardOrder),
            phraseEvery = p[Keys.phraseEvery] ?: d.phraseEvery,
            reviewMastered = p[Keys.reviewMastered] ?: d.reviewMastered,
            mixEasierWords = p[Keys.mixEasierWords] ?: d.mixEasierWords,
            easierPerDay = p[Keys.easierPerDay] ?: d.easierPerDay,
            studyDayIntervals = p[Keys.studyDayIntervals] ?: d.studyDayIntervals,
            pauseNewWhenBehind = p[Keys.pauseNewWhenBehind] ?: d.pauseNewWhenBehind,
            lessonRewards = p[Keys.lessonRewards] ?: d.lessonRewards,
            autoMarkReadings = p[Keys.autoMarkReadings] ?: d.autoMarkReadings,
            reportButtons = p[Keys.reportButtons] ?: d.reportButtons,
            wideLayout = p[Keys.wideLayout] ?: d.wideLayout,
            railSide = p[Keys.railSide].toEnum(d.railSide),
            hideTabsOnScroll = p[Keys.hideTabsOnScroll] ?: d.hideTabsOnScroll,
            keyHints = p[Keys.keyHints] ?: d.keyHints,
            tabsFollowTextSize = p[Keys.tabsFollowTextSize] ?: d.tabsFollowTextSize,
            studyOverviewFolded = p[Keys.studyOverviewFolded] ?: d.studyOverviewFolded,
            topicPracticeCounts = p[Keys.topicPracticeCounts] ?: d.topicPracticeCounts,
            genderAdvancedExceptions = p[Keys.genderAdvancedExceptions],
            lessonTranslations = p[Keys.lessonTranslations] ?: d.lessonTranslations,
            lessonTypedGaps = p[Keys.lessonTypedGaps] ?: d.lessonTypedGaps,
            lessonCards = p[Keys.lessonCards] ?: d.lessonCards,
            showArticles = p[Keys.showArticles] ?: d.showArticles,
            // On for a new learner; someone who finished setup before it existed keeps typing as before.
            genderWhenTyping = p[Keys.genderWhenTyping] ?: (p[Keys.onboarded] != true),
            listeningCards = p[Keys.listeningCards] ?: d.listeningCards,
            markHardWords = p[Keys.markHardWords] ?: d.markHardWords,
            firstTopics = p[Keys.firstTopics] ?: d.firstTopics,
            declinedOffers = p[Keys.declinedOffers] ?: d.declinedOffers,
            autoplay = p[Keys.autoplay].toEnum(d.autoplay),
            voiceAccent = p[Keys.voiceAccent].toEnum(d.voiceAccent),
            speechRate = p[Keys.speechRate] ?: d.speechRate,
            showExamples = p[Keys.showExamples] ?: d.showExamples,
            showRegister = p[Keys.showRegister] ?: d.showRegister,
            showIntervals = p[Keys.showIntervals] ?: d.showIntervals,
            cardTextScale = p[Keys.cardTextScale] ?: d.cardTextScale,
            dayStartHour = p[Keys.dayStartHour] ?: d.dayStartHour,
            theme = p[Keys.theme].toEnum(d.theme),
            dynamicColor = p[Keys.dynamicColor] ?: d.dynamicColor,
            palette = p[Keys.palette].toEnum(d.palette),
            pureBlack = p[Keys.pureBlack] ?: d.pureBlack,
            highContrast = p[Keys.highContrast] ?: d.highContrast,
            uiTextScale = p[Keys.uiTextScale] ?: d.uiTextScale,
            cardFont = p[Keys.cardFont].toEnum(d.cardFont),
            animations = p[Keys.animations] ?: d.animations,
            animationSpeed = p[Keys.animationSpeed].toEnum(d.animationSpeed),
            celebrations = p[Keys.celebrations] ?: d.celebrations,
            haptics = p[Keys.haptics] ?: d.haptics,
            soundEffects = p[Keys.soundEffects] ?: d.soundEffects,
            soundVolume = p[Keys.soundVolume] ?: d.soundVolume,
            swipeGestures = p[Keys.swipeGestures] ?: d.swipeGestures,
            keepScreenOn = p[Keys.keepScreenOn] ?: d.keepScreenOn,
            remindersEnabled = p[Keys.remindersEnabled] ?: d.remindersEnabled,
            autoBackup = p[Keys.autoBackup] ?: d.autoBackup,
            autoBackupFolder = p[Keys.autoBackupFolder] ?: d.autoBackupFolder,
            lastAutoBackup = p[Keys.lastAutoBackup] ?: d.lastAutoBackup,
            compressBackups = p[Keys.compressBackups] ?: d.compressBackups,
            reminderMinutes = p[Keys.reminderMinutes] ?: d.reminderMinutes,
            reminderTimes = p[Keys.reminderTimes]
                ?.mapNotNull { it.toIntOrNull()?.coerceIn(0, 24 * 60 - 1) }
                ?.distinct()
                ?.sorted()
                ?.take(5)
                ?.ifEmpty { null }
                ?: listOf((p[Keys.reminderMinutes] ?: d.reminderMinutes).coerceIn(0, 24 * 60 - 1)),
            decks = p[Keys.decks]?.ifEmpty { null } ?: d.decks,
            routine = p[Keys.routine]?.let(Routine::decode) ?: d.routine,
            topics = p[Keys.topics] ?: d.topics,
            deckVersions = p[Keys.deckVersions]?.split(';')?.mapNotNull { part ->
                val (id, v) = part.split('=').takeIf { it.size == 2 } ?: return@mapNotNull null
                v.toIntOrNull()?.let { id to it }
            }?.toMap() ?: d.deckVersions,
        ).sanitized()
    }

    private fun write(p: MutablePreferences, s: Settings) {
        p[Keys.onboarded] = s.onboarded
        p[Keys.region] = s.region.name
        p[Keys.showOtherRegion] = s.showOtherRegion
        p[Keys.studyOtherRegion] = s.studyOtherRegion
        p[Keys.directions] = s.directions.name
        p[Keys.staggerDirections] = s.staggerDirections
        p[Keys.answerMode] = s.answerMode.name
        p[Keys.strictAccents] = s.strictAccents
        p[Keys.strictAccentsSearch] = s.strictAccentsSearch
        p[Keys.newPerDay] = s.newPerDay
        p[Keys.maxReviews] = s.maxReviewsPerDay
        p[Keys.dailyGoal] = s.dailyGoal
        p[Keys.retention] = s.desiredRetention
        p[Keys.levels] = s.levels.map { it.name }.toSet()
        p[Keys.startLevel] = s.startLevel.name
        p[Keys.types] = s.types.map { it.name }.toSet()
        p[Keys.newCardOrder] = s.newCardOrder.name
        p[Keys.phraseEvery] = s.phraseEvery
        p[Keys.reviewMastered] = s.reviewMastered
        p[Keys.mixEasierWords] = s.mixEasierWords
        p[Keys.easierPerDay] = s.easierPerDay
        p[Keys.studyDayIntervals] = s.studyDayIntervals
        p[Keys.pauseNewWhenBehind] = s.pauseNewWhenBehind
        p[Keys.lessonRewards] = s.lessonRewards
        p[Keys.autoMarkReadings] = s.autoMarkReadings
        p[Keys.reportButtons] = s.reportButtons
        p[Keys.wideLayout] = s.wideLayout
        p[Keys.railSide] = s.railSide.name
        p[Keys.hideTabsOnScroll] = s.hideTabsOnScroll
        p[Keys.keyHints] = s.keyHints
        p[Keys.tabsFollowTextSize] = s.tabsFollowTextSize
        p[Keys.studyOverviewFolded] = s.studyOverviewFolded
        p[Keys.topicPracticeCounts] = s.topicPracticeCounts
        // Unset follows the level, so it is only stored once the learner picks.
        val advanced = s.genderAdvancedExceptions
        if (advanced == null) p.remove(Keys.genderAdvancedExceptions) else p[Keys.genderAdvancedExceptions] = advanced
        p[Keys.lessonTranslations] = s.lessonTranslations
        p[Keys.lessonTypedGaps] = s.lessonTypedGaps
        p[Keys.lessonCards] = s.lessonCards
        p[Keys.showArticles] = s.showArticles
        p[Keys.genderWhenTyping] = s.genderWhenTyping
        p[Keys.listeningCards] = s.listeningCards
        p[Keys.markHardWords] = s.markHardWords
        p[Keys.firstTopics] = s.firstTopics
        p[Keys.declinedOffers] = s.declinedOffers
        p[Keys.autoplay] = s.autoplay.name
        p[Keys.voiceAccent] = s.voiceAccent.name
        p[Keys.speechRate] = s.speechRate
        p[Keys.showExamples] = s.showExamples
        p[Keys.showRegister] = s.showRegister
        p[Keys.showIntervals] = s.showIntervals
        p[Keys.cardTextScale] = s.cardTextScale
        p[Keys.dayStartHour] = s.dayStartHour
        p[Keys.theme] = s.theme.name
        p[Keys.dynamicColor] = s.dynamicColor
        p[Keys.palette] = s.palette.name
        p[Keys.tutorialSeen] = s.tutorialSeen
        p[Keys.pureBlack] = s.pureBlack
        p[Keys.highContrast] = s.highContrast
        p[Keys.uiTextScale] = s.uiTextScale
        p[Keys.cardFont] = s.cardFont.name
        p[Keys.animations] = s.animations
        p[Keys.animationSpeed] = s.animationSpeed.name
        p[Keys.celebrations] = s.celebrations
        p[Keys.haptics] = s.haptics
        p[Keys.soundEffects] = s.soundEffects
        p[Keys.soundVolume] = s.soundVolume
        p[Keys.swipeGestures] = s.swipeGestures
        // Settings that no longer exist leave the store, so backups stop carrying them.
        RETIRED.forEach { p.remove(booleanPreferencesKey(it)) }
        p[Keys.keepScreenOn] = s.keepScreenOn
        p[Keys.remindersEnabled] = s.remindersEnabled
        p[Keys.autoBackup] = s.autoBackup
        p[Keys.autoBackupFolder] = s.autoBackupFolder
        p[Keys.lastAutoBackup] = s.lastAutoBackup
        p[Keys.compressBackups] = s.compressBackups
        val cleanTimes = s.reminderTimes
            .map { it.coerceIn(0, 24 * 60 - 1) }
            .distinct()
            .sorted()
            .take(5)
            .ifEmpty { listOf(s.reminderMinutes.coerceIn(0, 24 * 60 - 1)) }
        p[Keys.reminderMinutes] = cleanTimes.first()
        p[Keys.reminderTimes] = cleanTimes.map { it.toString() }.toSet()
        p[Keys.decks] = s.decks
        p[Keys.topics] = s.topics
        p[Keys.routine] = s.routine.encode()
        p[Keys.deckVersions] = s.deckVersions.entries.joinToString(";") { "${it.key}=${it.value}" }
    }

    private val DEVICE_ONLY = setOf("deck_versions", "auto_backup", "auto_backup_folder", "last_auto_backup")

    companion object {
        /**
         * Keys of settings that were taken out. Old backups may still hold them, so a key here is never
         * used again for something else (docs/DATA.md). advanced_settings: the "Show advanced settings"
         * switch, before 0.4.0 showed every setting.
         */
        val RETIRED = setOf("advanced_settings")
    }

    private object Keys {
        val onboarded = booleanPreferencesKey("onboarded")
        val region = stringPreferencesKey("region")
        val showOtherRegion = booleanPreferencesKey("show_other_region")
        val studyOtherRegion = booleanPreferencesKey("study_other_region")
        val directions = stringPreferencesKey("directions")
        val staggerDirections = booleanPreferencesKey("stagger_directions")
        val answerMode = stringPreferencesKey("answer_mode")
        val strictAccents = booleanPreferencesKey("strict_accents")
        val strictAccentsSearch = booleanPreferencesKey("strict_accents_search")
        val newPerDay = intPreferencesKey("new_per_day")
        val maxReviews = intPreferencesKey("max_reviews")
        val dailyGoal = intPreferencesKey("daily_goal")
        val retention = floatPreferencesKey("retention")
        val levels = stringSetPreferencesKey("levels")
        val startLevel = stringPreferencesKey("start_level")
        val types = stringSetPreferencesKey("types")
        val newCardOrder = stringPreferencesKey("new_card_order")
        val phraseEvery = intPreferencesKey("phrase_every")
        val reviewMastered = booleanPreferencesKey("review_mastered")
        val mixEasierWords = booleanPreferencesKey("mix_easier_words")
        val easierPerDay = intPreferencesKey("easier_per_day")
        val studyDayIntervals = booleanPreferencesKey("study_day_intervals")
        val pauseNewWhenBehind = booleanPreferencesKey("pause_new_when_behind")
        val lessonRewards = booleanPreferencesKey("lesson_rewards")
        val autoMarkReadings = booleanPreferencesKey("auto_mark_readings")
        val reportButtons = booleanPreferencesKey("report_buttons")
        val wideLayout = booleanPreferencesKey("wide_layout")
        val railSide = stringPreferencesKey("rail_side")
        val hideTabsOnScroll = booleanPreferencesKey("hide_tabs_on_scroll")
        val keyHints = booleanPreferencesKey("key_hints")
        val tabsFollowTextSize = booleanPreferencesKey("tabs_follow_text_size")
        val studyOverviewFolded = booleanPreferencesKey("study_overview_folded")
        val topicPracticeCounts = booleanPreferencesKey("topic_practice_counts")
        val genderAdvancedExceptions = booleanPreferencesKey("gender_advanced_exceptions")
        val lessonTranslations = booleanPreferencesKey("lesson_translations")
        val lessonTypedGaps = booleanPreferencesKey("lesson_typed_gaps")
        val lessonCards = booleanPreferencesKey("lesson_cards")
        val showArticles = booleanPreferencesKey("show_articles")
        val genderWhenTyping = booleanPreferencesKey("gender_when_typing")
        val listeningCards = booleanPreferencesKey("listening_cards")
        val markHardWords = booleanPreferencesKey("mark_hard_words")
        val firstTopics = stringSetPreferencesKey("first_topics")
        val declinedOffers = stringSetPreferencesKey("declined_offers")
        val autoplay = stringPreferencesKey("autoplay")
        val voiceAccent = stringPreferencesKey("voice_accent")
        val speechRate = floatPreferencesKey("speech_rate")
        val showExamples = booleanPreferencesKey("show_examples")
        val showRegister = booleanPreferencesKey("show_register")
        val showIntervals = booleanPreferencesKey("show_intervals")
        val cardTextScale = floatPreferencesKey("card_text_scale")
        val dayStartHour = intPreferencesKey("day_start_hour")
        val theme = stringPreferencesKey("theme")
        val dynamicColor = booleanPreferencesKey("dynamic_color")
        val palette = stringPreferencesKey("palette")
        val tutorialSeen = booleanPreferencesKey("tutorial_seen")
        val pureBlack = booleanPreferencesKey("pure_black")
        val highContrast = booleanPreferencesKey("high_contrast")
        val uiTextScale = floatPreferencesKey("ui_text_scale")
        val cardFont = stringPreferencesKey("card_font")
        val animations = booleanPreferencesKey("animations")
        val animationSpeed = stringPreferencesKey("animation_speed")
        val celebrations = booleanPreferencesKey("celebrations")
        val haptics = booleanPreferencesKey("haptics")
        val soundEffects = booleanPreferencesKey("sound_effects")
        val soundVolume = floatPreferencesKey("sound_volume")
        val swipeGestures = booleanPreferencesKey("swipe_gestures")
        val keepScreenOn = booleanPreferencesKey("keep_screen_on")
        val remindersEnabled = booleanPreferencesKey("reminders")
        val autoBackup = booleanPreferencesKey("auto_backup")
        val autoBackupFolder = stringPreferencesKey("auto_backup_folder")
        val lastAutoBackup = longPreferencesKey("last_auto_backup")
        val compressBackups = booleanPreferencesKey("compress_backups")
        val reminderMinutes = intPreferencesKey("reminder_minutes")
        val reminderTimes = stringSetPreferencesKey("reminder_times")
        val decks = stringSetPreferencesKey("decks")
        val topics = stringSetPreferencesKey("topics")
        val deckVersions = stringPreferencesKey("deck_versions")
        val routine = stringPreferencesKey("routine")
    }
}

private inline fun <reified E : Enum<E>> String?.toEnum(default: E): E = this?.toEnumOrNull<E>() ?: default

private inline fun <reified E : Enum<E>> String.toEnumOrNull(): E? = enumValues<E>().firstOrNull { it.name == this }

private inline fun <reified E : Enum<E>> Map<String, String>.enum(key: String, default: E): E = this[key].toEnum(default)

private inline fun <reified E : Enum<E>> Map<String, String>.enumSet(key: String, default: Set<E>): Set<E> =
    this[key]?.split(',')?.mapNotNull { it.trim().toEnumOrNull<E>() }?.toSet()?.ifEmpty { null } ?: default

private fun Map<String, String>.bool(key: String, default: Boolean) = this[key]?.toBooleanStrictOrNull() ?: default

/** A set stored as text separated by commas, or null when the backup doesn't have it. */
private fun Map<String, String>.set(key: String): Set<String>? =
    this[key]?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }?.toSet()

private fun Map<String, String>.int(key: String, default: Int) = this[key]?.toIntOrNull() ?: default
