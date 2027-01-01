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
import java.util.concurrent.TimeUnit

/** The two ways to ask the computer for a setting that Java can't read: a command, and the desktop portal. */
object SystemQuestion {
    /**
     * What [command] prints, or null when it says no, as `reg` and `defaults` do for a value that
     * isn't set. Throws when the command can't be started or takes more than [seconds].
     */
    fun output(command: List<String>, seconds: Long = 2): String? {
        val process = ProcessBuilder(command).redirectError(ProcessBuilder.Redirect.DISCARD).start()
        try {
            // Each answer is one short line, well within what the pipe holds before the program has to wait.
            if (!process.waitFor(seconds, TimeUnit.SECONDS)) throw IOException("${command.first()} didn't answer in time")
            return process.inputStream.bufferedReader().readText().takeIf { process.exitValue() == 0 }
        } finally {
            process.destroyForcibly()
            val _ = runCatching {
                process.outputStream.close()
                process.inputStream.close()
            }
        }
    }

    /** What to do when the desktop says that one of its settings changed. */
    @Volatile
    var onPortalChange: () -> Unit = {}

    @Volatile
    private var settings: SettingsPortal? = null

    /** One connection to the portal for as long as it works, opened at the first question. */
    fun portal(namespace: String, key: String): String? {
        val open = settings ?: synchronized(this) { settings ?: SettingsPortal.connect { onPortalChange() }.also { settings = it } }
        return try {
            open.setting(namespace, key)
        } catch (e: Exception) {
            // Connect again next time, in case the bus went away.
            settings = null
            open.close()
            throw e
        }
    }
}

/**
 * Where Windows keeps its own program [name]. Asked for by name alone, Windows would first take one of
 * that name lying beside OuiLearn, as in the downloads folder a portable copy was unzipped in.
 */
internal fun windowsProgram(name: String, windows: String? = System.getenv("SystemRoot")): String =
    if (windows.isNullOrEmpty()) name else File(windows, "System32/$name").path
