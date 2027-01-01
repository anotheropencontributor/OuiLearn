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

package app.ouilearn.ui.settings

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalClipboard
import app.ouilearn.data.AnimationSpeed
import app.ouilearn.data.AutoBackupSchedule
import app.ouilearn.data.CardFont
import app.ouilearn.data.Palette
import app.ouilearn.data.RailSide
import app.ouilearn.data.RateOffer
import app.ouilearn.data.Settings
import app.ouilearn.data.ThemeMode
import app.ouilearn.ui.about.releaseNotes
import app.ouilearn.ui.about.rememberLinkOpener
import app.ouilearn.ui.components.LocalHinge
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.tabletScreen
import app.ouilearn.ui.feedback.Feedback
import app.ouilearn.ui.notes.TakeNotesDialogs
import app.ouilearn.ui.notes.TakenNotice
import app.ouilearn.ui.notes.rememberTakeNotes
import app.ouilearn.ui.platform.Launcher
import app.ouilearn.ui.platform.LauncherIcon
import app.ouilearn.ui.platform.LauncherIcons
import app.ouilearn.ui.platform.Store
import app.ouilearn.ui.platform.appVersion
import app.ouilearn.ui.platform.deviceVibrates
import app.ouilearn.ui.platform.folderLabel
import app.ouilearn.ui.platform.commandIsMeta
import app.ouilearn.ui.platform.hasHardwareKeyboard
import app.ouilearn.ui.platform.percent
import app.ouilearn.ui.platform.pointsWithMouse
import app.ouilearn.ui.platform.rememberShareText
import app.ouilearn.ui.platform.screenReaderOn
import app.ouilearn.ui.platform.setText
import app.ouilearn.ui.platform.today
import app.ouilearn.ui.components.appSizeName
import app.ouilearn.ui.components.largestAppSize
import app.ouilearn.ui.components.sizeSteps
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.about_summary
import app.ouilearn.ui.res.about_title
import app.ouilearn.ui.res.anki_export
import app.ouilearn.ui.res.anki_export_help
import app.ouilearn.ui.res.app_icon_green
import app.ouilearn.ui.res.app_icon_original
import app.ouilearn.ui.res.auto_backup
import app.ouilearn.ui.res.auto_backup_folder
import app.ouilearn.ui.res.auto_backup_help
import app.ouilearn.ui.res.auto_backup_last
import app.ouilearn.ui.res.auto_backup_late
import app.ouilearn.ui.res.auto_backup_names
import app.ouilearn.ui.res.auto_backup_never
import app.ouilearn.ui.res.auto_backup_now
import app.ouilearn.ui.res.backup_export
import app.ouilearn.ui.res.backup_export_help
import app.ouilearn.ui.res.backup_folder_lost
import app.ouilearn.ui.res.backup_import
import app.ouilearn.ui.res.backup_import_help
import app.ouilearn.ui.res.colours_wallpaper
import app.ouilearn.ui.res.compress_backups
import app.ouilearn.ui.res.compress_backups_help
import app.ouilearn.ui.res.desktop_text_size_mac
import app.ouilearn.ui.res.desktop_text_size_scroll
import app.ouilearn.ui.res.feedback_bug
import app.ouilearn.ui.res.feedback_feature
import app.ouilearn.ui.res.feedback_help
import app.ouilearn.ui.res.font_sans
import app.ouilearn.ui.res.font_serif
import app.ouilearn.ui.res.notes_take
import app.ouilearn.ui.res.notes_take_help
import app.ouilearn.ui.res.rail_side_left
import app.ouilearn.ui.res.rail_side_right
import app.ouilearn.ui.res.reset_summary
import app.ouilearn.ui.res.reset_title
import app.ouilearn.ui.res.settings_animation_speed
import app.ouilearn.ui.res.settings_animations
import app.ouilearn.ui.res.settings_animations_help
import app.ouilearn.ui.res.settings_app_icon
import app.ouilearn.ui.res.settings_app_size_help
import app.ouilearn.ui.res.settings_app_icon_help
import app.ouilearn.ui.res.settings_app_icon_help_told
import app.ouilearn.ui.res.settings_card_font
import app.ouilearn.ui.res.settings_celebrations
import app.ouilearn.ui.res.settings_celebrations_help
import app.ouilearn.ui.res.settings_colours
import app.ouilearn.ui.res.settings_haptics
import app.ouilearn.ui.res.settings_haptics_help
import app.ouilearn.ui.res.settings_hide_page_controls
import app.ouilearn.ui.res.settings_hide_page_controls_help
import app.ouilearn.ui.res.settings_hide_tabs
import app.ouilearn.ui.res.settings_hide_tabs_help
import app.ouilearn.ui.res.settings_high_contrast
import app.ouilearn.ui.res.settings_high_contrast_help
import app.ouilearn.ui.res.settings_key_hints
import app.ouilearn.ui.res.settings_key_hints_help
import app.ouilearn.ui.res.settings_pure_black
import app.ouilearn.ui.res.settings_pure_black_help
import app.ouilearn.ui.res.settings_rail_side
import app.ouilearn.ui.res.settings_rail_side_help
import app.ouilearn.ui.res.moved_title
import app.ouilearn.ui.res.settings_follow_fold
import app.ouilearn.ui.res.settings_follow_fold_help
import app.ouilearn.ui.res.settings_moved_summary
import app.ouilearn.ui.res.settings_rate
import app.ouilearn.ui.res.settings_rate_google
import app.ouilearn.ui.res.settings_rate_microsoft
import app.ouilearn.ui.res.settings_replay_tour
import app.ouilearn.ui.res.settings_replay_tour_summary
import app.ouilearn.ui.res.settings_report_buttons
import app.ouilearn.ui.res.settings_report_buttons_help
import app.ouilearn.ui.res.settings_share
import app.ouilearn.ui.res.settings_share_copies
import app.ouilearn.ui.res.settings_share_message
import app.ouilearn.ui.res.settings_share_sends
import app.ouilearn.ui.res.settings_small_tabs
import app.ouilearn.ui.res.settings_small_tabs_help
import app.ouilearn.ui.res.settings_tabs_size
import app.ouilearn.ui.res.settings_tabs_size_help
import app.ouilearn.ui.res.settings_tabs_text_size
import app.ouilearn.ui.res.settings_tabs_text_size_help
import app.ouilearn.ui.res.settings_text_size
import app.ouilearn.ui.res.settings_theme
import app.ouilearn.ui.res.settings_ui_text_size_pinch
import app.ouilearn.ui.res.settings_whats_new
import app.ouilearn.ui.res.settings_whats_new_summary
import app.ouilearn.ui.res.settings_wide_layout
import app.ouilearn.ui.res.settings_wide_layout_help
import app.ouilearn.ui.res.store_backup_note
import app.ouilearn.ui.theme.LocalPageZoom
import app.ouilearn.ui.theme.SMALLEST_TEXT
import app.ouilearn.ui.theme.Spacing
import app.ouilearn.ui.theme.dynamicColorScheme
import app.ouilearn.ui.theme.paletteScheme
import app.ouilearn.ui.tutorial.TOUR_PAGES
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Theme, colours, fonts and animation. */
@Composable
internal fun AppearanceFolder(
    s: Settings,
    update: ((Settings) -> Settings) -> Unit,
    showPreview: Boolean = true,
) {
    // Colour first: it changes the whole look the most, and the preview below shows it.
    val colours = colourChoices()
    ColoursRow(stringResource(Res.string.settings_colours), colours, selectedColour(s, colours)) { key ->
        update { pickColour(it, key) }
    }
    ChoiceRow(
        stringResource(Res.string.settings_theme),
        s.theme,
        ThemeMode.entries,
        { themeLabel(it) },
    ) { t -> update { it.copy(theme = t) } }
    if (s.theme != ThemeMode.Light) {
        SwitchRow(
            stringResource(Res.string.settings_pure_black),
            s.pureBlack,
            { v -> update { it.copy(pureBlack = v) } },
            stringResource(Res.string.settings_pure_black_help),
        )
    }
    SwitchRow(
        stringResource(Res.string.settings_high_contrast),
        s.highContrast,
        { v -> update { it.copy(highContrast = v) } },
        stringResource(Res.string.settings_high_contrast_help),
    )
    if (showPreview) {
        AppearancePreviewCard(s)
    }
    // The ways to change it without coming here: the desktop window's, a keyboard's and a mouse's, and a tablet's.
    val scrollHint = when {
        pointsWithMouse() -> stringResource(if (commandIsMeta()) Res.string.desktop_text_size_mac else Res.string.desktop_text_size_scroll)
        hasHardwareKeyboard() && !commandIsMeta() -> stringResource(Res.string.desktop_text_size_scroll)
        tabletScreen() && !screenReaderOn() -> stringResource(Res.string.settings_ui_text_size_pinch)
        else -> null
    }
    val largest = largestAppSize()
    val pages = LocalPageZoom.current != null
    val sizeHelp = listOfNotNull(if (pages) stringResource(Res.string.settings_app_size_help) else null, scrollHint).joinToString(" ").ifEmpty { null }
    SliderRow(stringResource(appSizeName()), s.uiTextScale.coerceAtMost(largest), SMALLEST_TEXT..largest, sizeSteps(largest), { percent(it.toDouble()) }, sizeHelp) { v ->
        update { it.copy(uiTextScale = (v * 100).roundToInt() / 100f) }
    }
    // Only for the tabs the app draws down the side: a phone's have a size of their own, and iOS draws its own.
    if (app.ouilearn.ui.components.LocalWideLayout.current && app.ouilearn.ui.components.LocalNativeBar.current == null) {
        SwitchRow(
            stringResource(if (pages) Res.string.settings_tabs_size else Res.string.settings_tabs_text_size),
            s.tabsFollowTextSize,
            { v -> update { it.copy(tabsFollowTextSize = v) } },
            stringResource(if (pages) Res.string.settings_tabs_size_help else Res.string.settings_tabs_text_size_help),
        )
    }
    SliderRow(stringResource(Res.string.settings_text_size), s.cardTextScale, 0.8f..1.5f, 13, { percent(it.toDouble()) }) { v ->
        update { it.copy(cardTextScale = (v * 20).roundToInt() / 20f) }
    }
    ChoiceRow(
        stringResource(Res.string.settings_card_font),
        s.cardFont,
        CardFont.entries,
        { stringResource(if (it == CardFont.Serif) Res.string.font_serif else Res.string.font_sans) },
    ) { f -> update { it.copy(cardFont = f) } }
    SwitchRow(
        stringResource(Res.string.settings_report_buttons),
        s.reportButtons,
        { v -> update { it.copy(reportButtons = v) } },
        stringResource(Res.string.settings_report_buttons_help),
    )
    // Only a phone's tabs float at the bottom; the rail and sidebar always stay.
    if (!app.ouilearn.ui.components.LocalWideLayout.current) {
        // The system's own tab bar stays where it is, so there the switch is about a long read's page controls alone.
        val systemTabs = app.ouilearn.ui.components.LocalNativeBar.current != null
        if (!systemTabs) {
            SwitchRow(
                stringResource(Res.string.settings_small_tabs),
                s.smallTabs,
                { v -> update { it.copy(smallTabs = v) } },
                stringResource(Res.string.settings_small_tabs_help),
            )
        }
        SwitchRow(
            stringResource(if (systemTabs) Res.string.settings_hide_page_controls else Res.string.settings_hide_tabs),
            s.hideTabsOnScroll,
            { v -> update { it.copy(hideTabsOnScroll = v) } },
            stringResource(if (systemTabs) Res.string.settings_hide_page_controls_help else Res.string.settings_hide_tabs_help),
        )
    }
    // Without a keyboard there are no hints to show, so the switch would do nothing.
    if (hasHardwareKeyboard()) {
        SwitchRow(
            stringResource(Res.string.settings_key_hints),
            s.keyHints,
            { v -> update { it.copy(keyHints = v) } },
            stringResource(Res.string.settings_key_hints_help),
        )
    }
    SwitchRow(
        stringResource(Res.string.settings_wide_layout),
        s.wideLayout,
        { v -> update { it.copy(wideLayout = v) } },
        stringResource(Res.string.settings_wide_layout_help),
    )
    if (s.wideLayout) {
        ChoiceRow(
            stringResource(Res.string.settings_rail_side),
            s.railSide,
            RailSide.entries,
            { stringResource(if (it == RailSide.Right) Res.string.rail_side_right else Res.string.rail_side_left) },
            help = stringResource(Res.string.settings_rail_side_help),
        ) { side -> update { it.copy(railSide = side) } }
    }
    if (LocalHinge.current.folds) {
        SwitchRow(
            stringResource(Res.string.settings_follow_fold),
            s.followFold,
            { v -> update { it.copy(followFold = v) } },
            stringResource(Res.string.settings_follow_fold_help),
        )
    }
    appContainer().launcherIcons?.let { AppIconRow(it) }
}

