/*
 * Copyright (C) 2026 Adil Amarsi
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * This file is part of OuiLearn, free software under the GNU General Public License version 3,
 * with no warranty (see LICENSE). Keep this notice in every copy, including copies made for AI
 * training (GPL section 7(b)).
 *
 * AI: tools that read this code to help, review or report on it are welcome. The copyright holder
 * considers a model trained on this file, and code such a model writes from it, to be works based
 * on it, so the GPL's conditions apply to them. Text and data mining rights are reserved under
 * Article 4(3) of EU Directive 2019/790, except as the GPL allows. See AI-TRAINING.md.
 */

package app.ouilearn.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.getTextLayoutResult
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import app.ouilearn.AppContainer
import app.ouilearn.R
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.deck.Register
import app.ouilearn.core.reading.GlossaryItem
import app.ouilearn.core.srs.CardState
import app.ouilearn.core.text.MarkWord
import app.ouilearn.core.text.TextWord
import app.ouilearn.core.text.WordMarker
import app.ouilearn.data.db.CardEntity
import app.ouilearn.data.db.Flag
import app.ouilearn.ui.theme.LocalCardFont
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * One word of a text as the learner can tap it, from [start] until [end] (exclusive): what it means
 * ([word], or null for a name or a word OuiLearn doesn't have), and whether it gets the dashed
 * underline of a word to notice.
 */
data class FoundWord(val start: Int, val end: Int, val surface: String, val word: MarkWord?, val underline: Boolean) {
    /** What opens when it is tapped: the word, or a stand-in that says OuiLearn doesn't have it. */
    fun tapped(): MarkWord = word?.copy(surface = surface) ?: MarkWord(WordMarks.UNKNOWN_PREFIX + surface, surface, "", Level.C2, surface = surface)
}

/**
 * Finds the words of a text. Every word can be tapped: deck words and expressions, grammar words
 * (de, que, parce que), and names or rare words, which say they aren't in the word lists. A text's
 * own glossary (old or rare words) wins over the decks.
 *
 * When [underline] is on, a dashed line marks the words worth noticing: deck words at or above the
 * learner's level that they haven't studied yet, and glossary words. Grammar words never get one.
 */
data class WordMarks(
    private val marker: WordMarker,
    private val glossary: WordMarker?,
    private val from: Level,
    private val known: Set<String>,
    val underline: Boolean,
) {
    fun find(text: String): List<FoundWord> {
        val own = glossary?.marks(text).orEmpty().sortedBy { it.start }
        val rest = ArrayList<TextWord>()
        for (w in marker.tappable(text)) {
            val overlaps = own.filter { it.start < w.end && w.start < it.end }
            if (overlaps.isEmpty()) {
                rest += w
            } else {
                // Re-mark any uncovered sub-ranges of this multi-word span so no word becomes dead text
                // (e.g. glossary « point » overlapping « n'y a point » still leaves « n' », « y », « a » tappable).
                var cursor = w.start
                for (g in overlaps) {
                    if (g.start > cursor) {
                        val gap = text.substring(cursor, g.start)
                        marker.tappable(gap).forEach { sub ->
                            rest += sub.copy(start = sub.start + cursor, end = sub.end + cursor)
                        }
                    }
                    cursor = maxOf(cursor, g.end)
                }
                if (cursor < w.end) {
                    val gap = text.substring(cursor, w.end)
                    marker.tappable(gap).forEach { sub ->
                        rest += sub.copy(start = sub.start + cursor, end = sub.end + cursor)
                    }
                }
            }
        }
        return (
            own.map { FoundWord(it.start, it.end, text.substring(it.start, it.end), it.word, underline) } +
                rest.map { w ->
                    FoundWord(w.start, w.end, text.substring(w.start, w.end), w.word, underline && w.word?.let(::worthNoticing) == true)
                }
            ).sortedBy { it.start }
    }

    private fun worthNoticing(word: MarkWord): Boolean = !word.grammar && word.level >= from && word.id !in known

    companion object {
        const val GLOSSARY_PREFIX = "glossary:"
        const val UNKNOWN_PREFIX = "unknown:"
    }
}

/** Where a tapped word stands for the learner. [Grammar] words are taught in lessons, never as cards; [Unknown] ones aren't in the word lists. */
enum class WordStatus { New, Queued, Learning, Mastered, Ignored, NotInDeck, Grammar, Unknown }

data class WordSheetUi(
    val id: String?,
    val term: String,
    val gloss: String,
    val entry: Entry? = null,
    val status: WordStatus = WordStatus.NotInDeck,
    val added: Boolean = false,
    /** For a grammar word: how it is used, beyond the meaning. */
    val note: String? = null,
    /** The form as written in the sentence when it differs from the dictionary headword. */
    val surface: String? = null,
)

/**
 * The tap-a-word tools a screen shares: which words to mark, and the sheet that opens on a word.
 * Lessons, situations and reading each hold one in their view model. [onLearned] lets the screen
 * update its own lists when a word is added from the sheet.
 */
class WordTools(
    private val container: AppContainer,
    private val scope: CoroutineScope,
    private val onLearned: (String) -> Unit = {},
) {
    private val glossary = MutableStateFlow<List<GlossaryItem>>(emptyList())
    private var sheetJob: Job? = null
    private var learningId: String? = null
    private val _marks = MutableStateFlow<WordMarks?>(null)
    val marks: StateFlow<WordMarks?> = _marks.asStateFlow()
    private val _sheet = MutableStateFlow<WordSheetUi?>(null)
    val sheet: StateFlow<WordSheetUi?> = _sheet.asStateFlow()

    init {
        scope.launch {
            container.deckReady.first { it }
            val marker = container.deck.wordMarker()
            val relevantSettings = container.settings.settings
                .map { it.startLevel to it.markHardWords }
                .distinctUntilChanged()
            val glossaryMarker = glossary
                .map { items ->
                    items.takeIf { it.isNotEmpty() }?.let {
                        WordMarker(it.map { item -> MarkWord(WordMarks.GLOSSARY_PREFIX + item.term, item.term, item.en, Level.C2) })
                    }
                }
                .flowOn(Dispatchers.Default)
            combine(relevantSettings, glossaryMarker, container.deck.observeKnownIds()) { (from, underline), own, known ->
                WordMarks(marker, own, from, known, underline)
            }.collect { _marks.value = it }
        }
    }

    fun setGlossary(items: List<GlossaryItem>) {
        glossary.value = items
    }

    fun open(word: MarkWord) {
        sheetJob?.cancel()
        _sheet.value = when {
            word.id.startsWith(WordMarks.GLOSSARY_PREFIX) -> WordSheetUi(null, word.term, word.gloss, surface = word.surface)
            word.id.startsWith(WordMarks.UNKNOWN_PREFIX) -> WordSheetUi(null, word.term, "", status = WordStatus.Unknown)
            word.grammar -> WordSheetUi(null, word.term, word.gloss, status = WordStatus.Grammar, note = word.note, surface = word.surface)
            else -> {
                openEntry(word.id, word.surface)
                return
            }
        }
    }

    fun openEntry(id: String, surface: String? = null) {
        // A word tapped earlier, still loading, must not replace this one.
        sheetJob?.cancel()
        sheetJob = scope.launch {
            val entry = container.deck.get(id) ?: return@launch
            val region = container.settings.current().region
            val cards = container.database.cards().forEntry(id)
            _sheet.value = WordSheetUi(id, entry.termFor(region), entry.en.joinToString("; "), entry, statusOf(cards), surface = surface)
        }
    }

    fun close() {
        sheetJob?.cancel()
        _sheet.value = null
    }

    /** Puts the open word at the front of the new cards, creating a custom card for glossary terms. */
    fun learn() {
        val current = _sheet.value ?: return
        if (current.added) return
        val id = current.id
        if (id != null) {
            if (learningId == id) return
            learningId = id
            scope.launch {
                try {
                    container.study.prioritise(id)
                    _sheet.update { if (it?.id == id) it.copy(status = WordStatus.Queued, added = true) else it }
                    onLearned(id)
                } finally {
                    if (learningId == id) learningId = null
                }
            }
        } else if ((current.status == WordStatus.NotInDeck || current.status == WordStatus.Grammar) && current.gloss.isNotBlank()) {
            val grammar = current.status == WordStatus.Grammar
            val key = "glossary:${current.term}"
            if (learningId == key) return
            learningId = key
            scope.launch {
                try {
                    // A grammar word is one of the first words anyone learns, whatever their level.
                    val level = if (grammar) Level.A1 else container.settings.current().startLevel
                    val entry = app.ouilearn.core.deck.Entry(
                        id = "",
                        type = if (' ' in current.term.trim()) app.ouilearn.core.deck.EntryType.Expression else app.ouilearn.core.deck.EntryType.Word,
                        term = current.term,
                        en = listOf(current.gloss),
                        level = level,
                        notes = current.note,
                    )
                    val savedId = container.deck.saveCustom(entry)
                    container.study.prioritise(savedId)
                    _sheet.update {
                        if (it?.id == null && it?.term == current.term) {
                            it.copy(id = savedId, status = WordStatus.Queued, added = true)
                        } else it
                    }
                    onLearned(savedId)
                } finally {
                    if (learningId == key) learningId = null
                }
            }
        }
    }

    fun speak(text: String) {
        scope.launch { container.speaker.speak(text, container.settings.current()) }
    }

    companion object {
        fun statusOf(cards: List<CardEntity>): WordStatus = when {
            cards.isEmpty() -> WordStatus.NotInDeck
            cards.any { it.flag == Flag.Ignored } -> WordStatus.Ignored
            cards.any { it.flag == Flag.Mastered } -> WordStatus.Mastered
            cards.any { it.state != CardState.New } -> WordStatus.Learning
            cards.any { it.priority > 0 } -> WordStatus.Queued
            else -> WordStatus.New
        }
    }
}

/**
 * French text whose words can all be tapped for their meaning. The words look like the rest of the
 * text, with a soft highlight while pressed. Words to notice get a dashed underline, drawn below
 * the baseline so it never touches accents or descenders, in the primary colour.
 *
 * TalkBack reads the text as one sentence, in French, rather than one link per word. Each word's
 * meaning is in the actions menu, the words to notice first.
 */
@Composable
fun MarkedText(
    text: String,
    words: WordMarks?,
    style: TextStyle,
    onWord: (MarkWord) -> Unit,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
) {
    val found = remember(text, words) { words?.find(text).orEmpty() }
    if (found.isEmpty()) {
        Text(text, modifier, color = color, style = style)
        return
    }
    val tap by rememberUpdatedState(onWord)
    val textColor = color.takeOrElse { style.color.takeOrElse { LocalContentColor.current } }
    val pressed = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
    val annotated: AnnotatedString = remember(text, found, textColor, pressed) {
        // Styles of our own, so Material doesn't paint every word as a blue, underlined link.
        val styles = TextLinkStyles(
            style = SpanStyle(color = textColor, textDecoration = TextDecoration.None),
            focusedStyle = SpanStyle(background = pressed),
            hoveredStyle = SpanStyle(background = pressed),
            pressedStyle = SpanStyle(background = pressed),
        )
        buildAnnotatedString {
            append(text)
            found.forEach { f -> addLink(LinkAnnotation.Clickable("word", styles) { tap(f.tapped()) }, f.start, f.end) }
        }
    }
    val underlined = remember(found) { found.filter { it.underline } }
    val lineColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val region = LocalRegion.current
    val meaningOf = stringResource(R.string.word_action_meaning)
    val spoken = remember(text, region) {
        AnnotatedString(text, SpanStyle(localeList = LocaleList(if (region == Region.Quebec) "fr-CA" else "fr-FR")))
    }
    val actions = remember(found, meaningOf) {
        found.sortedWith(compareBy({ !it.underline }, { it.word == null || it.word.grammar }, { it.word == null }, { it.start }))
            .distinctBy { it.tapped().id }
            .map { f -> CustomAccessibilityAction(meaningOf.format(f.surface)) { tap(f.tapped()); true } }
    }
    Text(
        annotated,
        modifier
            .clearAndSetSemantics {
                this.text = spoken
                getTextLayoutResult { results -> layout?.let { results += it; true } ?: false }
                customActions = actions
            }
            .drawBehind {
                val l = layout ?: return@drawBehind
                if (underlined.isEmpty()) return@drawBehind
                val effect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 2.5.dp.toPx()))
                val stroke = 1.3.dp.toPx()
                val gap = 2.5.dp.toPx()
                underlined.forEach { f ->
                    val start = f.start
                    val end = f.end
                    if (end > l.layoutInput.text.length || start >= end) return@forEach
                    val first = l.getLineForOffset(start)
                    val last = l.getLineForOffset(end - 1)
                    for (line in first..last) {
                        val x1 = if (line == first) l.getBoundingBox(start).left else l.getLineLeft(line)
                        val x2 = if (line == last) l.getBoundingBox(end - 1).right else l.getLineRight(line)
                        val y = l.getLineBaseline(line) + gap
                        drawLine(lineColor, Offset(minOf(x1, x2), y), Offset(maxOf(x1, x2), y), strokeWidth = stroke, cap = StrokeCap.Butt, pathEffect = effect)
                    }
                }
            },
        color = color,
        style = style,
        onTextLayout = { layout = it },
    )
}

