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

package app.ouilearn.core

import app.ouilearn.core.search.SettingsSearch
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SettingsSearchTest {
    private fun strings(language: String): Map<String, String> =
        Regex("<string name=\"([^\"]+)\"[^>]*>(.*?)</string>", RegexOption.DOT_MATCHES_ALL)
            .findAll(File("../ui/src/commonMain/composeResources/$language/strings.xml").readText())
            .associate { it.groupValues[1] to it.groupValues[2] }

    private val english = strings("values")
    private val french = strings("values-fr")

    /** The French of Québec, which has a file of its own only for what differs. */
    private val quebec = french + strings("values-fr-rCA")

    private fun finds(typed: String, vararg settings: String) {
        for (language in listOf(english, french, quebec)) for (setting in settings) {
            val texts = listOfNotNull(language.getValue(setting), language["${setting}_help"], language["${setting}_summary"])
            assertTrue(SettingsSearch(typed).matches(texts), "“$typed” doesn’t find ${language[setting]}")
        }
    }

    @Test
    fun aSettingIsFoundByWhatPeopleCallIt() {
        finds("font size", "settings_ui_text_size", "settings_app_size")
        finds("bigger", "settings_ui_text_size", "settings_app_size")
        finds("taille police", "settings_ui_text_size", "settings_app_size")
        finds("zoom", "settings_app_size")
        finds("langue", "settings_language")
        finds("language", "settings_language")
        finds("mute", "settings_sounds", "settings_sound_volume")
        finds("turn off sounds", "settings_sounds")
        finds("notifications", "settings_reminder_enabled")
        finds("alarm", "settings_reminder_enabled")
        finds("themes", "settings_theme")
        finds("mode sombre", "settings_pure_black")
        finds("color", "settings_colours")
        finds("couleurs", "settings_colours")
        finds("delete", "reset_title")
        finds("tutorial", "settings_replay_tour")
        finds("swear", "settings_show_explicit")
        finds("shuffle", "settings_order")
        finds("sync", "backup_export", "backup_import", "auto_backup")
        finds("forget", "settings_retention")
        finds("voix", "settings_test_voice")
        finds("bug", "feedback_bug")
        finds("bogue", "feedback_bug")
        finds("licence", "about_title")
        finds("rating", "settings_rate")
        finds("play store", "settings_rate")
        finds("évaluer", "settings_rate")
        finds("recommend", "settings_share")
        finds("partager", "settings_share")
        finds("avis", "settings_rate", "feedback_bug")
        finds("target", "settings_retention", "settings_daily_goal")
        finds("foldable", "settings_follow_fold")
        finds("pliable", "settings_follow_fold")
    }

    @Test
    fun theTextsOfASettingStillFindIt() {
        assertTrue(SettingsSearch("daily goa").matches(listOf("Daily goal")))
        assertTrue(SettingsSearch("OBJECTIF").matches(listOf("Objectif quotidien")))
        assertTrue(SettingsSearch("A2").matches(listOf("Your level", "A1 A2 B1")))
        assertTrue(SettingsSearch("the").matches(listOf("See the French first")))
        assertFalse(SettingsSearch("the").matches(listOf("Vibration")))
    }

    @Test
    fun aWordForOneSettingLeavesOthersOut() {
        assertFalse(SettingsSearch("mute").matches(listOf("Daily goal")))
        assertFalse(SettingsSearch("dark").matches(listOf("Vibration")))
        assertFalse(SettingsSearch("font size").matches(listOf("Font for French text")))
        assertFalse(SettingsSearch("theme").matches(listOf("Small tabs", "Appearance")))
        assertFalse(SettingsSearch("privacy").matches(listOf("Compress backups", "About a tenth of the size")))
        assertFalse(SettingsSearch("tutorial").matches(listOf("Tournesol", "Expressions et tournures")))
        assertFalse(SettingsSearch("alarm").matches(listOf("Taux de rappel visé")))
        assertFalse(SettingsSearch("zzz").matches(listOf("Theme")))
    }

    /** A setting that is given another name must not leave the words here leading nowhere. */
    @Test
    fun everyWordLeadsToASetting() {
        val said = (english.values + french.values + quebec.values + strings("values-en-rUS").values).map { listOf(it) }
        val lost = SettingsSearch.NAMES.values.flatten().distinct().filter { to -> said.none { SettingsSearch.says(it, to) } }
        assertEquals(emptyList(), lost)
    }
}
