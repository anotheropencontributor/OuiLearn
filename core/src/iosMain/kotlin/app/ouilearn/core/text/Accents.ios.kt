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

@file:OptIn(kotlinx.cinterop.BetaInteropApi::class)

package app.ouilearn.core.text

import platform.Foundation.NSString
import platform.Foundation.create
import platform.Foundation.decomposedStringWithCanonicalMapping
import platform.Foundation.precomposedStringWithCanonicalMapping

// Canonical decomposition splits « é » into e and a combining acute accent; the marks then go.
actual fun stripAccents(text: String): String =
    NSString.create(string = text).decomposedStringWithCanonicalMapping.filterNot { it.category == CharCategory.NON_SPACING_MARK }

actual fun composeAccents(text: String): String = NSString.create(string = text).precomposedStringWithCanonicalMapping
