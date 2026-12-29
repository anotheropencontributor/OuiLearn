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

package app.ouilearn.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * How a computer's window draws its pages: [zoom] times as large, tiles and icons with their text, and
 * the text another [text] times. [chosen] is the part of the zoom that comes from **App size**.
 */
@Immutable
data class PageZoom(val zoom: Float, val text: Float, val chosen: Float) {
    companion object {
        /**
         * For a [window] at the desktop's own scale and the learner's [size]. A window larger than a
         * laptop's shows its pages larger, not only emptier. Where a size would leave a page less room than
         * a small phone or a low window has, the zoom stops there, and only the text grows on. A [bar] at the
         * window's top grows with the pages and leaves them the rest.
         */
        fun of(window: DpSize, size: Float, bar: Dp = 0.dp): PageZoom {
            if (window.width <= 0.dp || window.height <= 0.dp) return PageZoom(1f, minOf(size, LARGEST_TEXT), 1f)
            val fit = fit(DpSize(window.width, window.height - bar))
            val wanted = fit * size
            val room = minOf(window.width / LEAST.width, window.height / (LEAST.height + bar)).coerceAtLeast(1f)
            val zoom = minOf(wanted, room)
            return PageZoom(zoom, (wanted / zoom).coerceAtMost(LARGEST_TEXT), zoom / fit)
        }

        /**
         * The [size] that keeps letters as large as they were before the pages were fitted to a large [window],
         * for someone who had made them larger. A size of 100% or less isn't theirs, or is as they want it.
         */
        fun kept(window: DpSize, size: Float): Float = if (size <= 1f) size else (size / fit(window) * 20).roundToInt().coerceAtLeast(20) / 20f

        private fun fit(window: DpSize) = steps(minOf(window.width / LAPTOP.width, window.height / LAPTOP.height)).coerceIn(1f, LARGEST_FIT)

        /** In steps of 5%, so that the text doesn't change with every pixel while the window is resized. */
        private fun steps(scale: Float) = floor(scale * 20 + 0.01f) / 20

        private val LAPTOP = DpSize(1536.dp, 816.dp)
        private val LEAST = DpSize(360.dp, 500.dp)
        private const val LARGEST_FIT = 1.5f
    }
}

/** Set where the app is a computer's window, whose **App size** enlarges the pages and not only their text. */
val LocalPageZoom = staticCompositionLocalOf<PageZoom?> { null }

/** The limits of **App text size**, and the larger one of **App size** on a computer. */
const val SMALLEST_TEXT = 0.85f
const val LARGEST_TEXT = 1.4f
const val LARGEST_PAGES = 1.75f
