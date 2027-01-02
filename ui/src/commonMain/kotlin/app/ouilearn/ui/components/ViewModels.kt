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

package app.ouilearn.ui.components

import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import app.ouilearn.ui.platform.AppServices
import app.ouilearn.ui.platform.LocalAppServices
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

/** A view model for this screen, made from the app's services the first time it is asked for. */
@Composable
inline fun <reified VM : ViewModel> appViewModel(key: String? = null, crossinline create: (AppServices) -> VM): VM {
    val services = LocalAppServices.current
    return viewModel(key = key) { create(services) }
}

/** The app's services: data, speech, sounds and the rest ([AppServices]). */
@Composable
fun appContainer(): AppServices = LocalAppServices.current

/**
 * What [flow] gives, [start] until then. It stays with the page named by [key] while another page is over it: coming back,
 * a place near the end of the page would be lost if what stands there came a moment later.
 */
@Composable
fun <T> keptWithPage(key: String, start: T, flow: (AppServices) -> Flow<T>): T {
    val kept = appViewModel(key) { Kept(flow(it), start) }
    @Suppress("UNCHECKED_CAST")
    return kept.state.collectAsStateWithLifecycle().value as T
}

private class Kept(flow: Flow<Any?>, start: Any?) : ViewModel() {
    val state: StateFlow<Any?> = flow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), start)
}
