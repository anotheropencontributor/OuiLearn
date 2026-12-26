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

import app.ouilearn.core.progress.IdTable
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LookUpsTest {
    private val file = File(Files.createTempDirectory("looked-up").toFile(), "looked_up.json")
    private val scopes = ArrayList<CoroutineScope>()
    private val kept = MutableStateFlow(LookUpsKept.Week)
    private val looks = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    private var now = START

    private fun open(): LookUps {
        scopes.forEach { it.cancel() }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO).also(scopes::add)
        return LookUps(FileKeyValueStore(file.path), kept, scope, looks) { now }
    }

    @After
    fun close() = scopes.forEach { it.cancel() }

    private fun card(id: String) = LookedUp(LookedUpKind.Card, id)

    private suspend fun LookUps.look(vararg ids: String) = ids.forEach { record(card(it)).join() }

    private suspend fun LookUps.words(): List<String> = current.filterNotNull().first().map { it.word }

    private suspend fun LookUps.until(vararg words: String) = withTimeout(5_000) { current.first { it?.map(LookedUp::word) == words.toList() } }

    @Test
    fun theLastWordComesFirstAndEachIsThereOnce() = runBlocking {
        val list = open()
        assertEquals(emptyList<String>(), list.words())
        list.look("chat", "chien", "chat")
        assertEquals(listOf("chat", "chien"), list.words())
        list.record(LookedUp(LookedUpKind.Grammar, "chat")).join()
        list.record(LookedUp(LookedUpKind.Glossary, "point", "not at all")).join()
        list.record(LookedUp(LookedUpKind.Glossary, "point", "a stitch")).join()
        assertEquals(listOf("point", "point", "chat", "chat", "chien"), open().words())
    }

    @Test
    fun twoQuickLookUpsKeepTheirOrder() = runBlocking {
        val list = open()
        (1..50).map { list.record(card("$it")) }.forEach { it.join() }
        assertEquals((50 downTo 1).map { "$it" }, list.words())
    }

    @Test
    fun aWordGoesAfterAWeek() = runBlocking {
        val list = open()
        list.look("chat")
        now += 3 * DAY
        list.look("chien")
        now += 4 * DAY - 1
        assertEquals(listOf("chien", "chat"), open().words())
        now += 1
        assertEquals(listOf("chien"), open().words())
        assertFalse("chat" in file.readText())
        // Looking it up again starts its week again.
        val again = open()
        again.look("chien")
        now += 6 * DAY
        assertEquals(listOf("chien"), open().words())
        now += 400 * DAY
        assertEquals(emptyList<String>(), open().words())
        assertFalse("chien" in file.readText())
    }

    @Test
    fun aWordAlsoGoesWhileTheAppStaysOpen() = runBlocking<Unit> {
        val list = open()
        list.look("chat")
        now += 7 * DAY
        looks.emit(Unit)
        list.until()
    }

    @Test
    fun aClockThatIsChangedNeitherKeepsAWordForYearsNorDropsIt() = runBlocking {
        val right = now
        now = right + 1_000 * DAY
        open().look("chat")
        now = right
        assertEquals(listOf("chat"), open().words())
        now = right + 7 * DAY
        assertEquals(emptyList<String>(), open().words())

        // A device that starts in 1970 until it finds the time.
        now = right
        open().look("chien")
        now = 5 * DAY
        val lost = open()
        assertEquals(listOf("chien"), lost.words())
        lost.look("oiseau")
        now = right + DAY
        assertEquals(listOf("oiseau", "chien"), open().words())
        now = right + 7 * DAY
        assertEquals(listOf("oiseau"), open().words())
        now = right + 8 * DAY
        assertEquals(emptyList<String>(), open().words())
    }

    @Test
    fun keepingNothingDeletesTheListAndRecordsNothing() = runBlocking {
        val list = open()
        list.look("chat")
        kept.value = LookUpsKept.None
        list.until()
        assertFalse("chat" in file.readText())
        list.look("chien")
        assertEquals(emptyList<String>(), list.words())
        assertFalse("chien" in file.readText())
        kept.value = LookUpsKept.Week
        assertEquals(emptyList<String>(), open().words())
    }

    @Test
    fun keptUntilClearedAWordStays() = runBlocking {
        kept.value = LookUpsKept.UntilCleared
        val list = open()
        list.look("chat")
        now += 400 * DAY
        list.look("chien")
        assertEquals(listOf("chien", "chat"), open().words())
        // A week again drops what is older.
        kept.value = LookUpsKept.Week
        assertEquals(listOf("chien"), open().words())
    }

    @Test
    fun oneWordOrAllCanGoAndComeBack() = runBlocking {
        val list = open()
        for (id in listOf("chat", "chien", "oiseau")) {
            now += 1_000
            list.look(id)
        }
        val dog = list.current.value!!.filter { it.word == "chien" }
        list.remove(dog).join()
        assertEquals(listOf("oiseau", "chat"), open().words())
        val after = open()
        after.putBack(dog)
        assertEquals(listOf("oiseau", "chien", "chat"), after.words())

        val all = after.current.value!!
        after.clear()
        assertEquals(emptyList<String>(), after.words())
        assertFalse("chat" in file.readText())
        now += 1_000
        after.look("chat")
        after.putBack(all)
        assertEquals(listOf("chat", "oiseau", "chien"), after.words())
    }

    @Test
    fun renamedCardsStayInTheList() = runBlocking {
        val list = open()
        list.look("old", "new", "chat", "older")
        list.record(LookedUp(LookedUpKind.Grammar, "old")).join()
        list.rename(IdTable(renamed = mapOf("old" to "new", "older" to "newer")))
        assertEquals(listOf("old", "newer", "chat", "new"), open().words())
    }

    @Test
    fun whatCantBeReadIsLeftOut() = runBlocking {
        fun stored(text: String) = FileKeyValueStore(file.path).edit { putString(LookUps.KEY, text) }
        stored("""[{"kind":"Card","word":"chat","at":$now,"later":1},{"kind":"Picture","word":"x","at":$now},7,{"kind":"Card"},{"kind":"Card","word":"chat","at":$now}]""")
        assertEquals(listOf("chat"), open().words())
        for (damaged in listOf("", "{}", "[", "null")) {
            stored(damaged)
            assertEquals(damaged, emptyList<String>(), open().words())
        }
        file.writeText("not a file of ours")
        assertEquals(emptyList<String>(), open().words())
    }

    @Test
    fun theListIsNullUntilItIsRead() = runBlocking {
        val list = LookUps(FileKeyValueStore(file.path), MutableSharedFlow(), CoroutineScope(SupervisorJob()).also(scopes::add))
        assertNull(list.current.value)
        assertTrue(file.exists().not())
    }

    private companion object {
        const val DAY = 86_400_000L

        /** 1 January 2026. */
        const val START = 20_454 * DAY
    }
}
