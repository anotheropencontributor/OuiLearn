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

package app.ouilearn.desktop

import java.io.File
import java.nio.channels.FileChannel
import java.nio.channels.FileLock
import java.nio.channels.OverlappingFileLockException
import java.nio.file.StandardOpenOption

/**
 * Keeps a second copy of the app from opening the same data: two would each write the database and
 * the settings without knowing of the other. The lock goes when the app quits, or when its process
 * ends some other way, so a crash never leaves it stuck.
 */
object SingleInstance {
    /** The lock on [folder], held for as long as the app runs, or null when another copy has it. */
    fun acquire(folder: File): FileLock? {
        folder.mkdirs()
        val channel = FileChannel.open(File(folder, ".lock").toPath(), StandardOpenOption.CREATE, StandardOpenOption.WRITE)
        val lock = try {
            channel.tryLock()
        } catch (_: OverlappingFileLockException) {
            null
        }
        if (lock == null) channel.close() else showRequest(folder).delete()
        return lock
    }

    /**
     * Asks the copy that holds the lock to show its window, which may be hidden in the tray, and
     * says whether it did within [waitMillis].
     */
    fun askToShow(folder: File, waitMillis: Long = 3_000): Boolean {
        val request = showRequest(folder)
        request.writeText("")
        val until = System.nanoTime() + waitMillis * 1_000_000
        while (System.nanoTime() < until) {
            if (!request.exists()) return true
            Thread.sleep(100)
        }
        request.delete()
        return false
    }

    /** Takes a request from [askToShow], if one came. */
    fun showRequested(folder: File): Boolean = showRequest(folder).let { it.exists() && it.delete() }

    private fun showRequest(folder: File) = File(folder, ".show")
}
