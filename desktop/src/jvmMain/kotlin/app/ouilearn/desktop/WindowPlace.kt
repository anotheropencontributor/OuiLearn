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

/**
 * Where the window was and how big, in the screen's units (dp), kept between runs. [x] and [y] are
 * null until the window has been placed, and then it opens centred.
 */
data class WindowPlace(val x: Int?, val y: Int?, val width: Int, val height: Int, val maximized: Boolean) {
    /**
     * This place made to fit the [screens] there are now: at least the minimum size, no bigger than
     * the largest screen, and centred again when its title bar wouldn't be on any of them (a monitor
     * unplugged since, say), so the window can always be grabbed.
     */
    fun fitted(screens: List<Rectangle>): WindowPlace {
        val largest = screens.maxByOrNull { it.width.toLong() * it.height }
        val w = width.coerceAtMost(largest?.width ?: width).coerceAtLeast(MIN_WIDTH)
        val h = height.coerceAtMost(largest?.height ?: height).coerceAtLeast(MIN_HEIGHT)
        if (x == null || y == null) return copy(width = w, height = h)
        val titleBar = Rectangle(x + GRAB, y, (w - 2 * GRAB).coerceAtLeast(1), TITLE_BAR)
        val reachable = screens.any { it.intersects(titleBar) }
        return if (reachable) copy(width = w, height = h) else WindowPlace(null, null, w, h, maximized)
    }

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
        val DEFAULT = WindowPlace(null, null, 1280, 820, false)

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
