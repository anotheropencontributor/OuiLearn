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

package app.ouilearn.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Saves the progress stores' small changes in the background, one at a time and in the order they
 * were made, so a tap never waits for the disk and an older state can never overwrite a newer one.
 *
 * Each save writes its store's whole state as it is when the save runs, so running it again is
 * harmless. A save that fails (a full disk, say) is kept and tried again after the next save, and
 * by [flush], until it works: a store that changes once and then fails to save would otherwise
 * lose that change when the app closes. [unsaved] says whether any store is waiting on a retry.
 *
 * A change that must be saved with others in one transaction (a restore, a reset, renamed IDs)
 * runs through [exclusive].
 */
class ProgressWriter(scope: CoroutineScope) {
    private val queue = Channel<Job>(Channel.UNLIMITED)

    /** The newest failed save of each store, in the order they failed. Only the queue's loop touches it. */
    private val failed = LinkedHashMap<String, suspend () -> Unit>()

    private val _unsaved = MutableStateFlow(false)

    /** True while a store has a change that couldn't be saved yet and is waiting to be tried again. */
    val unsaved: StateFlow<Boolean> = _unsaved.asStateFlow()

    private class Job(val store: String?, val block: suspend () -> Unit)

    init {
        scope.launch {
            for (job in queue) {
                if (job.store == null) {
                    // An exclusive block or a flush: retry what failed first, so it runs after
                    // every earlier save and a flush only returns once those are written too.
                    retryFailed()
                    withContext(NonCancellable) { job.block() }
                } else if (run(job.store, job.block)) {
                    retryFailed()
                }
            }
        }
    }

    /** Runs one save. A failure is kept for a retry instead of stopping the saves after it. */
    private suspend fun run(store: String, block: suspend () -> Unit): Boolean {
        val saved = try {
            withContext(NonCancellable) { block() }
            true
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            false
        }
        if (saved) failed.remove(store) else failed[store] = block
        _unsaved.value = failed.isNotEmpty()
        return saved
    }

    private suspend fun retryFailed() {
        for ((store, block) in failed.entries.toList()) {
            if (!run(store, block)) return
        }
    }

    /**
     * Queues a save of [store]'s state. [block] reads the store's state when it runs, so the newest
     * state is what gets saved; a newer save of the same store replaces an older failed one.
     */
    fun write(store: String, block: suspend () -> Unit) {
        queue.trySend(Job(store, block))
    }

    /**
     * Runs [block] once every save queued before it is done, with no other save in between, and
     * returns what it returns. A restore, a reset or renamed IDs go through here: they write the
     * tables themselves and read them back before any later save runs.
     */
    suspend fun <R> exclusive(block: suspend () -> R): R {
        val result = CompletableDeferred<R>()
        queue.send(
            Job(null) {
                try {
                    result.complete(block())
                } catch (e: Throwable) {
                    result.completeExceptionally(e)
                }
            },
        )
        return result.await()
    }

    /** Waits until every save queued so far has run, trying again any that failed before. */
    suspend fun flush() = exclusive { }
}
