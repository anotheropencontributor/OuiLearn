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

import app.ouilearn.core.lessons.Lessons
import app.ouilearn.core.notes.FREE_NOTE_PREFIX
import app.ouilearn.core.notes.NoteKind
import app.ouilearn.core.srs.CardState
import app.ouilearn.data.ActivityProgress
import app.ouilearn.data.DeckRepository
import app.ouilearn.data.LessonProgress
import app.ouilearn.data.db.ActivityCountEntity
import app.ouilearn.data.db.CardEntity
import app.ouilearn.data.db.DeletedNoteEntity
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.Flag
import app.ouilearn.data.db.FreeNoteEntity
import app.ouilearn.data.db.GenderMissEntity
import app.ouilearn.data.db.GoalDayEntity
import app.ouilearn.data.db.LessonMarkEntity
import app.ouilearn.data.db.LessonRecordEntity
import app.ouilearn.data.db.NoteEntity
import app.ouilearn.data.db.NoteLinkEntity
import app.ouilearn.data.db.NoteVersionEntity
import app.ouilearn.data.db.NoteWordEntity
import app.ouilearn.data.db.ReadingDoneEntity
import app.ouilearn.data.db.ReadingTodayEntity
import app.ouilearn.data.db.RestDayEntity
import app.ouilearn.data.db.ReviewEntity
import app.ouilearn.data.db.RoutineDayEntity
import app.ouilearn.data.toBackup
import app.ouilearn.data.toEntityOrNull

/**
 * A table with progress in it, and how to [read] one of its rows: null for a row that can't be one of its
 * own. That finds damaged rows, and it tells which table a page belongs to when the page above it is gone.
 * The columns are in the order of the entity, in which every version so far has written them, with the [keys]
 * columns of the table's key first. In a table that is [numbered], the key is SQLite's own number for the row, and
 * has no index. Of a table that is [byKey], a missing row has to be named by its key, which only the key's own
 * index holds. The learner's own [texts] are kept also where a part of them is damaged.
 */
internal class Table<out T : Any>(
    val name: String,
    val keys: Int = 1,
    val numbered: Boolean = false,
    val byKey: Boolean = false,
    val texts: List<Int> = emptyList(),
    val read: (Row) -> T?,
)

/**
 * A row of the words' table, which came with [deck]. The [json] is there for a card of the learner's own: the decks
 * bring back the others. One that [has a place][hasPlace] was written since database version 8, which 2.3.0 brought.
 */
internal class StoredEntry(val id: String, val deck: String, val json: String?, val hasPlace: Boolean)

internal object Tables {
    val entries = Table("entries", byKey = true) { row ->
        val id = row.id(0)
        val custom = row.flag(11)
        // Database version 8 added a last column, and SQLite leaves the rows written before it as they were.
        if (row.size !in 13..14 || id == null || custom == null || row.isCut && custom) null else {
            val json = if (custom) row.whole(10) else null
            if (custom && json == null) null else StoredEntry(id, row.text(1).orEmpty(), json, hasPlace = row.size == 14)
        }
    }

    val cards = Table("cards", keys = 2, byKey = true) { row ->
        val direction = named<Direction>(row.text(1))
        val state = named<CardState>(row.text(2))
        val flag = named<Flag>(row.text(10))
        val id = row.id(0)
        if (row.size != 13 || row.isCut || id == null || direction == null || state == null || flag == null) return@Table null
        val card = CardEntity(
            entryId = id,
            direction = direction,
            state = state,
            step = row.int(3) ?: return@Table null,
            stability = row.double(4) ?: return@Table null,
            difficulty = row.double(5) ?: return@Table null,
            // A date that can't be right would keep the card away for good. Due at once, it is at worst asked too soon.
            due = row.long(6)?.let { it.takeIf(::isTime) ?: 0 } ?: return@Table null,
            lastReview = row.long(7)?.takeIf(::isTime),
            reps = row.int(8) ?: return@Table null,
            lapses = row.int(9) ?: return@Table null,
            flag = flag,
            introducedAt = row.long(11)?.takeIf(::isTime),
            priority = row.int(12) ?: return@Table null,
        )
        card.toBackup().toEntityOrNull()
    }

