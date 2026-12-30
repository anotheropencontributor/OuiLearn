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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import app.ouilearn.ui.components.PageBesideList
import app.ouilearn.ui.platform.BackHandler

private const val WORD = "word:"
private const val GRAMMAR = "grammar:"
private const val POINT = "point:"

/** The name in a [WordPane] of the word [id]'s page. */
fun wordInPane(id: String): String = WORD + id

/** The same for the grammar word [term]. */
fun grammarInPane(term: String): String = GRAMMAR + term

private fun nameInPane(route: Any): String? = when (route) {
    is EntryRoute -> wordInPane(route.id)
    is GrammarWordRoute -> grammarInPane(route.term)
    is GrammarPointRoute -> POINT + route.id
    else -> null
}

private fun routeInPane(name: String): Any {
    val id = name.substringAfter(':')
    return when {
        name.startsWith(GRAMMAR) -> GrammarWordRoute(id)
        name.startsWith(POINT) -> GrammarPointRoute(id)
        else -> EntryRoute(id)
    }
}

/** What tells the pages of a row apart: a word met twice in it has two. */
private fun placesOf(names: List<String>): List<String> = names.mapIndexed { i, name -> "$i $name" }

/**
 * The page of a word beside a list. A word or a grammar point opened from it takes its place there, so
 * the list stays in view, and follows the same rules as a row of linked pages: Back goes one page, and
 * from the third on a cross goes straight to the word picked in the list. Any other link opens over the list.
 */
class WordPane internal constructor(
    /** The names of the page picked in the list and of those opened from it. */
    private val row: MutableState<List<String>>,
    private val nav: Navigator,
    private val onLookUp: (route: Any) -> Unit,
    private val page: @Composable (route: Any, nav: Navigator, back: (() -> Unit)?) -> Unit,
) {
    /** For a press in the list: the word it picks shows, even if it was picked already and left through its links. */
    fun restart() {
        row.value = emptyList()
    }

    /** [restart] for a word that is looked up: the one named [picked]. */
    fun lookUp(picked: String) {
        restart()
        onLookUp(routeInPane(picked))
    }

    /** The page named [picked], or the one the learner went to from it. [onClose] is for when the word is deleted. */
    @Composable
    operator fun invoke(picked: String, onClose: () -> Unit) {
        val names = row.value.takeIf { it.firstOrNull() == picked } ?: listOf(picked)
        // Another word starts without what the pages of the one before kept, so a long walk through the list doesn't add up.
        val pages = key(picked) { rememberSaveableStateHolder() }
        val places = placesOf(names)
        var before by remember(pages) { mutableStateOf(places) }
        LaunchedEffect(places) {
            // A page opened there again starts at its top.
            (before - places.toSet()).forEach(pages::removeState)
            before = places
        }
        val back = { row.value = names.dropLast(1) }.takeIf { names.size > 1 }
        val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
        BackHandler(enabled = back != null && lifecycle.isAtLeast(Lifecycle.State.RESUMED)) { back?.invoke() }
        val inside = object : Navigator by nav {
            override fun open(route: Any) {
                val name = nameInPane(route)
                when (name) {
                    null -> nav.open(route)
                    names.last() -> Unit
                    else -> {
                        row.value = names.take(MOST_LINKED) + name
                        onLookUp(route)
                    }
                }
            }

            /** The page picked in the list keeps its place under the new one, or the row would no longer belong to it. */
            override fun replace(route: Any) {
                val name = nameInPane(route) ?: return nav.replace(route)
                row.value = names.drop(1).dropLast(1).let { between -> listOf(picked) + between + name }
            }

            override fun close(): Boolean {
                if (back != null) back() else onClose()
                return true
            }
        }
        CompositionLocalProvider(LocalLeaveLinks provides leaveLinks(names.size - 1) { restart() }) {
            pages.SaveableStateProvider(places.last()) {
                PageBesideList(places.last()) { page(routeInPane(names.last()), inside, back) }
            }
        }
    }
}

@Composable
internal fun rememberWordPane(nav: Navigator, onLookUp: (route: Any) -> Unit, page: @Composable (route: Any, nav: Navigator, back: (() -> Unit)?) -> Unit): WordPane {
    val row = rememberSaveable { mutableStateOf(emptyList<String>()) }
    return remember(nav, onLookUp, page) { WordPane(row, nav, onLookUp, page) }
}
