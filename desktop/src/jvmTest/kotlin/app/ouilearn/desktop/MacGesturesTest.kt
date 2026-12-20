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

import app.ouilearn.ui.platform.commandIsMeta
import java.awt.GraphicsEnvironment
import java.awt.Window
import javax.swing.JFrame
import javax.swing.JPanel
import javax.swing.SwingUtilities
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.Assume.assumeFalse
import org.junit.Assume.assumeTrue

/** A pinch on a Mac's trackpad and Cmd and scrolling, which change the App text size there. */
class MacGesturesTest {

    @Test
    fun aTrackpadPinchStepsAsATabletPinchDoes() {
        // macOS sends a pinch as small changes of scale; a tenth bigger altogether is one size.
        val pinch = MagnifySteps()
        assertEquals(listOf(0, 0, 0, 0, 1), List(5) { i -> pinch.steps(0.02, 1_000L + i * 16) })
        // Each size is a tenth on from the last, as on a tablet: 1.1 then 1.21.
        assertEquals(listOf(0, 0, 0, 0, 1), List(5) { i -> pinch.steps(0.02, 1_100L + i * 16) })
        // Fingers coming together within the same pinch go back down.
        assertEquals(-1, pinch.steps(-0.1, 1_200))

        // A big change at once takes as many sizes as a tablet would.
        assertEquals(2, MagnifySteps().steps(0.25, 2_000))
        assertEquals(-2, MagnifySteps().steps(-0.2, 2_000))

        // A pause starts a new pinch, so what was left of the last one doesn't tip it.
        val paused = MagnifySteps()
        assertEquals(0, paused.steps(0.08, 3_000))
        assertEquals(0, paused.steps(0.08, 3_500))
        assertEquals(1, paused.steps(0.03, 3_516))
        // And so does the start of a gesture, which macOS reports.
        val began = MagnifySteps()
        assertEquals(0, began.steps(0.08, 4_000))
        began.rest()
        assertEquals(0, began.steps(0.08, 4_016))
    }

    @Test
    fun cmdAndScrollingStepsOneSizeForEachScroll() {
        val zoom = MacScrollZoom()
        // Java gives a Mac's wheel at least a line for each notch; up is bigger.
        assertEquals(1, zoom.steps(-1, 1_000))
        assertEquals(-1, zoom.steps(1, 1_200))
        // A scroll of many lines is still one size, and the next one within a tenth of a second
        // counts for nothing, so a trackpad's flick doesn't run through every size.
        assertEquals(-1, zoom.steps(12, 1_400))
        assertEquals(0, zoom.steps(3, 1_450))
        assertEquals(0, zoom.steps(0, 1_600))
        assertEquals(-1, zoom.steps(2, 1_600))
    }

    @Test
    fun elsewhereThereIsNoPinchToListenFor() {
        assumeFalse(commandIsMeta())
        assertNull(listenForPinch(JPanel()) {})
    }

    /**
     * On a Mac, a pinch reaches the listener through the same call macOS makes into Java for one,
     * anywhere in the window, and no longer once it has stopped listening.
     */
    @Test
    fun onAMacAPinchInTheWindowReachesTheListener() {
        assumeTrue(commandIsMeta())
        assumeFalse(GraphicsEnvironment.isHeadless())
        var steps = 0
        lateinit var frame: JFrame
        SwingUtilities.invokeAndWait {
            frame = JFrame()
            frame.contentPane.add(JPanel())
            frame.setSize(400, 300)
            frame.validate()
        }
        val stop = assertNotNull(listenForPinch(frame.rootPane) { steps += it }, "the gesture listeners can't be reached")
        try {
            val fromMacOs = Class.forName("com.apple.eawt.event.GestureHandler").getDeclaredMethod(
                "handleGestureFromNative",
                Window::class.java, Int::class.javaPrimitiveType, Double::class.javaPrimitiveType,
                Double::class.javaPrimitiveType, Double::class.javaPrimitiveType, Double::class.javaPrimitiveType,
            ).apply { isAccessible = true }
            val magnify = 3
            fun pinch(at: Pair<Double, Double>, magnification: Double) {
                fromMacOs.invoke(null, frame, magnify, at.first, at.second, magnification, 0.0)
                SwingUtilities.invokeAndWait {}
            }
            pinch(200.0 to 150.0, 0.12)
            pinch(200.0 to 150.0, 0.12)
            assertEquals(2, steps)
            // Over the title bar too, and back down.
            pinch(200.0 to 5.0, -0.3)
            assertTrue(steps < 2, "$steps steps")
            val before = steps
            stop()
            pinch(200.0 to 150.0, 0.5)
            assertEquals(before, steps)
        } finally {
            SwingUtilities.invokeAndWait { frame.dispose() }
        }
    }
}
