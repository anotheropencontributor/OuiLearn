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

import java.awt.GraphicsEnvironment

/**
 * What a Linux desktop's scaling still lacks after Java's. Java draws an X11 window at whole scales only, so
 * at 125, 150, or 175% it stays at 100%, and at 250% at 200%. The app makes up the rest itself.
 */
internal object LinuxScale {
    /** How much bigger the app draws itself, 1 where nothing is lacking. Asked once Compose has started. */
    val rest: Float by lazy {
        val drawn = runCatching {
            GraphicsEnvironment.getLocalGraphicsEnvironment().defaultScreenDevice.defaultConfiguration.defaultTransform.scaleX
        }.getOrDefault(1.0)
        rest(System.getProperty("os.name").orEmpty(), System.getProperty("sun.java2d.uiScale"), System.getenv("GDK_SCALE"), drawn.toFloat())
    }

    /**
     * [asked] is the desktop's scale, Xft.dpi over 96, which Compose's library leaves in a Java property as it
     * starts. It writes 1 there where the desktop sets none, also over a [gdkScale] that Java would follow.
     */
    fun rest(os: String, asked: String?, gdkScale: String?, drawn: Float): Float {
        if (!os.startsWith("Linux") || drawn <= 0f) return 1f
        val dpi = asked?.toFloatOrNull() ?: return 1f
        val wanted = if (dpi > 1f) dpi else gdkScale?.toFloatOrNull() ?: dpi
        return (wanted / drawn).coerceIn(1f, MOST)
    }

    private const val MOST = 2f
}
