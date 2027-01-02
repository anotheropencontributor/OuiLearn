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

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.getTextLayoutResult
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import app.ouilearn.core.deck.AlternativeCards
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.deck.Register
import app.ouilearn.core.reading.GlossaryCards
import app.ouilearn.core.reading.GlossaryItem
import app.ouilearn.core.srs.CardState
import app.ouilearn.core.text.MarkWord
import app.ouilearn.core.text.Punctuation
import app.ouilearn.core.text.SentencePairs
import app.ouilearn.core.text.TextWord
import app.ouilearn.core.text.WordMark
import app.ouilearn.core.text.WordMarker
import app.ouilearn.data.DeckRepository
import app.ouilearn.data.LookedUp
import app.ouilearn.data.LookedUpKind
import app.ouilearn.data.SettingsRepository
import app.ouilearn.data.StudyRepository
import app.ouilearn.data.db.CardEntity
import app.ouilearn.data.db.Flag
import app.ouilearn.ui.platform.Speaker
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_close
import app.ouilearn.ui.res.action_listen
import app.ouilearn.ui.res.word_action_meaning
import app.ouilearn.ui.res.word_add
import app.ouilearn.ui.res.word_added
import app.ouilearn.ui.res.word_also_be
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
import app.ouilearn.ui.theme.Spacing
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
data class FoundWord(val start: Int, val end: Int, val surface: String, val word: MarkWord?, val underline: Boolean, val other: MarkWord? = null) {
    /** What opens when it is tapped: the word, or a stand-in that says OuiLearn doesn't have it. */
    fun tapped(): MarkWord = word?.copy(surface = surface, other = other) ?: MarkWord(WordMarks.UNKNOWN_PREFIX + surface, surface, "", Level.C2, surface = surface)
}

/**
 * The words of each text as [WordMarks] finds them, before the learner's level, their known words
 * and the underline setting are applied. Those change while a text is open, as a word is added from
 * its sheet, and each change used to find every word on screen again.
 */
