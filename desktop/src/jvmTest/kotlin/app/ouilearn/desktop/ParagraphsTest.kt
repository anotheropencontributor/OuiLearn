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

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import app.ouilearn.ui.reading.ReadingScreen
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/** The paragraphs of a text stand as far from each other whether they take one line or more. */
@OptIn(ExperimentalTestApi::class)
class ParagraphsTest : RoundTests() {
    @Test
    fun paragraphsOfOneLineStandNoFurtherApart() {
        val text = runBlocking { container.content.reading() }.texts.first { it.title == "La grenouille et le bœuf" }
        val starts = text.paragraphs.map { plain(it.fr) }
        play({ ReadingScreen(text.id, {}, {}, {}, {}) }, width = 640, height = 1400) {
            waitUntil("the text", 30_000) { found(starts).size == starts.size }
            val gaps = found(starts).zipWithNext { (_, end), (start, _) -> start - end }
            assertTrue(gaps.max() - gaps.min() <= 8f, "$gaps")
        }
    }

    /** Where each of [paragraphs] starts and ends. */
    private fun DesktopComposeUiTest.found(paragraphs: List<String>): List<Pair<Float, Float>> {
        val nodes = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text), useUnmergedTree = true).fetchSemanticsNodes()
        return paragraphs.mapNotNull { paragraph ->
            nodes.firstOrNull { node -> node.config.getOrNull(SemanticsProperties.Text).orEmpty().any { plain(it.text) == paragraph } }
                ?.let { it.positionInRoot.y to it.positionInRoot.y + it.size.height }
        }
    }
}
