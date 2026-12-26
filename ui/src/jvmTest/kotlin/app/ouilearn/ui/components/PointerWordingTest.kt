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

import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.reading_tap_hint
import app.ouilearn.ui.res.reading_tap_hint_click
import app.ouilearn.ui.res.settings_reminders
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PointerWordingTest {
    private val root = generateSequence(File("").canonicalFile) { it.parentFile }
        .first { File(it, "settings.gradle.kts").exists() }

    private fun strings(folder: String): Map<String, String> =
        Regex("""<string name="([^"]+)"[^>]*>(.*?)</string>""", RegexOption.DOT_MATCHES_ALL)
            .findAll(File(root, "ui/src/commonMain/composeResources/$folder/strings.xml").readText())
            .associate { it.groupValues[1] to it.groupValues[2] }

    @Test
    fun theDesktopSaysClick() {
        assertEquals(Res.string.reading_tap_hint_click, pointerWording(Res.string.reading_tap_hint))
        assertEquals(Res.string.settings_reminders, pointerWording(Res.string.settings_reminders))
    }

    @Test
    fun everyStringThatSaysTapHasAClickVersion() {
        // About describes what the word data makes possible rather than telling anyone what to do.
        val describes = setOf("about_content_body")
        // The tour's last page tells phone users to swipe between tabs.
        val swiping = setOf("tour_settings_body")
        // Where to add a voice, the silent mode, and swiping differ between a computer and a phone.
        val devices = setOf("listen_no_voice_help", "settings_sounds_help", "settings_folder_general")
        val tap = Regex("""(?:\b|(?<=\\n))[Tt]ap\b""")
        val tapping = strings("values").filter { (name, text) ->
            name !in describes && !name.endsWith("_click") && tap.containsMatchIn(text)
        }.keys + swiping + devices
        assertEquals(tapping, clickWording.keys.map { it.key }.toSet())
        for ((tap, click) in clickWording) assertEquals("${tap.key}_click", click.key)
        for (folder in listOf("values", "values-fr", "values-fr-rCA", "values-en-rUS", "values-en-rCA")) {
            // The American, Canadian and Québec copies hold only what they change.
            val texts = when {
                folder.startsWith("values-en-") -> strings("values") + strings(folder)
                folder == "values-fr-rCA" -> strings("values-fr") + strings(folder)
                else -> strings(folder)
            }
            for (name in tapping) {
                val text = texts["${name}_click"]
                assertTrue(text != null, "$folder has no ${name}_click")
                assertTrue(!Regex("""\b[Tt]ap\b|[Tt]ouch""").containsMatchIn(text), "$folder ${name}_click: $text")
            }
        }
    }
}