class TextWords(
    private val marker: WordMarker,
    private val glossary: WordMarker?,
    private val lemmas: Map<String, MarkWord>,
    private val meanings: Map<String, List<String>>,
    private val textOnly: Set<String>,
) {
    private val found = LinkedHashMap<String, List<Found>>()

    /** Read in composition, on the main thread, once [WordTools] has handed it over. */
    internal fun of(text: String): List<Found> = found.getOrPut(text) {
        if (found.size >= MAX_TEXTS) found.remove(found.keys.first())
        find(text)
    }

    private fun find(text: String): List<Found> {
        val taps = marker.tappable(text)
        val own = glossary?.marks(text).orEmpty().map(::asListed).filterNot { anotherWordHere(it, taps) }.sortedBy { it.start }
        val rest = ArrayList<TextWord>()
        for (w in taps) {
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
                            rest += sub.copy(start = sub.start + cursor, end = sub.end + cursor, until = sub.until + cursor)
                        }
                    }
                    cursor = maxOf(cursor, g.end)
                }
                if (cursor < w.end) {
                    val gap = text.substring(cursor, w.end)
                    marker.tappable(gap).forEach { sub ->
                        rest += sub.copy(start = sub.start + cursor, end = sub.end + cursor, until = sub.until + cursor)
                    }
                }
            }
        }
        return (
            own.map { g ->
                val surface = text.substring(g.start, g.end)
                // What the decks read there, in its sentence: « sèche » in « il sèche la terre » is sécher, not sec.
                Found(FoundWord(g.start, g.end, surface, inDeck(surface, g.word, readAt(g, taps)), underline = false), always = true, name = marker.isName(surface))
            } +
                rest.map { w ->
                    val surface = text.substring(w.start, w.end)
                    val listed = w.word?.let { lemmas[it.id] }
                    if (listed != null) {
                        Found(FoundWord(w.start, w.end, surface, cardFor(listed, w.word) ?: listed, underline = false), always = true)
                    } else {
                        Found(FoundWord(w.start, w.end, surface, w.word, underline = false, other = w.other), always = false)
                    }
                }
            ).sortedBy { it.word.start }
    }

    /** [mark] with the term the glossary lists, where it was found by one of the text's forms of it ([GlossaryItem.forms]). */
    private fun asListed(mark: WordMark): WordMark {
        val id = mark.word.id
        if (!id.startsWith(WordMarks.GLOSSARY_PREFIX)) return mark
        return mark.copy(word = mark.word.copy(term = id.removePrefix(WordMarks.GLOSSARY_PREFIX)))
    }

    /** The word the decks read where the glossary found [g], also when the decks take the apostrophe after it (« qu' »). */
    private fun readAt(g: WordMark, taps: List<TextWord>): MarkWord? =
        taps.firstOrNull { it.start == g.start && (it.end == g.end || it.end == g.end + 1) }?.word

    /**
     * Whether [g] is a card the glossary names with its article, « le bien » (wealth), found where the sentence reads
     * the same spelling as another word: « il voyait bien » is the adverb, which opens as anywhere else. A form the
     * glossary names (« coquine » for the noun coquin) stays that card wherever it is.
     */
    private fun anotherWordHere(g: WordMark, taps: List<TextWord>): Boolean {
        val named = g.word.takeUnless { it.id.startsWith(WordMarks.GLOSSARY_PREFIX) } ?: return false
        val card = marker.word(named.id) ?: return false
        val bare = ARTICLE.replace(named.term.trim(), "")
        if (bare.length == named.term.trim().length || !bare.equals(card.term, ignoreCase = true)) return false
        val there = readAt(g, taps) ?: return false
        return there.id != card.id && there.term.equals(card.term, ignoreCase = true)
    }

    /**
     * The card a glossary word opens, with the glossary's meaning as its note: the word the decks
     * read in the sentence when it is the same word, or else the card the glossary's term or the
     * text's spelling is on its own (« pieux » glossed under « pieu », a stake). Otherwise the
     * glossary word itself, which shows the text's meaning only.
     */
    private fun inDeck(surface: String, word: MarkWord, inText: MarkWord?): MarkWord =
        cardFor(word, inText)
            ?: word.takeIf { it.id in textOnly }
            ?: (WordMarks.deckWord(word.term, marker, word.gloss, meanings) ?: WordMarks.deckWord(surface, marker, word.gloss, meanings))?.copy(note = word.gloss)
            ?: word

    /** [card] with [glossaryWord]'s meaning as its note, when the glossary means that card; a card the text names opens as it is. */
    private fun cardFor(glossaryWord: MarkWord, card: MarkWord?): MarkWord? {
        if (!glossaryWord.id.startsWith(WordMarks.GLOSSARY_PREFIX)) return glossaryWord
        if (glossaryWord.id in textOnly || card == null || card.grammar || card.id.startsWith(WordMarks.GLOSSARY_PREFIX)) return null
        return card.takeIf { GlossaryCards.sameWord(glossaryWord.gloss, it.term, meanings[it.id] ?: listOf(it.gloss)) }
            ?.copy(note = glossaryWord.gloss)
    }

    private companion object {
        /** More paragraphs than the longest page of a text and its notes. */
        const val MAX_TEXTS = 400
        val ARTICLE = Regex("^(le|la|les|un|une|des) |^l['’]", RegexOption.IGNORE_CASE)
    }
}

/**
 * Finds the words of a text. Every word can be tapped: deck words and expressions, grammar words
 * (de, que, parce que), and names or rare words, which say they aren't in the word lists. A text's
 * own glossary (old or rare words) wins over the decks, but a glossary word that is a card of the
 * decks opens that card, with the text's meaning under it (see [GlossaryCards]).
 *
 * When [underline] is on, a dashed line marks the words worth noticing: deck words at or above the
 * learner's level that they haven't studied yet, and glossary words. Grammar words never get one.
 */
