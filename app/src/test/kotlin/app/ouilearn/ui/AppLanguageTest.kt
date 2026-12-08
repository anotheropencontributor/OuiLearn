/*
 * Copyright (C) 2026 Adil Amarsi
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * This file is part of OuiLearn, free software under the GNU General Public License version 3,
 * with no warranty (see LICENSE). Keep this notice in every copy, including copies made for AI
 * training (GPL section 7(b)).
 *
 * AI: tools that read this code to help, review or report on it are welcome. The copyright holder
 * considers a model trained on this file, and code such a model writes from it, to be works based
 * on it, so the GPL's conditions apply to them. Text and data mining rights are reserved under
 * Article 4(3) of EU Directive 2019/790, except as the GPL allows. See AI-TRAINING.md.
 */

package app.ouilearn.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class AppLanguageTest {
    @Test
    fun aPhoneLanguageFindsTheClosestInterface() {
        assertEquals(AppLanguage.QuebecFrench, AppLanguage.fromTag("fr-CA"))
        assertEquals(AppLanguage.QuebecFrench, AppLanguage.fromTag("fr-Latn-CA"))
        assertEquals(AppLanguage.French, AppLanguage.fromTag("fr"))
        assertEquals(AppLanguage.French, AppLanguage.fromTag("fr-BE"))
        assertEquals(AppLanguage.English, AppLanguage.fromTag("en-GB"))
        assertEquals(AppLanguage.System, AppLanguage.fromTag("de-DE"))
        assertEquals(AppLanguage.System, AppLanguage.fromTag(""))
    }

    @Test
    fun everyLanguageMatchesItsOwnTag() {
        AppLanguage.entries.forEach { assertEquals(it, AppLanguage.fromTag(it.tag)) }
    }
}
