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

@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)

package app.ouilearn.ui.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import app.ouilearn.core.backup.toByteArray
import app.ouilearn.core.backup.toNSData
import app.ouilearn.data.DocumentFiles
import app.ouilearn.data.HandedOver
import kotlin.coroutines.resume
import kotlin.io.encoding.Base64
import kotlinx.cinterop.BooleanVar
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import platform.Foundation.NSError
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileHandle
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.NSURLBookmarkResolutionWithoutUI
import platform.Foundation.closeFile
import platform.Foundation.fileHandleForReadingFromURL
import platform.Foundation.readDataOfLength
import platform.Foundation.writeToURL
import platform.UIKit.UIApplication
import platform.UIKit.UIDocumentPickerDelegateProtocol
import platform.UIKit.UIDocumentPickerViewController
import platform.UIKit.UISceneActivationStateForegroundActive
import platform.UIKit.UIViewController
import platform.UIKit.UIWindow
import platform.UIKit.UIWindowLevelNormal
import platform.UIKit.UIWindowScene
import platform.UniformTypeIdentifiers.UTTypeData
import platform.UniformTypeIdentifiers.UTTypeFolder
import platform.darwin.DISPATCH_TIME_NOW
import platform.darwin.NSObject
import platform.darwin.dispatch_after
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import platform.darwin.dispatch_time

// Files are paths or file URLs on iOS. A new backup or export is written to a temporary file first,
// then handed to the system's export sheet, where the learner picks where it goes (Files, iCloud
// Drive, another app's folder). A backup to restore is picked in the system's document picker,
// which gives the app its own copy. The folder for automatic backups is kept as a bookmark, which
// lets the app write there again after it restarts.

/**
 * The app's window: the one with the keyboard, of the scene in front. Never the window the app
 * keeps above it for the tour and the confetti, which lets touches through while neither shows: a
 * picker presented there could be seen and not touched.
 */
fun appWindow(): UIWindow? {
    val scenes = UIApplication.sharedApplication.connectedScenes.filterIsInstance<UIWindowScene>()
    val scene = scenes.firstOrNull { it.activationState == UISceneActivationStateForegroundActive } ?: scenes.firstOrNull()
    val windows = scene?.windows?.filterIsInstance<UIWindow>().orEmpty().filter { it.windowLevel <= UIWindowLevelNormal }
    return windows.firstOrNull { it.keyWindow } ?: windows.firstOrNull()
}

/** The view controller on top, which presents the system's pickers and sheets. */
fun topViewController(): UIViewController? {
    var top = appWindow()?.rootViewController
    while (top?.presentedViewController != null) top = top.presentedViewController
    return top
}

/** Runs [block] on the main thread, where UIKit must be used. */
internal fun onMain(block: () -> Unit) = dispatch_async(dispatch_get_main_queue(), block)

/** Where new exports wait for the export sheet. */
private val exportFolder: String get() = NSTemporaryDirectory() + "Export"

@Composable
actual fun rememberCreateDocument(mimeType: String, onResult: (file: String?) -> Unit): Launcher<String> {
    val result by rememberUpdatedState(onResult)
    return remember {
        Launcher { name ->
            val manager = NSFileManager.defaultManager
            manager.createDirectoryAtPath(exportFolder, withIntermediateDirectories = true, attributes = null, error = null)
            val path = "$exportFolder/${name.replace('/', '-')}"
            manager.removeItemAtPath(path, null)
            // The file is written next, through IosDocumentFiles, whose handOver opens the export sheet.
            result(path)
            true
        }
    }
}

@Composable
actual fun rememberOpenDocument(onResult: (file: String?) -> Unit): Launcher<List<String>> {
    val result by rememberUpdatedState(onResult)
    return remember {
        Launcher { _ ->
            val presenter = topViewController() ?: return@Launcher false
            // A copy, so the app can read it without asking for the original's folder.
            val picker = UIDocumentPickerViewController(forOpeningContentTypes = listOf(UTTypeData), asCopy = true)
            picker.allowsMultipleSelection = false
            var picked = false
            // Cancelling answers null, as Android's picker does.
            PickerDelegate.attach(picker, onClosed = { if (!picked) result(null) }) { urls ->
                picked = true
                result((urls.firstOrNull() as? NSURL)?.path)
            }
            presenter.presentViewController(picker, animated = true, completion = null)
            true
        }
    }
}

