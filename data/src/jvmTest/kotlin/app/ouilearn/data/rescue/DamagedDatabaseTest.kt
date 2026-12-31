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
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Level
import app.ouilearn.core.notes.LearnerNotes
import app.ouilearn.core.notes.NoteMerge
import app.ouilearn.core.srs.CardState
import app.ouilearn.data.DeckInstaller
import app.ouilearn.data.DeckRepository
import app.ouilearn.data.Settings
import app.ouilearn.data.db.CardEntity
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.Flag
import app.ouilearn.data.db.FreeNoteEntity
import app.ouilearn.data.db.NoteVersionEntity
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.db.finishLog
import app.ouilearn.data.db.writeTransaction
import app.ouilearn.data.fileDatabase
import app.ouilearn.data.readNotes
import app.ouilearn.data.schedulerFor
import app.ouilearn.data.tempDir
import app.ouilearn.data.toEntity
import java.io.File
import java.io.RandomAccessFile
import kotlin.math.abs
import kotlin.random.Random
import kotlinx.coroutines.runBlocking
import org.junit.AfterClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test

private const val PAGE = 4096
private const val KEYS = "sqlite_autoindex_cards_1"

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
            table.name to database.read(table) { row, _, _ -> found += plain(row) }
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
        Pages(whole.path).use { pages ->
            val database = DamagedDatabase(pages)
            for (name in listOf("state", "due", "introducedAt")) {
                var entries = 0
                assertTrue(name, database.index("index_cards_$name") { _, _ -> entries++ })
                assertEquals(name, truth.rows.getValue("cards").size, entries)
            }
        }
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
        for (table in Tables.all) {
            val keys = onFile(whole) {
                prepare("SELECT cid, pk FROM pragma_table_info('${table.name}') WHERE pk > 0 ORDER BY cid").use { rows -> buildList { while (rows.step()) add(rows.getInt(0) to rows.getInt(1)) } }
            }
            assertEquals(table.name, List(table.keys) { it to it + 1 }, keys)
        }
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
                // A row there is only the number of a day, so a page of one that lands on another looks right.
                if (kind == "copy" && table in OF_DAYS) continue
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

    private fun rootOf(name: String, file: File = whole): Int = onFile(file) { prepare("SELECT rootpage FROM sqlite_master WHERE name = '$name'").use { it.step(); it.getInt(0) } }

    /** The leaves of the index [name] in the file, which has it in the same place as [older]. */
    private fun indexPages(name: String, file: File = whole): List<Int> = Pages(file.path).use { pages ->
        fun below(number: Int): List<Int> {
            val page = pages[number]!!
            if (page.u8(0) == Pages.LEAF_INDEX) return listOf(number)
            return (0 until page.u16(3)).map { page.i32(page.u16(12 + 2 * it)) }.flatMap(::below) + below(page.i32(8))
        }
        below(Trees(pages).run { table(1) { true }.leaves.flatMap { rows(it) } }.map { Tables.schema.read(it!!)!! }.single { it.isIndex && it.name == name }.root)
    }

    private fun ByteArray.takeFrom(old: ByteArray, pages: List<Int>): Int {
        val changed = pages.filter { page -> page * PAGE <= old.size && (0 until PAGE).any { this[(page - 1) * PAGE + it] != old[(page - 1) * PAGE + it] } }
        for (page in changed) page(page) { old[(page - 1) * PAGE + it] }
        return changed.size
    }

    private suspend fun rescuedCards(file: File, check: (Rescued) -> Unit): Map<Pair<String, Direction>, CardEntity> {
        val target = fileDatabase(File(tempDir(), "new.db"))
        try {
            progress(file) { found ->
                check(found.account)
                runBlocking { found.writeTo(target) }
            }
            return target.cards().all().associateBy { it.entryId to it.direction }
        } finally {
            target.close()
        }
    }

    /** A drive can leave a page as it was days ago. The answers since and the indexes then say where the cards are now. */
    @Test
    fun cardsOnAnOutdatedPageCatchUp() = runBlocking<Unit> {
        val old = older.readBytes()
        val now = truth.rows.getValue("cards").values.map { it as CardEntity }.filter { it.state != CardState.New }
        val cards = rescuedCards(copy { assertTrue(it.takeFrom(old, truth.leaves.getValue("cards")) > 5) }) {
            assertTrue(it.latestLost)
            assertTrue(it.words.isWhole)
        }
        for (card in now) {
            val again = cards.getValue(card.entryId to card.direction)
            assertEquals(card.copy(stability = 0.0, difficulty = 0.0), again.copy(stability = 0.0, difficulty = 0.0))
            assertEquals("$card $again", card.stability, again.stability, card.stability * 0.05)
        }
        // With the index outdated instead, there are no answers since, and the cards are right as they are.
        val kept = rescuedCards(copy { assertTrue(it.takeFrom(old, indexPages("index_cards_due") + indexPages("index_cards_state")) > 5) }) { assertTrue(it.latestLost) }
        for (card in now) assertEquals(card, kept[card.entryId to card.direction])
    }

    /** With the indexes from the same day as the row, only the answers tell that a word was started since. */
    @Test
    fun cardsCatchUpWithTheirIndexesOutdatedToo() = runBlocking<Unit> {
        val old = older.readBytes()
        val outdated = truth.leaves.getValue("cards") + listOf("due", "state", "introducedAt").flatMap { indexPages("index_cards_$it") }
        val cards = rescuedCards(copy { assertTrue(it.takeFrom(old, outdated) > 10) }) {
            assertTrue(it.latestLost)
            assertTrue(it.words.isWhole)
        }
        for (card in truth.rows.getValue("cards").values.map { it as CardEntity }.filter { it.reps > 0 }) {
            val again = cards.getValue(card.entryId to card.direction)
            assertEquals("$card $again", listOf(card.state, card.lastReview, card.reps, card.lapses), listOf(again.state, again.lastReview, again.reps, again.lapses))
            // The answers have the interval, and not the hour at which a day of study begins.
            assertTrue("$card $again", abs(again.due - card.due) <= 86_400_000L)
        }
    }

    /** Gives the rows of the cards in [file] new numbers, as restoring a backup does, and returns the cards. */
    private suspend fun restore(file: File, order: (List<CardEntity>) -> List<CardEntity> = { it }): List<CardEntity> {
        val db = fileDatabase(file)
        val before = db.cards().all()
        db.writeTransaction {
            db.cards().deleteAll()
            order(before.sortedBy { it.entryId }).chunked(500).forEach { db.cards().insertIfMissing(it) }
        }
        db.finishLog()
        db.close()
        return before
    }

    /** A restore gives SQLite's numbers to other cards. A page from before it then has words that are elsewhere, and not those that belong there. */
    @Test
    fun aPageFromBeforeARestoreCostsNoCard() = runBlocking<Unit> {
        val file = copy()
        val before = restore(file)
        val now = file.readBytes()
        val old = whole.readBytes()
        val studied = before.filter { it.reps > 0 }
        val untouched = before.filter { it.state == CardState.New && it.flag == Flag.None && it.priority == 0 }
        val ofKeys = indexPages(KEYS, file)
        val another = indexPages("index_cards_state", file).last()
        val ofCards = Truth(file.path).leaves.getValue("cards").filter { it * PAGE <= old.size }.take(12)
        val from = ofCards.map { it to old } +
            ofKeys.filter { it * PAGE <= old.size }.take(12).map { it to old } + (ofKeys.last() to now.copyOfRange((another - 1) * PAGE, another * PAGE))
        for ((page, source) in from) {
            val at = if (source.size == PAGE) 0 else (page - 1) * PAGE
            file.writeBytes(now.copyOf().also { bytes -> bytes.page(page) { source[at + it] } })
            val cards = rescuedCards(file) { assertTrue(it.words.isWhole || page !in ofCards && it.words.lost == 0) }
            for (card in studied) {
                val again = cards[card.entryId to card.direction]
                assertEquals("page $page: $card", listOf(card.state, card.due, card.lastReview, card.reps), again?.let { listOf(it.state, it.due, it.lastReview, it.reps) })
            }
            // Where the index of the keys has a page from before, a new word can get the state of another. It loses nothing by that.
            if (page in ofCards) for (card in untouched) assertEquals("page $page: $card", null, cards[card.entryId to card.direction]?.takeIf { it.state != CardState.New })
        }
    }

    /** The index of the keys can be damaged as well. Which word a number is for by now isn't known then, and no card may be matched by it. */
    @Test
    fun aWordKeepsItsOwnProgressWithoutTheIndexOfTheKeys() = runBlocking<Unit> {
        val file = copy()
        val before = restore(file)
        val now = file.readBytes()
        val ofCards = Truth(file.path).leaves.getValue("cards")
        for ((what, gone) in mapOf("root" to listOf(rootOf(KEYS, file)), "half" to indexPages(KEYS, file).filterIndexed { n, _ -> n % 2 == 0 })) {
            for (outdated in listOf(ofCards, ofCards.filterIndexed { n, _ -> n % 2 == 0 })) assertOwnProgress(what, file, now, before, whole, outdated, gone)
        }
    }

    /** The first page has the lowest numbers before a restore and after it, so all its rows stand where they belong. Only the words that have those numbers now show that they are from before it. */
    @Test
    fun theFirstPageFromBeforeARestoreCatchesUpWithoutTheIndexOfTheKeys() = runBlocking<Unit> {
        val file = copy()
        val db = fileDatabase(file)
        db.addWords(5000)
        db.finishLog()
        db.close()
        val before = restore(file) { it.shuffled(Random(9)) }
        val now = file.readBytes()
        val ofKeys = indexPages(KEYS, file)
        val first = Truth(file.path).leaves.getValue("cards").take(1)
        for (every in listOf(2, 10)) assertOwnProgress("one in $every", file, now, before, older, first, ofKeys.filterIndexed { n, _ -> n % every != 0 })
    }

    /** The learner's own cards can fill pages of their own. If words of the decks have their numbers now, those pages are from before a restore. */
    @Test
    fun pagesOfTheLearnersOwnCardsCanShowARestoreToo() = runBlocking<Unit> {
        val file = copy()
        val db = fileDatabase(file)
        val own = List(300) { "${DeckRepository.CUSTOM_PREFIX}more-$it" }
        db.entries().upsert(own.map { Entry(it, EntryType.Word, Level.A1, "mon mot", listOf("my word")).toEntity(DeckRepository.CUSTOM_DECK, custom = true, learner.start) })
        db.cards().insertIfMissing(own.flatMap(DeckInstaller::newCards))
        db.addWords(5000)
        mark(db)
        db.finishLog()
        db.close()
        restore(file)
        val old = File(tempDir(), "old.db").apply { writeBytes(file.readBytes()) }
        val before = restore(file) { it.shuffled(Random(9)) }
        val then = Truth(old.path)
        val others = then.rows.getValue("cards").filterValues { !Tables.isOwn((it as CardEntity).entryId) }.keys.mapTo(HashSet()) { then.pageOf.getValue("cards").getValue(it) }
        val ofOwn = then.leaves.getValue("cards").filter { it !in others }.intersect(Truth(file.path).leaves.getValue("cards").toSet()).toList()
        assertTrue(ofOwn.size > 2)
        assertOwnProgress("own", file, file.readBytes(), before, old, ofOwn, indexPages(KEYS, file).filterIndexed { n, _ -> n % 2 != 0 })
    }

    /** Rescues [file] as it is [now], with the [outdated] pages from [old] and without those that are [gone], and compares the cards with those [before] the damage. */
    private suspend fun assertOwnProgress(what: String, file: File, now: ByteArray, before: List<CardEntity>, old: File, outdated: List<Int>, gone: List<Int>) {
        val bytes = now.copyOf()
        assertTrue(what, bytes.takeFrom(old.readBytes(), outdated) >= minOf(outdated.size, 6))
        for (page in gone) bytes.page(page) { 0 }
        file.writeBytes(bytes)
        val cards = rescuedCards(file) { assertTrue(what, it.latestLost && it.words.unsure) }
        for (card in before.filter { it.reps > 0 }) {
            val again = cards[card.entryId to card.direction]
            assertEquals("$what: $card", listOf(card.state, card.lastReview, card.reps), again?.let { listOf(it.state, it.lastReview, it.reps) })
            assertTrue("$what: $card $again", abs(again!!.due - card.due) <= 86_400_000L)
        }
        val untouched = before.filter { it.state == CardState.New && it.flag == Flag.None && it.priority == 0 }
        for (card in untouched) assertEquals("$what: $card", null, cards[card.entryId to card.direction]?.takeIf { it.state != CardState.New })
    }

    /** Marks have no answers to show them. Rows that grow move to the page beside theirs, and without a restore they keep their numbers. */
    @Test
    fun marksAreKeptWithoutTheIndexOfTheKeys() = assertMarksKept { listOf(rootOf(KEYS, it)) }

    /** A card the learner makes gets the number of the last one, once that is deleted. No restore was needed for that. */
    @Test
    fun marksAreKeptWhereCardsOfTheLearnersOwnWereReplaced() = assertMarksKept(change = { db ->
        val own = db.entries().allIds().filter(Tables::isOwn)
        db.cards().deleteFor(own)
        db.cards().insertIfMissing(own.flatMap { DeckInstaller.newCards("${DeckRepository.CUSTOM_PREFIX}new-$it") })
    }) { indexPages(KEYS, it).dropLast(1) }

    /** Marks a third of the words of the decks that are still new, and returns their cards. */
    private suspend fun mark(db: OuiDatabase): List<CardEntity> {
        val at = learner.start + DAYS * 86_400_000L
        val marked = db.cards().all().filter { it.state == CardState.New && it.flag == Flag.None && !Tables.isOwn(it.entryId) }.filterIndexed { n, _ -> n % 3 == 0 }.map {
            it.copy(state = CardState.Review, stability = 180.0, difficulty = 2.0, due = at + 180 * 86_400_000L, lastReview = at, flag = Flag.Mastered)
        }
        marked.chunked(500).forEach { db.cards().upsertAll(it) }
        return marked
    }

    /** Marks words, makes the [change], and then loses the pages [gone] while all those of the cards are from before. */
    private fun assertMarksKept(change: suspend (OuiDatabase) -> Unit = {}, gone: (File) -> List<Int>) = runBlocking<Unit> {
        val file = copy()
        val db = fileDatabase(file)
        val marked = mark(db)
        change(db)
        db.finishLog()
        db.close()
        val damaged = file.readBytes()
        assertTrue(damaged.takeFrom(whole.readBytes(), Truth(file.path).leaves.getValue("cards")) > 5)
        for (page in gone(file)) damaged.page(page) { 0 }
        file.writeBytes(damaged)
        val cards = rescuedCards(file) { assertTrue(it.latestLost) }
        assertEquals(emptyList<CardEntity>(), marked.filter { cards[it.entryId to it.direction]?.state != CardState.Review })
    }

    /** The way to the last answers and the indexes that name them can be outdated together. The answers are still in the file. */
    @Test
    fun theLastAnswersAreFoundWithTheirIndexesOutdatedToo() {
        val indexes = listOf("index_reviews_reviewedAt", "index_reviews_entryId")
        val outdated = (indexes + "reviews").map { rootOf(it) } + indexes.flatMap { indexPages(it) }
        val file = copy { assertTrue(it.takeFrom(older.readBytes(), outdated) > 3) }
        val found = Pages(file.path).use { pages -> DamagedDatabase(pages).rows(Tables.reviews).toSet() }
        assertEquals(truth.rows.getValue("reviews").values.toSet(), found)
    }

    /** A reset leaves the answers of a word, which mustn't bring its card back. */
    @Test
    fun aWordThatWasResetStaysNew() = runBlocking<Unit> {
        val before = Truth(older.path).rows.getValue("cards")
        val (id, card) = truth.rows.getValue("cards").mapValues { it.value as CardEntity }.entries.first { (id, card) ->
            val then = before[id] as? CardEntity
            then != null && then.state != CardState.New && (card.lastReview ?: 0) > (then.lastReview ?: 0)
        }
        val file = copy()
        val db = fileDatabase(file)
        db.cards().upsertAll(listOf(CardEntity(card.entryId, card.direction)))
        db.finishLog()
        db.close()
        val old = older.readBytes()
        val bytes = file.readBytes()
        file.writeBytes(bytes.copyOf().also { assertEquals(1, it.takeFrom(old, listOf(truth.pageOf.getValue("cards").getValue(id)))) })
        assertNull(rescuedCards(file) { assertTrue(it.latestLost) }[card.entryId to card.direction])
        // Nor one on a page that is up to date, as the other cards on it show, with another page outdated.
        val pages = truth.pageOf.getValue("cards")
        val elsewhere = truth.leaves.getValue("cards").first { it != pages.getValue(id) && bytes.copyOf().takeFrom(old, listOf(it)) == 1 }
        val studiedSince = truth.rows.getValue("cards").any { (other, it) -> other != id && pages[other] == pages[id] && (it as CardEntity).lastReview.let { at -> at != null && at > (card.introducedAt ?: 0) } }
        assertTrue(studiedSince)
        file.writeBytes(bytes.also { it.takeFrom(old, listOf(elsewhere)) })
        assertNull(rescuedCards(file) { assertTrue(it.latestLost) }[card.entryId to card.direction])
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

        private val OF_DAYS = setOf("routine_days", "goal_days", "rest_days")

        /** The tables that are read, with how many columns each has. */
        private val COLUMNS = mapOf(
            "entries" to 14, "cards" to 13, "reviews" to 8, "notes" to 3, "lesson_records" to 7, "lesson_marks" to 3, "gender_missed" to 2,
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
