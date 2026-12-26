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

package app.ouilearn.ui

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Level
import app.ouilearn.data.Settings
import app.ouilearn.ui.components.Headword
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A long word gets smaller to stay on one line, at whatever width and screen density, and never loses its end. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HeadwordTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    @Test
    @Config(sdk = [26], qualifiers = "w411dp-h731dp-210dpi", application = Application::class)
    fun wholeOnACoarseScreen() = wholeAtEveryWidth()

    @Test
    @Config(sdk = [36], qualifiers = "w411dp-h731dp-xhdpi", application = Application::class)
    fun wholeOnAFineScreen() = wholeAtEveryWidth()

    private fun wholeAtEveryWidth() {
        val widths = 320..410 step 3
        Robolectric.buildActivity(ComponentActivity::class.java).setup().get().setContent {
            MaterialTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    WORDS.forEach { word ->
                        widths.forEach { width ->
                            Box(Modifier.requiredWidth(width.dp)) { Headword(Entry(word, EntryType.Word, Level.A1, word, listOf("meaning")), Settings(), {}) }
                        }
                    }
                }
            }
        }
        WORDS.forEach { word ->
            val cut = compose.onAllNodes(hasText(word)).fetchSemanticsNodes().mapIndexedNotNull { i, node ->
                val layout = mutableListOf<TextLayoutResult>().also { node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(it) }.single()
                val lastLine = layout.lineCount - 1
                val shown = layout.getLineEnd(lastLine, visibleEnd = true) == word.length && layout.getLineRight(lastLine) - layout.getLineLeft(lastLine) <= layout.size.width
                "${widths.elementAt(i)} dp".takeIf { !shown }
            }
            assertEquals("$word is cut at", emptyList<String>(), cut)
        }
    }

    private companion object {
        val WORDS = listOf("heureux/heureuse", "malheureux/malheureuse", "consciencieux/consciencieuse", "être en (beau) fusil")
    }
}
