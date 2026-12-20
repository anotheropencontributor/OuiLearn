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
import androidx.lifecycle.viewmodel.compose.viewModel
import app.ouilearn.ui.platform.AppServices
import app.ouilearn.ui.platform.LocalAppServices

/** A view model for this screen, made from the app's services the first time it is asked for. */
@Composable
inline fun <reified VM : ViewModel> appViewModel(key: String? = null, crossinline create: (AppServices) -> VM): VM {
    val services = LocalAppServices.current
    return viewModel(key = key) { create(services) }
}

/** The app's services: data, speech, sounds and the rest ([AppServices]). */
@Composable
fun appContainer(): AppServices = LocalAppServices.current
