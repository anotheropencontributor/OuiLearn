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

import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.withIdiomsMerged
import app.ouilearn.core.routine.Routine

/**
 * How one field of [Settings] is kept: under [key] in the store, and under the same name as text in a
 * backup. The name is in every learner's store and backups, so it is never changed or used again for
 * something else (docs/DATA.md).
 *
 * [get] gives null for a field that is unset, which leaves the store without it. [set] returns the
 * settings unchanged for a value this version doesn't know.
 */
internal class StoredSetting<T : Any>(
    private val key: Preferences.Key<T>,
    private val parse: (String) -> T?,
    private val get: Settings.() -> T?,
    private val set: Settings.(T) -> Settings,
) {
    val name: String get() = key.name

    fun read(from: Preferences, into: Settings): Settings = put(from[key], into)

    fun read(backup: Map<String, String>, into: Settings): Settings = put(backup[name]?.let(parse), into)

    fun carry(from: Settings, into: Settings): Settings = put(from.get(), into)

    fun write(from: Settings, into: MutablePreferences) {
        val value = from.get()
        if (value == null) into.remove(key) else into[key] = value
    }

    private fun put(value: T?, into: Settings): Settings = if (value == null) into else into.set(value)
}

/** Every setting that a backup carries. A field of [Settings] is saved, read, and backed up by its line here. */
internal val STORED_SETTINGS: List<StoredSetting<*>> = listOf(
    flag("onboarded", { onboarded }) { copy(onboarded = it) },
    flag("tutorial_seen", { tutorialSeen }) { copy(tutorialSeen = it) },
    choice("region", { region }) { copy(region = it) },
    flag("show_other_region", { showOtherRegion }) { copy(showOtherRegion = it) },
    flag("study_other_region", { studyOtherRegion }) { copy(studyOtherRegion = it) },
    choice("directions", { directions }) { copy(directions = it) },
    flag("stagger_directions", { staggerDirections }) { copy(staggerDirections = it) },
    choice("answer_mode", { answerMode }) { copy(answerMode = it) },
    flag("strict_accents", { strictAccents }) { copy(strictAccents = it) },
    flag("strict_accents_search", { strictAccentsSearch }) { copy(strictAccentsSearch = it) },
    number("new_per_day", { newPerDay }) { copy(newPerDay = it) },
    number("max_reviews", { maxReviewsPerDay }) { copy(maxReviewsPerDay = it) },
    number("daily_goal", { dailyGoal }) { copy(dailyGoal = it) },
    decimal("retention", { desiredRetention }) { copy(desiredRetention = it) },
    choices("levels", { levels }) { copy(levels = it) },
    choice("start_level", { startLevel }) { copy(startLevel = it) },
    choices("types", { types }) { copy(types = it.withIdiomsMerged()) },
    choice("new_card_order", { newCardOrder }) { copy(newCardOrder = it) },
    number("phrase_every", { phraseEvery }) { copy(phraseEvery = it) },
    flag("share_phrases", { sharePhrases }) { copy(sharePhrases = it) },
    flag("review_mastered", { reviewMastered }) { copy(reviewMastered = it) },
    flag("mix_easier_words", { mixEasierWords }) { copy(mixEasierWords = it) },
    number("easier_per_day", { easierPerDay }) { copy(easierPerDay = it) },
    // Unset for someone from before it existed, until they change their pace.
    flag("easier_follows_pace", { easierFollowsPace }) { copy(easierFollowsPace = it) },
    flag("study_day_intervals", { studyDayIntervals }) { copy(studyDayIntervals = it) },
    flag("pause_new_when_behind", { pauseNewWhenBehind }) { copy(pauseNewWhenBehind = it) },
    flag("topic_practice_counts", { topicPracticeCounts }) { copy(topicPracticeCounts = it) },
    // Unset follows the level, so it is only stored once the learner picks.
    flag("gender_advanced_exceptions", { genderAdvancedExceptions }) { copy(genderAdvancedExceptions = it) },
    flag("mix_levels", { mixLevels }) { copy(mixLevels = it) },
    flag("lesson_rewards", { lessonRewards }) { copy(lessonRewards = it) },
    flag("lesson_translations", { lessonTranslations }) { copy(lessonTranslations = it) },
    flag("lesson_typed_gaps", { lessonTypedGaps }) { copy(lessonTypedGaps = it) },
    flag("lesson_cards", { lessonCards }) { copy(lessonCards = it) },
    flag("show_articles", { showArticles }) { copy(showArticles = it) },
    flag("gender_when_typing", { genderWhenTyping }) { copy(genderWhenTyping = it) },
    flag("listening_cards", { listeningCards }) { copy(listeningCards = it) },
    flag("auto_mark_readings", { autoMarkReadings }) { copy(autoMarkReadings = it) },
    flag("report_buttons", { reportButtons }) { copy(reportButtons = it) },
    flag("wide_layout", { wideLayout }) { copy(wideLayout = it) },
    choice("rail_side", { railSide }) { copy(railSide = it) },
    flag("follow_fold", { followFold }) { copy(followFold = it) },
    flag("hide_tabs_on_scroll", { hideTabsOnScroll }) { copy(hideTabsOnScroll = it) },
    flag("small_tabs", { smallTabs }) { copy(smallTabs = it) },
    flag("key_hints", { keyHints }) { copy(keyHints = it) },
    flag("tabs_follow_text_size", { tabsFollowTextSize }) { copy(tabsFollowTextSize = it) },
    flag("study_overview_folded", { studyOverviewFolded }) { copy(studyOverviewFolded = it) },
    StoredSetting(stringPreferencesKey("learn_section"), { it }, { learnSection }) { copy(learnSection = it) },
    flag("culture_open", { cultureOpen }) { copy(cultureOpen = it) },
    flag("mark_hard_words", { markHardWords }) { copy(markHardWords = it) },
    names("first_topics", { firstTopics }) { copy(firstTopics = it) },
    names("declined_offers", { declinedOffers }) { copy(declinedOffers = it) },
    names("finished_levels", { finishedLevels.mapTo(LinkedHashSet()) { it.name } }) { copy(finishedLevels = it.mapNotNullTo(LinkedHashSet()) { name -> enumOrNull<Level>(name) }) },
    choice("autoplay", { autoplay }) { copy(autoplay = it) },
    choice("voice_accent", { voiceAccent }) { copy(voiceAccent = it) },
    decimal("speech_rate", { speechRate }) { copy(speechRate = it) },
    // Unset goes by the level or by speech_rate, so it is only stored once the learner picks.
    StoredSetting(floatPreferencesKey("text_rate"), String::toFloatOrNull, { textRate }) { copy(textRate = it) },
    flag("slower_at_first", { slowerAtFirst }) { copy(slowerAtFirst = it) },
    flag("show_examples", { showExamples }) { copy(showExamples = it) },
    flag("show_register", { showRegister }) { copy(showRegister = it) },
    flag("show_explicit_meanings", { showExplicit }) { copy(showExplicit = it) },
    flag("show_intervals", { showIntervals }) { copy(showIntervals = it) },
    decimal("card_text_scale", { cardTextScale }) { copy(cardTextScale = it) },
    number("day_start_hour", { dayStartHour }) { copy(dayStartHour = it) },
    choice("theme", { theme }) { copy(theme = it) },
    flag("dynamic_color", { dynamicColor }) { copy(dynamicColor = it) },
    choice("palette", { palette }) { copy(palette = it) },
    flag("pure_black", { pureBlack }) { copy(pureBlack = it) },
    flag("high_contrast", { highContrast }) { copy(highContrast = it) },
    decimal("ui_text_scale", { uiTextScale }) { copy(uiTextScale = it) },
    choice("card_font", { cardFont }) { copy(cardFont = it) },
    flag("animations", { animations }) { copy(animations = it) },
    choice("animation_speed", { animationSpeed }) { copy(animationSpeed = it) },
    flag("celebrations", { celebrations }) { copy(celebrations = it) },
    flag("haptics", { haptics }) { copy(haptics = it) },
    flag("sound_effects", { soundEffects }) { copy(soundEffects = it) },
    decimal("sound_volume", { soundVolume }) { copy(soundVolume = it) },
    flag("swipe_gestures", { swipeGestures }) { copy(swipeGestures = it) },
    flag("keep_screen_on", { keepScreenOn }) { copy(keepScreenOn = it) },
    flag("reminders", { remindersEnabled }) { copy(remindersEnabled = it) },
    flag("compress_backups", { compressBackups }) { copy(compressBackups = it) },
    // From before there could be several reminders: on its own, it is the only one.
    number("reminder_minutes", { reminderMinutes }) { copy(reminderMinutes = it, reminderTimes = listOf(it)) },
    names("reminder_times", { reminderTimes.mapTo(LinkedHashSet()) { it.toString() } }) { stored ->
        stored.mapNotNull { it.toIntOrNull() }.ifEmpty { null }?.let { copy(reminderTimes = it) } ?: this
    },
    text("routine", { routine.encode() }) { copy(routine = Routine.decode(it)) },
    // Those in use beside the first one are among them, so that an earlier version still has them as saved ones.
    text("saved_routines", { Routine.encodeAll(besideRoutines + savedRoutines) }) { text ->
        val (beside, saved) = Routine.decodeAll(text).partition { it.beside != null }
        copy(savedRoutines = saved, besideRoutines = beside)
    },
    names("decks", { decks }) { stored -> if (stored.isEmpty()) this else copy(decks = stored) },
    names("topics", { topics }) { copy(topics = it) },
    text("trainer_results", { TrainerResults.encode(trainerResults) }) { copy(trainerResults = TrainerResults.decode(it)) },
    // As one text, since a set of names has no order.
    text("today_tiles", { todayTiles.joinToString(",") }) { copy(todayTiles = it.split(',')) },
    flag("first_days", { firstDays }) { copy(firstDays = it) },
    flag("moved_seen", { movedSeen }) { copy(movedSeen = it) },
    // Unset until someone from before it existed has said what they want.
    flag("new_wait_after_break", { newWaitAfterBreak }) { copy(newWaitAfterBreak = it) },
    // In backups too: it belongs to the reviews in them, which a restore puts back.
    StoredSetting(longPreferencesKey("after_break"), String::toLongOrNull, { afterBreak }) { copy(afterBreak = it) },
    StoredSetting(longPreferencesKey("new_words_back"), String::toLongOrNull, { newWordsBack }) { copy(newWordsBack = it) },
    StoredSetting(longPreferencesKey("new_words_later"), String::toLongOrNull, { newWordsLater }) { copy(newWordsLater = it) },
    StoredSetting(longPreferencesKey("spread_after"), String::toLongOrNull, { spreadAfter }) { copy(spreadAfter = it) },
    StoredSetting(intPreferencesKey("spread_per_day"), String::toIntOrNull, { spreadPerDay }) { copy(spreadPerDay = it) },
    flag("notes_tile_offered", { notesTileOffered }) { copy(notesTileOffered = it) },
)

