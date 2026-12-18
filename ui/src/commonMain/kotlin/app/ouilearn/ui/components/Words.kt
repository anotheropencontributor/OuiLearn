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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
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
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.deck.Register
import app.ouilearn.core.reading.GlossaryItem
import app.ouilearn.core.srs.CardState
import app.ouilearn.core.text.MarkWord
import app.ouilearn.core.text.Punctuation
import app.ouilearn.core.text.TextWord
import app.ouilearn.core.text.WordMarker
import app.ouilearn.data.DeckRepository
import app.ouilearn.data.SettingsRepository
import app.ouilearn.data.StudyRepository
import app.ouilearn.data.db.CardEntity
import app.ouilearn.data.db.Flag
import app.ouilearn.ui.platform.Speaker
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_listen
import app.ouilearn.ui.res.word_action_meaning
import app.ouilearn.ui.res.word_add
import app.ouilearn.ui.res.word_added
import app.ouilearn.ui.res.word_form_in_text
import app.ouilearn.ui.res.word_grammar
import app.ouilearn.ui.res.word_in_this_text
import app.ouilearn.ui.res.word_make_own
import app.ouilearn.ui.res.word_not_in_deck
import app.ouilearn.ui.res.word_open
import app.ouilearn.ui.res.word_status_ignored
import app.ouilearn.ui.res.word_status_learning
import app.ouilearn.ui.res.word_status_mastered
import app.ouilearn.ui.res.word_status_new
import app.ouilearn.ui.res.word_status_queued
import app.ouilearn.ui.res.word_unknown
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
import org.jetbrains.compose.resources.stringResource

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
    /** The glossary's words by the id of the card their other forms open: see [glossaryLemmas]. */
    private val lemmas: Map<String, MarkWord> = emptyMap(),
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
            own.map { g ->
                val surface = text.substring(g.start, g.end)
                FoundWord(g.start, g.end, surface, inDeck(surface, g.word), underline)
            } +
                rest.map { w ->
                    val surface = text.substring(w.start, w.end)
                    val listed = w.word?.let { lemmas[it.id] }
                    if (listed != null) {
                        FoundWord(w.start, w.end, surface, inDeck(surface, listed), underline)
                    } else {
                        FoundWord(w.start, w.end, surface, w.word, underline && w.word?.let(::worthNoticing) == true)
                    }
                }
            ).sortedBy { it.start }
    }

    /**
     * A glossary word written in a form the decks have (« renards » for renard) opens that card, with
     * the glossary's meaning as its note, like one whose glossary term is the deck word itself.
     */
    private fun inDeck(surface: String, word: MarkWord?): MarkWord? {
        if (word == null || !word.id.startsWith(GLOSSARY_PREFIX)) return word
        return deckWord(surface, marker, word.gloss)?.copy(note = word.gloss) ?: word
    }

    private fun worthNoticing(word: MarkWord): Boolean = !word.grammar && word.level >= from && word.id !in known

    companion object {
        const val GLOSSARY_PREFIX = "glossary:"
        const val UNKNOWN_PREFIX = "unknown:"

        /**
         * A text's glossary as a marker. A glossary term that is one word of the decks (corbeau, renard)
         * points at that word, so tapping it opens its card, with the text's own meaning as its note.
         * Phrases and words the decks don't have stay the text's own.
         */
        fun glossaryMarker(items: List<GlossaryItem>, deck: WordMarker): WordMarker? {
            if (items.isEmpty()) return null
            return WordMarker(
                items.map { item ->
                    deckWord(item.term, deck, item.en)?.copy(term = item.term, note = item.en)
                        ?: MarkWord(GLOSSARY_PREFIX + item.term, item.term, item.en, Level.C2)
                },
            )
        }

        /**
         * The glossary terms written as a dictionary form (« repartir », « se faner », « embaumé »), by the
         * id of the deck card that their other forms open in the text (« repartit », « se fane »,
         * « embaumée »). Those words then show the text's own meaning, as the exact spelling does.
         */
        fun glossaryLemmas(items: List<GlossaryItem>, deck: WordMarker): Map<String, MarkWord> {
            val lemmas = HashMap<String, MarkWord>()
            for (item in items) {
                val word = deck.dictionaryWord(item.term) ?: continue
                if (word.id !in lemmas) lemmas[word.id] = MarkWord(GLOSSARY_PREFIX + item.term, item.term, item.en, Level.C2)
            }
            return lemmas
        }

        /**
         * The deck word that [term] is as a whole, if it is exactly one; never a grammar word. With
         * [meaning], only when the card means that too: « point » glossed "not at all" in an old text
         * is not the card for a dot.
         */
        fun deckWord(term: String, deck: WordMarker, meaning: String? = null): MarkWord? {
            val trimmed = term.trim()
            val found = deck.tappable(trimmed).singleOrNull() ?: return null
            if (found.start != 0 || found.end < trimmed.length) return null
            return found.word?.takeIf { !it.grammar && (meaning == null || sameMeaning(meaning, it.gloss)) }
        }

        /** Whether two English glosses share a content word: "a crow" and "crow; raven" do, "not at all" and "point" don't. */
        fun sameMeaning(a: String, b: String): Boolean {
            fun words(s: String) = s.lowercase().split(Regex("[^a-z]+")).filter { it.length > 2 && it !in GLUE }.toSet()
            return words(a).intersect(words(b)).isNotEmpty()
        }

        private val GLUE = setOf("the", "and", "for", "with", "all", "one", "someone", "something", "sth", "sb")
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
    /** What the word means in the text being read, when its glossary says so. */
    val textNote: String? = null,
)

