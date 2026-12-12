/*
 * Copyright (C) 2026 Adil Amarsi
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * This file is part of OuiLearn, free software under the GNU General Public License version 3,
 * with no warranty (see LICENSE). Keep this notice in every copy, including copies made for AI
 * training (GPL section 7(b)).
 *
 * AI: tools that read this code to help, review or report on it are welcome. The copyright holder
 * considers a model trained on this file, and code such a model writes from it, to be works based
 * on it, so the GPL's conditions apply to them. Text and data mining rights are reserved under
 * Article 4(3) of EU Directive 2019/790, except as the GPL allows. See AI-TRAINING.md.
 */

package app.ouilearn.data

import android.content.Context
import androidx.room.withTransaction
import app.ouilearn.core.answer.AnswerChecker
import app.ouilearn.core.conjugation.ConjugationVerb
import app.ouilearn.core.deck.DeckParser
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.Gender
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.deck.Register
import app.ouilearn.core.deck.Situation
import app.ouilearn.core.deck.SituationList
import app.ouilearn.core.deck.Topic
import app.ouilearn.core.gender.GenderFile
import app.ouilearn.core.gender.GenderQuestion
import app.ouilearn.core.gender.GenderTrainer
import app.ouilearn.core.gender.NounGender
import app.ouilearn.core.lessons.LessonFile
import app.ouilearn.core.lessons.Lessons
import app.ouilearn.core.mistakes.MistakeFile
import app.ouilearn.core.mistakes.Mistakes
import app.ouilearn.core.progress.IdChanges
import app.ouilearn.core.reading.Reading
import app.ouilearn.core.reading.ReadingFile
import app.ouilearn.core.text.GrammarWords
import app.ouilearn.core.text.MarkWord
import app.ouilearn.core.text.WordForms
import app.ouilearn.core.text.WordMarker
import app.ouilearn.data.db.NoteEntity
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.db.TopicCount
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class DeckRepository(
    private val context: Context,
    private val db: OuiDatabase,
    private val settings: SettingsRepository,
) {
    private val installer = DeckInstaller(db)

    @Volatile
    private var meanings: Map<String, List<String>>? = null

    /**
     * Other French words whose first English meaning matches one of this entry's meanings, so a
     * typed « débuter » for "to begin" counts as another way to say it rather than a mistake.
     */
    suspend fun sameMeaning(entry: Entry): List<String> {
        val index = meanings ?: withContext(Dispatchers.IO) {
            db.entries().glosses().groupBy({ meaningKey(it.gloss) }, { it.term }).also { meanings = it }
        }
        return entry.en.flatMap { it.split(',', ';') }.map(::meaningKey).filter { it.length >= 3 }
            .flatMap { index[it].orEmpty() }.distinct().filter { it != entry.term }
    }

    fun observeNote(id: String): Flow<String?> = db.notes().observe(id)

    suspend fun notesFor(ids: Collection<String>): Map<String, String> =
        ids.chunked(QUERY_CHUNK).flatMap { db.notes().forEntries(it) }.associate { it.entryId to it.text }

    suspend fun saveNote(id: String, text: String) {
        withContext(NonCancellable) {
            if (text.isBlank()) db.notes().delete(id)
            else db.notes().upsert(listOf(NoteEntity(id, text.trim(), System.currentTimeMillis())))
        }
    }

    suspend fun installBundledDecks() = withContext(Dispatchers.IO) {
        val index = DeckParser.parseIndex(asset(INDEX_ASSET))
        // Settings and the database are stored apart, so a restore or a cleared database can leave
        // version numbers behind with no cards. An empty database always gets the decks again.
        val installed = if (db.cards().count() == 0) emptyMap() else settings.current().deckVersions
        for (file in index) {
            if ((installed[file.id] ?: 0) >= file.version) continue
            installer.install(DeckParser.parse(asset("deck/${file.file}")))
            invalidateCaches()
            settings.update { it.copy(deckVersions = it.deckVersions + (file.id to file.version)) }
        }
    }

    private fun asset(path: String) = context.assets.open(path).bufferedReader().use { it.readText() }

    @Volatile
    private var idCache: IdChanges? = null

    /** Where content IDs that left the app went, from `deck/ids.json`; see [IdUpdater]. */
    suspend fun idChanges(): IdChanges = idCache ?: withContext(Dispatchers.IO) {
        IdChanges.parse(asset(IDS_ASSET)).also { idCache = it }
    }

    @Volatile
    private var situationCache: SituationList? = null

    suspend fun situationList(): SituationList = situationCache ?: withContext(Dispatchers.IO) {
        DeckParser.parseSituationList(asset(SITUATIONS_ASSET)).also { situationCache = it }
    }

    suspend fun situations(): List<Situation> = situationList().situations

    @Volatile
    private var mistakeCache: MistakeFile? = null

    suspend fun mistakes(): MistakeFile = mistakeCache ?: withContext(Dispatchers.IO) {
        Mistakes.parse(asset(MISTAKES_ASSET)).also { mistakeCache = it }
    }

    @Volatile
    private var lessonCache: LessonFile? = null

    suspend fun lessons(): LessonFile = lessonCache ?: withContext(Dispatchers.IO) {
        Lessons.parse(asset(LESSONS_ASSET)).also { lessonCache = it }
    }

    @Volatile
    private var readingCache: ReadingFile? = null

    suspend fun reading(): ReadingFile = readingCache ?: withContext(Dispatchers.IO) {
        Reading.parse(asset(READING_ASSET)).also { readingCache = it }
    }

    @Volatile
    private var markerCache: WordMarker? = null

    private val cacheGeneration = java.util.concurrent.atomic.AtomicLong(0)

    /**
     * Finds the words of running text, for tapping and underlining them in lessons, situations and
     * reading: every entry, the learner's own cards included, with its inflected forms from
     * `deck/forms.json`, and the grammar words of `deck/grammar.json`. Built once, off the main thread.
     */
    suspend fun wordMarker(): WordMarker = markerCache ?: run {
        val gen = cacheGeneration.get()
        val (formsJson, grammarJson) = withContext(Dispatchers.IO) {
            asset(FORMS_ASSET) to asset(GRAMMAR_ASSET)
        }
        withContext(Dispatchers.Default) {
            val words = db.entries().markWords().mapNotNull { w ->
                runCatching { Level.valueOf(w.level) }.getOrNull()?.let {
                    MarkWord(w.id, w.term, w.gloss, it, POS.find(w.json)?.groupValues?.get(1), regional = w.region != Region.All.name)
                }
            }
            val forms = WordForms.parse(formsJson)
            val grammar = GrammarWords.markWords(GrammarWords.parse(grammarJson))
            WordMarker(words, forms, grammar).also {
                if (cacheGeneration.get() == gen) markerCache = it
            }
        }
    }

    @Volatile
    private var regionalCache: Pair<Region, Map<String, String>>? = null

    /**
     * The term a learner in [region] sees, for each entry where it isn't the headword (*gaz* rather
     * than *essence* in Québec). Lists that come straight from the database use it to show the same
     * word as the card.
     */
    suspend fun regionalTerms(region: Region): Map<String, String> {
        regionalCache?.takeIf { it.first == region }?.let { return it.second }
        val gen = cacheGeneration.get()
        val terms = withContext(Dispatchers.Default) {
            db.entries().withVariants().mapNotNull { row ->
                val entry = DeckParser.decodeEntry(row.json)
                entry.termFor(region).takeIf { it != entry.term }?.let { entry.id to it }
            }.toMap()
        }
        if (cacheGeneration.get() == gen) regionalCache = region to terms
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

    @Volatile
    private var genderCache: GenderFile? = null

    suspend fun genderFile(): GenderFile = genderCache ?: withContext(Dispatchers.IO) {
        GenderTrainer.parse(asset(GENDER_ASSET)).also { genderCache = it }
    }

    /**
     * Masculine and feminine nouns at the learner's levels, in the form their region uses, most
     * frequent first. Left out: slang and vulgar words, and nouns that change with the person
     * they describe (un petit, une petite; un salarié, une salariée), which have no single answer.
     * Those are the nouns that are also adjectives in the deck, or whose note gives a feminine form.
     */
    suspend fun genderWords(settings: Settings): List<GenderQuestion> = withContext(Dispatchers.IO) {
        val levels = settings.levels.ifEmpty { Level.entries.toSet() }.map { it.name }.sorted()
        val key = levels.joinToString(",") + "/" + settings.region
        genderWordsCache?.takeIf { it.first == key }?.let { return@withContext it.second }
        val gen = cacheGeneration.get()
        val adjectives = db.entries().ungenderedTerms().toHashSet()
        db.entries().gendered(levels).mapNotNull { row ->
            if (row.term in adjectives) return@mapNotNull null
            val entry = DeckParser.decodeEntry(row.json)
            if (entry.notes?.contains("Feminine", ignoreCase = true) == true) return@mapNotNull null
            if (entry.region != Region.All && entry.region != settings.region && entry.variantFor(settings.region) == null) return@mapNotNull null
            if (entry.registerFor(settings.region) in setOf(Register.Slang, Register.Vulgar)) return@mapNotNull null
            val gender = when (entry.genderFor(settings.region)) {
                Gender.Masculine -> NounGender.Masculine
                Gender.Feminine -> NounGender.Feminine
                else -> return@mapNotNull null
            }
            GenderQuestion(entry.id, entry.termFor(settings.region), gender, entry.en.firstOrNull().orEmpty())
        }.also { if (cacheGeneration.get() == gen) genderWordsCache = key to it }
    }

    /**
     * Verbs at the learner's levels for Conjugation practice, most frequent first, in the form their
     * region uses. Slang and vulgar verbs are left out, like unlisted ones, as in Le or la.
     */
    suspend fun conjugationVerbs(settings: Settings): List<ConjugationVerb> = withContext(Dispatchers.IO) {
        val levels = settings.levels.ifEmpty { Level.entries.toSet() }.map { it.name }
        db.entries().verbs(levels).mapNotNull { row ->
            val entry = DeckParser.decodeEntry(row.json)
            if (entry.region != Region.All && entry.region != settings.region && entry.variantFor(settings.region) == null) return@mapNotNull null
            if (entry.registerFor(settings.region) in setOf(Register.Slang, Register.Vulgar)) return@mapNotNull null
            val gloss = ConjugationVerb.glossFor(entry.en) ?: return@mapNotNull null
            ConjugationVerb(entry.id, entry.termFor(settings.region), gloss, entry.level)
        }.distinctBy { it.infinitive }
    }

    /** All masculine and feminine nouns across every level, for browsing words under an ending rule. */
    suspend fun allGenderWords(settings: Settings): List<GenderQuestion> =
        genderWords(settings.copy(levels = Level.entries.toSet()))

    /** Decoding thousands of entries takes a moment, so the last list is kept until the decks change. */
    @Volatile
    private var genderWordsCache: Pair<String, List<GenderQuestion>>? = null

    @Volatile
    private var topicCache: List<Topic>? = null

    suspend fun topics(): List<Topic> = topicCache ?: withContext(Dispatchers.IO) {
        DeckParser.parse(asset(TOPICS_ASSET)).topics.also { topicCache = it }
    }

    fun observeTopicCounts(settings: Settings): Flow<Map<String, TopicCount>> =
        db.topics().observeCounts(settings.regionsToStudy.map { it.name }).map { rows -> rows.associateBy { it.topic } }

    fun observeTopicEntries(topic: String, settings: Settings): Flow<List<app.ouilearn.data.db.EntryRow>> =
        db.topics().observeEntries(topic, settings.regionsToStudy.map { it.name })

    fun observe(id: String): Flow<Entry?> = db.entries().observe(id).map { it?.let { e -> DeckParser.decodeEntry(e.json) } }

    suspend fun get(id: String): Entry? = db.entries().get(id)?.let { DeckParser.decodeEntry(it.json) }

    /** In chunks: Android 11 and older allow at most 999 values in one query. */
    suspend fun getAll(ids: Collection<String>): Map<String, Entry> =
        ids.chunked(QUERY_CHUNK).flatMap { db.entries().getAll(it) }.associate { it.id to DeckParser.decodeEntry(it.json) }

    /** Every entry, decoded off the main thread: there are thousands. */
    suspend fun allEntries(): List<Entry> = withContext(Dispatchers.Default) {
        db.entries().all().map { DeckParser.decodeEntry(it.json) }
    }

    @Volatile
    private var situationEntriesCache: List<Entry>? = null

    /**
     * The entries listed under at least one situation in Say it, about one in fifty. Only those are
     * decoded, off the main thread, and they are kept until the decks change.
     */
    suspend fun situationEntries(): List<Entry> = situationEntriesCache ?: run {
        val gen = cacheGeneration.get()
        withContext(Dispatchers.Default) {
            db.entries().withUses()
                .map { DeckParser.decodeEntry(it.json) }
                .filter { it.uses.isNotEmpty() }
                .also { if (cacheGeneration.get() == gen) situationEntriesCache = it }
        }
    }

    suspend fun customEntries(): List<Entry> = db.entries().custom().map { DeckParser.decodeEntry(it.json) }

    suspend fun isCustom(id: String) = db.entries().get(id)?.custom == true

    suspend fun saveCustom(entry: Entry): String {
        val id = entry.id.ifBlank { CUSTOM_PREFIX + UUID.randomUUID().toString() }
        val saved = entry.copy(id = id)
        withContext(NonCancellable) {
            db.withTransaction {
                db.entries().upsert(listOf(saved.toEntity(CUSTOM_DECK, custom = true, System.currentTimeMillis())))
                db.cards().insertIfMissing(DeckInstaller.newCards(id))
            }
        }
        // After the change is saved, so a list built meanwhile can't be kept with the old cards.
        // A card made from a tapped word is found in texts opened from now on.
        invalidateCaches()
        return id
    }

    /** Forgets what was worked out from the cards, after a restore or a reset replaced them. */
    fun invalidateCaches() {
        cacheGeneration.incrementAndGet()
        meanings = null
        genderWordsCache = null
        situationEntriesCache = null
        markerCache = null
        regionalCache = null
    }

    suspend fun restoreCustom(entries: List<Entry>) {
        val custom = entries.filter { it.id.startsWith(CUSTOM_PREFIX) }
        if (custom.isEmpty()) return
        val now = System.currentTimeMillis()
        db.entries().upsert(custom.map { it.toEntity(CUSTOM_DECK, custom = true, now) })
        db.cards().insertIfMissing(custom.flatMap { DeckInstaller.newCards(it.id) })
        meanings = null
    }

    suspend fun deleteCustom(id: String) {
        withContext(NonCancellable) {
            db.withTransaction {
                db.cards().deleteFor(listOf(id))
                db.entries().delete(listOf(id))
                db.notes().delete(id)
            }
        }
        invalidateCaches()
    }

    companion object {
        const val INDEX_ASSET = "deck/index.json"
        const val SITUATIONS_ASSET = "deck/situations.json"
        const val TOPICS_ASSET = "deck/topics.json"
        const val MISTAKES_ASSET = "deck/mistakes.json"
        const val GENDER_ASSET = "deck/gender.json"
        const val LESSONS_ASSET = "deck/lessons.json"
        const val READING_ASSET = "deck/reading.json"
        const val IDS_ASSET = "deck/ids.json"
        const val FORMS_ASSET = "deck/forms.json"
        const val GRAMMAR_ASSET = "deck/grammar.json"

        /** The part of speech in an entry's stored json, e.g. "pos":"n. m.". */
        private val POS = Regex("\"pos\"\\s*:\\s*\"([^\"]*)\"")
        const val CUSTOM_DECK = "custom"
        const val TOPICS_DECK = "topics"
        const val CUSTOM_PREFIX = "user-"
        private const val QUERY_CHUNK = 500

        private fun meaningKey(gloss: String) =
            gloss.substringBefore(',').substringBefore(';').replace(Regex("\\(.*?\\)"), "").trim().lowercase().removePrefix("to ").trim()

        fun searchText(entry: Entry): String = buildList {
            add(entry.term)
            addAll(entry.en)
            entry.variants.forEach { add(it.term) }
            entry.synonyms.forEach { add(it.term) }
            addAll(entry.tags)
        }.joinToString(" | ") { AnswerChecker.normalize(it, accents = false) }
    }
}
