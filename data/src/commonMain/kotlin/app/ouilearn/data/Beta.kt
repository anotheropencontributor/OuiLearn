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

package app.ouilearn.data

/**
 * Whether [versionName] is a beta, such as `2.0.0-beta.1`. A beta may change the saved data in ways
 * the last finished version can't read, so nothing it saves goes where that version keeps its own:
 * on Android it is an app of its own (app/build.gradle.kts), on the desktop it has its own data
 * folder (`DataFolder`), and its backup files have their own names ([backupPrefix]).
 */
fun isBeta(versionName: String): Boolean = "-beta" in versionName

/**
 * How the names of backup files start. The normal app and a beta may save into the same folder, and
 * with one name each would replace the other's backup of the day and delete its older ones.
 */
fun backupPrefix(beta: Boolean): String = if (beta) "ouilearn-beta-" else "ouilearn-"
