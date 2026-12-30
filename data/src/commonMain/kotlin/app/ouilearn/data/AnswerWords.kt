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
import app.ouilearn.core.answer.EnglishMeaning
import app.ouilearn.core.answer.WordKind
import app.ouilearn.core.deck.DeckParser
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.Gender
import app.ouilearn.core.deck.PartOfSpeech
import app.ouilearn.core.deck.Region
import app.ouilearn.core.english.EnglishSpelling
import app.ouilearn.core.mistakes.Mistake
import app.ouilearn.core.text.GrammarWords
import app.ouilearn.core.text.Homophones
import app.ouilearn.core.text.Inflection
import app.ouilearn.core.text.Inflections
import app.ouilearn.core.text.WordForms
import app.ouilearn.data.DeckRepository.Companion.CUSTOM_PREFIX
import app.ouilearn.data.DeckRepository.Companion.QUERY_CHUNK
import app.ouilearn.data.db.EntryDao
import app.ouilearn.data.db.EntryEntity
import app.ouilearn.data.db.OuiDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext

/**
 * Another card's word, typed for the one asked for: its first [meanings], and what tells the two
 * apart when learners often mix them up.
 */
data class TypedWord(val term: String, val meanings: List<String>, val difference: String?)

/** An example of a word, with the [forms] of the word that are in it. */
data class WordInContext(val sentence: String, val forms: Set<String>) {
    /** Where the word stands in [shown], the sentence as the learner's region spaces it. */
    fun places(shown: String): List<IntRange> = words(shown).filter { it.value.lowercase() in forms }.map { it.range }

    internal data class Word(val value: String, val range: IntRange)

    companion object {
        private val LETTERS = Regex("\\p{L}+(?:-\\p{L}+)*")

        /** The words of [text], those with a hyphen whole and in their parts: « rentre-dedans », « référez-vous ». */
        internal fun words(text: String): List<Word> = LETTERS.findAll(text).flatMap { match ->
            var at = match.range.first
            val parts = match.value.split('-').map { part -> Word(part, at..<at + part.length).also { at += part.length + 1 } }
            if (parts.size == 1) parts else parts + Word(match.value, match.range)
        }.toList()
    }
}

/** What learners often get wrong with a word, for the end of a session that missed it. */
sealed interface Pitfall {
    /** The word is easily taken for [others], and [text] tells them apart. */
    data class MixedUp(val text: String, val others: List<Entry>) : Pitfall

    data class Common(val mistake: Mistake) : Pitfall
}

/** What a learner's typed answer can be, besides the card's own word: another word with its meaning, a form, or a word like it. */
class AnswerWords internal constructor(private val db: OuiDatabase, private val content: ContentRepository, private val own: OwnMeanings, kept: KeptLists) {
    private val meanings = kept.list<Index>()
    private val oppositeOf = kept.list<Map<String, Set<String>>>()
    private val grammar = kept.list<Map<String, GrammarMeaning>>()

    /**
     * Other French words whose first English meaning matches one of this entry's meanings, so a
     * typed « débuter » for "to begin" counts as another way to say it rather than a mistake. The
     * word has to be of the same kind: « boire », to drink, is not another way to say « boisson »,
     * a drink. The learner's own cards say too little about their kind, so they match any. An
     * opposite is never one, whichever of the two cards lists it: « ci » and « là » are both "here".
     *
     * With the answer [typed], its own cards are read too: a word whose later meaning is this entry's
     * first, and one whose card lists this entry as a synonym, as « labo » does « laboratoire ».
     */
    suspend fun sameMeaning(entry: Entry, typed: String = ""): List<String> {
        val index = index()
        val kind = kindOf(entry)
        val opposites = namedOpposites()[entry.term].orEmpty() + entry.antonyms.map { it.term }
        val own = EnglishMeaning.of(entry) + singularMeanings(entry)
        val shared = own.flatMap { meaning ->
            index.byMeaning[meaning.word].orEmpty().filter { sameKind(kind, it.kind) && meaning.matches(it.meaning) }.map { it.term }
        }
        val singular = inTheSingular(typed).filter { (_, card) -> card.id != entry.id }
        val typedToo = (cardsOf(typed) + singular.map { it.second }).filter { it.id != entry.id && sameKind(kind, kindOf(it)) }.filter { other ->
            val theirs = other.en.filterNot { EnglishMeaning.isOfPhrase(it, other.term) }.flatMap(EnglishMeaning::of) + singularMeanings(other)
            if (other.synonyms.any { it.term == entry.term }) {
                (own + entry.accept.flatMap(EnglishMeaning::of)).any { meaning -> theirs.any { meaning.matches(it) || meaning.mayMatch(it) } }
            } else {
                own.firstOrNull()?.let { theirs.any(it::matches) } == true
            }
        }.map { it.term }
        // « Une ordure » is as right as « des ordures » for « un déchet ».
        val plurals = shared + entry.synonyms.map { it.term }
        val singularToo = singular.filter { (title, _) -> title in plurals }.map { it.second.term }
        return (shared + typedToo + singularToo + content.wordDifferences().eitherFor(entry.id)).distinct().filter { it != entry.term && it !in opposites }
    }

