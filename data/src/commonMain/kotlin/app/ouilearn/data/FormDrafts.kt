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

import kotlin.uuid.Uuid
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray

/** The pages that keep a draft: a card, a text of one's own, a list of words, and the message of a routine. The names are stored. */
enum class FormKind { Card, Text, List, Routine }

/** What someone was writing on a page and hasn't saved. */
@Serializable
data class FormDraft(
    val id: String,
    val kind: FormKind,
    /** The card or text it changes, or null for a new one. */
    val of: String? = null,
    /** What the page opened with, such as a word looked up or a message from another app. */
    val given: String? = null,
    /** What to call it, which is empty while nothing in it says so. */
    val name: String = "",
    /** The page's fields by their names there. */
    val fields: Map<String, String> = emptyMap(),
    /** The fields of the saved card or text it changes, as they were then. */
    val base: Map<String, String>? = null,
    val changedAt: Long = 0,
    /** The learner left the page, rather than the app being closed over it. */
    val left: Boolean = false,
)

/**
 * The drafts of what is written on a page with a **Save** or **Add** button. A free note is saved as
 * it is typed ([NoteDrafts]). A card or a text would then be among the learner's cards or texts half
 * written, so it waits here until it is saved, on this device only. A page that is opened again goes on
 * with its draft.
 *
 * They are in no backup and no export: nothing here was saved by the learner, and what was is there.
 */
class FormDrafts(private val prefs: KeyValueStore, scope: CoroutineScope, private val now: () -> Long = ::nowMillis) {
    private data class Held(val drafts: List<FormDraft>, val pages: List<FormPage> = emptyList())

    private val held = MutableStateFlow(Held(read()))
    private var stored = held.value.drafts
    private val changes = Channel<Unit>(Channel.CONFLATED)
    private val storing = Any()

    /** The drafts that no page shows, the one changed last first. */
    val waiting: Flow<List<FormDraft>> = held.map { it.waiting }.distinctUntilChanged()

    private val Held.waiting: List<FormDraft>
        get() = drafts.filter { draft -> pages.none { it.id == draft.id } }.sortedByDescending { it.changedAt }

    init {
        scope.launch {
            for (change in changes) {
                saveNow()
                delay(PAUSE_MILLIS)
            }
        }
    }

    /**
     * A page of [kind] that opens, for the card or text [of], or with something [given] to a new one. It
     * goes on with the draft of the same, and an empty page with the newest there is, first of those the
     * app was closed over. A draft that another page shows stays there, unless the learner left that page and
     * it is only still sliding away. [id] is that of a page the system closed and now makes again.
     */
    fun open(kind: FormKind, of: String? = null, given: String? = null, id: String? = null): FormPage {
        val start = given?.takeIf { it.isNotBlank() }?.let(::shortened)
        while (true) {
            val before = held.value
            val there = before.drafts.filter { draft -> draft.kind == kind && (draft.left || before.pages.none { it.id == draft.id }) }.sortedByDescending { it.changedAt }
            val draft = there.firstOrNull { it.id == id } ?: when {
                of != null -> there.filter { it.of == of }.let { same -> same.firstOrNull { !it.left } ?: same.firstOrNull() }
                start != null -> there.firstOrNull { it.of == null && it.given == start }
                else -> there.filter { it.of == null }.let { new -> new.firstOrNull { !it.left } ?: new.firstOrNull() }
            }
            val page = FormPage(this, draft?.id ?: newId(), kind, of ?: draft?.of, start ?: draft?.given, draft)
            // It is being written again, so an app closed from here on closes over it.
            val drafts = if (draft?.left == true) before.drafts.map { if (it.id == draft.id) it.copy(left = false) else it } else before.drafts
            if (!held.compareAndSet(before, Held(drafts, before.pages.filter { it.id != page.id } + page))) continue
            if (drafts != before.drafts) changes.trySend(Unit)
            return page
        }
    }

    /** Another page in the place of [page], whose draft stays for later and isn't gone on with. */
    internal fun setAside(page: FormPage): FormPage {
        val fresh = FormPage(this, newId(), page.kind, page.of, page.given, found = null)
        leave(page)
        change { all -> if (page in all.pages) all.copy(pages = all.pages - page + fresh) else all }
        return fresh
    }

    internal fun put(page: FormPage, name: String, fields: Map<String, String>, base: Map<String, String>?) = change { all ->
        val before = all.drafts.firstOrNull { it.id == page.id }
        if (page !in all.pages || before?.fields == fields && before.base == base && before.name == name) return@change all
        val draft = FormDraft(page.id, page.kind, page.of, page.given, name, fields, base, now())
        // The one that has waited longest makes room, and never one that a page shows.
        val drafts = all.drafts.filter { it.id != page.id } + draft
        val oldest = all.waiting.lastOrNull().takeIf { drafts.size > MOST }
        all.copy(drafts = drafts.filter { it.id != oldest?.id })
    }

