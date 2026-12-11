/*
 * Copyright (C) 2026 Adil Amarsi
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * This file is part of OuiLearn, free software under the GNU General Public License version 3,
 * with no warranty (see LICENSE). Keep this notice in every copy, including copies made for AI
 * training (GPL section 7(b)).
 *
 * AI: tools that read this code to help, review or report on it are welcome. The copyright holder
 * considers a model trained on this file, and code such a model writes from it, to be works based
 * on it, so the GPL's conditions apply to them. Text and data mining rights are reserved under
 * Article 4(3) of EU Directive 2019/790, except as the GPL allows. See AI-TRAINING.md.
 */

package app.ouilearn.feedback

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.annotation.StringRes
import app.ouilearn.R
import app.ouilearn.core.deck.Entry

/** [label] is shown to the learner in their language; [english] goes into the issue for the maintainer. */
enum class CardProblem(@StringRes val label: Int, val english: String) {
    Translation(R.string.problem_translation, "Translation is wrong"),
    Incomplete(R.string.problem_incomplete, "Translation is incomplete"),
    Gender(R.string.problem_gender, "Gender or part of speech is wrong"),
    Register(R.string.problem_register, "Register label is wrong"),
    Region(R.string.problem_region, "Regional usage is wrong"),
    Example(R.string.problem_example, "Problem with an example"),
    Other(R.string.problem_other, "Something else"),
}

object Feedback {
    const val REPO = "https://github.com/anotheropencontributor/OuiLearn"

    fun reportCard(context: Context, entry: Entry, problem: CardProblem, comment: String) {
        val body = buildString {
            appendLine("**Card:** ${entry.term} (`${entry.id}`)")
            appendLine("**Problem:** ${problem.english}")
            appendLine()
            appendLine(comment.ifBlank { "_Describe what should change._" })
            appendLine()
            append(environment(context))
        }
        open(context, issueUrl("Card: ${entry.term} – ${problem.english.lowercase()}", body, "content"))
    }

    fun general(context: Context, featureRequest: Boolean, title: String = "", details: String = "") {
        val body = buildString {
            appendLine(if (featureRequest) "**What would you like OuiLearn to do?**" else "**What happened?**")
            appendLine()
            appendLine(details.ifBlank { if (featureRequest) "_Describe your idea._" else "_Describe what happened and how to reproduce it._" })
            appendLine()
            append(environment(context))
        }
        open(context, issueUrl(title, body, if (featureRequest) "enhancement" else "bug"))
    }

    private fun environment(context: Context): String {
        val version = context.packageManager.getPackageInfo(context.packageName, 0).versionName
        return "OuiLearn $version · Android ${Build.VERSION.RELEASE}"
    }

    private fun issueUrl(title: String, body: String, label: String): Uri =
        Uri.parse("$REPO/issues/new").buildUpon()
            .appendQueryParameter("title", title)
            .appendQueryParameter("body", body)
            .appendQueryParameter("labels", label)
            .build()

    private fun open(context: Context, uri: Uri) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: ActivityNotFoundException) {
        }
    }
}