    val reviews = Table("reviews", numbered = true) { row ->
        val id = row.id(1)
        val direction = named<Direction>(row.text(2))
        val at = row.long(3)
        val rating = row.long(4)
        val before = named<CardState>(row.text(5))
        if (row.size != 8 || row.isCut || row.id < 1 || id == null || direction == null || at == null || !isTime(at) || rating == null || before == null) return@Table null
        val review = ReviewEntity(
            entryId = id,
            direction = direction,
            reviewedAt = at,
            rating = rating.coerceIn(1, 4).toInt(),
            stateBefore = before,
            intervalMinutes = row.long(6) ?: return@Table null,
            durationMs = row.long(7) ?: return@Table null,
        )
        review.toBackup().toEntityOrNull()?.copy(id = row.id)
    }

    // Of a long text, the pages that can be read are better than nothing.
    val notes = Table("notes", texts = listOf(1)) { row ->
        val id = row.id(0)?.takeIf { !it.startsWith(FREE_NOTE_PREFIX) }
        val text = row.text(1)
        if (row.size != 3 || id == null || text == null) null else NoteEntity(id, readable(text), row.time(2) ?: 0L)
    }

    val freeNotes = Table("free_notes", texts = listOf(1, 2)) { row ->
        val id = row.id(0)?.takeIf { it.startsWith(FREE_NOTE_PREFIX) }
        val title = row.text(1)
        val text = row.text(2)
        // Damage at the end of the text can take what comes after it too. A note of no kind would show nowhere.
        val kind = row.id(3) ?: NoteKind.Written.name.takeIf { row.isCut || row.isGarbled(2) }
        if (row.size != 6 || id == null || title == null || text == null || kind == null) null else {
            FreeNoteEntity(id, readable(title), readable(text), kind, row.time(4) ?: row.time(5) ?: 0L, row.time(5) ?: row.time(4) ?: 0L)
        }
    }

    val noteLinks = Table("note_links", keys = 3) { row ->
        val note = row.id(0)?.takeIf { it.startsWith(FREE_NOTE_PREFIX) }
        val kind = row.id(1)
        val target = row.id(2)
        if (row.size != 3 || row.isCut || note == null || kind == null || target == null) null else NoteLinkEntity(note, kind, target)
    }

    val noteWords = Table("note_words", keys = 2) { row ->
        val note = row.id(0)?.takeIf { it.startsWith(FREE_NOTE_PREFIX) }
        val word = row.id(1)
        val at = row.time(2)
        if (row.size != 3 || row.isCut || note == null || word == null || at == null) null else NoteWordEntity(note, word, at)
    }

    // This table and the next two, and the counts, have rows of one form. What is in them tells them apart.
    val noteVersions = Table("note_versions", keys = 2) { row ->
        val note = row.id(0)?.takeIf { it !in ActivityProgress.COUNTS }
        val at = row.time(1)?.takeIf { it == 0L || it > MOST_PLACES }
        if (row.size != 2 || row.isCut || note == null || at == null) null else NoteVersionEntity(note, at)
    }

    val deletedNotes = Table("deleted_notes") { row ->
        val note = row.id(0)?.takeIf { it !in ActivityProgress.COUNTS }
        val at = row.time(1)?.takeIf { it == 0L || it > MOST_PLACES }
        if (row.size != 2 || row.isCut || note == null || at == null) null else DeletedNoteEntity(note, at)
    }

    val lessonRecords = Table("lesson_records") { row ->
        val id = row.id(0)?.takeIf(LessonProgress::validId)
        val correct = row.int(1)
        val total = row.int(2)
        val runs = row.int(3)
        val last = row.long(4)
        if (row.size !in 5..7 || row.isCut || id == null || correct == null || total == null || total < 1 || correct !in 0..total || runs == null || last == null) null else {
            LessonRecordEntity(id, correct, total, runs.coerceAtLeast(1), last.takeIf(::isTime) ?: 0, row.time(5), row.int(6)?.takeIf { it in 1..Lessons.MOST_POINTS })
        }
    }

    val lessonMarks = Table("lesson_marks") { row ->
        val id = row.id(0)?.takeIf(LessonProgress::validId)
        val done = row.flag(1)
        if (row.size !in 2..3 || row.isCut || id == null || done == null) null else LessonMarkEntity(id, done, row.time(2))
    }

