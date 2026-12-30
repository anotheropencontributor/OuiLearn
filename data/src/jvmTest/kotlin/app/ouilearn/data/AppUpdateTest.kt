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

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteStatement
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import app.ouilearn.core.deck.DeckParser
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Region
import app.ouilearn.core.srs.CardState
import app.ouilearn.core.srs.Rating
import app.ouilearn.data.db.ASKED
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.LISTED
import app.ouilearn.data.db.OuiDatabase
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The first start after an update from each version people have, on what that version itself saved:
 * the database comes over, the decks are replaced by today's, and nothing the learner did is lost.
 *
 * `resources/updates/<version>.sql` is the database that version made for one learner in France, with
 * the words it holds cut to the ones they touched, a few they didn't, and those the split of 2.0.0
 * copies to. A later version gets a file the same way: study with its code, then dump the database.
 * The files of old versions never change.
 */
class AppUpdateTest {
    private val decks = mapOf(
        "1.2.0" to mapOf("core" to 38, "frequency" to 48, "topics" to 29, "sentences" to 16),
        "2.0.0" to mapOf("core" to 40, "frequency" to 50, "topics" to 31, "sentences" to 17),
        "2.0.1" to mapOf("core" to 40, "frequency" to 52, "topics" to 32, "sentences" to 18),
        "2.1.0" to mapOf("core" to 49, "frequency" to 62, "topics" to 40, "sentences" to 24),
        "2.1.1" to mapOf("core" to 59, "frequency" to 68, "topics" to 49, "sentences" to 26),
        "2.2.0" to mapOf("core" to 61, "frequency" to 68, "topics" to 51, "sentences" to 26),
    )
    /** The words the split gives a card of their own: new until then. */
    private val splitTo = setOf("week-end", "lx-voiture-noun", "tp-copain-copine")
    private val today: Map<String, Entry> = ContentRepository(SourceAssets()).let { content ->
        content.bundledDecks().flatMap { DeckParser.parse(content.deckJson(it)).entries }.associateBy { it.id }
    }

    @Test
    fun from1_2_0() = update("1.2.0") { before, after ->
        // « Fin de semaine » was shown as « week-end » in France, and both « blonde » and « chum » as « copain ».
        for ((shared, own) in mapOf("fin-de-semaine" to "week-end", "char" to "lx-voiture-noun")) {
            // What is known of the word, from its state to its difficulty, and when it was last seen.
            for (column in listOf(2, 4, 5, 7)) assertEquals("$own, $column", before.card(shared)[column], after.card(own)[column])
        }
        assertTrue(after.card("tp-copain-copine")[2] != CardState.New.name)
        assertEquals("note sur char", after.table("notes").single { it.first() == "lx-voiture-noun" }[1])
    }

    @Test
    fun from2_0_0() = update("2.0.0") { before, after ->
        sameCardsAndNotes(before, after)
    }

    @Test
    fun from2_0_1() = update("2.0.1") { before, after ->
        sameCardsAndNotes(before, after)
    }

    @Test
    fun from2_1_0() = update("2.1.0", copiedTo = setOf("avoir-froid")) { before, after ->
        sameCardsAndNotes(before, after)
        // « Avoir chaud / avoir froid » was one card until 2.1.1.
        for (column in listOf(2, 4, 5, 7)) assertEquals("avoir-froid, $column", before.card("avoir-chaud")[column], after.card("avoir-froid")[column])
        assertEquals("a word of a list", "$LISTED", after.card("lx-rencard-noun").last())
    }

    @Test
    fun from2_1_1() = update("2.1.1") { before, after ->
        sameCardsAndNotes(before, after)
        assertEquals("a word of a list", "$LISTED", after.card("lx-rencard-noun").last())
    }

    @Test
    fun from2_2_0() = update("2.2.0") { before, after ->
        sameCardsAndNotes(before, after)
        assertEquals("a word of a list", "$LISTED", after.card("lx-rencard-noun").last())
        // It brings the first cards that have a place in the recommended order.
        assertTrue(after.table("entries").single { it[0] == "week-end" }.last() != null)
    }

