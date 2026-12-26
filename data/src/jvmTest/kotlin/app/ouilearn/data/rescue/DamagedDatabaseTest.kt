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

package app.ouilearn.data.rescue

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import app.ouilearn.core.notes.LearnerNotes
import app.ouilearn.core.notes.NoteMerge
import app.ouilearn.core.srs.CardState
import app.ouilearn.data.Settings
import app.ouilearn.data.db.CardEntity
import app.ouilearn.data.db.FreeNoteEntity
import app.ouilearn.data.db.NoteVersionEntity
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.db.finishLog
import app.ouilearn.data.fileDatabase
import app.ouilearn.data.readNotes
import app.ouilearn.data.schedulerFor
import app.ouilearn.data.tempDir
import java.io.File
import java.io.RandomAccessFile
import kotlin.math.abs
import kotlin.random.Random
import kotlinx.coroutines.runBlocking
import org.junit.AfterClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test

private const val PAGE = 4096

/** What is read of a damaged database, compared with the whole one it was made from. */
class DamagedDatabaseTest {
    /** Every row of the whole file, by its table and SQLite's number for it, and the page each is on. */
    private class Truth(path: String) {
        val rows = HashMap<String, Map<Long, Any>>()
        val pageOf = HashMap<String, Map<Long, Int>>()
        val pages: Int

        /** The first of the rows' pages of each table, and the page above them. */
        val leaves = HashMap<String, List<Int>>()
        val roots = HashMap<String, Int>()

        init {
            Pages(path).use { file ->
                pages = file.count
                val trees = Trees(file)
                val places = trees.table(1) { true }.leaves.flatMap { trees.rows(it) }.map { Tables.schema.read(it!!)!! }
                for (table in Tables.all) {
                    roots[table.name] = places.first { !it.isIndex && it.name == table.name }.root
                    val all = trees.table(roots.getValue(table.name)) { true }.leaves
                    val found = all.flatMap { page -> trees.rows(page).map { page to it!! } }
                    leaves[table.name] = all
                    rows[table.name] = found.associate { (_, row) -> row.id to plain(table.read(row)!!) }
                    pageOf[table.name] = found.associate { (page, row) -> row.id to page }
                }
            }
        }
    }

    private class Reading(val rows: Map<String, List<Any>>, val reaches: Map<String, Reach>, val logCut: Boolean)

    private fun read(file: File): Reading = Pages(file.path).use { pages ->
        val database = DamagedDatabase(pages)
        val rows = HashMap<String, List<Any>>()
        val reaches = Tables.all.associate { table ->
            val found = ArrayList<Any>()
            rows[table.name] = found
            table.name to database.read(table) { found += plain(it) }
        }
        Reading(rows, reaches, pages.logCut)
    }

    private fun copy(change: (ByteArray) -> Unit = {}): File = File(tempDir(), "damaged.db").apply { writeBytes(whole.readBytes().also(change)) }

    private fun ByteArray.page(number: Int, fill: (Int) -> Byte) = (0 until PAGE).forEach { this[(number - 1) * PAGE + it] = fill(it) }

    private fun assertSame(what: String, wanted: Map<String, Map<Long, Any>>, found: Reading, except: Set<String> = emptySet()) {
        for ((table, rows) in wanted) if (table !in except) {
            assertEquals("$what: $table", rows.values.toSet(), found.rows.getValue(table).toSet())
            assertEquals("$what: $table", rows.size, found.rows.getValue(table).size)
        }
    }

    @Test
    fun aWholeFileIsReadLikeSqliteReadsIt() = runBlocking<Unit> {
        val found = read(whole)
        assertTrue(found.reaches.values.all { it.isWhole })
        assertSame("whole", truth.rows, found)
        val db = fileDatabase(copy())
        try {
            fun assertRows(table: Table<*>, rows: List<Any>) {
                assertTrue(table.name, rows.isNotEmpty())
                assertEquals(table.name, rows.toSet(), found.rows.getValue(table.name).toSet())
            }
            assertRows(Tables.cards, db.cards().all())
            assertRows(Tables.reviews, db.reviews().all())
            assertRows(Tables.notes, db.notes().all())
            assertRows(Tables.freeNotes, db.freeNotes().all())
            assertRows(Tables.noteLinks, db.freeNotes().links())
            assertRows(Tables.noteWords, db.freeNotes().words())
            assertRows(Tables.noteVersions, db.freeNotes().versions())
            assertRows(Tables.deletedNotes, db.freeNotes().deleted())
            assertRows(Tables.lessonRecords, db.progress().lessonRecords())
            assertRows(Tables.lessonMarks, db.progress().lessonMarks())
            assertRows(Tables.genderMissed, db.progress().genderMissed())
            assertRows(Tables.readingsDone, db.progress().readingsDone())
            assertRows(Tables.activityCounts, db.progress().activityCounts())
            assertEquals(db.entries().allIds().toSet(), found.rows.getValue("entries").map { (it as List<*>).first() }.toSet())
        } finally {
            db.close()
        }
    }