data class WordMarks(
    private val words: TextWords,
    private val from: Level,
    private val known: Set<String>,
    val underline: Boolean,
    private val part: TextPart = TextPart.All,
) {
    constructor(
        marker: WordMarker,
        glossary: WordMarker?,
        from: Level,
        known: Set<String>,
        underline: Boolean,
        /** The glossary's words by the id of the card their other forms open: see [glossaryLemmas]. */
        lemmas: Map<String, MarkWord> = emptyMap(),
        /** Every meaning of the cards a glossary word may be, by id: see [cardsToCheck]. */
        meanings: Map<String, List<String>> = emptyMap(),
        /** Glossary words that keep the text's meaning whatever a card says: see [textOnly]. */
        textOnly: Set<String> = emptySet(),
    ) : this(TextWords(marker, glossary, lemmas, meanings, textOnly), from, known, underline)

    fun find(text: String): List<FoundWord> = when (part) {
        TextPart.All -> all(text)
        TextPart.Term -> {
            val notation = AlternativeCards.notation(text)
            all(text).filter { it.word != null && notation.none { range -> it.start in range } }
        }
        TextPart.Quotes -> QUOTED.findAll(text).flatMap { quote ->
            val from = quote.range.first + 1
            val french = quote.groupValues[1]
            val notation = AlternativeCards.notation(french)
            val found = all(french).filter { word -> notation.none { range -> word.start in range } }
            // An English word is none of the deck's: « two fingers away ». A name isn't either, but it has a capital.
            val foreign = found.any { it.word == null && it.surface.first().isLowerCase() }
            found.filter { it.word != null && !foreign }.map { it.copy(start = it.start + from, end = it.end + from) }
        }.toList()
    }

    private fun all(text: String): List<FoundWord> = words.of(text).map { found ->
        val word = found.word
        val line = underline && !found.name && (found.always || word.word?.let(::worthNoticing) == true)
        if (line == word.underline) word else word.copy(underline = line)
    }

    private fun worthNoticing(word: MarkWord): Boolean = !word.grammar && word.level >= from && word.id !in known

    companion object {
        const val GLOSSARY_PREFIX = "glossary:"
        const val UNKNOWN_PREFIX = "unknown:"
        private val QUOTED = Regex("«([^«»]*)»")

        /**
         * A text's glossary as a marker. A term whose [GlossaryItem.card] names a card opens that card,
         * with the text's own meaning as its note. Every other term is the text's own here, and
         * [find] decides in each sentence whether it is a card of the decks.
         */
        fun glossaryMarker(items: List<GlossaryItem>, deck: WordMarker): WordMarker? {
            if (items.isEmpty()) return null
            // A card named by its dictionary form covers every form of it in the text, also one the decks read as another
            // word there (« qui mousse » when the glossary names mousser). A card named by another spelling loses its part
            // of speech, so it covers that spelling and its plural only, as any glossary word does (« bel » is not « belles »).
            return WordMarker(
                items.flatMap { item ->
                    val card = named(item, deck)
                    val word = card?.let { if (it.term.equals(item.term.trim(), ignoreCase = true)) it else it.copy(term = item.term, pos = null) }
                        ?: own(item)
                    item.forms.map { word.copy(term = it, pos = null) } + word
                },
                skipNames = false,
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
                if (word.id !in lemmas) lemmas[word.id] = named(item, deck) ?: own(item)
            }
            return lemmas
        }

        /**
         * The ids of the cards a text's glossary words may be, whose meanings [find] compares with the
         * glossary's. The words a glossary word only starts are never it, and leaving them out spares
         * building Browse's search index as a text opens.
         */
        fun cardsToCheck(items: List<GlossaryItem>, deck: WordMarker): Set<String> =
            items.flatMapTo(HashSet()) { item ->
                deck.lookup(item.term, suggestions = false).entries.map { it.id } + listOfNotNull(deck.dictionaryWord(item.term)?.id, item.card)
            }

        /** The glossary words whose [GlossaryItem.card] is empty: no card means what the text does. */
        fun textOnly(items: List<GlossaryItem>): Set<String> =
            items.filter { it.card == "" }.mapTo(HashSet()) { GLOSSARY_PREFIX + it.term }

        private fun named(item: GlossaryItem, deck: WordMarker): MarkWord? =
            item.card?.takeIf { it.isNotEmpty() }?.let(deck::word)?.copy(note = item.en)

        private fun own(item: GlossaryItem) = MarkWord(GLOSSARY_PREFIX + item.term, item.term, item.en, Level.C2)

        /**
         * The deck word that [term] is as a whole, if it is exactly one; never a grammar word. With
         * [meaning], only when the card means that too (see [GlossaryCards]): « point » glossed "not at
         * all" in an old text is not the card for a dot.
         */
        fun deckWord(term: String, deck: WordMarker, meaning: String? = null, meanings: Map<String, List<String>> = emptyMap()): MarkWord? {
            val trimmed = term.trim()
            val found = deck.tappable(trimmed).singleOrNull() ?: return null
            if (found.start != 0 || found.end < trimmed.length) return null
            return found.word?.takeIf {
                !it.grammar && (meaning == null || GlossaryCards.sameWord(meaning, it.term, meanings[it.id] ?: listOf(it.gloss)))
            }
        }
    }
}