    /** Works out the lists an answer is checked with, so that the first one typed doesn't wait for them on a slow phone. */
    suspend fun prepare() {
        index()
        namedOpposites()
    }

    private suspend fun namedOpposites(): Map<String, Set<String>> = oppositeOf.get {
        db.entries().withOpposites().map { DeckParser.decodeEntry(it.json) }
            .flatMap { card -> card.antonyms.map { it.term to card.term } }.groupBy({ it.first }, { it.second }).mapValues { it.value.toSet() }
    }

    /** "Sweet", which the card « sucreries », "sweets", takes as well: « bonbon » is a sweet. */
    private fun singularMeanings(entry: Entry): List<EnglishMeaning> {
        if (entry.gender?.plural != true) return emptyList()
        val plurals = EnglishMeaning.of(entry).mapTo(HashSet()) { it.word }
        return entry.accept.flatMap(EnglishMeaning::of).filter { "${it.word}s" in plurals }
    }

    private fun mayMean(other: Entry, entry: Entry): Boolean {
        val gloss = other.en.firstOrNull()?.takeUnless { EnglishMeaning.isOfPhrase(it, other.term, first = true) } ?: return false
        return sameKind(kindOf(entry), kindOf(other)) && EnglishMeaning.of(entry).any { own -> EnglishMeaning.of(gloss).any(own::mayMatch) }
    }

    private fun sameKind(a: WordKind?, b: WordKind?): Boolean = a == null || b == null || a == b

    private suspend fun index(): Index = meanings.get(own.region(), Dispatchers.IO) {
        val rows = db.entries().glosses().let { rows ->
            val first = own.first(rows, { it.id }, { it.gloss })
            rows.map { row -> first[row.id]?.let { row.copy(gloss = it) } ?: row }
        }
        Index(
            byMeaning = rows.mapNotNull { row ->
                val first = EnglishMeaning.of(row.gloss).firstOrNull()?.takeUnless { EnglishMeaning.isOfPhrase(row.gloss, row.term, first = true) } ?: return@mapNotNull null
                Meaning(row.term, if (row.id.startsWith(CUSTOM_PREFIX)) null else WordKind.of(row.gloss, noun = row.gender != null), first)
            }.groupBy { it.meaning.word },
            idsOf = rows.groupBy({ AnswerChecker.normalize(it.term, accents = false) }, { it.id }),
        )
    }

    /** The first meaning of a grammar word, or null for one too short to compare: « ne », « un ». */
    private class GrammarMeaning(val meaning: String?, val card: String?)

    private suspend fun grammarWords(): Map<String, GrammarMeaning> = grammar.get(context = Dispatchers.IO) {
        GrammarWords.parse(content.grammarJson()).associate { it.term to GrammarMeaning(EnglishMeaning.of(it.en.substringBefore(';')).firstOrNull()?.word, it.card) }
    }

    private fun kindOf(entry: Entry): WordKind? = if (entry.id.startsWith(CUSTOM_PREFIX)) null else WordKind.of(entry)

    private suspend fun cards(ids: Collection<String>): List<Entry> = decoded { getAll(ids.toList()) }

    /** The cards that [read] finds, decoded off the main thread, where the answer is opening meanwhile. */
    private suspend fun decoded(read: suspend EntryDao.() -> List<EntryEntity>): List<Entry> =
        withContext(Dispatchers.Default) {
            val region = own.region()
            db.entries().read().map { decodeEntry(it.json, region) }
        }

    /** The cards whose headword is the answer [typed] but for its accents, with or without its article. */
    private suspend fun cardsOf(typed: String): List<Entry> {
        if (typed.isBlank()) return emptyList()
        val ids = index().idsOf[AnswerChecker.normalize(AnswerChecker.bareWord(typed), accents = false)].orEmpty()
        return if (ids.isEmpty()) emptyList() else cards(ids).filterNot { it.unlisted }
    }

    /**
     * The cards with a plural for a title that the answer [typed] is the singular of. Each comes with its title and as a card
     * of the singular would read: « une menotte » is a little hand, which the card « menottes » marks as the singular's meaning.
     */
    private suspend fun inTheSingular(typed: String): List<Pair<String, Entry>> {
        if (typed.isBlank()) return emptyList()
        val word = AnswerChecker.bareWord(typed)
        val ids = formsOf()(word)
        if (ids.isEmpty()) return emptyList()
        return cards(ids).filter { !it.unlisted && it.gender?.plural == true && it.term != word }
            .map { card -> card.term to card.copy(term = word, en = card.en.map { it.replace(SINGULAR, "") }) }
    }

