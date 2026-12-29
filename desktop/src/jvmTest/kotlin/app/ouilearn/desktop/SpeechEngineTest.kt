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

import app.ouilearn.data.VoiceAccent
import java.io.File
import java.io.IOException
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SpeechEngineTest {
    @Test
    fun speechDispatcherNeverTakesTheTextForAnOption() {
        val engine = SpeechEngine.SpeechDispatcher("/usr/bin/spd-say")
        val command = engine.command("-ence", VoiceAccent.France, 1.5f)
        assertTrue("-ence" !in command)
        // One line, since it reads each line on its own.
        assertEquals("Un texte de deux lignes.\n", engine.input("Un texte\nde deux lignes."))
        // A letter that isn't in Latin-1 would reach some voices as a question mark.
        assertEquals("« L'oeuf de ma soeur... »\n", engine.input("« L’œuf de ma sœur… »"))
        // It cuts a line of more than 16 KB, so a very long text has shorter ones, between words.
        val long = "été ".repeat(6_000).trim()
        val lines = engine.input(long).trimEnd().lines()
        assertTrue(lines.size > 1 && lines.all { it.toByteArray().size < 16_000 })
        assertEquals(long, lines.joinToString(" "))
        assertEquals("50", command[command.indexOf("--rate") + 1])
        assertEquals("fr", command[command.indexOf("--language") + 1])
    }

    /** Windows' steps are even factors: 5 down is 0.58 of the normal speed, and 3 up is 1.39. */
    @Test
    fun aSpeedIsTheNearestOneTheVoiceHas() {
        for ((rate, speed) in listOf(0.5f to -6, 0.6f to -5, 0.8f to -2, 1f to 0, 1.2f to 2, 1.4f to 3, 1.5f to 4)) {
            assertTrue("\$s.Rate = $speed;" in SpeechEngine.WindowsSpeech().command("chat", VoiceAccent.France, rate).last(), "$rate")
        }
    }

    @Test
    fun eSpeakAndSayReadTheTextFromTheirInput() {
        val espeak = SpeechEngine.ESpeak("/usr/bin/espeak-ng")
        assertTrue("-ence" !in espeak.command("-ence", VoiceAccent.France, 1f))
        assertEquals("-ence", espeak.input("-ence"))
        assertEquals(listOf("87", "145", "203"), listOf(0.6f, 1f, 1.4f).map { espeak.command("chat", VoiceAccent.France, it)[4] })
        val say = SpeechEngine.Say("Thomas", "Amélie")
        assertEquals(listOf("say", "-v", "Amélie", "-r", "180"), say.command("chat", VoiceAccent.Quebec, 1f))
        assertEquals("Thomas", say.command("chat", VoiceAccent.France, 1f)[2])
    }

    @Test
    fun picksTheMacVoicesFromSaysList() {
        val list = """
            Alex                en_US    # Most people recognize me by my voice.
            Amélie              fr_CA    # Bonjour, je m’appelle Amélie.
            Thomas              fr_FR    # Bonjour, je m’appelle Thomas.
        """.trimIndent()
        assertEquals("Thomas", SpeechEngine.voiceFor(list, "fr_FR"))
        assertEquals("Amélie", SpeechEngine.voiceFor(list, "fr_CA"))
        assertNull(SpeechEngine.voiceFor(list, "fr_BE"))
    }

    @Test
    fun aMacsRoboticVoicesComeLast() {
        val robotic = """
            Eddy (French (Canada)) fr_CA    # Bonjour! Je m’appelle Eddy.
            Eddy (French (France)) fr_FR    # Bonjour, je m’appelle Eddy.
            Jacques             fr_FR    # Bonjour, je m’appelle Jacques.
        """.trimIndent()
        val list = "Amélie              fr_CA    # Bonjour! Je m’appelle Amélie.\n$robotic\nThomas              fr_FR    # Bonjour, je m’appelle Thomas."
        assertEquals("Thomas", SpeechEngine.voiceFor(list, "fr_FR"))
        assertEquals("Amélie", SpeechEngine.voiceFor(list, "fr_CA"))
        assertEquals("Eddy (French (France))", SpeechEngine.voiceFor(robotic, "fr_FR"))
    }

    /** A Mac set to French, which has its own words for some of the names. */
    @Test
    fun aRoboticVoiceIsKnownByItsBracketsToo() {
        val list = """
            Grand-mère (Français (France)) fr_FR    # Bonjour, je m’appelle Grand-mère.
            Thomas              fr_FR    # Bonjour, je m’appelle Thomas.
        """.trimIndent()
        assertEquals("Thomas", SpeechEngine.voiceFor(list, "fr_FR"))
    }

    @Test
    fun aMacsBetterVoiceComesFirst() {
        fun best(vararg names: String) = SpeechEngine.voiceFor(names.joinToString("\n") { "$it fr_CA    # Bonjour." }, "fr_CA")
        assertEquals("Chantal (Enhanced)", best("Amélie", "Chantal (Enhanced)", "Eddy (French (Canada))"))
        assertEquals("Amélie (Premium)", best("Amélie", "Amélie (Enhanced)", "Amélie (Premium)"))
        assertEquals("Amélie (de qualité)", best("Amélie", "Amélie (de qualité)"))
    }

    @Test
    fun windowsAsksForTheAccentsCulture() {
        val script = SpeechEngine.WindowsSpeech().command("chat", VoiceAccent.Quebec, 0.5f).last()
        assertTrue("'fr-CA'" in script)
        assertTrue("Rate = -6" in script)
        assertTrue("-ne 'C0C'" in script)
        assertTrue("-ne '40C'" in SpeechEngine.WindowsSpeech().command("chat", VoiceAccent.France, 1f).last())
        // It is one line of PowerShell, whose own quotes would end where Java's begin.
        assertTrue('\n' !in script && '"' !in script)
    }

    @Test
    fun linuxPrefersSpeechDispatcherThenESpeak() {
        val both = mapOf("spd-say" to "/usr/bin/spd-say", "espeak-ng" to "/usr/bin/espeak-ng")
        assertIs<SpeechEngine.SpeechDispatcher>(SpeechEngine.find("Linux", onPath = { both[it] }, ask = { "" }))
        assertIs<SpeechEngine.ESpeak>(SpeechEngine.find("Linux", onPath = { if (it == "espeak-ng") "/app/bin/espeak-ng" else null }))
        assertNull(SpeechEngine.find("Linux", onPath = { null }))
    }

    @Test
    fun siwisReadsTheTextFromItsInput() {
        val siwis = SpeechEngine.find("Linux", onPath = { null }, own = "/app/voice")
        assertEquals(SpeechEngine.Siwis("/app/voice"), siwis)
        for (accent in VoiceAccent.entries) assertEquals(listOf("/app/voice", "0.8"), siwis?.command("-chat", accent, 0.8f))
        assertEquals("-chat", siwis?.input("-chat"))
    }

    /** One portable Windows version brings Siwis, and the others have only Windows' own voices. */
    @Test
    fun siwisComesFirstOnWindowsUntilTheComputersVoiceIsChosen() {
        val own = """C:\Élève Noël\OuiLearn\app\resources\french-voice\ouilearn-french-voice.exe"""

        fun find(own: String?, computerVoice: Boolean, ask: (List<String>) -> String? = { error("Windows wasn't to be asked") }) =
            SpeechEngine.find("Windows 11", own = own, computerVoice = computerVoice, ask = ask)
        for (chosen in listOf(false, true)) assertEquals(SpeechEngine.WindowsSpeech(), find(null, chosen))
        assertEquals(SpeechEngine.Siwis(own, SpeechEngine.WindowsSpeech()), find(own, computerVoice = false))
        assertEquals(SpeechEngine.WindowsSpeech(SpeechEngine.Siwis(own)), find(own, computerVoice = true) { "" })
        assertEquals(SpeechEngine.WindowsSpeech(SpeechEngine.Siwis(own)), find(own, computerVoice = true) { throw IOException("too late") })
        // Without a French voice in Windows there is none to choose.
        assertEquals(SpeechEngine.Siwis(own), find(own, computerVoice = true) { null })
        val question = SpeechEngine.WindowsSpeech.HAS_FRENCH.last()
        assertTrue('\n' !in question && '"' !in question && "\\Speech_OneCore\\" in question)
    }

    @Test
    fun thePackagesOwnVoiceIsFoundUnderEachSystemsName() {
        val resources = Files.createTempDirectory("ouilearn-voice").toFile()
        try {
            assertNull(SpeechEngine.ownVoice(null))
            assertNull(SpeechEngine.ownVoice(resources.path))
            for (name in listOf("ouilearn-french-voice.exe", "ouilearn-french-voice")) {
                val program = File(resources, "french-voice/$name")
                program.parentFile.mkdirs()
                program.writeText("")
                program.setExecutable(true)
                assertEquals(program.path, SpeechEngine.ownVoice(resources.path))
            }
        } finally {
            resources.deleteRecursively()
        }
    }

    /** The eSpeak NG that the Flatpak brings isn't the computer's voice. */
    @Test
    fun theFlatpakHasNoVoiceToChoose() {
        for (flatpak in listOf(false, true)) {
            val engine = SpeechEngine.find("Linux", onPath = { it.takeIf { it == "espeak-ng" } }, own = "/app/voice", computerVoice = true, flatpak = flatpak)
            assertEquals(flatpak, engine is SpeechEngine.Siwis)
        }
    }

    /** Without a French voice it reads nothing and says that all went well. */
    @Test
    fun speechDispatcherIsAskedForItsFrenchVoices() {
        val titles = "                     NAME                 LANGUAGE                  VARIANT\n"
        val voices = mapOf(
            "openjtalk" to titles + "                  Default                       ja                     none\n",
            "espeak-ng" to titles + "                Afrikaans                       af                     none\n         French (France)                    fr-FR                     none\n",
            "festival" to titles + "                   siwis                   french                     none\n",
            "rhvoice" to titles + "                    Marie                 fr-FR-x-siwis                     none",
            "generic" to titles,
        )

        fun find(vararg programs: String, espeak: Boolean = false, own: String? = null, computerVoice: Boolean = false) = SpeechEngine.find(
            "Linux",
            onPath = { if (it == "spd-say" || espeak && it == "espeak-ng") "/usr/bin/$it" else null },
            ask = { command -> if ("--list-output-modules" in command) "OUTPUT MODULES\n" + programs.joinToString("\n") else voices[command[2]] },
            own = own,
            computerVoice = computerVoice,
        )
        assertEquals(false, find("openjtalk")?.french)
        assertIs<SpeechEngine.ESpeak>(find("openjtalk", espeak = true))
        assertIs<SpeechEngine.SpeechDispatcher>(find("openjtalk", "espeak-ng", espeak = true))
        for (program in listOf("festival", "rhvoice")) assertEquals(true, find(program)?.french, program)
        // One that doesn't list its voices may have a French one.
        assertEquals(true, find("openjtalk", "generic")?.french)

        // Siwis reads whatever the computer has, until the learner chooses the computer's voice.
        val siwis = "/opt/ouilearn/lib/app/resources/french-voice/ouilearn-french-voice"
        for (programs in listOf(listOf("espeak-ng"), listOf("espeak-ng", "rhvoice"), listOf("rhvoice"), listOf("openjtalk"), listOf("generic"))) {
            assertEquals(siwis, assertIs<SpeechEngine.Siwis>(find(*programs.toTypedArray(), own = siwis), "$programs").path)
        }
        val chosen = assertIs<SpeechEngine.SpeechDispatcher>(find("espeak-ng", "rhvoice", espeak = true, own = siwis, computerVoice = true))
        assertIs<SpeechEngine.ESpeak>(assertIs<SpeechEngine.Siwis>(chosen.otherwise).otherwise)
        assertIs<SpeechEngine.Siwis>(assertIs<SpeechEngine.ESpeak>(find("openjtalk", espeak = true, own = siwis, computerVoice = true)).otherwise)
        // A computer that can't read French has no voice to choose, nor one that could read for Siwis.
        assertEquals(SpeechEngine.Siwis(siwis), find("openjtalk", own = siwis, computerVoice = true))
        assertIs<SpeechEngine.SpeechDispatcher>(find("espeak-ng", espeak = true, own = siwis)?.otherwise)
        assertIs<SpeechEngine.ESpeak>(find("openjtalk", espeak = true, own = siwis)?.otherwise)
        assertNull(find("openjtalk", own = siwis)?.otherwise, "it would say that it has read")

        fun answers(ask: (List<String>) -> String?) = SpeechEngine.find("Linux", onPath = { if (it == "spd-say") it else null }, ask = ask)?.french
        assertEquals(false, answers { null }, "it doesn't start")
        assertEquals(true, answers { throw IOException("too late") })
    }
}
