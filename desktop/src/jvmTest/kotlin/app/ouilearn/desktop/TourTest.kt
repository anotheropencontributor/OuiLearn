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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import app.ouilearn.data.Settings
import app.ouilearn.ui.Launch
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.ui.components.PagesReading
import app.ouilearn.ui.platform.LocalOpenedBackup
import app.ouilearn.ui.platform.OpenedBackup
import app.ouilearn.ui.theme.OuiLearnTheme
import app.ouilearn.ui.tutorial.TutorialDialog
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/** The tabs the tour opens behind its card. */
@OptIn(ExperimentalTestApi::class)
class TourTest {
    /** The tab follows its page a frame later, and saving that the tour is over takes a moment. */
    @Test
    fun noTabOpensOnceTheTourIsOver() = runDesktopComposeUiTest(width = 412, height = 867) {
        val opened = mutableListOf<Int>()
        setContent { TutorialDialog(onDone = {}, onShowTab = { opened += it }) }
        waitForIdle()
        mainClock.autoAdvance = false
        onNode(hasText("Next")).performClick()
        mainClock.advanceTimeBy(1_000)
        assertEquals(listOf(0, 0), opened)
        onNode(hasText("Next")).performClick()
        onNode(hasContentDescription("Skip the tour")).performClick()
        mainClock.advanceTimeBy(1_000)
        assertEquals(listOf(0, 0, 1, 0), opened)
    }

    /** The text scrolls where a small phone with large text has no room for it, and the buttons under it stay whole. */
    @Test
    fun theButtonsStayOnASmallPhoneWithLargeText() = runDesktopComposeUiTest(width = 320, height = 480) {
        setContent { CompositionLocalProvider(LocalDensity provides Density(1f, fontScale = 2f)) { TutorialDialog(onDone = {}) } }
        repeat(2) {
            for (button in listOf(hasText("Next"), hasContentDescription("Skip the tour"))) {
                val at = onNode(button).fetchSemanticsNode().boundsInRoot
                assertTrue(at.height >= 48f && at.bottom <= 480f, "a button is at $at")
            }
            onNode(hasText("Next")).performClick()
            waitForIdle()
        }
    }

    /** Whatever moment the tour ends in, the one a tab opens in too, it ends on Today. */
    @Test
    fun theTourAlwaysEndsOnToday() = runDesktopComposeUiTest(width = 412, height = 867) {
        val opened = mutableListOf<Int>()
        var tour by mutableIntStateOf(0)
        setContent { key(tour) { TutorialDialog(onDone = {}, onShowTab = { opened += it }) } }
        for (frames in 0..20) {
            tour++
            waitForIdle()
            onNode(hasText("Next")).performClick()
            waitForIdle()
            mainClock.autoAdvance = false
            onNode(hasText("Next")).performClick()
            repeat(frames) { mainClock.advanceTimeByFrame() }
            onNode(hasContentDescription("Skip the tour")).performClick()
            mainClock.advanceTimeBy(1_000)
            assertEquals(0, opened.last(), "after $frames frames")
            assertTrue(onAllNodes(hasText("Next")).fetchSemanticsNodes(atLeastOneRootRequired = false).isEmpty(), "the card has gone")
            mainClock.autoAdvance = true
        }
    }

    /** A shortcut or a shared text can open its page in the very frame in which the tour goes to a tab. */
    @Test
    fun theTourOpensNoTabOverWhatWasAskedFor() = withDesktopApp({ pastSetup(it).copy(tutorialSeen = false, animations = true, firstDays = false) }) { app ->
        for (frames in 12..18) {
            runDesktopComposeUiTest(width = 412, height = 867) {
                var launch by mutableStateOf<Launch?>(null)
                setContent { Screens(app, launch, onLaunchHandled = { launch = null }) }
                waitUntil(timeoutMillis = 30_000) { onAllNodes(hasText("Next")).fetchSemanticsNodes().isNotEmpty() }
                onNode(hasText("Next")).performClick()
                waitForIdle()
                mainClock.autoAdvance = false
                onNode(hasText("Next")).performClick()
                repeat(frames) { mainClock.advanceTimeByFrame() }
                launch = Launch.About
                mainClock.advanceTimeByFrame()
                mainClock.autoAdvance = true
                waitForIdle()
                assertTrue(onAllNodes(hasText("About OuiLearn")).fetchSemanticsNodes().isNotEmpty(), "after $frames frames")
                assertTrue(onAllNodes(hasContentDescription("Skip the tour")).fetchSemanticsNodes().isEmpty(), "the tour waits")
            }
        }
    }

    /** On a full device the end of the tour can't be saved, and it must not start again each time Today comes back. */
    @Test
    fun theTourStaysOverOnAFullDevice() = withDesktopApp({ pastSetup(it).copy(tutorialSeen = false, animations = false, firstDays = false) }) { app ->
        // Settings are written to a file of this name first, so none can be saved while a folder has it. With
        // something in it, the folder stays when saving is tried again.
        assertTrue(File(app.folder, "settings.preferences_pb.tmp/full").mkdirs())
        runDesktopComposeUiTest(width = 412, height = 867) {
            var launch by mutableStateOf<Launch?>(null)
            setContent { Screens(app, launch, onLaunchHandled = { launch = null }) }
            val skip = hasContentDescription("Skip the tour")
            waitUntil(timeoutMillis = 30_000) { onAllNodes(skip).fetchSemanticsNodes().isNotEmpty() }
            onNode(skip).performClick()
            waitForIdle()
            launch = Launch.About
            waitUntil(timeoutMillis = 30_000) { onAllNodes(hasText("About OuiLearn")).fetchSemanticsNodes().isNotEmpty() }
            onNode(hasContentDescription("Back")).performClick()
            waitForIdle()
            assertTrue(onAllNodes(hasText("About OuiLearn")).fetchSemanticsNodes().isEmpty(), "back on Today")
            assertTrue(onAllNodes(skip).fetchSemanticsNodes().isEmpty(), "the tour is over")
        }
    }