    /**
     * Whether a word is the first English meaning of a card, so that "house" isn't taken for a typo of
     * "horse". With "to" before it, only a verb is: "to loose" is a slip for "to lose", though "loose" is a word.
     */
    suspend fun isEnglishWord(): (String) -> Boolean {
        val known = index().byMeaning
        return { word ->
            val verb = word.removePrefix("to ")
            if (verb == word) word in known else known[verb].orEmpty().any { sameKind(it.kind, WordKind.Verb) }
        }
    }

    /** The words of every card by the first meaning they have, and the cards by their word without its accents, which the table has no index for. */
    private class Index(val byMeaning: Map<String, List<Meaning>>, val idsOf: Map<String, List<String>>)

    private class Meaning(val term: String, val kind: WordKind?, val meaning: EnglishMeaning)

    /**
     * The words easily mistaken for [entry]'s that would pass for right: they share its English or are
     * listed as its synonyms. As their cards write them, feminine too: « étudiante » for « élève ».
     * The others, « prêter » for « emprunter », are wrong. With the answer [typed], a word whose card
     * lists this entry as a synonym, though their meanings differ, is a near miss too. So is one
     * whose first meaning is this entry's without the brackets that say which sense it has here.
     * [same] is what [sameMeaning] gave for the same answer.
     */
    suspend fun mixedUp(entry: Entry, typed: String = "", same: List<String>? = null): List<String> {
        val differences = content.wordDifferences()
        val right = entry.synonyms.map { it.term } + (same ?: sameMeaning(entry, typed))
        // « Soit… soit » on a card is the word of « soit… soit… ».
        val listed = (right + entry.variants.map { it.term }).mapTo(HashSet()) { AnswerChecker.normalize(it, accents = true) }
        val opposites = entry.antonyms.map { it.term }
        val listing = (cardsOf(typed) + inTheSingular(typed).map { it.second }).filter { card ->
            card.id != entry.id && card.term != entry.term && (card.synonyms.any { it.term == entry.term } || mayMean(card, entry))
        }.filter { card -> card.antonyms.none { it.term == entry.term } }.map { it.term }.filter { AnswerChecker.normalize(it, accents = true) !in listed && it !in opposites }
        val others = cards(differences.mixedUpWith(entry.id))
        val own = EnglishMeaning.of(entry).mapTo(HashSet()) { it.word }
        val alike = others.filter { other -> other.term in right || EnglishMeaning.of(other).any { it.word in own } }
        return (alike.flatMap { listOf(it.term) + it.feminine } + listing).distinct() - differences.eitherFor(entry.id).toSet()
    }

    /** The cards of the opposites [entry] lists, whose meanings are wrong for it. A noun's opposite isn't the verb of the same letters. */
    suspend fun opposites(entry: Entry): List<Entry> {
        if (entry.antonyms.isEmpty()) return emptyList()
        val terms = entry.antonyms.filter { it.card == null }.map { it.term }
        return decoded { withTerms(terms) }.filter { it.pos == entry.pos } + cards(entry.antonyms.mapNotNull { it.card })
    }

    /** What tells [entry] apart from the words easily mistaken for it, each time with the cards of those words. */
    suspend fun differences(entry: Entry): List<Pair<String, List<Entry>>> {
        val found = content.wordDifferences().about(entry.id)
        if (found.isEmpty()) return emptyList()
        val cards = cards(found.flatMap { it.words }.distinct() - entry.id).associateBy { it.id }
        return found.map { difference -> difference.text to difference.words.mapNotNull(cards::get) }
    }

    /**
     * The one thing to say about [entry] once it was missed, or null for most words. A word it is taken
     * for comes first, since a card asks for the meaning. Of several mistakes it is the one about the
     * fewest words, which says the most about this one.
     */
    suspend fun pitfall(entry: Entry): Pitfall? {
        differences(entry).firstOrNull { it.second.isNotEmpty() }?.let { (text, others) -> return Pitfall.MixedUp(text, others) }
        val small = if (entry.id.startsWith(CUSTOM_PREFIX)) setOf(entry.term) else grammarWords().filterValues { it.card == entry.id }.keys
        return content.mistakes().mistakes.filter { entry.id in it.words || small.any(it.grammarWords::contains) }.minByOrNull { it.words.size }?.let(Pitfall::Common)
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
        val ids = (formsOf()(word) + cardsSpelled(spellings)).distinct()
        if (card.id in ids) return null
        val differences = content.wordDifferences()
        val kind = WordKind.of(card)
        val entry = cards(ids).filter { !it.unlisted && it.en.isNotEmpty() }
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
        val readings = (forms(answer) + cardsSpelled(listOf(answer, answer.replace("oe", "œ")).distinct())).distinct()
        return { word -> if (word == answer) readings else forms(word) }
    }

