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
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.assertTouchWidthIsEqualTo
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import app.ouilearn.core.srs.Rating
import app.ouilearn.data.RateOffer
import app.ouilearn.ui.platform.AppServices
import app.ouilearn.ui.platform.Store
import app.ouilearn.ui.platform.StoreListing
import app.ouilearn.ui.platform.nowMillis
import java.awt.datatransfer.DataFlavor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/** The card over the list in Settings that says the app can be rated, and the rows under Help and about to rate and to share it. */
@OptIn(ExperimentalTestApi::class)
class RateCardTest {
    private class Listing(override val store: Store) : StoreListing {
        override val page = "https://example.org/ouilearn"
        var opened = 0

        override fun rate() {
            opened++
        }
    }

    private val card = "You can leave a rating or a review"

    private val DesktopApp.answered get() = runBlocking { container.settings.current() }.declinedOffers

    private fun DesktopApp.studied(vararg ago: Int) = runBlocking {
        val s = container.settings.current()
        for (n in ago) {
            val then = nowMillis() - n * 86_400_000L
            container.study.grade(container.study.buildQueue(s, now = then).first(), Rating.Easy, s, 2_000, then)
        }
    }

    private fun DesktopApp.from(listing: StoreListing?): AppServices = object : AppServices by container {
        override val storeListing = listing
    }

    private fun DesktopComposeUiTest.shows(text: String) = onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()

    private fun DesktopComposeUiTest.waitFor(text: String) = waitUntil(text, 30_000) { shows(text) }

    private fun DesktopComposeUiTest.click(name: String) {
        val button = (hasText(name) or hasContentDescription(name)) and hasClickAction()
        waitUntil(name, 30_000) { onAllNodes(button).fetchSemanticsNodes().isNotEmpty() }
        onAllNodes(button).onFirst().performSemanticsAction(SemanticsActions.OnClick)
    }

    /** The name of a button with the focus shows in a window of its own, so there can be two. */
    private fun DesktopComposeUiTest.press(key: Key) {
        onAllNodes(isRoot()).onFirst().performKeyInput { pressKey(key) }
        waitForIdle()
    }

    /** Opens Settings in a window as wide as a phone, or as a computer's. */
    private fun settings(services: AppServices, wide: Boolean = false, clipboard: Clipboard? = null, test: DesktopComposeUiTest.() -> Unit) =
        runDesktopComposeUiTest(width = if (wide) 1280 else 412, height = 915) {
            setContent {
                CompositionLocalProvider(LocalClipboard provides (clipboard ?: LocalClipboard.current)) { AppScreens(services, launch = null, onLaunchHandled = {}) }
            }
            click("Settings")
            waitFor("Help and about")
            test()
        }

    @Test
    fun closingItPutsItAwayForGood() = withDesktopApp { app ->
        app.studied(8, 1)
        val listing = Listing(Store.GooglePlay)
        settings(app.from(listing)) {
            waitFor(card)
            onNode(hasContentDescription("Close")).assertTouchWidthIsEqualTo(48.dp).assertTouchHeightIsEqualTo(48.dp)
            click("Close")
            waitUntil(timeoutMillis = 30_000) { !shows(card) }
            waitUntil(timeoutMillis = 30_000) { RateOffer.KEY in app.answered }
            click("Help and about")
            click("Rate OuiLearn")
            waitUntil(timeoutMillis = 30_000) { listing.opened == 1 }
        }
        settings(app.from(listing)) { assertFalse(shows(card)) }
    }

    @Test
    fun itsButtonOpensTheStoreAndPutsItAway() = withDesktopApp { app ->
        app.studied(8, 1)
        val listing = Listing(Store.MicrosoftStore)
        settings(app.from(listing), wide = true) {
            waitFor(card)
            click("Open the Microsoft Store")
            waitUntil(timeoutMillis = 30_000) { !shows(card) }
            assertEquals(1, listing.opened)
            waitUntil(timeoutMillis = 30_000) { app.answered == setOf("rate") }
        }
    }

    /** Whoever has rated the app from the row knows the way. */
    @Test
    fun theRowAnswersItToo() = withDesktopApp { app ->
        settings(app.from(Listing(Store.GooglePlay))) {
            assertFalse(shows(card), "there is nothing to rate on the first day")
            click("Help and about")
            click("Rate OuiLearn")
            waitUntil(timeoutMillis = 30_000) { RateOffer.KEY in app.answered }
        }
    }

    @Test
    fun aCopyFromElsewhereHasNeither() = withDesktopApp { app ->
        app.studied(8, 1)
        settings(app.from(null)) {
            assertFalse(shows(card))
            click("Help and about")
            waitFor("Report a bug")
            assertFalse(shows("Rate OuiLearn"))
        }
    }

    /** A computer has no share menu. */
    @Test
    fun shareCopiesALinkToWhereTheCopyCameFrom() = withDesktopApp { app ->
        for ((listing, link) in listOf(Listing(Store.MicrosoftStore) to "https://example.org/ouilearn", null to "https://github.com/anotheropencontributor/OuiLearn")) {
            val system = java.awt.datatransfer.Clipboard("test")
            val clipboard = object : Clipboard {
                override suspend fun getClipEntry(): ClipEntry? = null
                override suspend fun setClipEntry(clipEntry: ClipEntry?) = Unit
                override val nativeClipboard = system
            }
            settings(app.from(listing), clipboard = clipboard) {
                click("Help and about")
                click("Share OuiLearn")
                waitFor("Message copied")
                assertEquals("OuiLearn is a free app for learning French: $link", system.getData(DataFlavor.stringFlavor))
            }
        }
    }

    /** Someone who closes it with the keyboard goes on from the first folder, on a phone and beside an open folder. */
    @Test
    fun theFocusGoesOnToTheList() {
        for (wide in listOf(false, true)) withDesktopApp { app ->
            app.studied(8, 1)
            settings(app.from(Listing(Store.GooglePlay)), wide) {
                waitFor(card)
                val close = hasContentDescription("Close") and isFocused()
                var presses = 0
                while (onAllNodes(close).fetchSemanticsNodes().isEmpty()) {
                    assertTrue(presses++ < 40, "Tab doesn't reach Close")
                    press(Key.Tab)
                }
                press(Key.Enter)
                waitUntil(timeoutMillis = 30_000) { !shows(card) }
                waitUntil("the first folder has the focus", 30_000) { onAllNodes(hasText("General", substring = true) and isFocused()).fetchSemanticsNodes().isNotEmpty() }
            }
        }
    }
}
