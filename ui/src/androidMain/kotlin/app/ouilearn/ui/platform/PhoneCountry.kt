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

import android.content.res.Resources
import android.os.LocaleList
import java.util.TimeZone

/** Where the phone is, as far as its settings tell: used to suggest Québec French and Canadian spelling. */
object PhoneCountry {
    fun hasCanadaLocale(list: LocaleList): Boolean =
        (0 until list.size()).any { list[it].country.equals("CA", ignoreCase = true) }

    /** One of the phone's languages is for Canada, or its time zone is Canadian. */
    fun inCanada(): Boolean {
        if (hasCanadaLocale(Resources.getSystem().configuration.locales)) return true
        val tz = TimeZone.getDefault().id
        return isCanadianTimeZone(tz)
    }
}