    /** A new column or table fails here until [Tables] reads it: a rescue would leave it behind without a word. */
    @Test
    fun everyColumnIsKnown() {
        val columns = onFile(whole) {
            prepare("SELECT t.name, count(*) FROM sqlite_master t, pragma_table_info(t.name) WHERE t.type = 'table' AND t.name NOT LIKE 'sqlite_%' GROUP BY 1").use { rows ->
                buildMap { while (rows.step()) put(rows.getText(0), rows.getInt(1)) }
            }
        }
        // The topics come with the decks.
        assertEquals(COLUMNS.keys, Tables.all.map { it.name }.toSet())
        assertEquals(COLUMNS, columns - setOf("topics", "entry_topics", "room_master_table", "android_metadata"))
    }

    /** SQLite can read nothing at all without it. */
    @Test
    fun theFirstPageIsNotNeeded() {
        for ((what, bytes) in listOf("zeros" to { _: Int -> 0.toByte() }, "noise" to { n: Int -> (n * 31 + 7).toByte() })) {
            assertSame(what, truth.rows, read(copy { it.page(1, bytes) }))
        }
    }

    /** Damage of every size and kind. No row is made up, those on sound pages are all there, and what is missing is counted. */
    @Test
    fun damageCostsOnlyTheRowsItCovers() {
        var tried = 0
        for (seed in 0 until 25) for (kind in listOf("zeros", "noise", "sector", "copy", "stretch", "scattered", "cut")) {
            val random = Random(seed)
            val hit = HashSet<Int>()
            val file = copy { bytes ->
                fun page() = if (random.nextBoolean()) truth.leaves.values.random(random).random(random) else 1 + random.nextInt(truth.pages)
                fun damage(page: Int, fill: (Int) -> Byte) {
                    hit += page
                    bytes.page(page, fill)
                }
                when (kind) {
                    "zeros" -> damage(page()) { 0 }
                    "noise" -> random.nextBytes(PAGE).let { noise -> damage(page(), noise::get) }
                    "sector" -> {
                        val page = page().also { hit += it }
                        random.nextBytes(512).copyInto(bytes, (page - 1) * PAGE + 512 * random.nextInt(8))
                    }
                    "copy" -> bytes.copyOfRange(0, bytes.size).let { from -> (page() - 1).let { n -> damage(page()) { from[n * PAGE + it] } } }
                    "stretch" -> page().let { first -> for (page in first..minOf(first + 63, truth.pages)) damage(page) { 0 } }
                    "scattered" -> repeat(10) { random.nextBytes(PAGE).let { noise -> damage(page(), noise::get) } }
                }
            }
            if (kind == "cut") RandomAccessFile(file, "rw").use { it.setLength(random.nextLong(PAGE.toLong(), it.length())) }.also { hit += (file.length() / PAGE).toInt() + 1..truth.pages }
            val what = "$kind $seed, page ${hit.min()} of ${truth.pages}"
            val found = read(file)
            for (table in Tables.all.map { it.name }) {
                val rows = truth.rows.getValue(table)
                val reach = found.reaches.getValue(table)
                val read = found.rows.getValue(table)
                val distinct = read.toHashSet()
                // Of a page whose head is sound, a part can be damaged where only the text in it changes.
                if (kind != "sector" && kind != "cut") assertTrue("$what: $table has rows of its own, ${reach.cut}", (distinct - rows.values.toHashSet()).size <= reach.cut)
                if (!reach.unsure && kind != "sector") assertEquals("$what: $table", rows.size, read.size + reach.lost)
                val sound = rows.filterKeys { truth.pageOf.getValue(table).getValue(it) !in hit }.values
                // The small tables can't be told apart once what SQLite notes of them is gone as well.
                if (table in LARGE) assertTrue("$what: $table lacks rows of sound pages", sound.count { it !in distinct } <= reach.cut)
                tried++
            }
        }
        assertTrue(tried > 1000)
    }

    /** The page above the reviews is one from earlier. It is sound, and leaves out all that was added since. */
    @Test
    fun rowsBehindAnOutdatedPageAreFound() {
        val root = truth.roots.getValue("reviews")
        val old = older.readBytes()
        val file = copy { bytes -> bytes.page(root) { old[(root - 1) * PAGE + it] } }
        assertNotEquals(whole.readBytes().toList(), file.readBytes().toList())
        assertSame("outdated", truth.rows, read(file))
    }

