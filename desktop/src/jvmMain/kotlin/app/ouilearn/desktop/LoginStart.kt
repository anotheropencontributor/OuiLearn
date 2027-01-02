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

import app.ouilearn.ui.platform.StartWithComputer
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** What a login starts OuiLearn with, so that it opens without its window. */
internal const val BACKGROUND = "--background"

/** One system's list of what it starts at a login, as far as OuiLearn's own entry goes. Each call can take seconds, and throw. */
internal interface LoginEntry {
    /** Whether OuiLearn is started, or null where this computer has no such list. */
    fun read(): Boolean?

    fun write(on: Boolean)

    /** Points an entry that is on to where the app is now. */
    fun follow() = Unit
}

/** The setting over the computer's own [entry]. Nothing of it is stored with the app's settings, since a backup can go to another computer. */
class LoginStart internal constructor(private val entry: LoginEntry, private val io: CoroutineDispatcher = Dispatchers.IO) : StartWithComputer {
    private val state = MutableStateFlow<Boolean?>(null)
    override val on: StateFlow<Boolean?> = state.asStateFlow()
    private val one = Mutex()

    override suspend fun look() = one.withLock { ask() }

    /** Windows can still be looking when the learner chooses, so the choice outlives the page it was made on. */
    override suspend fun choose(on: Boolean): Boolean = withContext(NonCancellable) {
        one.withLock {
            withContext(io) { tried { entry.write(on) } }
            ask()
            state.value == on
        }
    }

    suspend fun follow() = one.withLock {
        withContext(io) { tried { entry.follow() } }
    }

    private suspend fun ask() {
        state.value = withContext(io) { tried { entry.read() } }
    }

    private fun <T> tried(block: () -> T): T? = try {
        block()
    } catch (e: Exception) {
        System.err.println("OuiLearn: start with the computer: $e")
        null
    }

    companion object {
        /**
         * For the package this copy came in, or null where it can't start by itself. A portable copy can't: it may
         * be on a stick that isn't there at the next login, and nothing would clear the entry once its folder is deleted.
         */
        fun ofThisCopy(
            from: String? = System.getProperty("ouilearn.package"),
            launcher: String? = System.getProperty("jpackage.app-path"),
            env: (String) -> String? = System::getenv,
            home: File = File(System.getProperty("user.home")),
        ): LoginStart? {
            val entry = when {
                from == "flatpak" -> PortalEntry(autostartFolder(env("HOST_XDG_CONFIG_HOME"), home))
                launcher == null -> null
                from == "deb" || from == "rpm" -> AutostartEntry(File(autostartFolder(env("XDG_CONFIG_HOME"), home), "ouilearn.desktop"), launcher)
                from == "msi" -> RunKeyEntry(launcher)
                from == "msix" -> StartupTaskEntry()
                from == "dmg" -> LaunchAgentEntry.of(launcher, File(home, "Library/LaunchAgents"))
                else -> null
            }
            return entry?.let { LoginStart(it) }
        }

        private fun autostartFolder(config: String?, home: File) = File(config?.takeIf { it.startsWith("/") }?.let(::File) ?: File(home, ".config"), "autostart")
    }
}

/**
 * The [file] in the autostart folder that Linux desktops share. Removing the package can't reach into a
 * home folder, so a file left behind names its program as `TryExec`: without that every desktop passes it over.
 */
internal class AutostartEntry(private val file: File, private val launcher: String) : LoginEntry {
    override fun read(): Boolean = isOn(file)

    override fun write(on: Boolean) {
        if (!on) {
            if (!file.delete() && file.exists()) throw IOException("$file can't be deleted")
            return
        }
        file.parentFile.mkdirs()
        file.writeText(
            """
            [Desktop Entry]
            Type=Application
            Name=OuiLearn
            Exec="$launcher" $BACKGROUND
            TryExec=$launcher
            Icon=${File(launcher).parentFile?.parent}/lib/OuiLearn.png
            StartupNotify=false
            Terminal=false

            """.trimIndent(),
        )
    }

    companion object {
        private val OFF = Regex("""(?m)^(Hidden\s*=\s*true|X-GNOME-Autostart-enabled\s*=\s*false)\s*$""")

        /** A desktop's own settings can turn an entry off and leave its file. */
        fun isOn(file: File): Boolean = file.isFile && !OFF.containsMatchIn(file.readText())
    }
}

