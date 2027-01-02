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

package app.ouilearn.desktop

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.reading.OwnParagraph
import app.ouilearn.core.reading.OwnText
import app.ouilearn.core.reading.OwnTextForm
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineCode
import app.ouilearn.core.routine.RoutineItem
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.srs.Rating
import app.ouilearn.data.Settings
import app.ouilearn.data.SharedKind
import app.ouilearn.data.WaitingText
import app.ouilearn.ui.Launch
import app.ouilearn.ui.platform.AppServices
import app.ouilearn.ui.platform.LocalOpenDialog
import app.ouilearn.ui.platform.LocalOpenedBackup
import app.ouilearn.ui.platform.OpenedBackup
import app.ouilearn.ui.platform.Speaker
import app.ouilearn.ui.platform.SpeechEnd
import java.io.File
import java.nio.file.Files
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

/** Setup from the first page to Today, and the page about what has moved for people who knew the app before 2.0.0. */
@OptIn(ExperimentalTestApi::class)
class SetupTest {
    /** What Skip leaves when nothing was chosen. The deck's own versions are the app's business. */
    private fun skipped(app: DesktopApp) = Settings(
        onboarded = true,
        animations = false,
        startLevel = Level.A1,
        region = Region.France,
        newPerDay = 15,
        dailyGoal = 25,
        remindersEnabled = false,
        deckVersions = settings(app).deckVersions,
    )

    @Test
    fun skipLeavesTheSameSettingsFromEveryPage() {
        val toLevel: DesktopComposeUiTest.() -> Unit = { click("Continue") }
        val toCheck: DesktopComposeUiTest.() -> Unit = { toLevel(); click("Not sure? Check with a few words"); waitFor("Which of these do you know?") }
        val toWord: DesktopComposeUiTest.() -> Unit = { toLevel(); click("Try a first card"); waitFor("Show answer") }
        val toAnswer: DesktopComposeUiTest.() -> Unit = { toWord(); click("Show answer"); waitFor("How well did you know it?") }
        withApp { app ->
            for (way in listOf({ }, toLevel, toCheck, toWord, toAnswer)) {
                runBlocking {
                    app.container.settings.update { Settings(animations = false, deckVersions = it.deckVersions) }
                    // The first page follows this copy, which gets a change a moment after it is saved.
                    app.container.settingsState.first { it?.onboarded == false }
                }
                runDesktopComposeUiTest(width = 412, height = 867) {
                    setContent { Screens(app, launch = null, onLaunchHandled = {}) }
                    waitFor("Bienvenue")
                    way()
                    click("Skip")
                    waitFor("Something else")
                    assertEquals(skipped(app), settings(app))
                    assertFalse(shows("A few things have moved"), "a new learner has nothing to be told about")
                    assertEquals(0, reviews(app))
                }
            }
        }
    }

