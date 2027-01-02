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

import app.ouilearn.core.deck.DeckParser
import app.ouilearn.data.DeckRepository.Companion.QUERY_CHUNK
import app.ouilearn.data.db.CardEntity
import app.ouilearn.data.db.OuiDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Words that a new one is kept apart from, because the learner starts them the same day or has only just started them.
 * [links] has the words that each of them names as another word for the same thing, for those that name one.
 */
internal class MetWords(val ids: Set<String>, val links: Map<String, Set<String>>) {
    operator fun plus(other: MetWords) = MetWords(ids + other.ids, links + other.links)
}

/** Keeps two words for one thing on different days. A pair met together is hard to keep apart. */
internal class WordPairs(private val db: OuiDatabase) {
    /**
     * Those still new on the study day from [dayStart] to [dayEnd]. A word that is only reviewed isn't one of them: « salut » would
     * wait for weeks, since « bonjour », « au revoir », or « ciao » has a review on most days. Nor is one that has been in its
     * first steps for more than [RECENT_DAYS] days, or a word missed every day would hold the other for good.
     */
    suspend fun starting(dayStart: Long, dayEnd: Long) =
        met(db.cards().startingSince(dayStart, dayEnd, recent = dayStart - RECENT_DAYS * StudyRepository.DAY_MILLIS.toLong()).toSet())

    suspend fun met(ids: Set<String>) = MetWords(ids, links(ids))

    /** [cards] with those behind the others that say the same as one before them or in [met]. See [pairsApart]. */
    suspend fun apart(
        cards: List<CardEntity>,
        met: MetWords,
        asked: Set<String> = emptySet(),
        starting: Set<String> = emptySet(),
        startedToday: Set<String> = emptySet(),
    ): List<CardEntity> = pairsApart(cards, met.ids, met.links + links(cards.map { it.entryId }), asked, starting, startedToday)

    /**
     * [cards] as [apart] has them, and with a word behind its opposite too: « ci-dessous » waits when « ci-dessus » comes
     * before it. Easier words come by their rarity, which puts such a pair side by side.
     */
    suspend fun apartWithOpposites(cards: List<CardEntity>, met: MetWords): List<CardEntity> {
        val ids = cards.map { it.entryId }
        val links = met.links + links(ids)
        val opposites = opposites(met.ids + ids)
        return pairsApart(cards, met.ids, (links.keys + opposites.keys).associateWith { links[it].orEmpty() + opposites[it].orEmpty() })
    }

    /** The words among [ids] that each of them names as its opposite. A card gives an opposite by its spelling alone. */
    private suspend fun opposites(ids: Set<String>): Map<String, Set<String>> = withContext(Dispatchers.Default) {
        val rows = ids.chunked(QUERY_CHUNK).flatMap { db.entries().getAll(it) }
        val byTerm = rows.groupBy({ it.term }, { it.id })
        rows.filter { OPPOSITES in it.json }
            .associate { row -> row.id to DeckParser.decodeEntry(row.json).antonyms.flatMapTo(HashSet()) { byTerm[it.term].orEmpty() } }
    }

    private suspend fun links(ids: Collection<String>): Map<String, Set<String>> = withContext(Dispatchers.Default) {
        ids.distinct().chunked(QUERY_CHUNK).flatMap { db.entries().getAll(it) }
            .filter { LINK in it.json }
            .associate { row -> row.id to DeckParser.decodeEntry(row.json).let { e -> (e.variants + e.synonyms).mapNotNullTo(HashSet()) { it.card } } }
    }

    private companion object {
        const val RECENT_DAYS = 2

        /** In the stored entry of a word that names another word's card. */
        const val LINK = "\"card\":\""

        /** In the stored entry of a word that has an opposite. */
        const val OPPOSITES = "\"antonyms\":"
    }
}

/**
 * [cards] with two words for one thing on different days: « une fin de semaine » waits when « un
 * week-end » comes before it or is in [met]. [links] has the words that each word names, and one of a pair
 * is enough to name the other. Such a card only goes behind the others, so a day never has fewer new cards
 * for it. One the learner [asked] for keeps its place, unless they asked for both, as a lesson that teaches
 * the pair does: then it waits when the other is [starting] now or has [startedToday].
 */
internal fun pairsApart(
    cards: List<CardEntity>,
    met: Set<String>,
    links: Map<String, Set<String>>,
    asked: Set<String> = emptySet(),
    starting: Set<String> = emptySet(),
    startedToday: Set<String> = emptySet(),
): List<CardEntity> {
    if (links.isEmpty()) return cards
    val coming = HashSet(met)
    val askedComing = HashSet(startedToday)
    val (now, later) = cards.partition { card ->
        val id = card.entryId
        val among = if (id in asked) askedComing else coming
        val pair = links[id].orEmpty().any { it in among } || among.any { id in links[it].orEmpty() }
        if (!pair) {
            coming += id
            if (id in starting) askedComing += id
        }
        !pair
    }
    return now + later
}
