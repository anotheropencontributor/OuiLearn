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

package app.ouilearn.core.text

import java.text.Normalizer

private val MARKS = Regex("\\p{Mn}+")

actual fun stripAccents(text: String): String =
    MARKS.replace(Normalizer.normalize(text, Normalizer.Form.NFD), "")

actual fun composeAccents(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFC)
