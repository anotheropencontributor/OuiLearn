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
import app.ouilearn.core.deck.Region
import app.ouilearn.core.english.EnglishSpelling
import app.ouilearn.data.db.EntryRow
import app.ouilearn.data.db.NoteEntity
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.db.TopicCount
import app.ouilearn.data.db.writeTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/** A word as one region's learners see it where that isn't the headword, with the gender name [EntryRow] keeps. */
class RegionalWord(val term: String, val gender: String?)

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
    private val kept = KeptLists()
    private val regionalTerms = kept.list<Map<String, RegionalWord>>()

    val finder = WordFinder(db, content, kept)
    val answers = AnswerWords(db, content, kept)
    val trainers = TrainerWords(db, content, finder, kept)
    val own = OwnCards(db, settings, saver, kept)
    val search = SearchTexts(db, kept)

    fun observe(id: String): Flow<Entry?> = db.entries().observe(id).map { it?.let { e -> decodeEntry(e.json) } }

    suspend fun get(id: String): Entry? = db.entries().get(id)?.let { decodeEntry(it.json) }

    suspend fun getAll(ids: Collection<String>): Map<String, Entry> =
        ids.chunked(QUERY_CHUNK).flatMap { db.entries().getAll(it) }.associate { it.id to decodeEntry(it.json) }

    /** Every entry, decoded off the main thread: there are thousands. */
    suspend fun allEntries(): List<Entry> = withContext(Dispatchers.Default) {
        db.entries().all().map { decodeEntry(it.json) }
    }

    /** Every entry as a short row for Browse, updated as cards change. */
    fun observeBrowseRows(): Flow<List<EntryRow>> = db.entries().observeRows()

    /**
     * The term a learner in [region] sees, for each entry where it isn't the headword (*gaz* rather
     * than *essence* in Québec, *ami / amie* with its feminine), with the gender of that term: *gaz*
     * is masculine and *essence* feminine. Lists that come straight from the database use it to show
     * the same word as the card.
     */
    suspend fun regionalTerms(region: Region): Map<String, RegionalWord> = regionalTerms.get(region) {
        db.entries().withVariants().mapNotNull { row ->
            val entry = DeckParser.decodeEntry(row.json) // Only the French is used.
            entry.shownTerm(region).takeIf { it != entry.term }?.let { entry.id to RegionalWord(it, entry.genderFor(region)?.name) }
        }.toMap()
    }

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

    /**
     * Every entry the learner has started or marked as known, kept up to date, so a word marked as
     * known on its page loses its underline at once.
     */
    fun observeKnownIds(): Flow<Set<String>> = db.cards().observeKnownIds().map { it.toSet() }

    /** Which of these entries the learner has started or marked as known. */
    suspend fun knownAmong(ids: Collection<String>): Set<String> =
        ids.chunked(QUERY_CHUNK).flatMap { db.cards().knownAmong(it) }.toSet()

    fun observeTopicCounts(settings: Settings): Flow<Map<String, TopicCount>> =
        db.topics().observeCounts(StudyScope(settings).regions).map { rows -> rows.associateBy { it.topic } }

    /** Every word of [topic], the other region's too: lists show those as excluded rather than leaving them out. */
    fun observeTopicEntries(topic: String): Flow<List<EntryRow>> =
        db.topics().observeEntries(topic, Region.entries.map { it.name })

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

    /** Forgets what was worked out from the cards, after a restore or a reset replaced them. */
    fun invalidateCaches() = kept.clear()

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

/** A bundled entry in the chosen English spelling; the learner's own cards stay as they wrote them. */
internal fun decodeEntry(json: String): Entry = DeckParser.decodeEntry(json).let { e ->
    if (e.id.startsWith(DeckRepository.CUSTOM_PREFIX)) e else EnglishSpelling.convert(e, Spelling.variant)
}