    val genderMissed = Table("gender_missed") { row ->
        val id = row.id(0)?.takeIf { it !in ActivityProgress.COUNTS }
        val seq = row.long(1)?.takeIf { it in 0..MOST_PLACES }
        if (row.size != 2 || row.isCut || id == null || seq == null) null else GenderMissEntity(id, seq)
    }

    val readingsDone = Table("readings_done") { row ->
        val id = row.id(0)
        if (row.size !in 1..2 || row.isCut || id == null || !row.isNull(1) && row.long(1) == null) null else ReadingDoneEntity(id, row.time(1))
    }

    val readingsToday = Table("readings_today") { row ->
        val id = row.id(0)
        if (row.size != 1 || row.isCut || id == null) null else ReadingTodayEntity(id)
    }

    val activityCounts = Table("activity_counts") { row ->
        val name = row.id(0)?.takeIf { it in ActivityProgress.COUNTS || it.startsWith(ActivityProgress.DAY_PREFIX) }
        val value = row.long(1)
        if (row.size != 2 || row.isCut || name == null || value == null) null else ActivityCountEntity(name, value)
    }

    val routineDays = Table("routine_days", numbered = true) { row -> row.day()?.let(::RoutineDayEntity) }
    val goalDays = Table("goal_days", numbered = true) { row -> row.day()?.let(::GoalDayEntity) }
    val restDays = Table("rest_days", numbered = true) { row -> row.day()?.let(::RestDayEntity) }

    val all: List<Table<Any>> = listOf(
        entries, cards, reviews, notes, freeNotes, noteLinks, noteWords, noteVersions, deletedNotes, lessonRecords, lessonMarks,
        genderMissed, readingsDone, readingsToday, activityCounts, routineDays, goalDays, restDays,
    )

    /** Where SQLite keeps what tables and indexes there are, and where each begins. */
    val schema = Table("sqlite_master") { row ->
        val kind = row.text(0)
        val name = row.text(1)
        val table = row.text(2)
        val root = row.int(3)
        if (row.size != 5 || kind == null || name == null || table == null || root == null || kind !in SCHEMA_KINDS) null else Place(kind == "index", name, table, root)
    }

    private const val MOST_ID = 300

    /** The list of missed words is a few hundred long, and [GenderMissEntity.seq] is a place in it. */
    private const val MOST_PLACES = 100_000L
    private val SCHEMA_KINDS = setOf("table", "index", "view", "trigger")

    /** The year 2200. A card is due at most a hundred years on. */
    private const val LATEST = 7_258_118_400_000L
    private const val LAST_DAY = 84_006L

    fun isTime(at: Long) = at in 0..LATEST

    private inline fun <reified E : Enum<E>> named(name: String?): E? = enumValues<E>().firstOrNull { it.name == name }

    /** A text that is whole. Bytes that are no letters come out as this mark. */
    private fun Row.whole(column: Int): String? = text(column)?.takeIf { '\uFFFD' !in it }

    private fun Row.id(column: Int): String? = whole(column)?.takeIf { it.isNotBlank() && it.length <= MOST_ID && it.none { c -> c < ' ' } }

    private fun Row.int(column: Int): Int? = long(column)?.takeIf { it in Int.MIN_VALUE..Int.MAX_VALUE }?.toInt()

    private fun Row.flag(column: Int): Boolean? = when (long(column)) {
        0L -> false
        1L -> true
        else -> null
    }

    private fun Row.time(column: Int): Long? = long(column)?.takeIf(::isTime)

    /** The day is the row's own number, and nothing else is in the row. */
    private fun Row.day(): Long? = id.takeIf { size == 1 && isNull(0) && it in 0..LAST_DAY }

    /** A learner's text without the control characters that only damage puts there. */
    private fun readable(text: String) = text.filter { it >= ' ' || it == '\n' || it == '\t' || it == '\r' }.trimEnd('\uFFFD')

    /** Whether [id] is that of a card the learner made. */
    fun isOwn(id: String) = id.startsWith(DeckRepository.CUSTOM_PREFIX)
}

/** Where a table or an index begins. An index says of which [table] it is. */
internal class Place(val isIndex: Boolean, val name: String, val table: String, val root: Int)
