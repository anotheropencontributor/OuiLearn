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

import androidx.datastore.core.IOException
import androidx.sqlite.SQLiteException
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.onTimeout
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.withContext

/** Runs a change the learner made. The app's is [ProgressWriter], which keeps one that can't be saved. */
interface Saver {
    /**
     * Runs [block], one transaction or one file, and returns what it returns. It may run again after a
     * failure, with `again` set. A change that adds something then first looks whether it is there.
     */
    suspend fun <R> save(block: suspend (again: Boolean) -> R): R

    /** Runs a change once, where nothing can show a failure or try again. It finishes even if the caller stops. */
    object Once : Saver {
        override suspend fun <R> save(block: suspend (again: Boolean) -> R): R = withContext(NonCancellable) { block(false) }
    }
}

/**
 * The one place every change the learner makes is saved from: answers, marks, notes, their own cards
 * and settings through [save], and the progress stores through [write]. Saves run one at a time, in
 * the order they were made, and go on when the screen that asked for them closes.
 *
 * A change that can't be saved, on a full disk say, is kept in memory and tried again with the next
 * one, every [RETRY_MILLIS], and by [retry], which the learner can ask for. [unsaved] says so
 * meanwhile. A change made after it waits its turn, so an older one can never land on top of it.
 *
 * A change that must be saved with others in one transaction (a restore, a reset, renamed IDs)
 * runs through [exclusive].
 */
class ProgressWriter(scope: CoroutineScope) : Saver {
    private val queue = Channel<Request>(Channel.UNLIMITED)

    /** The newest failed save of each store, in the order they failed. Only the queue's loop touches it. */
    private val failed = LinkedHashMap<String, suspend () -> Unit>()

    /** Changes that couldn't be saved, and those made since, oldest first. Only the queue's loop touches it. */
    private val held = ArrayDeque<Change<*>>()

    /** Why the last failed save failed. */
    private var problem: Throwable? = null

    private val _unsaved = MutableStateFlow(false)

    /** True while a change couldn't be saved yet and is waiting to be tried again. */
    val unsaved: StateFlow<Boolean> = _unsaved.asStateFlow()

    private sealed interface Request

    private class StoreState(val store: String, val block: suspend () -> Unit) : Request

    private class Change<R>(private val block: suspend (again: Boolean) -> R) : Request {
        val result = CompletableDeferred<R>()
        private var tried = false

        /** Runs the change. A storage failure comes back, and anything else goes to the caller. */
        suspend fun run(): Exception? {
            val value = try {
                block(tried)
            } catch (e: Throwable) {
                tried = true
                // An Error goes to the caller too: thrown here, it would stop every later save.
                if (e is Exception && isStorageFailure(e)) return e
                result.completeExceptionally(e)
                return null
            }
            result.complete(value)
            return null
        }
    }

    private class Exclusive(val replacesAll: Boolean, val run: suspend () -> Boolean, val refuse: (Throwable) -> Unit) : Request

    private class Retry(val saved: CompletableDeferred<Boolean>) : Request

