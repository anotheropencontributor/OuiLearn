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

import app.ouilearn.core.backup.Backup
import app.ouilearn.core.backup.BackupActivity
import app.ouilearn.core.backup.BackupCodec
import app.ouilearn.core.backup.BackupException
import app.ouilearn.core.backup.BackupFile
import app.ouilearn.core.backup.BackupNote
import app.ouilearn.core.backup.BackupNoteDate
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.export.AnkiExporter
import app.ouilearn.core.notes.FREE_NOTE_PREFIX
import app.ouilearn.core.notes.LearnerNotes
import app.ouilearn.core.notes.NoteKind
import app.ouilearn.core.notes.NoteMerge
import app.ouilearn.core.notes.isBlank
import app.ouilearn.core.notes.learnerNotes
import app.ouilearn.core.notes.notesMadeAt
import app.ouilearn.core.progress.ProgressMerge
import app.ouilearn.core.srs.CardState
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.db.writeTransaction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** A restore that the device had no room for, or couldn't save for a reason like it. Nothing was changed. */
class RestoreNotSavedException(cause: Throwable) : Exception(cause)

/** When a backup was made, if its date is possible, and the words started in it and on this device. */
data class BackupLook(val madeAt: Long?, val words: Int, val wordsHere: Int)

/**
 * Backups, restore, reset and the Anki export. Files come and go through [files], so this class
 * needs nothing from Android; [F] is how the platform names a file the learner picked (a content
 * URI on Android).
 */
