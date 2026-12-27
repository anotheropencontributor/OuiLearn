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

package app.ouilearn.ui.platform

/** The stores where a learner can rate the app. Settings calls each by its name. */
enum class Store { GooglePlay, MicrosoftStore }

/** The app's page in the [store] this copy came from. */
interface StoreListing {
    val store: Store

    /** The page's address on the web, to send to someone. */
    val page: String

    /** Opens the page to rate the app on. Nothing happens on a device that has turned its store and its browser off. */
    fun rate()
}
