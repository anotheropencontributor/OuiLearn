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

import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.openUnlessFull
import java.io.File
import java.io.IOException

/**
 * Opens the learner's data in [folder], as often as it takes: on a disk too full for it [open] says
 * so with null, and works later once there is room. The settings can be read all the while.
 */
class DesktopStart(
    val folder: File,
    private val version: String,
    val languages: Languages = Languages.stored(folder),
    val storeCopy: Boolean = DataFolder.isStoreCopy(),
    private val libraryFits: () -> Boolean = { libraryFits(File(System.getProperty("java.io.tmpdir"))) },
) {
    val settingsStore = DesktopContainer.settingsStore(folder)
    private var unpacked = false

    /** Whether the app never had its data open in this folder. */
    fun isFirst(): Boolean = !File(folder, OuiDatabase.NAME).exists()

    private var app: DesktopApp? = null

    /**
     * The app on its data, started, or null when the disk is too full. Once it is open every call gives
     * the same one: a click on **Try again** that also brings the window to the front asks twice.
     */
    @Synchronized
    fun open(): DesktopApp? {
        app?.let { return it }
        if (!unpacked && !libraryFits()) return null
        unpacked = true
        app = openUnlessFull({ folder.usableSpace }, isFirst()) { DesktopApp(folder, version, languages, storeCopy, settingsStore) }?.also { it.start() }
        return app
    }
}

/** More than the largest of SQLite's libraries, one for each system. */
private const val LIBRARY_BYTES = 3_000_000

/**
 * Whether SQLite's library fits in the [temporary] folder, where it is unpacked when the first
 * database opens. Java never tries that again after a failure, so it is found out before. A folder
 * that can't be written to at all is another fault, which has to show as one.
 */
internal fun libraryFits(temporary: File): Boolean {
    if (!temporary.canWrite() || temporary.usableSpace > 2 * LIBRARY_BYTES) return true
    return try {
        val file = File.createTempFile("ouilearn", null, temporary)
        try {
            file.writeBytes(ByteArray(LIBRARY_BYTES))
            true
        } finally {
            file.delete()
        }
    } catch (_: IOException) {
        false
    }
}