/** What of a text can be tapped. */
enum class TextPart {
    All,
    /** The words with a meaning in a term as a card writes it, without its notation (see [AlternativeCards.notation]). */
    Term,
    /** The French that an English note quotes: « Repartir ». */
    Quotes,
}

/**
 * A word of a text, and whether it is underlined whatever the learner knows: a glossary word, or another form of one.
 * A [name] never is, since a hero's name comes back all through a story (« Avenant ») and is no word to learn.
 */
internal class Found(val word: FoundWord, val always: Boolean, val name: Boolean = false)

/** Where a tapped word stands for the learner. [Grammar] words are taught in lessons and have no card; [Unknown] ones aren't in the word lists. */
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
    /** For a grammar word: the id of the deck's card for it, which the sheet adds. The sheet still leads to the page of the word. */
    val card: String? = null,
    /** The form as written in the sentence when it differs from the dictionary headword. */
    val surface: String? = null,
    /** What the word means in the text being read, when its glossary says so. */
    val textNote: String? = null,
    /** Another word the tapped form can be, with a sheet of its own. */
    val other: MarkWord? = null,
    /** Its explicit meanings, while the learner has them shown. */
    val explicit: List<String> = emptyList(),
)

private data class OpenText(val glossary: List<GlossaryItem> = emptyList(), val lines: List<String> = emptyList())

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
    private val text = MutableStateFlow(OpenText())
    private var sheetJob: Job? = null
    private var learningId: String? = null

    /** What the voice was last asked for here, as it reads it. */
    private var asked: String? = null
    private val _marks = MutableStateFlow<WordMarks?>(null)
    val marks: StateFlow<WordMarks?> = _marks.asStateFlow()
    private val _sheet = MutableStateFlow<WordSheetUi?>(null)
    val sheet: StateFlow<WordSheetUi?> = _sheet.asStateFlow()

    init {
        scope.launch {
            deckReady.first { it }
            val marker = deck.finder.wordMarker()
            val relevantSettings = settingsRepo.settings
                .map { it.startLevel to it.markHardWords }
                .distinctUntilChanged()
            val region = settingsRepo.settings.map { it.region }.distinctUntilChanged()
            val textWords = combine(text, region) { open, shownIn -> open to shownIn }
                .map { (open, shownIn) ->
                    val items = open.glossary
                    val meanings = deck.getAll(WordMarks.cardsToCheck(items, marker)).mapValues { it.value.en }
                    TextWords(marker, WordMarks.glossaryMarker(items, marker), WordMarks.glossaryLemmas(items, marker), meanings, WordMarks.textOnly(items))
                        .also { words -> open.lines.forEach { words.of(Punctuation.display(it, shownIn)) } }
                }
                .flowOn(Dispatchers.Default)
            combine(relevantSettings, textWords, deck.observeStartedIds()) { (from, underline), words, known ->
                WordMarks(words, from, known, underline)
            }.collect { _marks.value = it }
        }
    }

    /**
     * A text with its glossary. Its [lines] are read ahead, in the background, so a long text opens
     * without the pause of finding its words while it is drawn.
     */
    fun setText(glossary: List<GlossaryItem>, lines: List<String>) {
        text.value = OpenText(glossary, lines)
    }

    /** How many words have been opened here. */
    internal var opened = 0
        private set

    fun open(word: MarkWord) {
        opened++
        val sheet = when {
            word.id.startsWith(WordMarks.GLOSSARY_PREFIX) -> WordSheetUi(null, word.term, word.gloss, surface = word.surface)
            word.id.startsWith(WordMarks.UNKNOWN_PREFIX) -> WordSheetUi(null, word.term, "", status = WordStatus.Unknown)
            word.grammar -> WordSheetUi(null, word.term, word.gloss, status = WordStatus.Grammar, note = word.note, card = word.card, surface = word.surface)
            else -> {
                openEntry(word.id, word.surface, textNote = word.note, other = word.other)
                return
            }
        }
        sheetJob?.cancel()
        sheetJob = scope.launch {
            // The words were found as the text opened, so a card made from one since isn't among them.
            // Offering to add the word again would make a second card of it.
            when (val own = deck.own.idForTerm(word.term)) {
                null -> _sheet.value = word.card?.let { sheet.copy(status = statusOf(study.cards(it))) } ?: sheet
                else -> showEntry(own, word.surface, textNote = word.gloss)
            }
        }
    }

    /** [textNote] is what a text's glossary says the word means there, shown under the card's meaning. */
    fun openEntry(id: String, surface: String? = null, textNote: String? = null, other: MarkWord? = null) {
        // A word tapped earlier, still loading, must not replace this one.
        sheetJob?.cancel()
        sheetJob = scope.launch { showEntry(id, surface, textNote, other) }
    }

    /** Shows the other word that the open one's form can be. Its sheet leads back to this one. */
    fun openOther() {
        val from = _sheet.value ?: return
        val other = from.other ?: return
        val back = from.entry?.let { MarkWord(it.id, from.term, from.gloss, it.level, it.pos) }
        openEntry(other.id, from.surface, other = back)
    }

    private suspend fun showEntry(id: String, surface: String?, textNote: String?, other: MarkWord? = null) {
        val entry = deck.get(id) ?: return
        val settings = settingsRepo.current()
        val cards = study.cards(id)
        _sheet.value = WordSheetUi(
            id,
            // With its feminine, as the card shows it: « ami/amie » rather than « ami » marked m./f.
            entry.shownTerm(),
            entry.en.joinToString("; "),
            entry,
            statusOf(cards),
            surface = surface,
            textNote = textNote?.takeIf { it.isNotBlank() && it !in entry.en },
            other = other,
            explicit = if (settings.showExplicit) entry.explicit else emptyList(),
        )
    }

    fun close() {
        sheetJob?.cancel()
        _sheet.value = null
    }

    /** Puts the open word at the front of the new cards, creating a custom card for glossary terms. */
    fun learn() {
        val current = _sheet.value ?: return
        if (current.added) return
        val id = current.id ?: current.card
        if (id != null) {
            if (learningId == id) return
            learningId = id
            scope.launch {
                try {
                    study.prioritise(id)
                    _sheet.update { if (it != null && (it.id ?: it.card) == id) it.copy(status = WordStatus.Queued, added = true) else it }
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
                    val savedId = addOwnWord(current.term, current.gloss, current.note, level, deck, study)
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

    fun speak(text: String) = say(Speaker.speakable(text))

    /** Reads [text] as it is written. */
    fun say(text: String) {
        asked = text
        scope.launch { speaker.say(text, settingsRepo.current()) }
    }

    /** Stops the voice if it still reads what was asked for here, and leaves another page's alone. */
    fun hush() {
        if (asked != null && speaker.speaking.value == asked) speaker.stop()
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
) = MarkedText(remember(text) { AnnotatedString(text) }, words, style, onWord, modifier, color)

/** The same for a sentence with a part in bold, such as the answer to a question. */
@Composable
fun MarkedText(
    text: AnnotatedString,
    words: WordMarks?,
    style: TextStyle,
    onWord: (MarkWord) -> Unit,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    /** Off for an English note, where only what it quotes is French. */
    french: Boolean = true,
) {
    val found = remember(text, words) { words?.find(text.text).orEmpty() }
    val tap by rememberUpdatedState(onWord)
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val place = remember { PlacedText() }
    val pressedWord = LocalPressedWord.current
    val open = remember(pressedWord) {
        { f: FoundWord ->
            val word = f.tapped()
            pressedWord.set(word.surface ?: word.term, place.of(layout, f.start, f.end), place.at)
            tap(word)
        }
    }
    val shown by rememberUpdatedState(found)
    DisposableEffect(pressedWord) {
        val words = object : WordsOnPage {
            override val at get() = place.at
            override fun wordAt(there: Offset) = place.offsetOf(layout, there)?.let { i -> shown.firstOrNull { i in it.start until it.end } }?.let { f -> { open(f) } }
        }
        pressedWord.add(words)
        onDispose { pressedWord.remove(words) }
    }
    val pressed = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
    val said = if (french) saidInFrench(text) else quotesInFrench(text)
    val annotated: AnnotatedString = if (found.isEmpty()) said else remember(text, found, pressed) {
        // Styles of our own, so Material doesn't paint every word as a blue, underlined link. There is none for a
        // word at rest: it would go over the text's own, and take away the line under a part that has one.
        val styles = TextLinkStyles(
            focusedStyle = SpanStyle(background = pressed),
            hoveredStyle = SpanStyle(background = pressed),
            pressedStyle = SpanStyle(background = pressed),
        )
        buildAnnotatedString {
            append(text)
            // What stands out in the sentence keeps its colour, also where it is a part of what opens: « en » in « est en retard ».
            // The link stays whole, or the keyboard and a screen reader would stop at each part.
            found.forEach { f -> addLink(LinkAnnotation.Clickable("word", styles) { open(f) }, f.start, f.end) }
        }
    }
    val underlined = remember(found) { found.filter { it.underline } }
    val lineColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)
    val meaningOf = stringResource(Res.string.word_action_meaning)
    val spoken = if (french) saidInFrench(text.text) else said
    val actions = remember(found, meaningOf) {
        found.sortedWith(compareBy({ !it.underline }, { it.word == null || it.word.grammar }, { it.word == null }, { it.start }))
            .distinctBy { it.tapped().id }
            .map { f -> CustomAccessibilityAction(meaningOf.replace("%1\$s", f.surface)) { open(f); true } }
    }
    // The words can come a moment after the page. The text has to stay the same Text then: one that is
    // being selected when another takes its place ends the app.
    Text(
        annotated,
        if (found.isEmpty()) modifier else modifier
            .onPlaced { place.at = it }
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

/** Where a text stands in the app's window. */
private class PlacedText {
    var at: LayoutCoordinates? = null

    /** The letter of [text] at [there] in the app's window. */
    fun offsetOf(text: TextLayoutResult?, there: Offset): Int? {
        val on = at?.takeIf { it.isAttached } ?: return null
        val here = on.windowToLocal(there)
        val line = (0 until (text ?: return null).lineCount).firstOrNull { here.y >= text.getLineTop(it) && here.y < text.getLineBottom(it) } ?: return null
        val near = text.getOffsetForPosition(here)
        // A place between two letters counts for the nearer one, which can be the one after.
        return listOf(near, near - 1).firstOrNull { i -> i in text.layoutInput.text.indices && text.getLineForOffset(i) == line && text.getBoundingBox(i).let { here.x >= it.left && here.x < it.right } }
    }

    fun of(text: TextLayoutResult?, start: Int, end: Int): PressedPlace? {
        val on = at?.takeIf { it.isAttached } ?: return null
        val all = text?.layoutInput?.text?.text ?: return null
        if (end > all.length) return null
        fun place(from: Int, to: Int) = text.getPathForRange(from, to).getBounds().let { Rect(on.localToWindow(it.topLeft), on.localToWindow(it.bottomRight)) }
        val starts = SentencePairs.starts(all)
        val first = starts.last { it <= start }
        return PressedPlace(place(start, end), place(first, starts.firstOrNull { it >= end } ?: all.length), place(0, all.length))
    }
}

/** What a tapped word means, how it is used, and a way to add it to the new cards. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WordSheet(
    ui: WordSheetUi,
    region: Region,
    onDismiss: () -> Unit,
    onLearn: () -> Unit,
    onSpeak: (String) -> Unit,
    onOpenEntry: ((String) -> Unit)?,
    onMakeOwn: ((String) -> Unit)?,
    onOpenGrammar: ((String) -> Unit)? = null,
    onOpenOther: () -> Unit = {},
    /** Whether a click outside, on what a text opens there, has opened that word here. */
    opensHere: (() -> Unit) -> Boolean = { false },
) {
    val pressed = LocalPressedWord.current
    val taken = remember { arrayOf(pressed.take(ui.surface, ui.term)) }
    // Another word of the text was clicked, or this one elsewhere. Until its meaning is here, the window stays where it is.
    val place = remember(pressed.count, ui.surface, ui.term) {
        if (pressed.isOneOf(ui.surface, ui.term)) taken[0] = pressed.take(ui.surface, ui.term)
        taken[0]
    }
    AppSheet(
        onDismissRequest = onDismiss,
        title = ui.term,
        heading = { WordHeading(ui, onSpeak) },
        fullHeight = true,
        size = WindowSize.Word,
        beside = place,
        onOutside = { at -> place != null && !place.word.contains(at) && pressed.wordAt(at)?.let(opensHere) == true },
        selectable = true,
    ) {
        WordMeaning(ui, region, onLearn, onSpeak, onOpenEntry, onMakeOwn, onOpenGrammar, onOpenOther)
    }
}

/** The word of a [WordSheet], under the form it has in the text, with the button to hear it and one to [close] its panel. */
@Composable
private fun WordHeading(ui: WordSheetUi, onSpeak: (String) -> Unit, close: (@Composable () -> Unit)? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // The text shows typographic apostrophes and the card's term has typed ones: « aujourd’hui » is not another form.
        // Nor is « amie » on the card « ami / amie », which shows it already.
        val shownForms = ui.entry?.takeIf { it.feminine.isNotEmpty() && ui.term != it.term }?.let { listOf(it.term) + it.feminine } ?: listOf(ui.term)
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
            WholeText(
                saidInFrench(fr(ui.term)),
                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = LocalCardFont.current),
                modifier = Modifier.weight(1f),
            )
            Tip(stringResource(Res.string.action_listen)) {
                IconButton(onClick = { onSpeak(ui.term) }, modifier = if (close == null && LocalSheetHeading.current != null) Modifier.pastEnd(Spacing.m) else Modifier) {
                    Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = stringResource(Res.string.action_listen))
                }
            }
            close?.invoke()
        }
    }
}

