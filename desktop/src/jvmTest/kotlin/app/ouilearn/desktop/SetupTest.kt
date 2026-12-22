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
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.srs.Rating
import app.ouilearn.data.Settings
import app.ouilearn.ui.AppLanguage
import app.ouilearn.ui.Launch
import app.ouilearn.ui.platform.LocalOpenDialog
import app.ouilearn.ui.platform.LocalOpenedBackup
import app.ouilearn.ui.platform.OpenedBackup
import java.io.File
import java.nio.file.Files
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout

/** Setup from the first page to Today, and the page about what has moved for people who knew the app before 2.0.0. */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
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
        val toWord: DesktopComposeUiTest.() -> Unit = { toLevel(); click("Learn my first word"); waitFor("Show answer") }
        val toAnswer: DesktopComposeUiTest.() -> Unit = { toWord(); click("Show answer"); waitFor("How well did you know it?") }
        withApp { app ->
            for (way in listOf({ }, toLevel, toCheck, toWord, toAnswer)) {
                runBlocking { app.container.settings.update { Settings(animations = false, deckVersions = it.deckVersions) } }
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
            assertTrue(shows("bonjour", substring = true), "a beginner starts with bonjour")
            assertEquals(false, settings(app).onboarded, "nothing is saved yet")
            key(Key.Spacebar)
            waitFor("How well did you know it?")
            key(Key.Three)
            waitFor("That’s your first word")
            assertTrue(shows("« Bonjour » comes back in a few minutes", substring = true))
            assertFalse(shows("Skip"))
            assertEquals(skipped(app), settings(app))
            assertEquals(1, reviews(app))

            click("Light")
            click("Remind me each day")
            waitUntil(timeoutMillis = 10_000) { settings(app).remindersEnabled }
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
            click("Learn my first word")
            click("Show answer")
            click("Good", substring = true)
            waitFor("That’s your first word")
            waitForIdle()
            assertFalse(shows("Skip the tour"), "the page after the first word comes first")
            click("Go to Today")
            waitFor("Your daily plan")
            click("Next")
            waitFor("How to answer")
            click("Skip the tour")
            waitUntil(timeoutMillis = 10_000) { settings(app).tutorialSeen && !shows("Skip the tour") }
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
            assertTrue(settings(app).tutorialSeen)
        }
    }

    @Test
    fun aWordFromTheLearnersOwnLevel() = withApp { app ->
        runDesktopComposeUiTest(width = 1440, height = 900) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Continue")
            click("I’m comfortable")
            click("Learn my first word")
            waitFor("Show answer")
            assertTrue(shows("B2"))
            click("Show answer")
            click("Easy", substring = true)
            waitFor("That’s your first word")
            assertTrue(shows("comes back in", substring = true) && !shows("a few minutes", substring = true))
        }
    }

    @Test
    fun closingHalfwaySavesNothing() = withApp { app ->
        runDesktopComposeUiTest(width = 412, height = 867) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Québec")
            click("Continue")
            click("I’m fluent")
            click("Learn my first word")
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
            waitUntil(timeoutMillis = 10_000) { !shows("Your answers suggest", substring = true) }

            click("Not sure? Check with a few words")
            waitFor("Page 1 of 3, from easy to hard")
            val words = runBlocking { app.container.content.vocabularyCheck() }.words.associateBy { it.id }
            val shown = runBlocking { app.container.deck.getAll(words.keys.toList()) }.filterKeys { shows(words.getValue(it).term, substring = true) }
            assertTrue(shown.isNotEmpty())
            click("Back")
            waitFor("How much French do you know?")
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
            click("Learn my first word")
            click("Show answer")
            click("Good", substring = true)
            waitFor("That’s your first word")
            opened.file = "/mine.ouilearn"
            waitForIdle()
            assertTrue(shows("That’s your first word"))
            assertEquals("/mine.ouilearn", opened.file, "Settings asks about it, as it would replace the first word")
        }
    }

    @Test
    fun aFileThatIsNoBackupIsSaid() = withApp { app ->
        val file = File(Files.createTempDirectory("backup").toFile(), "notes.txt").apply { writeText("bonjour") }
        runDesktopComposeUiTest(width = 412, height = 867) {
            setContent { CompositionLocalProvider(LocalOpenDialog provides { file.absolutePath }) { Screens(app, launch = null, onLaunchHandled = {}) } }
            click("I have a backup")
            waitUntil(timeoutMillis = 10_000) { shows("backup", substring = true) && !shows("Restoring your backup") }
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
            waitUntil(timeoutMillis = 10_000) { settings(app).movedSeen }
            val (known, started) = runBlocking { app.container.stats.wordsKnown() to app.container.stats.wordsStarted() }
            assertTrue(known < started, "$known of $started")
            waitUntil(timeoutMillis = 10_000) { shows("$known of the $started you’ve started", substring = true) }
            click("Open: Situations are in Browse")
            waitUntil(timeoutMillis = 10_000) { !shows("A few things have moved") }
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
        before.container.close()
        val copy = Files.createTempDirectory("ouilearn").toFile()
        before.folder.copyRecursively(copy, overwrite = true)
        val app = DesktopApp(copy, "test")
        try {
            runDesktopComposeUiTest(width = 412, height = 1200) {
                setContent { Screens(app, launch = null, onLaunchHandled = {}) }
                waitFor("A few things have moved")
                waitUntil(timeoutMillis = 10_000) { settings(app).movedSeen }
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
            Thread.sleep(500)
            app.container.close()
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
        }

        runBlocking { app.container.settings.update { it.copy(movedSeen = false) } }
        launch = Launch.Keep("Bonjour à tous,\nà jeudi !")
        runDesktopComposeUiTest(width = 412, height = 867) {
            setContent { Screens(app, launch = launch, onLaunchHandled = { launch = null }) }
            waitFor("Make a note")
            waitForIdle()
            assertFalse(settings(app).movedSeen, "a shared text is asked about, and nothing opens under it")
        }
    }

    @Test
    fun theFirstWordCountsOnceHoweverOftenItIsTapped() = withApp { app ->
        runBlocking { app.container.settings.update { it.copy(animations = true) } }
        runDesktopComposeUiTest(width = 412, height = 867) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Continue")
            click("Learn my first word")
            click("Show answer")
            waitFor("How well did you know it?")
            tapWhilePagesMove("Good", until = "That’s your first word", then = "Easy")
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
            click("Learn my first word")
            click("Show answer")
            waitFor("Bonjour madame, comment allez-vous?")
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

    private fun settings(app: DesktopApp) = runBlocking { app.container.settings.current() }

    private fun reviews(app: DesktopApp) = runBlocking { app.container.stats.today().first().reviewedToday }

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
    private fun withApp(test: (DesktopApp) -> Unit) {
        // Past setup the pages have a lifecycle, which checks that it is on the main thread; the
        // test runs its composition off the Swing thread.
        Dispatchers.setMain(InPlace)
        val before = Locale.getDefault()
        val app = DesktopApp(Files.createTempDirectory("ouilearn").toFile(), "test")
        try {
            app.languages.defaultOnFirstSetup()
            app.languages.setLanguage(AppLanguage.English)
            app.start()
            runBlocking {
                withTimeout(180_000) { app.container.deckReady.first { it } }
                app.container.settings.update { it.copy(animations = false) }
            }
            test(app)
        } finally {
            // The page just left may still have a query running on another thread, and SQLite
            // crashes the whole test run when its database closes under one.
            Thread.sleep(500)
            app.container.close()
            Locale.setDefault(before)
            Dispatchers.resetMain()
        }
    }
}
