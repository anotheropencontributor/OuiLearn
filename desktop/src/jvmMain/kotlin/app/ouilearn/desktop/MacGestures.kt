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

import app.ouilearn.ui.components.PinchSteps
import java.lang.reflect.InvocationHandler
import java.lang.reflect.Proxy
import javax.swing.JComponent
import kotlin.math.sign

/**
 * A pinch on a Mac's trackpad changes the App text size, as two fingers do on a tablet. macOS gives
 * a pinch to the window as a magnification, which Java passes on only to the gesture listeners of
 * `com.apple.eawt.event`, so Compose never sees it. That package is in the Mac's Java alone and is
 * not exported, so it is reached by name, and the Mac launcher exports it to the app
 * (`--add-exports` in desktop/build.gradle.kts).
 *
 * Calls [onSteps] on the AWT thread with the sizes to go up, or down below zero, for each pinch on
 * [root] or anything inside it. Returns how to stop listening, or null where the package can't be
 * reached (not a Mac, or a launcher without the export), and then nothing changes: Cmd and
 * scrolling still do.
 */
internal fun listenForPinch(root: JComponent, onSteps: (Int) -> Unit): (() -> Unit)? {
    val pinch = MagnifySteps()
    return try {
        val utilities = Class.forName("com.apple.eawt.event.GestureUtilities")
        val listenerType = Class.forName("com.apple.eawt.event.GestureListener")
        val magnifier = Class.forName("com.apple.eawt.event.MagnificationListener")
        val phases = Class.forName("com.apple.eawt.event.GesturePhaseListener")
        val magnification = Class.forName("com.apple.eawt.event.MagnificationEvent").getMethod("getMagnification")
        val add = utilities.getMethod("addGestureListenerTo", JComponent::class.java, listenerType)
        val remove = utilities.getMethod("removeGestureListenerFrom", JComponent::class.java, listenerType)
        val handler = InvocationHandler { proxy, method, args ->
            when (method.name) {
                "magnify" -> {
                    val steps = pinch.steps(magnification.invoke(args[0]) as Double, System.currentTimeMillis())
                    if (steps != 0) onSteps(steps)
                    null
                }
                "gestureBegan", "gestureEnded" -> {
                    pinch.rest()
                    null
                }
                // Java keeps its listeners in a list, which finds this one again with equals.
                "equals" -> proxy === args?.get(0)
                "hashCode" -> System.identityHashCode(proxy)
                "toString" -> "OuiLearn pinch"
                else -> null
            }
        }
        val listener = Proxy.newProxyInstance(MagnifySteps::class.java.classLoader, arrayOf(magnifier, phases), handler)
        add.invoke(null, root, listener)
        fun() { remove.invoke(null, root, listener) }
    } catch (_: ReflectiveOperationException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    } catch (_: SecurityException) {
        null
    }
}

/**
 * Turns a trackpad's pinch into steps of text size with the tablet's [PinchSteps]: macOS reports
 * each moment of a pinch as a change of scale, and the scale they add up to stands for the distance
 * between the fingers. A pause, or a new gesture, starts again from where the size is.
 */
internal class MagnifySteps {
    private val pinch = PinchSteps(slop = 0f)
    private var scale = 1f
    private var last = Long.MIN_VALUE

    /** A gesture began or ended: what is left of the last one doesn't count towards the next. */
    fun rest() {
        pinch.rest()
        scale = 1f
        pinch.steps(scale)
    }

    /** The steps to take for a change of [magnification] (0.1 is a tenth bigger) at [time] in milliseconds. */
    fun steps(magnification: Double, time: Long): Int {
        if (last == Long.MIN_VALUE || time - last > PAUSE_MS) rest()
        last = time
        scale = (scale * (1 + magnification.toFloat())).coerceAtLeast(MIN_SCALE)
        return pinch.steps(scale)
    }

    private companion object {
        const val PAUSE_MS = 400L
        const val MIN_SCALE = 0.01f
    }
}

/**
 * Cmd and scrolling on a Mac, one size for each notch of a wheel. macOS can report a wheel's slow
 * notch as a tenth of a line, and a trackpad or a Magic Mouse as many small scrolls that run on after
 * the fingers lift, so adding up the distance, as on Linux and Windows, would take ten notches for
 * one size on a wheel and run through every size on a trackpad. Java rounds each of the Mac's
 * scrolls to whole lines, never less than one for a wheel; each scroll that moves counts one size,
 * and no more than one every [GAP_MS].
 */
internal class MacScrollZoom {
    private var last = Long.MIN_VALUE

    /** The steps to take for a scroll of [lines] whole lines at [time] in milliseconds: scrolling up makes the text bigger. */
    fun steps(lines: Int, time: Long): Int {
        if (lines == 0 || (last != Long.MIN_VALUE && time - last < GAP_MS)) return 0
        last = time
        return -lines.sign
    }

    private companion object {
        const val GAP_MS = 100L
    }
}
