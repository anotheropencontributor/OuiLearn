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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import app.ouilearn.core.text.Punctuation
import app.ouilearn.ui.platform.LocalAppServices
import app.ouilearn.ui.theme.OuiLearnTheme
import java.nio.file.Files
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

/** A trainer, a drill, or a lesson on its page over the real decks, and what a learner does there. */
@OptIn(ExperimentalTestApi::class)
abstract class RoundTests {
    private val before = Locale.getDefault()
    protected val container = DesktopContainer(Files.createTempDirectory("ouilearn").toFile(), "test")

    /** False while the page is away, as in a rotation: what it saved is all it comes back with. */
    private var open by mutableStateOf(true)

    /** Where the page's view models are. Another one is the app after the system closed it. */
    private var models by mutableStateOf(Models())

    private class Models : ViewModelStoreOwner {
        override val viewModelStore = ViewModelStore()
    }

    @BeforeTest
    fun setUp() {
        InPlace.useAsMain()
        Locale.setDefault(Locale.UK)
        container.start()
        runBlocking {
            withTimeout(180_000) { container.deckReady.first { it } }
            container.settings.update { it.copy(onboarded = true, tutorialSeen = true, animations = false, soundEffects = false) }
        }
    }

    @AfterTest
    fun tearDown() {
        container.quit()
        Locale.setDefault(before)
    }

    protected fun play(page: @Composable () -> Unit, width: Int = 400, height: Int = 1000, test: DesktopComposeUiTest.() -> Unit) = runDesktopComposeUiTest(width = width, height = height) {
        val settings = runBlocking { container.settings.current() }
        setContent {
            CompositionLocalProvider(LocalAppServices provides container, LocalViewModelStoreOwner provides models) {
                OuiLearnTheme(settings) {
                    val kept = rememberSaveableStateHolder()
                    if (open) kept.SaveableStateProvider("page") { page() }
                }
            }
        }
        test()
    }

    protected fun DesktopComposeUiTest.leaveAndComeBack(closed: Boolean = false, meanwhile: suspend () -> Unit = {}) {
        open = false
        waitForIdle()
        if (closed) models = Models()
        runBlocking { meanwhile() }
        open = true
        waitForIdle()
    }

    protected fun DesktopComposeUiTest.shows(text: String) = onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()

    private fun button(text: String) = hasClickAction() and SemanticsMatcher("shows $text") { node ->
        node.config.getOrNull(SemanticsProperties.Text).orEmpty().any { plain(it.text) == plain(text) }
    }

    protected fun DesktopComposeUiTest.press(text: String) {
        onAllNodes(button(text)).onFirst().performClick()
    }

    /** Puts [words] in the sentence in turn. Those left to pick are under it, so a word that comes twice is the last one on the page. */
    protected fun DesktopComposeUiTest.place(words: List<String>) = words.forEach {
        onAllNodes(button(it)).onLast().performClick()
        waitForIdle()
    }

    protected fun DesktopComposeUiTest.startLesson(button: String) {
        scrollPastTheWords(hasText(button))
        press(button)
    }

    /** A question as a screen reader has it, with a pause for its gap. The English before an arrow is on a line of its own. */
    protected fun heardAs(prompt: String) = plain(prompt.substringAfter("→ ").replace("___", "…"))

    /** A text from the decks and the same text on a page, in one form: pages have typographic quotes, their own spaces, and a slash for a comma after ? or !. */
    protected fun plain(text: String) =
        Punctuation.typographic(text).filter { it.category != CharCategory.FORMAT }.replace(Regex("[\\u00A0\\u202F]"), " ").replace(Regex("(?<=[?!]), "), "/").replace(" / ", "/")

    /** Every text on the page. */
    protected fun DesktopComposeUiTest.texts(): List<String> =
        onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text), useUnmergedTree = true).fetchSemanticsNodes()
            .flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }.map { plain(it.text) }
}
