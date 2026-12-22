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

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Runnable
import kotlin.coroutines.CoroutineContext

/**
 * The main dispatcher of tests that run the whole app: everything runs where it is, as with
 * Dispatchers.Unconfined. That one throws when it is asked to dispatch, which happens when a page
 * just left ends its work while one test gives the main dispatcher back and the next one sets it.
 * The next test then failed for it.
 */
internal object InPlace : CoroutineDispatcher() {
    override fun isDispatchNeeded(context: CoroutineContext) = false
    override fun dispatch(context: CoroutineContext, block: Runnable) = block.run()
}
