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

import app.ouilearn.ui.AppLanguage
import app.ouilearn.ui.EnglishChoice
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.allStringResources
import app.ouilearn.ui.res.about_credit_sounds
import app.ouilearn.ui.res.conj_start
import app.ouilearn.ui.res.study_in_french
import java.io.File
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString

/**
 * The American and Canadian strings hold only what their spelling changes, and every other string
 * comes from the British `values`. Each interface the app offers reads its own text for a string
 * that differs and the shared one for a string that doesn't.
 */
class SpellingStringsTest {
    private val before = Locale.getDefault()

    @AfterTest
    fun restore() = Locale.setDefault(before)

    private fun text(language: AppLanguage, english: EnglishChoice, resource: StringResource): String {
        Locale.setDefault(Languages.locale(language, english, Locale.forLanguageTag("de-DE"), "de-DE"))
        return runBlocking { getString(resource) }
    }

    @Test
    fun eachSpellingReadsItsOwnStringsAndTheBritishOnesForTheRest() {
        val english = AppLanguage.English
        assertEquals(SOUNDS_UK, text(english, EnglishChoice.UK, Res.string.about_credit_sounds))
        assertEquals(SOUNDS_US, text(english, EnglishChoice.US, Res.string.about_credit_sounds))
        assertEquals(SOUNDS_US, text(english, EnglishChoice.Canada, Res.string.about_credit_sounds))
        assertEquals("Start practising", text(english, EnglishChoice.UK, Res.string.conj_start))
        assertEquals("Start practicing", text(english, EnglishChoice.US, Res.string.conj_start))
        // Canada practises, as Britain does: the Canadian copy leaves this string out.
        assertEquals("Start practising", text(english, EnglishChoice.Canada, Res.string.conj_start))
        for (choice in EnglishChoice.offered) {
            assertEquals("How do you say it in French?", text(english, choice, Res.string.study_in_french))
        }
    }

    @Test
    fun otherEnglishLocalesReadTheBritishStrings() {
        // An English with no copy of its own reads the British values, not another country's copy.
        for (tag in listOf("en", "en-GB", "en-AU", "en-IE", "en-NZ", "en-IN")) {
            Locale.setDefault(Locale.forLanguageTag(tag))
            assertEquals(SOUNDS_UK, runBlocking { getString(Res.string.about_credit_sounds) }, tag)
            assertEquals("Start practising", runBlocking { getString(Res.string.conj_start) }, tag)
        }
    }

    @Test
    fun quebecReadsItsOwnStringsAndTheFrenchOnesForTheRest() {
        // The Québec copy holds only the strings Québec changes, so each of those reads differently
        // from France French, and every other string reads as it does in France.
        val folder = generateSequence(File("").canonicalFile) { it.parentFile }
            .map { File(it, "ui/src/commonMain/composeResources/values-fr-rCA/strings.xml") }
            .first { it.isFile }
        val own = Regex("""<string name="([a-z0-9_]+)"""").findAll(folder.readText()).map { it.groupValues[1] }.toSet()
        assertTrue(own.isNotEmpty())
        val french = Res.allStringResources
        assertTrue(own.all { it in french })
        for ((name, resource) in french) {
            val france = text(AppLanguage.French, EnglishChoice.Default, resource)
            val quebec = text(AppLanguage.QuebecFrench, EnglishChoice.Default, resource)
            if (name in own) assertNotEquals(france, quebec, name) else assertEquals(france, quebec, name)
            assertTrue(!Regex("""[ \u00a0\u202f][?!;]""").containsMatchIn(quebec), "$name: $quebec")
        }
    }

    @Test
    fun frenchAndQuebecFrenchAreUntouched() {
        assertEquals("Comment le dit-on en français\u00a0?", text(AppLanguage.French, EnglishChoice.Default, Res.string.study_in_french))
        assertEquals("Comment le dit-on en français?", text(AppLanguage.QuebecFrench, EnglishChoice.Default, Res.string.study_in_french))
        assertEquals("Commencer", text(AppLanguage.QuebecFrench, EnglishChoice.Default, Res.string.conj_start))
    }

    private companion object {
        const val SOUNDS_UK = "Sound effects, synthesised for OuiLearn by tools/make_sounds.py"
        const val SOUNDS_US = "Sound effects, synthesized for OuiLearn by tools/make_sounds.py"
    }
}
