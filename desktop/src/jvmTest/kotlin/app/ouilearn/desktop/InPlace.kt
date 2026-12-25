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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.test.setMain
import kotlin.coroutines.CoroutineContext

/**
 * The main dispatcher of tests that run the whole app: everything runs where it is, as with
 * Dispatchers.Unconfined. That one throws when it is asked to dispatch.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal object InPlace : CoroutineDispatcher() {
    override fun isDispatchNeeded(context: CoroutineContext) = false
    override fun dispatch(context: CoroutineContext, block: Runnable) = block.run()

    private val set by lazy { Dispatchers.setMain(this) }

    /**
     * Makes this the main dispatcher for the rest of the run. A page just left can still end its work after
     * its test, and setting the main dispatcher while something uses it fails the test that sets it. So no
     * test gives it back.
     */
    fun useAsMain() = set
}
