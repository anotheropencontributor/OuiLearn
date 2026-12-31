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

package app.ouilearn.ui.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.ui.components.BarTitle
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.ScreenBar
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_back
import app.ouilearn.ui.res.settings_cards
import app.ouilearn.ui.theme.LocalAnimations
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

/**
 * The settings for what cards show, on a page of their own over the word that says it has an explicit meaning, so
 * Back returns to that word. It opens at **Show explicit meanings**, marked for a moment.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CardSettingsScreen(onBack: () -> Unit) {
    val vm = settingsViewModel()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val title = stringResource(Res.string.settings_cards)
    PageScaffold(
        topBar = {
            ScreenBar(title, onBack = onBack) { barActions ->
                TopAppBar(
                    title = { BarTitle(title) },
                    actions = barActions,
                    navigationIcon = {
                        Tip(stringResource(Res.string.action_back)) {
                            IconButton(onClick = onBack) {
                                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(Res.string.action_back))
                            }
                        }
                    },
                )
            }
        },
    ) { padding ->
        val s = settings ?: return@PageScaffold
        val scroll = rememberScrollState()
        val row = remember { BringIntoViewRequester() }
        val focus = remember { FocusRequester() }
        var marked by rememberSaveable { mutableStateOf(true) }
        LaunchedEffect(Unit) {
            if (!marked) return@LaunchedEffect
            row.bringIntoView()
            // A screen reader and the Tab key start there too, not at the top of the page.
            focus.requestFocus()
            delay(MARKED_MILLIS)
            marked = false
        }
        val mark by animateColorAsState(
            if (marked) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
            if (LocalAnimations.current) MaterialTheme.motionScheme.slowEffectsSpec() else snap(),
            label = "marked setting",
        )
        ScrollCueBox(
            state = scroll,
            fadeColor = MaterialTheme.colorScheme.background,
            modifier = Modifier.padding(padding).consumeWindowInsets(padding).fillMaxSize(),
        ) {
            Column(Modifier.fillMaxSize().verticalScroll(scroll).navigationBarsPadding().padding(bottom = 24.dp)) {
                CardsFolder(s, vm, explicitRow = Modifier.bringIntoViewRequester(row).background(mark).focusRequester(focus))
            }
        }
    }
}

private const val MARKED_MILLIS = 1_500L
