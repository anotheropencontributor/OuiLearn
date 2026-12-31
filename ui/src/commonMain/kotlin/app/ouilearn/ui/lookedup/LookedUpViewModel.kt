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

package app.ouilearn.ui.lookedup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.ouilearn.core.deck.Articles
import app.ouilearn.core.deck.Gender
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.text.MarkWord
import app.ouilearn.core.text.composeAccents
import app.ouilearn.data.LookUpsKept
import app.ouilearn.data.LookedUp
import app.ouilearn.data.LookedUpKind
import app.ouilearn.ui.EntryRoute
import app.ouilearn.ui.GrammarWordRoute
import app.ouilearn.ui.components.WordMarks
import app.ouilearn.ui.components.WordTools
import app.ouilearn.ui.components.addOwnWord
import app.ouilearn.ui.entry.addGrammarWord
import app.ouilearn.ui.grammarInPane
import app.ouilearn.ui.platform.AppServices
import app.ouilearn.ui.wordInPane
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** A looked-up word as its list shows it. [added] is true once it is among the learner's cards. */
data class LookedUpRow(
    /** What the list keeps of it: two after a text's word was looked up again as the learner's own card. */
    val words: List<LookedUp>,
    val term: String,
    val meaning: String,
    val gender: Gender? = null,
    val region: Region? = null,
    val added: Boolean = false,
    /** An unlisted word, such as a swear word, that isn't among the learner's cards: it shows only on the list's own page. */
    val outOfSight: Boolean = false,
    /** The card it opens, or null for a grammar word and for a word only a text explains. */
    val cardId: String? = null,
    val grammar: MarkWord? = null,
) {
    /** When it was last looked up. */
    val at: Long get() = words.first().at

    val key: String get() = cardId ?: words.first().let { "${it.kind}:${it.word}:${it.gloss}" }

    /** Its page, or null for a word that only has a sheet, and the page's name beside a list. */
    val page: Any? get() = cardId?.let(::EntryRoute) ?: grammar?.let { GrammarWordRoute(it.term) }
    val inPane: String? get() = cardId?.let(::wordInPane) ?: grammar?.let { grammarInPane(it.term) }
}

class LookedUpViewModel(private val data: AppServices) : ViewModel() {
    /** The last word looked up first, or null until they are read. A card that was deleted is left out. */
    val rows: StateFlow<List<LookedUpRow>?> = combine(data.lookUps.current.filterNotNull(), data.study.observeInQueue(), ::rows)
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val kept: StateFlow<LookUpsKept?> = data.settings.settings.map { it.lookUpsKept }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val adding = HashSet<String>()

    private val _sheets = MutableStateFlow<WordTools?>(null)

    /** The sheet of a word without a page, once one was asked for: it reads the whole word list. */
    val sheets: StateFlow<WordTools?> = _sheets.asStateFlow()

    private suspend fun rows(words: List<LookedUp>, queue: Set<String>): List<LookedUpRow> {
        data.deckReady.first { it }
        val cards = data.deck.getAll(words.filter { it.kind == LookedUpKind.Card }.map { it.word })
        val grammar = if (words.any { it.kind == LookedUpKind.Grammar }) data.deck.finder.wordMarker().allGrammarWords().associateBy { it.term } else emptyMap()
        val own = if (words.any { it.kind != LookedUpKind.Card }) data.deck.own.all().associateBy { spelling(it.term) } else emptyMap()
        val rows = words.mapNotNull { word ->
            when (word.kind) {
                LookedUpKind.Card -> cards[word.word]
                LookedUpKind.Glossary -> own[spelling(word.word)]
                LookedUpKind.Grammar -> null
            }?.let { entry ->
                return@mapNotNull LookedUpRow(
                    listOf(word),
                    Articles.withArticle(entry) ?: entry.shownTerm(),
                    entry.en.take(MEANINGS).joinToString("; "),
                    entry.gender,
                    entry.region.takeIf { it != Region.All },
                    added = entry.id in queue,
                    outOfSight = entry.unlisted && entry.id !in queue,
                    cardId = entry.id,
                )
            }
            when (word.kind) {
                LookedUpKind.Card -> null
                LookedUpKind.Glossary -> LookedUpRow(listOf(word), word.word, word.gloss.orEmpty())
                LookedUpKind.Grammar -> grammar[word.word]?.let { LookedUpRow(listOf(word), it.term, it.gloss, added = (own[spelling(it.term)]?.id ?: it.card) in queue, grammar = it) }
            }
        }
        return rows.groupBy { it.key }.values.map { same -> same.first().copy(words = same.flatMap { it.words }) }
    }

    private fun spelling(term: String): String = composeAccents(term.trim()).lowercase()

    fun keep(kept: LookUpsKept) = viewModelScope.launch { data.settings.update { it.copy(lookUpsKept = kept) } }

    /** Shows the meaning of a word that has no page. */
    fun openSheet(row: LookedUpRow) {
        val tools = _sheets.value ?: WordTools(data.deck, data.deckReady, data.settings, data.speaker, data.study, viewModelScope).also { _sheets.value = it }
        tools.open(MarkWord(WordMarks.GLOSSARY_PREFIX + row.term, row.term, row.meaning, Level.C2))
    }

    /** Puts the word at the front of the new cards, as its own page does. */
    fun add(row: LookedUpRow) {
        if (row.added || !adding.add(row.key)) return
        viewModelScope.launch {
            try {
                // Also when the page closes meanwhile: a card made for it would else stay behind the others.
                withContext(NonCancellable) {
                    // A card made for it before and ignored since comes back.
                    val card = row.cardId ?: data.deck.own.idForTerm(row.term)
                    when {
                        card != null -> data.study.prioritise(card)
                        row.grammar != null -> addGrammarWord(row.grammar, data.deck, data.study)
                        else -> addOwnWord(row.term, row.meaning, note = null, data.settings.current().startLevel, data.deck, data.study)
                    }
                }
            } finally {
                adding -= row.key
            }
        }
    }

    fun remove(row: LookedUpRow) {
        val _ = data.lookUps.remove(row.words)
    }

    /** Empties the list, and returns what was in it. */
    fun clear(): List<LookedUp> {
        val all = data.lookUps.current.value.orEmpty()
        // In the app's scope, so that leaving the page doesn't stop it.
        data.scope.launch { data.lookUps.clear() }
        return all
    }

    suspend fun putBack(words: List<LookedUp>) = data.lookUps.putBack(words)

    private companion object {
        /** As many as a line has room for. */
        const val MEANINGS = 3
    }
}
