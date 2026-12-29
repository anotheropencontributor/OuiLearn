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

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.ouilearn.data.Opening
import app.ouilearn.data.Settings
import app.ouilearn.data.db.NewerDatabaseException
import app.ouilearn.data.isStorageFailure
import app.ouilearn.data.openData
import app.ouilearn.data.replace
import app.ouilearn.data.rescue.Rescue
import app.ouilearn.data.rescue.RescueResult
import app.ouilearn.data.rescue.Rescued
import java.io.File
import java.io.IOException
import java.nio.channels.FileLock
import kotlinx.coroutines.runBlocking

/** What keeps the app from opening. A window says it in place of the app, which would otherwise end without a word. */
sealed interface StartProblem {
    data object DiskFull : StartProblem

    data object Damaged : StartProblem

    /** A newer version of the app has changed the database, and only one as new can read it. */
    data object Newer : StartProblem

    /** The data folder can't be made, read, or written to. */
    data object Folder : StartProblem

    /** The data folder is on a drive that can't lock files, so nothing would keep a second copy of the app away. */
    data object NoLocks : StartProblem

    /** SQLite's library can't run from the temporary folder, nor from the data folder. */
    data class Library(val temporary: File) : StartProblem

    /** The computer refused SQLite's library in [folder], as Windows can. Java doesn't try it again until the next start. */
    data class Blocked(val folder: File) : StartProblem

    /** Another copy of the app has the data open. */
    data object AlreadyOpen : StartProblem
}

/**
 * Opens the learner's data in [folder], as often as it takes: when it can't be opened, [problem] says why,
 * and [open] can work later. The settings can be read all the while.
 */
class DesktopStart(
    val folder: File,
    private val version: String,
    val languages: Languages = Languages.stored(folder),
    val storeCopy: Boolean = DataFolder.isStoreCopy(),
    private val temporary: File = File(System.getProperty("java.io.tmpdir")),
    private val packaged: File? = SqliteLibrary.packaged(),
    private val libraryFits: () -> Boolean = { libraryFits(temporary) },
    private val lock: () -> FileLock? = { SingleInstance.acquire(folder) },
) {
    val settingsStore by lazy { DesktopContainer.settingsStore(folder) }
    private val file = DesktopContainer.databaseFile(folder)
    private var held: FileLock? = null
    private var unpacked = false
    private var app: DesktopApp? = null

    /** Why the last call of [open] gave nothing. */
    var problem by mutableStateOf<StartProblem?>(null)
        private set

    /** Whether the app has no database in this folder, as on its first start. */
    fun isFirst(): Boolean = file.isMissing

    /**
     * The app on its data, started, or null when there is a [problem]. Once it is open every call gives
     * the same one: a click on **Try again** that also brings the window to the front asks twice.
     */
    @Synchronized
    fun open(): DesktopApp? = app ?: run {
        val found = (if (held == null) findLock() else null) ?: if (unpacked) null else findLibrary()
        if (found != null) return fail(found)
        unpacked = true
        take(::tryOpening)
    }

    /** The backup to restore into the new database, once there is one. */
    private var chosen: String? = null

    /**
     * Sets a damaged database aside, as the learner asked, and opens a new one, with the [backup] they
     * chose for it. Null when there is still a [problem].
     */
    @Synchronized
    fun openWithoutDamaged(backup: String?): DesktopApp? = app ?: run {
        chosen = backup
        take { file.replace(::freeSpace, ::tryOpening) }
    }

    private val rescue = DesktopContainer.rescue(folder, file)

    /** What a damaged database still holds, or null if nothing; see [Rescue.look]. */
    suspend fun look(settings: Settings, again: Boolean): Rescued? = rescue.look(settings, again)

    /**
     * Goes on with what a damaged database still holds, as the learner asked after they were [shown] it. [app]
     * is there afterwards unless the result or [problem] says why not.
     */
    @Synchronized
    fun openRescued(settings: Settings, shown: Rescued): RescueResult<DesktopApp> {
        app?.let { return RescueResult.Went(Opening.Opened(it)) }
        chosen = null
        var result: RescueResult<DesktopApp>? = null
        take {
            val gone = runBlocking { rescue.goOn(settings, shown, ::tryOpening) }
            result = gone
            if (gone is RescueResult.Went) gone.opening else Opening.Damaged
        }
        return result ?: RescueResult.NotWritten
    }

    private fun findLock(): StartProblem? = try {
        held = lock()
        if (held == null) StartProblem.AlreadyOpen else null
    } catch (_: NoLocksException) {
        StartProblem.NoLocks
    } catch (_: IOException) {
        StartProblem.Folder
    }

    /**
     * The packages have the library as a file of the app. Without one that this computer runs, it is unpacked,
     * into the data folder where the temporary one runs no programs.
     */
    private fun findLibrary(): StartProblem? = when {
        SqliteLibrary.takeFrom(packaged) -> null
        !runsPrograms(temporary) && SqliteLibrary.unpackTo(folder) -> null
        !libraryFits() -> StartProblem.DiskFull
        runsPrograms(temporary) -> null
        else -> StartProblem.Library(temporary)
    }

    private fun freeSpace(): Long = folder.usableSpace

    private fun tryOpening(): Opening<DesktopApp> = openData(file, ::freeSpace) { DesktopApp(folder, version, languages, storeCopy, settingsStore) }

    private fun take(opening: () -> Opening<DesktopApp>): DesktopApp? = try {
        when (val result = opening()) {
            is Opening.Opened -> result.data.also {
                app = it
                it.openedBackup.file = chosen
                it.start()
            }
            Opening.Full -> fail(StartProblem.DiskFull)
            Opening.Damaged -> fail(StartProblem.Damaged)
        }
    } catch (_: NewerDatabaseException) {
        fail(StartProblem.Newer)
    } catch (e: LinkageError) {
        // Refused as it is loaded, or already as the driver unpacks it.
        if (e !is UnsatisfiedLinkError && e.cause !is IOException) throw e
        System.err.println("OuiLearn: ${e.cause ?: e}")
        fail(StartProblem.Blocked(SqliteLibrary.place() ?: temporary))
    } catch (e: Exception) {
        if (!isStorageFailure(e)) throw e
        // The folder itself can be written to by now, so a file in it can't: one made with sudo, say.
        System.err.println("OuiLearn: $e")
        fail(StartProblem.Folder)
    }

    private fun fail(why: StartProblem): DesktopApp? {
        problem = why
        return null
    }

    /** Lets another copy of the app open the folder. */
    fun release() {
        held?.release()
    }
}