    /** Copied once, by 2.0.0 itself, so the update has nothing left to copy. */
    private fun sameCardsAndNotes(before: Tables, after: Tables) {
        for (id in splitTo) assertEquals(id, before.card(id), after.card(id))
        for (table in listOf("free_notes", "note_words", "notes")) assertEquals(table, before.table(table), after.table(table))
    }

    /** « C'est combien ? » is studied, one sentence of the same lesson waits its turn, one was taken out, and one is new. */
    @Test
    fun aSentenceTakenOutOfTheNewCardsStaysOut() = sentences()

    /** The new sentence joins however far an update came that was cut short: the deck saved but not its version, or both. */
    @Test
    fun aNewSentenceJoinsAfterAnUpdateCutShort() {
        for (saved in listOf(false, true)) sentences { file, settings, newer ->
            val closing = object : DataStore<Preferences> by settings {
                override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences {
                    val last = "${DeckRepository.SENTENCES_DECK}=999" in transform(settings.data.first())[stringPreferencesKey("deck_versions")].orEmpty()
                    if (last && !saved) error("closed")
                    return settings.updateData(transform).also { if (last) error("closed") }
                }
            }
            val app = open(file, closing, newer) {}
            app.start().join()
            assertEquals(saved, app.settings.current().deckVersions[DeckRepository.SENTENCES_DECK] == 999)
            app.quit()
            app.database.close()
        }
    }

    private fun sentences(cutShort: suspend (File, DataStore<Preferences>, AssetLoader) -> Unit = { _, _, _ -> }) = runBlocking {
        val studied = "ls-a1-numbers-c-est-combien"
        val (waiting, takenOut, added) = today.values.filter { it.id != studied && it.type == EntryType.Sentence && it.tags.first() == "a1-numbers" }.map { it.id }
        val file = saved("2.0.1") {
            for ((id, priority) in listOf(waiting to 1, takenOut to 0)) {
                execSQL("INSERT INTO entries SELECT '$id', deck, type, level, term, gloss, gender, region, rank, searchText, json, custom, updatedAt FROM entries WHERE id = '$studied'")
                for (direction in listOf("Recognition", "Production")) execSQL("INSERT INTO cards VALUES ('$id', '$direction', 'New', 0, 0.0, 0.0, 0, NULL, 0, 0, 'None', NULL, $priority)")
            }
        }
        val before = read(file)
        val source = SourceAssets()
        val newer = AssetLoader { path ->
            // The next version of the sentences, whatever today's is.
            source.read(path).let { if (path == "deck/index.json") it.replace(Regex("(\"sentences\\.json\",\\s*\"version\": )\\d+"), "$1999") else it }
        }
        val settings = settings("2.0.1")
        cutShort(file, settings, newer)
        start(file, settings, newer)
        assertEquals(999, SettingsRepository(settings).current().deckVersions[DeckRepository.SENTENCES_DECK])
        val after = read(file)
        fun Tables.sentence(id: String) = table("cards").filter { it[0] == id }
        for (id in listOf(studied, waiting, takenOut)) assertEquals(id, before.sentence(id).map(::asked), after.sentence(id))
        assertEquals("a sentence waiting is one the learner asked for", List(2) { "$ASKED" }, after.sentence(waiting).map { it.last() })
        assertEquals("the lesson was passed, so a new one joins", List(2) { "$ASKED" }, after.sentence(added).map { it.last() })
    }

    /** The database [version] saved, with what [more] adds. */
    private fun saved(version: String, more: SQLiteConnection.() -> Unit = {}): File {
        val file = File(tempDir(), OuiDatabase.NAME)
        open(file) {
            val saved = checkNotNull(AppUpdateTest::class.java.getResource("/updates/$version.sql")).readText()
            saved.lineSequence().filter { it.isNotBlank() }.forEach { execSQL(it) }
            more()
        }
        return file
    }

    private suspend fun settings(version: String) = testSettingsStore().also { store ->
        SettingsRepository(store).update { it.copy(onboarded = true, region = Region.France, deckVersions = decks.getValue(version)) }
    }

    /** Opens the app on [file], as after an update or on another day, and closes it again. */
    private suspend fun start(file: File, settings: DataStore<Preferences>, assets: AssetLoader = SourceAssets(), use: suspend (AppData) -> Unit = {}) {
        val errors = mutableListOf<String>()
        val app = open(file, settings, assets) { errors += it }
        app.start().join()
        assertTrue(app.deckReady.value)
        use(app)
        app.quit()
        app.database.close()
        assertEquals(emptyList<String>(), errors)
    }

