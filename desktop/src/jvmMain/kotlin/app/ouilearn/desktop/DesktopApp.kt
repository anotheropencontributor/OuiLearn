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

import app.ouilearn.ui.theme.PageZoom
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.DefaultContextMenuRepresentation
import androidx.compose.foundation.LocalContextMenuRepresentation
import androidx.compose.foundation.LocalScrollbarStyle
import androidx.compose.foundation.ScrollbarStyle
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import app.ouilearn.data.FileKeyValueStore
import app.ouilearn.data.Settings
import app.ouilearn.ui.Launch
import app.ouilearn.ui.LocalDesktopLanguage
import app.ouilearn.ui.LocalTabsBeside
import app.ouilearn.ui.OuiLearnNavHost
import app.ouilearn.ui.components.InterfaceLanguage
import app.ouilearn.ui.components.LocalRegion
import app.ouilearn.ui.components.TextSizePopup
import app.ouilearn.ui.components.rememberTextSizeStep
import app.ouilearn.ui.platform.AppServices
import app.ouilearn.ui.platform.LocalAppServices
import app.ouilearn.ui.platform.OpenedBackup
import app.ouilearn.ui.platform.SystemClock
import app.ouilearn.ui.platform.SystemScreenReader
import app.ouilearn.ui.platform.deviceInDarkTheme
import app.ouilearn.ui.theme.LocalAnimations
import app.ouilearn.ui.theme.OuiLearnTheme
import app.ouilearn.ui.theme.SystemAnimations
import app.ouilearn.ui.theme.SystemDarkTheme
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Everything the desktop app keeps while it runs, around the shared [DesktopContainer]. */
class DesktopApp(
    val folder: File,
    version: String,
    val languages: Languages = Languages.stored(folder),
    storeCopy: Boolean = DataFolder.isStoreCopy(),
    settingsStore: DataStore<Preferences> = DesktopContainer.settingsStore(folder),
    /** Whether the computer is set to show animations. */
    private val systemMotion: () -> Boolean = { SystemMotion.read(last = SystemAnimations.on) },
) {
    val container = DesktopContainer(folder, version, storeCopy, settingsStore)

    /** The backup chosen in place of a damaged database, until Settings or setup asks about it. */
    val openedBackup = OpenedBackup()

    /** The desktop's own choices, which backups leave out: the window's place and the tray. */
    val prefs = FileKeyValueStore(File(folder, "desktop.json").path)
    val notifier = Notifier()
    private val reminders = DesktopReminders(container, notifier)

    fun start() {
        container.start()
        reminders.start()
        container.scope.launch {
            // The study day, the routine, and the reminders read the time zone each minute too.
            while (true) {
                SystemTimeZone.refresh()
                delay(TIME_ZONE_CHECK_MS)
            }
        }
        SystemQuestion.onPortalChange = ::askAgain
        container.scope.launch(Dispatchers.IO) { deleteOldLibraries() }
        container.scope.launch(Dispatchers.IO) {
            // Animations, the times on screen, and light or dark follow the system's switches, also when they
            // change while the app runs. Each question starts a program, so it is asked when the learner comes
            // back to the window, where the answer shows, and otherwise seldom. A Linux desktop with a portal
            // tells at once. The portal comes last: one that hangs takes 20 seconds to give up on.
            while (true) {
                SystemAnimations.on = systemMotion()
                SystemClock.twentyFourHour = SystemClockFormat.read(last = SystemClock.twentyFourHour)
                SystemScreenReader.on = voiceOverRuns(last = SystemScreenReader.on)
                SystemDarkTheme.on = SystemColors.dark(last = SystemDarkTheme.on)
                val _ = withTimeoutOrNull(SYSTEM_CHECK_MS) { front.receive() }
            }
        }
    }

    private val front = Channel<Unit>(Channel.CONFLATED)

    private fun askAgain() {
        val _ = front.trySend(Unit)
    }

    /** The learner has come back to the window, perhaps from the computer's settings, or by a reminder. */
    fun cameToFront() {
        askAgain()
        notifier.clearReminder()
    }

    /** The tray icon, on unless turned off. Minimising the window then hides it there. */
    var tray: Boolean
        get() = prefs.boolean(KEY_TRAY, true)
        set(value) = prefs.edit { putBoolean(KEY_TRAY, value) }

    /** Whether closing the window leaves the app running in the tray instead of quitting it. */
    var closeToTray: Boolean
        get() = prefs.boolean(KEY_CLOSE_TO_TRAY, false)
        set(value) = prefs.edit { putBoolean(KEY_CLOSE_TO_TRAY, value) }

    /** Whether the learner was told once that the app is still running in the tray. */
    var toldAboutTray: Boolean
        get() = prefs.boolean(KEY_TOLD_TRAY, false)
        set(value) = prefs.edit { putBoolean(KEY_TOLD_TRAY, value) }

    /** Whether the size of the pages goes with that of the window yet: [keepTextSize]. */
    val sizeKept: Boolean get() = prefs.boolean(KEY_SIZE_KEPT, false)

    /**
     * Once, for someone whose size is from before the pages were fitted to a large window: their letters stay
     * about as large in [room], where they would otherwise be enlarged twice.
     */
    suspend fun keepTextSize(room: DpSize) {
        prefs.edit { putBoolean(KEY_SIZE_KEPT, true) }
        try {
            container.settings.update { it.copy(uiTextScale = PageZoom.kept(room, it.uiTextScale)) }
            // The screens show the saved copy, which comes a moment later.
            val size = container.settings.current().uiTextScale
            withTimeoutOrNull(2_000) { container.settingsState.first { it?.uiTextScale == size } }
        } catch (_: IOException) {
            // On a full disk the pages come up larger, and the size can still be changed.
        }
    }

    private companion object {
        const val KEY_SIZE_KEPT = "size_kept"
        const val KEY_TRAY = "tray"
        const val KEY_CLOSE_TO_TRAY = "close_to_tray"
        const val KEY_TOLD_TRAY = "told_about_tray"
        const val TIME_ZONE_CHECK_MS = 60_000L
        const val SYSTEM_CHECK_MS = 600_000L
    }
}

