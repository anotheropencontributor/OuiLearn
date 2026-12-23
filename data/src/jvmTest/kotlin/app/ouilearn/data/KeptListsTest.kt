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

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

class KeptListsTest {
    private val kept = KeptLists()
    private val list = kept.list<String>()
    private var made = 0

    private suspend fun get(key: Any? = null) = list.get(key) { "${++made} for $key" }

    @Test
    fun aListIsMadeOnceUntilTheCardsChange() = runBlocking {
        assertNull(list.current())
        assertEquals("1 for null", get())
        assertEquals("1 for null", get())
        assertEquals("1 for null", list.current())
        kept.clear()
        assertNull(list.current())
        assertEquals("2 for null", get())
    }

    @Test
    fun anotherKeyMakesItAgain() = runBlocking {
        assertEquals("1 for France", get("France"))
        assertEquals("2 for Quebec", get("Quebec"))
        assertEquals("2 for Quebec", get("Quebec"))
    }

    @Test
    fun screensThatOpenTogetherWaitForTheSameList() = runBlocking {
        val go = CompletableDeferred<Unit>()
        val asked = List(5) {
            async {
                list.get {
                    go.await()
                    "${++made}"
                }
            }
        }
        go.complete(Unit)
        assertEquals(List(5) { "1" }, asked.awaitAll())
    }

    /** The next page finds the list ready, though the one that asked for it closed before it was done. */
    @Test
    fun aListIsKeptWhenThePageThatAskedForItCloses() = runBlocking {
        val started = CompletableDeferred<Unit>()
        val page = launch(Dispatchers.Default) {
            list.get {
                started.complete(Unit)
                while (currentCoroutineContext().isActive) Thread.sleep(1)
                "made"
            }
        }
        started.await()
        page.cancelAndJoin()
        assertEquals("made", list.current())
    }

    @Test
    fun aListMadeWhileTheCardsChangeIsNotKept() = runBlocking {
        val old = list.get {
            kept.clear()
            "old"
        }
        assertEquals("old", old)
        assertNull(list.current())
        assertEquals("1 for null", get())
    }

    @Test
    fun clearingOneListLeavesTheOthers() = runBlocking {
        val other = kept.list<String>()
        get()
        other.get { "other" }
        list.clear()
        assertNull(list.current())
        assertEquals("other", other.current())
    }
}
