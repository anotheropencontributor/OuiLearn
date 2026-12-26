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

package app.ouilearn.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.junit.rules.ExternalResource

/**
 * The main thread for a test: one thread, as in the app. A test that runs on it too, with
 * `runBlocking(Dispatchers.Main)`, never sees a view model halfway through a change. Give every view model
 * to [model], and call [stopModels] before closing the database.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MainThread : ExternalResource() {
    private lateinit var thread: Thread
    private val executor: ExecutorService = Executors.newSingleThreadExecutor { Thread(it, "main thread of a test").also { made -> thread = made } }
    private val models = mutableListOf<ViewModel>()

    private val dispatcher = object : CoroutineDispatcher() {
        override fun isDispatchNeeded(context: CoroutineContext) = Thread.currentThread() !== thread

        override fun dispatch(context: CoroutineContext, block: Runnable) = executor.execute(block)
    }

    override fun before() {
        executor.submit {}.get()
        Dispatchers.setMain(dispatcher)
    }

    /** A view model that still runs asks for the main dispatcher, which fails whichever test changes it at that moment. */
    override fun after() {
        runBlocking { stopModels() }
        Dispatchers.resetMain()
        executor.shutdown()
    }

    /** Has [stopModels] stop [model] too. */
    fun <T : ViewModel> model(model: T): T = model.also { models += it }

    /** Before the database closes, which crashes the tests when a view model is still reading from it. */
    suspend fun stopModels() {
        models.forEach { it.viewModelScope.coroutineContext.job.cancelAndJoin() }
        models.clear()
    }
}

/** Waits for [condition] on the [MainThread], and lets the change that brought it end. */
suspend fun <T> StateFlow<T>.settled(condition: (T) -> Boolean): T {
    withTimeout(30_000) { first(condition) }
    yield()
    return value
}
