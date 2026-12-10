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

package app.ouilearn.data

import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.progress.IdChanges
import app.ouilearn.data.db.Direction

enum class StudyDirections(val directions: List<Direction>) {
    Both(listOf(Direction.Recognition, Direction.Production)),
    FrenchToEnglish(listOf(Direction.Recognition)),
    EnglishToFrench(listOf(Direction.Production)),
}

enum class AnswerMode { Flip, Type }

enum class Autoplay { Never, WhenShown, AfterReveal }

enum class VoiceAccent { FollowRegion, France, Quebec }

enum class ThemeMode { System, Light, Dark }

enum class NewCardOrder { ByLevel, Random }

enum class CardFont { Serif, Sans }

enum class AnimationSpeed(val factor: Float) { Quick(0.6f), Normal(1f), Relaxed(1.5f) }

/** The app's colours when wallpaper colours are off or not available. Stored by name, so never rename one. */
enum class Palette { Classic, Lavender, Maple, Riviera, Pistachio, Raspberry, CafeAuLait, Sunflower, Tricolore }

data class Settings(
    val onboarded: Boolean = false,
    val tutorialSeen: Boolean = false,
    val region: Region = Region.France,
    val showOtherRegion: Boolean = true,
    val studyOtherRegion: Boolean = false,
    val directions: StudyDirections = StudyDirections.Both,
    val staggerDirections: Boolean = true,
    val answerMode: AnswerMode = AnswerMode.Flip,
    val strictAccents: Boolean = false,
    val newPerDay: Int = 15,
    val maxReviewsPerDay: Int = 200,
    val dailyGoal: Int = 30,
    val desiredRetention: Float = 0.9f,
    val levels: Set<Level> = Level.entries.toSet(),
    val startLevel: Level = Level.A1,
    val types: Set<EntryType> = EntryType.entries.toSet(),
    val newCardOrder: NewCardOrder = NewCardOrder.ByLevel,
    val reviewMastered: Boolean = true,
    /** Let a few unsorted easier words take some of each day's new-card slots. */
    val mixEasierWords: Boolean = false,
    val easierPerDay: Int = 5,
    /** Stars, points and a celebration in lessons. On by default; can be turned off in Settings or on Lessons. */
    val lessonRewards: Boolean = true,
    /** A dashed underline under words at or above the learner's level, in lessons, reading and situations. */
    val markHardWords: Boolean = true,
    /** Focused topics whose words come before any other new card until they have all been started. Always among [topics]. */
    val firstTopics: Set<String> = emptySet(),
    val autoplay: Autoplay = Autoplay.WhenShown,
    val voiceAccent: VoiceAccent = VoiceAccent.FollowRegion,
    val speechRate: Float = 1.0f,
    val showExamples: Boolean = true,
    val showRegister: Boolean = true,
    val showIntervals: Boolean = true,
    val cardTextScale: Float = 1.0f,
    val dayStartHour: Int = 4,
    val theme: ThemeMode = ThemeMode.System,
    val dynamicColor: Boolean = true,
    /** Used when [dynamicColor] is off, or on Android 11 and older, which have no wallpaper colours. */
    val palette: Palette = Palette.Classic,
    val pureBlack: Boolean = false,
    val highContrast: Boolean = false,
    val uiTextScale: Float = 1.0f,
    val cardFont: CardFont = CardFont.Serif,
    val animations: Boolean = true,
    val animationSpeed: AnimationSpeed = AnimationSpeed.Normal,
    /** Confetti for the daily goal, a new best streak and a lesson finished with stars. */
    val celebrations: Boolean = true,
    val haptics: Boolean = true,
    val soundEffects: Boolean = false,
    /** How loud the sound effects are, from 0.1 to 1. */
    val soundVolume: Float = 0.7f,
    /** Swiping sideways changes tabs, leaves a screen, or moves on to the next question. */
    val swipeGestures: Boolean = true,
    val keepScreenOn: Boolean = false,
    val remindersEnabled: Boolean = false,
    /** Daily backup into [autoBackupFolder], a folder the learner picked (a document tree URI). */
    val autoBackup: Boolean = false,
    val autoBackupFolder: String = "",
    val lastAutoBackup: Long = 0L,
    val reminderMinutes: Int = 19 * 60,
    val reminderTimes: List<Int> = listOf(reminderMinutes),
    val decks: Set<String> = setOf("core", "frequency"),
    val topics: Set<String> = emptySet(),
    val deckVersions: Map<String, Int> = emptyMap(),
) {
    val decksToStudy: List<String>
        get() = (decks + DeckRepository.CUSTOM_DECK + DeckRepository.TOPICS_DECK).toList()

    val regionsToStudy: List<Region>
        get() = if (studyOtherRegion) Region.entries else listOf(Region.All, region)

    /** Sets one or more daily reminder times (minutes from midnight), keeping [reminderMinutes] in sync. */
    fun withReminderTimes(times: List<Int>): Settings {
        val clean = times.map { it.coerceIn(0, 24 * 60 - 1) }.distinct().sorted().take(5)
            .ifEmpty { listOf(reminderMinutes.coerceIn(0, 24 * 60 - 1)) }
        return copy(reminderTimes = clean, reminderMinutes = clean.first())
    }

    /**
     * The same settings with focused topics and chosen decks under their current IDs, for topics and
     * decks renamed in `deck/ids.json`. A renamed deck is installed again under its new ID.
     */
    fun withCurrentIds(changes: IdChanges): Settings = copy(
        decks = decks.mapTo(LinkedHashSet()) { changes.decks.current(it) },
        topics = topics.mapTo(LinkedHashSet()) { changes.topics.current(it) },
        firstTopics = firstTopics.mapTo(LinkedHashSet()) { changes.topics.current(it) },
        deckVersions = deckVersions.filterKeys { !changes.decks.isOld(it) },
    )

    /**
     * The same settings with every number in a range the app can work with. A damaged or hand-edited
     * backup could otherwise hold a day that starts at 30 o'clock, or text scaled ten times.
     */
    fun sanitized(): Settings {
        val d = Settings()
        fun Float.clamp(min: Float, max: Float, fallback: Float) = if (isNaN()) fallback else coerceIn(min, max)
        val fallbackMinutes = reminderMinutes.coerceIn(0, 24 * 60 - 1)
        val cleanTimes = reminderTimes.map { it.coerceIn(0, 24 * 60 - 1) }.distinct().sorted().take(5)
            .ifEmpty { listOf(fallbackMinutes) }
        return copy(
            newPerDay = newPerDay.coerceIn(0, 1_000),
            maxReviewsPerDay = maxReviewsPerDay.coerceIn(0, 10_000),
            dailyGoal = dailyGoal.coerceIn(1, 10_000),
            desiredRetention = desiredRetention.clamp(0.7f, 0.99f, d.desiredRetention),
            easierPerDay = easierPerDay.coerceIn(0, 100),
            speechRate = speechRate.clamp(0.5f, 1.5f, d.speechRate),
            soundVolume = soundVolume.clamp(0.1f, 1f, d.soundVolume),
            cardTextScale = cardTextScale.clamp(0.8f, 1.5f, d.cardTextScale),
            uiTextScale = uiTextScale.clamp(0.85f, 1.4f, d.uiTextScale),
            dayStartHour = dayStartHour.coerceIn(0, 23),
            reminderMinutes = cleanTimes.first(),
            reminderTimes = cleanTimes,
            // A topic can only come first while it is focused.
            firstTopics = firstTopics.intersect(topics),
        )
    }
}
