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

import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Level
import app.ouilearn.core.srs.CardState
import app.ouilearn.core.srs.Rating
import app.ouilearn.data.DeckInstaller
import app.ouilearn.data.DeckRepository
import app.ouilearn.data.Settings
import app.ouilearn.data.StudyRepository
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
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.db.ReadingDoneEntity
import app.ouilearn.data.db.ReadingTodayEntity
import app.ouilearn.data.db.RestDayEntity
import app.ouilearn.data.db.ReviewEntity
import app.ouilearn.data.db.RoutineDayEntity
import app.ouilearn.data.db.writeTransaction
import app.ouilearn.data.toEntity
import kotlin.random.Random

/** A deck of [size] words to study, of the length they have in the app's own. The real ones take seconds to install. */
internal suspend fun OuiDatabase.addWords(size: Int) = writeTransaction {
    val words = List(size) { Entry("lx-word$it", EntryType.Word, Level.A1, "mot $it", listOf("word $it", "a meaning of the same word, ".repeat(1 + it % 12))).toEntity("core", custom = false, 1) }
    words.chunked(500).forEach { some ->
        entries().upsert(some)
        cards().insertIfMissing(some.flatMap { DeckInstaller.newCards(it.id) })
    }
}

/** Fills a database that has its words with [days] days of study by one learner, in the order the app would write them. */
internal class StudiedLearner(private val db: OuiDatabase, private val days: Int, private val perDay: Int, private val random: Random = Random(7)) {
    private val fsrs = StudyRepository(db).scheduler(Settings())
    private val day = 86_400_000L
    val start = 1_735_689_600_000L

