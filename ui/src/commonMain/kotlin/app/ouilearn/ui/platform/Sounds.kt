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

package app.ouilearn.ui.platform

import app.ouilearn.data.Settings

/** The moments that get a sound, each with its loudness before the learner's own volume. */
enum class Sound(val volume: Float) {
    /** A right answer: two soft notes, a fifth apart. */
    Correct(0.8f),
    /** The end of a lesson or a round of practice. */
    Done(0.8f),
    /** The daily goal, or a new best streak. */
    Goal(0.9f),
}

/**
 * Short, soft sounds for the moments that matter. They play only when the learner turned them on,
 * at the volume they chose.
 */
interface Sounds {
    fun play(sound: Sound, settings: Settings)

    /** Plays [Sound.Correct] at [volume], for the volume setting, even when other sounds are muted. */
    fun preview(volume: Float)
}