    /** A restore or a reset leaves the pages of the old rows as free ones, with the rows still in them. */
    @Test
    fun rowsThatWereDeletedStayDeleted() {
        val file = copy()
        onFile(file) {
            execSQL("DELETE FROM reviews WHERE id > 1000")
            execSQL("DELETE FROM notes")
        }
        val left = Truth(file.path)
        RandomAccessFile(file, "rw").use { it.write(ByteArray(PAGE)) }
        assertSame("deleted", left.rows, read(file))
        // Nor with the page above the rows gone too.
        RandomAccessFile(file, "rw").use {
            it.seek((truth.roots.getValue("reviews") - 1L) * PAGE)
            it.write(ByteArray(PAGE))
        }
        assertSame("deleted", left.rows, read(file))
    }

    /** Android has a page here and there that says where the others belong. */
    @Test
    fun otherFormsOfTheFileAreRead() {
        for ((size, vacuum) in listOf(PAGE to 1, 1024 to 0, 16_384 to 2)) {
            val file = copy()
            onFile(file) {
                execSQL("PRAGMA page_size = $size")
                execSQL("PRAGMA auto_vacuum = $vacuum")
                execSQL("VACUUM")
            }
            assertSame("$size, $vacuum", truth.rows, read(file))
            RandomAccessFile(file, "rw").use { it.write(ByteArray(size)) }
            assertSame("$size, $vacuum without its first page", truth.rows, read(file))
        }
    }

    /** What SQLite makes of the same file and log is what counts, however the log ends. */
    @Test
    fun theLogIsFollowedAsFarAsItIsWhole() {
        val file = copy()
        val log = File(file.path + "-wal")
        val sizes = ArrayList<Int>()
        BundledSQLiteDriver().open(file.path).use { db ->
            db.execSQL("PRAGMA journal_mode = WAL")
            db.execSQL("PRAGMA wal_autocheckpoint = 0")
            for (n in 1..12) {
                db.execSQL("DELETE FROM reviews WHERE id % 100 = $n")
                sizes += log.length().toInt()
            }
            val bytes = log.readBytes()
            val tried = listOf(bytes, bytes.copyOf(sizes[5]), bytes.copyOf(sizes[5] + 5000), bytes.copyOf(sizes[7] - 10)) +
                listOf(10, 40, sizes[3] + 100, sizes[8] + 3000).map { at -> bytes.copyOf().also { it[at] = (it[at] + 1).toByte() } }
            val counts = tried.map { some ->
                val beside = File(tempDir(), "beside.db").also { file.copyTo(it) }
                File(beside.path + "-wal").writeBytes(some)
                val found = read(beside)
                val wanted = onFile(beside) { prepare("SELECT count(*) FROM reviews").use { it.step(); it.getLong(0) } }
                assertEquals(wanted, found.rows.getValue("reviews").size.toLong())
                assertTrue(found.reaches.getValue("reviews").isWhole)
                // Only a change that is there in part counts as one that may be missing.
                assertEquals(some.size == bytes.size && !some.contentEquals(bytes), found.logCut)
                wanted
            }
            assertTrue(counts.distinct().size > 4)
        }
    }

    private fun progress(file: File, use: (DamagedProgress) -> Unit) =
        Pages(file.path).use { use(DamagedProgress(it, schedulerFor(Settings()), learner.start + DAYS * 86_400_000L)) }

    /** A card's page is gone, and its reviews and the indexes say what was on it. */
    @Test
    fun lostCardsAreWorkedOutAgain() = runBlocking<Unit> {
        val studied = truth.rows.getValue("cards").filterValues { (it as CardEntity).reps > 2 }.keys.groupingBy { truth.pageOf.getValue("cards").getValue(it) }.eachCount()
        val page = studied.maxBy { it.value }.key
        val on = truth.rows.getValue("cards").filterKeys { truth.pageOf.getValue("cards").getValue(it) == page }.values.map { it as CardEntity }.filter { it.state != CardState.New }
        val target = fileDatabase(File(tempDir(), "new.db"))
        try {
            progress(copy { bytes -> bytes.page(page) { 0 } }) { found ->
                assertTrue(found.account.answers.isWhole && found.account.words.isWhole)
                assertTrue(found.account.marks.lost > 0)
                runBlocking { found.writeTo(target) }
            }
            for (card in on) {
                val again = target.cards().forEntry(card.entryId).single { it.direction == card.direction }
                assertEquals("$card", listOf(card.state, card.due, card.lastReview, card.introducedAt), listOf(again.state, again.due, again.lastReview, again.introducedAt))
                // Only the last hours of the study day can come out otherwise than they did then.
                assertTrue("$card $again", abs(again.stability - card.stability) <= card.stability * 0.3)
            }
        } finally {
            target.close()
        }
    }

