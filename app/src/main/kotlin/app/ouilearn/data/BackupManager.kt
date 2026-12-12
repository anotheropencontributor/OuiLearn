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

import android.content.ContentResolver
import android.net.Uri
import androidx.room.withTransaction
import app.ouilearn.core.backup.Backup
import app.ouilearn.core.backup.BackupCodec
import app.ouilearn.core.backup.BackupFile
import app.ouilearn.core.deck.Region
import app.ouilearn.core.export.AnkiExporter
import app.ouilearn.core.srs.CardState
import app.ouilearn.data.db.CardEntity
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.Flag
import app.ouilearn.data.db.NoteEntity
import app.ouilearn.data.db.OuiDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

class BackupManager(
    private val resolver: ContentResolver,
    private val db: OuiDatabase,
    private val deck: DeckRepository,
    private val settings: SettingsRepository,
    private val appVersion: String,
    private val deckReady: StateFlow<Boolean>,
    private val lessons: LessonProgress,
    private val gender: GenderHistory,
    private val activity: ActivityProgress,
) {
    private val codec = BackupCodec()

    suspend fun export(target: Uri, password: CharArray?) = withContext(Dispatchers.IO) {
        deckReady.first { it }
        val bytes = try {
            val exportedSettings = settings.export()
            val exportedLessons = lessons.export()
            val exportedGender = gender.missed().sorted()
            val exportedActivity = activity.export()
            // One transaction, so a review saved while the backup is read can't leave its card behind.
            val backup = db.withTransaction {
                Backup(
                    createdAt = System.currentTimeMillis(),
                    appVersion = appVersion,
                    cards = db.cards().touched().map { it.toBackup() },
                    reviews = db.reviews().all().map { it.toBackup() },
                    customEntries = deck.customEntries(),
                    settings = exportedSettings,
                    notes = db.notes().all().associate { it.entryId to it.text },
                    lessons = exportedLessons,
                    genderMissed = exportedGender,
                    activity = exportedActivity,
                )
            }
            codec.encode(backup, password)
        } finally {
            password?.fill(' ')
        }
        resolver.openOutputStream(target, "wt")?.use { it.write(bytes) } ?: error("Cannot write to the selected file")
    }

    suspend fun isEncrypted(source: Uri): Boolean = withContext(Dispatchers.IO) {
        val header = resolver.openInputStream(source)?.use { input ->
            input.readNBytesCompat(BackupFile.MAGIC.size + 1)
        } ?: error("Cannot open the selected file")
        codec.isEncrypted(header)
    }

    suspend fun import(source: Uri, password: CharArray?) = withContext(Dispatchers.IO) {
        val backup = try {
            codec.decode(read(source), password)
        } finally {
            password?.fill(' ')
        }
        // Bundled cards install in the background on first launch; restoring before that would
        // find no entries for most of the progress.
        deckReady.first { it }
        db.withTransaction {
            db.reviews().deleteAll()
            db.notes().deleteAll()
            db.entries().deleteCustom()
            db.cards().deleteAll()
            deck.restoreCustom(backup.customEntries)
            freshCardsForEveryEntry()
            // Cards whose entry this version doesn't ship are kept too: they stay out of study until
            // an update brings the entry back, and they are exported again with the next backup.
            db.cards().upsertAll(backup.cards.mapNotNull { it.toEntityOrNull() })
            db.reviews().insertAll(backup.reviews.mapNotNull { it.toEntityOrNull() })
            val now = System.currentTimeMillis()
            db.notes().upsert(backup.notes.map { (id, text) -> NoteEntity(id, text, now) })
        }
        deck.invalidateCaches()
        lessons.import(backup.lessons)
        gender.replace(backup.genderMissed)
        activity.replace(backup.activity)
        settings.import(backup.settings)
    }

    /**
     * Erases all progress, history, notes, the learner's own cards and settings, as if the app had
     * just been installed. The bundled decks stay installed, with every card back to new.
     */
    suspend fun reset() = withContext(Dispatchers.IO) {
        deckReady.first { it }
        db.withTransaction {
            db.reviews().deleteAll()
            db.notes().deleteAll()
            db.entries().deleteCustom()
            db.cards().deleteAll()
            freshCardsForEveryEntry()
        }
        deck.invalidateCaches()
        lessons.clear()
        gender.clear()
        activity.clear()
        settings.reset()
    }

    suspend fun exportAnki(target: Uri, onlyStarted: Boolean) = withContext(Dispatchers.IO) {
        deckReady.first { it }
        val current = settings.current()
        val entries = deck.allEntries().let { all ->
            if (!onlyStarted) all
            else {
                val started = db.cards().all().filter { it.state != CardState.New }.map { it.entryId }.toSet()
                all.filter { it.id in started }
            }
        }
        val region = if (current.region == Region.Quebec) Region.Quebec else Region.France
        val text = AnkiExporter.export(entries, region)
        resolver.openOutputStream(target, "wt")?.use { it.write(text.toByteArray(Charsets.UTF_8)) }
            ?: error("Cannot write to the selected file")
    }

    /** Gives every entry its two new cards where they are missing, in chunks so it never loads the entries' JSON. */
    private suspend fun freshCardsForEveryEntry() {
        db.entries().allIds().chunked(INSERT_CHUNK).forEach { ids ->
            db.cards().insertIfMissing(ids.flatMap { id -> Direction.entries.map { CardEntity(entryId = id, direction = it) } })
        }
    }

    private fun read(uri: Uri): ByteArray =
        resolver.openInputStream(uri)?.use { input ->
            // Reject non-backup files before buffering up to MAX_JSON_BYTES into memory.
            val head = input.readNBytesCompat(BackupFile.MAGIC.size)
            val looksValid = (head.size >= BackupFile.MAGIC.size && head.copyOf(BackupFile.MAGIC.size).contentEquals(BackupFile.MAGIC)) ||
                head.firstOrNull { it != ' '.code.toByte() && it != '\n'.code.toByte() && it != '\r'.code.toByte() && it != '\t'.code.toByte() } == '{'.code.toByte()
            require(looksValid) { "Not a OuiLearn backup file" }
            val rest = input.readNBytesCompat(BackupFile.MAX_JSON_BYTES - head.size + 1)
            require(head.size + rest.size <= BackupFile.MAX_JSON_BYTES) { "File is too large" }
            head + rest
        } ?: error("Cannot open the selected file")

    private fun java.io.InputStream.readNBytesCompat(limit: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0
        while (total < limit) {
            val n = read(buffer, 0, minOf(buffer.size, limit - total))
            if (n < 0) break
            out.write(buffer, 0, n)
            total += n
        }
        return out.toByteArray()
    }

    companion object {
        private const val INSERT_CHUNK = 500
    }
}
