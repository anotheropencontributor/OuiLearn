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

    @Test
    fun threeChoicesByNameWithNoDefault() {
        assertEquals(listOf(AppLanguage.English, AppLanguage.French, AppLanguage.QuebecFrench), AppLanguage.offered)
    }

    @Test
    fun followingTheDeviceSelectsTheDevicesLanguage() {
        assertEquals(AppLanguage.QuebecFrench, AppLanguage.shown(AppLanguage.System, AppLanguage.QuebecFrench))
        assertEquals(AppLanguage.French, AppLanguage.shown(AppLanguage.System, AppLanguage.French))
        assertEquals(AppLanguage.English, AppLanguage.shown(AppLanguage.System, AppLanguage.English))
        // A device in a language the app doesn't have gets English.
        assertEquals(AppLanguage.English, AppLanguage.shown(AppLanguage.System, AppLanguage.System))
        // A language picked by name stays selected.
        assertEquals(AppLanguage.English, AppLanguage.shown(AppLanguage.English, AppLanguage.QuebecFrench))
        assertEquals(AppLanguage.French, AppLanguage.shown(AppLanguage.French, AppLanguage.English))
    }

    @Test
    fun pickingTheDevicesLanguageKeepsFollowingTheDevice() {
        assertEquals(AppLanguage.System, AppLanguage.choose(AppLanguage.QuebecFrench, AppLanguage.QuebecFrench))
        assertEquals(AppLanguage.System, AppLanguage.choose(AppLanguage.English, AppLanguage.System))
        assertEquals(AppLanguage.English, AppLanguage.choose(AppLanguage.English, AppLanguage.QuebecFrench))
        assertEquals(AppLanguage.QuebecFrench, AppLanguage.choose(AppLanguage.QuebecFrench, AppLanguage.French))
        // Whatever is picked, the same choice shows as selected afterwards.
        for (system in AppLanguage.entries) {
            for (option in AppLanguage.offered) {
                assertEquals(option, AppLanguage.shown(AppLanguage.choose(option, system), system))
            }
        }
    }
}
