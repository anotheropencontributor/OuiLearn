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

import app.ouilearn.ui.components.SteadyTime
import java.awt.Component
import java.awt.Container
import org.jetbrains.skiko.SkiaLayer
import org.jetbrains.skiko.SkikoRenderDelegate

/** What Skia draws the pages on, one for a window. */
internal fun skiaLayers(within: Component): List<SkiaLayer> =
    listOfNotNull(within as? SkiaLayer) + (within as? Container)?.components.orEmpty().flatMap(::skiaLayers)

/** Has the animations of [window] run by a [SteadyTime] instead of the real one, as on Android. */
internal fun steadyAnimations(window: Container) {
    for (layer in skiaLayers(window)) {
        val pages = layer.renderDelegate ?: continue
        val time = SteadyTime(SteadyTime.SLOWEST_SCREEN)
        layer.renderDelegate = SkikoRenderDelegate { canvas, width, height, real -> pages.onRender(canvas, width, height, time.at(real)) }
    }
}