    /** The first pages of a long text are better than none of it. */
    @Test
    fun aNoteKeepsWhatIsLeftOfItsText() = runBlocking<Unit> {
        // One more, with words that are in no other.
        val long = FreeNoteEntity("note-long", "Un long texte", (1..2000).joinToString(" ") { "mot$it" }, "Text", 5, 6)
        val file = copy()
        fileDatabase(file).let { db ->
            db.freeNotes().upsert(listOf(long))
            db.freeNotes().addVersions(listOf(NoteVersionEntity(long.id, 5)))
            db.finishLog()
            db.close()
        }
        val bytes = file.readBytes()
        val text = String(bytes, Charsets.ISO_8859_1)
        // A page in the middle, and the last, which has what comes after the text as well.
        for (word in listOf("mot900 ", "mot2000")) {
            file.writeBytes(bytes.copyOf().also { it.page(text.indexOf(word) / PAGE + 1) { 0 } })
            aNoteIsCut(file, long)
        }
    }

    private fun aNoteIsCut(file: File, long: FreeNoteEntity) {
        progress(file) { found ->
            assertEquals(1, found.account.cutNotes)
            assertTrue(found.account.notes.isWhole)
            val target = fileDatabase(File(tempDir(), "new.db"))
            runBlocking {
                found.writeTo(target)
                val left = target.freeNotes().all().single { it.id == long.id }
                assertTrue(left.text.length in 1000 until long.text.length && long.text.startsWith(left.text))
                assertEquals(long.title, left.title)
                // The whole text in a backup takes its place later, and doesn't become a second note.
                val here = target.readNotes(setOf(long.id))
                val backup = LearnerNotes(free = here.free.map { it.copy(text = long.text, versions = listOf(5)) })
                val merged = NoteMerge.merge(here, backup, madeAt = 2000, now = 3000)
                assertEquals(listOf(long.text), merged.free.map { it.text })
                assertEquals(listOf(0, 1, 0), listOf(merged.added, merged.changed, merged.doubled))
                target.close()
            }
        }
    }

    @Test
    fun aFileOfAnotherKindHoldsNothing() {
        for (bytes in listOf(ByteArray(0), ByteArray(100_000), Random(1).nextBytes(100_000), "not a database".toByteArray())) {
            val file = File(tempDir(), "other.db").apply { writeBytes(bytes) }
            progress(file) { assertTrue(it.account.isEmpty) }
        }
    }

    companion object {
        private const val DAYS = 40

        /** The tables that take many pages each, or have rows unlike all others. */
        private val LARGE = setOf("entries", "cards", "reviews", "notes", "free_notes", "note_links", "note_words", "lesson_records")

        /** The tables that are read, with how many columns each has. */
        private val COLUMNS = mapOf(
            "entries" to 13, "cards" to 13, "reviews" to 8, "notes" to 3, "lesson_records" to 6, "lesson_marks" to 3, "gender_missed" to 2,
            "readings_done" to 2, "readings_today" to 1, "routine_days" to 1, "activity_counts" to 2, "goal_days" to 1, "rest_days" to 1,
            "free_notes" to 6, "note_links" to 3, "note_words" to 3, "note_versions" to 2, "deleted_notes" to 2,
        )

        private lateinit var whole: File
        private lateinit var older: File
        private lateinit var truth: Truth
        private lateinit var learner: StudiedLearner

        /** Of an entry, all that is read of it. Two of those with the same are the same. */
        private fun plain(row: Any): Any = if (row is StoredEntry) listOf(row.id, row.deck, row.json) else row

        private fun <R> onFile(file: File, use: SQLiteConnection.() -> R): R = BundledSQLiteDriver().open(file.path).use { it.use() }

        @BeforeClass
        @JvmStatic
        fun study() = runBlocking {
            whole = File(tempDir(), OuiDatabase.NAME)
            older = File(tempDir(), "older.db")
            val db = fileDatabase(whole)
            db.addWords(1500)
            learner = StudiedLearner(db, DAYS, 120)
            learner.live { day ->
                if (day == DAYS - 5) {
                    db.finishLog()
                    whole.copyTo(older)
                }
            }
            db.finishLog()
            db.close()
            truth = Truth(whole.path)
        }

        @AfterClass
        @JvmStatic
        fun delete() {
            for (file in listOf(whole, older)) file.parentFile.deleteRecursively()
        }
    }
}
