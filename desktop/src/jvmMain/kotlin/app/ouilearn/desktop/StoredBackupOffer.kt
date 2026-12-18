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

import app.ouilearn.data.KeyValueStore
import app.ouilearn.ui.platform.BackupOffer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The Microsoft Store copy's answer to the offer of daily backups, kept in its own small file. */
class StoredBackupOffer(private val store: KeyValueStore) : BackupOffer {
    private val state = MutableStateFlow(store.boolean(KEY_ANSWERED, false))
    override val answered: StateFlow<Boolean> = state.asStateFlow()

    override fun answer() {
        store.edit { putBoolean(KEY_ANSWERED, true) }
        state.value = true
    }

    /** Asks again, after a reset has cleared the backup folder with everything else. */
    fun reset() {
        store.edit { remove(KEY_ANSWERED) }
        state.value = false
    }

    private companion object {
        const val KEY_ANSWERED = "answered"
    }
}
