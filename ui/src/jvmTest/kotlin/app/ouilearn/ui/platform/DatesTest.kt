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

import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.datetime.LocalDate

class DatesTest {
    private fun write(style: DateStyle, tag: String) = dateFormatter(style, Locale.forLanguageTag(tag))(LocalDate(2026, 12, 21))

    /** « 21 déc. », not « déc. 21 », as the lesson on dates teaches. */
    @Test
    fun shortDatesFollowTheLanguagesOrder() {
        assertEquals("Dec 21", write(DateStyle.DayMonth, "en-US"))
        assertEquals("21 Dec", write(DateStyle.DayMonth, "en-GB"))
        assertEquals("21 déc.", write(DateStyle.DayMonth, "fr-FR"))
        assertEquals("21 déc.", write(DateStyle.DayMonth, "fr-CA"))
        assertEquals("Mon, Dec 21", write(DateStyle.WeekdayDayMonth, "en-US"))
        assertEquals("Mon, 21 Dec", write(DateStyle.WeekdayDayMonth, "en-GB"))
        assertEquals("lun. 21 déc.", write(DateStyle.WeekdayDayMonth, "fr-CA"))
    }
}
