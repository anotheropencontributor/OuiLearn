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

package app.ouilearn.desktop

import app.ouilearn.ui.platform.Store
import app.ouilearn.ui.platform.StoreListing
import java.awt.Desktop
import java.net.URI

private const val PRODUCT = "9NLR0GPDM2P5"

/** OuiLearn in the Microsoft Store. The Store app takes a review by itself; its website is there in case that app was removed. */
class MicrosoftStoreListing(private val open: (URI) -> Unit = { Desktop.getDesktop().browse(it) }) : StoreListing {
    override val store = Store.MicrosoftStore
    override val page = "https://apps.microsoft.com/detail/$PRODUCT"

    override fun rate() {
        for (address in listOf("ms-windows-store://review/?ProductId=$PRODUCT", page)) {
            if (runCatching { open(URI(address)) }.isSuccess) return
        }
    }
}
