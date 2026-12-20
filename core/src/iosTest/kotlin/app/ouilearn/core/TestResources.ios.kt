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

@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package app.ouilearn.core

import app.ouilearn.core.backup.toByteArray
import platform.Foundation.NSData
import platform.Foundation.dataWithContentsOfFile

actual fun testResource(path: String): ByteArray =
    checkNotNull(NSData.dataWithContentsOfFile("$TEST_RESOURCES/$path")) { "missing test resource $path" }.toByteArray()
