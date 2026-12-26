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

import app.ouilearn.core.deck.Region
import app.ouilearn.data.Settings
import app.ouilearn.data.VoiceAccent
import app.ouilearn.ui.platform.Speaker
import app.ouilearn.ui.platform.SpeechEnd
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Reads French aloud with the computer's own voices, through the system's speech command: Speech
 * Dispatcher on Linux (eSpeak NG where it isn't installed, as in the Flatpak), `say` on macOS and
 * the Windows speech API through PowerShell. Each text is one short process, stopped when another
 * starts or the screen asks.
 */
class DesktopSpeaker(private val find: () -> SpeechEngine? = { SpeechEngine.find() }) : Speaker {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _speaking = MutableStateFlow<String?>(null)
    override val speaking: StateFlow<String?> = _speaking.asStateFlow()
    private var process: Process? = null

    @Volatile
    private var engine: SpeechEngine? = null

    /** The text asked for last, from when it is asked for until it has been read or stopped. */
    private var asked: Request? = null

    /** The command silencing the speech stopped last, which the next text waits for. */
    private var silencing: Process? = null

    /** [end] gets the answer for a text that is part of a longer one being [read]. */
    private class Request(val text: String, val end: CompletableDeferred<SpeechEnd>? = null)

    @Synchronized
    override fun say(text: String, settings: Settings) {
        if (text.isBlank()) return
        if (asked?.text == text) return stop()
        stop()
        begin(Request(text), settings)
    }

    override suspend fun read(texts: List<String>, settings: Settings, onStart: (Int) -> Unit): SpeechEnd {
        stop()
        if (withContext(Dispatchers.IO) { voice() }?.french != true) return SpeechEnd.NoVoice
        texts.forEachIndexed { i, text ->
            onStart(i)
            val end = CompletableDeferred<SpeechEnd>()
            // A word asked for since the last paragraph ended is read instead of this one.
            val free = synchronized(this) { (asked == null).also { if (it) begin(Request(text, end), settings) } }
            if (!free) return SpeechEnd.Stopped
            try {
                val how = end.await()
                if (how != SpeechEnd.Finished) return how
            } catch (e: CancellationException) {
                synchronized(this) { if (asked?.end === end) stop() }
                throw e
            }
        }
        return SpeechEnd.Finished
    }

    /** The computer's speech command, looked for again until there is one with a French voice, as the learner may have added it since. */
    private fun voice(): SpeechEngine? = engine?.takeIf { it.french } ?: find().also { engine = it }

    @Synchronized
    private fun begin(request: Request, settings: Settings) {
        asked = request
        // Off the screen's thread: finding or starting a command and handing it a long paragraph can take a moment.
        scope.launch {
            when (val voice = voice()) {
                null -> finished(request, NO_FRENCH_VOICE)
                else -> run(request, voice.command(request.text, accent(settings), settings.speechRate), voice.input(request.text))
            }
        }
    }

    private fun run(request: Request, command: List<String>, input: String?) {
        // Speech Dispatcher's cancel silences whatever it is reading when it arrives, so the next
        // text starts once the cancel is through, or the cancel could take that one instead.
        val before = synchronized(this) { silencing }
        val _ = before?.waitFor(SILENCE_WAIT_MS, TimeUnit.MILLISECONDS)
        val started = synchronized(this) {
            if (asked !== request) return
            try {
                ProcessBuilder(command).redirectErrorStream(true).start()
            } catch (_: Exception) {
                asked = null
                request.end?.complete(SpeechEnd.Failed)
                return
            }.also {
                process = it
                _speaking.value = request.text
            }
        }
        // The command can stop on its own before it reads its input, and stopping it closes its
        // output, which can land in the middle of this read.
        try {
            started.outputStream.use { out -> input?.let { out.write(it.toByteArray()) } }
        } catch (_: IOException) {
        }
        try {
            started.inputStream.use { it.transferTo(OutputStream.nullOutputStream()) }
        } catch (_: IOException) {
        }
        finished(request, started.waitFor())
    }

    @Synchronized
    override fun stop() {
        val before = asked
        asked = null
        before?.end?.complete(SpeechEnd.Stopped)
        val running = process ?: return
        process = null
        _speaking.value = null
        running.destroy()
        engine?.stopCommand()?.let { command ->
            silencing = runCatching { ProcessBuilder(command).start() }.getOrNull()
        }
    }

    @Synchronized
    private fun finished(request: Request, exit: Int) {
        if (asked !== request) return
        asked = null
        process = null
        _speaking.value = null
        val how = when (exit) {
            0 -> SpeechEnd.Finished
            NO_FRENCH_VOICE -> SpeechEnd.NoVoice
            else -> SpeechEnd.Failed
        }
        request.end?.complete(how)
    }

    private fun accent(settings: Settings): VoiceAccent = when (settings.voiceAccent) {
        VoiceAccent.FollowRegion -> if (settings.region == Region.Quebec) VoiceAccent.Quebec else VoiceAccent.France
        else -> settings.voiceAccent
    }

    private companion object {
        const val SILENCE_WAIT_MS = 1_000L
    }
}

/** What the Windows command exits with when no French voice is installed. */
private const val NO_FRENCH_VOICE = 3

/** A speech command and how to call it; [command] never puts the text where it could be read as an option. */
sealed class SpeechEngine {
    /** The command line that reads [text] in [accent] at [rate] (1 is normal speed). */
    abstract fun command(text: String, accent: VoiceAccent, rate: Float): List<String>

    /** What to write to the command's input, for commands that read the text from there. */
    open fun input(text: String): String? = null

    /** False when the computer is known to have no French voice; Windows says so only once it is asked to read. */
    open val french: Boolean = true

    /** A command that silences speech already handed to a service, which stopping the process doesn't. */
    open fun stopCommand(): List<String>? = null

    /** Speech Dispatcher, which KDE and GNOME both use; it picks the French voice of its own engine. */
    data class SpeechDispatcher(val path: String) : SpeechEngine() {
        override fun command(text: String, accent: VoiceAccent, rate: Float) =
            listOf(path, "--wait", "--language", "fr", "--rate", (((rate - 1f) * 100).roundToInt().coerceIn(-100, 100)).toString(), "--", text)

        override fun stopCommand() = listOf(path, "--cancel")
    }

    /** eSpeak NG, robotic but available everywhere it is installed; it has no Canadian French voice. */
    data class ESpeak(val path: String) : SpeechEngine() {
        override fun command(text: String, accent: VoiceAccent, rate: Float) =
            listOf(path, "-v", "fr", "-s", (175 * rate).toInt().toString(), "--stdin")

        override fun input(text: String) = text
    }

    /** macOS's own voices: [france] and [canada] are the names `say -v ?` lists for fr_FR and fr_CA. */
    data class Say(val france: String?, val canada: String?) : SpeechEngine() {
        override val french = france != null || canada != null

        override fun command(text: String, accent: VoiceAccent, rate: Float): List<String> {
            val voice = (if (accent == VoiceAccent.Quebec) canada ?: france else france ?: canada)
            return listOfNotNull("say", voice?.let { "-v" }, voice, "-r", (180 * rate).toInt().toString())
        }

        override fun input(text: String) = text
    }

    /** The Windows speech API, with the first voice for the accent's culture, or any French one. */
    data object WindowsSpeech : SpeechEngine() {
        override fun command(text: String, accent: VoiceAccent, rate: Float): List<String> {
            val culture = if (accent == VoiceAccent.Quebec) "fr-CA" else "fr-FR"
            // System.Speech's rate runs from -10 to 10, 0 being normal.
            val speed = ((rate - 1f) * 10).roundToInt().coerceIn(-10, 10)
            val script = "[Console]::InputEncoding = [Text.Encoding]::UTF8; " +
                "Add-Type -AssemblyName System.Speech; " +
                "\$s = New-Object System.Speech.Synthesis.SpeechSynthesizer; " +
                "\$v = \$s.GetInstalledVoices() | ForEach-Object { \$_.VoiceInfo } | Where-Object { \$_.Culture.Name -like 'fr-*' } | " +
                "Sort-Object { \$_.Culture.Name -ne '$culture' } | Select-Object -First 1; " +
                "if (-not \$v) { exit $NO_FRENCH_VOICE }; \$s.SelectVoice(\$v.Name); \$s.Rate = $speed; \$s.Speak([Console]::In.ReadToEnd())"
            return listOf("powershell", "-NoProfile", "-NonInteractive", "-Command", script)
        }

        override fun input(text: String) = text
    }

    companion object {
        /** The speech command this computer has, or null when it has none. */
        fun find(
            os: String = System.getProperty("os.name").orEmpty(),
            onPath: (String) -> String? = ::onPath,
            macVoices: () -> String = { runCatching { ProcessBuilder("say", "-v", "?").start().inputStream.bufferedReader().readText() }.getOrDefault("") },
        ): SpeechEngine? = when {
            os.startsWith("Windows") -> WindowsSpeech
            os.startsWith("Mac") -> macVoices().let { list -> Say(voiceFor(list, "fr_FR"), voiceFor(list, "fr_CA")) }
            else -> onPath("spd-say")?.let(::SpeechDispatcher)
                ?: (onPath("espeak-ng") ?: onPath("espeak"))?.let(::ESpeak)
        }

        /**
         * The first voice in `say -v ?`'s list for [locale] that isn't one of [ELOQUENCE], or the first
         * of those. Each line is a name, a locale, then "#" and a sample.
         */
        fun voiceFor(list: String, locale: String): String? {
            val names = list.lineSequence()
                .map { it.substringBefore('#').trimEnd() }
                .filter { it.endsWith(" $locale") }
                .map { it.removeSuffix(locale).trim() }
                .toList()
            return names.firstOrNull { it.substringBefore(" (") !in ELOQUENCE } ?: names.firstOrNull()
        }

        /**
         * The old robotic voices every Mac has since macOS 13, listed as "Eddy (French (France))".
         * The list is in alphabetical order, so they come before Thomas.
         */
        private val ELOQUENCE = setOf("Eddy", "Flo", "Grandma", "Grandpa", "Jacques", "Reed", "Rocko", "Sandy", "Shelley")

        private fun onPath(name: String): String? = System.getenv("PATH").orEmpty().split(File.pathSeparatorChar)
            .map { File(it, name) }
            .firstOrNull { it.isFile && it.canExecute() }
            ?.absolutePath
    }
}
