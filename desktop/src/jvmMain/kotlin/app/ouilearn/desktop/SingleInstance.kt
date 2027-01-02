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
import java.io.IOException
import java.nio.channels.FileChannel
import java.nio.channels.FileLock
import java.nio.channels.OverlappingFileLockException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption
import java.nio.file.attribute.PosixFilePermissions

/** The drive can't lock files, as some network drives can't. Nothing would then keep two copies apart. */
class NoLocksException(cause: IOException) : IOException(cause)

/** What OuiLearn, started again, asks of the copy that already runs: to show its window, and to open [backup] if it was started with one. */
class ShowRequest(val backup: String?)

/**
 * Keeps a second copy of the app from opening the same data: two would each write the database and
 * the settings without knowing of the other. The lock goes when the app quits, or when its process
 * ends some other way, so a crash never leaves it stuck.
 */
object SingleInstance {
    /**
     * The lock on [folder], held for as long as the app runs, or null when another copy has it. Throws
     * [NoLocksException] where files can't be locked, and any other [IOException] when the folder can't be used.
     */
    fun acquire(folder: File): FileLock? {
        make(folder)
        val channel = FileChannel.open(File(folder, ".lock").toPath(), StandardOpenOption.CREATE, StandardOpenOption.WRITE)
        val lock = try {
            channel.tryLock()
        } catch (_: OverlappingFileLockException) {
            null
        } catch (e: IOException) {
            channel.close()
            throw NoLocksException(e)
        }
        if (lock == null) channel.close() else showRequest(folder).delete()
        return lock
    }

    /**
     * Makes [folder] when it isn't there yet, open to nobody else: notes and progress are the learner's own,
     * also on a computer that several people use. Windows has private folders for each account already. One
     * that is there keeps the rights it has.
     */
    private fun make(folder: File) {
        val path = folder.absoluteFile.toPath()
        if (Files.exists(path) || "posix" !in path.fileSystem.supportedFileAttributeViews()) {
            folder.mkdirs()
            return
        }
        path.parent?.let { Files.createDirectories(it) }
        try {
            Files.createDirectory(path, PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rwx------")))
        } catch (_: IOException) {
            // Another copy that starts at the same moment has made it, or the disk can't keep such rights.
            folder.mkdirs()
        }
    }

    /**
     * Asks the copy that holds the lock to show its window, which may be hidden in the tray, and
     * says whether it did within [waitMillis]. It opens [backup] too, if there is one. That copy may itself
     * still be starting, and a backup is given longer then, since it would be forgotten.
     */
    fun askToShow(folder: File, backup: String? = null, waitMillis: Long = if (backup == null) 3_000 else 10_000): Boolean {
        val request = showRequest(folder)
        // Moved into place whole, since the other copy can look at any moment.
        val written = File.createTempFile(".show", null, folder)
        written.writeText(backup.orEmpty())
        Files.move(written.toPath(), request.toPath(), StandardCopyOption.REPLACE_EXISTING)
        val until = System.nanoTime() + waitMillis * 1_000_000
        while (System.nanoTime() < until) {
            if (!request.exists()) return true
            Thread.sleep(100)
        }
        request.delete()
        return false
    }

    /** Takes a request from [askToShow], if one came. */
    fun showRequested(folder: File): ShowRequest? {
        val request = showRequest(folder)
        if (!request.exists()) return null
        val backup = try {
            request.readText().ifEmpty { null }
        } catch (_: IOException) {
            null
        }
        return if (request.delete()) ShowRequest(backup) else null
    }

    private fun showRequest(folder: File) = File(folder, ".show")
}