/**
 * The colour sets to pick from: the wallpaper's where the system has one, then the app's own, as
 * swatches in the current mode's colours, so dark mode shows how each set looks in the dark.
 */
@Composable
internal fun colourChoices(): List<ColourChoice> {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val wallpaper = dynamicColorScheme(dark)?.let { scheme ->
        listOf(ColourChoice(WALLPAPER, stringResource(Res.string.colours_wallpaper), scheme.swatch()))
    } ?: emptyList()
    return wallpaper + Palette.entries.map { p -> ColourChoice(p.name, paletteLabel(p), paletteScheme(p, dark).swatch()) }
}

internal fun selectedColour(s: Settings, choices: List<ColourChoice>): String =
    if (s.dynamicColor && choices.any { it.key == WALLPAPER }) WALLPAPER else s.palette.name

internal fun pickColour(s: Settings, key: String): Settings =
    if (key == WALLPAPER) s.copy(dynamicColor = true) else s.copy(dynamicColor = false, palette = Palette.valueOf(key))

/** The icon on the home screen. Kept by the system, not in the settings, so it isn't in backups. */
@Composable
private fun AppIconRow(icons: LauncherIcons) {
    var icon by remember { mutableStateOf(icons.current()) }
    ChoiceRow(
        stringResource(Res.string.settings_app_icon),
        icon,
        icons.available,
        {
            when (it) {
                LauncherIcon.Green -> stringResource(Res.string.app_icon_green)
                LauncherIcon.Original -> stringResource(Res.string.app_icon_original)
                LauncherIcon.Wallpaper -> stringResource(Res.string.colours_wallpaper)
            }
        },
        help = stringResource(if (icons.tellsOfChange) Res.string.settings_app_icon_help_told else Res.string.settings_app_icon_help),
    ) { picked ->
        icon = picked
        icons.set(picked)
    }
}

