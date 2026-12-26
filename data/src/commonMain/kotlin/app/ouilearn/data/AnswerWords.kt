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

import app.ouilearn.core.answer.AnswerChecker
import app.ouilearn.core.answer.WordKind
import app.ouilearn.core.deck.DeckParser
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.english.EnglishSpelling
import app.ouilearn.core.text.Homophones
import app.ouilearn.core.text.Inflection
import app.ouilearn.core.text.Inflections
import app.ouilearn.core.text.WordForms
import app.ouilearn.data.DeckRepository.Companion.CUSTOM_PREFIX
import app.ouilearn.data.DeckRepository.Companion.QUERY_CHUNK
import app.ouilearn.data.db.OuiDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext

/**
 * Another card's word, typed for the one asked for: its first [meanings], and what tells the two
 * apart when learners often mix them up.
 */
data class TypedWord(val term: String, val meanings: List<String>, val difference: String?)

/** What a learner's typed answer can be, besides the card's own word: another word with its meaning, a form, or a word like it. */
class AnswerWords internal constructor(private val db: OuiDatabase, private val content: ContentRepository, kept: KeptLists) {
    private val meanings = kept.list<Map<String, List<Meaning>>>()
    private val oppositeOf = kept.list<Map<String, Set<String>>>()

    /**
     * Other French words whose first English meaning matches one of this entry's meanings, so a
     * typed « débuter » for "to begin" counts as another way to say it rather than a mistake. The
     * word has to be of the same kind: « boire », to drink, is not another way to say « boisson »,
     * a drink. The learner's own cards say too little about their kind, so they match any. An
     * opposite is never one, whichever of the two cards lists it: « ci » and « là » are both "here".
     */
    suspend fun sameMeaning(entry: Entry): List<String> {
        val index = meanings.get(context = Dispatchers.IO) {
            db.entries().glosses().groupBy({ meaningKey(it.gloss) }) {
                Meaning(it.term, if (it.id.startsWith(CUSTOM_PREFIX)) null else WordKind.of(it.gloss, noun = it.gender != null))
            }
        }
        val kind = if (entry.id.startsWith(CUSTOM_PREFIX)) null else WordKind.of(entry)
        val named = oppositeOf.get {
            db.entries().withOpposites().map { DeckParser.decodeEntry(it.json) }
                .flatMap { card -> card.antonyms.map { it.term to card.term } }.groupBy({ it.first }, { it.second }).mapValues { it.value.toSet() }
        }
        val opposites = named[entry.term].orEmpty() + entry.antonyms.map { it.term }
        return meaningKeys(entry)
            .flatMap { index[it].orEmpty() }.filter { kind == null || it.kind == null || it.kind == kind }
            .map { it.term }.plus(content.wordDifferences().eitherFor(entry.id)).distinct().filter { it != entry.term && it !in opposites }
    }

    /** A label with a comma, "(Québec, informal) window", leaves "(Québec", which would match every card with that label. */
    private fun meaningKeys(entry: Entry): List<String> =
        entry.en.flatMap { it.split(',', ';') }.map(::meaningKey).filter { it.length >= 3 && !it.startsWith("(") }

    private class Meaning(val term: String, val kind: WordKind?)

    /**
     * The words easily mistaken for [entry]'s that would pass for right: they share its English or are
     * listed as its synonyms. As their cards write them, feminine too: « étudiante » for « élève ».
     * The others, « prêter » for « emprunter », are wrong.
     */
    suspend fun mixedUp(entry: Entry): List<String> {
        val differences = content.wordDifferences()
        val others = db.entries().getAll(differences.mixedUpWith(entry.id).toList()).map { decodeEntry(it.json) }
        if (others.isEmpty()) return emptyList()
        // A comma in a bracket doesn't end a meaning here: "to know (a person, a place)" is "to know".
        fun meanings(of: Entry) = meaningKeys(of.copy(en = of.en.map { it.replace(BRACKETED, "") })).toSet()
        val own = meanings(entry)
        val right = entry.synonyms.map { it.term } + sameMeaning(entry)
        return others.filter { other -> other.term in right || meanings(other).any { it in own } }
            .flatMap { listOf(it.term) + it.feminine } - differences.eitherFor(entry.id).toSet()
    }

    /** The cards of the opposites [entry] lists, whose meanings are wrong for it. A noun's opposite isn't the verb of the same letters. */
    suspend fun opposites(entry: Entry): List<Entry> {
        if (entry.antonyms.isEmpty()) return emptyList()
        val terms = entry.antonyms.filter { it.card == null }.map { it.term }
        return db.entries().withTerms(terms).map { decodeEntry(it.json) }.filter { it.pos == entry.pos } +
            db.entries().getAll(entry.antonyms.mapNotNull { it.card }).map { decodeEntry(it.json) }
    }