    init {
        scope.launch {
            while (true) {
                val request = next()
                // A save that calls another one runs it as part of itself: waiting for it would never end.
                withContext(NonCancellable + InSave) { handle(request) }
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private suspend fun next(): Request? =
        if (!_unsaved.value) queue.receive() else select {
            queue.onReceive { it }
            onTimeout(RETRY_MILLIS) { null }
        }

    private suspend fun handle(request: Request?) {
        when (request) {
            null -> saveWaiting()
            is Retry -> {
                saveWaiting()
                request.saved.complete(!_unsaved.value)
            }
            is StoreState -> if (runStore(request.store, request.block)) saveWaiting()
            is Change<*> -> {
                held += request
                saveWaiting()
            }
            is Exclusive -> {
                saveWaiting()
                val waiting = problem
                if (waiting != null && !request.replacesAll) {
                    request.refuse(waiting)
                } else if (request.run() && request.replacesAll) {
                    forgetWaiting()
                }
            }
        }
    }

    /** Runs one store's save. A failure is kept for a retry instead of stopping the saves after it. */
    private suspend fun runStore(store: String, block: suspend () -> Unit): Boolean {
        try {
            block()
            failed.remove(store)
        } catch (e: Throwable) {
            failed[store] = block
            problem = e
        }
        report()
        return store !in failed
    }

    /** Tries what is waiting again, in order, up to the first change that still fails. */
    private suspend fun saveWaiting() {
        while (held.isNotEmpty()) {
            val failure = held.first().run()
            if (failure != null) {
                problem = failure
                break
            }
            held.removeFirst()
        }
        report()
        for ((store, block) in failed.entries.toList()) {
            if (!runStore(store, block)) return
        }
    }

    /** Drops what is waiting, once a restore or a reset has replaced what it would have changed. */
    private fun forgetWaiting() {
        failed.clear()
        held.forEach { it.result.cancel() }
        held.clear()
        report()
    }

    private fun report() {
        val waiting = failed.isNotEmpty() || held.isNotEmpty()
        if (!waiting) problem = null
        _unsaved.value = waiting
    }

    /**
     * Saves one change and waits until it is saved, however long that takes. If the caller stops
     * waiting, because its screen closed say, the change is still saved.
     */
    override suspend fun <R> save(block: suspend (again: Boolean) -> R): R {
        if (currentCoroutineContext()[Key] != null) return block(false)
        val change = Change(block)
        queue.trySend(change)
        return change.result.await()
    }

    /**
     * Queues a save of [store]'s state. [block] reads the store's state when it runs, so the newest
     * state is what gets saved; a newer save of the same store replaces an older failed one.
     */
    fun write(store: String, block: suspend () -> Unit) {
        queue.trySend(StoreState(store, block))
    }

    /**
     * Runs [block] once every save queued before it is done, with no other save in between, and
     * returns what it returns. Renamed IDs, a restore and a reset go through here: they write the
     * tables themselves and read them back before any later save runs.
     *
     * With a change still waiting to be saved, [block] would work from tables that miss it, so this
     * fails as that change did. With [replacesAll], for a restore or a reset, [block] runs, and once
     * it has worked, what was waiting is dropped.
     */
    suspend fun <R> exclusive(replacesAll: Boolean = false, block: suspend () -> R): R {
        val result = CompletableDeferred<R>()
        val run: suspend () -> Boolean = {
            try {
                val value = block()
                result.complete(value)
                true
            } catch (e: Throwable) {
                result.completeExceptionally(e)
                false
            }
        }
        queue.send(Exclusive(replacesAll, run) { result.completeExceptionally(it) })
        return result.await()
    }

    /** Waits until every save queued so far has run, and tries those that failed again. True if all are saved. */
    suspend fun retry(): Boolean {
        val saved = CompletableDeferred<Boolean>()
        queue.send(Retry(saved))
        return saved.await()
    }

    private object InSave : AbstractCoroutineContextElement(Key)

    private object Key : CoroutineContext.Key<InSave>

    companion object {
        /** How often a change that couldn't be saved is tried again without anyone asking. */
        const val RETRY_MILLIS = 15_000L

        private const val FULL = 13

        /** SQLite's numbers for a database that is damaged, and for a file that isn't one. */
        private val DAMAGE_CODES = setOf(11, 26)

        /** SQLite's own numbers for a database that can't be written now and may be later. */
        private val STORAGE_CODES = setOf(
            5, // busy
            6, // locked
            8, // read-only
            10, // input or output error
            FULL,
            14, // can't be opened
        )

        /** SQLite's error number, as both Android's SQLite and the bundled one write it in the message. */
        private val CODE = Regex("""code:? (\d+)""")

        /**
         * SQLite takes a whole transaction back by itself when the storage fails under it. The rollback that
         * follows then finds nothing to do, and its error is thrown in place of the first one.
         */
        private const val TAKEN_BACK = "no transaction is active"

        /**
         * Whether [e] comes from the storage, a full disk above all, so that the same change can work
         * later. Any other failure is a mistake in the app and must show as one.
         */
        internal fun isStorageFailure(e: Throwable): Boolean = comesFrom(e) {
            it is IOException || code(it) in STORAGE_CODES || (it is SQLiteException && TAKEN_BACK in it.message.orEmpty())
        }

        /** Whether [e] is SQLite's error for a full disk. */
        internal fun isFull(e: Throwable): Boolean = comesFrom(e) { code(it) == FULL }

        /** Whether SQLite found the database damaged. */
        internal fun isDamage(e: Throwable): Boolean = comesFrom(e) { code(it)?.let(::isDamageCode) == true }

        /** Whether SQLite's error number [code] stands for a damaged database. */
        internal fun isDamageCode(code: Int): Boolean = code and 0xff in DAMAGE_CODES

        private fun code(e: Throwable): Int? =
            // The low byte is the kind of error; the rest says more about it.
            if (e is SQLiteException) CODE.find(e.message.orEmpty())?.groupValues?.get(1)?.toIntOrNull()?.and(0xff) else null

        /** Whether [test] holds for [e], for what caused it, or for an error it hid. */
        private fun comesFrom(e: Throwable, test: (Throwable) -> Boolean): Boolean = when {
            e is CancellationException -> false
            test(e) -> true
            else -> e.suppressedExceptions.any { comesFrom(it, test) } || e.cause?.takeIf { it !== e }?.let { comesFrom(it, test) } == true
        }
    }
}
