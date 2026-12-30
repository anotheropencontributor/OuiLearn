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

import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Gender
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.data.Settings
import app.ouilearn.data.StudyDirections
import app.ouilearn.ui.Launch
import app.ouilearn.ui.components.WordSheet
import app.ouilearn.ui.components.WordSheetUi
import app.ouilearn.ui.components.WordStatus
import app.ouilearn.ui.theme.OuiLearnTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/** The tags of a card stand together in one row under its word, and in the same order on both sides. */
@OptIn(ExperimentalTestApi::class)
class CardTagsTest {
    @Test
    fun aNewWordHasItsTagsInOneRowUnderIt() = study(StudyDirections.FrenchToEnglish) {
        val word = waitForNode("une balayeuse")
        val tags = tags()
        assertEquals(ALL, tags.texts())
        assertTrue(tags.boundsInRoot.top >= word.boundsInRoot.bottom, "the tags are at ${tags.boundsInRoot}, the word at ${word.boundsInRoot}")
    }

    /** The gender would give the article away. Once the answer is there, the row is under it, and nowhere else. */
    @Test
    fun theGenderWaitsForTheAnswer() = study(StudyDirections.EnglishToFrench) {
        waitForNode("New")
        assertEquals(ALL - "f.", tags().texts())
        onAllNodes(hasText("Show answer") and hasClickAction()).onFirst().performClick()
        val word = waitForNode("une balayeuse")
        waitForIdle()
        val tags = tags()
        assertEquals(ALL, tags.texts())
        assertTrue(tags.boundsInRoot.top >= word.boundsInRoot.bottom, "the tags are at ${tags.boundsInRoot}, the word at ${word.boundsInRoot}")
    }

    /** The sheet of a tapped word says "nom · noun", as its page does, and not only that it is a word. */
    @Test
    fun theSheetOfAWordHasTheTagsOfItsCard() = runDesktopComposeUiTest(width = 412, height = 915) {
        val entry = Entry(id = "x", type = EntryType.Word, level = Level.B1, term = "balayeuse", en = listOf("vacuum cleaner"), pos = "nom", gender = Gender.Feminine, region = Region.Quebec)
        setContent {
            OuiLearnTheme(Settings()) {
                WordSheet(WordSheetUi(id = "x", term = "balayeuse", gloss = "vacuum cleaner", entry = entry, status = WordStatus.New), Region.All, {}, {}, {}, null, null)
            }
        }
        waitForNode("B1")
        assertEquals(listOf("B1", "Québec", "f.", "nom · noun"), onAllNodes(hasText("B1")).onFirst().fetchSemanticsNode().texts())
    }

    private fun study(directions: StudyDirections, test: DesktopComposeUiTest.() -> Unit) = withDesktopApp({ pastSetup(it).copy(directions = directions) }) { app ->
        runBlocking { app.container.study.prioritise("qc-balayeuse") }
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = Launch.Study, onLaunchHandled = {}) }
            test()
        }
    }

    /** The only node with New in it: a screen reader reads the row in one go. */
    private fun DesktopComposeUiTest.tags(): SemanticsNode = onAllNodes(hasText("New")).fetchSemanticsNodes().single()

    private fun SemanticsNode.texts(): List<String> = config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }

    private fun DesktopComposeUiTest.waitForNode(text: String): SemanticsNode {
        waitUntil(timeoutMillis = 30_000) { onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty() }
        return onAllNodes(hasText(text)).onFirst().fetchSemanticsNode()
    }

    private companion object {
        val ALL = listOf("New", "B1", "Québec", "familier · casual", "f.", "nom · noun")
    }
}
