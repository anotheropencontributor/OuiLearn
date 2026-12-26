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

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.ouilearn.AppContainer
import app.ouilearn.OuiLearnApp
import java.time.LocalDate
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.datetime.toKotlinLocalDate

/**
 * Once a day, saves an unencrypted backup into a folder the learner picked and keeps the newest
 * [KEEP]. The folder is a Storage Access Framework tree, so it can be on the phone, an SD card, or a
 * cloud drive whose app offers one. Nothing is sent anywhere by OuiLearn itself.
 */
object AutoBackup {
    private const val WORK_NAME = "auto-backup"
    private const val EXTENSION = ".ouilearn"
    private const val PARTIAL = ".partial"
    const val KEEP = AutoBackupSchedule.KEEP
    private val runLock = Mutex()

    /** Schedules the daily backup. It asks WorkManager what is scheduled already, so call it off the main thread. */
    fun apply(context: Context, settings: Settings) {
        val work = WorkManager.getInstance(context)
        if (!settings.autoBackup || settings.autoBackupFolder.isEmpty()) {
            work.cancelUniqueWork(WORK_NAME)
            return
        }
        val request = PeriodicWorkRequestBuilder<AutoBackupWorker>(1, TimeUnit.DAYS)
            .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build())
            .build()
        val stranded = runCatching { work.getWorkInfosForUniqueWork(WORK_NAME).get() }.getOrNull().orEmpty()
            .any { it.state == WorkInfo.State.ENQUEUED && AutoBackupSchedule.isStranded(it.nextScheduleTimeMillis, System.currentTimeMillis()) }
        val policy = if (stranded) ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE else ExistingPeriodicWorkPolicy.KEEP
        work.enqueueUniquePeriodicWork(WORK_NAME, policy, request)
    }

    /** Whether [settings] name a folder this installation was never given, or no longer has. */
    fun folderLost(context: Context, settings: Settings): Boolean = settings.autoBackup && settings.autoBackupFolder.isNotEmpty() &&
        context.contentResolver.persistedUriPermissions.none { it.isWritePermission && it.uri.toString() == settings.autoBackupFolder }

    /**
     * Writes today's backup now. Returns false if the folder can't be written to any more, and true
     * without writing when there is no progress to save and the folder already has backups.
     */
    suspend fun run(context: Context, container: AppContainer, requireEnabled: Boolean = false): Boolean = runLock.withLock {
        container.withDataLock {
            withContext(Dispatchers.IO) {
                val settings = container.settings.current()
                if ((requireEnabled && !settings.autoBackup) || settings.autoBackupFolder.isEmpty()) return@withContext false
                val resolver = context.contentResolver
                val tree = Uri.parse(settings.autoBackupFolder)
                try {
                    val parent = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
                    val beta = container.beta
                    // An app with nothing studied, just reset or installed again, leaves a folder that
                    // already has backups as it is: its empty backup would replace today's and push the
                    // oldest one out.
                    val kept = children(resolver, tree).any { AutoBackupSchedule.isBackup(it.second, beta) }
                    if (kept && !container.backups.hasProgress()) return@withContext true
                    val tag = container.settings.autoBackupTag()
                    val name = AutoBackupSchedule.fileName(LocalDate.now().toKotlinLocalDate(), beta, tag)
                    val today = name.removeSuffix(EXTENSION)
                    // Written under a temporary name first, so a failed run never costs today's earlier backup.
                    children(resolver, tree)
                        .filter { it.second.endsWith(PARTIAL) && (it.second.startsWith(AutoBackupSchedule.prefix(beta, tag)) || it.second.startsWith(AutoBackupSchedule.prefix(beta))) }
                        .forEach { DocumentsContract.deleteDocument(resolver, it.first) }
                    val partial = DocumentsContract.createDocument(resolver, parent, "application/octet-stream", name + PARTIAL)
                        ?: return@withContext false
                    container.backups.export(partial.toString(), null)
                    // An earlier backup from today, which this one replaces once it is safely written. A
                    // folder that couldn't rename may have named it "ouilearn-<tag>-auto-<date> (1).ouilearn".
                    val earlier = children(resolver, tree).filter { it.second.startsWith(today) && it.second.endsWith(EXTENSION) }
                    val renamed = earlier.none { it.second == name } && rename(resolver, partial, name)
                    var finalUri: Uri? = null
                    // Some folders (often cloud drives) can't rename files: copy the finished backup instead.
                    if (!renamed) {
                        val final = DocumentsContract.createDocument(resolver, parent, "application/octet-stream", name)
                            ?: return@withContext false
                        finalUri = final
                        val copied = try {
                            resolver.openInputStream(partial).use { input ->
                                resolver.openOutputStream(final, "wt").use { output ->
                                    if (input == null || output == null) false else {
                                        input.copyTo(output)
                                        true
                                    }
                                }
                            }
                        } catch (e: Exception) {
                            if (e is CancellationException) throw e
                            Log.e("OuiLearn", "Could not copy the automatic backup into place", e)
                            false
                        }
                        if (!copied) {
                            val _ = runCatching { DocumentsContract.deleteDocument(resolver, final) }
                            return@withContext false
                        }
                        DocumentsContract.deleteDocument(resolver, partial)
                    }
                    earlier.filter { it.first != finalUri }.forEach { DocumentsContract.deleteDocument(resolver, it.first) }
                    AutoBackupSchedule.outdated(children(resolver, tree), LocalDate.now().toKotlinLocalDate(), beta, tag) { it.second }
                        .forEach { DocumentsContract.deleteDocument(resolver, it.first) }
                    container.settings.backedUp(System.currentTimeMillis())
                    true
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    // Permission revoked, folder deleted or storage full: report it; the next run tries again.
                    Log.e("OuiLearn", "Could not make the automatic backup", e)
                    false
                }
            }
        }
    }

    private fun rename(resolver: ContentResolver, document: Uri, name: String): Boolean = try {
        DocumentsContract.renameDocument(resolver, document, name) != null
    } catch (e: Exception) {
        false
    }

    private fun children(resolver: ContentResolver, tree: Uri): List<Pair<Uri, String>> {
        val uri = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        val columns = arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME)
        val out = mutableListOf<Pair<Uri, String>>()
        resolver.query(uri, columns, null, null, null)?.use { c ->
            while (c.moveToNext()) {
                val name = c.getString(1) ?: continue
                out += DocumentsContract.buildDocumentUriUsingTree(tree, c.getString(0)) to name
            }
        }
        return out
    }

    /** See [AutoBackupSchedule.daysLate]. */
    fun daysLate(lastBackup: Long, now: Long = System.currentTimeMillis()): Int = AutoBackupSchedule.daysLate(lastBackup, now)
}

class AutoBackupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val container = (applicationContext as OuiLearnApp).openAgain() ?: return Result.failure()
        // A cold start moves progress from renamed IDs and installs the decks first. A backup taken
        // halfway through would miss what was being moved.
        container.deckReady.first { it }
        val settings = container.settings.current()
        if (!settings.autoBackup) return Result.success()
        // A failure waits for the next daily run; retrying sooner won't bring back a revoked folder.
        return if (AutoBackup.run(applicationContext, container, requireEnabled = true)) Result.success() else Result.failure()
    }
}
