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

import app.ouilearn.core.conjugation.ConjugationVerb
import app.ouilearn.core.conjugation.VerbMeanings
import app.ouilearn.core.conjugation.VerbSenses
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Gender
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.deck.Register
import app.ouilearn.core.gender.GenderQuestion
import app.ouilearn.core.gender.GenderTrainer
import app.ouilearn.core.gender.NounGender
import app.ouilearn.core.phrases.LinkingWords
import app.ouilearn.core.phrases.PhraseItem
import app.ouilearn.core.phrases.PhraseItems
import app.ouilearn.core.phrases.PhraseKind
import app.ouilearn.core.text.GrammarWords
import app.ouilearn.data.DeckRepository.Companion.FREQUENCY_DECK
import app.ouilearn.data.DeckRepository.Companion.QUERY_CHUNK
import app.ouilearn.data.db.OuiDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext

/** What the trainers ask about: nouns and their gender, verbs to conjugate, phrases, and what to say in a situation. */
class TrainerWords internal constructor(
    private val db: OuiDatabase,
    private val content: ContentRepository,
    private val finder: WordFinder,
    private val own: OwnMeanings,
    kept: KeptLists,
) {
    private val genderWords = kept.list<List<GenderQuestion>>()

    /** Every level's verbs, for one region. */
    private val verbs = kept.list<Verbs>()
    private val verbMeanings = kept.list<VerbMeanings>()
    private val situationEntries = kept.list<List<Entry>>()

    /** What each phrase trainer asks about, for one region. */
    private val phrases = PhraseKind.entries.associateWith { kept.list<List<PhraseItem>>() }

    /**
     * Masculine and feminine nouns at the learner's levels, without the other region's words, most
     * frequent first, as far as [GenderTrainer.asks] lets them in.
     */
    suspend fun genderWords(settings: Settings): List<GenderQuestion> {
        val levels = settings.levels.ifEmpty { Level.entries.toSet() }.map { it.name }.sorted()
        val key = levels.joinToString(",") + "/" + settings.region
        return genderWords.get(key, Dispatchers.IO) {
            val variableAdjectives = db.entries().variableAdjectiveTerms().toHashSet()
            db.entries().gendered(levels).mapNotNull { row ->
                val entry = decodeEntry(row.json, settings.region)
                if (!GenderTrainer.asks(entry, settings.region, variableAdjectives)) return@mapNotNull null
                val gender = if (entry.gender == Gender.Masculine) NounGender.Masculine else NounGender.Feminine
                GenderQuestion(entry.id, entry.term, gender, entry.en.firstOrNull().orEmpty(), level = entry.level)
            }
        }
    }

    /** All masculine and feminine nouns across every level, for browsing words under an ending rule. */
    suspend fun allGenderWords(settings: Settings): List<GenderQuestion> =
        genderWords(settings.copy(levels = Level.entries.toSet()))

    /**
     * The card for each of [terms] as a noun of one gender. « Le moule »
     * and « la moule » are two words, and the decks may teach only one. A card that teaches both, like
     * tour (a turn, a tower), stands for either. The learner's own cards count after the decks' ones.
     */
    suspend fun nounCards(terms: Collection<String>): Map<Pair<String, NounGender>, String> = nouns(terms).mapValues { it.value.id }

    /** The level of the card of each of [terms] as a noun of one gender, see [nounCards]. */
    suspend fun nounLevels(terms: Collection<String>): Map<Pair<String, NounGender>, Level> = nouns(terms).mapValues { it.value.level }

    private suspend fun nouns(terms: Collection<String>): Map<Pair<String, NounGender>, Entry> =
        withContext(Dispatchers.Default) {
            val region = own.region()
            val cards = terms.distinct().chunked(QUERY_CHUNK)
                .flatMap { db.entries().withTerms(it) }
                .sortedBy { it.custom }
                .map { decodeEntry(it.json, region) }
                .filter { it.type == EntryType.Word && !it.unlisted }
            buildMap {
                for (card in cards) {
                    val gender = when (card.gender) {
                        Gender.Masculine -> NounGender.Masculine
                        Gender.Feminine -> NounGender.Feminine
                        else -> continue
                    }
                    val noun = card.term to gender
                    if (noun !in this) put(noun, card)
                }
                for (card in cards) {
                    if (card.gender != Gender.Both) continue
                    for (gender in NounGender.entries) {
                        val noun = card.term to gender
                        if (noun !in this) put(noun, card)
                    }
                }
            }
        }

    /** The verbs to ask about, and what the card of each verb says it means. */
    private class Verbs(val askable: List<ConjugationVerb>, val senses: List<Pair<String, List<String>>>)

    /**
     * Verbs for Conjugation practice at the learner's levels, or at every level with [allLevels], most
     * frequent first, without the other region's verbs. Slang and vulgar verbs are left out, like unlisted
     * ones, as in Le or la. Common verbs first needs être and avoir even for a learner who only studies B1.
     */
    suspend fun conjugationVerbs(settings: Settings, allLevels: Boolean = false): List<ConjugationVerb> {
        val levels = if (allLevels) Level.entries.toSet() else settings.levels.ifEmpty { Level.entries.toSet() }
        return everyVerb(settings.region).askable.filter { it.level in levels }.distinctBy { it.infinitive }
    }

    /**
     * What every verb of [conjugationVerbs] means, and those only used with « se », to mark translations by.
     * It takes longer to work out than the verbs themselves, and no page needs it before its first question.
     */
    suspend fun verbMeanings(settings: Settings): VerbMeanings = verbMeanings.get(settings.region) {
        VerbMeanings(sideBySide(everyVerb(settings.region).senses) { (infinitive, senses) -> VerbSenses.wordings(senses, infinitive, settings.region) }.flatten())
    }

    suspend fun verbIds(): Set<String> = db.entries().verbIds().toHashSet()

    private suspend fun everyVerb(region: Region): Verbs = verbs.get(region, Dispatchers.IO) {
        val read = sideBySide(db.entries().verbs(Level.entries.map { it.name })) { row ->
            val entry = decodeEntry(row.json, region)
            if (entry.region != Region.All && entry.region != region) return@sideBySide null
            if (entry.register in setOf(Register.Slang, Register.Vulgar)) return@sideBySide null
            (entry.term to entry.en) to ConjugationVerb.of(entry.id, entry.en, entry.term, entry.level, region)
        }.filterNotNull()
        Verbs(read.mapNotNull { it.second }, read.map { it.first })
    }

    /** [read] of each of [items], in their order, worked out on several cores: there are thousands of verbs. */
    private suspend fun <T, R> sideBySide(items: List<T>, read: (T) -> R): List<R> = withContext(readers) {
        items.chunked(CHUNK).map { some -> async { some.map(read) } }.awaitAll().flatten()
    }

    /**
     * What the phrase trainer for [kind] can ask a learner in [region] about, at every level; the
     * screen picks the levels. Gaps in the examples are found with the same [WordFinder.wordMarker] as texts.
     */
    suspend fun phraseItems(kind: PhraseKind, region: Region): List<PhraseItem> =
        phrases.getValue(kind).get(region) { readPhrases(kind, region) }

    private suspend fun readPhrases(kind: PhraseKind, region: Region): List<PhraseItem> {
        val terms = if (kind == PhraseKind.LinkingWords) LinkingWords.words.keys.toList() else listOf("")
        val rows = withContext(Dispatchers.IO) { db.entries().phrases(kind.types.map { it.name }, terms) }
        val marker = finder.wordMarker()
        val grammar = if (kind == PhraseKind.LinkingWords) {
            GrammarWords.withCards(GrammarWords.parse(withContext(Dispatchers.IO) { content.grammarJson() })) { marker.word(it) != null }
        } else {
            emptyList()
        }
        return withContext(Dispatchers.Default) {
            val (wordList, handWritten) = rows.partition { it.deck == FREQUENCY_DECK }
            PhraseItems.build(kind, region, handWritten.map { decodeEntry(it.json, region) }, wordList.map { decodeEntry(it.json, region) }, grammar, marker)
                .sortedWith(compareBy({ it.level }, { it.term.lowercase() }))
        }
    }

    /**
     * [count] expressions at [level] to read on [day], without what a question about them needs. Finding the
     * gaps in the examples would hold up a first start.
     */
    suspend fun expressionsToRead(level: Level, region: Region, day: Long, count: Int): List<PhraseItem> {
        val kind = PhraseKind.Expressions
        val rows = withContext(Dispatchers.IO) { db.entries().phrases(kind.types.map { it.name }, listOf("")) }
        return withContext(Dispatchers.Default) {
            PhraseItems.toRead(PhraseItems.build(kind, region, rows.map { decodeEntry(it.json, region) }), level, day, count)
        }
    }

    /** The levels the phrase trainer for [kind] has something at, without reading what. */
    suspend fun phraseLevels(kind: PhraseKind): Set<Level> {
        val found = withContext(Dispatchers.IO) { db.entries().levelsOf(kind.types.map { it.name }) }
        return Level.entries.filterTo(LinkedHashSet()) { it.name in found }
    }

    /**
     * The entries listed under at least one situation in Say it, about one in fifty. Only those are
     * decoded, off the main thread.
     */
    suspend fun situationEntries(): List<Entry> = own.region().let { region ->
        situationEntries.get(region) { db.entries().withUses().map { decodeEntry(it.json, region) }.filter { it.uses.isNotEmpty() } }
    }

    private companion object {
        /** How many verbs are read in one go. */
        const val CHUNK = 250
    }
}