    /** [afterDay] is called with the number of each day once it is saved. */
    suspend fun live(afterDay: suspend (Int) -> Unit = {}) {
        val ids = db.entries().allIds().filter { !it.startsWith("ls-") && !it.startsWith("mk-") }.shuffled(random)
        val cards = HashMap<Pair<String, Direction>, CardEntity>()
        var next = 0
        var reviewed = ArrayList<ReviewEntity>()
        val beforeLast = HashMap<Pair<String, Direction>, CardEntity>()
        for (d in 0 until days) {
            val now = start + d * day + 9 * 3_600_000L
            val changed = LinkedHashSet<Pair<String, Direction>>()
            val fresh = List(perDay / 6) { ids[(next++) % ids.size] }.flatMap { listOf(it to Direction.Recognition, it to Direction.Production) }
            // By the word too: a map keyed by an enum has another order in every run, and cards due together would swap their answers.
            val due = cards.values.filter { it.due < now + day / 2 }.sortedWith(compareBy({ it.due }, { it.entryId }, { it.direction })).take(perDay).map { it.entryId to it.direction }
            for ((n, key) in (due + fresh.filter { it !in cards }).withIndex()) {
                var card = cards[key] ?: CardEntity(key.first, key.second)
                var at = now + n * 9_000L
                do {
                    val rating = Rating.entries[listOf(0, 1, 2, 2, 2, 2, 2, 3).random(random)]
                    val result = fsrs.review(card.memory(), rating, at, seed = at)
                    beforeLast[key] = card
                    reviewed += ReviewEntity(entryId = key.first, direction = key.second, reviewedAt = at, rating = rating.grade, stateBefore = card.state, intervalMinutes = result.interval.inWholeMinutes, durationMs = 2_000L + random.nextInt(9_000))
                    card = card.withMemory(result.memory).copy(introducedAt = card.introducedAt ?: at)
                    at += 60_000L * 5 + random.nextInt(1000)
                } while (card.state != CardState.Review)
                cards[key] = card
                changed += key
            }
            reviewed.sortBy { it.reviewedAt }
            db.writeTransaction {
                reviewed.chunked(500).forEach { db.reviews().insertAll(it) }
                changed.chunked(500).forEach { some -> db.cards().upsertAll(some.map(cards::getValue)) }
                if (d % 2 == 0) db.notes().upsert(listOf(NoteEntity(ids[d % ids.size], text(d), start + d * day)))
                if (d % 3 == 0) note(d, ids)
                if (d % 4 == 0) db.progress().insertLessonRecords(listOf(LessonRecordEntity("lesson-$d", 8 + d % 3, 10, 1 + d % 4, start + d * day, (start + d * day).takeIf { d % 8 == 0 }, 150.takeIf { d % 8 == 0 })))
                if (d % 11 == 0) db.progress().insertLessonMarks(listOf(LessonMarkEntity("marked-$d", d % 2 == 0, start + d * day)))
                if (d % 5 == 0) db.progress().insertReadingsDone(listOf(ReadingDoneEntity("reading-$d", (start + d * day).takeIf { d % 10 == 0 })))
                if (d % 7 != 0) db.progress().insertRoutineDays(listOf(RoutineDayEntity(20_089L + d))) else db.progress().insertRestDays(listOf(RestDayEntity(20_089L + d)))
                if (d % 6 != 0) db.progress().insertGoalDays(listOf(GoalDayEntity(20_089L + d)))
                if (d % 9 == 0) {
                    val id = "${DeckRepository.CUSTOM_PREFIX}%08x-aaaa".format(random.nextInt())
                    db.entries().upsert(listOf(Entry(id, EntryType.Word, Level.A1, "mon mot $d", listOf("my word $d")).toEntity(DeckRepository.CUSTOM_DECK, custom = true, start)))
                    db.cards().upsertAll(listOf(CardEntity(id, Direction.Recognition, priority = 2), CardEntity(id, Direction.Production, priority = 2)))
                }
                if (d % 10 == 0) db.cards().upsertAll(listOf(Flag.Ignored, Flag.Mastered).flatMapIndexed { n, flag ->
                    val word = ids[ids.size - 1 - d - n]
                    listOf(Direction.Recognition, Direction.Production).map { CardEntity(word, it, if (flag == Flag.Mastered) CardState.Review else CardState.New, stability = if (flag == Flag.Mastered) 180.0 else 0.0, difficulty = 2.0, due = if (flag == Flag.Mastered) now + 180 * day else 0, lastReview = now.takeIf { flag == Flag.Mastered }, flag = flag) }
                })
            }
            // An answer taken back leaves a gap in the numbers.
            if (d % 13 == 5) {
                val last = reviewed.last()
                val key = last.entryId to last.direction
                val card = beforeLast.getValue(key)
                db.reviews().idOf(last.entryId, last.direction, last.reviewedAt)?.let { db.reviews().delete(it) }
                db.cards().upsertAll(listOf(card))
                if (card.state == CardState.New) cards -= key else cards[key] = card
            }
            reviewed = ArrayList()
            afterDay(d)
        }
        db.writeTransaction {
            db.progress().insertGenderMissed(ids.take(60).mapIndexed { n, id -> GenderMissEntity(id, n.toLong()) })
            db.progress().insertReadingsToday(listOf(ReadingTodayEntity("reading-1")))
            val counts = db.progress().activityCounts().associate { it.name to it.value } + mapOf("gender_right" to 400L, "mistake_drills" to 12L, "goal_checked" to 20_089L + days, "rest_checked" to 20_089L + days)
            db.progress().clearActivityCounts()
            db.progress().insertActivityCounts(counts.map { (name, value) -> ActivityCountEntity(name, value) })
            db.freeNotes().markDeleted((0 until 40).map { DeletedNoteEntity("note-gone-$it", start + it) })
        }
    }

    private suspend fun note(d: Int, ids: List<String>) {
        val id = "note-%08x".format(random.nextInt())
        db.freeNotes().upsert(listOf(FreeNoteEntity(id, "Titre $d", text(d + 1) + if (d % 30 == 0) text(3).repeat(80) else "", if (d % 30 == 0) "Text" else "Written", start + d * day, start + d * day + 5)))
        db.freeNotes().addLinks(listOf(NoteLinkEntity(id, "Lesson", "lesson-$d"), NoteLinkEntity(id, "Entry", ids[d])))
        db.freeNotes().addWords(listOf(NoteWordEntity(id, ids[d + 3], start + d)))
        db.freeNotes().addVersions(listOf(NoteVersionEntity(id, start + d), NoteVersionEntity(ids[d], start + d)))
    }

    private fun text(n: Int) = "Note $n : « à revoir », l’été, œuvre. ".repeat(1 + n % 9)
}
