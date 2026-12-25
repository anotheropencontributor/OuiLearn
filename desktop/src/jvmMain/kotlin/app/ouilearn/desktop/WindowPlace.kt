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

import app.ouilearn.data.KeyValueStore
import java.awt.Rectangle
import kotlin.math.abs

/**
 * Where the window was and how big, in the screen's units (dp), kept between runs. [x] and [y] are
 * null until the window has been placed, and then it opens centred.
 */
data class WindowPlace(val x: Int?, val y: Int?, val width: Int, val height: Int, val maximized: Boolean) {
    /**
     * This place made to fit the [screens] there are now: at least the minimum size, no bigger than
     * the largest screen, and centred again when its title bar wouldn't be on any of them (a monitor
     * unplugged since, say), so the window can always be grabbed. A window that opens centred leaves
     * some of the screen around it, so that a maximised one is seen to get smaller when it is restored.
     */
    fun fitted(screens: List<Rectangle>): WindowPlace {
        val largest = screens.maxByOrNull { it.width.toLong() * it.height }
        val w = width.coerceAtMost(largest?.width ?: width).coerceAtLeast(MIN_WIDTH)
        val h = height.coerceAtMost(largest?.height ?: height).coerceAtLeast(MIN_HEIGHT)
        if (x == null || y == null) return centred(w, h, largest)
        val titleBar = Rectangle(x + GRAB, y, (w - 2 * GRAB).coerceAtLeast(1), TITLE_BAR)
        val reachable = screens.any { it.intersects(titleBar) }
        return if (reachable) copy(width = w, height = h) else centred(w, h, largest)
    }

    private fun centred(width: Int, height: Int, screen: Rectangle?) = WindowPlace(
        null,
        null,
        width.coerceAtMost(screen?.run { this.width * CENTRED_TENTHS / 10 } ?: width).coerceAtLeast(MIN_WIDTH),
        height.coerceAtMost(screen?.run { this.height * CENTRED_TENTHS / 10 } ?: height).coerceAtLeast(MIN_HEIGHT),
        maximized,
    )

    fun save(store: KeyValueStore) = store.edit {
        if (x != null && y != null) {
            putString(KEY_X, x.toString())
            putString(KEY_Y, y.toString())
        }
        putString(KEY_WIDTH, width.toString())
        putString(KEY_HEIGHT, height.toString())
        putBoolean(KEY_MAXIMIZED, maximized)
    }

    companion object {
        /** The smallest window, wide enough that the desktop always has the side rail rather than a phone's tab bar. */
        const val MIN_WIDTH = 760
        const val MIN_HEIGHT = 560

        /** The first start fills the screen, and this is the size the window is restored to. */
        val DEFAULT = WindowPlace(null, null, 1280, 820, true)

        private const val CENTRED_TENTHS = 9
        private const val TITLE_BAR = 32
        private const val GRAB = 48
        private const val KEY_X = "window_x"
        private const val KEY_Y = "window_y"
        private const val KEY_WIDTH = "window_width"
        private const val KEY_HEIGHT = "window_height"
        private const val KEY_MAXIMIZED = "window_maximized"

        fun read(store: KeyValueStore): WindowPlace = WindowPlace(
            x = store.string(KEY_X)?.toIntOrNull(),
            y = store.string(KEY_Y)?.toIntOrNull(),
            width = store.string(KEY_WIDTH)?.toIntOrNull() ?: DEFAULT.width,
            height = store.string(KEY_HEIGHT)?.toIntOrNull() ?: DEFAULT.height,
            maximized = store.boolean(KEY_MAXIMIZED, DEFAULT.maximized),
        )
    }
}

/**
 * What to put right once the window has opened, on Linux. Java guesses the width of a window's
 * frame until the window manager has drawn one, so the window opens a few pixels off the size asked
 * for. Kept as it was, that would add up from start to start. GNOME's window manager also leaves a
 * window that asks to open maximised at its smaller size.
 */
internal class OpenedWindow(private val asked: WindowPlace) {
    private var maximize = asked.maximized
    private var resize = true

    /** Whether to maximise the window, asked when it has first come to rest; [maximized] is how it opened. */
    fun maximizeAgain(maximized: Boolean): Boolean {
        val again = maximize && !maximized
        maximize = false
        return again
    }

    /** Whether to give a window of [width] and [height] the size asked for, the first time it is neither maximised nor full screen. */
    fun resizeAgain(width: Int, height: Int): Boolean {
        if (!resize) return false
        resize = false
        val off = maxOf(abs(width - asked.width), abs(height - asked.height))
        return off in 1..FRAME
    }

    private companion object {
        /** More than Java can be off by. A bigger difference is the learner's own doing, or the window manager's. */
        const val FRAME = 60
    }
}