/** What a [WordSheet] says, for a sheet or for a panel with a button of its own to [close] it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WordMeaning(
    ui: WordSheetUi,
    region: Region,
    onLearn: () -> Unit,
    onSpeak: (String) -> Unit,
    onOpenEntry: ((String) -> Unit)?,
    onMakeOwn: ((String) -> Unit)?,
    onOpenGrammar: ((String) -> Unit)?,
    onOpenOther: () -> Unit,
    modifier: Modifier = Modifier,
    close: (@Composable () -> Unit)? = null,
) {
    val cueScroll = androidx.compose.foundation.rememberScrollState()
    ScrollCueBox(state = cueScroll, fadeColor = MaterialTheme.colorScheme.surfaceContainerLow, modifier = modifier.fillMaxWidth()) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(cueScroll).padding(start = 24.dp, end = 24.dp, bottom = sheetEnd()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (close == null) SheetTitle() else WordHeading(ui, onSpeak, close)
            // What it means here comes before what it can mean elsewhere.
            ui.textNote?.let { Text(stringResource(Res.string.word_in_this_text, en(it)), style = MaterialTheme.typography.titleMedium) }
            if (ui.gloss.isNotBlank()) Text(en(ui.gloss), style = MaterialTheme.typography.bodyLarge)
            ExplicitMeanings(ui.explicit)
            ui.other?.let { OtherReading(it, onOpenOther) }
            val entry = ui.entry
            if (entry != null) {
                FlowRow(Modifier.semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    CardTags(
                        level = entry.level, region = entry.region, register = entry.register.takeIf { it != Register.Neutral }, gender = entry.gender, pos = entry.pos,
                        type = entry.type.takeIf { it != EntryType.Word },
                    )
                }
            }
            // A note is English with French in it, so it is spaced as French is.
            ui.note?.let { Text(quotesInFrench(fr(it)), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            entry?.definition?.let { Text(quotesInFrench(fr(it)), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            entry?.examplesFor(region, includeOther = false)?.firstOrNull()?.let { ex ->
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(saidInFrench(fr(ex.fr)), style = MaterialTheme.typography.bodyMedium.copy(fontFamily = LocalCardFont.current))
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
                Button(onClick = onLearn, shapes = pressShapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(stringResource(Res.string.word_add), textAlign = TextAlign.Center) }
            }
            // A small word has a page with the lessons and the rules about it, which leads to its card.
            val small = ui.card != null || ui.status == WordStatus.Grammar
            val open = if (ui.id != null) onOpenEntry?.let { go -> { go(ui.id) } } else if (small) onOpenGrammar?.let { go -> { go(ui.term) } } else null
            if (open != null) {
                OutlinedButton(onClick = open, shapes = pressShapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(stringResource(Res.string.word_open))
                }
            }
            if (ui.id == null && !small && !canQuickAdd && !ui.added && onMakeOwn != null) {
                Button(onClick = { onMakeOwn(ui.term) }, shapes = pressShapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(stringResource(Res.string.word_make_own))
                }
            }
        }
    }
}

/** The other word a form can be, « déplacer » under « déplacé », on a row that opens it. */
@Composable
private fun OtherReading(word: MarkWord, onOpen: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(stringResource(Res.string.word_also_be), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(
            Modifier.fillMaxWidth().bleed(Spacing.s).heightIn(min = 48.dp).clip(MaterialTheme.shapes.medium).clickable(role = Role.Button, onClick = onOpen).padding(horizontal = Spacing.s),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(fontFamily = LocalCardFont.current, fontWeight = FontWeight.SemiBold)) { append(fr(word.term)) }
                    append(" · ${en(word.gloss)}")
                },
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
            )
            Chevron()
        }
    }
}

