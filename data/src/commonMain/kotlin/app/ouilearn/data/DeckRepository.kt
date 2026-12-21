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
import app.ouilearn.core.conjugation.ConjugationVerb
import app.ouilearn.core.conjugation.VerbMeanings
import app.ouilearn.core.conjugation.VerbSenses
import app.ouilearn.core.conjugation.VerbWording
import app.ouilearn.core.deck.DeckParser
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Gender
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.deck.Register
import app.ouilearn.core.english.EnglishSpelling
import app.ouilearn.core.gender.GenderQuestion
import app.ouilearn.core.gender.GenderTrainer
import app.ouilearn.core.gender.NounGender
import app.ouilearn.core.phrases.LinkingWords
import app.ouilearn.core.phrases.PhraseItem
import app.ouilearn.core.phrases.PhraseItems
import app.ouilearn.core.phrases.PhraseKind
import app.ouilearn.core.text.BrowseSearch
import app.ouilearn.core.text.GrammarWords
import app.ouilearn.core.text.Homophones
import app.ouilearn.core.text.Inflection
import app.ouilearn.core.text.Inflections
import app.ouilearn.core.text.MarkWord
import app.ouilearn.core.text.WordForms
import app.ouilearn.core.text.WordMarker
import app.ouilearn.core.text.composeAccents
import app.ouilearn.data.db.EntryEntity
import app.ouilearn.data.db.EntryRow
import app.ouilearn.data.db.Flag
import app.ouilearn.data.db.NoteEntity
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.db.TopicCount
import app.ouilearn.data.db.writeTransaction
import kotlin.concurrent.Volatile
import kotlin.concurrent.atomics.AtomicLong
import kotlin.concurrent.atomics.plusAssign
import kotlin.uuid.Uuid
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** A word as one region's learners see it where that isn't the headword, with the gender name [EntryRow] keeps. */
class RegionalWord(val term: String, val gender: String?)

/**
 * Another card's word, typed for the one asked for: its first [meanings], and what tells the two
 * apart when learners often mix them up.
 */
data class TypedWord(val term: String, val meanings: List<String>, val difference: String?)

/** The row as the learner's region shows it. */
fun EntryRow.shownAs(word: RegionalWord?): EntryRow = if (word == null) this else copy(term = word.term, gender = word.gender)

/**
 * The words: the bundled decks once installed in the database, the learner's own cards and their
 * notes, and the lists worked out from them. The files that ship with the app are read by [content].
 */
