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

@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)

package app.ouilearn.ios

import app.ouilearn.data.AutoBackupSchedule
import app.ouilearn.ui.platform.BackupFolders
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.todayIn
import platform.Foundation.NSError
import platform.Foundation.NSFileCoordinator
import platform.Foundation.NSFileCoordinatorWritingForDeleting
import platform.Foundation.NSFileCoordinatorWritingForReplacing
import platform.Foundation.NSFileManager
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.UIKit.UIApplicationWillEnterForegroundNotification

/**
 * The daily automatic backup on iOS: an unencrypted backup in the folder the learner picked in Files
 * (on the device or in iCloud Drive), named and kept as on Android and the desktop. As on the
 * desktop it runs while the app is open: soon after it starts, then whenever a new day has begun.
 */
class IosBackups(private val container: IosContainer) {
    private val lock = Mutex()
    private val checking = Mutex()

    fun start() {
        container.scope.launch {
            container.deckReady.first { it }
            while (true) {
                makeIfDue()
                delay(1.hours)
            }
        }
        // iOS stops an app that isn't on screen, and the hour above stops with it. A learner who
        // comes back to the app each day without it ever starting anew would wait up to an hour
        // more for the day's backup, longer than most visits last.
        NSNotificationCenter.defaultCenter.addObserverForName(UIApplicationWillEnterForegroundNotification, null, NSOperationQueue.mainQueue) { _ ->
            container.scope.launch { makeIfDue() }
        }
    }

    /** One at a time, so the hour and a return to the app that fall together make one backup. */
    private suspend fun makeIfDue() {
        checking.withLock {
            val s = container.settings.current()
            if (container.deckReady.value && s.autoBackup && s.autoBackupFolder.isNotEmpty() && !madeToday(s.lastAutoBackup)) run()
        }
    }

    /**
     * Writes today's backup now; false when the folder is gone or can't be written to. An app with
     * nothing studied, just reset or installed again, leaves a folder that already has backups as it
     * is: its empty backup would replace today's and push the oldest one out.
     */
    suspend fun run(): Boolean = lock.withLock {
        container.withDataLock {
            val kept = container.settings.current().autoBackupFolder
            var renewed: String? = null
            val folder = BackupFolders.resolve(kept) { renewed = BackupFolders.bookmark(it) } ?: return@withDataLock false
            // A bookmark that has aged is made again while it still opens the folder. The old one opened
            // it this time, so today's backup goes ahead when the new one can't be saved.
            try {
                renewed?.let { fresh -> container.settings.record { if (it.autoBackupFolder == kept) it.copy(autoBackupFolder = fresh) else it } }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                println("OuiLearn: backup folder: $e")
            }
            val tag = container.settings.autoBackupTag()
            val name = AutoBackupSchedule.fileName(Clock.System.todayIn(TimeZone.currentSystemDefault()), tag = tag)
            // Written in the app's own folder first, so a failed run never costs today's earlier backup.
            val partial = NSTemporaryDirectory() + name
            val scoped = folder.startAccessingSecurityScopedResource()
            try {
                val kept = names(folder).any { AutoBackupSchedule.isBackup(it) }
                if (kept && !container.backups.hasProgress()) return@withDataLock true
                container.backups.export(partial, null)
                val saved = putInPlace(NSURL.fileURLWithPath(partial), folder.URLByAppendingPathComponent(name) ?: return@withDataLock false)
                if (saved) removeOutdated(folder, tag)
                if (saved) container.settings.backedUp(Clock.System.now().toEpochMilliseconds())
                saved
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                println("OuiLearn: automatic backup: $e")
                false
            } finally {
                if (scoped) folder.stopAccessingSecurityScopedResource()
                NSFileManager.defaultManager.removeItemAtPath(partial, null)
            }
        }
    }

    private fun names(folder: NSURL): List<String> {
        val path = folder.path ?: return emptyList()
        return NSFileManager.defaultManager.contentsOfDirectoryAtPath(path, null)?.filterIsInstance<String>().orEmpty()
    }

    private fun removeOutdated(folder: NSURL, tag: String) {
        val coordinator = NSFileCoordinator(filePresenter = null)
        for (old in AutoBackupSchedule.outdated(names(folder), tag = tag)) {
            val url = folder.URLByAppendingPathComponent(old) ?: continue
            coordinator.coordinateWritingItemAtURL(url, NSFileCoordinatorWritingForDeleting, null) { target ->
                if (target != null) NSFileManager.defaultManager.removeItemAtURL(target, null)
            }
        }
    }

    private fun madeToday(last: Long): Boolean {
        if (last <= 0) return false
        val zone = TimeZone.currentSystemDefault()
        return Instant.fromEpochMilliseconds(last).toLocalDateTime(zone).date == Clock.System.todayIn(zone)
    }
}

/**
 * Puts [source] at [target] through a file coordinator, which iCloud Drive needs to see the change.
 * The copy is made beside the target and takes its place once it is whole, so a copy that fails
 * part way (no room left, a folder that went away) keeps the backup already there.
 */
internal fun putInPlace(source: NSURL, target: NSURL): Boolean = memScoped {
    val error = alloc<ObjCObjectVar<NSError?>>()
    var placed = false
    NSFileCoordinator(filePresenter = null).coordinateWritingItemAtURL(target, NSFileCoordinatorWritingForReplacing, error.ptr) { url ->
        if (url != null) placed = swapIn(source, url)
    }
    placed && error.value == null
}

private fun swapIn(source: NSURL, target: NSURL): Boolean {
    val manager = NSFileManager.defaultManager
    val partial = target.URLByAppendingPathExtension("partial") ?: return false
    manager.removeItemAtURL(partial, null)
    var placed = manager.copyItemAtURL(source, partial, null)
    if (placed) {
        val there = target.path?.let { manager.fileExistsAtPath(it) } ?: false
        placed = if (there) {
            manager.replaceItemAtURL(target, withItemAtURL = partial, backupItemName = null, options = 0uL, resultingItemURL = null, error = null)
        } else {
            manager.moveItemAtURL(partial, target, null)
        }
    }
    if (!placed) manager.removeItemAtURL(partial, null)
    return placed
}
