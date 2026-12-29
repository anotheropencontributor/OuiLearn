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
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Reads French aloud through a command: `say` on macOS and the Windows speech API through PowerShell,
 * with the computer's own voices, and Siwis, the voice that the Linux packages and one of the portable
 * Windows versions bring. Each text is one short process, stopped when another starts or the screen asks.
 */
class DesktopSpeaker(private val find: (computerVoice: Boolean) -> SpeechEngine? = { SpeechEngine.find(computerVoice = it) }) : Speaker {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _speaking = MutableStateFlow<String?>(null)
    override val speaking: StateFlow<String?> = _speaking.asStateFlow()
    private val _unread = MutableSharedFlow<SpeechEnd>(extraBufferCapacity = 1)
    override val unread: Flow<SpeechEnd> = _unread.asSharedFlow()
    private var process: Process? = null

    @Volatile
    private var found: Found? = null

    /** The one that [process] belongs to: the one [found], or one that stands in for it for a single text. */
    private var reading: SpeechEngine? = null

    /** The text asked for last, from when it is asked for until it has been read or stopped. */
    private var asked: Request? = null

    /** The command silencing the speech stopped last, which the next text waits for. */
    private var silencing: Process? = null

    /** The [engine] for one choice of [Settings.computerVoice]. */
    private class Found(val computerVoice: Boolean, val engine: SpeechEngine?)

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
        if (withContext(Dispatchers.IO) { voice(settings) }?.french != true) return SpeechEnd.NoVoice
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
    private fun voice(settings: Settings): SpeechEngine? =
        found?.takeIf { it.computerVoice == settings.computerVoice }?.engine?.takeIf { it.french }
            ?: find(settings.computerVoice).also { found = Found(settings.computerVoice, it) }

    override suspend fun offersComputerVoice(): Boolean = withContext(Dispatchers.IO) {
        // Siwis stands behind the computer's voice only where both are there.
        find(true).let { it !is SpeechEngine.Siwis && it?.otherwise is SpeechEngine.Siwis }
    }

    @Synchronized
    private fun begin(request: Request, settings: Settings) {
        asked = request
        // Off the screen's thread: finding or starting a command and handing it a long paragraph can take a moment.
        scope.launch {
            val voice = voice(settings)
            // A Mac without a French voice would read the word with its own language's.
            if (voice?.french == true) run(request, voice, settings) else finished(request, SpeechEnd.NoVoice)
        }
    }

    private fun run(request: Request, voice: SpeechEngine, settings: Settings) {
        val command = voice.command(request.text, accent(settings), settings.speechRate)
        val input = voice.input(request.text)
        // Speech Dispatcher's cancel silences whatever it is reading when it arrives, so the next
        // text starts once the cancel is through, or the cancel could take that one instead.
        val before = synchronized(this) { silencing }
        val _ = before?.waitFor(SILENCE_WAIT_MS, TimeUnit.MILLISECONDS)
        val started = synchronized(this) {
            if (asked !== request) return
            // Windows can refuse to start a program, as Defender or a school's rules do. Then the other voice reads.
            runCatching { ProcessBuilder(command).redirectErrorStream(true).start() }.getOrNull()?.also {
                process = it
                reading = voice
                _speaking.value = request.text
            }
        }
        // The command can stop on its own before it reads its input, and stopping it closes its
        // output, which can land in the middle of this read.
        try {
            started?.outputStream?.use { out -> input?.let { out.write(it.toByteArray()) } }
        } catch (_: IOException) {
        }
        try {
            started?.inputStream?.use { it.transferTo(OutputStream.nullOutputStream()) }
        } catch (_: IOException) {
        }
        val exit = started?.waitFor()
        val other = voice.otherwise
        if (exit == 0 || other == null || !replace(request, voice, other, lasting = exit != NO_SOUND)) {
            val how = when (exit) {
                0 -> SpeechEnd.Finished
                NO_FRENCH_VOICE -> SpeechEnd.NoVoice
                else -> SpeechEnd.Failed
            }
            return finished(request, how)
        }
        run(request, other, settings)
    }

    /**
     * Goes over from [voice] to [other], unless [request] was stopped, which also ends its command early. It is
     * for this text alone where the change isn't [lasting], or where [voice] itself only stands in for another.
     */
    @Synchronized
    private fun replace(request: Request, voice: SpeechEngine, other: SpeechEngine, lasting: Boolean): Boolean {
        if (asked !== request) return false
        found?.let { if (lasting && it.engine === voice) found = Found(it.computerVoice, other) }
        return true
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
        reading?.stopCommand()?.let { command ->
            silencing = runCatching { ProcessBuilder(command).start() }.getOrNull()
        }
    }

