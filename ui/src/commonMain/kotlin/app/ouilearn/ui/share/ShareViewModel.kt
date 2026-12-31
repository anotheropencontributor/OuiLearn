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

package app.ouilearn.ui.share

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.ouilearn.data.ContentRepository
import app.ouilearn.data.DeckRepository
import app.ouilearn.data.DocumentFiles
import app.ouilearn.data.HandedOver
import app.ouilearn.data.LearnedWord
import app.ouilearn.data.ProgressHistory
import app.ouilearn.data.SettingsRepository
import app.ouilearn.data.SharePeriod
import app.ouilearn.data.ShareRepository
import app.ouilearn.data.ShareSpan
import app.ouilearn.data.SharedWord
import app.ouilearn.data.SharedWords
import app.ouilearn.data.StatsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate

/** The parts of the picture that can be left out. [OutOf] says how many lessons and texts a routine in weeks has. */
enum class SharePart { Words, Lessons, Texts, OutOf, Keep }

/** A title in both interface languages. */
data class SharedTitle(val english: String, val french: String)

/** The words on the cards of a picture, and the one on its note. */
data class PlacedWords(val shown: List<SharedWord>, val keep: SharedWord?) {
    /** Puts [word] in the place [slot] of the cards, or on the note with null. A word already on the picture changes places with it. */
    fun with(slot: Int?, word: SharedWord): PlacedWords {
        val cards = shown.toMutableList()
        val other = cards.indexOfFirst { it.id == word.id }
        if (slot == null) {
            if (other < 0 || keep == null || cards.any { it.id == keep.id }) return copy(keep = word)
            cards[other] = keep
            return PlacedWords(cards, word)
        }
        if (slot !in cards.indices) return this
        val note = if (word.id == keep?.id && other < 0) cards[slot] else keep
        if (other >= 0) cards[other] = cards[slot]
        cards[slot] = word
        return PlacedWords(cards, note)
    }
}

/** What a period holds, before the learner changes the picture. */
data class SharedPeriod(
    val period: SharePeriod,
    /** Words that became known in it. */
    val fresh: Int,
    /** Too few new words to lead with, so the words are those known already and reviewed in it. */
    val keeping: Boolean,
    /**
     * Every word known, for [ShareSpan.SoFar] and for a time with few new words that is still under
     * way. One that is over has none, as today's count would stand under its dates.
     */
    val known: Int?,
    /** The words on the cards, and the one on the note, as the app chose them. */
    val shown: List<SharedWord>,
    val keep: SharedWord?,
    /** The words the learner can put there, up to [SharedWords.POOL] of the deck's, then their own cards. */
    val choices: List<SharedWord>,
    val lessons: List<SharedTitle>,
    val texts: List<SharedTitle>,
    /** The four words come from the four seasons, in order. */
    val seasons: Boolean,
) {
    /** The number the picture leads with, or null when it has none. */
    val figure: Int? get() = (known ?: fresh.takeUnless { keeping })?.takeIf { it > 0 }

    /** Only reviews so far, of words that are still being learned: the picture would have a title and nothing else. */
    val isBare: Boolean get() = figure == null && shown.isEmpty() && keep == null && lessons.isEmpty() && texts.isEmpty()
}

data class ShareState(
    val span: ShareSpan = ShareSpan.Week,
    /** The [spans][ShareSpan] with something to show. */
    val spans: Set<ShareSpan> = emptySet(),
    val today: LocalDate? = null,
    val earlier: Boolean = false,
    val later: Boolean = false,
    /** Null while it is read, and for good when there is nothing to share yet ([empty]). */
    val content: SharedPeriod? = null,
    val empty: Boolean = false,
    val parts: Set<SharePart> = setOf(SharePart.Words, SharePart.Lessons, SharePart.Texts),
)

