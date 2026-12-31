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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.window.ApplicationScope
import androidx.compose.ui.window.Notification
import androidx.compose.ui.window.Tray
import androidx.compose.ui.window.rememberTrayState
import java.awt.AWTEvent
import java.awt.EventQueue
import java.awt.KeyboardFocusManager
import java.awt.MenuItem
import java.awt.PopupMenu
import java.awt.SystemTray
import java.awt.Toolkit
import java.awt.TrayIcon
import java.awt.Window
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.awt.event.WindowEvent
import java.awt.image.BaseMultiResolutionImage
import java.awt.image.BufferedImage
import java.util.concurrent.atomic.AtomicReference
import javax.imageio.ImageIO
import javax.swing.SwingUtilities
import kotlin.concurrent.thread
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

/** The tray icon's sizes in resources/tray, drawn by tools/make_desktop_icons.py (TRAY_SIZES there). */
val TRAY_SIZES = listOf(16, 20, 22, 24, 32, 40, 44, 48, 64)

/** By when a window that opens in front has the keyboard. */
private const val KEYBOARD_WAIT_MS = 3_000L

/** The tray icon at each of [TRAY_SIZES], smallest first. */
fun trayImages(): List<BufferedImage> = TRAY_SIZES.map { size ->
    DesktopApp::class.java.getResourceAsStream("/tray/ouilearn-$size.png")!!.use { ImageIO.read(it) }
}

/**
 * OuiLearn's tray icon with [entries] as its menu; a click on the icon calls [onOpen]. On Linux it is
 * offered over D-Bus where a tray host reads it ([StatusNotifierTray]: Plasma, or GNOME with the
 * AppIndicator extension), so it keeps its transparency and clicks arrive; elsewhere, and where no
 * such host runs, it is Java's own tray icon.
 */
@Composable
fun ApplicationScope.AppTray(notifier: Notifier, entries: List<TrayEntry>, onOpen: () -> Unit) {
    val os = System.getProperty("os.name").orEmpty()
    when {
        os.startsWith("Windows") -> WindowsTray(notifier, entries, onOpen)
        os.startsWith("Linux") -> LinuxTray(notifier, entries, onOpen)
        else -> JavaTray(notifier, entries, onOpen)
    }
}

@Composable
private fun ApplicationScope.LinuxTray(notifier: Notifier, entries: List<TrayEntry>, onOpen: () -> Unit) {
    val open by rememberUpdatedState(onOpen)
    val latest by rememberUpdatedState(entries)
    val tray = remember { AtomicReference<StatusNotifierTray?>() }
    // Null while asking the session bus, which happens off the window's thread.
    var native by remember { mutableStateOf<Boolean?>(null) }
    DisposableEffect(Unit) {
        val lock = Any()
        var gone = false
        thread(isDaemon = true, name = "OuiLearn tray") {
            val shown = StatusNotifierTray.show(trayImages(), onActivate = { SwingUtilities.invokeLater { open() } })
            synchronized(lock) {
                if (gone) {
                    shown?.close()
                } else {
                    tray.set(shown)
                    SwingUtilities.invokeLater { native = shown != null }
                }
            }
        }
        onDispose {
            synchronized(lock) {
                gone = true
                tray.getAndSet(null)?.close()
            }
        }
    }
    when (native) {
        true -> {
            val labels = entries.map { it.label }
            LaunchedEffect(labels) {
                tray.get()?.setMenu(
                    labels.mapIndexed { index, label ->
                        TrayEntry(label) { SwingUtilities.invokeLater { latest.getOrNull(index)?.onClick?.invoke() } }
                    },
                )
            }
        }
        false -> {
            // Java's icon is in a small window, which takes the keyboard from the app's own as it opens. That
            // does no harm once something in the app's window has it, or while another app does.
            var settled by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                withTimeoutOrNull(KEYBOARD_WAIT_MS) {
                    while (KeyboardFocusManager.getCurrentKeyboardFocusManager().focusOwner == null) delay(50)
                }
                settled = true
            }
            if (settled) {
                JavaTray(notifier, entries, onOpen)
                // Placed after the icon, so that its window is there.
                DisposableEffect(Unit) {
                    val keyboard = KeyboardLeftToApp()
                    keyboard.start()
                    onDispose { keyboard.stop() }
                }
            }
        }
        null -> {}
    }
}

/**
 * Windows runs a tray icon's action on a double click, and Java's tray icon only offers that; this
 * one also opens OuiLearn on a single left click, as Windows apps' tray icons do.
 */
@Composable
private fun WindowsTray(notifier: Notifier, entries: List<TrayEntry>, onOpen: () -> Unit) {
    val open by rememberUpdatedState(onOpen)
    val latest by rememberUpdatedState(entries)
    val menu = remember { PopupMenu() }
    DisposableEffect(Unit) {
        // Each size drawn for it, so Windows picks the one for the screen's scale rather than shrinking a big one.
        val icon = TrayIcon(BaseMultiResolutionImage(*trayImages().toTypedArray()), "OuiLearn", menu).apply {
            addMouseListener(object : MouseAdapter() {
                override fun mouseClicked(event: MouseEvent) {
                    if (event.button == MouseEvent.BUTTON1) open()
                }
            })
            // A click on one of the icon's notification balloons arrives as its action.
            addActionListener { open() }
        }
        val added = runCatching { SystemTray.getSystemTray().add(icon) }.isSuccess
        if (added) notifier.viaTray = { title, text -> icon.displayMessage(title, text, TrayIcon.MessageType.NONE) }
        onDispose {
            notifier.viaTray = null
            if (added) SystemTray.getSystemTray().remove(icon)
        }
    }
    val labels = entries.map { it.label }
    LaunchedEffect(labels) {
        menu.removeAll()
        labels.forEachIndexed { index, label ->
            if (label == null) {
                menu.addSeparator()
            } else {
                menu.add(MenuItem(label).apply { addActionListener { latest.getOrNull(index)?.onClick?.invoke() } })
            }
        }
    }
}

@Composable
private fun ApplicationScope.JavaTray(notifier: Notifier, entries: List<TrayEntry>, onOpen: () -> Unit) {
    val state = rememberTrayState()
    DisposableEffect(state) {
        notifier.viaTray = { title, text -> state.sendNotification(Notification(title, text, Notification.Type.None)) }
        onDispose { notifier.viaTray = null }
    }
    Tray(
        icon = remember { BitmapPainter(trayImages().first { it.width == 32 }.toComposeImageBitmap()) },
        state = state,
        tooltip = "OuiLearn",
        onAction = onOpen,
        menu = {
            entries.forEach { entry ->
                if (entry.label == null) Separator() else Item(entry.label, onClick = entry.onClick)
            }
        },
    )
}

/**
 * Keeps the window that Java's tray icon is in from being the one that keys go to. Java must not even hear
 * that it was given the keyboard: it would refuse, and then count the next short loss of the keyboard in
 * the app's own window as a real one. The first text field after a start lost its cursor to that.
 */
private class KeyboardLeftToApp : EventQueue() {
    fun start() {
        Window.getWindows().filter(::holdsTrayIcon).forEach { it.focusableWindowState = false }
        Toolkit.getDefaultToolkit().systemEventQueue.push(this)
    }

    fun stop() = pop()

    override fun dispatchEvent(event: AWTEvent) {
        if (event is WindowEvent && event.id == WindowEvent.WINDOW_GAINED_FOCUS && holdsTrayIcon(event.window)) return
        super.dispatchEvent(event)
    }

    private fun holdsTrayIcon(window: Window) = window.javaClass.name.endsWith("XTrayIconEmbeddedFrame")
}
