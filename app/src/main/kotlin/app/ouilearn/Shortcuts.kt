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

package app.ouilearn

import android.content.Context
import android.content.Intent
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import app.ouilearn.ui.Launch

/**
 * The shortcuts shown when the app icon is long-pressed: study now, look up a word, le or la.
 * Set again each time the app opens, so their labels follow the interface language.
 */
object Shortcuts {
    fun publish(context: Context) {
        val shortcuts = listOf(
            shortcut(context, "study", Launch.ACTION_STUDY, R.string.shortcut_study, R.string.shortcut_study_long, R.drawable.ic_shortcut_study),
            shortcut(context, "lookup", Launch.ACTION_SEARCH, R.string.shortcut_lookup, R.string.shortcut_lookup_long, R.drawable.ic_shortcut_lookup),
            shortcut(context, "gender", Launch.ACTION_GENDER, R.string.gender_title, R.string.shortcut_gender_long, R.drawable.ic_shortcut_gender),
        )
        // A launcher that limits or rate-limits shortcuts must not stop the app from opening.
        try {
            ShortcutManagerCompat.setDynamicShortcuts(context, shortcuts)
        } catch (_: Exception) {
        }
    }

    private fun shortcut(context: Context, id: String, action: String, short: Int, long: Int, icon: Int) =
        ShortcutInfoCompat.Builder(context, id)
            .setShortLabel(context.getString(short))
            .setLongLabel(context.getString(long))
            .setIcon(IconCompat.createWithResource(context, icon))
            .setIntent(
                Intent(context, OuiLearnActivity::class.java)
                    .setAction(action)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            )
            .build()
}