    /** What tells [entry] apart from the words easily mistaken for it, each time with the cards of those words. */
    suspend fun differences(entry: Entry): List<Pair<String, List<Entry>>> {
        val found = content.wordDifferences().about(entry.id)
        if (found.isEmpty()) return emptyList()
        val cards = db.entries().getAll(found.flatMap { it.words }.distinct() - entry.id).associate { it.id to decodeEntry(it.json) }
        return found.map { difference -> difference.text to difference.words.mapNotNull(cards::get) }
    }

    /**
     * What a learner typed for [card], when it is another card's word or one of its forms, so the
     * answer can say what it means. A word easily mixed up with [card] comes first, then a word of
     * the same kind: « bien » for « bon » is well, not property.
     */
    suspend fun typedWord(typed: String, card: Entry): TypedWord? {
        val word = AnswerChecker.bareWord(typed)
        // forms.json leaves out a spelling that is only its own headword.
        val spellings = listOf(word, word.replace("oe", "œ"), word.removePrefix("se ").removePrefix("s'")).distinct()
        val ids = (formsOf()(word) + db.entries().withTerms(spellings).map { it.id }).distinct()
        if (card.id in ids) return null
        val differences = content.wordDifferences()
        val kind = WordKind.of(card)
        val entry = db.entries().getAll(ids).map { decodeEntry(it.json) }.filter { !it.unlisted && it.en.isNotEmpty() }
            .sortedWith(
                compareBy(
                    { differences.between(card.id, it.id) == null },
                    { AnswerChecker.normalize(it.term, accents = true) != word },
                    { WordKind.of(it) != kind },
                    { ids.indexOf(it.id) },
                ),
            ).firstOrNull() ?: return null
        val term = entry.term
        // « situation » is situation: saying so tells the learner nothing.
        val meanings = entry.en.take(TYPED_MEANINGS).filter { meaningKey(it) != meaningKey(term) }
        val difference = differences.between(card.id, entry.id)
        return TypedWord(term, meanings, difference).takeIf { meanings.isNotEmpty() || difference != null }
    }

    /** The entries a French word can be a form of (forms.json), empty when it isn't in the decks. */
    suspend fun formsOf(): (String) -> List<String> {
        val forms = content.wordForms().forms
        return { word -> forms[word].orEmpty().filter { it != WordForms.GRAMMAR } }
    }

    /**
     * [formsOf] for checking the answer [typed], with the cards whose headword it is. forms.json leaves
     * those out, and without them « poison » for « poisson » would pass for a typo.
     */
    suspend fun readingsOf(typed: String): (String) -> List<String> {
        val answer = AnswerChecker.bareWord(typed)
        val forms = formsOf()
        val readings = (forms(answer) + db.entries().withTerms(listOf(answer, answer.replace("oe", "œ")).distinct()).map { it.id }).distinct()
        return { word -> if (word == answer) readings else forms(word) }
    }

    /** Words that sound like other words (homophones.json), for listening cards. */
    suspend fun homophones(): Homophones = content.homophones()

    /** The forms of [entry] a learner can't guess, for the line under its translation. */
    suspend fun inflection(entry: Entry): Inflection? = withContext(Dispatchers.Default) {
        Inflections.of(entry, content.wordForms().of(entry.id))
    }

    /**
     * Of [entries], the ids of those that another listed card is spelled like: « avoir » the noun
     * beside the verb. Heard alone, the two can't be told apart.
     */
    suspend fun spelledLikeAnother(entries: Collection<Entry>): Set<String> {
        val idsByTerm = entries.map { it.term }.distinct().chunked(QUERY_CHUNK)
            .flatMap { db.entries().withTerms(it) }
            .filterNot { decodeEntry(it.json).unlisted }
            .groupBy({ it.term }, { it.id })
        return entries.filter { entry -> idsByTerm[entry.term].orEmpty().any { it != entry.id } }.mapTo(HashSet()) { it.id }
    }

    private companion object {
        /** Meanings shown for a word typed by mistake: enough to know it, short enough to read at a glance. */
        private const val TYPED_MEANINGS = 2
        private val BRACKETED = Regex("\\(.*?\\)")

        private fun meaningKey(gloss: String) =
            EnglishSpelling.canonical(gloss).substringBefore(',').substringBefore(';').replace(BRACKETED, "").trim().lowercase().removePrefix("to ").trim()
    }
}
