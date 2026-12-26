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

package app.ouilearn.data

import app.ouilearn.core.progress.IdTable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.decodeFromJsonElement

/** How long the words looked up stay in their list. Stored by name, so never rename one. */
enum class LookUpsKept { None, Week, UntilCleared }

/**
 * What a looked-up word is: a card, by its id, a grammar word, by its term, or a word that only a
 * text's glossary explains, by its term and that meaning. The names are stored.
 */
enum class LookedUpKind { Card, Grammar, Glossary }

/** A word whose page or sheet was opened, and when, in milliseconds since 1970. */
@Serializable
data class LookedUp(val kind: LookedUpKind, val word: String, val gloss: String? = null, val at: Long = 0L) {
    fun sameWord(other: LookedUp): Boolean = kind == other.kind && word == other.word && gloss == other.gloss
}

/**
 * The words the learner looked up, the last one first and each of them once, for as long as
 * [kept] says. The list is about this device: it is in no backup, a restore leaves it alone, and it
 * is no part of the learner's progress.
 *
 * Every change also takes out what has been there too long, and so does each start, each new choice of
 * how long to keep them, and each minute the app stays open.
 */
class LookUps(
    private val prefs: KeyValueStore,
    private val kept: Flow<LookUpsKept>,
    private val scope: CoroutineScope,
    looks: Flow<Unit> = emptyFlow(),
    private val clock: () -> Long = ::nowMillis,
) {
    private val changing = Mutex()
    private val _current = MutableStateFlow<List<LookedUp>?>(null)

    /** Null until the list has been read. */
    val current: StateFlow<List<LookedUp>?> = _current.asStateFlow()

    init {
        scope.launch { combine(kept.distinctUntilChanged(), merge(looks, everyMinute)) { _, _ -> }.collect { change { it } } }
    }

    /** Puts [word] first, unless nothing is kept. */
    fun record(word: LookedUp) = inTurn { words -> listOf(word.copy(at = clock())) + words.filterNot(word::sameWord) }

    fun remove(gone: List<LookedUp>) = inTurn { words -> words.filter { word -> gone.none(word::sameWord) } }

    /** Takes off the words whose cards have the ids [gone], once those are deleted. */
    fun removeCards(gone: Collection<String>) = gone.toSet().let { ids -> inTurn { words -> words.filterNot { it.kind == LookedUpKind.Card && it.word in ids } } }

    /** Puts back what was removed, where it was. A word looked up again since stays where it is now. */
    suspend fun putBack(removed: List<LookedUp>) = change { words ->
        (words + removed.filter { gone -> words.none(gone::sameWord) }).sortedByDescending { it.at }
    }

    suspend fun clear() = change { emptyList() }

    /** Files words under the current IDs of renamed cards, as listed in `deck/ids.json`. */
    suspend fun rename(table: IdTable) {
        if (table.renamed.isEmpty()) return
        change { words -> words.map { if (it.kind == LookedUpKind.Card) it.copy(word = table.current(it.word)) else it }.once() }
    }

    /** Changes asked for one after the other are made in that order, so two quick look-ups don't change places. */
    private fun inTurn(step: (List<LookedUp>) -> List<LookedUp>) = scope.launch(start = CoroutineStart.UNDISPATCHED) { change(step) }

    private suspend fun change(step: (List<LookedUp>) -> List<LookedUp>) = changing.withLock {
        withContext(Dispatchers.IO) {
            val before = _current.value ?: read()
            val after = inTime(step(before), kept.first())
            if (after != before) prefs.edit { if (after.isEmpty()) remove(KEY) else putString(KEY, Json.encodeToString(after)) }
            _current.value = after
        }
    }

    private fun inTime(words: List<LookedUp>, kept: LookUpsKept): List<LookedUp> {
        if (kept == LookUpsKept.None) return emptyList()
        val now = clock()
        // A clock that lost the date says nothing about how old a word is.
        if (now < CLOCK_LOST) return words
        // Looked up while the clock was ahead or had lost the date: the week starts now, or the word would stay for years or go at once.
        val dated = words.map { if (it.at in CLOCK_LOST..now) it else it.copy(at = now) }
        return if (kept == LookUpsKept.Week) dated.filter { now - it.at < WEEK } else dated
    }

    /** What can't be read, from a damaged file or a later version, is left out by itself. */
    private fun read(): List<LookedUp> = try {
        prefs.string(KEY)?.let { stored -> (Json.parseToJsonElement(stored) as? JsonArray)?.mapNotNull(::word) }.orEmpty().once()
    } catch (_: SerializationException) {
        emptyList()
    }

    private fun word(stored: JsonElement): LookedUp? = try {
        lenient.decodeFromJsonElement<LookedUp>(stored)
    } catch (_: IllegalArgumentException) {
        null
    }

    private fun List<LookedUp>.once() = distinctBy { Triple(it.kind, it.word, it.gloss) }

    internal companion object {
        const val KEY = "words"
        const val WEEK = 7 * 86_400_000L

        /** 1 October 2024, before the first version of the app. */
        const val CLOCK_LOST = 19_997 * 86_400_000L

        private val lenient = Json { ignoreUnknownKeys = true }
    }
}
