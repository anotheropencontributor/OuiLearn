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

package app.ouilearn.ui.components

import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier

/** Past this many stops the marks run together into a dotted line, so the track shows none. */
private const val MAX_MARKED_STEPS = 13

/**
 * A slider that moves in [steps] stops across [range]. The caller keeps [value] and updates it
 * from [onValueChange]; [onValueChangeFinished] runs when the finger lifts.
 */
@Composable
fun StepSlider(
    value: Float,
    steps: Int,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state = remember(steps, range) { SliderState(value, steps, range) }
    state.value = value
    Slider(
        state = state,
        modifier = modifier,
        onValueChange = onValueChange,
        onValueChangeFinished = onValueChangeFinished,
        track = {
            if (steps > MAX_MARKED_STEPS) {
                SliderDefaults.Track(sliderState = it, drawTick = { _, _ -> })
            } else {
                SliderDefaults.Track(sliderState = it)
            }
        },
    )
}
