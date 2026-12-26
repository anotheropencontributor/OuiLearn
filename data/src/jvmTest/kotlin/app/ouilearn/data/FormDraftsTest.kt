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

import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FormDraftsTest {
    private val folder = Files.createTempDirectory("drafts").toFile()
    private val file = File(folder, "form_drafts.json")
    private val scope = CoroutineScope(Dispatchers.Default)
    private var time = 1L

    private fun drafts() = FormDrafts(FileKeyValueStore(file.path), scope, retryMillis = 50) { time++ }

    private fun FormDrafts.waitingNow() = runBlocking { waiting.first() }

    private fun fields(term: String) = mapOf("term" to term)

    @After
    fun tidy() {
        scope.cancel()
        folder.deleteRecursively()
    }

    @Test
    fun aDraftIsThereAfterTheAppWasKilled() {
        val long = "Bonjour à tous,\n« Ça va ? » \"\\\n".repeat(9_000)
        val first = drafts()
        first.open(FormKind.Text).write("Bonjour", mapOf("text" to long, "level" to ""))
        // Nothing closes the page or the app here.
        assertTrue(first.saveNow())

        val again = drafts()
        val draft = again.waitingNow().single()
        assertFalse(draft.left)
        assertEquals(long, draft.fields["text"])
        assertEquals(draft, again.open(FormKind.Text).found)
        // While its page is open, nothing else offers it.
        assertEquals(emptyList<FormDraft>(), again.waitingNow())
        assertNull(again.open(FormKind.Text).found)
        assertNull(again.open(FormKind.Card).found)
    }

    @Test
    fun itIsWrittenWithoutBeingAsked() {
        val page = drafts().open(FormKind.Card)
        page.write("chat", fields("chat"))
        page.write("chaton", fields("chaton"))
        val until = System.currentTimeMillis() + 10_000
        while (System.currentTimeMillis() < until && !(file.exists() && "chaton" in file.readText())) Thread.sleep(20)
        assertEquals("chaton", drafts().waitingNow().single().name)
    }

    @Test
    fun nothingIsLeftOfWhatWasSavedOrThrownAway() {
        val drafts = drafts()
        val page = drafts.open(FormKind.Card)
        page.write("chat", fields("chat"))
        page.done()
        // The page may still be sliding away.
        page.write("chat", fields("chat"))
        page.close()
        val other = drafts.open(FormKind.Card)
        other.write("chien", fields("chien"))
        other.drop()
        other.close()
        assertTrue(drafts.saveNow())
        assertEquals(emptyList<FormDraft>(), drafts().waitingNow())
    }

    @Test
    fun eachPageFindsItsOwnDraft() {
        val drafts = drafts()
        fun left(of: String?, given: String?, term: String) = drafts.open(FormKind.Card, of, given).run {
            assertNull(found)
            write(term, fields(term))
            leave()
            close()
        }
        left(null, "chat", "chat")
        left("custom-1", null, "un chien")
        left(null, "oiseau", "oiseau")
        assertEquals("chat", drafts.open(FormKind.Card, given = "chat").found?.name)
        assertEquals("un chien", drafts.open(FormKind.Card, of = "custom-1").found?.name)
        assertNull(drafts.open(FormKind.Card, of = "custom-2").found)
        assertNull(drafts.open(FormKind.Card, given = "souris").found)
        assertEquals("oiseau", drafts.open(FormKind.Card).found?.name)
    }

    @Test
    fun anEmptyPageTakesFirstWhatTheAppWasClosedOver() {
        val drafts = drafts()
        val cut = drafts.open(FormKind.Card)
        cut.write("cut", fields("cut"))
        cut.close()
        val left = drafts.open(FormKind.Card, given = "left")
        left.write("left", fields("left"))
        assertTrue(left.leave()!!.left)
        left.close()
        assertEquals("cut", drafts.open(FormKind.Card).found?.name)
        val again = drafts.open(FormKind.Card)
        assertEquals("left", again.found?.name)
        // On its page once more, so an app closed now closes over it.
        assertFalse(again.draft!!.left)
    }

    /** A page slides away for a moment after it is left, and the next one can open before it is gone. */
    @Test
    fun aPageOpenedWhileTheOneBeforeSlidesAwayHasItsDraft() {
        val drafts = drafts()
        val before = drafts.open(FormKind.Card)
        before.write("chat", fields("chat"))
        before.leave()
        val after = drafts.open(FormKind.Card)
        assertEquals("chat", after.found?.name)
        after.write("chaton", fields("chaton"))
        // What the first page still does is of no account.
        before.write("chat", fields("chat"))
        before.drop()
        before.close()
        assertEquals("chaton", after.draft?.name)
        after.close()
        assertEquals("chaton", drafts.waitingNow().single().name)
    }

    @Test
    fun aPageMadeAgainFindsItsDraftByItsId() {
        val first = drafts()
        val old = first.open(FormKind.Card)
        old.write("old", fields("old"))
        first.open(FormKind.Card).write("new", fields("new"))
        first.saveNow()
        assertEquals("old", drafts().open(FormKind.Card, id = old.id).found?.name)
    }

    /** Another draft would be thrown away by a page that was empty, or take the place of what was on it. */
    @Test
    fun anEmptyPageMadeAgainTakesNoOtherDraft() {
        val first = drafts()
        first.open(FormKind.Card).run { write("chat", fields("chat")); leave() }
        val empty = first.open(FormKind.Card)
        empty.drop()
        first.open(FormKind.Card).run { write("chien", fields("chien")); leave(); close() }
        first.saveNow()

        val again = drafts()
        val page = again.open(FormKind.Card, id = empty.id)
        assertNull(page.found)
        page.drop()
        page.close()
        assertEquals(listOf("chien"), again.waitingNow().map { it.name })
    }

    /** On a full disk a save waits, and the learner can close the page meanwhile. */
    @Test
    fun aDraftThatIsBeingSavedIsntOfferedAndGoesOnceItIsSaved() = runBlocking {
        val drafts = drafts()
        val page = drafts.open(FormKind.Card)
        page.write("chat", fields("chat"))
        assertTrue(drafts.saveNow())
        val room = CompletableDeferred<Unit>()
        val begun = CompletableDeferred<Unit>()
        val saving = scope.launch {
            page.saving {
                begun.complete(Unit)
                room.await()
            }
        }
        begun.await()
        assertNull(page.leave())
        page.close()
        assertEquals(emptyList<FormDraft>(), drafts.waiting.first())
        assertNull(drafts.open(FormKind.Card).found)
        // Closed now, the app has the draft again, since nothing was saved.
        assertTrue(drafts.saveNow())
        assertFalse(drafts().waiting.first().single().left)
        room.complete(Unit)
        saving.join()
        // Written by then, without the pause between two letters.
        assertEquals(emptyList<FormDraft>(), drafts().waiting.first())
    }

    /** Save and then Back in one go: the message about a draft that stays would be wrong, and its Undo would bring back a saved card. */
    @Test
    fun aPageLeftRightAfterSaveKeepsNoDraft() = runBlocking {
        val drafts = drafts()
        val page = drafts.open(FormKind.Card)
        page.write("chat", fields("chat"))
        val saving = launch(start = CoroutineStart.UNDISPATCHED) { page.saving { } }
        assertNull(page.leave())
        saving.join()
        assertEquals(emptyList<FormDraft>(), drafts.waiting.first())
    }

    @Test
    fun aDraftStaysWhenItsSaveFails() = runBlocking {
        val drafts = drafts()
        val page = drafts.open(FormKind.Card)
        page.write("chat", fields("chat"))
        assertTrue(runCatching { page.saving { error("no") } }.isFailure)
        assertEquals("chat", page.leave()?.name)
        page.close()
        assertEquals("chat", drafts.waiting.first().single().name)
    }

    @Test
    fun whatTheLearnerLeftMakesRoomFirst() {
        val drafts = drafts()
        drafts.open(FormKind.Card, given = "cut").run { write("cut", fields("cut")); close() }
        for (i in 1..FormDrafts.MOST) drafts.open(FormKind.Card, given = "$i").run { write("$i", fields("$i")); leave(); close() }
        assertEquals((FormDrafts.MOST downTo 2).map { "$it" } + "cut", drafts.waitingNow().map { it.name })
    }

    @Test
    fun whatIsPutBackTakesNothingsPlace() {
        val drafts = drafts()
        val page = drafts.open(FormKind.Card)
        page.write("chat", fields("chat"))
        val gone = page.draft!!
        page.drop()
        page.write("chien", fields("chien"))
        drafts.putBack(gone)
        page.close()
        assertEquals(setOf("chat", "chien"), drafts.waitingNow().map { it.name }.toSet())
    }

    @Test
    fun aDraftSetAsideStaysBesideWhatIsWrittenNow() {
        val drafts = drafts()
        drafts.open(FormKind.Card, of = "custom-1").run { write("old", fields("old")); close() }
        val page = drafts.open(FormKind.Card, of = "custom-1")
        val fresh = page.setAside()
        assertNotEquals(page.id, fresh.id)
        fresh.write("new", fields("new"))
        fresh.close()
        val waiting = drafts.waitingNow()
        assertEquals(listOf("new", "old"), waiting.map { it.name })
        // The learner has seen that it is there, so Today doesn't offer it.
        assertEquals(listOf(false, true), waiting.map { it.left })
    }

    @Test
    fun aDraftGoesWithItsCardOnceItWasLeft() = runBlocking {
        val drafts = drafts()
        drafts.open(FormKind.Card, of = "a").run { write("left", fields("left")); leave(); close() }
        drafts.open(FormKind.Card, of = "b").run { write("cut", fields("cut")); close() }
        drafts.open(FormKind.Card).run { write("new", fields("new")); leave(); close() }
        drafts.forgetGone { _, _ -> false }
        assertEquals(listOf("new", "cut"), drafts.waiting.first().map { it.name })
    }

    @Test
    fun aResetTakesTheDraftsOfOpenPagesToo() {
        val drafts = drafts()
        val page = drafts.open(FormKind.List)
        page.write("list", mapOf("list" to "chat = cat"))
        drafts.clear()
        page.write("list", mapOf("list" to "chat = cat, dog"))
        assertTrue(drafts.saveNow())
        assertEquals(emptyList<FormDraft>(), drafts().waitingNow())
    }

    @Test
    fun oneThatCantBeReadLeavesTheOthers() {
        val text = """[{"id":"1","kind":"Poem"},{"id":"2","kind":"Card","name":"chat","later":1},7]"""
        FileKeyValueStore(file.path).edit { putString(FormDrafts.KEY, text) }
        assertEquals(listOf("chat"), drafts().waitingNow().map { it.name })
        FileKeyValueStore(file.path).edit { putString(FormDrafts.KEY, "[{") }
        assertEquals(emptyList<FormDraft>(), drafts().waitingNow())
    }

    @Test
    fun theOldestMakesRoom() {
        val drafts = drafts()
        for (i in 1..FormDrafts.MOST + 2) drafts.open(FormKind.Card, given = "$i").run { write("$i", fields("$i")); close() }
        assertEquals((FormDrafts.MOST + 2 downTo 3).map { "$it" }, drafts.waitingNow().map { it.name })
    }

    /** The desktop asks before it closes only then. */
    @Test
    fun saysWhenADraftCouldNotBeWritten() {
        val drafts = drafts()
        // A folder stands where the file goes.
        file.mkdirs()
        File(file, "x").writeText("")
        assertTrue(drafts.saveNow())
        val page = drafts.open(FormKind.Card)
        page.write("chat", fields("chat"))
        assertFalse(drafts.saveNow())
        assertFalse(drafts.saveNow())
        file.deleteRecursively()
        assertTrue(drafts.saveNow())
        assertEquals("chat", drafts().waitingNow().single().name)
    }

    /** Nobody types any more by the time there is room, and a draft that is still in the file would come back. */
    @Test
    fun triesAgainWhenTheDiskWasFull() {
        val drafts = drafts()
        file.mkdirs()
        File(file, "x").writeText("")
        drafts.open(FormKind.Card).write("chat", fields("chat"))
        assertFalse(drafts.saveNow())
        // The change itself has been seen to by then.
        Thread.sleep(500)
        file.deleteRecursively()
        val until = System.currentTimeMillis() + 10_000
        while (System.currentTimeMillis() < until && !file.isFile) Thread.sleep(20)
        assertEquals("chat", drafts().waitingNow().single().name)
    }
}
