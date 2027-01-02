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

package app.ouilearn.ui.entry

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.Topic
import app.ouilearn.core.lessons.GrammarPoint
import app.ouilearn.core.lessons.Lesson
import app.ouilearn.core.lessons.Practice
import app.ouilearn.core.mistakes.Mistake
import app.ouilearn.core.text.MarkWord
import app.ouilearn.data.SentenceSource
import app.ouilearn.data.Settings
import app.ouilearn.data.WordMeetings
import app.ouilearn.data.WordSentence
import app.ouilearn.ui.components.AppLink
import app.ouilearn.ui.components.AppSheet
import app.ouilearn.ui.components.FrenchText
import app.ouilearn.ui.components.LinkChips
import app.ouilearn.ui.components.LinkKind
import app.ouilearn.ui.components.RelatedLinks
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.SheetTitle
import app.ouilearn.ui.components.WindowSize
import app.ouilearn.ui.components.bleed
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.panelOutline
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.saidInFrench
import app.ouilearn.ui.components.sheetEnd
import app.ouilearn.ui.components.shownAtFirst
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.links_where_used
import app.ouilearn.ui.res.word_add_sentence
import app.ouilearn.ui.res.word_meet_above
import app.ouilearn.ui.res.word_meet_everywhere
import app.ouilearn.ui.res.word_meet_lesson
import app.ouilearn.ui.res.word_meet_more_both
import app.ouilearn.ui.res.word_meet_more_lessons
import app.ouilearn.ui.res.word_meet_more_texts
import app.ouilearn.ui.res.word_meet_none
import app.ouilearn.ui.res.word_meet_text
import app.ouilearn.ui.theme.ExampleStyle
import app.ouilearn.ui.theme.LocalCardFont
import app.ouilearn.ui.theme.Spacing
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Where else a word leads. [meetings] and [situations] are for **Where you'll meet it**, [topics] are the lists
 * it is in, [lessons] those that practise a phrase, and [points] the grammar of those. [phrases] are the
 * constructions and expressions that use it, [words] what an expression is made of, [mistakes] the common
 * mistakes about it, and [practice] the trainers that ask for it.
 */
data class EntryPlaces(
    val meetings: WordMeetings,
    val situations: List<EntryLink>,
    val topics: List<Topic> = emptyList(),
    val lessons: List<Lesson> = emptyList(),
    val points: List<GrammarPoint> = emptyList(),
    val phrases: List<Entry> = emptyList(),
    val words: List<MarkWord> = emptyList(),
    val mistakes: List<Mistake> = emptyList(),
    val practice: Practice = Practice(),
) {
    /** Whether anything but its own examples uses the word. */
    val hasMeetings: Boolean get() = meetings.sources.isNotEmpty() || situations.isNotEmpty()
}

/**
 * Sentences from lessons and texts the learner can already read, each with a way there, and a link to
 * everything else that uses the word. [onAddSentence] is for a word of the learner's own that is in
 * none of them and has no sentence yet; any other word that comes up nowhere shows nothing.
 * [onOpenText] opens a text at the paragraph the sentence is in.
 */
@Composable
internal fun EntryMeetings(
    places: EntryPlaces,
    settings: Settings,
    onOpenLink: (AppLink) -> Unit,
    onOpenText: (id: String, paragraph: Int) -> Unit,
    onAddSentence: (() -> Unit)?,
) {
    val french = frenchUi()
    val meetings = places.meetings
    val situations = places.situations
    val links = meetings.sources.map { it.link(french) } + situations.map { AppLink(it.kind, it.id, if (french) it.titleFr ?: it.title else it.title) }
    if (links.isEmpty() && onAddSentence == null) return
    // With no sentence to show, a few places stand on the page itself instead of behind a link.
    val few = meetings.sentences.isEmpty() && links.isNotEmpty() && shownAtFirst(links.size, FEW) == links.size
    val quoted = meetings.sentences.mapTo(HashSet()) { it.source.id }
    val rest = links.filter { it.id !in quoted }
    var listed by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.padding(top = Spacing.s)) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
            if (few) {
                RelatedLinks(stringResource(Res.string.links_where_used), links, onOpenLink)
            } else {
                Text(stringResource(Res.string.links_where_used), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
            }
            if (!few && meetings.sentences.isEmpty() && meetings.more.isNotEmpty()) LinkChips(meetings.more.take(FEW).map { it.link(french) }, onOpenLink)
            meetings.sentences.forEach {
                Sentence(it, settings) {
                    val paragraph = it.paragraph
                    if (paragraph == null) onOpenLink(it.source.link(french)) else onOpenText(it.source.id, paragraph)
                }
            }
            if (links.isEmpty()) {
                Text(stringResource(Res.string.word_meet_none), color = MaterialTheme.colorScheme.onSurfaceVariant)
                FilledTonalButton(onClick = { onAddSentence?.invoke() }, shapes = pressShapes(), border = panelOutline(), modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(Res.string.word_add_sentence))
                }
            } else {
                val above = situations.isEmpty() && meetings.sources.isNotEmpty() && meetings.sources.all { it.level > settings.startLevel }
                if (above) Text(stringResource(Res.string.word_meet_above), color = MaterialTheme.colorScheme.onSurfaceVariant)
                // One or two more places take no more room than the button for them.
                if (!few && rest.size in 1..2) LinkChips(rest, onOpenLink)
            }
        }
        if (!few && rest.size > 2) {
            TextButton(
                onClick = { listed = true },
                // A pill's round ends would cut the first letters of a name on two lines.
                shape = MaterialTheme.shapes.extraSmall,
                contentPadding = PaddingValues(vertical = Spacing.s),
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(moreLabel(meetings)) }
        }
    }
    if (listed) {
        PlacesSheet(links, onDismiss = { listed = false }) {
            listed = false
            onOpenLink(it)
        }
    }
}