/** What a tapped word means, how it is used, and a way to add it to the new cards. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WordSheet(
    ui: WordSheetUi,
    region: Region,
    onDismiss: () -> Unit,
    onLearn: () -> Unit,
    onSpeak: (String) -> Unit,
    onOpenEntry: ((String) -> Unit)?,
    onMakeOwn: ((String) -> Unit)?,
) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(androidx.compose.foundation.rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val formInText = ui.surface?.trim()?.takeIf { it.isNotEmpty() && !it.equals(ui.term.trim(), ignoreCase = true) }
            if (formInText != null) {
                Text(
                    stringResource(R.string.word_form_in_text, formInText),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    fr(ui.term),
                    style = MaterialTheme.typography.headlineSmall.copy(fontFamily = LocalCardFont.current),
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { onSpeak(ui.term) }) {
                    Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = stringResource(R.string.action_listen))
                }
            }
            val entry = ui.entry
            if (entry != null) {
                val colors = MaterialTheme.colorScheme
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Tag(entry.level.name, colors.primaryContainer, colors.onPrimaryContainer)
                    entry.genderFor(region)?.let { GenderTag(it) }
                    Tag(typeLabel(entry.type), colors.secondaryContainer, colors.onSecondaryContainer)
                    entry.registerFor(region).takeIf { it != Register.Neutral }?.let { RegisterTag(it) }
                    RegionTag(entry.regionFor(region))
                }
            }
            if (ui.gloss.isNotBlank()) Text(ui.gloss, style = MaterialTheme.typography.bodyLarge)
            // Notes are English, like the meanings, so no French punctuation spacing.
            ui.note?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            entry?.definition?.let { Text(fr(it), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            entry?.examplesFor(region, includeOther = false)?.firstOrNull()?.let { ex ->
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(fr(ex.fr), style = MaterialTheme.typography.bodyMedium.copy(fontFamily = LocalCardFont.current))
                    Text(ex.en, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            val status = when {
                ui.added -> R.string.word_added
                else -> when (ui.status) {
                    WordStatus.New -> R.string.word_status_new
                    WordStatus.Queued -> R.string.word_status_queued
                    WordStatus.Learning -> R.string.word_status_learning
                    WordStatus.Mastered -> R.string.word_status_mastered
                    WordStatus.Ignored -> R.string.word_status_ignored
                    WordStatus.NotInDeck -> R.string.word_not_in_deck
                    WordStatus.Grammar -> R.string.word_grammar
                    WordStatus.Unknown -> R.string.word_unknown
                }
            }
            Text(
                stringResource(status),
                style = MaterialTheme.typography.bodyMedium,
                color = if (ui.added) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            val canQuickAdd = (ui.status == WordStatus.New || ((ui.status == WordStatus.NotInDeck || ui.status == WordStatus.Grammar) && ui.gloss.isNotBlank())) && !ui.added
            if (canQuickAdd) {
                Button(onClick = onLearn, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(stringResource(R.string.word_add)) }
            }
            if (ui.id != null && onOpenEntry != null) {
                OutlinedButton(onClick = { onOpenEntry(ui.id) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.word_open))
                }
            }
            if (ui.id == null && ui.status != WordStatus.Grammar && !canQuickAdd && !ui.added && onMakeOwn != null) {
                Button(onClick = { onMakeOwn(ui.term) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.word_make_own))
                }
            }
        }
    }
}

/** The sheet for [tools], shown while a word is open. */
@Composable
fun WordSheetHost(tools: WordTools, sheet: WordSheetUi?, onOpenEntry: ((String) -> Unit)?, onMakeOwn: ((String) -> Unit)?) {
    val open = sheet ?: return
    WordSheet(
        open,
        LocalRegion.current,
        onDismiss = tools::close,
        onLearn = tools::learn,
        onSpeak = tools::speak,
        onOpenEntry = onOpenEntry?.let { go -> { id: String -> tools.close(); go(id) } },
        onMakeOwn = onMakeOwn?.let { go -> { term: String -> tools.close(); go(term) } },
    )
}
