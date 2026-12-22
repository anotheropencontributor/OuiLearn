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

import android.content.Intent
import app.ouilearn.ui.Launch

/** What [intent] asks the app to open, or null for a plain launch. */
fun Launch.Companion.from(intent: Intent?): Launch? {
    intent ?: return null
    return when (intent.action) {
        Launch.ACTION_STUDY -> Launch.Study
        Launch.ACTION_GENDER -> Launch.Gender
        Launch.ACTION_SEARCH -> Launch.Search
        Intent.ACTION_PROCESS_TEXT -> Launch.lookUp(text(intent, Intent.EXTRA_PROCESS_TEXT))
        Intent.ACTION_SEND -> Launch.shared(text(intent, Intent.EXTRA_TEXT))
        else -> if (asksForToday(intent)) Launch.Today else null
    }
}

private fun asksForToday(intent: Intent): Boolean = try {
    intent.getBooleanExtra(Launch.EXTRA_TODAY, false)
} catch (_: RuntimeException) {
    false
}

/** Another app's extras can be malformed or hold something other than text: treat that as no text. */
private fun text(intent: Intent, key: String): CharSequence? = try {
    intent.getCharSequenceExtra(key)
} catch (_: RuntimeException) {
    null
}
