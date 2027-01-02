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

package app.ouilearn

import android.app.Application
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Intent
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.provider.OpenableColumns
import app.ouilearn.core.reading.OwnParagraph
import app.ouilearn.core.reading.OwnText
import app.ouilearn.core.reading.OwnTextForm
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineCode
import app.ouilearn.core.routine.RoutineItem
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.wordlist.ListFile
import app.ouilearn.ui.Launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowContentResolver
import kotlin.time.Duration.Companion.seconds
import kotlin.time.measureTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class LaunchTest {
    @Test
    fun selectedTextIsLookedUp() {
        val intent = Intent(Intent.ACTION_PROCESS_TEXT).putExtra(Intent.EXTRA_PROCESS_TEXT, "  « relou ! »\n")
        assertEquals(Launch.LookUp("relou"), Launch.from(intent))
    }

    /** A whole paragraph is no word to look for. It can be kept or read, as when it is shared. */
    @Test
    fun aSelectedParagraphIsKept() {
        val long = "Le cours de jeudi aura lieu à 14 h dans la salle 204, au deuxième étage du bâtiment des langues."
        assertEquals(Launch.Keep(long), Launch.from(Intent(Intent.ACTION_PROCESS_TEXT).putExtra(Intent.EXTRA_PROCESS_TEXT, long)))
        assertEquals(Launch.Search, Launch.from(Intent(Intent.ACTION_PROCESS_TEXT).putExtra(Intent.EXTRA_PROCESS_TEXT, "https://example.org/article")))
    }

    @Test
    fun sharedTextIsLookedUp() {
        val intent = Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_TEXT, "\"avoir beau\"")
        assertEquals(Launch.LookUp("avoir beau"), Launch.from(intent))
    }

    @Test
    fun sharedLinkOpensAnEmptySearch() {
        val intent = Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_TEXT, "https://example.org/article")
        assertEquals(Launch.Search, Launch.from(intent))
    }

    /** A short line is looked up as before. A longer text, or one of several lines, can go into a note, whole. */
    @Test
    fun aLongerSharedTextIsKept() {
        fun shared(text: String) = Launch.from(Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_TEXT, text))
        assertEquals(Launch.Keep("Cours déplacé\nBonjour à tous,\n\nà jeudi !"), shared("Cours déplacé\r\nBonjour à tous,\r\n\r\nà jeudi !\n"))
        val long = "Le cours de jeudi aura lieu à 14 h dans la salle 204, au deuxième étage du bâtiment des langues."
        assertEquals(Launch.Keep(long), shared(long))
        // A browser puts the page's address under the words that were shared.
        assertEquals(Launch.LookUp("avoir beau"), shared("« avoir beau »\nhttps://example.org/article"))
        assertEquals(Launch.Keep(long), shared("\"$long\"\nhttps://example.org/article#:~:text=Le%20cours"))
        // Quotes inside it are the text's own.
        assertEquals(Launch.Keep("\"Non\", dit-elle.\n\"Oui.\""), shared("\"Non\", dit-elle.\n\"Oui.\"\nhttps://example.org/article"))
        // The links of a longer text are part of it.
        val lesson = "À lire :\nhttps://example.org/un\nÀ écouter :\nhttps://example.org/deux\nÀ jeudi"
        assertEquals(Launch.Keep(lesson), shared(lesson))
        val huge = "mot ".repeat(20_000).trim()
        assertEquals(Launch.Keep(huge), shared(huge))
        // The text-selection menu says "look up", so a few words are looked up even over two lines.
        val selected = Intent(Intent.ACTION_PROCESS_TEXT).putExtra(Intent.EXTRA_PROCESS_TEXT, "premier\nsecond")
        assertEquals(Launch.LookUp("premier"), Launch.from(selected))
    }

    /** A file manager shares a text file without its text beside it. */
    @Test
    fun aSharedTextFileIsRead() {
        val resolver = RuntimeEnvironment.getApplication().contentResolver
        val file = Uri.parse("content://org.example.files/cours.txt")
        fun shared(bytes: ByteArray): Launch {
            shadowOf(resolver).registerInputStream(file, bytes.inputStream())
            return Launch.fromFile(resolver, file)
        }
        val intent = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_STREAM, file)
        assertEquals(file, sharedFile(intent))
        val text = "Cours déplacé\nà jeudi !"
        assertEquals(Launch.Keep(text), shared(text.toByteArray()))
        assertEquals(Launch.Keep(text), shared("\uFEFF$text".toByteArray()))
        assertEquals(Launch.Keep(text), shared(text.toByteArray(Charsets.UTF_16)))
        assertEquals(Launch.Keep(text), shared(text.toByteArray(charset("windows-1252"))))
        assertEquals(Launch.LookUp("grenouille"), shared("grenouille\n".toByteArray()))
        // One that is far too long comes cut, never inside a letter.
        assertEquals(500_000, (shared("é".repeat(700_000).toByteArray()) as Launch.Keep).text.length)
        assertEquals(500_000, (shared(("a" + "é".repeat(700_000)).toByteArray()) as Launch.Keep).text.length)
        assertEquals(Launch.NotRead(ListFile.Empty), shared(ByteArray(0)))
        assertEquals(Launch.NotRead(ListFile.Empty), shared(" \r\n".toByteArray()))
        assertEquals(Launch.NotRead(), Launch.fromFile(resolver, Uri.parse("content://org.example.files/gone.txt")))
        // Something else that is called a text file.
        assertEquals(Launch.NotRead(ListFile.OtherKind), shared(byteArrayOf(0x42, 0, 0x17, 0x7F)))
        assertEquals(Launch.NotRead(ListFile.OtherKind), shared("%PDF-1.7\n%âãÏÓ".toByteArray()))
        assertEquals(Launch.NotRead(ListFile.OtherKind), shared(text.toByteArray(Charsets.UTF_16LE)))
        // The text beside a file comes first, unless the file is a table, and only another app's file is read.
        assertEquals(null, sharedFile(Intent(intent).putExtra(Intent.EXTRA_TEXT, "chat")))
        assertEquals(file, sharedFile(Intent(intent).setType("text/csv").putExtra(Intent.EXTRA_TEXT, "My words")))
        assertEquals(null, sharedFile(Intent(intent).putExtra(Intent.EXTRA_STREAM, Uri.parse("file:///data/data/app.ouilearn/files/x"))))
    }

    /** A spreadsheet's list comes as its words, whether the other app names its type or only the file. */
    @Test
    fun aSharedTableIsRead() {
        val resolver = RuntimeEnvironment.getApplication().contentResolver
        fun shared(type: String, name: String, bytes: ByteArray): Launch {
            val file = Uri.parse("content://org.example.sheets/1")
            ShadowContentResolver.registerProviderInternal("org.example.sheets", OneFile(type, name))
            shadowOf(resolver).registerInputStream(file, bytes.inputStream())
            return Launch.fromFile(resolver, file)
        }
        val words = Launch.Keep("French\tEnglish\nla gare\tstation, terminal\nle quai\tplatform")
        val commas = "French,English\r\nla gare,\"station, terminal\"\r\nle quai,platform\r\n".toByteArray()
        assertEquals(words, shared("text/csv", "Leçon 4", commas))
        assertEquals(words, shared("text/comma-separated-values", "mots.csv", commas))
        assertEquals(words, shared("text/plain", "mots.CSV", commas))
        assertEquals(words, shared("text/tab-separated-values", "mots.tsv", "French\tEnglish\nla gare\tstation, terminal\nle quai\tplatform".toByteArray()))
        // A text file is kept as it is written.
        assertEquals(Launch.Keep("gare, station\nquai, platform"), shared("text/plain", "mots.txt", "gare, station\nquai, platform".toByteArray()))
        assertEquals(Launch.NotRead(ListFile.TooLarge(ListFile.BYTES)), shared("text/csv", "mots.csv", ByteArray(ListFile.BYTES + 1) { 65 }))
    }

    /** An app that shares one file, called [name]. */
    private class OneFile(private val type: String, private val name: String) : ContentProvider() {
        override fun onCreate() = true
        override fun getType(uri: Uri) = type
        override fun query(uri: Uri, projection: Array<String>?, selection: String?, selectionArgs: Array<String>?, sortOrder: String?): Cursor =
            MatrixCursor(arrayOf(OpenableColumns.DISPLAY_NAME)).apply { addRow(arrayOf(name)) }
        override fun insert(uri: Uri, values: ContentValues?): Uri? = null
        override fun delete(uri: Uri, selection: String?, selectionArgs: Array<String>?) = 0
        override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<String>?) = 0
    }

    /** A routine someone sent opens as one, shared or selected, whatever stands around its code. */
    @Test
    fun aSharedRoutineOpens() {
        val routine = Routine(name = "Avant le voyage", items = listOf(RoutineItem(RoutineKind.LeOuLa, 15)))
        val code = RoutineCode.write(routine)
        val message = "Regarde ma routine !\n\nAvant le voyage\n• Le or la?, 15\n\n$code\n\nÀ demain"
        assertEquals(Launch.Received(message), Launch.from(Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_TEXT, message)))
        assertEquals(Launch.Received(code), Launch.from(Intent(Intent.ACTION_PROCESS_TEXT).putExtra(Intent.EXTRA_PROCESS_TEXT, code)))
        // The app's name alone is no routine.
        assertEquals(Launch.LookUp("OuiLearn routine"), Launch.from(Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_TEXT, "OuiLearn routine")))
    }

    /** A text for Reading comes whole, however long, alone or after a routine. */
    @Test
    fun aSharedTextOpensWhole() {
        val text = OwnText("Une fin de semaine", List(200) { OwnParagraph("Samedi matin, notre classe a pris l’autobus pour Québec, numéro $it.") })
        val message = "Bonjour,\n\n${OwnTextForm.write(text)}\n\nÀ jeudi !"
        assertEquals(Launch.Received(message), Launch.from(Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_TEXT, message)))
        assertEquals(Launch.Received(message), Launch.from(Intent(Intent.ACTION_PROCESS_TEXT).putExtra(Intent.EXTRA_PROCESS_TEXT, message)))
        val routine = RoutineCode.write(Routine(items = listOf(RoutineItem(RoutineKind.LeOuLa, 15)))) + "\n\n" + message
        assertEquals(Launch.Received(routine), Launch.from(Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_TEXT, routine)))
    }

    @Test
    fun aLineThatOnlyLooksLikeALinkIsReadQuickly() {
        val took = measureTime {
            val line = "://".repeat(100_000) + " x"
            assertEquals(Launch.Keep(line), Launch.from(Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_TEXT, line)))
        }
        assertTrue("$took", took < 5.seconds)
    }

    @Test
    fun shortcutsAndPlainLaunches() {
        assertEquals(Launch.Study, Launch.from(Intent(Launch.ACTION_STUDY)))
        assertEquals(Launch.Gender, Launch.from(Intent(Launch.ACTION_GENDER)))
        assertEquals(Launch.Search, Launch.from(Intent(Launch.ACTION_SEARCH)))
        assertEquals(null, Launch.from(Intent(Intent.ACTION_MAIN)))
        assertEquals(Launch.Today, Launch.from(Intent(Intent.ACTION_MAIN).putExtra(Launch.EXTRA_TODAY, true)))
        assertEquals(null, Launch.from(null))
    }

    @Test
    fun cleanKeepsWordsAndTrimsTheRest() {
        assertEquals("aujourd’hui", Launch.clean("aujourd’hui,"))
        assertEquals("c'est-à-dire", Launch.clean("(c'est-à-dire)"))
        assertEquals("pomme de terre", Launch.clean("pomme   de\tterre"))
        assertEquals("premier", Launch.clean("\n\npremier\nsecond"))
        assertEquals(80, Launch.clean("a".repeat(200)).length)
        assertEquals("", Launch.clean(" … "))
    }
}
