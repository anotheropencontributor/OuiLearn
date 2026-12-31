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

import app.ouilearn.data.AssetLoader
import app.ouilearn.data.DocumentFiles
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.SyncFailedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** The bundled decks, packed into the app from the same files the Android app ships. */
object ClasspathAssets : AssetLoader {
    override fun read(path: String): String =
        (ClasspathAssets::class.java.getResourceAsStream("/$path") ?: error("Missing bundled file $path"))
            .bufferedReader().use { it.readText() }
}

/**
 * Backups and exports as plain files, named by their path. A file is written beside its place under
 * another name and moved there once it is whole, so saving over an older backup on a full disk
 * leaves the older one as it was.
 */
object PathFiles : DocumentFiles<String> {
    private const val PARTIAL = ".partial"

    override fun readStart(file: String, limit: Int): ByteArray = File(file).inputStream().use { it.readNBytes(limit) }

    override fun write(file: String, bytes: ByteArray) {
        val target = File(file).absoluteFile
        val folder = target.parentFile
        folder?.mkdirs()
        val partial = File(folder, target.name + PARTIAL)
        // A folder that takes no new file, or a link standing for a file elsewhere, is written straight through.
        if (folder == null || Files.isSymbolicLink(target.toPath()) || !folder.takes(partial)) {
            target.writeToDisk(bytes)
            return
        }
        try {
            partial.writeToDisk(bytes)
            Files.move(partial.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
        } finally {
            partial.delete()
        }
    }

    /**
     * Whether [file] can be made in this folder and taken away again, since a move needs both. On Windows, Java can say no of a
     * network folder that does take files, so it is tried.
     */
    private fun File.takes(file: File): Boolean = Files.isWritable(toPath()) || try {
        file.createNewFile()
        file.delete()
    } catch (_: IOException) {
        false
    }

    /** Waits until the bytes are on the disk itself: the oldest backup goes once a new one is there, and the power can go at any time. */
    private fun File.writeToDisk(bytes: ByteArray) = FileOutputStream(this).use { out ->
        out.write(bytes)
        try {
            out.fd.sync()
        } catch (_: SyncFailedException) {
            // Some folders on a network can't say. The file is written all the same.
        }
    }
}