class ShareViewModel(
    private val share: ShareRepository,
    private val stats: StatsRepository,
    private val deck: DeckRepository,
    private val content: ContentRepository,
    private val settings: SettingsRepository,
    private val files: DocumentFiles<String>,
) : ViewModel() {
    private val _state = MutableStateFlow(ShareState())
    val state: StateFlow<ShareState> = _state.asStateFlow()

    private var history: ProgressHistory? = null
    private var periods: Map<ShareSpan, List<SharePeriod>> = emptyMap()
    private val at = mutableMapOf<ShareSpan, Int>()
    private var reading: Job? = null

    init {
        viewModelScope.launch {
            val read = withContext(Dispatchers.IO) { share.history() }
            history = read
            periods = ShareSpan.entries.associateWith(read::periods)
            for ((span, all) in periods) at[span] = read.opening(all)
            _state.update { it.copy(today = read.today, spans = periods.filterValues { p -> p.isNotEmpty() }.keys) }
            // What was done before the app kept the dates has no week to show, only So far.
            show(ShareSpan.entries.firstOrNull { !periods[it].isNullOrEmpty() } ?: ShareSpan.Week)
        }
    }

    fun show(span: ShareSpan) = open(span, at[span] ?: -1)

    /** An arrow can be tapped again before it greys out, so a step past either end does nothing. */
    fun step(by: Int) {
        val span = _state.value.span
        val to = (at[span] ?: return) + by
        if (to in periods[span].orEmpty().indices) open(span, to)
    }

    fun toggle(part: SharePart) = _state.update { it.copy(parts = if (part in it.parts) it.parts - part else it.parts + part) }

    /** Changes a word of the picture: see [PlacedWords.with]. */
    fun choose(slot: Int?, word: SharedWord) = _state.update { s ->
        val now = s.content ?: return@update s
        val placed = PlacedWords(now.shown, now.keep).with(slot, word)
        // A year's words stop being one from each season once the learner picks another.
        s.copy(content = now.copy(shown = placed.shown, keep = placed.keep, seasons = now.seasons && placed.shown == now.shown))
    }

    suspend fun save(file: String, png: ByteArray): HandedOver = files.keep(file, png)

    private fun open(span: ShareSpan, index: Int) {
        val all = periods[span].orEmpty()
        val period = all.getOrNull(index)
        reading?.cancel()
        _state.update { it.copy(span = span, earlier = index > 0, later = index in 0 until all.lastIndex, content = null, empty = period == null) }
        if (period == null) return
        at[span] = index
        reading = viewModelScope.launch {
            val read = withContext(Dispatchers.IO) { read(period) }
            // So far has all that the others have, and words marked as known besides. Without anything there, no other time has a picture.
            val empty = read.isBare && withContext(Dispatchers.IO) { periods[ShareSpan.SoFar].orEmpty().all { read(it).isBare } }
            _state.update { it.copy(content = read.takeUnless { empty }, empty = empty) }
        }
    }

    private suspend fun read(period: SharePeriod): SharedPeriod {
        val history = checkNotNull(history)
        val s = settings.current()
        val fresh = history.learnedIn(period)
        val quiet = fresh.size < SharedWords.SHOWN
        // After a quiet time the words are those that were reviewed in it, as the title says.
        val words = if (quiet) stats.keptWords(period.from, period.to).map { LearnedWord(it, period.to) } + fresh else fresh
        val pool = SharedWords.pool(words.distinctBy { it.id }, period)
        val days = pool.associate { it.id to it.day }
        val read = deck.shared(pool.map { it.id }, content.heavy())
        val fromDeck = read.filterNot { it.own }
        val bySeason = fromDeck.groupBy { SharedWords.season(days.getValue(it.id)) }
        val seasons = period.span == ShareSpan.Year && !quiet && bySeason.size == 4
        val chosen = if (seasons) {
            (0..3).map { season -> SharedWords.choose(bySeason.getValue(season), 2).let { it.getOrNull(season % 2) ?: it.first() } }
        } else {
            SharedWords.choose(fromDeck, SharedWords.SHOWN)
        }
        val left = fromDeck.filter { word -> chosen.none { it.french == word.french } }
        val lessons = content.lessons().lessons.associateBy { it.id }
        val texts = content.reading().texts.associateBy { it.id }
        val known = if (period.span == ShareSpan.SoFar || quiet && history.today in period) stats.wordsKnown().takeIf { it > 0 } else null
        return SharedPeriod(
            period = period,
            fresh = fresh.size,
            keeping = quiet && (known != null || chosen.isNotEmpty()),
            known = known,
            shown = chosen,
            keep = SharedWords.keep(left, chosen),
            choices = fromDeck.sortedBy { it.french.substringAfter(' ') } + read.filter { it.own },
            lessons = history.lessonsIn(period).mapNotNull { id -> lessons[id]?.let { SharedTitle(it.title, it.titleFr ?: it.title) } },
            texts = history.textsIn(period).mapNotNull { id -> texts[id]?.let { SharedTitle(it.title, it.title) } },
            seasons = seasons,
        )
    }
}

/** The words of the cards [ids] that can go on a picture, in their order. */
internal suspend fun DeckRepository.shared(ids: List<String>, heavy: Set<String>): List<SharedWord> {
    val entries = getAll(ids)
    return ids.mapNotNull { id -> entries[id]?.let { SharedWords.of(it, heavy) } }
}

/** The cards of the topics whose words wait until there are no others. */
internal suspend fun ContentRepository.heavy(): Set<String> =
    topics().filter { it.id in SharedWords.HEAVY_TOPICS }.flatMapTo(HashSet()) { it.entries }

/** Writes [png] to [file], and says whether it is where the learner wants it. */
internal suspend fun DocumentFiles<String>.keep(file: String, png: ByteArray): HandedOver = withContext(Dispatchers.IO) {
    try {
        write(file, png)
        handOver(file)
    } catch (e: Exception) {
        if (e is CancellationException) throw e
        HandedOver.Failed
    }
}