/**
 * The shared screens in the window. A new interface language changes their words in place, where
 * they are; a new English spelling starts them afresh with new view models, as Android does.
 */
@Composable
fun Screens(app: DesktopApp, launch: Launch?, onLaunchHandled: () -> Unit, textSizeChanges: Int = 0, zooms: Boolean = false, bar: MenuBarState? = null, over: @Composable () -> Unit = {}) {
    var fresh by remember { mutableIntStateOf(0) }
    DisposableEffect(app.languages) {
        app.languages.onChange = { restart -> if (restart) fresh++ }
        onDispose { app.languages.onChange = null }
    }
    val saved = rememberSaveableStateHolder()
    val owner = remember(fresh) { ScreensOwner() }
    DisposableEffect(owner) { onDispose { owner.viewModelStore.clear() } }
    LaunchedEffect(fresh) { if (fresh > 0) saved.removeState(fresh - 1) }
    key(fresh) {
        saved.SaveableStateProvider(fresh) {
            CompositionLocalProvider(LocalViewModelStoreOwner provides owner, LocalDesktopLanguage provides app.languages) {
                InterfaceLanguage(app.languages.shown) {
                    AppScreens(app.container, launch, onLaunchHandled, textSizeChanges, zooms, bar, over)
                }
            }
        }
    }
}

/**
 * The screens in the app's theme, as the Android activity shows them. Each time [textSizeChanges]
 * goes up, a popup over them names the App text size and its new value, with buttons to change it.
 * [over] stands over both, in the same theme. The app's window [zooms]: its size setting enlarges the
 * pages and not only their text ([PageZoom]). On Linux and Windows it has its menu [bar] above them.
 */
@Composable
fun AppScreens(services: AppServices, launch: Launch?, onLaunchHandled: () -> Unit, textSizeChanges: Int = 0, zooms: Boolean = false, bar: MenuBarState? = null, over: @Composable () -> Unit = {}) {
    val settings by services.settingsState.collectAsState()
    val s = settings ?: return
    var besideTabs by remember { mutableStateOf(false) }
    val setBesideTabs = remember { { beside: Boolean -> besideTabs = beside } }
    AppLook(s, zooms, bar = if (bar == null) 0.dp else MENU_BAR_HEIGHT) {
        CompositionLocalProvider(LocalRegion provides s.region, LocalAppServices provides services, LocalTabsBeside provides setBesideTabs) {
            UnderMenuBar(bar, besideTabs, tabsFollow = s.tabsFollowTextSize) {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                    OuiLearnNavHost(onboarded = s.onboarded, hapticsOn = s.haptics, launch = launch, onLaunchHandled = onLaunchHandled)
                    TextSizePopup(textSizeChanges, s.uiTextScale, rememberTextSizeStep())
                    over()
                }
            }
        }
    }
}

/**
 * The app's theme for [settings], with right-click menus and scrollbars in its colours, light or dark, instead
 * of Swing's grey. A window that [zooms] has a menu bar of the height [bar] in it.
 */
@Composable
fun AppLook(settings: Settings, zooms: Boolean = false, bar: Dp = 0.dp, content: @Composable () -> Unit) {
    val window = LocalWindowInfo.current.containerSize
    val zoom = if (zooms) with(LocalDensity.current) { PageZoom.of(DpSize(window.width.toDp(), window.height.toDp()), settings.uiTextScale, bar) } else null
    OuiLearnTheme(settings, deviceInDarkTheme(), zoom) {
        val colors = MaterialTheme.colorScheme
        val menus = remember(colors) {
            DefaultContextMenuRepresentation(
                backgroundColor = colors.surfaceContainerHigh,
                textColor = colors.onSurface,
                itemHoverColor = colors.onSurface.copy(alpha = 0.08f),
            )
        }
        val fade = if (LocalAnimations.current) 200 else 0
        val scrollbars = remember(colors, fade) {
            ScrollbarStyle(
                minimalHeight = 32.dp,
                thickness = 8.dp,
                shape = RoundedCornerShape(4.dp),
                hoverDurationMillis = fade,
                // It only shows while it is of use, so it is plain to see then.
                unhoverColor = colors.onSurfaceVariant.copy(alpha = 0.5f),
                hoverColor = colors.onSurfaceVariant.copy(alpha = 0.8f),
            )
        }
        CompositionLocalProvider(LocalContextMenuRepresentation provides menus, LocalScrollbarStyle provides scrollbars, content = content)
    }
}

/** Holds the screens' view models until a fresh start clears them. */
private class ScreensOwner : ViewModelStoreOwner {
    override val viewModelStore = ViewModelStore()
}
