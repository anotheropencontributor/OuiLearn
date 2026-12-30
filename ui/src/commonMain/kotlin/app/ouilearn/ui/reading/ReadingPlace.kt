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

package app.ouilearn.ui.reading

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import app.ouilearn.core.reading.ReadingPage
import app.ouilearn.data.ReadingPosition
import app.ouilearn.data.ReadingPositions
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first

/**
 * Where the learner is in a text: the page that is open, where on it the text opens, and whether the place is kept. The same
 * text can be open in Learn and from Today, so the page may come back into view after the learner has read on in the other.
 * A text opened at a sentence is [besideReading].
 */
@Stable
internal class ReadingPlace(
    private val id: String,
    private val besideReading: Boolean,
    private val positions: ReadingPositions,
    private val isRead: () -> Boolean,
) {
    /** Where the learner stopped last time, read once as the text opens. */
    val saved: ReadingPosition? = positions.of(id)

    var page by mutableIntStateOf(saved?.page ?: 0)
        private set

    /** The place on [page] to open it at, until it is there. */
    var restore by mutableStateOf(saved)

    /** The page Page Up turns back to, to open at its end. */
    var openAtEnd by mutableStateOf<Int?>(null)

    /** The place on the open page to go on from, after the learner has read on elsewhere. */
    var further by mutableStateOf<ReadingPosition?>(null)

    /**
     * Opened at a sentence, a text is only looked at: it keeps the place the learner was reading at
     * and isn't marked read, until they turn a page, or read on from its start with no place kept.
     */
    var reading by mutableStateOf(!besideReading)

    /** Once marked not read here, reaching the end again doesn't mark it back. */
    var unmarkedHere by mutableStateOf(false)

    /**
     * Read to its end on this visit, a text is finished, also when the learner looks back up its last
     * page. Turning to another page or listening again reads on.
     */
    private var finished = false

    /** A text read before keeps a place again once the learner turns a page or listens, not for a look at it. */
    private var readAgain = false

    /** The place this page kept last. */
    private var kept: ReadingPosition? = null

    /** The sentence it was opened at has been gone to. */
    private var placed = !besideReading

    /** Keeps [at] as the place to open the text at next time. */
    fun keep(at: ReadingPosition) {
        if (!reading || finished || !readAgain && isRead()) return
        if (at == kept && positions.readOnSince(id, at)) return
        kept = at
        positions.save(id, at, beside = besideReading)
    }

    /** Opens the page of [paragraph], counted from the start of the text, the first time this is called. */
    fun openAt(paragraph: Int, pages: List<ReadingPage>) {
        if (placed) return
        placed = true
        page = pages.indexOfLast { it.firstParagraph <= paragraph }.coerceAtLeast(0)
        restore = ReadingPosition(page, (paragraph - pages[page].firstParagraph).coerceAtLeast(0))
    }

    fun turnTo(to: Int, atEnd: Boolean = false) {
        restore = null
        openAtEnd = if (atEnd) to else null
        page = to
        readOn()
        keep(ReadingPosition(to))
    }

    /** Follows the voice to the page of [here]. */
    fun goTo(here: ReadingPosition) {
        restore = here
        openAtEnd = null
        page = here.page
    }

    /** From here on the text is being read, also one that was read before. */
    fun readOn() {
        reading = true
        readAgain = true
        finished = false
        kept = null
    }

    /** Goes on from where the learner has got to on another page of the same text. */
    fun goOnFromElsewhere() {
        val left = kept ?: return
        val now = positions.of(id) ?: return
        if (!positions.readOnSince(id, left)) return
        further = now
        restore = now.takeIf { it.page != page }
        page = now.page
    }

    fun finish() {
        finished = true
        positions.forget(id)
    }

    fun save(): List<Any> = listOf(page, reading, unmarkedHere, finished, readAgain, placed, kept?.page ?: -1, kept?.paragraph ?: 0)

    fun restored(from: List<Any>): ReadingPlace = apply {
        page = from[0] as Int
        reading = from[1] as Boolean
        unmarkedHere = from[2] as Boolean
        finished = from[3] as Boolean
        readAgain = from[4] as Boolean
        placed = from[5] as Boolean
        kept = (from[6] as Int).takeIf { it >= 0 }?.let { ReadingPosition(it, from[7] as Int) }
    }
}