/** Puts [word] in the list of words looked up as its sheet opens, and not again when a turned phone draws the sheet anew. */
@Composable
private fun RecordLookUp(word: LookedUp?) {
    val lookUps = appContainer().lookUps
    var recorded by rememberSaveable { mutableStateOf<String?>(null) }
    val name = word?.let { "${it.kind} ${it.word} ${it.gloss}" }
    LaunchedEffect(name) {
        if (word != null && name != recorded) lookUps.record(word)
        recorded = name
    }
}

/** What the list of words looked up keeps of a sheet. A name or a word OuiLearn doesn't have leads nowhere, so it isn't kept. */
private fun WordSheetUi.lookedUp(): LookedUp? = when {
    entry != null -> LookedUp(LookedUpKind.Card, entry.id)
    // The learner has just made a card of it here, and it is in the list already.
    id != null -> null
    card != null || status == WordStatus.Grammar -> LookedUp(LookedUpKind.Grammar, term)
    status == WordStatus.NotInDeck && gloss.isNotBlank() -> LookedUp(LookedUpKind.Glossary, term, gloss)
    else -> null
}

/**
 * The sheet for [tools], shown while a word is open. The word joins those looked up, if it is [recorded].
 * A page that shows the word [in a panel][inPanel] of its own has a [WordPanel] for it.
 */