/** More than the largest of SQLite's libraries, one for each system. */
private const val LIBRARY_BYTES = 3_000_000

/**
 * Whether SQLite's library fits in the [temporary] folder, where the driver unpacks it when the first
 * database opens, unless the app has it as a file. Java never tries that again after a failure, so it is found out before. A folder
 * that can't be written to at all is another fault ([runsPrograms]).
 */
internal fun libraryFits(temporary: File): Boolean {
    if (!temporary.canWrite() || temporary.usableSpace > 2 * LIBRARY_BYTES) return true
    return try {
        val file = File.createTempFile("ouilearn", null, temporary)
        try {
            file.writeBytes(ByteArray(LIBRARY_BYTES))
            true
        } finally {
            file.delete()
        }
    } catch (_: IOException) {
        false
    }
}

/** Whether programs can run from [folder]. Some computers allow none in the temporary folder. */
internal fun runsPrograms(folder: File): Boolean = try {
    val file = File.createTempFile("ouilearn", null, folder)
    try {
        file.setExecutable(true) && file.canExecute()
    } finally {
        file.delete()
    }
} catch (_: IOException) {
    false
}

/** SQLite's library, which the driver unpacks into the temporary folder by itself unless it is told of a file. */
internal object SqliteLibrary {
    /** Where the driver looks for its library first, if it is set. */
    private const val PLACE = "androidx.sqlite.driver.bundled.path"

    /** The folder the driver was given for its library, or null where it takes the temporary one. */
    fun place(): File? = System.getProperty(PLACE)?.let(::File)

    /** Where the packages have the library (`sqliteLibrary` in build.gradle.kts), or null in a build that isn't packaged. */
    fun packaged(): File? = System.getProperty("compose.application.resources.dir")?.let { File(it, "sqlite") }

    /**
     * Has the driver take the library from [folder]. False when there is none that this computer runs. The driver
     * tries only once, so the library is loaded here first, which leaves the other ways open if that fails.
     */
    fun takeFrom(folder: File?): Boolean {
        val library = File(folder ?: return false, System.mapLibraryName("sqliteJni"))
        if (!library.isFile) return false
        return try {
            System.load(library.canonicalPath)
            System.setProperty(PLACE, folder.absolutePath)
            true
        } catch (e: UnsatisfiedLinkError) {
            System.err.println("OuiLearn: $e")
            false
        } catch (e: IOException) {
            System.err.println("OuiLearn: $e")
            false
        }
    }

    /** Unpacks the library into [folder] instead, and has the driver take it from there. False when it can't run there either. */
    fun unpackTo(folder: File): Boolean {
        val name = System.mapLibraryName("sqliteJni")
        val library = SqliteLibrary::class.java.getResourceAsStream("/natives/${system()}/$name") ?: return false
        return try {
            library.use { File(folder, name).outputStream().use(it::copyTo) }
            if (!runsPrograms(folder)) return false
            System.setProperty(PLACE, folder.absolutePath)
            true
        } catch (_: IOException) {
            false
        }
    }

    /** The name the driver has for this computer's kind. */
    private fun system(): String {
        val os = System.getProperty("os.name").orEmpty()
        val arch = System.getProperty("os.arch").orEmpty()
        val prefix = when {
            os.startsWith("Windows") -> "windows"
            os.startsWith("Mac") -> "osx"
            else -> "linux"
        }
        return prefix + if (arch == "aarch64" || arch == "arm64") "_arm64" else "_x64"
    }
}