    private fun open(file: File, settings: DataStore<Preferences>, assets: AssetLoader, log: (String) -> Unit) = AppData(
        fileDatabase(file), settings, assets, PathFiles, "test",
        store = { name -> FileKeyValueStore(File(file.parentFile, "$name.json").path) }, log = { message, _ -> log(message) },
    )

    private fun update(version: String, copiedTo: Set<String> = splitTo, more: (before: Tables, after: Tables) -> Unit) = runBlocking {
        val file = saved(version)
        val before = read(file)
        val settings = settings(version)
        start(file, settings)
        val after = read(file)
        val raises = before.table("activity_counts").none { it[0] == "asks_raised" }
        // Every card as it was, but for the place of those asked for, and everything the learner answered and wrote.
        assertEquals(emptySet<Any>(), before.table("cards").filter { it[0] !in copiedTo }.map { if (raises) asked(it) else it }.toSet() - after.table("cards").toSet())
        assertEquals(before.table("reviews"), after.table("reviews"))
        for (table in listOf("notes", "goal_days", "routine_days", "gender_missed")) {
            assertTrue(table, after.table(table).containsAll(before.table(table)))
        }
        for (table in listOf("lesson_records", "lesson_marks", "readings_done")) {
            // 1.2.0 kept no dates, so only what both versions have.
            val columns = before.table(table).first().size
            assertEquals(table, before.table(table), after.table(table).map { it.take(columns) })
        }
        assertEquals("3", after.table("activity_counts").single { it[0] == "gender_right" }[1])

        // The words say what today's decks say, down to each synonym and example.
        val own = before.table("entries").map { it.first()!! }.single { it.startsWith(DeckRepository.CUSTOM_PREFIX) }
        val ownRow = before.table("entries").single { it[0] == own }
        // A version before 2.3.0 has no place column, and a card of the learner's own has no place.
        assertEquals(ownRow + List(after.table("entries").first().size - ownRow.size) { null }, after.table("entries").single { it[0] == own })
        val says = after.table("entries").associate { row -> row[0] to row.single { it?.startsWith("{") == true } }
        for (id in before.table("entries").map { it.first()!! } - own) assertEquals(id, DeckParser.encodeEntry(today.getValue(id)), says[id])
        more(before, after)

        // Another start changes nothing, and the learner goes on from where they were.
        start(file, settings)
        assertEquals(after.table("cards").toSet(), read(file).table("cards").toSet())
        assertEquals(after.table("entries").toSet(), read(file).table("entries").toSet())
        start(file, settings) { app ->
            val card = app.database.cards().forEntry("etre-tanne").single { it.direction == Direction.Recognition }
            val (next, _) = app.study.grade(card, Rating.Good, app.settings.current(), 2_000, now = card.due)
            assertEquals(card.reps + 1, next.reps)
            assertTrue(next.due > card.due)
        }
    }

    /** A card's row as the update leaves it: one the learner asked for comes before a list's. */
    private fun asked(card: List<String?>) = if (card.last() == "$LISTED") card.dropLast(1) + "$ASKED" else card

    /** The rows of each table, as text. */
    private class Tables(private val rows: Map<String, List<List<String?>>>) {
        fun table(name: String) = rows.getValue(name)
        fun card(entryId: String) = table("cards").single { it[0] == entryId && it[1] == Direction.Recognition.name }
    }

    private fun read(file: File): Tables {
        val rows = LinkedHashMap<String, List<List<String?>>>()
        open(file) {
            val tables = prepare("SELECT name FROM sqlite_master WHERE type = 'table'").use { it.all() }.map { it.single()!! }
            for (table in tables) rows[table] = prepare("SELECT * FROM $table").use { it.all() }
        }
        return Tables(rows)
    }

    private fun SQLiteStatement.all(): List<List<String?>> = buildList {
        while (step()) add(List(getColumnCount()) { if (isNull(it)) null else getText(it) })
    }

    private fun open(file: File, block: SQLiteConnection.() -> Unit) {
        val connection = BundledSQLiteDriver().open(file.path)
        try {
            connection.block()
        } finally {
            connection.close()
        }
    }
}