@Composable
actual fun rememberBackupFolderPicker(previous: () -> String, onPicked: (folder: String, lost: Boolean) -> Unit, onFailed: () -> Unit): Launcher<Unit> {
    val picked by rememberUpdatedState(onPicked)
    val failed by rememberUpdatedState(onFailed)
    return remember {
        Launcher { _ ->
            val presenter = topViewController() ?: return@Launcher false
            val picker = UIDocumentPickerViewController(forOpeningContentTypes = listOf(UTTypeFolder))
            picker.allowsMultipleSelection = false
            PickerDelegate.attach(picker) { urls ->
                val url = urls.firstOrNull() as? NSURL ?: return@attach
                val bookmark = BackupFolders.bookmark(url)
                if (bookmark != null) picked(bookmark, false) else failed()
            }
            presenter.presentViewController(picker, animated = true, completion = null)
            true
        }
    }
}

// Read off the main thread: opening the bookmark of a folder in iCloud Drive can wait on iCloud.
@Composable
actual fun folderLabel(folder: String): String {
    val label by produceState("", folder) {
        value = withContext(Dispatchers.IO) { BackupFolders.resolve(folder)?.let(::nameInFiles) }.orEmpty()
    }
    return label
}

/** The folder's name as the Files app shows it, with iCloud Drive before it for a folder in there. */
private fun nameInFiles(folder: NSURL): String {
    val scoped = folder.startAccessingSecurityScopedResource()
    try {
        val name = folder.path?.let(NSFileManager.defaultManager::displayNameAtPath) ?: return ""
        return if ("/$ICLOUD_DRIVE/" in folder.path.orEmpty()) "iCloud Drive/$name" else name
    } finally {
        if (scoped) folder.stopAccessingSecurityScopedResource()
    }
}

private const val ICLOUD_DRIVE = "com~apple~CloudDocs"

/**
 * The automatic backup folder, kept as "bookmark:" and a security-scoped bookmark, which keeps the
 * right to write there after the app restarts.
 */
object BackupFolders {
    private const val PREFIX = "bookmark:"

    /** The bookmark text for a folder the picker returned, or null when iOS won't make one. */
    fun bookmark(url: NSURL): String? {
        val scoped = url.startAccessingSecurityScopedResource()
        try {
            val data = url.bookmarkDataWithOptions(0uL, includingResourceValuesForKeys = null, relativeToURL = null, error = null)
                ?: return null
            return PREFIX + Base64.encode(data.toByteArray())
        } finally {
            if (scoped) url.stopAccessingSecurityScopedResource()
        }
    }

    /** Whether the [folder] is there and lets the app in. After a move to a new iPhone, its bookmark opens nothing. */
    fun opens(folder: String): Boolean {
        val url = resolve(folder) ?: return false
        val scoped = url.startAccessingSecurityScopedResource()
        try {
            return url.path?.let { NSFileManager.defaultManager.contentsOfDirectoryAtPath(it, null) } != null
        } finally {
            if (scoped) url.stopAccessingSecurityScopedResource()
        }
    }

    /**
     * The folder a bookmark text points to, or null when it is gone. [onStale] is handed the folder
     * when iOS says the bookmark has aged, as after the folder was renamed or moved: it still
     * opens, and iOS asks for a new one to be made from it.
     */
    fun resolve(folder: String, onStale: (NSURL) -> Unit = {}): NSURL? {
        if (!folder.startsWith(PREFIX)) return null
        val bytes = try {
            Base64.decode(folder.removePrefix(PREFIX))
        } catch (_: IllegalArgumentException) {
            return null
        }
        return memScoped {
            val error = alloc<ObjCObjectVar<NSError?>>()
            val stale = alloc<BooleanVar>()
            stale.value = false
            val url = NSURL.URLByResolvingBookmarkData(bytes.toNSData(), NSURLBookmarkResolutionWithoutUI, relativeToURL = null, bookmarkDataIsStale = stale.ptr, error = error.ptr)
            if (url != null && stale.value) onStale(url)
            url
        }
    }
}