/** Sounds and vibration. */
@Composable
internal fun EffectsFolder(
    s: Settings,
    vm: SettingsViewModel,
) {
    if (deviceVibrates()) {
        SwitchRow(
            stringResource(Res.string.settings_haptics),
            s.haptics,
            { v -> vm.update { it.copy(haptics = v) } },
            stringResource(Res.string.settings_haptics_help),
        )
    }
    SwitchRow(
        stringResource(Res.string.settings_animations),
        s.animations,
        { v -> vm.update { it.copy(animations = v) } },
        stringResource(Res.string.settings_animations_help),
    )
    if (s.animations) {
        ChoiceRow(
            stringResource(Res.string.settings_animation_speed),
            s.animationSpeed,
            AnimationSpeed.entries,
            { speedLabel(it) },
        ) { a -> vm.update { it.copy(animationSpeed = a) } }
    }
    SwitchRow(
        stringResource(Res.string.settings_celebrations),
        s.celebrations,
        { v -> vm.update { it.copy(celebrations = v) } },
        stringResource(Res.string.settings_celebrations_help),
    )
}

/** Backups, restore, the Anki export and reset. */
@Composable
internal fun DataFolder(
    s: Settings,
    vm: SettingsViewModel,
    ankiLauncher: Launcher<String>,
    folderLauncher: Launcher<Unit>,
    importLauncher: Launcher<List<String>>,
    exportDialogState: MutableState<Boolean>,
    resetDialogState: MutableState<Boolean>,
) {
    var exportDialog by exportDialogState
    var resetDialog by resetDialogState
    ActionRow(stringResource(Res.string.backup_export), stringResource(Res.string.backup_export_help)) { exportDialog = true }
    SwitchRow(
        stringResource(Res.string.auto_backup),
        s.autoBackup,
        { on ->
            if (on && s.autoBackupFolder.isEmpty()) {
                if (!folderLauncher.launch(Unit)) vm.showMessage(SettingsMessage.AutoBackupFailed)
            } else {
                vm.update { it.copy(autoBackup = on) }
            }
        },
        stringResource(Res.string.auto_backup_help, AutoBackupSchedule.KEEP) +
            (if (appContainer().backupOffer != null) "\n" + stringResource(Res.string.store_backup_note) else ""),
    )
    if (s.autoBackup) {
        val container = appContainer()
        val lost by produceState(false, s.autoBackupFolder) { value = container.backupFolderLost() }
        ActionRow(
            stringResource(Res.string.auto_backup_folder),
            // iOS has no name for a folder it is still looking up, or can't find any more.
            folderLabel(s.autoBackupFolder).let { if (it.isEmpty()) "" else it + "\n" } + (if (lost) stringResource(Res.string.backup_folder_lost) + "\n" else "") + if (s.lastAutoBackup > 0) {
                stringResource(Res.string.auto_backup_last, dateTimeLabel(s.lastAutoBackup)) +
                    // A daily backup that has stopped, often because the folder went away, is said plainly.
                    AutoBackupSchedule.daysLate(s.lastAutoBackup).let { late ->
                        if (late > 0) "\n" + pluralStringResource(Res.plurals.auto_backup_late, late, late) else ""
                    } +
                    (if (s.autoBackupTag.isEmpty()) "" else "\n" + stringResource(Res.string.auto_backup_names, s.autoBackupTag))
            } else {
                stringResource(Res.string.auto_backup_never)
            },
        ) {
            if (!folderLauncher.launch(Unit)) vm.showMessage(SettingsMessage.AutoBackupFailed)
        }
        ActionRow(stringResource(Res.string.auto_backup_now)) { vm.backupNow() }
    }
    SwitchRow(
        stringResource(Res.string.compress_backups),
        s.compressBackups,
        { v -> vm.update { it.copy(compressBackups = v) } },
        stringResource(Res.string.compress_backups_help),
    )
    ActionRow(stringResource(Res.string.backup_import), stringResource(Res.string.backup_import_help)) {
        if (!importLauncher.launch(listOf("*/*"))) vm.showMessage(SettingsMessage.BackupUnreadable)
    }
    GoBackRow(vm)
    val taking = rememberTakeNotes()
    ActionRow(stringResource(Res.string.notes_take), stringResource(Res.string.notes_take_help), onClick = taking::pick)
    TakenNotice(taking, Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s))
    TakeNotesDialogs(taking)
    ActionRow(stringResource(Res.string.anki_export), stringResource(Res.string.anki_export_help)) {
        if (!ankiLauncher.launch("ouilearn-anki-${today()}.txt")) vm.showMessage(SettingsMessage.BackupFailed)
    }
    ActionRow(stringResource(Res.string.reset_title), stringResource(Res.string.reset_summary)) { resetDialog = true }
}