/** What belongs to this device rather than to the learner, so a backup leaves it out and a restore keeps it. */
internal val DEVICE_SETTINGS: List<StoredSetting<*>> = listOf(
    flag("auto_backup", { autoBackup }) { copy(autoBackup = it) },
    text("auto_backup_folder", { autoBackupFolder }) { copy(autoBackupFolder = it) },
    text("auto_backup_tag", { autoBackupTag }) { copy(autoBackupTag = it) },
    StoredSetting(longPreferencesKey("last_auto_backup"), String::toLongOrNull, { lastAutoBackup }) { copy(lastAutoBackup = it) },
    // Left out of backups like the list itself: a restore must not begin keeping what someone chose not to keep here.
    choice("look_ups_kept", { lookUpsKept }) { copy(lookUpsKept = it) },
    // Another computer may have no voice, or a worse one.
    flag("computer_voice", { computerVoice }) { copy(computerVoice = it) },
    // It is about this copy of the app. One from a store has no such reminder.
    flag("update_reminder", { updateReminder }) { copy(updateReminder = it) },
    text("deck_versions", { deckVersions.entries.joinToString(";") { "${it.key}=${it.value}" } }) { copy(deckVersions = versions(it)) },
)

private fun flag(name: String, get: Settings.() -> Boolean?, set: Settings.(Boolean) -> Settings) =
    StoredSetting(booleanPreferencesKey(name), String::toBooleanStrictOrNull, get, set)

