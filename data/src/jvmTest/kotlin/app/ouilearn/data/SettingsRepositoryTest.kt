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
import androidx.datastore.core.IOException
import androidx.datastore.preferences.core.Preferences
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineItem
import app.ouilearn.core.routine.RoutineKind
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsRepositoryTest {
    private val settings = SettingsRepository(testSettingsStore())

    // The settings store is one per process, so other tests may have left focused topics in it.
    @Test
    fun aValueOutOfRangeIsNeverStored() = runBlocking {
        settings.update { it.copy(dayStartHour = 30, newPerDay = -3, desiredRetention = 2f, topics = emptySet(), firstTopics = setOf("food")) }

        val stored = settings.current()
        assertEquals(23, stored.dayStartHour)
        assertEquals(0, stored.newPerDay)
        assertEquals(0.99f, stored.desiredRetention)
        assertEquals(emptySet<String>(), stored.firstTopics)
        settings.reset()
    }

    @Test
    fun settingsThatCannotBeReadOpenAPageOnTheDefaults() = runBlocking {
        val broken = SettingsRepository(object : DataStore<Preferences> {
            override val data = flow<Preferences> { throw IOException("damaged") }
            override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences) = throw IOException("damaged")
        })
        assertEquals(Settings(), broken.currentOrDefaults())
    }

    @Test
    fun settingsHeldForAMomentAreReadAgain() = runBlocking {
        var reads = 0
        val saved = testSettingsStore()
        val held = SettingsRepository(object : DataStore<Preferences> by saved {
            override val data = flow {
                if (reads++ < 2) throw IOException("The process cannot access the file because it is being used by another process")
                emitAll(saved.data)
            }
        })
        assertEquals(settings.current(), held.current())
        assertEquals(3, reads)
    }

    @Test
    fun aPageGoesOnThroughAnyNumberOfMomentsInWhichTheSettingsAreHeld() = runBlocking {
        val saved = testSettingsStore()
        val held = SettingsRepository(object : DataStore<Preferences> by saved {
            override val data = flow {
                emit(saved.data.first())
                throw IOException("The process cannot access the file because it is being used by another process")
            }
        })
        assertEquals(List(7) { settings.current() }, held.settings.take(7).toList())
    }

    @Test
    fun theFoldedStudyOverviewIsKeptAndGoesThroughABackup() = runBlocking {
        assertEquals(false, settings.current().studyOverviewFolded)
        settings.update { it.copy(studyOverviewFolded = true) }
        assertEquals(true, settings.current().studyOverviewFolded)

        val exported = settings.export()
        assertEquals("true", exported["study_overview_folded"])
        settings.reset()
        assertEquals(false, settings.current().studyOverviewFolded)
        settings.import(exported)
        assertEquals(true, settings.current().studyOverviewFolded)
        settings.reset()
    }

    @Test
    fun whetherTheTabsFollowTheTextSizeIsKeptAndGoesThroughABackup() = runBlocking {
        assertEquals(true, settings.current().tabsFollowTextSize)
        settings.update { it.copy(tabsFollowTextSize = false) }
        assertEquals(false, settings.current().tabsFollowTextSize)

        val exported = settings.export()
        assertEquals("false", exported["tabs_follow_text_size"])
        settings.reset()
        assertEquals(true, settings.current().tabsFollowTextSize)
        settings.import(exported)
        assertEquals(false, settings.current().tabsFollowTextSize)
        settings.reset()
    }

    @Test
    fun theTabsSideIsKeptAndGoesThroughABackup() = runBlocking {
        assertEquals(RailSide.Left, settings.current().railSide)
        settings.update { it.copy(railSide = RailSide.Right) }
        assertEquals(RailSide.Right, settings.current().railSide)

        val exported = settings.export()
        assertEquals("Right", exported["rail_side"])
        settings.reset()
        assertEquals(RailSide.Left, settings.current().railSide)
        settings.import(exported)
        assertEquals(RailSide.Right, settings.current().railSide)

        // A side this version doesn't know falls back to the left.
        settings.import(exported + ("rail_side" to "Top"))
        assertEquals(RailSide.Left, settings.current().railSide)
        settings.reset()
    }

    @Test
    fun idiomsAndExpressionsAreOneChoice() = runBlocking {
        // Up to 1.0.0-rc.15 idioms were a card type of their own: either one on keeps both on.
        settings.import(settings.export() + ("types" to "Word,Idiom"))
        assertEquals(setOf(EntryType.Word, EntryType.Expression, EntryType.Idiom), settings.current().types)
        settings.import(settings.export() + ("types" to "Word,Connector"))
        assertEquals(setOf(EntryType.Word, EntryType.Connector), settings.current().types)
        settings.reset()
    }

    /**
     * A field of Settings without its line in STORED_SETTINGS would go back to its default at the next
     * start. Every field is changed here, so a new one fails until it has its line.
     */
    @Test
    fun everySettingGoesThroughABackup() = runBlocking {
        val defaults = Settings()
        val changed = Settings(
            onboarded = true,
            tutorialSeen = true,
            region = Region.Quebec,
            showOtherRegion = false,
            studyOtherRegion = false,
            directions = StudyDirections.entries.first { it != defaults.directions },
            staggerDirections = false,
            answerMode = AnswerMode.entries.first { it != defaults.answerMode },
            strictAccents = true,
            strictAccentsSearch = true,
            newPerDay = 7,
            maxReviewsPerDay = 90,
            dailyGoal = 40,
            desiredRetention = 0.85f,
            levels = setOf(Level.A2, Level.B1),
            startLevel = Level.B1,
            types = setOf(EntryType.Word, EntryType.Connector),
            newCardOrder = NewCardOrder.Random,
            phraseEvery = 8,
            sharePhrases = true,
            reviewMastered = false,
            mixEasierWords = false,
            easierPerDay = 9,
            easierFollowsPace = false,
            studyDayIntervals = false,
            pauseNewWhenBehind = false,
            topicPracticeCounts = false,
            genderAdvancedExceptions = true,
            mixLevels = false,
            lessonRewards = false,
            lessonTranslations = false,
            lessonTypedGaps = true,
            lessonCards = false,
            showArticles = false,
            genderWhenTyping = false,
            listeningCards = true,
            autoMarkReadings = false,
            reportButtons = false,
            wideLayout = false,
            railSide = RailSide.Right,
            followFold = false,
            hideTabsOnScroll = false,
            smallTabs = true,
            trainerResults = mapOf(Trainer.Conjugation to TrainerResult(8, 10, 20444)),
            todayTiles = listOf("Topics", "Gender"),
            firstDays = false,
            movedSeen = false,
            newWaitAfterBreak = false,
            afterBreak = 1_766_000_000_000,
            newWordsBack = 1_766_000_000_000,
            newWordsLater = 1_767_000_000_000,
            spreadAfter = 1_766_000_000_000,
            spreadPerDay = 40,
            notesTileOffered = true,
            keyHints = false,
            tabsFollowTextSize = false,
            learnSection = "Lessons",
            studyOverviewFolded = true,
            cultureOpen = true,
            markHardWords = false,
            firstTopics = setOf("food"),
            declinedOffers = setOf("B2"),
            finishedLevels = setOf(Level.A1, Level.A2),
            autoplay = Autoplay.entries.first { it != defaults.autoplay },
            voiceAccent = VoiceAccent.Quebec,
            speechRate = 0.8f,
            textRate = 1.2f,
            slowerAtFirst = false,
            showExamples = false,
            showRegister = false,
            showExplicit = true,
            showIntervals = false,
            cardTextScale = 1.2f,
            dayStartHour = 2,
            theme = ThemeMode.Dark,
            dynamicColor = true,
            palette = Palette.Maple,
            pureBlack = true,
            highContrast = true,
            uiTextScale = 1.1f,
            cardFont = CardFont.Sans,
            animations = false,
            animationSpeed = AnimationSpeed.Quick,
            celebrations = false,
            haptics = false,
            soundEffects = false,
            soundVolume = 0.4f,
            swipeGestures = !defaults.swipeGestures,
            keepScreenOn = !defaults.keepScreenOn,
            compressBackups = !defaults.compressBackups,
            remindersEnabled = !defaults.remindersEnabled,
            reminderMinutes = 480,
            reminderTimes = listOf(480, 1200),
            decks = setOf("core"),
            topics = setOf("food", "people"),
            routine = Routine(enabled = true, items = listOf(RoutineItem(RoutineKind.LeOuLa, 15)), days = setOf(1, 3)),
            savedRoutines = listOf(Routine(name = "Before", items = listOf(RoutineItem(RoutineKind.NamedText, of = "candide", again = true)))),
            besideRoutines = listOf(Routine(name = "French 102", items = listOf(RoutineItem(RoutineKind.Mistakes, 2)), course = "note-1", week = 3, beside = 1)),
        )
        fun fields(s: Settings) = Settings::class.java.declaredFields
            .filter { !java.lang.reflect.Modifier.isStatic(it.modifiers) }
            .associate { it.isAccessible = true; it.name to it.get(s) }
        // These stay with the device, so a backup leaves them out.
        val device = setOf("deckVersions", "autoBackup", "autoBackupFolder", "autoBackupTag", "lastAutoBackup", "lookUpsKept", "computerVoice", "updateReminder")
        val same = fields(defaults).filter { (name, value) -> name !in device && fields(changed)[name] == value }
        assertEquals("Change these settings above as well", emptySet<String>(), same.keys)

        settings.update { changed }
        assertEquals(changed, settings.current())
        val exported = settings.export()
        settings.reset()
        settings.import(exported)
        assertEquals(changed, settings.current())
        settings.reset()
    }

    @Test
    fun aBackupWithOddValuesIsReadLikeTheStore() = runBlocking {
        settings.import(
            mapOf(
                "region" to "Nowhere", "levels" to "A1,Z9", "new_per_day" to "-4", "daily_goal" to "0",
                "reminder_times" to "1200,480,480,99999,-5,60,70", "decks" to "", "routine" to "damaged",
            ),
        )
        val read = settings.current()
        assertEquals(Region.France, read.region)
        assertEquals(setOf(Level.A1), read.levels)
        assertEquals(0, read.newPerDay)
        assertEquals(1, read.dailyGoal)
        assertEquals(listOf(0, 60, 70, 480, 1200), read.reminderTimes)
        assertEquals(Settings().decks, read.decks)
        assertEquals(true, read.onboarded)
        // A backup from before the setting is from someone who studied without it.
        assertEquals(false, read.genderWhenTyping)
        assertEquals(false, read.firstDays)
        // And from someone who hasn't been told what moved since.
        assertEquals(false, read.movedSeen)
        assertEquals("asked, not decided", null, read.newWaitAfterBreak)
        assertEquals("their days stay as they were", null, read.easierFollowsPace)
        settings.reset()
    }

    /** Someone who had the app keeps their easier words until they change their pace, and a number they set stays theirs. */
    @Test
    fun easierWordsFollowThePaceOnceItIsChanged() = runBlocking {
        settings.import(mapOf("new_per_day" to "8", "easier_per_day" to "5"))
        assertEquals(5, settings.current().easierShown)
        settings.update { it.copy(dailyGoal = 40).withNewPerDay(8) }
        assertEquals("the same pace", null, settings.current().easierFollowsPace)
        settings.update { it.withNewPerDay(9) }
        assertEquals(listOf(true, 5, 3), settings.current().let { listOf(it.easierFollowsPace, it.easierPerDay, it.easierShown) })
        settings.update { it.withNewPerDay(30) }
        assertEquals("never more than they had", 5, settings.current().easierShown)
        settings.update { it.withEasierPerDay(12).withNewPerDay(20) }
        assertEquals(listOf(false, 12), settings.current().let { listOf(it.easierFollowsPace, it.easierShown) })
        // A number they set before this existed is theirs too, and a slider let go where it was sets none.
        settings.import(mapOf("new_per_day" to "15", "easier_per_day" to "9"))
        settings.update { it.withEasierPerDay(9) }
        assertEquals(null, settings.current().easierFollowsPace)
        settings.update { it.withNewPerDay(20) }
        assertEquals(listOf(false, 9), settings.current().let { listOf(it.easierFollowsPace, it.easierShown) })
        settings.reset()
        assertEquals("a new learner", true, settings.current().easierFollowsPace)
    }

    /** A beginner hears texts slowly at first. Someone who had the app before, at any level, hears them as fast as they did. */
    @Test
    fun textsAreSlowForNewBeginnersOnly() = runBlocking {
        suspend fun at(level: Level) = settings.update { it.copy(startLevel = level) }.let { settings.current().textSpeed }
        assertEquals(listOf(0.6f, 0.8f, 1f, 1f), listOf(Level.A1, Level.A2, Level.B1, Level.C2).map { at(it) })
        assertEquals("words are never slowed", 1f, settings.current().speechRate)
        at(Level.A2)
        settings.update { it.copy(speechRate = 0.7f) }
        assertEquals("no faster than the words", 0.7f, settings.current().textSpeed)
        settings.update { it.copy(speechRate = 1.3f) }
        assertEquals(0.8f, settings.current().textSpeed)
        // Their own choice wins, and the next level leaves it.
        settings.update { it.copy(textRate = 0.6f) }
        assertEquals(0.6f, at(Level.B1))

        settings.import(mapOf("start_level" to "A1", "speech_rate" to "0.9"))
        assertEquals(0.9f, settings.current().textSpeed)
        assertEquals(false, settings.current().slowerAtFirst)
        settings.update { it.copy(textRate = 1.4f) }
        assertEquals(1.4f, settings.current().textSpeed)
        settings.reset()
    }

    @Test
    fun aTrainerResultThatCannotBeReadIsLeftOut() = runBlocking {
        settings.import(settings.export() + ("trainer_results" to "Juggling=1/2@20000;Gender=9/3@20001;Mistakes=3/0@20002;Expressions=x;Conjugation=4/10@99999999999;LinkingWords=6/10@20003"))
        assertEquals(mapOf(Trainer.Gender to TrainerResult(3, 3, 20001), Trainer.LinkingWords to TrainerResult(6, 10, 20003)), settings.current().trainerResults)
        settings.reset()
        assertEquals(emptyMap<Trainer, TrainerResult>(), settings.current().trainerResults)
    }
}