    @Synchronized
    private fun finished(request: Request, how: SpeechEnd) {
        if (asked !== request) return
        asked = null
        process = null
        _speaking.value = null
        if (request.end != null) request.end.complete(how) else if (how != SpeechEnd.Finished) _unread.tryEmit(how)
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

/**
 * What the program that reads with Siwis exits with when it can't play sound. On Linux it needs PulseAudio, or
 * PipeWire in its place. The computer's voice can do without, and reads until there is one.
 */
private const val NO_SOUND = 4

/** Tells SpVoice that the text isn't XML, also when it begins with « < » (SVSFIsNotXML). */
private const val PLAIN_TEXT = 16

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

    /** The command to use instead when this one can't read at all. */
    open val otherwise: SpeechEngine? = null

    /**
     * Speech Dispatcher, which KDE and GNOME both use; it picks the French voice of its own engine. It can be
     * installed without starting, and then eSpeak NG reads if it is there ([otherwise]). It can also have no
     * French voice, and then says that it has read.
     */
    data class SpeechDispatcher(val path: String, override val otherwise: SpeechEngine? = null, override val french: Boolean = true) : SpeechEngine() {
        override fun command(text: String, accent: VoiceAccent, rate: Float) =
            listOf(path, "--pipe-mode", "--wait", "--language", "fr", "--rate", (((rate - 1f) * 100).roundToInt().coerceIn(-100, 100)).toString())

        // It reads each line on its own, and among arguments a computer without a locale would lose the accents.
        // A line of more than 16 KB would be cut anywhere, also inside a letter, so a very long text gets lines.
        override fun input(text: String) = text.replace('\n', ' ').inLatin1().replace(LONG_LINE) { it.value.dropLast(1) + "\n" } + "\n"

        override fun stopCommand() = listOf(path, "--cancel")

        /**
         * It hands the text to a voice such as Pied's in Latin-1, with a question mark for each letter that isn't
         * in it: « sœur » was read as « sur ». The voices say oe and œ alike.
         */
        private fun String.inLatin1() = replace(NOT_LATIN_1) { INSTEAD.getValue(it.value) }

        private companion object {
            val INSTEAD = mapOf("œ" to "oe", "Œ" to "Oe", "’" to "'", "…" to "...", "–" to "-", "—" to "-", "\u202F" to "\u00A0", "“" to "\"", "”" to "\"")
            val NOT_LATIN_1 = Regex(INSTEAD.keys.joinToString("", "[", "]"))
            val LONG_LINE = Regex("""[^\n]{4000}[^\n ]{0,1000} """)
        }
    }

    /** Siwis, a natural voice from France, read by the program in `desktop/packaging/french-voice`; [otherwise] is the computer's voice. */
    data class Siwis(val path: String, override val otherwise: SpeechEngine? = null) : SpeechEngine() {
        override fun command(text: String, accent: VoiceAccent, rate: Float) = listOf(path, rate.toString())

        override fun input(text: String) = text
    }

    /** eSpeak NG, robotic but available everywhere it is installed; it has no Canadian French voice. */
    data class ESpeak(val path: String, override val otherwise: SpeechEngine? = null) : SpeechEngine() {
        override fun command(text: String, accent: VoiceAccent, rate: Float) =
            listOf(path, "-v", "fr", "-s", (WORDS_A_MINUTE * rate).roundToInt().toString(), "--stdin")

        override fun input(text: String) = text

        private companion object {
            /** At its own 175, it reads a quarter faster than Siwis, and a third faster than the voice of a phone. */
            const val WORDS_A_MINUTE = 145
        }
    }

    /** macOS's own voices: [france] and [canada] are the names `say -v ?` lists for fr_FR and fr_CA. */
    data class Say(val france: String?, val canada: String?) : SpeechEngine() {
        override val french = france != null || canada != null

        override fun command(text: String, accent: VoiceAccent, rate: Float): List<String> {
            val voice = (if (accent == VoiceAccent.Quebec) canada ?: france else france ?: canada)
            return listOfNotNull("say", voice?.let { "-v" }, voice, "-r", (180 * rate).roundToInt().toString())
        }

        override fun input(text: String) = text
    }

    /**
     * The Windows speech API, with the first voice for the accent's culture, or any French one. Windows
     * keeps two lists of voices and System.Speech reads only the older, which has none for Québec, so
     * the newer list (OneCore) is asked where the older one has no voice for the accent. [otherwise] is
     * there in a copy that brings its own voice.
     */
    data class WindowsSpeech(override val otherwise: SpeechEngine? = null) : SpeechEngine() {
        override fun command(text: String, accent: VoiceAccent, rate: Float): List<String> {
            val (culture, code) = if (accent == VoiceAccent.Quebec) "fr-CA" to "C0C" else "fr-FR" to "40C"
            // Both rates run from -10, a third of the voice's normal speed, to 10, three times it, in even factors.
            val speed = (10 * ln(rate) / ln(3f)).roundToInt().coerceIn(-10, 10)
            val script = $$"""
                [Console]::InputEncoding = [Text.Encoding]::UTF8;
                $text = [Console]::In.ReadToEnd();
                Add-Type -AssemblyName System.Speech;
                $s = New-Object System.Speech.Synthesis.SpeechSynthesizer;
                $old = $s.GetInstalledVoices() | ForEach-Object { $_.VoiceInfo } | Where-Object { $_.Culture.Name -like 'fr-*' } |
                Sort-Object { $_.Culture.Name -ne '$$culture' } | Select-Object -First 1;
                if (-not $old -or $old.Culture.Name -ne '$$culture') { try {
                $list = New-Object -ComObject SAPI.SpObjectTokenCategory;
                $list.SetId('HKEY_LOCAL_MACHINE\SOFTWARE\Microsoft\Speech_OneCore\Voices', $false);
                $new = $list.EnumerateTokens() | Where-Object { $_.GetAttribute('Language') -like '*0C' } |
                Sort-Object { $_.GetAttribute('Language') -ne '$$code' } | Select-Object -First 1;
                if ($new -and (-not $old -or $new.GetAttribute('Language') -eq '$$code')) {
                $v = New-Object -ComObject SAPI.SpVoice; $v.Voice = $new; $v.Rate = $$speed;
                [void]$v.Speak($text, $$PLAIN_TEXT); exit 0 }
                } catch { } };
                if (-not $old) { exit $$NO_FRENCH_VOICE };
                $s.SelectVoice($old.Name); $s.Rate = $$speed; $s.Speak($text)
            """.trimIndent().replace('\n', ' ')
            return powerShell(script)
        }

        override fun input(text: String) = text

        companion object {
            /** Fails when neither of Windows' lists has a French voice. */
            val HAS_FRENCH = powerShell(
                $$"""
                Add-Type -AssemblyName System.Speech;
                $s = New-Object System.Speech.Synthesis.SpeechSynthesizer;
                if ($s.GetInstalledVoices() | Where-Object { $_.VoiceInfo.Culture.Name -like 'fr-*' }) { exit 0 };
                $list = New-Object -ComObject SAPI.SpObjectTokenCategory;
                $list.SetId('HKEY_LOCAL_MACHINE\SOFTWARE\Microsoft\Speech_OneCore\Voices', $false);
                if ($list.EnumerateTokens() | Where-Object { $_.GetAttribute('Language') -like '*0C' }) { exit 0 };
                exit $$NO_FRENCH_VOICE
                """.trimIndent().replace('\n', ' '),
            )

            private fun powerShell(script: String) =
                listOf(windowsProgram("WindowsPowerShell/v1.0/powershell.exe"), "-NoProfile", "-NonInteractive", "-Command", script)
        }
    }

    companion object {
        /** The speech command for this computer, or null when it has none; [computerVoice] prefers the computer's voice to Siwis. */
        fun find(
            os: String = System.getProperty("os.name").orEmpty(),
            onPath: (String) -> String? = ::onPath,
            ask: (List<String>) -> String? = ::printed,
            own: String? = ownVoice(),
            computerVoice: Boolean = false,
            flatpak: Boolean = File("/.flatpak-info").exists(),
            macVoices: () -> String = { runCatching { ProcessBuilder("say", "-v", "?").start().inputStream.bufferedReader().readText() }.getOrDefault("") },
        ): SpeechEngine? = when {
            os.startsWith("Windows") -> when {
                own == null -> WindowsSpeech()
                !computerVoice -> Siwis(own, WindowsSpeech())
                // Windows can be slow to answer, and then the learner's choice stands.
                runCatching { ask(WindowsSpeech.HAS_FRENCH) != null }.getOrDefault(true) -> WindowsSpeech(Siwis(own))
                else -> Siwis(own)
            }
            os.startsWith("Mac") -> macVoices().let { list -> Say(voiceFor(list, "fr_FR"), voiceFor(list, "fr_CA")) }
            else -> {
                val espeak = (onPath("espeak-ng") ?: onPath("espeak"))?.let(::ESpeak)
                val dispatcher = onPath("spd-say")?.let { SpeechDispatcher(it, espeak, dispatcherSpeaksFrench(it, ask)) }
                val computers = dispatcher?.takeIf { it.french || espeak == null } ?: espeak
                when {
                    own == null -> computers
                    computers == null || !computers.french -> Siwis(own)
                    // The Flatpak can't reach the computer's voices, only the eSpeak NG it brings.
                    !computerVoice || flatpak -> Siwis(own, computers)
                    computers is SpeechDispatcher -> computers.copy(otherwise = Siwis(own, espeak))
                    else -> espeak?.copy(otherwise = Siwis(own))
                }
            }
        }

        /** The program that reads with Siwis, in the app folder of the packages that bring it. */
        internal fun ownVoice(resources: String? = System.getProperty("compose.application.resources.dir")): String? = resources
            ?.let { folder -> listOf("", ".exe").map { File(folder, "french-voice/ouilearn-french-voice$it") } }
            ?.firstOrNull { it.canExecute() }?.path

        /**
         * Whether one of the programs that Speech Dispatcher reads with has a French voice. It is no when it
         * doesn't start, as without any such program, and yes when one doesn't list its voices.
         */
        private fun dispatcherSpeaksFrench(path: String, ask: (List<String>) -> String?): Boolean = runCatching {
            // Each list has a line of titles first.
            fun list(vararg options: String) = ask(listOf(path, *options))?.lines()?.drop(1)?.filter { it.isNotBlank() }
            val programs = list("--list-output-modules") ?: return false
            programs.isEmpty() || programs.any { program ->
                val voices = list("--output-module", program.trim(), "--list-synthesis-voices")
                voices.isNullOrEmpty() || voices.any { FRENCH_VOICE.containsMatchIn(it) }
            }
        }.getOrDefault(true)

        /** French in a voice's name or language, however its program writes it: a wrong no would leave a French voice silent. */
        private val FRENCH_VOICE = Regex("""(?<![a-z])(fr|fra|fre|french|français)(?![a-z])""", RegexOption.IGNORE_CASE)

        /** What [command] prints, or null when it fails. The list of voices can be longer than a pipe holds, so it is read as it comes. */
        private fun printed(command: List<String>): String? {
            val process = ProcessBuilder(command).redirectError(ProcessBuilder.Redirect.DISCARD).start()
            process.outputStream.close()
            val late = CompletableFuture.runAsync({ process.destroyForcibly() }, CompletableFuture.delayedExecutor(LIST_WAIT_S, TimeUnit.SECONDS))
            val text = process.inputStream.bufferedReader().use { it.readText() }
            val exit = process.waitFor()
            if (!late.cancel(false)) throw IOException("${command.first()} didn't answer in time")
            return text.takeIf { exit == 0 }
        }

        private const val LIST_WAIT_S = 3L

        /**
         * The best voice in `say -v ?`'s list for [locale]: one the learner downloaded in a better quality,
         * then any other natural one, and a robotic one only where there is nothing else. Each line is a
         * name, a locale, then "#" and a sample.
         */
        fun voiceFor(list: String, locale: String): String? = list.lineSequence()
            .map { it.substringBefore('#').trimEnd() }
            .filter { it.endsWith(" $locale") }
            .map { it.removeSuffix(locale).trim() }
            .toList()
            .minByOrNull { name ->
                val quality = name.substringAfterLast(" (", "").lowercase()
                when {
                    robotic(name) -> 3
                    quality.startsWith("premium") -> 0
                    quality.startsWith("enhanced") || "qualité" in quality -> 1
                    else -> 2
                }
            }

        /**
         * The old robotic voices every Mac has since macOS 13, listed as "Eddy (French (France))". The list is
         * in alphabetical order, so they come before Thomas. A Mac may translate a name such as Grandma, but
         * only these have the language and the country in brackets.
         */
        private fun robotic(name: String) = name.endsWith("))") || name.substringBefore(" (") in ELOQUENCE

        private val ELOQUENCE = setOf("Eddy", "Flo", "Grandma", "Grandpa", "Jacques", "Reed", "Rocko", "Sandy", "Shelley")

        private fun onPath(name: String): String? = System.getenv("PATH").orEmpty().split(File.pathSeparatorChar)
            .map { File(it, name) }
            .firstOrNull { it.isFile && it.canExecute() }
            ?.absolutePath
    }
}
