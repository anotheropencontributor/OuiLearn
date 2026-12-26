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

import kotlin.concurrent.Volatile
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Lists worked out from the cards, each kept until the cards change. Working one out takes a moment on a
 * phone, so a screen that opens again finds it ready.
 */
internal class KeptLists {
    private val _changes = MutableStateFlow(0L)

    /** How often the cards have changed, for a page that stays open and reads its lists again. */
    val changes: StateFlow<Long> = _changes.asStateFlow()
    private val lists = ArrayList<Kept<*>>()

    fun <T : Any> list(): Kept<T> = Kept<T>().also { lists += it }

    /** Forgets every list, once a change to the cards is saved. One being worked out meanwhile is never read from here. */
    fun clear() {
        _changes.update { it + 1 }
        lists.forEach { it.clear() }
    }

    inner class Kept<T : Any> internal constructor() {
        private inner class Held(val value: T, val key: Any?, val asOf: Long)

        @Volatile
        private var held: Held? = null
        private val lock = Mutex()

        /** The list if it is there already, whatever it was made for. */
        fun current(): T? = held?.takeIf { it.asOf == changes.value }?.value

        /**
         * The list for [key], worked out by [make] in [context] if it isn't kept. Screens that open together
         * wait for the same one. It is kept before going back to the caller, so a page that closes
         * meanwhile doesn't throw the work away. One made as the cards changed goes to its caller only:
         * the word finder is too big to stay in memory unread.
         */
        suspend fun get(key: Any? = null, context: CoroutineContext = Dispatchers.Default, make: suspend () -> T): T =
            find(key) ?: lock.withLock {
                find(key) ?: withContext(context) {
                    val asOf = changes.value
                    make().also { if (asOf == changes.value) held = Held(it, key, asOf) }
                }
            }

        fun clear() {
            held = null
        }

        private fun find(key: Any?): T? = held?.takeIf { it.key == key && it.asOf == changes.value }?.value
    }
}
