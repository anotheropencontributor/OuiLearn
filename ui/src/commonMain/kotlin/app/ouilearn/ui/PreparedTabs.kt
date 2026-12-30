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

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import app.ouilearn.ui.components.KeyHandlers
import app.ouilearn.ui.components.LocalKeyHandlers
import app.ouilearn.ui.components.LocalPageKeys
import app.ouilearn.ui.components.LocalPagesPlace
import app.ouilearn.ui.components.LocalUnseen
import app.ouilearn.ui.components.PageKeys
import app.ouilearn.ui.components.PagesPlace
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.notes.LocalOpenNotes
import app.ouilearn.ui.phrasebook.learnTab
import app.ouilearn.ui.platform.LocalOpenedBackup
import app.ouilearn.ui.platform.OpenedBackup
import kotlinx.coroutines.delay

/**
 * Builds each tab once, out of sight, and drops it again. A tab takes a computer much longer to build the
 * first time, while Java loads and learns the code of the page, and the tour opens one after another. So
 * this goes on behind its first cards, which are about Today.
 *
 * What the pages do reaches nothing outside: they have models, keys, and a navigation of their own. The
 * animations don't wait for them, and they leave alone the note that is open and a backup that was opened.
 */
@Composable
internal fun PreparedTabs(frame: TabFrame) {
    var at by remember { mutableIntStateOf(TAB_TODAY) }
    LaunchedEffect(Unit) {
        // The card comes in first.
        delay(BEFORE_MS)
        for (tab in TAB_LEARN..TAB_SETTINGS) {
            at = tab
            delay(EACH_MS)
        }
        at = TAB_TODAY
    }
    // The floating tabs hear nothing of how a page scrolls.
    val still = TabFrame(frame.padding, frame.clearance, scroll = null, drop = frame.drop, room = null)
    val container = appContainer()
    if (at != TAB_TODAY) key(at) { Unseen { TabBox(still, 0) { RouteScreen(tabs[at].route, NoNavigator, remember { TabState(learnTab = learnTab(container.settingsState.value), onLearnTab = {}) }) { _, page -> page() } } } }
}

@Composable
private fun Unseen(content: @Composable () -> Unit) {
    val owner = remember {
        object : ViewModelStoreOwner {
            override val viewModelStore = ViewModelStore()
        }
    }
    DisposableEffect(Unit) { onDispose { owner.viewModelStore.clear() } }
    CompositionLocalProvider(
        LocalViewModelStoreOwner provides owner,
        LocalSaveableStateRegistry provides null,
        LocalKeyHandlers provides remember { KeyHandlers() },
        LocalPageKeys provides remember { PageKeys() },
        LocalPagesPlace provides remember { PagesPlace() },
        LocalLeaving provides null,
        LocalOpenNotes provides null,
        LocalOpenedBackup provides remember { OpenedBackup() },
        LocalUnseen provides true,
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .clearAndSetSemantics {}
                .focusProperties { onEnter = { cancelFocusChange() } }
                .focusTarget()
                // Drawn as well, too faint to be seen, since the first drawing takes its time too.
                .graphicsLayer { alpha = FAINT },
        ) { content() }
    }
}

private object NoNavigator : Navigator {
    override fun open(route: Any) = Unit
    override fun close() = false
    override fun replace(route: Any) = Unit
    override fun showTab(index: Int) = Unit
    override fun openSettings(folder: String) = Unit
    override fun finishSetup() = Unit
    override fun restart() = Unit
}

private const val BEFORE_MS = 800L

/** What a tab reads comes after its first frames, and is built in this time too. */
private const val EACH_MS = 400L

private const val FAINT = 0.002f