/** How many places stand on the page when none of them gives a sentence. */
private const val FEW = 3

@Composable
private fun moreLabel(meetings: WordMeetings): String {
    val lessons = meetings.more.count { it.lesson }
    val texts = meetings.more.size - lessons
    return when {
        meetings.sentences.isEmpty() || meetings.more.isEmpty() -> stringResource(Res.string.word_meet_everywhere)
        lessons == 0 -> pluralStringResource(Res.plurals.word_meet_more_texts, texts, texts)
        texts == 0 -> pluralStringResource(Res.plurals.word_meet_more_lessons, lessons, lessons)
        else -> stringResource(Res.string.word_meet_more_both, meetings.more.size)
    }
}

private fun SentenceSource.link(french: Boolean) =
    AppLink(if (lesson) LinkKind.Lesson else LinkKind.Reading, id, if (french) titleFr ?: title else title)

/** A quote: a bar in the accent colour beside the French, its English, and where it comes from, which opens. */
@Composable
private fun Sentence(sentence: WordSentence, settings: Settings, onOpen: () -> Unit) {
    val bar = MaterialTheme.colorScheme.primary
    val shown = fr(sentence.fr)
    val title = fr(if (frenchUi()) sentence.source.titleFr ?: sentence.source.title else sentence.source.title)
    Column(
        Modifier.fillMaxWidth().drawBehind { drawRect(bar, size = Size(3.dp.toPx(), size.height)) }.padding(start = Spacing.l, bottom = BELOW),
    ) {
        FrenchText(
            emphasised(shown, sentence, fr(sentence.fr.substring(sentence.start, sentence.end))),
            ExampleStyle.copy(
                fontFamily = LocalCardFont.current,
                fontSize = ExampleStyle.fontSize * settings.cardTextScale,
                lineHeight = ExampleStyle.lineHeight * settings.cardTextScale,
            ),
            answered = true,
        )
        // The English and the source are one target, tall enough to tap without spreading the lines or making the bar longer.
        Column(Modifier.bleed(Spacing.s, BELOW).clip(MaterialTheme.shapes.small).clickable(role = Role.Button, onClick = onOpen).fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = Spacing.s, vertical = BELOW), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(en(sentence.en), style = MaterialTheme.typography.bodyMedium)
            val from = stringResource(if (sentence.source.lesson) Res.string.word_meet_lesson else Res.string.word_meet_text, title)
            Text(
                if (sentence.source.lesson) AnnotatedString(from) else saidInFrench(from, title),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

/** How far the bar beside a sentence goes on under its last line, and how far its target reaches past it. */
private val BELOW = 3.dp

/**
 * [shown] with the word in bold. Its place was found in the sentence as the deck has it, and spacing
 * the punctuation for the screen moves the letters after it, so the same occurrence is looked for.
 */
internal fun emphasised(shown: String, sentence: WordSentence, word: String): AnnotatedString {
    val asWritten = sentence.fr.substring(sentence.start, sentence.end)
    var before = 0
    var from = sentence.fr.indexOf(asWritten)
    while (from in 0 until sentence.start) {
        before++
        from = sentence.fr.indexOf(asWritten, from + 1)
    }
    var at = shown.indexOf(word)
    repeat(before) { if (at >= 0) at = shown.indexOf(word, at + 1) }
    if (at < 0) return AnnotatedString(shown)
    return AnnotatedString(shown, listOf(AnnotatedString.Range(SpanStyle(fontWeight = FontWeight.SemiBold), at, at + word.length)))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlacesSheet(links: List<AppLink>, onDismiss: () -> Unit, onOpen: (AppLink) -> Unit) {
    AppSheet(onDismissRequest = onDismiss, title = stringResource(Res.string.word_meet_everywhere), size = WindowSize.Regular) {
        val scroll = rememberScrollState()
        ScrollCueBox(state = scroll, fadeColor = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().verticalScroll(scroll).padding(start = 24.dp, end = 24.dp, bottom = sheetEnd())) {
                SheetTitle(Modifier.padding(bottom = Spacing.s))
                LinkChips(links, onOpen)
            }
        }
    }
}
