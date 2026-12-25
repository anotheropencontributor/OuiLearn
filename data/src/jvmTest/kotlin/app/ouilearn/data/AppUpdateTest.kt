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

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteStatement
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import app.ouilearn.core.deck.DeckParser
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.Region
import app.ouilearn.core.srs.CardState
import app.ouilearn.core.srs.Rating
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.OuiDatabase
import java.io.File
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
        assertTrue(after.card("tp-copain-copine")[1] != CardState.New.name)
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

    /** Copied once, by 2.0.0 itself, so the update has nothing left to copy. */
    private fun sameCardsAndNotes(before: Tables, after: Tables) {
        for (id in splitTo) assertEquals(id, before.card(id), after.card(id))
        for (table in listOf("free_notes", "note_words", "notes")) assertEquals(table, before.table(table), after.table(table))
    }

    private fun update(version: String, more: (before: Tables, after: Tables) -> Unit) = runBlocking {
        val folder = tempDir()
        val file = File(folder, OuiDatabase.NAME)
        open(file) {
            val saved = checkNotNull(AppUpdateTest::class.java.getResource("/updates/$version.sql")).readText()
            saved.lineSequence().filter { it.isNotBlank() }.forEach { execSQL(it) }
        }
        val before = read(file)
        val settings = testSettingsStore()
        SettingsRepository(settings).update { it.copy(onboarded = true, region = Region.France, deckVersions = decks.getValue(version)) }
        val errors = mutableListOf<String>()
        suspend fun start(use: suspend (AppData) -> Unit = {}) {
            val app = AppData(
                fileDatabase(file), settings, SourceAssets(), PathFiles, "test",
                store = { name -> FileKeyValueStore(File(folder, "$name.json").path) }, log = { message, _ -> errors += message },
            )
            app.start().join()
            assertTrue(app.deckReady.value)
            use(app)
            app.finish()
            app.database.close()
        }

        start()
        val after = read(file)
        assertEquals(emptyList<String>(), errors)
        // Every card as it was, and everything the learner answered and wrote.
        assertEquals(emptySet<Any>(), before.table("cards").filter { it[0] !in splitTo }.toSet() - after.table("cards").toSet())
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
        assertEquals(before.table("entries").single { it[0] == own }, after.table("entries").single { it[0] == own })
        val says = after.table("entries").associate { row -> row[0] to row.single { it?.startsWith("{") == true } }
        for (id in before.table("entries").map { it.first()!! } - own) assertEquals(id, DeckParser.encodeEntry(today.getValue(id)), says[id])
        more(before, after)

        // Another start changes nothing, and the learner goes on from where they were.
        start()
        assertEquals(after.table("cards").toSet(), read(file).table("cards").toSet())
        assertEquals(after.table("entries").toSet(), read(file).table("entries").toSet())
        start { app ->
            val card = app.database.cards().forEntry("etre-tanne").single { it.direction == Direction.Recognition }
            val (next, _) = app.study.grade(card, Rating.Good, app.settings.current(), 2_000, now = card.due)
            assertEquals(card.reps + 1, next.reps)
            assertTrue(next.due > card.due)
        }
    }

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