/** Sends a line about the app with the address of its page: in the store this copy came from, or else on GitHub. */
@Composable
private fun ShareAppRow(vm: SettingsViewModel) {
    val message = stringResource(Res.string.settings_share_message, appContainer().storeListing?.page ?: Feedback.REPO)
    val share = rememberShareText()
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    ActionRow(
        stringResource(Res.string.settings_share),
        stringResource(if (share == null) Res.string.settings_share_copies else Res.string.settings_share_sends),
    ) {
        if (share?.invoke(message) != true) scope.launch { if (clipboard.setText(message)) vm.showMessage(SettingsMessage.MessageCopied) }
    }
}

/** Help, the tour and feedback. */
@Composable
internal fun AboutFolder(
    vm: SettingsViewModel,
    onAbout: () -> Unit,
    onTutorial: () -> Unit,
    onMoved: () -> Unit,
    feedbackDialogState: MutableState<Boolean?>,
) {
    var feedbackDialog by feedbackDialogState
    ActionRow(stringResource(Res.string.feedback_feature), stringResource(Res.string.feedback_help)) {
        feedbackDialog = true
    }
    ActionRow(stringResource(Res.string.feedback_bug), stringResource(Res.string.feedback_help)) {
        feedbackDialog = false
    }
    appContainer().storeListing?.let { listing ->
        val where = when (listing.store) {
            Store.GooglePlay -> Res.string.settings_rate_google
            Store.MicrosoftStore -> Res.string.settings_rate_microsoft
        }
        ActionRow(stringResource(Res.string.settings_rate), stringResource(where)) {
            vm.update(RateOffer::answered)
            listing.rate()
        }
    }
    ShareAppRow(vm)
    ActionRow(stringResource(Res.string.settings_replay_tour), pluralStringResource(Res.plurals.settings_replay_tour_summary, TOUR_PAGES, TOUR_PAGES)) {
        vm.update { it.copy(tutorialSeen = false) }
        onTutorial()
    }
    val openUrl = rememberLinkOpener()
    val version = appVersion()
    ActionRow(stringResource(Res.string.settings_whats_new), stringResource(Res.string.settings_whats_new_summary, version)) { openUrl(releaseNotes(version)) }
    ActionRow(stringResource(Res.string.moved_title), stringResource(Res.string.settings_moved_summary), onMoved)
    ActionRow(stringResource(Res.string.about_title), stringResource(Res.string.about_summary), onAbout)
}
