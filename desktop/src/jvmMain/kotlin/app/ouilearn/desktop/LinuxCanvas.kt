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

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import java.awt.Container
import java.lang.reflect.Method

/**
 * Has Linux clear the part of the window that Skia draws on while there is nothing on it yet. Skiko turns
 * that off for good, since the pages would flicker while the window is resized. Until the first page is
 * drawn, that part then shows whatever was in memory, or black.
 *
 * Java can only choose this as the window is made, so [clearedWith] and [kept] reach into it. The packages
 * open that part of Java to the app. Without that, or on another Java, Skiko's way stays.
 */
internal class LinuxCanvas private constructor(
    private val display: Long,
    private val background: Method,
    private val pixmap: Method,
    private val lock: Method,
    private val unlock: Method,
) {
    /** From now on the system fills what it shows of [window] anew with [ground]. */
    fun clearedWith(window: Container, ground: Color) = each(window) { background.invoke(null, display, it, ground.toArgb().toLong() and 0xFFFFFFFF) }

    /** From now on the system leaves what is drawn in [window] alone. */
    fun kept(window: Container) = each(window) { pixmap.invoke(null, display, it, 0L) }

    private fun each(window: Container, act: (id: Long) -> Unit) {
        for (layer in skiaLayers(window)) if (layer.isDisplayable) {
            lock.invoke(null)
            try {
                act(layer.contentHandle)
            } finally {
                unlock.invoke(null)
            }
        }
    }

    companion object {
        /** Comes before the first window. Null where Skiko's way stays. */
        val opened: LinuxCanvas? by lazy {
            if (!System.getProperty("os.name").orEmpty().startsWith("Linux")) return@lazy null
            try {
                val calls = Class.forName("sun.awt.X11.XlibWrapper")
                fun call(name: String) = calls.getDeclaredMethod(name, Long::class.java, Long::class.java, Long::class.java).apply { isAccessible = true }
                val display = Class.forName("sun.awt.X11.XToolkit").getMethod("getDisplay").invoke(null) as Long
                val toolkit = Class.forName("sun.awt.SunToolkit")
                // Tried once, since a Java that keeps them to itself says so only now.
                val lock = toolkit.getMethod("awtLock")
                val unlock = toolkit.getMethod("awtUnlock")
                lock.invoke(null)
                unlock.invoke(null)
                LinuxCanvas(display, call("XSetWindowBackground"), call("XSetWindowBackgroundPixmap"), lock, unlock).also {
                    // The first is what Skiko sets the second by as it loads, which may have been before.
                    System.setProperty("skiko.rendering.noerasebackground", "false")
                    System.setProperty("sun.awt.noerasebackground", "false")
                }
            } catch (_: ReflectiveOperationException) {
                null
            } catch (_: RuntimeException) {
                null
            } catch (_: LinkageError) {
                null
            }
        }
    }
}
