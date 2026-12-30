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

import app.ouilearn.core.deck.AlternativeCards
import app.ouilearn.core.deck.AlternativeTarget
import app.ouilearn.core.deck.DeckParser
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.LinkedNouns
import app.ouilearn.core.deck.PhraseFamily
import app.ouilearn.core.deck.Region
import app.ouilearn.core.deck.SameWord
import app.ouilearn.core.deck.TypedNoun
import app.ouilearn.core.deck.meaningsFor
import app.ouilearn.core.english.EnglishSpelling
import app.ouilearn.core.text.GrammarWords
import app.ouilearn.data.db.EasyWord
import app.ouilearn.data.db.EntryRow
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.db.TopicCount
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.withContext

/**
 * The words: the bundled decks once installed in the database, the learner's own cards and their
 * notes, and the lists worked out from them. The files that ship with the app are read by [content].
 */
class DeckRepository(
    private val db: OuiDatabase,
    private val settings: SettingsRepository,
    val content: ContentRepository,
    saver: Saver = Saver.Once,
) {
    private val installer = DeckInstaller(db)
    private val kept = KeptLists()
    private val shownTerms = kept.list<Map<String, String>>()
    private val families = kept.list<Map<String, Set<PhraseFamily>>>()
    private val taughtBeside = kept.list<Map<String, List<WordBeside>>>()
    private val spellings = kept.list<Map<String, List<String>>>()
    private val grammar = kept.list<Map<String, String>>()

    private val meanings = OwnMeanings(db, settings)

    val finder = WordFinder(db, content, meanings, kept)
    val answers = AnswerWords(db, content, meanings, kept)
    val trainers = TrainerWords(db, content, finder, meanings, kept)
    val notes = Notes(db, saver, content::idChanges)
    val own = OwnCards(db, settings, saver, kept, notes)
    val lists = WordLists(db, settings, saver, kept, own, notes)
    val joiner = CardJoiner(db, settings, saver, kept, notes)
    val paused = PausedCards(db, settings, saver, this)
    val search = SearchTexts(db, kept)

    // Pages ask for cards while they slide in, so none is decoded on the main thread. The first one after a start
    // also builds the table of English spellings, which takes far longer than a frame.
    fun observe(id: String): Flow<Entry?> =
        db.entries().observe(id).combine(meanings.regions) { row, region -> row?.let { decodeEntry(it.json, region) } }.flowOn(Dispatchers.Default)

    suspend fun get(id: String): Entry? = withContext(Dispatchers.Default) { db.entries().get(id)?.let { decodeEntry(it.json, meanings.region()) } }

    suspend fun getAll(ids: Collection<String>): Map<String, Entry> = withContext(Dispatchers.Default) {
        val region = meanings.region()
        ids.chunked(QUERY_CHUNK).flatMap { db.entries().getAll(it) }.associate { it.id to decodeEntry(it.json, region) }
    }

    /** Every entry, decoded off the main thread: there are thousands. */
    suspend fun allEntries(): List<Entry> = withContext(Dispatchers.Default) {
        val region = meanings.region()
        db.entries().all().map { decodeEntry(it.json, region) }
    }

    /** Every entry as a short row for Browse, updated as cards change. */
    fun observeBrowseRows(): Flow<List<EntryRow>> = db.entries().observeRows().inOwnMeanings()

    /**
     * What a card shows, for each entry where that isn't the headword alone: *ami / amie*, with its
     * feminine. Lists that come straight from the database use it to show the same as the card.
     */
    suspend fun shownTerms(): Map<String, String> = shownTerms.get {
        db.entries().withFeminine().associate { row ->
            row.id to DeckParser.decodeEntry(row.json).shownTerm() // Only the French is used.
        }
    }

    /** The families of every expression that has some, by id. */
    suspend fun families(): Map<String, Set<PhraseFamily>> = families.get {
        db.entries().taggedPhrases().mapNotNull { row ->
            PhraseFamily.among(DeckParser.decodeEntry(row.json).tags).ifEmpty { null }?.let { row.id to it }
        }.toMap()
    }

    /**
     * The regional words whose cards name [id]'s word as what the other region says: « avoir de la
     * broue dans le toupet » for « être débordé ». A card lists what its own word has beside it, and
     * its page adds these, so the way back is there without every everyday word listing its regional ones.
     */
    suspend fun taughtBeside(id: String): List<WordBeside> = regionalLinks()[id].orEmpty()

    private suspend fun regionalLinks(): Map<String, List<WordBeside>> = taughtBeside.get {
        val regional = db.entries().withLinks().map { DeckParser.decodeEntry(it.json) }.filter { it.region != Region.All && !it.unlisted }
        val named = getAll(regional.flatMap { entry -> entry.variants.mapNotNull { it.card } }.distinct())
        regional.flatMap { entry ->
            entry.variants.groupBy { it.card }.mapNotNull { (card, names) -> named[card]?.let { it.id to WordBeside.of(entry, names, it) } }
        }.groupBy({ it.first }, { it.second })
    }

    /** Reads what the first word page after a start would otherwise wait for: the words beside it and its forms. */
    suspend fun prepareWordPage() {
        regionalLinks()
        bundledSpellings()
        grammarSpellings()
        content.wordForms()
    }

    /**
     * What [entry]'s variants, synonyms, opposites, and counterparts open, and how its nouns are shown. Only the bundled
     * cards count: a learner's own card may give the word any meaning. Neither changes how an answer is
     * marked, see [AlternativeCards] and [LinkedNouns].
     */
    suspend fun namedBeside(entry: Entry): WordsNamed {
        val named = entry.variants + entry.synonyms + entry.antonyms + entry.counterparts
        if (named.isEmpty()) return WordsNamed()
        val ids = bundledSpellings()
        val grammar = grammarSpellings()
        val found = named.associateWith { alt -> alt.card?.let(::listOf) ?: AlternativeCards.lookups(alt).flatMap { ids[it].orEmpty() }.distinct() }
        val cards = getAll(found.values.flatten().distinct())
        return withContext(Dispatchers.Default) {
            val opened = found.mapValues { (alt, ids) -> AlternativeCards.opens(alt, entry, ids.mapNotNull(cards::get), grammar) }
            // A card that AlternativeLinks names isn't among those with the word's spelling.
            val linked = getAll(opened.values.mapNotNull { (it as? AlternativeTarget.Card)?.id }.filter { it !in cards })
            WordsNamed(
                targets = opened.mapNotNull { (alt, target) -> target?.let { alt.term to it } }.toMap(),
                nouns = opened.mapNotNull { (alt, target) ->
                    val card = (target as? AlternativeTarget.Card)?.let { cards[it.id] ?: linked[it.id] }
                    LinkedNouns.shown(alt, entry, card)?.let { alt.term to it }
                }.toMap(),
            )
        }
    }

    /** The headwords of the grammar words by each spelling they can be found by. */
    private suspend fun grammarSpellings(): Map<String, String> = grammar.get {
        withContext(Dispatchers.IO) { GrammarWords.spellings(GrammarWords.parse(content.grammarJson())) }
    }

    /** The bundled cards by each spelling they can be found by. */
    private suspend fun bundledSpellings(): Map<String, List<String>> = spellings.get {
        db.entries().glosses().filterNot { it.id.startsWith(CUSTOM_PREFIX) }
            .flatMap { word -> AlternativeCards.keys(word.term).map { it to word.id } }
            .groupBy({ it.first }, { it.second })
    }

    /**
     * The learner's own card and the deck's that say the same (see [SameWord]), where one of them is [id].
     * Null when there is no such pair. Followed as cards are made, changed, and deleted.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeSame(id: String): Flow<SameCards?> = kept.changes.mapLatest { sameCards(id) }.distinctUntilChanged()

    internal suspend fun sameCards(id: String): SameCards? = withContext(Dispatchers.Default) {
        if (id.startsWith(CUSTOM_PREFIX)) return@withContext get(id)?.let { own -> deckCardFor(own)?.let { SameCards(own, it) } }
        val card = get(id) ?: return@withContext null
        val keys = AlternativeCards.keys(card.term)
        db.entries().customByPrefix().filter { row -> SameWord.spellings(row.term).any(keys::contains) }
            .map { DeckParser.decodeEntry(it.json) }
            .firstOrNull { deckCardFor(it)?.id == id }?.let { SameCards(it, card) }
    }

    private suspend fun deckCardFor(own: Entry): Entry? {
        val spellings = SameWord.lookups(own)
        if (spellings.isEmpty()) return null
        // Nearly always the card is there under the very word. Only « se rendre compte de / que » needs the longer way.
        val exact = (spellings + TypedNoun.read(own.term).word).chunked(QUERY_CHUNK).flatMap { db.entries().withTerms(it) }
        SameWord.cardFor(own, exact.filterNot { it.custom }.map { decodeEntry(it.json, meanings.region()) })?.let { return it }
        val ids = bundledSpellings()
        return SameWord.cardFor(own, getAll(spellings.flatMap { ids[it].orEmpty() }.distinct()).values)
    }

    fun observeNote(id: String): Flow<String?> = db.notes().observe(id)

    suspend fun notesFor(ids: Collection<String>): Map<String, String> =
        ids.chunked(QUERY_CHUNK).flatMap { db.notes().forEntries(it) }.associate { it.entryId to it.text }

    suspend fun saveNote(id: String, text: String): NoteChange? = notes.saveOnWord(id, text)

    /**
     * Every word the learner has started or marked as known, kept up to date, so a word marked as
     * known on its page loses its underline at once.
     */
    fun observeStartedIds(): Flow<Set<String>> = db.cards().observeStartedIds().map { it.toSet() }

    /** Which of these words the learner has started or marked as known: those that are no longer new to them. */
    suspend fun startedAmong(ids: Collection<String>): Set<String> =
        ids.chunked(QUERY_CHUNK).flatMap { db.cards().startedAmong(it) }.toSet()

    /** Which of these words the learner knows. Fewer than [startedAmong]: a word in its first steps isn't known yet. */
    suspend fun knownAmong(ids: Collection<String>): Set<String> =
        ids.chunked(QUERY_CHUNK).flatMap { db.cards().knownAmong(it) }.toSet()

    fun observeTopicCounts(settings: Settings): Flow<Map<String, TopicCount>> =
        db.topics().observeCounts(StudyScope(settings).regions).map { rows -> rows.associateBy { it.topic } }

    /** Every word of [topic], the other region's too: lists show those as excluded rather than leaving them out. */
    fun observeTopicEntries(topic: String): Flow<List<EntryRow>> =
        db.topics().observeEntries(topic, Region.entries.map { it.name }).inOwnMeanings()

    private fun Flow<List<EntryRow>>.inOwnMeanings(): Flow<List<EntryRow>> = combine(meanings.regions) { rows, _ ->
        val first = meanings.first(rows, { it.id }, { it.gloss })
        if (first.isEmpty()) rows else rows.map { row -> first[row.id]?.let { row.copy(gloss = it) } ?: row }
    }.flowOn(Dispatchers.Default)

    /** The easier [words] to pick from, each with the meaning that comes first for the learner. */
    suspend fun inOwnMeanings(words: List<EasyWord>): List<EasyWord> {
        val first = meanings.first(words, { it.id }, { it.gloss })
        return words.map { word -> first[word.id]?.let { word.copy(gloss = it) } ?: word }
    }

    /**
     * Installs the bundled decks that are new or have a newer version, and returns their IDs.
     * [finish] gets the ID of each and the entries it had before, none when its version isn't known, as
     * after a restore that was cut short. It runs in the transaction that saves the deck, so what it does
     * is never missing when the app is closed halfway.
     */
    suspend fun installBundledDecks(finish: suspend (deck: String, before: Set<String>) -> Unit = { _, _ -> }): List<String> = withContext(Dispatchers.IO) {
        val index = content.bundledDecks()
        // Settings and the database are stored apart, so a database that was lost, or made from what a damaged
        // one still held, can leave version numbers behind with no decks. They are forgotten before the
        // first deck is in, or closing the app after it would leave the others out for good.
        if (!db.entries().hasDecks() && settings.current().deckVersions.isNotEmpty()) settings.record { it.copy(deckVersions = emptyMap()) }
        val installed = settings.current().deckVersions
        val updated = ArrayList<String>()
        for (file in index) {
            if ((installed[file.id] ?: 0) >= file.version) continue
            val known = file.id in installed || db.entries().idsInDeck(file.id).isEmpty()
            installer.install(DeckParser.parse(content.deckJson(file)), regions = settings.current().regionsToStudy.map { it.name }) { before ->
                finish(file.id, if (known) before else emptySet())
            }
            invalidateCaches()
            // Before the version, so that closing the app in between leaves no word without its listening card.
            if (settings.current().listeningCards) db.cards().addListeningCards()
            settings.record { it.copy(deckVersions = it.deckVersions + (file.id to file.version)) }
            updated += file.id
        }
        updated
    }

    /** Forgets what was worked out from the cards, after a restore or a reset replaced them. */
    fun invalidateCaches() = kept.clear()

    /**
     * Emits again each time a card is made, edited, or deleted, or a deck is updated: lists read once, such
     * as [shownTerms], then have to be read again.
     */
    val cardChanges: Flow<Long> get() = kept.changes

    /** Drops every piece of content converted to the old English spelling, after the learner picked another. */
    fun spellingChanged() {
        content.spellingChanged()
        invalidateCaches()
    }

    companion object {
        const val CUSTOM_DECK = "custom"
        const val TOPICS_DECK = "topics"
        const val FREQUENCY_DECK = "frequency"
        /** The key sentences of lessons and Common mistakes, as cards (deck/sentences.json). */
        const val SENTENCES_DECK = "sentences"
        const val CUSTOM_PREFIX = "user-"
        /** Tag on a card made from a Le or la ending rule (« -ence »): a rule to remember, not a word. */
        const val ENDING_RULE_TAG = "ending-rule"
        fun endingRuleId(ending: String) = "${CUSTOM_PREFIX}ending-$ending"
        /** A card made from an ending rule, including those made before they had the tag and a fixed id. */
        fun isEndingRule(custom: Boolean, term: String) = custom && term.startsWith("-")

        /** Android 11 and older allow at most 999 values in one query. */
        internal const val QUERY_CHUNK = 500
    }
}

/**
 * A bundled entry in the chosen English spelling, with its meanings in the order for the learner's [region].
 * The learner's own cards stay as they wrote them.
 */
internal fun decodeEntry(json: String, region: Region): Entry = DeckParser.decodeEntry(json).let { e ->
    if (e.id.startsWith(DeckRepository.CUSTOM_PREFIX)) e else EnglishSpelling.convert(e.meaningsFor(region), Spelling.variant)
}
