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

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import app.ouilearn.core.deck.Region
import app.ouilearn.ui.components.AnswerChoice
import app.ouilearn.ui.components.ChoiceChip
import app.ouilearn.ui.components.ConnectedChoice
import app.ouilearn.ui.components.ConnectedChoices
import app.ouilearn.ui.components.EndOrUnder
import app.ouilearn.ui.components.GapText
import app.ouilearn.ui.components.LocalRegion
import app.ouilearn.ui.components.MarkedText
import app.ouilearn.ui.components.Panel
import app.ouilearn.ui.components.SelectableText
import app.ouilearn.ui.components.quotesInFrench
import app.ouilearn.ui.components.readAs
import app.ouilearn.ui.components.saidInFrench
import app.ouilearn.ui.components.unfolds
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.Transferable
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** What a computer's keyboard reaches and its screen reader is given. */
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class SpokenTest {
    private val focused = SemanticsMatcher.expectValue(SemanticsProperties.Focused, true)

    private fun ComposeUiTest.tab() {
        onAllNodes(isRoot()).onLast().performKeyInput { pressKey(Key.Tab) }
        waitForIdle()
    }

    @Test
    fun tabGoesOnPastTheTextsBelowTheEndOfAList() = runComposeUiTest {
        setContent {
            Column(Modifier.width(300.dp).height(200.dp)) {
                TextButton(onClick = {}) { Text("Back") }
                LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
                    items(20) { i ->
                        SelectableText { Text("Line $i", Modifier.height(40.dp)) }
                        if (i % 5 == 4) TextButton(onClick = {}) { Text("Listen $i") }
                    }
                }
                TextButton(onClick = {}) { Text("Next") }
            }
        }
        val lines = (0 until 20).flatMap { i -> listOfNotNull("Line $i", if (i % 5 == 4) "Listen $i" else null) }
        for (name in listOf("Back") + lines + "Next") {
            tab()
            onNodeWithText(name).assertIsFocused()
        }
    }

    /** Part of a page read as one text would lose its headings, and its buttons would come after everything they belong to. */
    @Test
    fun aWholePartOfAPageKeepsItsTextsApart() = runComposeUiTest {
        setContent {
            Column {
                TextButton(onClick = {}) { Text("Back") }
                SelectableText(parts = true) {
                    Column {
                        Text("Examples", Modifier.semantics { heading() })
                        Text("Prends ma main.")
                        TextButton(onClick = {}) { Text("Listen") }
                    }
                }
                SelectableText(parts = true) {}
                TextButton(onClick = {}) { Text("Next") }
            }
        }
        for (text in listOf("Examples", "Prends ma main.")) {
            assertEquals(listOf(text), onNodeWithText(text).fetchSemanticsNode().config[SemanticsProperties.Text].map { it.text })
        }
        for (name in listOf("Back", "Listen", "Next")) {
            tab()
            onNodeWithText(name).assertIsFocused()
        }
    }

    @Test
    fun aTextIsStillSelectedWithTheMouseAndCopied() = copies(parts = false)

    @Test
    fun aTextInAPartOfAPageIsSelectedWithTheMouseAndCopied() = copies(parts = true)

    private fun copies(parts: Boolean) = runComposeUiTest {
        var copied: ClipEntry? = null
        val clipboard = object : Clipboard {
            override suspend fun getClipEntry() = copied
            override suspend fun setClipEntry(clipEntry: ClipEntry?) { copied = clipEntry }
            @Suppress("OVERRIDE_DEPRECATION")
            override val nativeClipboard get() = error("not used")
        }
        setContent {
            CompositionLocalProvider(LocalClipboard provides clipboard) {
                SelectableText(parts) { Text("Bonjour", Modifier.testTag("text")) }
            }
        }
        onNodeWithTag("text", useUnmergedTree = true).performMouseInput {
            moveTo(Offset(1f, height / 2f))
            press()
            moveTo(Offset(width - 1f, height / 2f))
            release()
        }
        onRoot().performKeyInput { withKeyDown(commandKey) { pressKey(Key.C) } }
        waitUntil(timeoutMillis = 30_000) { copied != null }
        assertEquals("Bonjour", (copied?.nativeClipEntry as Transferable).getTransferData(DataFlavor.stringFlavor))
    }

    @Test
    fun aScreenReaderFollowsTheFocusOntoConnectedChoices() = runComposeUiTest {
        val icon = ImageVector.Builder("mark", 18.dp, 18.dp, 18f, 18f).build()
        setContent {
            Box(Modifier.width(360.dp)) {
                ConnectedChoices(listOf(ConnectedChoice("Lessons", icon), ConnectedChoice("Reading", icon)), selected = 0, onSelect = {})
            }
        }
        tab()
        onNodeWithContentDescription("Lessons").assertIsFocused()
        tab()
        onNodeWithContentDescription("Reading").assertIsFocused()
        assertEquals(1, onAllNodes(focused).fetchSemanticsNodes().size)
    }

    /** Java's accessibility takes a row's name from its descriptions if it has any, and leaves its text out. */
    @Test
    fun aCountReadAsWordsLeavesTheRowItsName() = runComposeUiTest {
        setContent {
            Panel(onClick = {}) {
                Row {
                    Text("Saying hello")
                    Text("8", Modifier.readAs("8 expressions"))
                }
            }
        }
        val row = onNodeWithText("Saying hello").fetchSemanticsNode()
        assertEquals(listOf("Saying hello", "8 expressions"), row.config[SemanticsProperties.Text].map { it.text })
        assertEquals(null, row.config.getOrNull(SemanticsProperties.ContentDescription))
    }

    /** In an English app a phone's screen reader speaks French only where the text says that it is. */
    @Test
    fun frenchIsMarkedForScreenReaders() = runComposeUiTest {
        var region by mutableStateOf(Region.France)
        setContent {
            CompositionLocalProvider(LocalRegion provides region) {
                Column {
                    AnswerChoice("la maison", 0, answered = false, right = false, wrong = false) {}
                    AnswerChoice("the house", 1, answered = false, right = false, wrong = false, french = false) {}
                    MarkedText("Elle rentre à la maison.", words = null, style = TextStyle.Default, onWord = {})
                }
            }
        }
        fun language(text: String) = onNodeWithText(text).fetchSemanticsNode().config[SemanticsProperties.Text]
            .firstNotNullOfOrNull { part -> part.spanStyles.firstNotNullOfOrNull { it.item.localeList } }?.first()?.toLanguageTag()
        assertEquals("fr-FR", language("la maison"))
        assertEquals("fr-FR", language("Elle rentre à la maison."))
        assertEquals(null, language("the house"))
        region = Region.Quebec
        waitForIdle()
        assertEquals("fr-CA", language("Elle rentre à la maison."))
    }

    /** A line that says something in English around its French is marked for the French alone, and a gap is a pause rather than five underscores. */
    @Test
    fun onlyTheFrenchOfALineIsMarkedAndAGapIsAPause() = runComposeUiTest {
        setContent {
            Column {
                Text(saidInFrench("Exceptions: un avion, le camion", "un avion, le camion"))
                GapText("We arrived late. → Nous _____ arrivés en retard.", "_____", TextStyle.Default, french = "Nous _____ arrivés en retard.")
            }
        }
        fun french(text: String): List<String> = onNodeWithText(text).fetchSemanticsNode().config[SemanticsProperties.Text].single()
            .let { said -> said.spanStyles.filter { it.item.localeList != null }.map { said.text.substring(it.start, it.end) } }
        assertEquals(listOf("un avion, le camion"), french("Exceptions: un avion, le camion"))
        assertEquals(listOf("Nous … arrivés en retard."), french("We arrived late. → Nous … arrivés en retard."))
    }

    /** An English note is read in English but for what it quotes, also where its words can be tapped. */
    @Test
    fun whatANoteQuotesIsMarkedAsFrench() = runComposeUiTest {
        val note = "« Salut » is for friends, « bonsoir » for the evening."
        setContent {
            Column {
                Text(quotesInFrench(note), Modifier.testTag("plain"))
                MarkedText(AnnotatedString(note), words = null, style = TextStyle.Default, onWord = {}, modifier = Modifier.testTag("tapped"), french = false)
            }
        }
        for (tag in listOf("plain", "tapped")) {
            val said = onNodeWithTag(tag).fetchSemanticsNode().config[SemanticsProperties.Text].single()
            assertEquals(listOf("Salut", "bonsoir"), said.spanStyles.filter { it.item.localeList != null }.map { said.text.substring(it.start, it.end).trim() })
        }
    }

    @Test
    fun aComputerHearsWhatIsTickedAndWhatIsOpen() = runComposeUiTest {
        setContent {
            Column {
                ChoiceChip(selected = true, onClick = {}, label = { Text("Verbs") })
                ChoiceChip(selected = false, onClick = {}, label = { Text("Nouns") })
                Text("Open", Modifier.unfolds(open = true, onToggle = {}))
                Text("Folded", Modifier.unfolds(open = false, onToggle = {}))
            }
        }
        fun node(text: String): SemanticsNode = onNode(hasText(text)).fetchSemanticsNode()
        assertEquals(ToggleableState.On, node("Verbs").config.getOrNull(SemanticsProperties.ToggleableState))
        assertEquals(ToggleableState.Off, node("Nouns").config.getOrNull(SemanticsProperties.ToggleableState))
        assertNotNull(node("Open").config.getOrNull(SemanticsActions.Collapse))
        assertNotNull(node("Folded").config.getOrNull(SemanticsActions.Expand))
    }

    @Test
    fun aCountGoesUnderATitleWhoseLongestWordItWouldBreak() = runComposeUiTest {
        setContent {
            Column {
                for (width in listOf(300, 110)) {
                    Box(Modifier.width(width.dp)) {
                        EndOrUnder(end = { Text("12 of 24", Modifier.testTag("end $width")) }) { Text("Communication", Modifier.testTag("title $width")) }
                    }
                }
            }
        }
        fun place(tag: String) = onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot
        assertTrue(place("end 300").left >= place("title 300").right - 1f && place("end 300").top < place("title 300").bottom)
        assertTrue(place("end 110").top >= place("title 110").bottom)
    }
}