/**
 * The tap-a-word tools a screen shares: which words to mark, and the sheet that opens on a word.
 * Lessons, situations and reading each hold one in their view model. [onLearned] lets the screen
 * update its own lists when a word is added from the sheet.
 */
class WordTools(
    private val deck: DeckRepository,
    private val deckReady: StateFlow<Boolean>,
    private val settingsRepo: SettingsRepository,
    private val speaker: Speaker,
    private val study: StudyRepository,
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
            deckReady.first { it }
            val marker = deck.wordMarker()
            val relevantSettings = settingsRepo.settings
                .map { it.startLevel to it.markHardWords }
                .distinctUntilChanged()
            val glossaryMarker = glossary
                .map { items -> WordMarks.glossaryMarker(items, marker) to WordMarks.glossaryLemmas(items, marker) }
                .flowOn(Dispatchers.Default)
            combine(relevantSettings, glossaryMarker, deck.observeKnownIds()) { (from, underline), (own, lemmas), known ->
                WordMarks(marker, own, from, known, underline, lemmas)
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
                openEntry(word.id, word.surface, textNote = word.note)
                return
            }
        }
    }

    /** [textNote] is what a text's glossary says the word means there, shown under the card's meaning. */
    fun openEntry(id: String, surface: String? = null, textNote: String? = null) {
        // A word tapped earlier, still loading, must not replace this one.
        sheetJob?.cancel()
        sheetJob = scope.launch {
            val entry = deck.get(id) ?: return@launch
            val region = settingsRepo.current().region
            val cards = study.cards(id)
            _sheet.value = WordSheetUi(
                id,
                // With its feminine, as the card shows it: « ami/amie » rather than « ami » marked m./f.
                entry.shownTerm(region),
                entry.en.joinToString("; "),
                entry,
                statusOf(cards),
                surface = surface,
                textNote = textNote?.takeIf { it.isNotBlank() && it !in entry.en },
            )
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
                    study.prioritise(id)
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
                    val level = if (grammar) Level.A1 else settingsRepo.current().startLevel
                    val entry = app.ouilearn.core.deck.Entry(
                        id = "",
                        type = if (' ' in current.term.trim()) app.ouilearn.core.deck.EntryType.Expression else app.ouilearn.core.deck.EntryType.Word,
                        term = current.term,
                        en = listOf(current.gloss),
                        level = level,
                        notes = current.note,
                    )
                    // The card and its place in the new cards are saved together, even if the text closes meanwhile.
                    val savedId = kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
                        deck.saveCustom(entry).also { study.prioritise(it) }
                    }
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
        scope.launch { speaker.speak(text, settingsRepo.current()) }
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
    val meaningOf = stringResource(Res.string.word_action_meaning)
    val spoken = remember(text, region) {
        AnnotatedString(text, SpanStyle(localeList = LocaleList(if (region == Region.Quebec) "fr-CA" else "fr-FR")))
    }
    val actions = remember(found, meaningOf) {
        found.sortedWith(compareBy({ !it.underline }, { it.word == null || it.word.grammar }, { it.word == null }, { it.start }))
            .distinctBy { it.tapped().id }
            .map { f -> CustomAccessibilityAction(meaningOf.replace("%1\$s", f.surface)) { tap(f.tapped()); true } }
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
    AppSheet(onDismissRequest = onDismiss, fullHeight = true) {
        val cueScroll = androidx.compose.foundation.rememberScrollState()
        ScrollCueBox(state = cueScroll, fadeColor = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(cueScroll).padding(start = 24.dp, end = 24.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // The text shows typographic apostrophes and the card's term has typed ones: « aujourd’hui » is not another form.
                // Nor is « amie » on the card « ami / amie », which shows it already.
                val shownForms = ui.entry?.takeIf { it.feminine.isNotEmpty() && ui.term != it.termFor(region) }?.let { listOf(it.term) + it.feminine } ?: listOf(ui.term)
                val formInText = ui.surface?.trim()?.takeIf { surface ->
                    surface.isNotEmpty() && shownForms.none { surface.equals(Punctuation.typographic(it.trim()), ignoreCase = true) }
                }
                if (formInText != null) {
                    Text(
                        stringResource(Res.string.word_form_in_text, formInText),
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
                    Tip(stringResource(Res.string.action_listen)) {
                        IconButton(onClick = { onSpeak(ui.term) }) {
                            Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = stringResource(Res.string.action_listen))
                        }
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
                if (ui.gloss.isNotBlank()) Text(en(ui.gloss), style = MaterialTheme.typography.bodyLarge)
                // A note is English with French in it, so it is spaced as French is.
                ui.note?.let { Text(fr(it), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                ui.textNote?.let {
                    Text(
                        stringResource(Res.string.word_in_this_text, en(it)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                entry?.definition?.let { Text(fr(it), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                entry?.examplesFor(region, includeOther = false)?.firstOrNull()?.let { ex ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(fr(ex.fr), style = MaterialTheme.typography.bodyMedium.copy(fontFamily = LocalCardFont.current))
                        Text(en(ex.en), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                val status = when {
                    ui.added -> Res.string.word_added
                    else -> when (ui.status) {
                        WordStatus.New -> Res.string.word_status_new
                        WordStatus.Queued -> Res.string.word_status_queued
                        WordStatus.Learning -> Res.string.word_status_learning
                        WordStatus.Mastered -> Res.string.word_status_mastered
                        WordStatus.Ignored -> Res.string.word_status_ignored
                        WordStatus.NotInDeck -> Res.string.word_not_in_deck
                        WordStatus.Grammar -> Res.string.word_grammar
                        WordStatus.Unknown -> Res.string.word_unknown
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
                    Button(onClick = onLearn, shapes = pressShapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(stringResource(Res.string.word_add)) }
                }
                if (ui.id != null && onOpenEntry != null) {
                    OutlinedButton(onClick = { onOpenEntry(ui.id) }, shapes = pressShapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text(stringResource(Res.string.word_open))
                    }
                }
                if (ui.id == null && ui.status != WordStatus.Grammar && !canQuickAdd && !ui.added && onMakeOwn != null) {
                    Button(onClick = { onMakeOwn(ui.term) }, shapes = pressShapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text(stringResource(Res.string.word_make_own))
                    }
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