/**
 * Reads picked files and writes exports. A file written to the export folder is then offered in the
 * system's export sheet; the copy left behind is removed once the sheet closes.
 */
object IosDocumentFiles : DocumentFiles<String> {
    override fun readStart(file: String, limit: Int): ByteArray {
        val url = NSURL.fileURLWithPath(file)
        val handle = NSFileHandle.fileHandleForReadingFromURL(url, null) ?: error("Can't open $file")
        try {
            return handle.readDataOfLength(limit.toULong()).toByteArray()
        } finally {
            handle.closeFile()
        }
    }

    override fun write(file: String, bytes: ByteArray) {
        val url = NSURL.fileURLWithPath(file)
        check(bytes.toNSData().writeToURL(url, atomically = true)) { "Can't write $file" }
    }

    override suspend fun handOver(file: String): HandedOver {
        if (!file.startsWith(exportFolder)) return HandedOver.Saved
        return suspendCancellableCoroutine { answer -> onMain { export(NSURL.fileURLWithPath(file)) { answer.resume(it) } } }
    }

    private fun export(url: NSURL, answer: (HandedOver) -> Unit) {
        val presenter = topViewController()
        if (presenter == null) {
            NSFileManager.defaultManager.removeItemAtURL(url, null)
            return answer(HandedOver.Failed)
        }
        val picker = UIDocumentPickerViewController(forExportingURLs = listOf(url), asCopy = true)
        var how = HandedOver.Cancelled
        PickerDelegate.attach(
            picker,
            onClosed = {
                NSFileManager.defaultManager.removeItemAtURL(url, null)
                answer(how)
            },
        ) { how = HandedOver.Saved }
        presenter.presentViewController(picker, animated = true, completion = null)
    }
}

/**
 * Runs [then] once [picker] has left the screen, or after a second at most. UIKit drops an alert that is shown
 * while the picker is still on its way out, and a small backup is read before that.
 */
private fun onceGone(picker: UIViewController, tries: Int = 20, then: () -> Unit) {
    if (tries == 0 || picker.presentingViewController == null) return then()
    dispatch_after(dispatch_time(DISPATCH_TIME_NOW, LOOK_AGAIN), dispatch_get_main_queue()) { onceGone(picker, tries - 1, then) }
}

/** In nanoseconds. */
private const val LOOK_AGAIN = 50_000_000L

// UIKit holds a picker's delegate weakly, so the open pickers' delegates are kept here. A companion
// object of an Objective-C subclass can't hold fields.
private val live = mutableSetOf<PickerDelegate>()

/** Hears what a document picker picked; kept alive by [live] until the picker closes. */
private class PickerDelegate(
    private val onClosed: () -> Unit,
    private val onPicked: (List<*>) -> Unit,
) : NSObject(), UIDocumentPickerDelegateProtocol {
    override fun documentPicker(controller: UIDocumentPickerViewController, didPickDocumentsAtURLs: List<*>) {
        live.remove(this)
        onceGone(controller) {
            onPicked(didPickDocumentsAtURLs)
            onClosed()
        }
    }

    override fun documentPickerWasCancelled(controller: UIDocumentPickerViewController) {
        live.remove(this)
        onClosed()
    }

    companion object {
        fun attach(picker: UIDocumentPickerViewController, onClosed: () -> Unit = {}, onPicked: (List<*>) -> Unit) {
            val delegate = PickerDelegate(onClosed, onPicked)
            live += delegate
            picker.delegate = delegate
        }
    }
}