    /** The cards whose headword is one of [words], or else that word with « se »: « terrer » is « se terrer », and no typo for « terrier ». */
    private suspend fun cardsSpelled(words: List<String>): List<String> =
        db.entries().withTerms(words).ifEmpty { db.entries().withTerms(words.flatMap { listOf("se $it", "s'$it") }) }.map { it.id }

    /**
     * The gender of the nouns in the answer [typed], where its question repeats one as a pronoun: « les
     * clés sont-elles là ? ». A word that is an adjective too, or a noun of both genders, has none, and
     * neither has a pasted page, which would take a search for each of its words.
     */
    suspend fun gendersIn(typed: String): (String) -> Gender? {
        if (typed.length > LONGEST_QUESTION || !REPEATED.containsMatchIn(typed)) return { null }
        val forms = formsOf()
        val words = AnswerChecker.normalize(typed, accents = true).split(' ').map { it.removePrefix("l'") }.distinct()
        val genders = words.associateWith { word ->
            val cards = cards((forms(word) + db.entries().withTerms(listOf(word)).map { it.id }).distinct())
            cards.mapNotNull { it.gender }.distinct().singleOrNull().takeIf { cards.none { it.pos == PartOfSpeech.Adjective.french } }
        }
        return genders::get
    }

    /** Words that sound like other words (homophones.json), for listening cards. */
    suspend fun homophones(): Homophones = content.homophones()

    /** The forms of [entry] a learner can't guess, for the line under its translation. */
    suspend fun inflection(entry: Entry): Inflection? = withContext(Dispatchers.Default) {
        Inflections.of(entry, content.wordForms().of(entry.id))
    }

    /**
     * Of [entries], the ids of those that another listed card or a grammar word is spelled like: « avoir »
     * the noun beside the verb, « le ton » beside « ton ». Heard alone, the two can't be told apart. A
     * grammar word with the card's own meaning is the same word, as « quand » is.
     */
    suspend fun spelledLikeAnother(entries: Collection<Entry>): Set<String> = withContext(Dispatchers.Default) {
        val idsByTerm = entries.map { it.term }.distinct().chunked(QUERY_CHUNK)
            .flatMap { db.entries().withTerms(it) }
            .filterNot { DeckParser.decodeEntry(it.json).unlisted }
            .groupBy({ it.term }, { it.id })
        val grammar = grammarWords()
        entries.filter { entry ->
            idsByTerm[entry.term].orEmpty().any { it != entry.id } ||
                grammar[entry.term]?.takeIf { it.card != entry.id }?.let { word -> EnglishMeaning.of(entry).none { it.word == word.meaning } } == true
        }.mapTo(HashSet()) { it.id }
    }

    /**
     * The example that the front of [entry]'s French to English card shows under the word, of those a
     * learner in [region] sees. Null for the many cards whose word is clear by itself.
     */
    suspend fun inContext(entry: Entry, region: Region, includeOther: Boolean): WordInContext? {
        if (!entry.frontExample) return null
        val example = entry.examplesFor(region, includeOther).firstOrNull() ?: return null
        val own = (listOf(entry.term) + entry.feminine).map { it.removePrefix("se ").removePrefix("s'").lowercase() }
        val spelled = (own + own.map { it + "s" }).toSet()
        val words = WordInContext.words(example.fr).map { it.value.lowercase() }
        // Most sentences have the word as it is spelled on the card. The others need forms.json, too large to read before a first card.
        val found = words.filter { it in spelled }.ifEmpty { formsOf().let { forms -> words.filter { entry.id in forms(it) } } }
        return WordInContext(example.fr, found.toSet())
    }

    private companion object {
        /** Meanings shown for a word typed by mistake: enough to know it, short enough to read at a glance. */
        private const val TYPED_MEANINGS = 2
        private const val LONGEST_QUESTION = 300
        private val REPEATED = Regex("-(?:il|elle)s?(?!\\p{L})", RegexOption.IGNORE_CASE)
        private val BRACKETED = Regex("\\(.*?\\)")
        private val SINGULAR = Regex("^\\((?:[^():]+, )?(?:une?|l[ea]|du) \\p{L}+\\) ")

        private fun meaningKey(gloss: String) =
            EnglishSpelling.canonical(gloss).substringBefore(',').substringBefore(';').replace(BRACKETED, "").trim().lowercase().removePrefix("to ").trim()
    }
}