class BackupManager<F>(
    private val files: DocumentFiles<F>,
    private val db: OuiDatabase,
    private val deck: DeckRepository,
    private val settings: SettingsRepository,
    private val appVersion: String,
    private val deckReady: StateFlow<Boolean>,
    private val progress: Progress,
    private val trainers: TrainerChoices = TrainerChoices(emptyMap()),
) {
    private val codec = BackupCodec()

    /**
     * Writes a backup to [target]. Leaving Settings cancels the caller, and a backup cut short there
     * would leave the file the learner just chose empty, so one that was asked for is always finished.
     *
     * Returns false when it lacks the latest changes, because the device can't save them.
     */
    suspend fun export(target: F, password: CharArray?): Boolean =
        write(password) { _, bytes -> files.write(target, bytes) }

    /**
     * Saves the progress here in [copies], for a restore that is about to replace it. Null when there
     * is nothing to go back to: once the app is set up, the learner's settings are reason enough.
     *
     * @throws CopyNotSavedException when not all of it could be saved.
     */
    internal suspend fun saveCopy(copies: RestoreCopies): RestoreCopy? {
        var copy: RestoreCopy? = null
        val complete = try {
            if (!settings.current().onboarded && !hasProgress()) return null
            write(password = null, compress = true) { backup, bytes -> copy = copies.save(backup.wordsStarted, bytes) }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            throw CopyNotSavedException(e)
        }
        if (!complete) {
            copy?.let(copies::delete)
            throw CopyNotSavedException()
        }
        return copy
    }

    private suspend fun write(password: CharArray?, compress: Boolean? = null, save: (Backup, ByteArray) -> Unit): Boolean = withContext(Dispatchers.IO + NonCancellable) {
        deckReady.first { it }
        val complete = !progress.writer.unsaved.value || progress.writer.retry()
        var notes = LearnerNotes()
        val (backup, bytes) = try {
            val exportedSettings = settings.export()
            val exportedLessons = progress.lessons.export()
            val exportedMarks = progress.lessons.exportMarks()
            val exportedMarkDates = progress.lessons.markDates
            val exportedGender = progress.gender.missed().toList()
            val exportedActivity = progress.activity.export()
            val exportedTrainers = trainers.export()
            // Without the latest changes, or after a restore that couldn't be finished, a sentence that is still
            // to join the cards would look taken out.
            val joined = complete && settings.current().let { it.lessonCards && DeckRepository.SENTENCES_DECK in it.deckVersions }
            val sentencesOut = if (joined) sentencesTakenOut() else emptyList()
            // One transaction, so a review saved while the backup is read can't leave its card behind.
            val backup = db.writeTransaction {
                notes = db.readNotes().let { all -> all.copy(free = all.free.filter { !it.isBlank }) }
                Backup(
                    createdAt = nowMillis(),
                    appVersion = appVersion,
                    cards = db.cards().touched().map { it.toBackup() },
                    reviews = db.reviews().all().map { it.toBackup() },
                    customEntries = deck.own.all(),
                    settings = exportedSettings,
                    notes = notes.onWords.mapValues { it.value.text },
                    lessons = exportedLessons,
                    genderMissed = exportedGender,
                    activity = exportedActivity,
                    lessonMarks = exportedMarks,
                    lessonMarkDates = exportedMarkDates.filterKeys { it in exportedMarks },
                    noteDates = notes.onWords.mapValues { (_, note) -> BackupNoteDate(note.updatedAt ?: 0L, note.versions.sorted()) },
                    freeNotes = notes.free,
                    trainers = exportedTrainers,
                    sentencesOut = sentencesOut,
                    version = Backup.versionFor(notes.free),
                )
            }
            backup to codec.encode(backup, password, compress ?: settings.current().compressBackups)
        } finally {
            password?.fill(' ')
        }
        save(backup, bytes)
        // Only now, because these texts may come back changed. A backup that is written is a good one even
        // if this fails, on a full phone say: at worst a note then comes back a second time.
        try {
            db.writeTransaction { db.recordVersions(notes) }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
        }
        complete
    }

    /**
     * The sentences of passed lessons that aren't among the cards. Passing a lesson, turning Sentences as
     * cards on, and an update that brings new ones each put them there, so the learner took these out.
     */
    private suspend fun sentencesTakenOut(): List<String> {
        val passed = progress.lessons.passed
        if (passed.isEmpty()) return emptyList()
        return db.cards().untouchedSentences().filter { it.json.substringAfter("\"tags\":[\"", "").substringBefore('"') in passed }.map { it.id }.sorted()
    }

    /**
     * Whether the app holds anything a backup would be kept for: a card studied or marked, a note,
     * a card of the learner's own, a lesson score or a practice count. Settings alone don't count.
     * The automatic backups ask, so an app that was just reset or installed again never replaces
     * the backups of real progress in its folder with empty ones.
     */
    suspend fun hasProgress(): Boolean {
        deckReady.first { it }
        return hasProgressSoFar()
    }

    /** The same while an update of the decks can still be going on, as on the first page of setup. */
    suspend fun hasProgressSoFar(): Boolean = withContext(Dispatchers.IO) {
        progress.lessons.export().isNotEmpty() ||
            progress.lessons.exportMarks().isNotEmpty() ||
            progress.gender.missed().isNotEmpty() ||
            // The days the goal was met come from reviews, which the cards below already answer for, and
            // a rest day is one on which nothing was asked. What was done once to the cards says nothing about the learner.
            progress.activity.export().copy(goalDays = null, goalDaysThrough = null, restDays = null, restDaysThrough = null, cardsSplit = false, asksRaised = false, smallWordsKnown = false, pairsSplit = 0) != BackupActivity() ||
            // Nearly every studied card answers the first, cheap question; the second also finds cards only marked.
            db.cards().introducedSince(0, Long.MAX_VALUE) > 0 ||
            db.cards().touched().isNotEmpty() ||
            db.notes().all().isNotEmpty() ||
            db.freeNotes().any() ||
            db.entries().custom().isNotEmpty()
    }

    suspend fun isEncrypted(source: F): Boolean = withContext(Dispatchers.IO) {
        codec.isEncrypted(files.readStart(source, BackupFile.MAGIC.size + 1))
    }

    /** Reads a backup without changing anything, to say what is in it before it replaces what is here. */
    suspend fun look(source: F, password: CharArray?): BackupLook = withContext(Dispatchers.IO) {
        val backup = decode(source, password)
        BackupLook(backup.createdAt.takeIf { it in POSSIBLE }, backup.wordsStarted, db.cards().started())
    }

    /** Reads only the notes of a backup, for [Notes.preview] and [Notes.take]. */
    suspend fun readNotes(source: F, password: CharArray?): NotesInBackup = withContext(Dispatchers.IO) {
        val backup = decode(source, password)
        NotesInBackup(backup.learnerNotes(), backup.notesMadeAt)
    }

    /**
     * Replaces progress with the backup's. Only notes stay: those that the backup doesn't have, whose
     * number this returns, and the newer text or both texts of those that it has (see [NoteMerge]).
     *
     * The backup's settings are in another file than its cards, so they are put beside the learner's first.
     * If the app is closed before they are taken, [AppData] takes them on the next start. [replaced] runs
     * once the cards are in.
     *
     * [finish] does what else belongs to a restore, once the backup is in, and says whether all of it
     * worked. If not, or if the app is closed before that, the next start installs the sentences again,
     * and with them come the cards that were still to be made.
     *
     * @throws RestoreNotSavedException when the device has no room for it, and everything stays as it was.
     */
    suspend fun import(
        source: F,
        password: CharArray?,
        replaced: () -> Unit = {},
        finish: suspend () -> Boolean = { true },
    ): Int = import(readBackup(source, password), replaced, finish)

    internal suspend fun readBackup(source: F, password: CharArray?): Backup = withContext(Dispatchers.IO) { decode(source, password) }

    internal suspend fun readBackup(copies: RestoreCopies, copy: RestoreCopy): Backup = withContext(Dispatchers.IO) { codec.decode(copies.open(copy), null) }

    /** The same with a [backup] that has been read. */
    internal suspend fun import(backup: Backup, replaced: () -> Unit, finish: suspend () -> Boolean): Int = withContext(Dispatchers.IO) {
        // Bundled cards install in the background on first launch; restoring before that would
        // find no entries for most of the progress.
        deckReady.first { it }
        // Cards, lesson scores and practice counts are replaced in one transaction, so a restore cut
        // short leaves the device's progress as it was.
        val now = nowMillis()
        val ids = deck.content.idChanges()
        val notes = backup.learnerNotes().withSecondHalves(ids, backup.activity?.pairsSplit ?: 0).withCurrentIds(ids, backup.notesMadeAt)
        val sentences = settings.current().deckVersions[DeckRepository.SENTENCES_DECK]
        var kept = 0
        progress.replacing(all = true) {
            allOrNothing(now) {
                val out = backup.sentencesOut.map(ids.entries::current)
                settings.prepareRestore(now, backup.settings, backup.trainers, out)
                db.writeTransaction {
                    freeNotesOfOwnCardsLeaving(backup)
                    dropFreeNotesOfOwnCardsComing(backup, notes)
                    val merged = NoteMerge.merge(db.readNotes(), notes, backup.notesMadeAt, now)
                    db.writeNotes(LearnerNotes(merged.onWords, merged.free))
                    db.reviews().deleteAll()
                    db.entries().deleteCustom()
                    db.cards().deleteAll()
                    deck.own.restore(backup.customEntries)
                    freshCardsForEveryEntry()
                    // Cards whose entry this version doesn't ship are kept too: they stay out of study until
                    // an update brings the entry back, and they are exported again with the next backup.
                    // In chunks: each call is a savepoint inside this transaction, and SQLite slows with every
                    // row a savepoint holds while an open screen's change triggers are in place, so one call
                    // for a few years of reviews took minutes.
                    backup.cards.asSequence().mapNotNull { it.toEntityOrNull() }.chunked(INSERT_CHUNK).forEach { db.cards().upsertAll(it) }
                    backup.reviews.asSequence().mapNotNull { it.toEntityOrNull() }.chunked(INSERT_CHUNK).forEach { db.reviews().insertAll(it) }
                    progress.lessons.replace(backup.lessons, backup.lessonMarks, backup.lessonMarkDates)
                    progress.gender.replace(backup.genderMissed)
                    progress.activity.replace(backup.activity, restore = now)
                    settings.record { it.copy(deckVersions = it.deckVersions - DeckRepository.SENTENCES_DECK) }
                    kept = merged.onlyHere
                }
            }
        }
        deck.invalidateCaches()
        replaced()
        // The backup's cards are in by now, so its settings are kept and tried again if they can't be saved.
        progress.writer.save { again ->
            // Once only, or trying again would undo what the learner chooses meanwhile.
            if (!again) trainers.restore(backup.trainers)
            settings.import(backup.settings)
            if (settings.current().listeningCards) db.cards().addListeningCards()
        }
        if (finish()) {
            progress.writer.save {
                if (sentences != null) settings.record { it.copy(deckVersions = it.deckVersions + (DeckRepository.SENTENCES_DECK to sentences)) }
                settings.forgetSentencesOut()
            }
        }
        kept
    }

    /**
     * Runs the part of [restore] that brings its cards. An error can also come once they are saved, from a disk that
     * fails right then for one. The restore has worked by that time, and goes on.
     */
    private suspend fun allOrNothing(restore: Long, block: suspend () -> Unit) {
        try {
            block()
        } catch (e: Exception) {
            try {
                if (withContext(NonCancellable) { progress.activity.restored() } == restore) return
                settings.restoreFailed(restore)
            } catch (full: Exception) {
                // The next start does it.
                e.addSuppressed(full)
            }
            if (ProgressWriter.isStorageFailure(e)) throw RestoreNotSavedException(e)
            throw e
        }
    }

    /**
     * The learner's own cards that the backup doesn't have go with the restore. A note on one would stay
     * with no page to read it on, so it becomes a free note under the card's word.
     */
    private suspend fun freeNotesOfOwnCardsLeaving(backup: Backup) {
        val coming = backup.customEntries.map { it.id }.toSet()
        val leaving = db.entries().custom().filter { it.id !in coming }.associate { it.id to it.term }
        val here = db.readNotes()
        val free = here.onWords.filterKeys { it in leaving }.map { (id, note) ->
            val written = note.updatedAt ?: 0L
            BackupNote(FREE_NOTE_PREFIX + id, leaving.getValue(id), note.text, NoteKind.Written.name, written, written, note.versions.sorted())
        }
        if (free.isEmpty()) return
        val moved = NoteMerge.merge(here, LearnerNotes(free = free), madeAt = 0, now = 0)
        db.writeNotes(LearnerNotes(free = moved.free))
        db.removeNotes(leaving.keys)
    }

    /**
     * A card that an earlier restore took away comes back with its note, so the free note made of it then
     * ([freeNotesOfOwnCardsLeaving]) goes, unless the learner has added something to it.
     */
    private suspend fun dropFreeNotesOfOwnCardsComing(backup: Backup, notes: LearnerNotes) {
        val here = db.entries().custom().map { it.id }.toSet()
        val coming = backup.customEntries.filter { it.id !in here }.associate { FREE_NOTE_PREFIX + it.id to it }
        val same = db.readNotes(coming.keys).free.filter { note ->
            val card = coming.getValue(note.id)
            note.title == card.term && note.links.isEmpty() && note.words.isEmpty() &&
                ProgressMerge.holds(notes.onWords[card.id]?.text.orEmpty(), note.text)
        }
        db.removeNotes(same.map { it.id })
    }

    /**
     * Erases all progress, history, notes, the learner's own cards and settings, as if the app had
     * just been installed. The bundled decks stay installed, with every card back to new.
     */
    suspend fun reset() = withContext(Dispatchers.IO) {
        deckReady.first { it }
        val pairs = deck.content.idChanges().pairs.size
        progress.replacing(all = true) {
            db.writeTransaction {
                db.reviews().deleteAll()
                db.clearAllNotes()
                db.entries().deleteCustom()
                db.cards().deleteAll()
                freshCardsForEveryEntry()
                progress.lessons.clear()
                progress.gender.clear()
                progress.activity.clear(pairs)
            }
        }
        deck.invalidateCaches()
        progress.writer.save { settings.reset() }
    }

    suspend fun exportAnki(target: F, onlyStarted: Boolean) = withContext(Dispatchers.IO) {
        deckReady.first { it }
        val current = settings.current()
        val started = db.cards().all().filter { it.state != CardState.New }.map { it.entryId }.toSet()
        // A lesson's sentences are cards only once the lesson is passed, so only those go out.
        val entries = deck.allEntries().filter { (!onlyStarted && it.type != EntryType.Sentence) || it.id in started }
        val topics = deck.content.topics().flatMap { t -> t.entries.map { it to t.id } }.groupBy({ it.first }, { it.second })
        val text = AnkiExporter.export(entries, current.showExplicit, topics)
        files.write(target, text.encodeToByteArray())
    }

    /** Gives every entry its new cards where they are missing, in chunks so it never loads the entries' JSON. */
    private suspend fun freshCardsForEveryEntry() {
        db.entries().allIds().chunked(INSERT_CHUNK).forEach { ids ->
            db.cards().insertIfMissing(ids.flatMap { DeckInstaller.newCards(it) })
        }
    }

    private fun decode(source: F, password: CharArray?): Backup = try {
        codec.decode(read(source), password)
    } finally {
        password?.fill(' ')
    }

    /** Reads a backup, refusing a file that isn't one before reading up to [BackupFile.MAX_JSON_BYTES] of it. */
    private fun read(source: F): ByteArray {
        val start = files.readStart(source, BackupFile.START_BYTES)
        // An export or a download that came to nothing leaves an empty file.
        if (start.isEmpty()) throw BackupException.Damaged()
        if (!BackupFile.looksLikeBackup(start)) throw BackupException.Unsupported("Not an OuiLearn backup")
        val all = files.readStart(source, BackupFile.MAX_JSON_BYTES + 1)
        if (all.size > BackupFile.MAX_JSON_BYTES) throw BackupException.Unsupported("Backup file is too large")
        return all
    }

    companion object {
        private const val INSERT_CHUNK = 500

        /** From 2020, before the first backup, to 2100. A device with its clock reset, or a damaged file, gives other dates. */
        private val POSSIBLE = 1_577_836_800_000L..4_102_444_800_000L
    }
}
