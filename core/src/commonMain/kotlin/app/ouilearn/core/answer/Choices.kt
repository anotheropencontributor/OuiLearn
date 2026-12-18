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

package app.ouilearn.core.answer

import kotlin.random.Random

/**
 * The order multiple-choice answers are shown in. The hand-written lessons, texts and Common mistakes
 * list the right answer first, so showing them as written would give it away. [key] names the
 * question on screen: the same key gives the same order (a turned phone keeps it), and a question
 * asked again under a new key gets a new one.
 */
object Choices {
    fun order(choices: List<String>, key: String): List<String> = choices.shuffled(Random(key.hashCode()))
}