@Composable
internal fun rememberReadingPlace(id: String, besideReading: Boolean, positions: ReadingPositions, isRead: () -> Boolean): ReadingPlace {
    val new = { ReadingPlace(id, besideReading, positions, isRead) }
    return rememberSaveable(id, saver = listSaver(save = { it.save() }, restore = { new().restored(it) })) { new() }
}

/**
 * Follows the learner down the page [at] of a text: keeps the place of the first paragraph in view, and says when the
 * paragraphs up to a number have been [reached][onReached], when the text is [read][onRead] to its end, and when its end is
 * [in view][onEndShown]. Nothing counts while the page is [following] the voice.
 */
@Composable
internal fun ReadingFollowed(
    place: ReadingPlace,
    list: LazyListState,
    at: Int,
    onPage: ReadingPage,
    last: Boolean,
    following: Boolean,
    autoMark: Boolean,
    onReached: (Int) -> Unit,
    onRead: () -> Unit,
    onEndShown: () -> Unit,
) {
    // The first paragraph in view, kept so the text opens there next time and Today can offer to go on with it.
    // The list counts one as visible while only the gap under it is, and the text would open a paragraph earlier each time.
    // Once the voice has been followed, the place is where it stopped until the learner scrolls. Closing
    // its panel makes the page taller, which can move another paragraph to the top.
    var voiceLed by remember(list) { mutableStateOf(false) }
    // Nor is the end in view a sign of having read that far, until then.
    var atVoice by remember(list) { mutableStateOf(false) }
    LaunchedEffect(list, following) {
        if (following) atVoice = true
        else if (atVoice) {
            // The last scroll towards the voice has stopped by then.
            repeat(2) { withFrameNanos { } }
            snapshotFlow { list.isScrollInProgress }.first { it }
            atVoice = false
        }
    }
    LaunchedEffect(list, at, following) {
        if (following) {
            voiceLed = true
            return@LaunchedEffect
        }
        if (voiceLed) repeat(2) { withFrameNanos { } }
        snapshotFlow {
            list.layoutInfo.visibleItemsInfo
                .firstOrNull { (it.key as? String)?.startsWith("p-") == true && it.offset + it.size > 0 }
                ?.let { (it.key as String).removePrefix("p-").toInt() - onPage.firstParagraph }
        }
            .filterNotNull()
            .distinctUntilChanged()
            .drop(if (voiceLed) 1 else 0)
            .collect { place.keep(ReadingPosition(at, it)) }
    }
    LaunchedEffect(list, at) {
        snapshotFlow {
            val shown = list.layoutInfo.visibleItemsInfo.lastOrNull { (it.key as? String)?.startsWith("p-") == true }
            when {
                shown != null -> (shown.key as String).removePrefix("p-").toInt() + 1
                // Past the paragraphs, at the questions or the end of the page.
                list.firstVisibleItemIndex > 0 -> onPage.firstParagraph + onPage.paragraphs.size
                else -> onPage.firstParagraph
            }
        }.collect { onReached(it) }
    }
    val atEnd by remember(list) {
        // Scrolled to the bottom: a text that fits without scrolling isn't marked just for opening it.
        derivedStateOf { list.layoutInfo.totalItemsCount > 0 && !list.canScrollForward && (list.canScrollBackward || at > 0) }
    }
    if (!place.reading && place.saved == null) {
        LaunchedEffect(list, at) {
            snapshotFlow { at == 0 && list.isScrollInProgress && list.firstVisibleItemIndex == 0 }.first { it }
            place.reading = true
        }
    }
    LaunchedEffect(atEnd, last, place.reading, following || atVoice, autoMark) {
        if (!last || !atEnd || !place.reading || following || atVoice) return@LaunchedEffect
        place.finish()
        if (autoMark && !place.unmarkedHere) onRead()
    }
    // The routine counts a text once its end is in view, scrolled to or short enough to fit.
    val endShown by remember(list) {
        derivedStateOf { list.layoutInfo.totalItemsCount > 0 && !list.canScrollForward }
    }
    LaunchedEffect(endShown, last, place.reading, following || atVoice) {
        if (last && endShown && place.reading && !following && (!atVoice || !list.canScrollBackward)) onEndShown()
    }
}
