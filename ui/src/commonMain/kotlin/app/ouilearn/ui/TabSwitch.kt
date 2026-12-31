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
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.navigation.NavController

/**
 * Moves between the five tabs, and keeps what their pages are told of it. [leaving] saves what is half written on a
 * page that goes, and [tick] is the short buzz of a tab.
 */
@Stable
internal class TabSwitch(private val nav: NavController, open: Int, private val leaving: Leaving, private val tick: () -> Unit) {
    /** The latest move from one tab to another. */
    var change by mutableStateOf<TabChange?>(null)
        private set

    /** The tab a page was opened from, which stays marked while the tabs slide away. Below 0 until one was open. */
    var last by mutableIntStateOf(open)

    /** How often each tab was tapped while already open, which takes it back to its top. */
    var reselected by mutableStateOf(List(tabs.size) { 0 })
        private set

    /** How often Browse was opened from another tab. Saved, since the place saved for its page belongs to one visit. */
    var browseVisits by mutableIntStateOf(0)
        private set

    var settingsResets by mutableIntStateOf(0)
        private set

    var settingsFolder by mutableStateOf<String?>(null)
        private set

    /** Kept here, since Today can't tell being left for another page from the app going to the background, which doesn't end it. */
    val tilesMoving = mutableStateOf(false)

    fun goTo(tab: Tab) {
        settingsFolder = null
        val from = nav.currentBackStackEntry
        val marked = tabShown(from?.destination).takeIf { it >= 0 } ?: last
        if (open(tab)) change = TabChange(from?.id, nav.currentBackStackEntry?.id, step = if (marked < 0) 0 else tabs.indexOf(tab) - marked)
    }

    /** Shows the tab at [index] at its first page. A half-written card or text stays. */
    fun show(index: Int) {
        goTo(tabs[index])
        // A tab comes back with the page it was left on, such as a text in Learn, which would cover the one asked for.
        val writing = runCatching { nav.getBackStackEntry<EditRoute>() }.isSuccess || runCatching { nav.getBackStackEntry<OwnTextRoute>() }.isSuccess ||
            runCatching { nav.getBackStackEntry<WordListRoute>() }.isSuccess
        if (!writing && nav.popBackStack(tabs[index].route, inclusive = false)) change = change?.copy(to = nav.currentBackStackEntry?.id)
    }

    fun showSettings(folder: String) {
        show(TAB_SETTINGS)
        settingsFolder = folder
    }

    /** Whether another tab took the page's place. */
    private fun open(tab: Tab): Boolean {
        if (nav.currentDestination?.let(tab.matches) == true) {
            if (tab.route == SettingsRoute) settingsResets++
            if (tab.route == TodayRoute) tilesMoving.value = false
            val i = tabs.indexOf(tab)
            reselected = reselected.mapIndexed { j, n -> if (j == i) n + 1 else n }
            return false
        }
        // A page opened from another tab waits there until that tab is opened again. Any other would be
        // gone. Browse keeps none either, since it opens on its own page again. A half-written card or text
        // then stays as a draft, and one under the search comes back into view.
        val waits = tabs.any { it !== tab && it.route != TodayRoute && it.route != BrowseRoute && isOpen(it) }
        if (!waits && (nav.popBackStack<EditRoute>(inclusive = false) || nav.popBackStack<OwnTextRoute>(inclusive = false) || nav.popBackStack<WordListRoute>(inclusive = false))) return false
        if (!waits) leaving.leave()
        tick()
        if (tab.route == SettingsRoute) settingsResets++
        // The tab a page was opened from takes it back to that tab's own page.
        if (tab.route != TodayRoute && nav.popBackStack(tab.route, inclusive = false)) return true
        if (isOpen(tabs[TAB_BROWSE])) {
            // What was open inside Browse goes, and only its own page is kept.
            nav.popBackStack(BrowseRoute, inclusive = false)
        } else {
            // The search, or another page of Browse, opened over a different tab goes now, rather than being
            // what that tab comes back to.
            while (nav.currentDestination?.let(::inBrowse) == true) if (!nav.popBackStack()) break
            if (nav.currentDestination?.let(tab.matches) == true) return true
        }
        // Browse starts at its top, as someone who comes back to it is usually after something else.
        if (tab.route == BrowseRoute) browseVisits++
        nav.navigate(tab.route) {
            popUpTo<TodayRoute> { saveState = true }
            launchSingleTop = true
            restoreState = tab.route != TodayRoute
        }
        return true
    }

    private fun isOpen(tab: Tab) = runCatching { nav.getBackStackEntry(tab.route) }.isSuccess

    fun save(): List<Any?> = listOf(browseVisits, settingsResets, settingsFolder)

    fun restored(from: List<Any?>): TabSwitch = apply {
        browseVisits = from[0] as Int
        settingsResets = from[1] as Int
        settingsFolder = from[2] as String?
    }
}

@Composable
internal fun rememberTabSwitch(nav: NavController, open: Int, leaving: Leaving, tick: () -> Unit): TabSwitch {
    val new = { TabSwitch(nav, open, leaving, tick) }
    return rememberSaveable(saver = listSaver(save = { it.save() }, restore = { new().restored(it) })) { new() }
}
