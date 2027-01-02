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

package app.ouilearn.ui.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.SettingsBackupRestore
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.core.deck.Region
import app.ouilearn.ui.AppLanguage
import app.ouilearn.ui.appLanguageLabel
import app.ouilearn.ui.components.WholeWords
import app.ouilearn.ui.components.labelsFit
import app.ouilearn.ui.components.saidInFrench
import app.ouilearn.ui.platform.rememberOpenDocument
import app.ouilearn.ui.rememberLanguageSettings
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_continue
import app.ouilearn.ui.res.backup_damaged_languages
import app.ouilearn.ui.res.backup_newer_languages
import app.ouilearn.ui.res.backup_unreadable_languages
import app.ouilearn.ui.res.backup_unsupported_languages
import app.ouilearn.ui.res.onboarding_language
import app.ouilearn.ui.res.onboarding_language_languages
import app.ouilearn.ui.res.onboarding_region
import app.ouilearn.ui.res.onboarding_region_languages
import app.ouilearn.ui.res.onboarding_title
import app.ouilearn.ui.res.region_france
import app.ouilearn.ui.res.region_quebec
import app.ouilearn.ui.res.restore_not_saved_languages
import app.ouilearn.ui.res.setup_backup
import app.ouilearn.ui.res.setup_backup_busy
import app.ouilearn.ui.res.setup_backup_languages
import app.ouilearn.ui.res.setup_body
import app.ouilearn.ui.res.setup_body_languages
import app.ouilearn.ui.res.setup_france_summary
import app.ouilearn.ui.res.setup_france_summary_languages
import app.ouilearn.ui.res.setup_look
import app.ouilearn.ui.res.setup_look_languages
import app.ouilearn.ui.res.setup_progress_here
import app.ouilearn.ui.res.setup_progress_here_languages
import app.ouilearn.ui.res.setup_quebec_summary
import app.ouilearn.ui.res.setup_quebec_summary_languages
import app.ouilearn.ui.res.setup_shared
import app.ouilearn.ui.res.setup_shared_languages
import app.ouilearn.ui.settings.BackupPrompt
import app.ouilearn.ui.settings.ConfirmRestore
import app.ouilearn.ui.settings.NoCopyDialog
import app.ouilearn.ui.settings.PasswordDialog
import app.ouilearn.ui.settings.SettingsMessage
import app.ouilearn.ui.settings.settingsViewModel
import app.ouilearn.ui.settings.text
import app.ouilearn.ui.theme.Spacing
import org.jetbrains.compose.resources.StringArrayResource
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource

/**
 * The first page: the interface language, the French to learn, and a way back in for someone with a backup.
 * It says so when something [shared] from another app waits for setup to be done, and when there is
 * [progress] here already: the settings were lost, and only they are asked for again.
 *
 * Every text has room for its longest language, so nothing moves when another one is picked.
 */
@Composable
internal fun WelcomePage(
    region: Region,
    enabled: Boolean,
    onLanguage: (AppLanguage) -> Unit,
    onRegion: (Region) -> Unit,
    restore: Restore,
    shared: Boolean,
    progress: Boolean,
    onContinue: () -> Unit,
) {
    SetupColumns(
        about = {
            // The title is French whatever the language, so a screen reader says it in French.
            Text(
                saidInFrench(stringResource(Res.string.onboarding_title)),
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.semantics { heading() },
                autoSize = WholeWords(min = 20.sp, max = MaterialTheme.typography.headlineMedium.fontSize),
            )
            SetupLine(stringResource(Res.string.setup_body), room = stringArrayResource(Res.array.setup_body_languages))
            if (progress) SetupNews(stringResource(Res.string.setup_progress_here), room = stringArrayResource(Res.array.setup_progress_here_languages))
            if (shared) SetupNews(stringResource(Res.string.setup_shared), room = stringArrayResource(Res.array.setup_shared_languages))
            SetupLink(
                Icons.Outlined.SettingsBackupRestore,
                stringResource(Res.string.setup_backup),
                enabled,
                Modifier.padding(top = Spacing.s),
                room = stringArrayResource(Res.array.setup_backup_languages),
                onClick = restore.pick,
            )
            RestoreProgress(restore)
        },
        foot = { MainButton(stringResource(Res.string.action_continue), enabled, onContinue) },
        note = stringResource(Res.string.setup_look),
        notes = stringArrayResource(Res.array.setup_look_languages),
        // The link over it already has room under its words.
        gap = Spacing.m,
    ) {
        SetupLabel(stringResource(Res.string.onboarding_language), room = stringArrayResource(Res.array.onboarding_language_languages))
        LanguagePicker(enabled, onLanguage)
        SetupGap()
        SetupLabel(stringResource(Res.string.onboarding_region), room = stringArrayResource(Res.array.onboarding_region_languages))
        SetupOptions(
            listOf(Region.France, Region.Quebec),
            region,
            enabled,
            onRegion,
            room = { r -> stringArrayResource(if (r == Region.France) Res.array.setup_france_summary_languages else Res.array.setup_quebec_summary_languages) },
        ) { r ->
            if (r == Region.France) stringResource(Res.string.region_france) to stringResource(Res.string.setup_france_summary)
            else stringResource(Res.string.region_quebec) to stringResource(Res.string.setup_quebec_summary)
        }
    }
}

/**
 * The three languages, side by side, or one under the other where a name would break inside a word.
 * The one that matches the device is chosen from the start and keeps following the device.
 */
