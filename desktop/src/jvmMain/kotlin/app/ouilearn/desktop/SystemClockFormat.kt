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

/**
 * Reads whether the computer is set to a 12- or 24-hour clock, which Java can't tell: it knows only
 * the region. Windows keeps the short time format in the registry, macOS keeps its "24-hour time"
 * switch in the global defaults, and GNOME has a clock format setting, which the Flatpak reads
 * through the desktop portal. Null where none of them answers, such as on KDE Plasma, whose clock
 * follows the region.
 */
object SystemClockFormat {
    /**
     * The computer's setting, or [last] when it couldn't be asked this time (a command that didn't
     * finish in time, say), so one slow answer doesn't switch the clock for ten minutes.
     */
    fun read(
        last: Boolean?,
        os: String = System.getProperty("os.name").orEmpty(),
        desktop: String = System.getenv("XDG_CURRENT_DESKTOP").orEmpty(),
        flatpak: Boolean = File("/.flatpak-info").exists(),
        run: (List<String>) -> String? = ::output,
        portal: (namespace: String, key: String) -> String? = ::portalSetting,
    ): Boolean? = try {
        when {
            os.startsWith("Windows") -> windows(run(listOf("reg", "query", "HKCU\\Control Panel\\International", "/v", "sShortTime")))
            os.startsWith("Mac") -> mac(run(listOf("defaults", "read", "-g", "AppleICUForce24HourTime")), run(listOf("defaults", "read", "-g", "AppleICUForce12HourTime")))
            !desktop.split(':').any { it.equals("GNOME", ignoreCase = true) } -> null
            flatpak -> gnome(portal("org.gnome.desktop.interface", "clock-format"))
            else -> gnome(run(listOf("gsettings", "get", "org.gnome.desktop.interface", "clock-format")))
        }
    } catch (_: Exception) {
        last
    }

    /** `sShortTime    REG_SZ    HH:mm`: a capital H is the 24-hour clock, a small h the 12-hour one. */
    internal fun windows(reply: String?): Boolean? {
        val format = reply?.lineSequence()?.firstOrNull { "sShortTime" in it }?.substringAfter("REG_SZ", "")?.trim()
        if (format.isNullOrEmpty()) return null
        val unquoted = format.replace(Regex("'[^']*'"), "")
        return when {
            'H' in unquoted -> true
            'h' in unquoted -> false
            else -> null
        }
    }

    /** Each switch reads 1 when it is on; with neither, the clock follows the region. */
    internal fun mac(force24: String?, force12: String?): Boolean? = when {
        force24?.trim() == "1" -> true
        force12?.trim() == "1" -> false
        else -> null
    }

    /** `'24h'` or `'12h'` from gsettings, or the same without quotes from the portal. */
    internal fun gnome(reply: String?): Boolean? = when (reply?.trim()?.trim('\'')) {
        "24h" -> true
        "12h" -> false
        else -> null
    }

    /**
     * What [command] prints, or null when it says no, as `reg` and `defaults` do for a value that
     * isn't set. Throws when the command can't be started or takes more than two seconds.
     */
    private fun output(command: List<String>): String? {
        val process = ProcessBuilder(command).redirectError(ProcessBuilder.Redirect.DISCARD).start()
        try {
            // Each answer is one short line, well within what the pipe holds before the program has to wait.
            if (!process.waitFor(2, TimeUnit.SECONDS)) throw IOException("${command.first()} didn't answer in time")
            return process.inputStream.bufferedReader().readText().takeIf { process.exitValue() == 0 }
        } finally {
            process.destroyForcibly()
            val _ = runCatching {
                process.outputStream.close()
                process.inputStream.close()
            }
        }
    }

    @Volatile
    private var settings: SettingsPortal? = null

    /** One connection to the portal for as long as it works, opened at the first question. */
    private fun portalSetting(namespace: String, key: String): String? {
        val portal = settings ?: synchronized(this) { settings ?: SettingsPortal.connect().also { settings = it } }
        return try {
            portal.string(namespace, key)
        } catch (e: Exception) {
            // Connect again next time, in case the bus went away.
            settings = null
            portal.close()
            throw e
        }
    }
}
