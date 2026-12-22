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
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Region
import app.ouilearn.core.export.AnkiExporter
import app.ouilearn.core.srs.CardState
import app.ouilearn.data.db.NoteEntity
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.db.writeTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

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
) {
    private val codec = BackupCodec()

    /**
     * Writes a backup to [target]. Leaving Settings cancels the caller, and a backup cut short there
     * would leave the file the learner just chose empty, so one that was asked for is always finished.
     */
    suspend fun export(target: F, password: CharArray?) = withContext(Dispatchers.IO + NonCancellable) {
        deckReady.first { it }
        val bytes = try {
            val exportedSettings = settings.export()
            val exportedLessons = progress.lessons.export()
            val exportedMarks = progress.lessons.exportMarks()
            val exportedGender = progress.gender.missed().toList()
            val exportedActivity = progress.activity.export()
            // One transaction, so a review saved while the backup is read can't leave its card behind.
            val backup = db.writeTransaction {
                Backup(
                    createdAt = nowMillis(),
                    appVersion = appVersion,
                    cards = db.cards().touched().map { it.toBackup() },
                    reviews = db.reviews().all().map { it.toBackup() },
                    customEntries = deck.own.all(),
                    settings = exportedSettings,
                    notes = db.notes().all().associate { it.entryId to it.text },
                    lessons = exportedLessons,
                    genderMissed = exportedGender,
                    activity = exportedActivity,
                    lessonMarks = exportedMarks,
                )
            }
            codec.encode(backup, password, compress = settings.current().compressBackups)
        } finally {
            password?.fill(' ')
        }
        files.write(target, bytes)
    }

    /**
     * Whether the app holds anything a backup would be kept for: a card studied or marked, a note,
     * a card of the learner's own, a lesson score or a practice count. Settings alone don't count.
     * The automatic backups ask, so an app that was just reset or installed again never replaces
     * the backups of real progress in its folder with empty ones.
     */
    suspend fun hasProgress(): Boolean = withContext(Dispatchers.IO) {
        deckReady.first { it }
        progress.lessons.export().isNotEmpty() ||
            progress.lessons.exportMarks().isNotEmpty() ||
            progress.gender.missed().isNotEmpty() ||
            // The days the goal was met come from reviews, which the cards below already answer for, and
            // a rest day is one on which nothing was asked.
            progress.activity.export().copy(goalDays = null, goalDaysThrough = null, restDays = null, restDaysThrough = null) != BackupActivity() ||
            // Nearly every studied card answers the first, cheap question; the second also finds cards only marked.
            db.cards().introducedSince(0, Long.MAX_VALUE) > 0 ||
            db.cards().touched().isNotEmpty() ||
            db.notes().all().isNotEmpty() ||
            db.entries().custom().isNotEmpty()
    }

    suspend fun isEncrypted(source: F): Boolean = withContext(Dispatchers.IO) {
        codec.isEncrypted(files.readStart(source, BackupFile.MAGIC.size + 1))
    }

    suspend fun import(source: F, password: CharArray?) = withContext(Dispatchers.IO) {
        val backup = try {
            codec.decode(read(source), password)
        } finally {
            password?.fill(' ')
        }
        // Bundled cards install in the background on first launch; restoring before that would
        // find no entries for most of the progress.
        deckReady.first { it }
        // Cards, lesson scores and practice counts are replaced in one transaction, so a restore cut
        // short leaves the device's progress as it was.
        progress.replacing(all = true) {
            db.writeTransaction {
                db.reviews().deleteAll()
                db.notes().deleteAll()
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
                val now = nowMillis()
                backup.notes.map { (id, text) -> NoteEntity(id, text, now) }.chunked(INSERT_CHUNK).forEach { db.notes().upsert(it) }
                progress.lessons.replace(backup.lessons, backup.lessonMarks)
                progress.gender.replace(backup.genderMissed)
                progress.activity.replace(backup.activity)
            }
        }
        deck.invalidateCaches()
        // The backup's cards are in by now, so its settings are kept and tried again if they can't be saved.
        progress.writer.save {
            settings.import(backup.settings)
            if (settings.current().listeningCards) db.cards().addListeningCards()
        }
    }

    /**
     * Erases all progress, history, notes, the learner's own cards and settings, as if the app had
     * just been installed. The bundled decks stay installed, with every card back to new.
     */
    suspend fun reset() = withContext(Dispatchers.IO) {
        deckReady.first { it }
        progress.replacing(all = true) {
            db.writeTransaction {
                db.reviews().deleteAll()
                db.notes().deleteAll()
                db.entries().deleteCustom()
                db.cards().deleteAll()
                freshCardsForEveryEntry()
                progress.lessons.clear()
                progress.gender.clear()
                progress.activity.clear()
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
        val region = if (current.region == Region.Quebec) Region.Quebec else Region.France
        val text = AnkiExporter.export(entries, region)
        files.write(target, text.encodeToByteArray())
    }

    /** Gives every entry its new cards where they are missing, in chunks so it never loads the entries' JSON. */
    private suspend fun freshCardsForEveryEntry() {
        db.entries().allIds().chunked(INSERT_CHUNK).forEach { ids ->
            db.cards().insertIfMissing(ids.flatMap { DeckInstaller.newCards(it) })
        }
    }

    /** Reads a backup, refusing a file that isn't one before reading up to [BackupFile.MAX_JSON_BYTES] of it. */
    private fun read(source: F): ByteArray {
        val start = files.readStart(source, BackupFile.START_BYTES)
        if (!BackupFile.looksLikeBackup(start)) throw BackupException.Unsupported("Not an OuiLearn backup")
        val all = files.readStart(source, BackupFile.MAX_JSON_BYTES + 1)
        if (all.size > BackupFile.MAX_JSON_BYTES) throw BackupException.Unsupported("Backup file is too large")
        return all
    }

    companion object {
        private const val INSERT_CHUNK = 500
    }
}