@Composable
private fun LanguagePicker(enabled: Boolean, onPick: (AppLanguage) -> Unit) {
    val languages = rememberLanguageSettings()
    var language by remember { mutableStateOf(languages.language()) }
    LaunchedEffect(Unit) { if (languages.defaultOnFirstSetup()) language = AppLanguage.System }
    val system = remember { languages.systemLanguage() }
    val selected = AppLanguage.shown(language, system)
    val names = AppLanguage.offered.map { appLanguageLabel(it) }
    val style = MaterialTheme.typography.labelLarge
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val share = (maxWidth - Spacing.s * (names.size - 1)) / names.size
        // The tick is in the corner, beside the first line of a name on two.
        val inRow = labelsFit(names, share - LANGUAGE_INSET * 2, style, min = style.fontSize, lines = 2) &&
            labelsFit(names.map { it.substringBefore(' ') }, share - (TICK + TICK_EDGE) * 2, style, min = style.fontSize)
        val boxes: @Composable (Modifier) -> Unit = { place ->
            AppLanguage.offered.forEachIndexed { i, option ->
                val chosen = option == selected
                Box(place, propagateMinConstraints = true) {
                    ChoiceBox(
                        chosen,
                        Modifier.heightIn(min = 56.dp + LocalChoiceRoom.current / 2).selectable(chosen, enabled = enabled, role = Role.RadioButton) {
                            val kept = AppLanguage.choose(option, system)
                            language = kept
                            onPick(option)
                            languages.setLanguage(kept)
                        },
                    ) {
                        Text(names[i], style = style, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = LANGUAGE_INSET, vertical = Spacing.s))
                        if (chosen) Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.align(Alignment.TopEnd).padding(TICK_EDGE).size(TICK))
                    }
                }
            }
        }
        if (inRow) {
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                boxes(Modifier.weight(1f).fillMaxHeight())
            }
        } else {
            Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(Spacing.s)) { boxes(Modifier.fillMaxWidth()) }
        }
    }
}

private val LANGUAGE_INSET = 6.dp
private val TICK = 12.dp
private val TICK_EDGE = 4.dp

/** Restoring a backup from setup: [pick] opens the file picker, and [open] takes a file already chosen. [busy] is while the file is being read in. */
internal class Restore(val pick: () -> Unit, val open: (file: String) -> Unit, val busy: Boolean, val problem: SettingsMessage?)

/**
 * Restores as Settings does, but asks first only when there is [progress] here to replace. That is null
 * until it is known. [onRestored] runs once it is all in.
 */
@Composable
internal fun rememberRestore(progress: Boolean?, onRestored: () -> Unit): Restore {
    val vm = settingsViewModel()
    val prompt by vm.prompt.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val picker = rememberOpenDocument { file -> file?.let(vm::pickedImport) }
    val restored by rememberUpdatedState(onRestored)
    LaunchedEffect(message) {
        if (message == SettingsMessage.BackupImported) {
            vm.messageShown()
            restored()
        }
    }
    LaunchedEffect(prompt, progress) { if (progress == false) (prompt as? BackupPrompt.ConfirmImport)?.let { vm.import(it.uri, it.password) } }
    if (progress == true) (prompt as? BackupPrompt.ConfirmImport)?.let { asked -> ConfirmRestore(asked.look, onConfirm = { vm.import(asked.uri, asked.password) }, onCancel = vm::dismissPrompt) }
    (prompt as? BackupPrompt.ImportPassword)?.let { asked ->
        PasswordDialog(wrong = asked.wrong, onDismiss = vm::dismissPrompt, onConfirm = { vm.confirmPassword(asked.uri, it) })
    }
    (prompt as? BackupPrompt.NoCopy)?.let { asked -> NoCopyDialog(onConfirm = { vm.restoreWithoutCopy(asked.source) }, onCancel = vm::dismissPrompt) }
    return Restore(
        pick = {
            vm.messageShown()
            if (!picker.launch(listOf("*/*"))) vm.showMessage(SettingsMessage.BackupUnreadable)
        },
        open = { file ->
            vm.messageShown()
            vm.pickedImport(file)
        },
        busy = busy || prompt is BackupPrompt.ConfirmImport || message == SettingsMessage.BackupImported,
        problem = message.takeUnless { it == SettingsMessage.BackupImported },
    )
}

/** What a restore can come to here, in each language. */
private val SettingsMessage.languages: StringArrayResource?
    get() = when (this) {
        SettingsMessage.BackupUnreadable -> Res.array.backup_unreadable_languages
        SettingsMessage.BackupUnsupported -> Res.array.backup_unsupported_languages
        SettingsMessage.BackupNewer -> Res.array.backup_newer_languages
        SettingsMessage.BackupDamaged -> Res.array.backup_damaged_languages
        SettingsMessage.RestoreNotSaved -> Res.array.restore_not_saved_languages
        else -> null
    }

@Composable
private fun RestoreProgress(restore: Restore) {
    if (restore.busy) {
        Column(Modifier.padding(top = Spacing.s).semantics { liveRegion = LiveRegionMode.Polite }) {
            Text(stringResource(Res.string.setup_backup_busy), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(Spacing.s))
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }
    } else if (restore.problem != null) {
        SetupNews(stringResource(restore.problem.text), wrong = true, room = restore.problem.languages?.let { stringArrayResource(it) }.orEmpty())
    }
}