    /**
     * The card stands over the pages, so it goes along with a shortcut, and is where it was after a search.
     * The window's menu hears the shortcuts first and sends them on as requests.
     */
    @Test
    fun aShortcutTurnsTheTourAndASearchLeavesItsPlace() = withDesktopApp({ pastSetup(it).copy(tutorialSeen = false, animations = false, firstDays = false) }) { app ->
        runDesktopComposeUiTest(width = 1280, height = 900) {
            var launch by mutableStateOf<Launch?>(null)
            setContent { Screens(app, launch, onLaunchHandled = { launch = null }) }
            fun shows(page: Int) = onAllNodes(hasText("$page of $TOUR", substring = true)).fetchSemanticsNodes().isNotEmpty()
            fun turnsTo(page: Int) = waitUntil(timeoutMillis = 30_000) { shows(page) }
            turnsTo(1)
            launch = Launch.Page(3)
            turnsTo(5)
            launch = Launch.Page(0)
            turnsTo(1)
            onNode(hasText("Next")).performClick()
            turnsTo(2)
            // Two pages are about Today: it stays on the second.
            launch = Launch.Page(0)
            waitForIdle()
            assertTrue(shows(2))
            launch = Launch.Find
            waitUntil(timeoutMillis = 30_000) { onAllNodes(hasContentDescription("Skip the tour")).fetchSemanticsNodes().isEmpty() }
            onNode(hasContentDescription("Back")).performClick()
            turnsTo(2)
        }
    }

    /** The tabs are built behind the first cards, where no screen reader, key, or test may find them. They take nothing, and nothing waits for them. */
    @Test
    fun theTabsPreparedBehindTheTourStayOutOfReach() = withDesktopApp({ pastSetup(it).copy(tutorialSeen = false, animations = false, firstDays = false) }) { app ->
        runDesktopComposeUiTest(width = 1280, height = 900) {
            val opened = OpenedBackup()
            setContent { CompositionLocalProvider(LocalOpenedBackup provides opened) { Screens(app, null, onLaunchHandled = {}) } }
            waitUntil(timeoutMillis = 30_000) { onAllNodes(hasText("Next")).fetchSemanticsNodes().isNotEmpty() }
            mainClock.autoAdvance = false
            opened.file = "mine.ouilearn"
            // Longer than all four take.
            repeat(40) {
                mainClock.advanceTimeBy(100)
                assertTrue(onAllNodes(hasText("Search settings")).fetchSemanticsNodes().isEmpty(), "Settings can't be found")
                assertFalse(PagesReading.any, "the animations go on")
                assertEquals("mine.ouilearn", opened.file, "the backup waits for the learner's own Settings")
                assertTrue(onAllNodes(hasText("1 of $TOUR", substring = true)).fetchSemanticsNodes().isNotEmpty(), "the tour is where it was")
            }
            mainClock.autoAdvance = true
            onNode(hasText("Next")).performClick()
            waitUntil(timeoutMillis = 30_000) { onAllNodes(hasText("2 of $TOUR", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        }
    }

    /** Settings would take it while the tour is about to open another tab, and the question would be gone with it. */
    @Test
    fun aBackupThatOpensTheAppIsAskedAboutAfterTheTour() = withDesktopApp({ pastSetup(it).copy(tutorialSeen = false, animations = false) }) { app ->
        val backup = File(Files.createTempDirectory("backup").toFile(), "mine.ouilearn")
        runBlocking { app.container.backups.export(backup.path, null) }
        runDesktopComposeUiTest(width = 412, height = 867) {
            val opened = OpenedBackup().apply { file = backup.path }
            var launch by mutableStateOf<Launch?>(Launch.Page(4))
            setContent { CompositionLocalProvider(LocalOpenedBackup provides opened) { Screens(app, launch, onLaunchHandled = { launch = null }) } }
            waitUntil(timeoutMillis = 30_000) { onAllNodes(hasContentDescription("Skip the tour")).fetchSemanticsNodes().isNotEmpty() && launch == null }
            waitForIdle()
            assertEquals(backup.path, opened.file)
            onNode(hasContentDescription("Skip the tour")).performClick()
            waitUntil(timeoutMillis = 30_000) { onAllNodes(hasText("Replace progress on this device?")).fetchSemanticsNodes().isNotEmpty() }
        }
    }

    /** On a phone on its side the longest text left no room for the buttons under it. */
    @Test
    fun theButtonsShowInALowWindow() {
        val tab = Rect(0f, 20f, 200f, 76f)
        for (beside in listOf(false, true)) {
            runDesktopComposeUiTest(width = 915, height = 412) {
                setContent {
                    OuiLearnTheme(Settings()) {
                        CompositionLocalProvider(LocalWideLayout provides true) { TutorialDialog(onDone = {}, tabAt = { tab.takeIf { beside } }) }
                    }
                }
                repeat(TOUR - 1) { page ->
                    waitForIdle()
                    val next = onNode(hasText("Next")).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
                    assertTrue(next.height >= 48f && next.bottom <= 412f - 16f, "page ${page + 1}, beside its tab: $beside, $next")
                    val top = onNode(hasText("${page + 1} of $TOUR")).fetchSemanticsNode().boundsInRoot.top
                    assertTrue(top >= 16f, "page ${page + 1}, beside its tab: $beside, $top")
                    onNode(hasText("Next")).performClick()
                }
            }
        }
    }

    private companion object {
        const val TOUR = 7
    }
}
