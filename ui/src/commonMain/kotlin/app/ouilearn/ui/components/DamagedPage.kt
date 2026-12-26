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

package app.ouilearn.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import app.ouilearn.data.Opening
import app.ouilearn.data.Settings
import app.ouilearn.data.rescue.RescueResult
import app.ouilearn.data.rescue.Rescued
import app.ouilearn.data.rescue.Share
import app.ouilearn.ui.platform.DateStyle
import app.ouilearn.ui.platform.folderLabel
import app.ouilearn.ui.platform.rememberDateFormatter
import app.ouilearn.ui.platform.rememberOpenDocument
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_cancel
import app.ouilearn.ui.res.backup_unreadable
import app.ouilearn.ui.res.damaged_advice
import app.ouilearn.ui.res.damaged_afresh
import app.ouilearn.ui.res.damaged_afresh_body
import app.ouilearn.ui.res.damaged_afresh_confirm
import app.ouilearn.ui.res.damaged_afresh_title
import app.ouilearn.ui.res.damaged_backups
import app.ouilearn.ui.res.damaged_backups_last
import app.ouilearn.ui.res.damaged_body
import app.ouilearn.ui.res.damaged_choose
import app.ouilearn.ui.res.damaged_continue
import app.ouilearn.ui.res.damaged_continue_advice
import app.ouilearn.ui.res.damaged_counts
import app.ouilearn.ui.res.damaged_cut
import app.ouilearn.ui.res.damaged_found
import app.ouilearn.ui.res.damaged_last
import app.ouilearn.ui.res.damaged_latest
import app.ouilearn.ui.res.damaged_links
import app.ouilearn.ui.res.damaged_looking
import app.ouilearn.ui.res.damaged_marks
import app.ouilearn.ui.res.damaged_maybe
import app.ouilearn.ui.res.damaged_missing
import app.ouilearn.ui.res.damaged_missing_more
import app.ouilearn.ui.res.damaged_no_room
import app.ouilearn.ui.res.damaged_not_moved
import app.ouilearn.ui.res.damaged_not_written
import app.ouilearn.ui.res.damaged_notes
import app.ouilearn.ui.res.damaged_nothing
import app.ouilearn.ui.res.damaged_read_less
import app.ouilearn.ui.res.damaged_saving
import app.ouilearn.ui.res.damaged_still
import app.ouilearn.ui.res.damaged_title
import app.ouilearn.ui.res.damaged_trying
import app.ouilearn.ui.res.damaged_whole
import app.ouilearn.ui.res.damaged_words
import app.ouilearn.ui.res.routine_goal_readings
import app.ouilearn.ui.res.share_own
import app.ouilearn.ui.res.stats_lessons
import app.ouilearn.ui.res.stats_reviews
import app.ouilearn.ui.res.unsaved_retry
import app.ouilearn.ui.theme.Spacing
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource

/**
 * The [ProblemPage] for a database that is damaged. Nothing happens to it until the learner chooses.
 * [look] reads what it still holds, anew when it is told to, and [goOn] goes on with what the learner was
 * shown of that. [replace] sets the file aside and opens a new one, for the backup file it is given, or to
 * start afresh without one. [retry] opens the old one after all, if it can be read again. The caller shows
 * the app once it is open, with the backup in Settings; both of these say whether it could.
 */