    internal fun leave(page: FormPage) = change { all -> if (page !in all.pages) all else all.copy(drafts = all.drafts.map { if (it.id == page.id) it.copy(left = true) else it }) }

    /** Takes [page] off the pages that are open, with its draft unless it is [kept]. */
    internal fun close(page: FormPage, kept: Boolean) = change { all ->
        if (page !in all.pages) all else Held(if (kept) all.drafts else all.drafts.filter { it.id != page.id }, all.pages - page)
    }

    internal fun drop(page: FormPage) = change { all -> if (page !in all.pages) all else all.copy(drafts = all.drafts.filter { it.id != page.id }) }

    internal fun isOpen(page: FormPage) = page in held.value.pages

    internal fun draftOf(page: FormPage): FormDraft? = held.value.drafts.firstOrNull { it.id == page.id }

    fun remove(draft: FormDraft) = change { all -> all.copy(drafts = all.drafts.filter { it.id != draft.id }) }

    /** Brings back a [draft] that was removed, beside what was written on its page since. */
    fun putBack(draft: FormDraft) = change { all ->
        val taken = all.drafts.any { it.id == draft.id } || all.pages.any { it.id == draft.id }
        all.copy(drafts = all.drafts + if (taken) draft.copy(id = newId()) else draft)
    }

    /** Removes the drafts the learner left whose card or text isn't [there] any more. One that the app was closed over stays, and is saved as a new one. */
    internal suspend fun forgetGone(there: suspend (FormKind, String) -> Boolean) {
        held.value.waiting.filter { it.left }.forEach { draft -> if (draft.of != null && !there(draft.kind, draft.of)) remove(draft) }
    }

    /** Forgets every draft, and what the pages that are still open write from now on. */
    fun clear() {
        held.value = Held(emptyList())
        locked(storing) {
            stored = emptyList()
            prefs.edit { clear() }
        }
    }

    /** Writes what isn't written yet. False if there are drafts that couldn't be, on a full disk say. */
    fun saveNow(): Boolean = locked(storing) {
        val drafts = held.value.drafts
        if (drafts != stored || !prefs.isStored) {
            prefs.edit { if (drafts.isEmpty()) remove(KEY) else putString(KEY, Json.encodeToString(drafts)) }
            stored = drafts
        }
        drafts.isEmpty() || prefs.isStored
    }

    private fun change(to: (Held) -> Held) {
        held.update(to)
        changes.trySend(Unit)
    }

    /** One that can't be read, as after going back to an older version, doesn't take the others with it. */
    private fun read(): List<FormDraft> = try {
        (prefs.string(KEY)?.let(json::parseToJsonElement) as? JsonArray).orEmpty().mapNotNull { element ->
            runCatching { json.decodeFromJsonElement(FormDraft.serializer(), element) }.getOrNull()
        }
    } catch (_: IllegalArgumentException) {
        emptyList()
    }

    internal companion object {
        const val KEY = "drafts"
        const val MOST = 20

        /** Between two writes, so that quick typing isn't a file for each letter. */
        const val PAUSE_MILLIS = 300L
        private const val LONGEST_GIVEN = 200
        private val json = Json { ignoreUnknownKeys = true }

        private fun newId() = Uuid.random().toString()

        /** A message can be as long as the draft itself, and is only compared. */
        private fun shortened(given: String) = if (given.length <= LONGEST_GIVEN) given else "${given.take(LONGEST_GIVEN)} ${given.length} ${given.hashCode()}"
    }
}

/** One page that is written on, from [FormDrafts.open] until [close]. */
class FormPage internal constructor(
    private val drafts: FormDrafts,
    val id: String,
    val kind: FormKind,
    val of: String?,
    internal val given: String?,
    /** The draft the page goes on with, as it was when the page opened. */
    val found: FormDraft?,
) {
    /** The draft as it is now, or null while there is nothing to keep. */
    val draft: FormDraft? get() = drafts.draftOf(this)

    val isOpen: Boolean get() = drafts.isOpen(this)

    /** Keeps [fields] under [name]. [base] has the fields of the card or text as it is saved, for one that is changed. */
    fun write(name: String, fields: Map<String, String>, base: Map<String, String>? = null) = drafts.put(this, name, fields, base)

    /** Leaves the draft [found] for later, and gives the page in its place. */
    fun setAside(): FormPage = drafts.setAside(this)

    /** Nothing on the page needs keeping. */
    fun drop() = drafts.drop(this)

    /** The learner leaves the page. Returns the draft that stays, if there is one. */
    fun leave(): FormDraft? {
        drafts.leave(this)
        return draft
    }

    /** What was written is saved, or handed to another page. Nothing written after this is kept. */
    fun done() = drafts.close(this, kept = false)

    /** The page is gone. Its draft stays. */
    fun close() = drafts.close(this, kept = true)
}