    @Test
    fun skipKeepsWhatWasChosen() = withApp { app ->
        runDesktopComposeUiTest(width = 412, height = 867) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Québec")
            click("Continue")
            click("I can get by")
            click("Skip")
            waitFor("Something else")
            assertEquals(skipped(app).copy(region = Region.Quebec, startLevel = Level.B1), settings(app))
        }
    }

    @Test
    fun theFirstAnswerIsSavedAsAReview() = withApp { app ->
        runDesktopComposeUiTest(width = 412, height = 867) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            waitFor("Bienvenue")
            // By the keyboard alone.
            key(Key.Enter)
            waitFor("How much French do you know?")
            key(Key.Enter)
            waitFor("Show answer")
            assertTrue(shows("oui"), "a beginner starts with oui")
            assertEquals(false, settings(app).onboarded, "nothing is saved yet")
            key(Key.Spacebar)
            waitFor("How well did you know it?")
            key(Key.Three)
            waitFor("That’s your first card")
            assertTrue(shows("«\u00A0Oui\u00A0» comes back in a few minutes", substring = true))
            assertFalse(shows("Skip"))
            assertEquals(skipped(app), settings(app))
            assertEquals(1, reviews(app))

            click("Light")
            click("Remind me each day")
            waitUntil(timeoutMillis = 30_000) { settings(app).remindersEnabled }
            assertEquals(skipped(app).copy(newPerDay = 8, dailyGoal = 15, remindersEnabled = true), settings(app))
            key(Key.Enter)
            waitFor("Something else")
        }
    }

    @Test
    fun theTourShowsOnceAfterSetup() = withApp { app ->
        runDesktopComposeUiTest(width = 412, height = 867) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Continue")
            click("Try a first card")
            click("Show answer")
            click("Good", substring = true)
            waitFor("That’s your first card")
            waitForIdle()
            assertFalse(shows("Skip the tour"), "the page after the first word comes first")
            click("Go to Today")
            waitFor("Your daily plan")
            click("Next")
            waitFor("How to answer")
            click("Skip the tour")
            waitUntil(timeoutMillis = 30_000) { settings(app).tutorialSeen && !shows("Skip the tour") }
            assertTrue(shows("Something else"))
        }
        runDesktopComposeUiTest(width = 412, height = 867) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            waitFor("Something else")
            waitForIdle()
            assertFalse(shows("Skip the tour"))
        }
    }

    @Test
    fun someoneWhoReadsWhatHasMovedGetsNoTour() = withApp { app ->
        runBlocking { app.container.settings.update { it.copy(onboarded = true, tutorialSeen = false, movedSeen = false) } }
        runDesktopComposeUiTest(width = 412, height = 1200) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            waitFor("A few things have moved")
            click("Go to Today")
            waitFor("Something else", "Study")
            waitForIdle()
            assertFalse(shows("Skip the tour"))
            waitUntil(timeoutMillis = 30_000) { settings(app).tutorialSeen }
        }
    }

    @Test
    fun aWordFromTheLearnersOwnLevel() = withApp { app ->
        runDesktopComposeUiTest(width = 1440, height = 900) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Continue")
            click("I’m comfortable")
            click("Try a first card")
            waitFor("Show answer")
            assertTrue(shows("B2"))
            click("Show answer")
            click("Easy", substring = true)
            waitFor("That’s your first card")
            assertTrue(shows("comes back in", substring = true) && !shows("a few minutes", substring = true))
        }
    }

    @Test
    fun theFirstCardSlidesInWithoutALoadingPage() = withApp { app ->
        runBlocking { app.container.settings.update { it.copy(animations = true) } }
        runDesktopComposeUiTest(width = 412, height = 867) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Continue")
            click("I’m comfortable")
            waitForIdle()
            mainClock.autoAdvance = false
            click("Try a first card")
            // Longer than the slide, and shorter than a wait that says so.
            repeat(20) {
                assertFalse(shows("Getting your cards ready"), "frame $it")
                mainClock.advanceTimeByFrame()
            }
            mainClock.autoAdvance = true
            waitFor("Show answer")
            click("Show answer")
            waitFor("How well did you know it?")
            assertTrue(shows("un enjeu", substring = true))
        }
    }

    /** At widths and text sizes at which one of the texts takes more lines in one language than in another, also where the page scrolls. */
    @Test
    fun nothingMovesWhenTheLanguageIsChanged() = withApp { app ->
        val sizes = listOf(
            Triple(320, 640, 1f), Triple(360, 800, 1f), Triple(393, 852, 1f), Triple(360, 800, 1.3f), Triple(412, 915, 1.5f),
            Triple(360, 800, 2f), Triple(800, 1280, 1f), Triple(1280, 800, 1f), Triple(840, 480, 1.5f),
        )
        for ((width, height, scale) in sizes) {
            runDesktopComposeUiTest(width = width, height = height) {
                setContent { CompositionLocalProvider(LocalDensity provides Density(1f, scale)) { Screens(app, launch = null, onLaunchHandled = {}) } }
                staysInPlace("$width by $height at $scale")
            }
        }
    }

    /** The settings were lost and the progress wasn't: there is no first card to have, and no tour to take. */
    @Test
    fun someoneWithProgressIsAskedForTheSettingsAlone() = withApp { app ->
        runBlocking { learn(app, 1) }
        runDesktopComposeUiTest(width = 412, height = 867) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            waitFor("Your cards and progress are still here. Only your settings need choosing again.")
            click("Continue")
            click("I can get by")
            assertFalse(shows("Try a first card"))
            click("Continue")
            waitFor("How much a day?")
            assertFalse(shows("That’s your first card"))
            assertEquals(1, onAllNodes(hasText("How much a day?")).fetchSemanticsNodes().size)
            click("Light")
            click("Go to Today")
            waitFor("Something else")
            waitForIdle()
            assertFalse(shows("Skip the tour"))
            val saved = settings(app)
            assertEquals(listOf(true, Level.B1, 8, 15), listOf(saved.onboarded, saved.startLevel, saved.newPerDay, saved.dailyGoal))
            assertEquals(1, reviews(app))
        }
    }

    @Test
    fun whatIsSaidOnTheFirstPageStaysInPlaceToo() = withApp { app ->
        val file = File(Files.createTempDirectory("backup").toFile(), "notes.txt").apply { writeText("bonjour") }
        runBlocking { learn(app, 1) }
        var launch by mutableStateOf<Launch?>(Launch.shared(sharedText))
        for (width in listOf(320, 360, 412)) {
            runDesktopComposeUiTest(width = width, height = 867) {
                setContent { CompositionLocalProvider(LocalOpenDialog provides { file.absolutePath }) { Screens(app, launch = launch, onLaunchHandled = { launch = null }) } }
                waitFor("What you shared will open once setup is done.")
                waitFor("Your cards and progress are still here. Only your settings need choosing again.")
                click("I have a backup")
                click("Replace")
                waitFor("That isn’t an OuiLearn backup, or it was made by a newer version")
                staysInPlace("$width")
            }
        }
    }

    /** Picks each language in turn, from English and back to it, and compares where every text of the page starts. */
    private fun DesktopComposeUiTest.staysInPlace(size: String) {
        waitFor("Bienvenue")
        waitForIdle()
        fun tops() = onAllNodes(hasText("", substring = true), useUnmergedTree = true).fetchSemanticsNodes().map { it.positionInRoot.y }
        val english = tops()
        // The label of the language, that of the French, and the button at the foot are among them.
        assertTrue(english.size >= 14, "$size: ${english.size} texts")
        for (language in listOf("Français (France)", "Français (Québec)", "English")) {
            click(language)
            waitFor(if (language == "English") "Continue" else "Continuer")
            // A label on fewer lines stands at the foot of its room, beside what it names.
            val labels = listOf("Interface language", "Langue de l’interface", "Which French", "Quel français")
            val texts = onAllNodes(hasText("", substring = true), useUnmergedTree = true).fetchSemanticsNodes()
                .map { it.config[SemanticsProperties.Text].joinToString() }
            tops().zip(english).forEachIndexed { i, (now, before) ->
                if (labels.none { texts[i].startsWith(it) }) assertEquals(before, now, 0.5f, "$size, $language: “${texts[i]}” moved")
            }
            assertEquals(english.size, texts.size, "$size, $language")
        }
    }

    /** Keeps what it is asked to say. */
    private class Voice : Speaker {
        val said = CopyOnWriteArrayList<String>()
        override val speaking = MutableStateFlow<String?>(null)

        override fun say(text: String, settings: Settings) {
            said += text
        }

        override suspend fun read(texts: List<String>, settings: Settings, onStart: (Int) -> Unit) = SpeechEnd.NoVoice

        override fun stop() = Unit
    }

    private fun DesktopApp.with(voice: Speaker, ready: StateFlow<Boolean> = container.deckReady) = object : AppServices by container {
        override val speaker = voice
        override val deckReady = ready
    }

    @Test
    fun theFirstWordIsReadOnceForEachChoice() = withApp { app ->
        val voice = Voice()
        val services = app.with(voice)
        runDesktopComposeUiTest(width = 412, height = 867) {
            setContent { AppScreens(services, launch = null, onLaunchHandled = {}) }
            click("Continue")
            click("I’m comfortable")
            click("None yet")
            waitForIdle()
            assertEquals(emptyList(), voice.said, "nothing is read while the level is being chosen")
            click("Try a first card")
            waitUntil(timeoutMillis = 30_000) { voice.said.isNotEmpty() }
            click("Back")
            click("Try a first card")
            waitFor("Show answer")
            waitForIdle()
            assertEquals(listOf("oui"), voice.said, "going back and on again is no new word")
            click("Back")
            waitFor("How much French do you know?")
            click("Back")
            click("Québec")
            click("Continue")
            click("Try a first card")
            waitFor("Show answer")
            waitUntil("the other French has a voice of its own", timeoutMillis = 30_000) { voice.said.size == 2 }
        }
    }

    @Test
    fun aCardLeftBeforeItIsThereIsNotRead() = withApp { app ->
        runBlocking { app.container.settings.update { it.copy(animations = true) } }
        val voice = Voice()
        val services = app.with(voice)
        runDesktopComposeUiTest(width = 412, height = 867) {
            setContent { AppScreens(services, launch = null, onLaunchHandled = {}) }
            click("Continue")
            waitFor("Try a first card")
            waitForIdle()
            mainClock.autoAdvance = false
            click("Try a first card")
            mainClock.advanceTimeBy(100)
            click("Back")
            mainClock.advanceTimeBy(2_000)
            mainClock.autoAdvance = true
            waitForIdle()
            assertTrue(shows("How much French do you know?"))
            assertEquals(emptyList(), voice.said)
        }
    }

    @Test
    fun theCardOfTheLastLevelChosenComesOnceTheDecksAreIn() = withApp { app ->
        val voice = Voice()
        val ready = MutableStateFlow(false)
        val services = app.with(voice, ready)
        runDesktopComposeUiTest(width = 412, height = 867) {
            setContent { AppScreens(services, launch = null, onLaunchHandled = {}) }
            click("Continue")
            click("I can get by")
            click("I’m comfortable")
            click("Try a first card")
            waitFor("Getting your cards ready")
            ready.value = true
            waitFor("Show answer")
            assertTrue(shows("un enjeu", substring = true))
            waitUntil(timeoutMillis = 30_000) { voice.said.isNotEmpty() }
            assertEquals(1, voice.said.size)
        }
    }

    @Test
    fun closingHalfwaySavesNothing() = withApp { app ->
        runDesktopComposeUiTest(width = 412, height = 867) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Québec")
            click("Continue")
            click("I’m fluent")
            click("Try a first card")
            click("Show answer")
            waitFor("How well did you know it?")
        }
        assertEquals(Settings(animations = false, deckVersions = settings(app).deckVersions), settings(app))
        assertEquals(0, reviews(app))
        runDesktopComposeUiTest(width = 412, height = 867) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            waitFor("Bienvenue")
        }
    }

    @Test
    fun theCheckSuggestsALevel() = withApp { app ->
        runDesktopComposeUiTest(width = 412, height = 867) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Continue")
            click("Not sure? Check with a few words")
            waitFor("Page 1 of 3, from easy to hard")
            // Knowing none of the easiest words settles it at once.
            click("Next")
            waitFor("Your answers suggest A1. You can still pick another level.")
            click("The basics")
            waitUntil(timeoutMillis = 30_000) { !shows("Your answers suggest", substring = true) }

            click("Not sure? Check with a few words")
            waitFor("Page 1 of 3, from easy to hard")
            val words = runBlocking { app.container.content.vocabularyCheck() }.words.associateBy { it.id }
            val shown = runBlocking { app.container.deck.getAll(words.keys.toList()) }.filterKeys { shows(words.getValue(it).term, substring = true) }
            assertTrue(shown.isNotEmpty())
            click("Back")
            waitFor("How much French do you know?")
        }
    }

    /** C2 has no row of its own, so a press on the one it shares with C1 confirms it. */
    @Test
    fun aPressOnTheSuggestedLevelKeepsC2() = withApp { app ->
        runDesktopComposeUiTest(width = 412, height = 867) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Continue")
            click("Not sure? Check with a few words")
            for (page in 1..3) {
                waitFor("Page $page of 3, from easy to hard")
                val words = onAllNodes(isToggleable())
                repeat(words.fetchSemanticsNodes().size) { words[it].performSemanticsAction(SemanticsActions.OnClick) }
                click("Next")
            }
            waitFor("Your answers suggest C2. You can still pick another level.")
            click("I’m fluent")
            assertTrue(shows("Your answers suggest C2. You can still pick another level."))
            click("Skip")
            waitFor("Something else")
            assertEquals(Level.C2, settings(app).startLevel)
        }
    }

    @Test
    fun aBackupFromTheFirstPageSkipsTheRest() = withApp { app ->
        val backup = File(Files.createTempDirectory("backup").toFile(), "mine.ouilearn")
        runBlocking {
            app.container.settings.update { it.copy(onboarded = true, startLevel = Level.B2, newPerDay = 7) }
            learn(app, 3)
            app.container.backups.export(backup.absolutePath, null)
            app.container.resetEverything()
            withTimeout(60_000) { app.container.deckReady.first { it } }
            app.container.settings.update { it.copy(animations = false) }
        }
        assertEquals(0, reviews(app))
        runDesktopComposeUiTest(width = 412, height = 867) {
            setContent { CompositionLocalProvider(LocalOpenDialog provides { backup.absolutePath }) { Screens(app, launch = null, onLaunchHandled = {}) } }
            click("I have a backup")
            waitFor("Edit", "Something else", "Study")
            assertFalse(shows("How much French do you know?"))
            waitForIdle()
            assertFalse(shows("Skip the tour"), "someone with a backup knows the app")
            val restored = settings(app)
            assertEquals(listOf(true, Level.B2, 7), listOf(restored.onboarded, restored.startLevel, restored.newPerDay))
            assertEquals(3, reviews(app))
        }
    }

    @Test
    fun aBackupOpenedFromOutsideIsTheOneToStartFrom() = withApp { app ->
        val backup = File(Files.createTempDirectory("backup").toFile(), "mine.ouilearn")
        runBlocking {
            app.container.settings.update { it.copy(onboarded = true, startLevel = Level.B2) }
            learn(app, 3)
            app.container.backups.export(backup.absolutePath, null)
            app.container.resetEverything()
            withTimeout(60_000) { app.container.deckReady.first { it } }
            app.container.settings.update { it.copy(animations = false) }
        }
        val opened = OpenedBackup()
        runDesktopComposeUiTest(width = 412, height = 867) {
            setContent { CompositionLocalProvider(LocalOpenedBackup provides opened) { Screens(app, launch = null, onLaunchHandled = {}) } }
            click("Continue")
            waitFor("How much French do you know?")
            opened.file = backup.absolutePath
            waitFor("Edit", "Something else", "Study")
            assertEquals(null, opened.file)
            assertEquals(Level.B2, settings(app).startLevel)
            assertEquals(3, reviews(app))
        }
    }

    @Test
    fun aBackupOpenedAfterTheFirstWordWaits() = withApp { app ->
        val opened = OpenedBackup()
        runDesktopComposeUiTest(width = 412, height = 867) {
            setContent { CompositionLocalProvider(LocalOpenedBackup provides opened) { Screens(app, launch = null, onLaunchHandled = {}) } }
            click("Continue")
            click("Try a first card")
            click("Show answer")
            click("Good", substring = true)
            waitFor("That’s your first card")
            opened.file = "/mine.ouilearn"
            waitForIdle()
            assertTrue(shows("That’s your first card"))
            assertEquals("/mine.ouilearn", opened.file, "Settings asks about it, as it would replace the first word")
            click("Go to Today")
            waitFor("Skip the tour")
            assertEquals("/mine.ouilearn", opened.file)
            click("Skip the tour")
            waitFor("Couldn’t read that file")
            assertEquals(null, opened.file)
        }
    }

    @Test
    fun aFileThatIsNoBackupIsSaid() = withApp { app ->
        val file = File(Files.createTempDirectory("backup").toFile(), "notes.txt").apply { writeText("bonjour") }
        runDesktopComposeUiTest(width = 412, height = 867) {
            setContent { CompositionLocalProvider(LocalOpenDialog provides { file.absolutePath }) { Screens(app, launch = null, onLaunchHandled = {}) } }
            click("I have a backup")
            waitFor("That isn’t an OuiLearn backup, or it was made by a newer version")
            assertFalse(settings(app).onboarded)
            click("Continue")
            waitFor("How much French do you know?")
        }
    }

    @Test
    fun whatHasMovedShowsOnceToSomeoneWhoKnewTheApp() = withApp { app ->
        runBlocking {
            app.container.settings.update { it.copy(onboarded = true, tutorialSeen = true, movedSeen = false) }
            // Started, and one of them known.
            learn(app, 3)
            learn(app, 1, Rating.Easy)
        }
        runDesktopComposeUiTest(width = 412, height = 1200) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            waitFor("A few things have moved")
            waitUntil(timeoutMillis = 30_000) { settings(app).movedSeen }
            val (known, started) = runBlocking { app.container.stats.wordsKnown() to app.container.stats.wordsStarted() }
            assertTrue(known < started, "$known of $started")
            waitUntil(timeoutMillis = 30_000) { shows("$known of the $started you’ve started", substring = true) }
            click("Open: Situations are in Browse")
            waitUntil(timeoutMillis = 30_000) { !shows("A few things have moved") }
            click("Back")
            waitFor("A few things have moved")
            click("Go to Today")
            waitFor("Edit", "Something else", "Study")
            click("Learn")
            click("Today")
            waitForIdle()
            assertFalse(shows("A few things have moved"))

            // And again from Settings.
            click("Settings")
            click("Help and about")
            click("A few things have moved")
            waitFor("Your cards, streak, and settings are as you left them.")
            assertFalse(shows("You can read this again", substring = true))
            click("Open: All practice is in Learn")
            waitFor("Le or la?")
        }
    }

    @Test
    fun whatHasMovedCountsTheWordsOnceTheDeckIsReady() = withApp { before ->
        runBlocking {
            before.container.settings.update { it.copy(onboarded = true, tutorialSeen = true, movedSeen = false) }
            learn(before, 3)
            learn(before, 1, Rating.Easy)
        }
        before.container.quit()
        val copy = Files.createTempDirectory("ouilearn").toFile()
        before.folder.copyRecursively(copy, overwrite = true)
        val app = DesktopApp(copy, "test")
        try {
            runDesktopComposeUiTest(width = 412, height = 1200) {
                setContent { Screens(app, launch = null, onLaunchHandled = {}) }
                waitFor("A few things have moved")
                waitUntil(timeoutMillis = 30_000) { settings(app).movedSeen }
                // Long enough for the page to have read both numbers, one after the other.
                repeat(20) {
                    Thread.sleep(100)
                    waitForIdle()
                }
                assertFalse(shows("of the 4 you’ve started", substring = true))
                app.start()
                waitUntil(timeoutMillis = 60_000) { shows("1 of the 4 you’ve started", substring = true) }
            }
        } finally {
            app.container.quit()
        }
    }

    @Test
    fun whatHasMovedWaitsForWhatWasAskedFor() = withApp { app ->
        runBlocking { app.container.settings.update { it.copy(onboarded = true, tutorialSeen = true, movedSeen = false) } }
        var launch by mutableStateOf<Launch?>(Launch.Study)
        runDesktopComposeUiTest(width = 412, height = 867) {
            setContent { Screens(app, launch = launch, onLaunchHandled = { launch = null }) }
            waitFor("Show answer")
            assertFalse(settings(app).movedSeen)
            click("Close")
            waitFor("A few things have moved")
            waitUntil(timeoutMillis = 30_000) { settings(app).movedSeen }
        }

        runBlocking { app.container.settings.update { it.copy(movedSeen = false) } }
        launch = Launch.Today
        runDesktopComposeUiTest(width = 412, height = 867) {
            setContent { Screens(app, launch = launch, onLaunchHandled = { launch = null }) }
            waitFor("Something else")
            waitForIdle()
            assertFalse(shows("A few things have moved"), "a reminder opens Today, and nothing over it")
            click("Learn")
            waitFor("Lessons")
            click("Today")
            waitFor("A few things have moved")
            waitUntil(timeoutMillis = 30_000) { settings(app).movedSeen }
        }

        runBlocking { app.container.settings.update { it.copy(movedSeen = false) } }
        launch = Launch.Keep("Bonjour à tous,\nà jeudi !")
        runDesktopComposeUiTest(width = 412, height = 867) {
            setContent { Screens(app, launch = launch, onLaunchHandled = { launch = null }) }
            waitFor("Make a note")
            waitForIdle()
            assertFalse(settings(app).movedSeen, "a shared text is asked about, and nothing opens under it")
        }

        launch = Launch.shared(sharedRoutine)
        runDesktopComposeUiTest(width = 412, height = 1200) {
            setContent { Screens(app, launch = launch, onLaunchHandled = { launch = null }) }
            waitFor("Avant le voyage")
            assertFalse(settings(app).movedSeen)
            click("Close")
            waitFor("A few things have moved")
            // One that comes while the page is open stands over it.
            launch = Launch.shared(sharedText)
            waitFor("Une fin de semaine")
            click("Close")
            waitFor("A few things have moved")
        }
    }

    @Test
    fun theFirstWordCountsOnceHoweverOftenItIsTapped() = withApp { app ->
        runBlocking { app.container.settings.update { it.copy(animations = true) } }
        runDesktopComposeUiTest(width = 412, height = 867) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Continue")
            click("Try a first card")
            click("Show answer")
            waitFor("How well did you know it?")
            tapWhilePagesMove("Good", until = "That’s your first card", then = "Easy")
            click("Go to Today")
            waitFor("Something else")
            assertEquals(1, reviews(app))
        }
    }

    @Test
    fun aRestoredBackupKeepsItsSettingsWhateverIsTappedNext() = withApp { app ->
        val backup = File(Files.createTempDirectory("backup").toFile(), "mine.ouilearn")
        runBlocking {
            app.container.settings.update { it.copy(onboarded = true, startLevel = Level.B2, newPerDay = 7, remindersEnabled = true) }
            learn(app, 3)
            app.container.backups.export(backup.absolutePath, null)
            app.container.resetEverything()
            withTimeout(60_000) { app.container.deckReady.first { it } }
        }
        runDesktopComposeUiTest(width = 412, height = 867) {
            setContent { CompositionLocalProvider(LocalOpenDialog provides { backup.absolutePath }) { Screens(app, launch = null, onLaunchHandled = {}) } }
            waitFor("I have a backup")
            tapWhilePagesMove("I have a backup", until = "Browse", then = "Skip")
            Thread.sleep(500)
            waitForIdle()
            val restored = settings(app)
            assertEquals(listOf(true, Level.B2, 7, true), listOf(restored.onboarded, restored.startLevel, restored.newPerDay, restored.remindersEnabled))
        }
    }

    @Test
    fun aBackupFromBeforeSaysWhatHasMoved() = withApp { app ->
        val backup = File(Files.createTempDirectory("backup").toFile(), "mine.ouilearn")
        runBlocking {
            app.container.settings.update { it.copy(onboarded = true, startLevel = Level.B2, movedSeen = false) }
            app.container.backups.export(backup.absolutePath, null)
            app.container.resetEverything()
            withTimeout(60_000) { app.container.deckReady.first { it } }
            app.container.settings.update { it.copy(animations = false) }
        }
        assertTrue(settings(app).movedSeen, "a reset starts afresh")
        runDesktopComposeUiTest(width = 412, height = 867) {
            setContent { CompositionLocalProvider(LocalOpenDialog provides { backup.absolutePath }) { Screens(app, launch = null, onLaunchHandled = {}) } }
            click("I have a backup")
            waitFor("A few things have moved")
            click("Go to Today")
            waitFor("Something else", "Study")
            assertEquals(Level.B2, settings(app).startLevel)
        }
    }

    @Test
    fun theFirstWordIsPunctuatedForTheFrenchJustChosen() = withApp { app ->
        runDesktopComposeUiTest(width = 412, height = 867) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Québec")
            click("Continue")
            click("The basics")
            click("Try a first card")
            click("Show answer")
            waitFor("On partage le dessert?")
        }
    }

    @Test
    fun whatHasMovedLetsGoOfTodayOnAFullDevice() = withApp { app ->
        runBlocking { app.container.settings.update { it.copy(onboarded = true, tutorialSeen = true, movedSeen = false) } }
        // Settings are written to a file of this name first, so none can be saved while a folder has it.
        assertTrue(File(app.folder, "settings.preferences_pb.tmp").mkdir())
        runDesktopComposeUiTest(width = 412, height = 1200) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            waitFor("A few things have moved")
            click("Go to Today")
            waitFor("Something else", "Study")
            waitForIdle()
            assertFalse(settings(app).movedSeen)
            assertFalse(shows("A few things have moved"))
        }
    }

    /** A teacher's message is often how a student gets the app, so what was shared must outlive setup. */
    @Test
    fun whatIsSharedBeforeSetupOpensAfterIt() = withApp { app ->
        for ((shared, page) in listOf(
            Launch.shared(sharedRoutine) to "Avant le voyage",
            Launch.shared(sharedText) to "Une fin de semaine",
            Launch.shared("Bonjour à tous,\nà jeudi !") to "Make a note",
            Launch.shared("chat") to "chat",
        )) {
            runBlocking { app.container.settings.update { Settings(animations = false, deckVersions = it.deckVersions) } }
            var launch by mutableStateOf<Launch?>(shared)
            runDesktopComposeUiTest(width = 412, height = 1200) {
                setContent { Screens(app, launch = launch, onLaunchHandled = { launch = null }) }
                waitFor("Bienvenue")
                waitUntil(timeoutMillis = 30_000) { launch == null }
                assertFalse(shows(page, substring = true))
                click("Skip")
                waitUntil("“$page” opens", 60_000) { shows(page, substring = true) }
                assertFalse(shows("Skip the tour"), "the tour waits")
                click(if (page == "Make a note") "Cancel" else if (page == "chat") "Back" else "Close")
                waitFor("Skip the tour")
                click("Skip the tour")
                waitForIdle()
            }
            runDesktopComposeUiTest(width = 412, height = 1200) {
                setContent { Screens(app, launch = null, onLaunchHandled = {}) }
                waitFor("Something else")
                waitForIdle()
                assertFalse(shows(page, substring = true), "it opens once")
            }
        }
    }

    /** With animations, setup's last page stays in sight for a moment, and the shared text and the tour wait for it. */
    @Test
    fun whatIsSharedBeforeSetupOpensAfterItWithAnimationsToo() = withApp { app ->
        runBlocking { app.container.settings.update { it.copy(animations = true) } }
        var launch by mutableStateOf<Launch?>(Launch.shared(sharedText))
        runDesktopComposeUiTest(width = 412, height = 1200) {
            setContent { Screens(app, launch = launch, onLaunchHandled = { launch = null }) }
            waitFor("Bienvenue")
            waitUntil(timeoutMillis = 30_000) { launch == null }
            click("Skip")
            waitFor("Une fin de semaine")
            waitForIdle()
            assertFalse(shows("Skip the tour"), "the tour waits")
            assertFalse(shows("Bienvenue"), "setup has gone")
            click("Close")
            waitFor("Skip the tour")
            assertEquals(emptyList(), app.container.waitingTexts.current.value)
        }
    }

    @Test
    fun whatWasSharedWaitsWhenTheAppIsClosedPartwayThroughSetup() = withApp { app ->
        var launch by mutableStateOf<Launch?>(Launch.shared(sharedRoutine))
        runDesktopComposeUiTest(width = 412, height = 1200) {
            setContent { Screens(app, launch = launch, onLaunchHandled = { launch = null }) }
            click("Continue")
            waitUntil(timeoutMillis = 30_000) { launch == null }
        }
        withDesktopApp({ it.copy(animations = false) }, folder = closedAndCopied(app)) { again ->
            runDesktopComposeUiTest(width = 412, height = 1200) {
                setContent { Screens(again, launch = null, onLaunchHandled = {}) }
                click("Continue")
                click("Try a first card")
                click("Show answer")
                click("Good", substring = true)
                waitFor("That’s your first card")
                assertFalse(shows("Avant le voyage"))
            }
            // The first word is saved by now, so the app starts on Today.
            withDesktopApp({ it }, folder = closedAndCopied(again)) { last ->
                runDesktopComposeUiTest(width = 412, height = 1200) {
                    setContent { Screens(last, launch = null, onLaunchHandled = {}) }
                    waitFor("Avant le voyage")
                }
            }
        }
    }

    @Test
    fun everythingSharedDuringSetupOpensOneAfterTheOther() = withApp { app ->
        var launch by mutableStateOf<Launch?>(Launch.shared(sharedRoutine))
        runDesktopComposeUiTest(width = 412, height = 1200) {
            setContent { Screens(app, launch = launch, onLaunchHandled = { launch = null }) }
            fun share(next: Launch) {
                launch = next
                waitUntil(timeoutMillis = 30_000) { launch == null }
            }
            click("Continue")
            // Sent again, by someone who saw only setup the first time.
            share(Launch.shared(sharedRoutine))
            // A shortcut has nothing to lose.
            share(Launch.Study)
            click("Try a first card")
            click("Show answer")
            click("Good", substring = true)
            waitFor("That’s your first card")
            // The app counts as set up by now, but this page is still part of setup.
            share(Launch.shared(sharedText))
            waitForIdle()
            assertTrue(shows("That’s your first card"))
            click("Go to Today")
            waitFor("Avant le voyage")
            assertFalse(shows("Une fin de semaine"))
            click("Close")
            waitFor("Une fin de semaine")
            click("Close")
            waitFor("Skip the tour")
            assertEquals(emptyList(), app.container.waitingTexts.current.value)
        }
    }

    @Test
    fun theFirstPageSaysThatSomethingSharedWaits() = withApp { app ->
        val line = "What you shared will open once setup is done."
        var launch by mutableStateOf<Launch?>(null)
        runDesktopComposeUiTest(width = 412, height = 867) {
            setContent { Screens(app, launch = launch, onLaunchHandled = { launch = null }) }
            waitFor("Bienvenue")
            waitForIdle()
            assertFalse(shows(line))
            launch = Launch.Study
            waitUntil(timeoutMillis = 30_000) { launch == null }
            waitForIdle()
            assertFalse(shows(line), "nothing was shared")
            launch = Launch.shared(sharedRoutine)
            waitFor(line)
            // It came while the page was open, so a screen reader says it.
            onAllNodes(named(line)).onFirst().assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
        }
    }

    @Test
    fun aResetForgetsWhatWaits() = withApp { app ->
        app.container.waitingTexts.add(WaitingText(SharedKind.Message, sharedRoutine))
        runBlocking { app.container.resetEverything() }
        assertEquals(emptyList(), app.container.waitingTexts.current.value)
    }

    @Test
    fun whatWasSharedComesBeforeWhatHasMovedAfterARestore() = withApp { app ->
        val backup = File(Files.createTempDirectory("backup").toFile(), "mine.ouilearn")
        runBlocking {
            app.container.settings.update { it.copy(onboarded = true, startLevel = Level.B2, movedSeen = false) }
            app.container.backups.export(backup.absolutePath, null)
            app.container.resetEverything()
            withTimeout(60_000) { app.container.deckReady.first { it } }
            app.container.settings.update { it.copy(animations = false) }
        }
        var launch by mutableStateOf<Launch?>(Launch.shared(sharedRoutine))
        runDesktopComposeUiTest(width = 412, height = 1200) {
            setContent {
                CompositionLocalProvider(LocalOpenDialog provides { backup.absolutePath }) { Screens(app, launch = launch, onLaunchHandled = { launch = null }) }
            }
            click("I have a backup")
            waitFor("Avant le voyage")
            assertFalse(settings(app).movedSeen)
            assertEquals(Level.B2, settings(app).startLevel)
            click("Close")
            waitFor("A few things have moved")
        }
    }

    private fun settings(app: DesktopApp) = runBlocking { app.container.settings.current() }

    /** The data of [app] once it has quit, for a second start: a process can open a settings file only once. */
    private fun closedAndCopied(app: DesktopApp): File {
        app.container.quit()
        return Files.createTempDirectory("ouilearn").toFile().also { app.folder.copyRecursively(it, overwrite = true) }
    }

    private val sharedRoutine =
        "Avant le voyage\n\n" + RoutineCode.write(Routine(name = "Avant le voyage", items = listOf(RoutineItem(RoutineKind.LeOuLa, 15))))

    private val sharedText =
        "Bonjour,\n\n" + OwnTextForm.write(OwnText("Une fin de semaine", listOf(OwnParagraph("Samedi matin, nous avons pris l’autobus pour Québec."))))

    private fun reviews(app: DesktopApp) = runBlocking { app.container.stats.overview().first().totalReviews }

    private suspend fun learn(app: DesktopApp, cards: Int, rating: Rating = Rating.Again) {
        val settings = app.container.settings.current()
        app.container.study.buildQueue(settings).filter { it.lastReview == null }.distinctBy { it.entryId }.take(cards)
            .forEach { app.container.study.grade(it, rating, settings, 5_000) }
    }

    private fun named(text: String, substring: Boolean = false) = hasText(text, substring) or hasContentDescription(text, substring)

    private fun DesktopComposeUiTest.shows(text: String, substring: Boolean = false) =
        onAllNodes(named(text, substring)).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()

    private fun DesktopComposeUiTest.waitFor(vararg texts: String) = waitUntil("one of ${texts.toList()} shows", 60_000) { texts.any { shows(it) } }

    private fun DesktopComposeUiTest.click(text: String, substring: Boolean = false) {
        val button = named(text, substring) and hasClickAction()
        waitUntil("“$text” can be clicked", 60_000) { onAllNodes(button).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty() }
        onAllNodes(button).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
    }

    /** Clicks [text], and once [until] shows, clicks [then] on the page that is still sliding away. */
    private fun DesktopComposeUiTest.tapWhilePagesMove(text: String, until: String, then: String) {
        fun tap(label: String) = onAllNodes(named(label, substring = true) and hasClickAction()).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        mainClock.autoAdvance = false
        tap(text)
        val end = System.currentTimeMillis() + 60_000
        while (!shows(until)) {
            assertTrue(System.currentTimeMillis() < end, "“$until” never came")
            mainClock.advanceTimeByFrame()
            Thread.sleep(5)
        }
        assertTrue(shows(then, substring = true), "the page with “$then” has gone already")
        tap(then)
        mainClock.autoAdvance = true
        waitForIdle()
    }

    private fun DesktopComposeUiTest.key(key: Key) {
        onAllNodes(isRoot()).onFirst().performKeyInput { pressKey(key) }
        waitForIdle()
    }

    /** A fresh start: the deck is ready, and setup isn't done. */
    private fun withApp(test: (DesktopApp) -> Unit) = withDesktopApp({ it.copy(animations = false) }, test = test)
}