@Composable
fun WordSheetHost(
    tools: WordTools,
    sheet: WordSheetUi?,
    onOpenEntry: ((String) -> Unit)?,
    onMakeOwn: ((String) -> Unit)?,
    onOpenGrammar: ((String) -> Unit)?,
    recorded: Boolean = true,
    inPanel: Boolean = false,
) {
    if (recorded) RecordLookUp(sheet?.lookedUp())
    val open = sheet?.takeIf { !inPanel } ?: return
    WordSheet(
        open,
        LocalRegion.current,
        onDismiss = tools::close,
        onLearn = tools::learn,
        onSpeak = tools::speak,
        onOpenEntry = tools.closing(onOpenEntry),
        onMakeOwn = tools.closing(onMakeOwn),
        onOpenGrammar = tools.closing(onOpenGrammar),
        onOpenOther = tools::openOther,
        opensHere = { open -> tools.opened.let { before -> open(); tools.opened != before } },
    )
}

/** The same [word] in a panel of the page, beside its text or under it. */
@Composable
internal fun WordPanel(
    tools: WordTools,
    word: WordSheetUi,
    onOpenEntry: ((String) -> Unit)?,
    onMakeOwn: ((String) -> Unit)?,
    onOpenGrammar: ((String) -> Unit)?,
) {
    // Said by a screen reader as the panel comes up, since its focus stays on the text.
    Box(Modifier.fillMaxSize().semantics { paneTitle = word.term }) {
        key(word.term) {
            WordMeaning(
                word,
                LocalRegion.current,
                onLearn = tools::learn,
                onSpeak = tools::speak,
                onOpenEntry = tools.closing(onOpenEntry),
                onMakeOwn = tools.closing(onMakeOwn),
                onOpenGrammar = tools.closing(onOpenGrammar),
                onOpenOther = tools::openOther,
                modifier = Modifier.padding(top = 12.dp),
            ) {
                val label = stringResource(Res.string.action_close)
                Tip(label) { IconButton(onClick = tools::close, modifier = Modifier.pastEnd(Spacing.m)) { Icon(Icons.Outlined.Close, contentDescription = label) } }
            }
        }
    }
}

/** [go] once the word is closed, so that the way back leads to the page and not to its word. */
private fun WordTools.closing(go: ((String) -> Unit)?): ((String) -> Unit)? = go?.let { { to: String -> close(); it(to) } }
