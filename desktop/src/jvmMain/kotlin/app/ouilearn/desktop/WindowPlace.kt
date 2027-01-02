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

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import app.ouilearn.data.KeyValueStore
import java.awt.Dimension
import java.awt.Insets
import java.awt.Rectangle
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Where the window was and how big, in the screen's units (dp), kept between runs. [x] and [y] are
 * null until the window has been placed, and then it opens centred.
 */
data class WindowPlace(val x: Int?, val y: Int?, val width: Int, val height: Int, val maximized: Boolean) {
    /**
     * This place made to fit the usable part of the [screens] there are now: at least [smallest], no
     * bigger than the largest screen, and centred again when its title bar wouldn't be on any of them (a monitor
     * unplugged since, say), so the window can always be grabbed. It is moved wholly onto its screen when its
     * size had to change or less than half of it would show, as after a change of scale. A window that opens centred leaves
     * some of the screen around it, so that a maximised one is seen to get smaller when it is restored.
     */
    fun fitted(screens: List<Rectangle>, scale: Float = 1f): WindowPlace {
        val largest = screens.maxByOrNull { it.width.toLong() * it.height }
        val least = smallest(screens, scale)
        val w = width.coerceAtMost(largest?.width ?: width).coerceAtLeast(least.width)
        val h = height.coerceAtMost(largest?.height ?: height).coerceAtLeast(least.height)
        if (x == null || y == null) return centred(w, h, largest, least)
        val titleBar = Rectangle(x + GRAB, y, (w - 2 * GRAB).coerceAtLeast(1), TITLE_BAR)
        if (screens.none { it.intersects(titleBar) }) return centred(w, h, largest, least)
        val window = Rectangle(x, y, w, h)
        val shown = screens.sumOf { it.areaOf(window) }
        val resized = maxOf(abs(w - width), abs(h - height)) > GRAB
        if (!resized && shown * 2 >= w.toLong() * h) return copy(width = w, height = h)
        val screen = screens.maxBy { it.areaOf(window) }
        return copy(
            x = x.coerceAtMost(screen.x + screen.width - w).coerceAtLeast(screen.x),
            y = y.coerceAtMost(screen.y + screen.height - h).coerceAtLeast(screen.y),
            width = w,
            height = h,
        )
    }

    private fun Rectangle.areaOf(window: Rectangle): Long =
        intersection(window).run { if (isEmpty) 0 else width.toLong() * height }

    /**
     * This place for a window that is maximised over [window] now: the same one on the screen it was on, or
     * as far into another screen as it was into that one, so the next start opens where the learner left it.
     * The first of the [screens] is the main one, where a window that was never placed opens anyway.
     */
    fun onScreenOf(window: Rectangle, screens: List<Rectangle>): WindowPlace {
        fun screenOf(place: Rectangle) = screens.firstOrNull { it.contains(place.centerX, place.centerY) }
        val now = screenOf(window) ?: return this
        val before = if (x == null || y == null) screens.first() else screenOf(Rectangle(x, y, width, height))
        if (now == before) return this
        val right = (now.width - width).coerceAtLeast(0)
        val down = (now.height - height).coerceAtLeast(0)
        val fromLeft = if (x == null || before == null) right / 2 else x - before.x
        val fromTop = if (y == null || before == null) down / 2 else y - before.y
        return copy(x = now.x + fromLeft.coerceIn(0, right), y = now.y + fromTop.coerceIn(0, down))
    }

    /** The room for the pages in this window on these [screens], without its title bar and menus, where the app draws itself [scale] times as big. */
    fun pageRoom(screens: List<Rectangle>, scale: Float = 1f): DpSize {
        val screen = if (x == null || y == null) screens.firstOrNull() else screens.firstOrNull { it.contains(x + width / 2, y + height / 2) } ?: screens.firstOrNull()
        val window = if (maximized && screen != null) screen.size else Dimension(width, height)
        return DpSize((window.width / scale).dp, (window.height / scale).dp - BARS)
    }

    private fun centred(width: Int, height: Int, screen: Rectangle?, least: Dimension) = WindowPlace(
        null,
        null,
        width.coerceAtMost(screen?.run { this.width * CENTRED_TENTHS / 10 } ?: width).coerceAtLeast(least.width),
        height.coerceAtMost(screen?.run { this.height * CENTRED_TENTHS / 10 } ?: height).coerceAtLeast(least.height),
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
        /**
         * The smallest window, narrow enough to stand beside another on a laptop. Below 600 it has a phone's
         * tab bar at the bottom.
         */
        const val MIN_WIDTH = 500
        const val MIN_HEIGHT = 480

        /** A phone's width. Even half of a very small screen is no narrower. */
        const val PHONE_WIDTH = 360

        /** The smallest window on these [screens], where the app draws itself [scale] times as big: no wider than half of any, and never taller. */
        fun smallest(screens: List<Rectangle>, scale: Float = 1f): Dimension {
            val half = screens.minOfOrNull { it.width / 2 } ?: Int.MAX_VALUE
            val tall = screens.minOfOrNull { it.height } ?: Int.MAX_VALUE
            return Dimension(
                (MIN_WIDTH * scale).roundToInt().coerceAtMost(half).coerceAtLeast((PHONE_WIDTH * scale).roundToInt()),
                (MIN_HEIGHT * scale).roundToInt().coerceAtMost(tall),
            )
        }

        /**
         * [screen] without its [bars]. Some of Linux's window managers name a wrong room for windows, down to
         * none at all, so one that leaves less than half of the screen isn't believed.
         */
        fun usable(screen: Rectangle, bars: Insets): Rectangle {
            val left = Rectangle(screen.x + bars.left, screen.y + bars.top, screen.width - bars.left - bars.right, screen.height - bars.top - bars.bottom)
            return if (left.width * 2 < screen.width || left.height * 2 < screen.height) screen else left
        }

        /** The first start fills the screen, and this is the size the window is restored to. */
        val DEFAULT = WindowPlace(null, null, 1280, 820, true)

        private const val CENTRED_TENTHS = 9
        private const val TITLE_BAR = 32
        private const val GRAB = 48
        private val BARS = 60.dp
        private const val KEY_X = "window_x"
        private const val KEY_Y = "window_y"
        private const val KEY_WIDTH = "window_width"
        private const val KEY_HEIGHT = "window_height"
        private const val KEY_MAXIMIZED = "window_maximized"

        fun read(store: KeyValueStore, scale: Float = 1f): WindowPlace = WindowPlace(
            x = store.string(KEY_X)?.toIntOrNull(),
            y = store.string(KEY_Y)?.toIntOrNull(),
            width = store.string(KEY_WIDTH)?.toIntOrNull() ?: (DEFAULT.width * scale).roundToInt(),
            height = store.string(KEY_HEIGHT)?.toIntOrNull() ?: (DEFAULT.height * scale).roundToInt(),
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
