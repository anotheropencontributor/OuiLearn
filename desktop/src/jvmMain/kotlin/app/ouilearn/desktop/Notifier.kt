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

import java.awt.SystemTray
import java.awt.TrayIcon
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.desktop_open
import javax.swing.SwingUtilities
import org.jetbrains.compose.resources.getString

/**
 * Shows a reminder as a desktop notification, by the system's usual route, and opens OuiLearn when
 * it is clicked ([onClick]). On Linux it goes to the notification service over D-Bus (KDE, GNOME and
 * the Flatpak's portal all answer it) on a connection kept open, so the click comes back; where there
 * is no such connection, a one-off gdbus command shows it without the click. On Windows it is a
 * balloon from the tray icon, OuiLearn's own while it shows ([viaTray]) or a short-lived one. On macOS
 * it is a Notification Center banner from osascript; macOS counts it as Script Editor's, so a click
 * opens that instead, which only the native notification API of a signed app would change.
 */
class Notifier(private val os: String = System.getProperty("os.name").orEmpty()) : AutoCloseable {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val windows = os.startsWith("Windows")
    private val linux = !windows && !os.startsWith("Mac")

    /** What a click on a notification does: bring the window back. */
    @Volatile
    var onClick: () -> Unit = {}

    /** Set on Windows while OuiLearn's tray icon is showing; a click on its balloon reaches the icon. */
    @Volatile
    var viaTray: ((title: String, text: String) -> Unit)? = null

    private val connection = lazy {
        if (linux) DbusNotifications.connect(onClick = { SwingUtilities.invokeLater { onClick() } }) else null
    }
    private val bus by connection

    /** Shows [text] under [title]. A [reminder] takes the place of the one before it. */
    fun show(title: String, text: String, reminder: Boolean = false) {
        if (windows) {
            viaTray?.let { return it(title, text) }
            if (SystemTray.isSupported()) balloon(title, text)
            return
        }
        scope.launch {
            if (bus?.show(title, text, getString(Res.string.desktop_open), reminder) == true) return@launch
            val command = command(os, title, text) ?: return@launch
            val _ = runCatching { ProcessBuilder(command).redirectErrorStream(true).start().waitFor() }
        }
    }

    /** Takes a Linux desktop's last reminder away, once the learner has come to the app. */
    fun clearReminder() {
        if (connection.isInitialized()) scope.launch { bus?.clearReminder() }
    }

    private fun balloon(title: String, text: String) {
        val image = Notifier::class.java.getResourceAsStream("/ouilearn.png")?.use { ImageIO.read(it) }
            ?: BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB)
        val icon = TrayIcon(image, "OuiLearn").apply {
            isImageAutoSize = true
            // Windows sends a click on the balloon to the icon it came from.
            addActionListener { onClick() }
        }
        try {
            SystemTray.getSystemTray().add(icon)
            icon.displayMessage(title, text, TrayIcon.MessageType.NONE)
        } catch (_: Exception) {
            return
        }
        scope.launch {
            delay(15_000)
            SystemTray.getSystemTray().remove(icon)
        }
    }

    override fun close() {
        if (connection.isInitialized()) bus?.close()
    }

    companion object {
        /** The app's ID, the same as on Android; the Flatpak names its icon and its menu entry after it. */
        const val APP_ID = "io.github.anotheropencontributor.ouilearn"

        /**
         * The icon and the menu entry a Linux desktop knows the app by. The .deb and the .rpm keep theirs in the
         * folder they install, under the names jpackage gives them; [launcher] is where they started the app from.
         */
        fun linuxNames(launcher: String? = System.getProperty("jpackage.app-path")): Pair<String, String> {
            val icon = launcher?.let { File(it).parentFile?.resolveSibling("lib/OuiLearn.png") }
            val entry = icon?.resolveSibling("ouilearn-OuiLearn.desktop")
            return if (icon != null && entry != null && icon.isFile && entry.isFile) icon.path to entry.nameWithoutExtension else APP_ID to APP_ID
        }

        /** The command that shows the notification on [os], or null where a tray balloon does it. */
        fun command(os: String, title: String, text: String): List<String>? = when {
            os.startsWith("Windows") -> null
            os.startsWith("Mac") -> listOf(
                "osascript",
                "-e", "on run argv",
                "-e", "display notification (item 2 of argv) with title (item 1 of argv)",
                "-e", "end run",
                title,
                text,
            )
            else -> listOf(
                "gdbus", "call", "--session",
                "--dest", "org.freedesktop.Notifications",
                "--object-path", "/org/freedesktop/Notifications",
                "--method", "org.freedesktop.Notifications.Notify",
                variant("OuiLearn"), "0", variant(linuxNames().first), variant(title), variant(text), "[]", "{}", "-1",
            )
        }

        /** [text] as a GVariant string, the form gdbus reads its arguments in. */
        fun variant(text: String): String = "'" + text.replace("\\", "\\\\").replace("'", "\\'") + "'"
    }
}