private fun number(name: String, get: Settings.() -> Int, set: Settings.(Int) -> Settings) =
    StoredSetting(intPreferencesKey(name), String::toIntOrNull, get, set)

private fun decimal(name: String, get: Settings.() -> Float, set: Settings.(Float) -> Settings) =
    StoredSetting(floatPreferencesKey(name), String::toFloatOrNull, get, set)

private fun text(name: String, get: Settings.() -> String, set: Settings.(String) -> Settings) =
    StoredSetting(stringPreferencesKey(name), { it }, get, set)

private inline fun <reified E : Enum<E>> choice(name: String, crossinline get: Settings.() -> E, crossinline set: Settings.(E) -> Settings) =
    text(name, { get().name }) { stored -> enumOrNull<E>(stored)?.let { set(it) } ?: this }

/** A set, which a backup writes as one text with commas between its members. */
private fun names(name: String, get: Settings.() -> Set<String>, set: Settings.(Set<String>) -> Settings) =
    StoredSetting(
        stringSetPreferencesKey(name),
        { list -> list.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet() },
        get,
        set,
    )

/** A set of choices that is never empty: with none this version knows, the setting stays as it was. */
private inline fun <reified E : Enum<E>> choices(name: String, crossinline get: Settings.() -> Set<E>, crossinline set: Settings.(Set<E>) -> Settings) =
    names(name, { get().mapTo(LinkedHashSet()) { it.name } }) { stored ->
        stored.mapNotNullTo(LinkedHashSet()) { enumOrNull<E>(it) }.ifEmpty { null }?.let { set(it) } ?: this
    }

private inline fun <reified E : Enum<E>> enumOrNull(name: String): E? = enumValues<E>().firstOrNull { it.name == name }

private fun versions(stored: String): Map<String, Int> = stored.split(';').mapNotNull { part ->
    val (id, version) = part.split('=').takeIf { it.size == 2 } ?: return@mapNotNull null
    version.toIntOrNull()?.let { id to it }
}.toMap()
