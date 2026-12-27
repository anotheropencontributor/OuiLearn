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
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.PhraseFamily
import app.ouilearn.core.text.BrowseSearch
import app.ouilearn.data.DeckRepository.Companion.CUSTOM_PREFIX
import app.ouilearn.data.db.EntryRow
import app.ouilearn.data.db.OuiDatabase
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** The text Browse searches in each entry. */
class SearchTexts internal constructor(private val db: OuiDatabase, kept: KeptLists) {
    private val accentedTexts = kept.list<AccentedSearchTexts>()
    private val explicitMeanings = kept.list<Map<String, ExplicitMeanings>>()
    private val cardPhrases = kept.list<CardPhrases>()
    private val englishAnswers = kept.list<EnglishAnswers>()

    /** The explicit meanings of the words that have some, by id, for searches with **Show explicit meanings** on. */
    suspend fun explicit(): Map<String, ExplicitMeanings> = explicitMeanings.get {
        db.entries().withExplicit().associate { it.id to ExplicitMeanings(DeckParser.decodeEntry(it.json).explicit) }
    }

    /**
     * The phrases of [rows], every entry as Browse has it. Kept while their texts stay the same, so opening the
     * search again or answering a card doesn't read them all once more.
     */
    suspend fun phrases(rows: List<EntryRow>): CardPhrases = cardPhrases.get(CardPhrases.fingerprint(rows)) { CardPhrases(rows) }

    /** The cards by the English a learner may type for them that their search text doesn't have, kept until the cards change. */
    suspend fun answers(): EnglishAnswers = englishAnswers.get {
        coroutineScope {
            val rows = db.entries().allJson()
            val parts = rows.chunked(rows.size / PARTS + 1).map { part ->
                async { part.map { row -> row.id to EnglishAnswers.keys(SEARCH_FIELDS_JSON.decodeFromString(AnswerFields.serializer(), row.json)) } }
            }
            EnglishAnswers(parts.awaitAll().flatten())
        }
    }

    /** [answers] if they are read already, else null. */
    fun answersIfRead(): EnglishAnswers? = englishAnswers.current()

    /**
     * Every entry's search text with its accents, by id, for Browse with **Strict accents in search**
     * on. The texts stored with the entries leave accents out. Read once, off the main thread, and
     * kept until the cards change. Only the fields searched are decoded, and the 20,000 entries are
     * split across the cores, since a search waits for this.
     */
    suspend fun accented(): AccentedSearchTexts = accentedTexts.get {
        coroutineScope {
            val rows = db.entries().allJson()
            val parts = rows.chunked(rows.size / PARTS + 1).map { part ->
                async {
                    val texts = ArrayList<Pair<String, String>>(part.size)
                    val stored = ArrayList<Pair<String, String>>()
                    for (row in part) {
                        // As stored, not in the learner's English spelling: Browse searches every spelling.
                        val fields = searchFields(row.json)
                        texts += row.id to fields.joinToString(" | ") { BrowseSearch.normalize(it, strictAccents = true) }
                        if (row.id.startsWith(CUSTOM_PREFIX)) {
                            stored += row.id to fields.joinToString(" | ") { BrowseSearch.normalize(it, strictAccents = false) }
                        }
                    }
                    texts to stored
                }
            }.awaitAll()
            AccentedSearchTexts(
                parts.flatMap { it.first }.toMap(HashMap(rows.size * 4 / 3 + 1)),
                parts.flatMap { it.second }.toMap(),
            )
        }
    }

    /** [accented] if they are read already, else null. */
    fun accentedIfRead(): AccentedSearchTexts? = accentedTexts.current()

    /** Lets the accented texts go, a few MB, once **Strict accents in search** is off. */
    fun dropAccented() = accentedTexts.clear()

    companion object {
        /** How many pieces the entries are read in, to use the cores a phone has. */
        private const val PARTS = 4

        private val SEARCH_FIELDS_JSON = Json { ignoreUnknownKeys = true }

        /**
         * What Browse searches in an entry; without [accents] unless the learner asked for them (see [accented]).
         * An unlisted word isn't found by its synonyms or its tags: « sein » is no search for a crude word that means
         * the same, nor « fréquence » for all of them. A lesson's sentence is unlisted too, and is
         * still found by the other sentences that say the same.
         */
        fun of(entry: Entry, accents: Boolean = false): String = buildList {
            add(entry.term)
            addAll(entry.feminine)
            addAll(entry.en)
            entry.variants.forEach { add(it.term) }
            if (!entry.unlisted || entry.type == EntryType.Sentence) {
                entry.synonyms.forEach { add(it.term) }
                addAll(PhraseFamily.searched(entry.tags))
            }
        }.joinToString(" | ") { BrowseSearch.normalize(it, strictAccents = accents) }

        /** [of] with accents, from an entry's json, decoding only the fields it reads. */
        internal fun accentedOf(json: String): String =
            searchFields(json).joinToString(" | ") { BrowseSearch.normalize(it, strictAccents = true) }

        /** The fields [of] reads, in its order, from an entry's json, decoding only those. */
        private fun searchFields(json: String): List<String> {
            val e = SEARCH_FIELDS_JSON.decodeFromString(SearchFields.serializer(), json)
            return buildList {
                add(e.term)
                addAll(e.feminine)
                addAll(e.en)
                e.variants.forEach { add(it.term) }
                if (!e.unlisted || e.type == EntryType.Sentence) {
                    e.synonyms.forEach { add(it.term) }
                    addAll(PhraseFamily.searched(e.tags))
                }
            }
        }
    }
}

/**
 * Browse's search texts with accents, by entry id ([SearchTexts.accented]). The learner's own cards
 * also keep the text stored with them when these were read, so a card edited since is told apart.
 */
class AccentedSearchTexts internal constructor(
    private val texts: Map<String, String>,
    private val customStored: Map<String, String>,
) {
    /** The text with accents of entry [id], whose stored search text is now [stored]; null if none is current. */
    fun of(id: String, stored: String): String? =
        texts[id]?.takeIf { customStored[id].let { then -> then == null || then == stored } }
}

/** The [meanings] a word has in Entry.explicit, as stored, and the texts Browse searches them in. */
class ExplicitMeanings(val meanings: List<String>) {
    private val plain = meanings.map { BrowseSearch.normalize(it, strictAccents = false) }
    private val accented = meanings.map { BrowseSearch.normalize(it, strictAccents = true) }

    /** What to search, to go after the entry's own search text. */
    fun text(accents: Boolean): String = (if (accents) accented else plain).joinToString("") { " | $it" }

    /** The first meaning [search] finds. */
    fun matching(search: BrowseSearch): String? = meanings.firstOrNull { search.matchesText(it) }
}

/** The fields of an entry's json that Browse searches (see [SearchTexts.of]). */
@Serializable
private class SearchFields(
    val type: EntryType,
    val term: String,
    val en: List<String> = emptyList(),
    val feminine: List<String> = emptyList(),
    val variants: List<SearchAlternative> = emptyList(),
    val synonyms: List<SearchAlternative> = emptyList(),
    val tags: List<String> = emptyList(),
    val unlisted: Boolean = false,
)

@Serializable
private class SearchAlternative(val term: String)
