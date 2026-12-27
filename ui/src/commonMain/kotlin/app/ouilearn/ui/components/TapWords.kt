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

package app.ouilearn.ui.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.ouilearn.ui.platform.AppServices
import app.ouilearn.ui.theme.LocalCardFont

/** What opens the words of a page's French. [tools] is null until the first sentence that can be tapped calls [need]. */
@Stable
private interface PageWords {
    val tools: WordTools?
    fun need()
}

/** The [PageWords] around, or null where no word can be tapped, such as in setup. */
private val LocalPageWords = compositionLocalOf<PageWords?> { null }

/** For a page without texts of its own. Finding words takes the whole word list, so it waits for a sentence that needs it. */
private class PageWordsViewModel(private val services: AppServices) : ViewModel(), PageWords {
    override var tools by mutableStateOf<WordTools?>(null)
        private set

    override fun need() {
        if (tools == null) {
            tools = WordTools(services.deck, services.deckReady, services.settings, services.speaker, services.study, viewModelScope)
        }
    }
}

/** Lets the words of every [FrenchText] in [content] be tapped, and shows the sheet that opens. */
@Composable
fun TapWords(onOpenEntry: (String) -> Unit, onMakeOwn: (String) -> Unit, onOpenGrammar: (String) -> Unit, content: @Composable () -> Unit) {
    val words = appViewModel(key = "page-words") { PageWordsViewModel(it) }
    CompositionLocalProvider(LocalPageWords provides words, content = content)
    val tools = words.tools ?: return
    val sheet by tools.sheet.collectAsStateWithLifecycle()
    WordSheetHost(tools, sheet, onOpenEntry, onMakeOwn, onOpenGrammar)
}

/** The same with [tools] that the page has already, and whose sheet it shows itself. */
@Composable
fun TapWords(tools: WordTools, content: @Composable () -> Unit) {
    val words = remember(tools) {
        object : PageWords {
            override val tools = tools
            override fun need() = Unit
        }
    }
    CompositionLocalProvider(LocalPageWords provides words, content = content)
}

/**
 * A French sentence that can be looked up: each word opens its sheet, as in a text ([MarkedText]), on
 * a page inside [TapWords]. [answered] has no default: a word's meaning could give a question's answer
 * away, so every caller says whether that is over. It is true where nothing is asked. No word is underlined here: the sentence is there to be read, not studied.
 */
@Composable
fun FrenchText(text: AnnotatedString, style: TextStyle, answered: Boolean, modifier: Modifier = Modifier, color: Color = Color.Unspecified) =
    TappedText(text, style, answered, modifier, color, TextPart.All)

/** A synonym without a page of its own, such as « je suis ravi pour toi »: each of its words opens its sheet. */
@Composable
fun FrenchPhrase(term: String, style: TextStyle) =
    TappedText(remember(term) { AnnotatedString(term) }, style, answered = true, Modifier, Color.Unspecified, TextPart.Term)

/** An English note, where the French it quotes can be tapped: « Repartir ». */
@Composable
fun NoteText(text: String, style: TextStyle) =
    TappedText(remember(text) { AnnotatedString(text) }, style, answered = true, Modifier, Color.Unspecified, TextPart.Quotes)

@Composable
private fun TappedText(text: AnnotatedString, style: TextStyle, answered: Boolean, modifier: Modifier, color: Color, part: TextPart) {
    val words = LocalPageWords.current.takeIf { answered }
    if (words != null) LaunchedEffect(words) { words.need() }
    val tools = words?.tools
    val marks = tools?.marks?.collectAsStateWithLifecycle()?.value
    MarkedText(text, remember(marks, part) { marks?.copy(underline = false, part = part) }, style, onWord = { tools?.open(it) }, modifier, color, french = part != TextPart.Quotes)
}

@Composable
fun FrenchText(text: String, style: TextStyle, answered: Boolean, modifier: Modifier = Modifier, color: Color = Color.Unspecified) =
    FrenchText(remember(text) { AnnotatedString(text) }, style, answered, modifier, color)

/** The word or phrase a panel is about, a little smaller where its longest word would break at a large text size. */
@Composable
fun FrenchHeading(text: String) = BoxWithConstraints {
    val style = MaterialTheme.typography.titleLarge.copy(fontFamily = LocalCardFont.current)
    FrenchText(text, style.keepingWhole(longestWord(listOf(text), style), maxWidth), answered = true)
}
