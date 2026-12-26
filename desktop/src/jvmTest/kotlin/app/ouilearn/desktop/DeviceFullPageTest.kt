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

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import app.ouilearn.data.SPACE_NEEDED_MB
import app.ouilearn.data.Settings
import app.ouilearn.ui.components.DeviceFullPage
import java.io.File
import java.nio.file.Files
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** The page that stands in for the app while the disk is too full, and what opens the app after it. */
@OptIn(ExperimentalTestApi::class)
class DeviceFullPageTest {
    private val before = Locale.getDefault()
    private val folder = Files.createTempDirectory("ouilearn-full").toFile()

    @BeforeTest
    fun english() = Locale.setDefault(Locale.UK)

    @AfterTest
    fun restore() {
        Locale.setDefault(before)
        folder.deleteRecursively()
    }

    private fun ComposeUiTest.liveText(): String? = onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion))
        .fetchSemanticsNode().config[SemanticsProperties.Text].singleOrNull()?.text

    private fun ComposeUiTest.live() = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion)).fetchSemanticsNodes()

    /** Each try shows for a moment, and its words change, so a screen reader says the same answer again. */
    @Test
    fun aTryThatFailsShowsThatItWasMade() = runComposeUiTest {
        var tries = 0
        setContent {
            DeviceFullPage(Settings(), computer = true, warnOfUninstalling = false, retry = { tries++; false })
        }
        waitForIdle()
        // Coming on screen is not a try: the start has just failed.
        assertEquals(0, tries)
        assertTrue(live().isEmpty())
        mainClock.autoAdvance = false
        repeat(2) { n ->
            onNodeWithText("Try again").performClick()
            mainClock.advanceTimeBy(300)
            assertEquals("Checking for space…", liveText())
            // Pressing it meanwhile neither counts nor loses the keyboard's place.
            onNodeWithText("Try again").assertIsEnabled().performClick()
            mainClock.advanceTimeBy(1_500)
            assertEquals("There still isn’t enough space.", liveText())
            assertEquals(n + 1, tries)
        }
    }

    @Test
    fun aPhoneAndAComputerGetTheirOwnWords() = runComposeUiTest {
        var computer by mutableStateOf(true)
        setContent {
            DeviceFullPage(Settings(), computer, warnOfUninstalling = !computer, retry = { false }, openStorageSettings = if (computer) null else ({}))
        }
        onNodeWithText("OuiLearn needs about $SPACE_NEEDED_MB\u00a0MB of free space to open your progress. Nothing is lost.").assertExists()
        onNodeWithText("Your disk is full").assertExists()
        onNodeWithText("Recycle Bin", substring = true).assertExists()
        onNodeWithText("Don’t uninstall", substring = true).assertDoesNotExist()
        onNodeWithText("Open storage settings").assertDoesNotExist()
        computer = false
        onNodeWithText("Your device is full").assertExists()
        onNodeWithText("videos or apps", substring = true).assertExists()
        onNodeWithText("Don’t uninstall", substring = true).assertExists()
        onNodeWithText("Open storage settings").assertExists()
    }

    @Test
    fun aTemporaryFolderThatIsMissingIsNotAFullDisk() {
        assertTrue(libraryFits(File(folder, "missing")))
    }

    @Test
    fun theAppOpensOnceSqliteHasRoomForItsLibrary() = runComposeUiTest {
        var room = false
        val start = DesktopStart(File(folder, "data").apply { mkdirs() }, "test", storeCopy = false, libraryFits = { room })
        assertNull(start.open())
        var app by mutableStateOf<DesktopApp?>(null)
        setContent { if (app == null) StartProblemPage(start) { app = it } }
        waitUntil(timeoutMillis = 30_000) { onAllNodes(hasText("Try again")).fetchSemanticsNodes().isNotEmpty() }
        onNodeWithText("Try again").performClick()
        waitUntil(timeoutMillis = 30_000) { live().isNotEmpty() && liveText() == "There still isn’t enough space." }

        room = true
        onNodeWithText("Try again").performClick()
        waitUntil(timeoutMillis = 30_000) { app != null }
        val opened = assertNotNull(app)
        // The click that also brought the window to the front asks a second time.
        assertSame(opened, start.open())
        // The database must not go while the decks are being installed.
        waitUntil(timeoutMillis = 60_000) { opened.container.deckReady.value }
        opened.notifier.close()
        opened.container.close()
    }
}
