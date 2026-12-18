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

package app.ouilearn.core.text

/**
 * [text] without accents or any other combining mark: « élève » becomes « eleve », « ça » becomes
 * « ca ». Œ and æ are letters of their own and stay. It needs Unicode decomposition, which Kotlin
 * leaves to each platform, so every platform has its own version (`Accents.jvm.kt` on the JVM).
 * `AnswerCheckerTest` runs on every platform and checks they agree.
 */
expect fun stripAccents(text: String): String