/** Windows' `Run` key of the one account, which every start at a login goes through. Removing the .msi deletes the value (build.gradle.kts). */
internal class RunKeyEntry(
    launcher: String,
    private val ask: (List<String>) -> String? = { SystemQuestion.output(it) },
) : LoginEntry {
    private val command = "\"$launcher\" $BACKGROUND"
    private val reg = windowsProgram("reg.exe")

    override fun read(): Boolean = value(RUN) != null && !turnedOff()

    /** Task Manager and Settings keep the value, and note here that it is off, in an odd first byte. */
    private fun turnedOff(): Boolean = value(APPROVED)?.substringAfter("REG_BINARY", "")?.trim()?.take(2)?.toIntOrNull(16)?.let { it % 2 == 1 } ?: false

    override fun write(on: Boolean) {
        if (on) put() else delete(RUN)
        delete(APPROVED)
    }

    override fun follow() {
        if (value(RUN)?.contains(command) == false) put()
    }

    private fun put() {
        // Windows passes over a longer one.
        if (command.length > LONGEST) throw IOException("The path is too long to start from: $command")
        ask(listOf(reg, "add", RUN, "/v", NAME, "/t", "REG_SZ", "/d", command.replace("\"", "\\\""), "/f")) ?: throw IOException("$RUN can't be written")
    }

    private fun value(key: String): String? = ask(listOf(reg, "query", key, "/v", NAME))

    private fun delete(key: String) {
        ask(listOf(reg, "delete", key, "/v", NAME, "/f"))
    }

    private companion object {
        const val NAME = "OuiLearn"
        const val RUN = """HKCU\Software\Microsoft\Windows\CurrentVersion\Run"""
        const val APPROVED = """HKCU\Software\Microsoft\Windows\CurrentVersion\Explorer\StartupApproved\Run"""
        const val LONGEST = 260
    }
}

/**
 * The startup task in the Microsoft Store package's manifest, which Windows removes with the app. Only its
 * own interface can turn it on, and Java reaches that through PowerShell, which Windows starts as part of the same package.
 */
internal class StartupTaskEntry(private val ask: (List<String>) -> String? = { SystemQuestion.output(it, WAIT_S) }) : LoginEntry {
    override fun read(): Boolean? = when (run("")) {
        "Enabled", "EnabledByPolicy" -> true
        "Disabled", "DisabledByUser", "DisabledByPolicy" -> false
        else -> null
    }

    override fun write(on: Boolean) {
        run(if (on) $$"$null = Get-Result ($task.RequestEnableAsync()) ([Windows.ApplicationModel.StartupTaskState]);" else $$"$task.Disable();")
    }

    private fun run(step: String): String? {
        val script = $$"""
            $ErrorActionPreference = 'Stop';
            Add-Type -AssemblyName System.Runtime.WindowsRuntime;
            $null = [Windows.ApplicationModel.StartupTask, Windows.ApplicationModel, ContentType = WindowsRuntime];
            $asTask = [WindowsRuntimeSystemExtensions].GetMethods() | Where-Object { $_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and
            $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1' } | Select-Object -First 1;
            function Get-Result($operation, $type) { $asTask.MakeGenericMethod($type).Invoke($null, @($operation)).GetAwaiter().GetResult() };
            $task = Get-Result ([Windows.ApplicationModel.StartupTask]::GetAsync('OuiLearn')) ([Windows.ApplicationModel.StartupTask]);
            $$step
            [Console]::Out.Write($task.State)
        """.trimIndent().replace('\n', ' ')
        return ask(listOf(windowsProgram("WindowsPowerShell/v1.0/powershell.exe"), "-NoProfile", "-NonInteractive", "-Command", script))?.trim()
    }

    private companion object {
        const val WAIT_S = 20L
    }
}

/**
 * A launch agent in the [folder] of the one account, the only way a Mac has without code of Apple's own
 * (`SMAppService`). A Mac app is uninstalled by dragging it to the Bin, which tells nobody, so the agent deletes itself at
 * the first login without [app].
 */
internal class LaunchAgentEntry(private val app: String, folder: File) : LoginEntry {
    private val file = File(folder, "$ID.plist")

    override fun read(): Boolean = file.isFile

    override fun write(on: Boolean) {
        if (!on) {
            if (!file.delete() && file.exists()) throw IOException("$file can't be deleted")
            return
        }
        file.parentFile.mkdirs()
        file.writeText(text())
    }

    override fun follow() {
        if (file.isFile && file.readText() != text()) file.writeText(text())
    }

    private fun text(): String {
        val run = """if [ -d "$1" ]; then exec /usr/bin/open -g -j "$1" --args $BACKGROUND; else rm -f "$2"; fi"""
        val arguments = listOf("/bin/sh", "-c", run, "OuiLearn", app, file.path)
        return """
            |<?xml version="1.0" encoding="UTF-8"?>
            |<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
            |<plist version="1.0">
            |<dict>
            |	<key>Label</key>
            |	<string>$ID</string>
            |	<key>AssociatedBundleIdentifiers</key>
            |	<string>$ID</string>
            |	<key>ProgramArguments</key>
            |	<array>
            |${arguments.joinToString("\n") { "\t\t<string>${escaped(it)}</string>" }}
            |	</array>
            |	<key>RunAtLoad</key>
            |	<true/>
            |</dict>
            |</plist>
            |
        """.trimMargin()
    }

    private fun escaped(text: String) = text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

    companion object {
        private const val ID = "io.github.anotheropencontributor.ouilearn"

        /** Null for an app opened from its disk image, or from the copy that macOS makes of one not moved out of Downloads: neither is there at the next login. */
        fun of(launcher: String, folder: File): LaunchAgentEntry? {
            val app = generateSequence(File(launcher)) { it.parentFile }.firstOrNull { it.name.endsWith(".app") }?.path ?: return null
            return if (app.startsWith("/Volumes/") || "/AppTranslocation/" in app) null else LaunchAgentEntry(app, folder)
        }
    }
}
