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

package app.ouilearn.ui.feedback

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import app.ouilearn.core.deck.Entry
import app.ouilearn.ui.components.interfaceLocale
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.platform.InstalledFrom
import app.ouilearn.ui.platform.appVersion
import app.ouilearn.ui.platform.installedFrom
import app.ouilearn.ui.platform.systemName
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.problem_example
import app.ouilearn.ui.res.problem_explanation
import app.ouilearn.ui.res.problem_french
import app.ouilearn.ui.res.problem_gender
import app.ouilearn.ui.res.problem_incomplete
import app.ouilearn.ui.res.problem_missing_word
import app.ouilearn.ui.res.problem_other
import app.ouilearn.ui.res.problem_region
import app.ouilearn.ui.res.problem_register
import app.ouilearn.ui.res.problem_translation
import app.ouilearn.ui.res.problem_wrong_answer
import app.ouilearn.ui.res.problem_wrong_word
import org.jetbrains.compose.resources.StringResource
import kotlin.math.roundToInt

/** [label] is shown to the learner in their language; [english] goes into the issue for the maintainer. */
enum class CardProblem(val label: StringResource, val english: String) {
    Translation(Res.string.problem_translation, "Translation is wrong"),
    Incomplete(Res.string.problem_incomplete, "Translation is incomplete"),
    Gender(Res.string.problem_gender, "Gender or part of speech is wrong"),
    Register(Res.string.problem_register, "Register label is wrong"),
    Region(Res.string.problem_region, "Regional usage is wrong"),
    Example(Res.string.problem_example, "Problem with an example"),
    French(Res.string.problem_french, "Typo or wrong French"),
    Explanation(Res.string.problem_explanation, "Explanation is wrong or unclear"),
    WrongAnswer(Res.string.problem_wrong_answer, "The expected answer is wrong"),
    WrongWord(Res.string.problem_wrong_word, "A word doesn't belong here"),
    MissingWord(Res.string.problem_missing_word, "A word is missing"),
    Other(Res.string.problem_other, "Something else"),
    ;

    companion object {
        /** What can be wrong with a card. */
        val forCards = listOf(Translation, Incomplete, Gender, Register, Region, Example, Other)

        /** What can be wrong with a grammar word, which has a meaning and a note but no gender or examples. */
        val forGrammarWords = listOf(Translation, Incomplete, Explanation, Other)

        /** What can be wrong with a lesson, a text or a situation. */
        val forTexts = listOf(Translation, French, Explanation, Other)

        /** What can be wrong with a question in Le or la, Conjugation or Common mistakes. */
        val forQuestions = listOf(WrongAnswer, Translation, French, Explanation, Other)

        /** What can be wrong with a topic's word list. */
        val forTopics = listOf(WrongWord, MissingWord, Translation, Other)

        /** What can be wrong with a Le or la question or rule. */
        val forSmallWords = listOf(WrongAnswer, Translation, Explanation, Other)
        val forGenderQuestions = listOf(Gender, WrongAnswer, Translation, Explanation, Other)
    }
}

/**
 * Opens a GitHub issue, filled in, in the browser: the learner adds what they like and sends it
 * from their own account. [open] opens a web address; [environment] names the app's version, where
 * this copy came from, and the system, for the maintainer. [display] is asked when a bug is reported,
 * and says how large the window and its text are and which language the interface is in.
 */
class Feedback(private val open: (String) -> Unit, private val environment: String, private val display: () -> String) {
    fun reportCard(entry: Entry, problem: CardProblem, comment: String) =
        reportItem("Card", entry.term, entry.id, problem.english, comment)

    /**
     * Opens a GitHub issue about a piece of content: [kind] is what it is in English (Card, Grammar
     * word, Lesson, Reading), [title] its name, [id] what the maintainer looks it up by.
     */
    fun reportItem(kind: String, title: String, id: String, problem: String, comment: String) {
        val body = buildString {
            appendLine("**$kind:** $title (`$id`)")
            appendLine("**Problem:** $problem")
            appendLine()
            appendLine(comment.ifBlank { "_Describe what should change._" })
            appendLine()
            append(environment)
        }
        open(issueUrl("$kind: $title – ${problem.lowercase()}", body, "content"))
    }

    fun general(featureRequest: Boolean, title: String = "", details: String = "") {
        val body = buildString {
            appendLine(if (featureRequest) "**What would you like OuiLearn to do?**" else "**What happened?**")
            appendLine()
            appendLine(details.ifBlank { if (featureRequest) "_Describe your idea._" else "_Describe what happened and how to reproduce it._" })
            appendLine()
            append(environment)
            if (!featureRequest) append("\n${display()}")
        }
        open(issueUrl(title, body, if (featureRequest) "enhancement" else "bug"))
    }

    companion object {
        const val REPO = "https://github.com/anotheropencontributor/OuiLearn"

        fun issueUrl(title: String, body: String, label: String): String =
            "$REPO/issues/new?title=${encode(title)}&body=${encode(body)}&labels=${encode(label)}"

        /**
         * [text] as a URL query value, encoded like Android's Uri.encode: letters, digits and
         * `_-!.~'()*` stay as they are, everything else is UTF-8 bytes as %XX.
         */
        fun encode(text: String): String = buildString {
            for (byte in text.encodeToByteArray()) {
                val c = byte.toInt() and 0xFF
                val ch = c.toChar()
                if (c < 0x80 && (ch.isLetterOrDigit() || ch in "_-!.~'()*")) {
                    append(ch)
                } else {
                    append('%')
                    append(HEX[c shr 4])
                    append(HEX[c and 0xF])
                }
            }
        }

        private const val HEX = "0123456789ABCDEF"
    }
}

/** [Feedback] that opens issues in the browser, naming this version of the app. */
@Composable
fun rememberFeedback(): Feedback {
    val uriHandler = LocalUriHandler.current
    val app = appAndSystem(appVersion(), installedFrom(), systemName())
    val window = LocalWindowInfo.current
    val density = LocalDensity.current
    val language = if (!frenchUi()) "English" else if (interfaceLocale().region == "CA") "French (Québec)" else "French (France)"
    return remember(uriHandler, app, window, density, language) {
        Feedback(
            // No browser is not worth a crash: the report just doesn't open.
            open = { url -> val _ = runCatching { uriHandler.openUri(url) } },
            environment = app,
            display = { displayed(window.containerSize, density, language) },
        )
    }
}

internal fun appAndSystem(version: String, from: InstalledFrom?, system: String): String =
    "OuiLearn $version" + (from?.let { " (${it.english})" } ?: "") + " · $system"

/** The window in the screen's pixels and in the units the pages are laid out in, which come from [density]. */
internal fun displayed(window: IntSize, density: Density, language: String): String {
    val width = (window.width / density.density).roundToInt()
    val height = (window.height / density.density).roundToInt()
    val text = (density.fontScale * 100).roundToInt()
    return "Window ${window.width} × ${window.height} px, $width × $height dp · Text $text% · Interface in $language"
}