class DeckRepository(
    private val db: OuiDatabase,
    private val settings: SettingsRepository,
    val content: ContentRepository,
    private val saver: Saver = Saver.Once,
) {
    private val installer = DeckInstaller(db)

    @Volatile
    private var meanings: Map<String, List<Meaning>>? = null

    /**
     * Other French words whose first English meaning matches one of this entry's meanings, so a
     * typed « débuter » for "to begin" counts as another way to say it rather than a mistake. The
     * word has to be of the same kind: « boire », to drink, is not another way to say « boisson »,
     * a drink. The learner's own cards say too little about their kind, so they match any.
     */
    suspend fun sameMeaning(entry: Entry): List<String> {
        val index = meanings ?: withContext(Dispatchers.IO) {
            val gen = cacheGeneration.load()
            db.entries().glosses().groupBy({ meaningKey(it.gloss) }) {
                Meaning(it.term, if (it.id.startsWith(CUSTOM_PREFIX)) null else WordKind.of(it.gloss, noun = it.gender != null))
            }.also { if (cacheGeneration.load() == gen) meanings = it }
        }
        val kind = if (entry.id.startsWith(CUSTOM_PREFIX)) null else WordKind.of(entry)
        return meaningKeys(entry)
            .flatMap { index[it].orEmpty() }.filter { kind == null || it.kind == null || it.kind == kind }
            .map { it.term }.plus(content.wordDifferences().eitherFor(entry.id)).distinct().filter { it != entry.term }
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
    suspend fun mixedUp(entry: Entry, region: Region): List<String> {
        val differences = content.wordDifferences()
        val others = db.entries().getAll(differences.mixedUpWith(entry.id).toList()).map { decode(it.json) }
        if (others.isEmpty()) return emptyList()
        // A comma in a bracket doesn't end a meaning here: "to know (a person, a place)" is "to know".
        fun meanings(of: Entry) = meaningKeys(of.copy(en = of.en.map { it.replace(BRACKETED, "") })).toSet()
        val own = meanings(entry)
        val right = entry.synonyms.map { it.term } + sameMeaning(entry)
        return others.filter { other -> other.term in right || meanings(other).any { it in own } }
            .flatMap { listOf(it.termFor(region)) + it.feminine } - differences.eitherFor(entry.id).toSet()
    }

    /** What tells [entry] apart from the words easily mistaken for it. */
    suspend fun differences(entry: Entry): List<String> = content.wordDifferences().about(entry.id).map { it.text }

    /**
     * What a learner typed for [card], when it is another card's word or one of its forms, so the
     * answer can say what it means. A word easily mixed up with [card] comes first, then a word of
     * the same kind: « bien » for « bon » is well, not property.
     */
    suspend fun typedWord(typed: String, card: Entry, region: Region): TypedWord? {
        val word = AnswerChecker.bareWord(typed)
        // forms.json leaves out a spelling that is only its own headword.
        val spellings = listOf(word, word.replace("oe", "œ"), word.removePrefix("se ").removePrefix("s'")).distinct()
        val ids = (formsOf()(word) + db.entries().withTerms(spellings).map { it.id }).distinct()
        if (card.id in ids) return null
        val differences = content.wordDifferences()
        val kind = WordKind.of(card)
        val entry = db.entries().getAll(ids).map { decode(it.json) }.filter { !it.unlisted && it.en.isNotEmpty() }
            .sortedWith(
                compareBy(
                    { differences.between(card.id, it.id) == null },
                    { AnswerChecker.normalize(it.termFor(region), accents = true) != word },
                    { WordKind.of(it) != kind },
                    { ids.indexOf(it.id) },
                ),
            ).firstOrNull() ?: return null
        val term = entry.termFor(region)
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

    /** Every entry as a short row for Browse, updated as cards change. */
    fun observeBrowseRows(): Flow<List<EntryRow>> = db.entries().observeRows()

    fun observeNote(id: String): Flow<String?> = db.notes().observe(id)

    suspend fun notesFor(ids: Collection<String>): Map<String, String> =
        ids.chunked(QUERY_CHUNK).flatMap { db.notes().forEntries(it) }.associate { it.entryId to it.text }

    suspend fun saveNote(id: String, text: String) {
        saver.save {
            if (text.isBlank()) db.notes().delete(id) else db.writeTransaction {
                // A note saved as its card is deleted would stay behind, in every backup, with no card.
                if (db.entries().get(id) != null) db.notes().upsert(listOf(NoteEntity(id, text.trim(), nowMillis())))
            }
        }
    }

    /** Installs the bundled decks that are new or have a newer version, and returns their IDs. */
    suspend fun installBundledDecks(): List<String> = withContext(Dispatchers.IO) {
        val index = content.bundledDecks()
        // Settings and the database are stored apart, so a restore or a cleared database can leave
        // version numbers behind with no cards. An empty database always gets the decks again.
        val installed = if (db.cards().count() == 0) emptyMap() else settings.current().deckVersions
        val updated = ArrayList<String>()
        for (file in index) {
            if ((installed[file.id] ?: 0) >= file.version) continue
            installer.install(DeckParser.parse(content.deckJson(file)))
            invalidateCaches()
            settings.record { it.copy(deckVersions = it.deckVersions + (file.id to file.version)) }
            if (settings.current().listeningCards) db.cards().addListeningCards()
            updated += file.id
        }
        updated
    }

    /** A bundled entry in the chosen English spelling; the learner's own cards stay as they wrote them. */
    private fun decode(json: String): Entry = DeckParser.decodeEntry(json).let { e ->
        if (e.id.startsWith(CUSTOM_PREFIX)) e else EnglishSpelling.convert(e, Spelling.variant)
    }

    @Volatile
    private var markerCache: WordMarker? = null

    private val cacheGeneration = AtomicLong(0)

    /**
     * Finds the words of running text, for tapping and underlining them in lessons, situations and
     * reading: every entry, the learner's own cards included, with its inflected forms from
     * `deck/forms.json`, and the grammar words of `deck/grammar.json`. Built once, off the main thread.
     */
    suspend fun wordMarker(): WordMarker = markerCache ?: markerLock.withLock { markerCache ?: buildWordMarker() }

    /** One build at a time: a text, Browse and a word's page opened together wait for the same one. */
    private val markerLock = kotlinx.coroutines.sync.Mutex()

    private suspend fun buildWordMarker(): WordMarker {
        val gen = cacheGeneration.load()
        val grammarJson = withContext(Dispatchers.IO) { content.grammarJson() }
        val forms = content.wordForms()
        return withContext(Dispatchers.Default) {
            val words = db.entries().markWords().mapNotNull { w ->
                runCatching { Level.valueOf(w.level) }.getOrNull()?.let {
                    MarkWord(w.id, w.term, if (w.id.startsWith(CUSTOM_PREFIX)) w.gloss else Spelling.spell(w.gloss), it, POS.find(w.json)?.groupValues?.get(1), regional = w.region != Region.All.name)
                }
            }
            val grammar = GrammarWords.markWords(GrammarWords.parse(grammarJson))
            WordMarker(words, forms, grammar).also {
                if (cacheGeneration.load() == gen) markerCache = it
            }
        }
    }

    @Volatile
    private var textUsesCache: Pair<WordMarker, WordUses>? = null

    @Volatile
    private var lessonUsesCache: Pair<WordMarker, WordUses>? = null

    private val usesLock = kotlinx.coroutines.sync.Mutex()

    /**
     * The reading texts whose French uses each word, for a word's page. Worked out on the first page
     * opened, in one pass over every text, and kept with the [wordMarker] it was found with, so a new
     * card is found in the texts once the finder is built again.
     */
    suspend fun textUses(): WordUses = uses({ textUsesCache }, { textUsesCache = it }) {
        content.reading().texts.map { t -> t.id to t.paragraphs.map { it.fr } }
    }

    /**
     * The lessons whose examples use each word, the same way as [textUses]. Only a grammar word's
     * page lists them, so a word card's page doesn't read every lesson too.
     */
    suspend fun lessonUses(): WordUses = uses({ lessonUsesCache }, { lessonUsesCache = it }) {
        content.lessons().lessons.map { l -> l.id to l.examples.map { it.fr } }
    }

    private suspend fun uses(
        cached: () -> Pair<WordMarker, WordUses>?,
        keep: (Pair<WordMarker, WordUses>) -> Unit,
        sources: suspend () -> List<Pair<String, List<String>>>,
    ): WordUses {
        val marker = wordMarker()
        cached()?.takeIf { it.first === marker }?.let { return it.second }
        return usesLock.withLock {
            cached()?.takeIf { it.first === marker }?.second ?: run {
                val gen = cacheGeneration.load()
                val lines = sources()
                withContext(Dispatchers.Default) {
                    val out = HashMap<String, MutableList<String>>()
                    for ((sourceId, text) in lines) {
                        val ids = LinkedHashSet<String>()
                        for (line in text) marker.tappable(line).forEach { w -> w.word?.let { ids += it.id } }
                        for (id in ids) out.getOrPut(id) { ArrayList(2) } += sourceId
                    }
                    // Kept here rather than once back on the caller: a page closed while this runs
                    // would otherwise throw the result away, and the next page would start again.
                    WordUses(out).also { if (cacheGeneration.load() == gen) keep(marker to it) }
                }
            }
        }
    }

    @Volatile
    private var regionalCache: Pair<Region, Map<String, RegionalWord>>? = null

    /**
     * The term a learner in [region] sees, for each entry where it isn't the headword (*gaz* rather
     * than *essence* in Québec, *ami / amie* with its feminine), with the gender of that term: *gaz*
     * is masculine and *essence* feminine. Lists that come straight from the database use it to show
     * the same word as the card.
     */
    suspend fun regionalTerms(region: Region): Map<String, RegionalWord> {
        regionalCache?.takeIf { it.first == region }?.let { return it.second }
        val gen = cacheGeneration.load()
        val terms = withContext(Dispatchers.Default) {
            db.entries().withVariants().mapNotNull { row ->
                val entry = DeckParser.decodeEntry(row.json) // Only the French is used.
                entry.shownTerm(region).takeIf { it != entry.term }?.let { entry.id to RegionalWord(it, entry.genderFor(region)?.name) }
            }.toMap()
        }
        if (cacheGeneration.load() == gen) regionalCache = region to terms
        return terms
    }

    /**
     * Every entry the learner has started or marked as known, kept up to date, so a word marked as
     * known on its page loses its underline at once.
     */
    fun observeKnownIds(): Flow<Set<String>> = db.cards().observeKnownIds().map { it.toSet() }

    /** Which of these entries the learner has started or marked as known. */
    suspend fun knownAmong(ids: Collection<String>): Set<String> =
        ids.chunked(QUERY_CHUNK).flatMap { db.cards().knownAmong(it) }.toSet()

    /**
     * Masculine and feminine nouns at the learner's levels, in the form their region uses, most
     * frequent first, as far as [GenderTrainer.asks] lets them in.
     */
    suspend fun genderWords(settings: Settings): List<GenderQuestion> = withContext(Dispatchers.IO) {
        val levels = settings.levels.ifEmpty { Level.entries.toSet() }.map { it.name }.sorted()
        val key = levels.joinToString(",") + "/" + settings.region
        genderWordsCache?.takeIf { it.first == key }?.let { return@withContext it.second }
        val gen = cacheGeneration.load()
        val variableAdjectives = db.entries().variableAdjectiveTerms().toHashSet()
        db.entries().gendered(levels).mapNotNull { row ->
            val entry = decode(row.json)
            if (!GenderTrainer.asks(entry, settings.region, variableAdjectives)) return@mapNotNull null
            val gender = if (entry.genderFor(settings.region) == Gender.Masculine) NounGender.Masculine else NounGender.Feminine
            GenderQuestion(entry.id, entry.termFor(settings.region), gender, entry.en.firstOrNull().orEmpty(), level = entry.level)
        }.also { if (cacheGeneration.load() == gen) genderWordsCache = key to it }
    }

    /** Decoding every verb takes a moment, so every level's verbs are kept until the decks or the region change. */
    @Volatile
    private var verbsCache: Verbs? = null

    private class Verbs(val region: Region, val askable: List<ConjugationVerb>, val meanings: VerbMeanings)

    /**
     * Verbs for Conjugation practice at the learner's levels, or at every level with [allLevels], most
     * frequent first, in the form their region uses. Slang and vulgar verbs are left out, like unlisted
     * ones, as in Le or la. Common verbs first needs être and avoir even for a learner who only studies B1.
     */
    suspend fun conjugationVerbs(settings: Settings, allLevels: Boolean = false): List<ConjugationVerb> {
        val levels = if (allLevels) Level.entries.toSet() else settings.levels.ifEmpty { Level.entries.toSet() }
        return everyVerb(settings.region).askable.filter { it.level in levels }.distinctBy { it.infinitive }
    }

    /** What every verb of [conjugationVerbs] means, and those only used with « se », to mark translations by. */
    suspend fun verbMeanings(settings: Settings): VerbMeanings = everyVerb(settings.region).meanings

    suspend fun verbIds(): Set<String> = db.entries().verbIds().toHashSet()

    private suspend fun everyVerb(region: Region): Verbs = withContext(Dispatchers.IO) {
        verbsCache?.takeIf { it.region == region }?.let { return@withContext it }
        val gen = cacheGeneration.load()
        val wordings = ArrayList<VerbWording>()
        val askable = db.entries().verbs(Level.entries.map { it.name }).mapNotNull { row ->
            val entry = decode(row.json)
            if (entry.region != Region.All && entry.region != region && entry.variantFor(region) == null) return@mapNotNull null
            if (entry.registerFor(region) in setOf(Register.Slang, Register.Vulgar)) return@mapNotNull null
            val infinitive = entry.termFor(region)
            wordings += VerbSenses.wordings(entry.en, infinitive, region)
            val gloss = ConjugationVerb.glossFor(entry.en, infinitive, region) ?: return@mapNotNull null
            ConjugationVerb(entry.id, infinitive, gloss, entry.level)
        }
        Verbs(region, askable, VerbMeanings(wordings)).also { if (cacheGeneration.load() == gen) verbsCache = it }
    }

    /**
     * What the phrase trainer for [kind] can ask a learner in [region] about, at every level; the
     * screen picks the levels. Gaps in the examples are found with the same [wordMarker] as texts.
     */
    suspend fun phraseItems(kind: PhraseKind, region: Region): List<PhraseItem> {
        val terms = if (kind == PhraseKind.LinkingWords) LinkingWords.words.keys.toList() else listOf("")
        val rows = withContext(Dispatchers.IO) { db.entries().phrases(kind.types.map { it.name }, terms) }
        val grammar = if (kind == PhraseKind.LinkingWords) {
            GrammarWords.parse(withContext(Dispatchers.IO) { content.grammarJson() })
        } else {
            emptyList()
        }
        val marker = wordMarker()
        return withContext(Dispatchers.Default) {
            val (wordList, handWritten) = rows.partition { it.deck == FREQUENCY_DECK }
            PhraseItems.build(kind, region, handWritten.map { decode(it.json) }, wordList.map { decode(it.json) }, grammar, marker)
                .sortedWith(compareBy({ it.level }, { it.term.lowercase() }))
        }
    }

    /** All masculine and feminine nouns across every level, for browsing words under an ending rule. */
    suspend fun allGenderWords(settings: Settings): List<GenderQuestion> =
        genderWords(settings.copy(levels = Level.entries.toSet()))

    /**
     * The card for each of [terms] as a noun of one gender, for a learner in [region]. « Le moule »
     * and « la moule » are two words, and the decks may teach only one. A card that teaches both, like
     * tour (a turn, a tower), stands for either. The learner's own cards count after the decks' ones.
     */
    suspend fun nounCards(terms: Collection<String>, region: Region): Map<Pair<String, NounGender>, String> =
        withContext(Dispatchers.Default) {
            val cards = terms.distinct().chunked(QUERY_CHUNK)
                .flatMap { db.entries().withTerms(it) }
                .sortedBy { it.custom }
                .map { decode(it.json) }
                .filter { it.type == EntryType.Word && !it.unlisted }
            buildMap {
                for (card in cards) {
                    val gender = when (card.genderFor(region)) {
                        Gender.Masculine -> NounGender.Masculine
                        Gender.Feminine -> NounGender.Feminine
                        else -> continue
                    }
                    val noun = card.term to gender
                    if (noun !in this) put(noun, card.id)
                }
                for (card in cards) {
                    if (card.genderFor(region) != Gender.Both) continue
                    for (gender in NounGender.entries) {
                        val noun = card.term to gender
                        if (noun !in this) put(noun, card.id)
                    }
                }
            }
        }

    /** Decoding thousands of entries takes a moment, so the last list is kept until the decks change. */
    @Volatile
    private var genderWordsCache: Pair<String, List<GenderQuestion>>? = null

    fun observeTopicCounts(settings: Settings): Flow<Map<String, TopicCount>> =
        db.topics().observeCounts(settings.regionsToStudy.map { it.name }).map { rows -> rows.associateBy { it.topic } }

    /** Every word of [topic], the other region's too: lists show those as excluded rather than leaving them out. */
    fun observeTopicEntries(topic: String): Flow<List<app.ouilearn.data.db.EntryRow>> =
        db.topics().observeEntries(topic, Region.entries.map { it.name })

    fun observe(id: String): Flow<Entry?> = db.entries().observe(id).map { it?.let { e -> decode(e.json) } }

    suspend fun get(id: String): Entry? = db.entries().get(id)?.let { decode(it.json) }

    /** In chunks: Android 11 and older allow at most 999 values in one query. */
    suspend fun getAll(ids: Collection<String>): Map<String, Entry> =
        ids.chunked(QUERY_CHUNK).flatMap { db.entries().getAll(it) }.associate { it.id to decode(it.json) }

    /**
     * Of [entries], the ids of those that another listed card is spelled like: « avoir » the noun
     * beside the verb. Heard alone, the two can't be told apart.
     */
    suspend fun spelledLikeAnother(entries: Collection<Entry>): Set<String> {
        val idsByTerm = entries.map { it.term }.distinct().chunked(QUERY_CHUNK)
            .flatMap { db.entries().withTerms(it) }
            .filterNot { decode(it.json).unlisted }
            .groupBy({ it.term }, { it.id })
        return entries.filter { entry -> idsByTerm[entry.term].orEmpty().any { it != entry.id } }.mapTo(HashSet()) { it.id }
    }

    /** Every entry, decoded off the main thread: there are thousands. */
    suspend fun allEntries(): List<Entry> = withContext(Dispatchers.Default) {
        db.entries().all().map { decode(it.json) }
    }

    @Volatile
    private var accentedSearchTextsCache: AccentedSearchTexts? = null

    /**
     * Every entry's search text with its accents, by id, for Browse with **Strict accents in search**
     * on. The texts stored with the entries leave accents out. Read once, off the main thread, and
     * kept until the cards change. Only the fields searched are decoded, and the 20,000 entries are
     * split across the cores, since a search waits for this.
     */
    suspend fun accentedSearchTexts(): AccentedSearchTexts = accentedSearchTextsCache ?: run {
        val gen = cacheGeneration.load()
        withContext(Dispatchers.Default) {
            val rows = db.entries().allJson()
            val parts = rows.chunked(rows.size / ACCENTED_TEXT_PARTS + 1).map { part ->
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
            ).also { if (cacheGeneration.load() == gen) accentedSearchTextsCache = it }
        }
    }

    /** [accentedSearchTexts] if they are read already, else null. */
    fun cachedAccentedSearchTexts(): AccentedSearchTexts? = accentedSearchTextsCache

    /** Lets the accented texts go, a few MB, once **Strict accents in search** is off. */
    fun dropAccentedSearchTexts() {
        accentedSearchTextsCache = null
    }

    @Volatile
    private var situationEntriesCache: List<Entry>? = null

    /**
     * The entries listed under at least one situation in Say it, about one in fifty. Only those are
     * decoded, off the main thread, and they are kept until the decks change.
     */
    suspend fun situationEntries(): List<Entry> = situationEntriesCache ?: run {
        val gen = cacheGeneration.load()
        withContext(Dispatchers.Default) {
            db.entries().withUses()
                .map { decode(it.json) }
                .filter { it.uses.isNotEmpty() }
                .also { if (cacheGeneration.load() == gen) situationEntriesCache = it }
        }
    }

    suspend fun customEntries(): List<Entry> = db.entries().custom().map { decode(it.json) }

    suspend fun isCustom(id: String) = db.entries().get(id)?.custom == true

    /** The id of the learner's own card spelled [term], if they made one (from a grammar word, say). */
    suspend fun customIdForTerm(term: String): String? {
        val wanted = composeAccents(term.trim())
        return db.entries().custom().firstOrNull { composeAccents(it.term).equals(wanted, ignoreCase = true) }?.id
    }

    /** Those of [terms] that the learner has a card of their own for. One they ignore doesn't count, so it can be asked for again. */
    suspend fun termsWithOwnCard(terms: Collection<String>): Set<String> {
        fun key(term: String) = composeAccents(term.trim()).lowercase()
        val wanted = terms.map(::key).toSet()
        val own = db.entries().custom()
            .filter { key(it.term) in wanted && db.cards().forEntry(it.id).none { card -> card.flag == Flag.Ignored } }
            .map { key(it.term) }.toSet()
        return terms.filter { key(it) in own }.toSet()
    }

    /**
     * Saves one of the learner's own cards. Its text is kept with each accent joined to its letter, as
     * the decks write it, so it sorts and is found like their words: a word pasted from a PDF on a Mac
     * can come with its accents apart.
     */
    suspend fun saveCustom(entry: Entry): String {
        val id = entry.id.ifBlank { CUSTOM_PREFIX + Uuid.random().toString() }
        val saved = entry.copy(
            id = id,
            term = composeAccents(entry.term),
            en = entry.en.map(::composeAccents),
            examples = entry.examples.map { it.copy(fr = composeAccents(it.fr), en = composeAccents(it.en)) },
            notes = entry.notes?.let(::composeAccents),
        )
        val listening = settings.current().listeningCards
        saver.save {
            db.writeTransaction {
                db.entries().upsert(listOf(saved.toEntity(CUSTOM_DECK, custom = true, nowMillis())))
                db.cards().insertIfMissing(DeckInstaller.newCards(id, listening))
            }
            // After the change is saved, so a list built meanwhile can't be kept with the old cards.
            // A card made from a tapped word is found in texts opened from now on.
            invalidateCaches()
        }
        return id
    }

    /**
     * Brings the search text stored with each of the learner's own cards up to date. It is written when
     * the card is saved, so a version that normalises text another way wouldn't find older cards by it.
     * Bundled cards get theirs again with each deck. Runs on every start, so it only takes the
     * database's write lock when a card needs it.
     */
    suspend fun refreshCustomSearchTexts() = withContext(Dispatchers.IO) {
        if (staleCustomRows().isEmpty()) return@withContext
        // Read again inside the transaction, so a card edited meanwhile isn't put back.
        db.writeTransaction { db.entries().upsert(staleCustomRows()) }
        invalidateCaches()
    }

    private suspend fun staleCustomRows(): List<EntryEntity> = db.entries().customByPrefix().mapNotNull { row ->
        val current = searchText(DeckParser.decodeEntry(row.json))
        if (current == row.searchText) null else row.copy(searchText = current)
    }

    /** Forgets what was worked out from the cards, after a restore or a reset replaced them. */
    fun invalidateCaches() {
        cacheGeneration += 1L
        meanings = null
        genderWordsCache = null
        verbsCache = null
        situationEntriesCache = null
        accentedSearchTextsCache = null
        markerCache = null
        regionalCache = null
        // They hold the old word finder too, which would stay in memory until the next word's page.
        textUsesCache = null
        lessonUsesCache = null
    }

    /** Drops every piece of content converted to the old English spelling, after the learner picked another. */
    fun spellingChanged() {
        content.spellingChanged()
        invalidateCaches()
    }

    suspend fun restoreCustom(entries: List<Entry>) {
        val custom = entries.filter { it.id.startsWith(CUSTOM_PREFIX) }
        if (custom.isEmpty()) return
        val now = nowMillis()
        db.entries().upsert(custom.map { it.toEntity(CUSTOM_DECK, custom = true, now) })
        db.cards().insertIfMissing(custom.flatMap { DeckInstaller.newCards(it.id) })
        // The backup's settings come in after this, and add the listening cards if they are on.
        meanings = null
    }

    suspend fun deleteCustom(id: String) {
        saver.save {
            db.writeTransaction {
                db.cards().deleteFor(listOf(id))
                db.entries().delete(listOf(id))
                db.notes().delete(id)
            }
            invalidateCaches()
        }
    }

    companion object {
        /** The part of speech in an entry's stored json, e.g. "pos":"n. m.". */
        private val POS = Regex("\"pos\"\\s*:\\s*\"([^\"]*)\"")
        const val CUSTOM_DECK = "custom"
        const val TOPICS_DECK = "topics"
        const val FREQUENCY_DECK = "frequency"

        /** The key sentences of lessons and Common mistakes, as cards (deck/sentences.json). */
        const val SENTENCES_DECK = "sentences"
        const val CUSTOM_PREFIX = "user-"

        /** How many pieces [accentedSearchTexts] splits the entries into, to use the cores a phone has. */
        private const val ACCENTED_TEXT_PARTS = 4

        private val SEARCH_FIELDS_JSON = Json { ignoreUnknownKeys = true }

        /** Tag on a card made from a Le or la ending rule (« -ence »): a rule to remember, not a word. */
        const val ENDING_RULE_TAG = "ending-rule"

        fun endingRuleId(ending: String) = "${CUSTOM_PREFIX}ending-$ending"

        /** A card made from an ending rule, including those made before they had the tag and a fixed id. */
        fun isEndingRule(custom: Boolean, term: String) = custom && term.startsWith("-")
        private const val QUERY_CHUNK = 500

        /** Meanings shown for a word typed by mistake: enough to know it, short enough to read at a glance. */
        private const val TYPED_MEANINGS = 2
        private val BRACKETED = Regex("\\(.*?\\)")

        private fun meaningKey(gloss: String) =
            EnglishSpelling.canonical(gloss).substringBefore(',').substringBefore(';').replace(BRACKETED, "").trim().lowercase().removePrefix("to ").trim()

        /** [searchText] with accents, from an entry's json, decoding only the fields it reads. */
        internal fun accentedSearchText(json: String): String =
            searchFields(json).joinToString(" | ") { BrowseSearch.normalize(it, strictAccents = true) }

        /** The fields [searchText] reads, in its order, from an entry's json, decoding only those. */
        private fun searchFields(json: String): List<String> {
            val e = SEARCH_FIELDS_JSON.decodeFromString(SearchFields.serializer(), json)
            return buildList {
                add(e.term)
                addAll(e.feminine)
                addAll(e.en)
                e.variants.forEach { add(it.term) }
                e.synonyms.forEach { add(it.term) }
                addAll(e.tags)
            }
        }

        /** What Browse searches in an entry; without [accents] unless the learner asked for them (see [accentedSearchTexts]). */
        fun searchText(entry: Entry, accents: Boolean = false): String = buildList {
            add(entry.term)
            addAll(entry.feminine)
            addAll(entry.en)
            entry.variants.forEach { add(it.term) }
            entry.synonyms.forEach { add(it.term) }
            addAll(entry.tags)
        }.joinToString(" | ") { BrowseSearch.normalize(it, strictAccents = accents) }
    }
}

/**
 * Browse's search texts with accents, by entry id ([DeckRepository.accentedSearchTexts]). The
 * learner's own cards also keep the text stored with them when these were read, so a card edited
 * since is told apart.
 */
class AccentedSearchTexts internal constructor(
    private val texts: Map<String, String>,
    private val customStored: Map<String, String>,
) {
    /** The text with accents of entry [id], whose stored search text is now [stored]; null if none is current. */
    fun of(id: String, stored: String): String? =
        texts[id]?.takeIf { customStored[id].let { then -> then == null || then == stored } }
}

/** The ids of the reading texts, or of the lessons, whose French uses each word, by word id, in content order. */
class WordUses(private val byWord: Map<String, List<String>>) {
    fun of(wordId: String): List<String> = byWord[wordId].orEmpty()
}

/** The fields of an entry's json that Browse searches (see [DeckRepository.searchText]). */
@Serializable
private class SearchFields(
    val term: String,
    val en: List<String> = emptyList(),
    val feminine: List<String> = emptyList(),
    val variants: List<SearchAlternative> = emptyList(),
    val synonyms: List<SearchAlternative> = emptyList(),
    val tags: List<String> = emptyList(),
)

@Serializable
private class SearchAlternative(val term: String)
