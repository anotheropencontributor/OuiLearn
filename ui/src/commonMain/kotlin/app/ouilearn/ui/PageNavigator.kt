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

import androidx.lifecycle.Lifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * What the page [here], at [back] in [nav], asks of the navigation. [leave] is tried first when the page is left, and says
 * whether it did. [onRestart] runs before setup starts again.
 */
internal class PageNavigator(
    private val nav: NavController,
    private val back: NavBackStackEntry,
    private val here: Any,
    private val switch: TabSwitch,
    private val scope: CoroutineScope,
    private val leave: (() -> Boolean)? = null,
    private val onRestart: () -> Unit,
) : Navigator {
    override fun open(route: Any) = back.onceSlidIn(scope) { nav.push(back, here, route) }

    override val linked = back.linked(here)

    override fun leaveLinks() = back.onceSlidIn(scope) {
        if (nav.currentBackStackEntry?.id == back.id) repeat(linked) { nav.popBackStack() }
    }

    override fun close(): Boolean {
        if (nav.currentBackStackEntry?.id != back.id) return false
        // Leaving can wait a turn, and a second tap may come before it.
        back.onceSlidIn(scope) { if (leave?.invoke() != true) nav.pop(back) }
        return true
    }

    override fun replace(route: Any) = back.onceSlidIn(scope) {
        if (nav.currentBackStackEntry?.id == back.id) nav.navigate(route) { popUpTo(back.destination.id) { inclusive = true } }
    }

    override fun showTab(index: Int) = nav.onceSlidIn(scope) { switch.show(index) }

    override fun openSettings(folder: String) = nav.onceSlidIn(scope) { switch.showSettings(folder) }

    override fun finishSetup() = nav.navigate(TodayRoute) { popUpTo<OnboardingRoute> { inclusive = true } }

    override fun restart() {
        onRestart()
        tabs.forEach { nav.clearBackStack(it.route) }
        nav.navigate(OnboardingRoute) {
            popUpTo(nav.graph.id) { inclusive = true }
            launchSingleTop = true
        }
    }
}

/** Runs [change], which opens or leaves a page, once the page in front is in place or on its way. */
internal fun NavController.onceSlidIn(scope: CoroutineScope, change: () -> Unit) = currentBackStackEntry?.onceSlidIn(scope, change) ?: change()

/**
 * Runs [navigate] after what was already due to run, if this page's slide may only just have ended. The
 * navigation tidies up right after a slide, and a page opened before that would be there at once,
 * without a slide of its own.
 */
internal fun NavBackStackEntry.onceSlidIn(scope: CoroutineScope, navigate: () -> Unit) {
    if (lifecycle.currentState == Lifecycle.State.RESUMED) navigate() else scope.launch { navigate() }
}

/**
 * Navigates only while [from], which shows [here], is still on top, so a double tap can't stack duplicate
 * screens. A word or a grammar point that links to itself stays where it is, and past [MOST_LINKED] of
 * them in a row, the next one takes the place of the one it was opened from.
 */
private fun NavController.push(from: NavBackStackEntry, here: Any, route: Any) {
    if (currentBackStackEntry?.id != from.id || (route.isLinkedPage && route == here)) return
    val place = from.linked(here)
    val full = route.isLinkedPage && place == MOST_LINKED
    navigate(route) { if (full) popUpTo(from.destination.id) { inclusive = true } }
    if (route.isLinkedPage) currentBackStackEntry?.savedStateHandle?.set(LINKED, linkedPlace(route, place))
}

/** The place of this entry, which shows [route], in a row of linked pages. It is saved with the entry. */
private fun NavBackStackEntry.linked(route: Any): Int = if (route.isLinkedPage) savedStateHandle[LINKED] ?: 1 else 0

private const val LINKED = "linked"

/** Pops only while [entry] is still on top, so a double tap on Back or Close can't pop two screens. */
internal fun NavController.pop(entry: NavBackStackEntry): Boolean =
    currentBackStackEntry?.id == entry.id && popBackStack()