@Composable
fun DamagedPage(
    settings: Settings,
    retry: suspend () -> Boolean,
    replace: suspend (backup: String?) -> Boolean,
    look: suspend (again: Boolean) -> Rescued?,
    goOn: suspend (shown: Rescued) -> RescueResult<*>,
) {
    val attempts = rememberAttempts()
    val notMoved = stringResource(Res.string.damaged_not_moved)
    val picker = rememberOpenDocument { file -> if (file != null) attempts.make(notMoved) { replace(file) } }
    var asks by rememberSaveable { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var looked by remember { mutableStateOf(false) }
    var found by remember { mutableStateOf<Rescued?>(null) }
    var looks by remember { mutableIntStateOf(0) }
    LaunchedEffect(looks) {
        found = look(looks > 0)
        looked = true
    }

    ProblemPage(
        settings,
        Icons.Outlined.Storage,
        stringResource(Res.string.damaged_title),
        listOf(stringResource(Res.string.damaged_body)),
        more = {
            val rescued = found
            // One line for all three, so that a screen reader also says what came of it.
            Text(
                stringResource(if (rescued != null) Res.string.damaged_found else if (looked) Res.string.damaged_nothing else Res.string.damaged_looking),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            if (rescued != null) RescuedList(rescued)
            Text(stringResource(if (rescued != null) Res.string.damaged_continue_advice else Res.string.damaged_advice), style = MaterialTheme.typography.bodyLarge)
            if (settings.autoBackupFolder.isNotEmpty()) Text(backups(settings), style = MaterialTheme.typography.bodyLarge)
        },
    ) {
        val still = stringResource(Res.string.damaged_still)
        val noPicker = stringResource(Res.string.backup_unreadable)
        val choose = {
            if (!attempts.running && !picker.launch(listOf("*/*"))) attempts.say(noPicker)
        }
        AttemptLine(attempts, stringResource(if (saving) Res.string.damaged_saving else Res.string.damaged_trying))
        val shown = found
        if (shown == null && looked) {
            AttemptButton(stringResource(Res.string.damaged_choose), attempts.running, onClick = choose)
        } else {
            // It has its place from the start, so that no other button moves under the learner's finger.
            AttemptButton(stringResource(Res.string.damaged_continue), attempts.running, enabled = shown != null) {
                if (shown != null) attempts.make {
                    saving = true
                    try {
                        val result = goOn(shown)
                        if (result == RescueResult.ReadLess) looks++
                        failure(result)
                    } finally {
                        saving = false
                    }
                }
            }
            OtherWay(stringResource(Res.string.damaged_choose), choose)
        }
        OtherWay(stringResource(Res.string.unsaved_retry)) {
            attempts.make(still) { retry().also { opened -> if (!opened) looks++ } }
        }
        OtherWay(stringResource(Res.string.damaged_afresh)) { if (!attempts.running) asks = true }
    }

    if (asks) {
        ConfirmDialog(
            title = stringResource(Res.string.damaged_afresh_title),
            text = stringResource(Res.string.damaged_afresh_body),
            confirm = stringResource(Res.string.damaged_afresh_confirm),
            cancel = stringResource(Res.string.action_cancel),
            onConfirm = {
                asks = false
                attempts.make(notMoved) { replace(null) }
            },
            onCancel = { asks = false },
        )
    }
}

/** What to say of going on with what was rescued, or null if that worked. */
private suspend fun failure(result: RescueResult<*>): String? = when (result) {
    is RescueResult.Went<*> -> if (result.opening == Opening.Damaged) getString(Res.string.damaged_not_moved) else null
    is RescueResult.NoRoom -> getString(Res.string.damaged_no_room, result.neededMb)
    RescueResult.ReadLess -> getString(Res.string.damaged_read_less)
    RescueResult.NotWritten -> getString(Res.string.damaged_not_written)
}

@Composable
private fun backups(settings: Settings): String {
    val folder = folderLabel(settings.autoBackupFolder)
    return if (settings.lastAutoBackup > 0) stringResource(Res.string.damaged_backups_last, folder, day(settings.lastAutoBackup)) else stringResource(Res.string.damaged_backups, folder)
}

@Composable
private fun day(at: Long): String =
    rememberDateFormatter(DateStyle.Medium)(Instant.fromEpochMilliseconds(at).toLocalDateTime(TimeZone.currentSystemDefault()).date)

/** What was read of the damaged file and what is missing, for the learner to weigh against a backup. */
@Composable
private fun RescuedList(found: Rescued) {
    Panel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = Spacing.l, vertical = Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
            RescuedRow(stringResource(Res.string.stats_reviews), found.answers, found.lastAnswer?.let { stringResource(Res.string.damaged_last, day(it)) })
            RescuedRow(stringResource(Res.string.damaged_words), found.words)
            RescuedRow(stringResource(Res.string.share_own), found.ownCards)
            RescuedRow(stringResource(Res.string.damaged_notes), found.notes)
            RescuedRow(stringResource(Res.string.stats_lessons), found.lessons)
            RescuedRow(stringResource(Res.string.routine_goal_readings), found.texts)
        }
    }
    val rest = listOfNotNull(
        Res.string.damaged_whole.takeIf { found.isWhole },
        Res.string.damaged_marks.takeIf { !found.marks.isWhole },
        Res.string.damaged_cut.takeIf { found.cutNotes > 0 },
        Res.string.damaged_links.takeIf { !found.noteLinksWhole },
        Res.string.damaged_counts.takeIf { !found.countsWhole },
        Res.string.damaged_latest.takeIf { found.latestLost },
    )
    for (line in rest) Text(stringResource(line), style = MaterialTheme.typography.bodyLarge)
}

/** One kind of thing with its number, left out where the learner never had any. */
@Composable
private fun RescuedRow(name: String, share: Share, detail: String? = null) {
    if (share.saved == 0 && share.isWhole) return
    val missing = when {
        share.lost > 0 && share.unsure -> stringResource(Res.string.damaged_missing_more, grouped(share.lost))
        share.lost > 0 -> stringResource(Res.string.damaged_missing, grouped(share.lost))
        share.unsure -> stringResource(Res.string.damaged_maybe)
        else -> null
    }
    val saved = grouped(share.saved)
    // Read out with the number right after the name: at the end it would follow that of what is missing.
    val spoken = listOfNotNull(name, saved, detail, missing).joinToString(", ")
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = spoken }, horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.bodyLarge)
            for (line in listOfNotNull(detail, missing)) {
                Text(line, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Text(saved, style = MaterialTheme.typography.titleMedium)
    }
}
