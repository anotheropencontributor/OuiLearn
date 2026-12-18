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

package app.ouilearn.ui.platform

/** The icons a learner can pick for the app on the home screen. */
enum class LauncherIcon {
    /** The default: a green line on a dark grey with a touch of jade. */
    Green,

    /** The icon up to 1.0.0-rc.15: a red line on a plain dark grey. */
    Original,

    /** In the colours the system takes from the wallpaper. */
    Wallpaper,
}

/** Changes the app's icon on the home screen, where the platform allows it. */
interface LauncherIcons {
    /** The icons this device can show, in the order they are listed. */
    val available: List<LauncherIcon>

    /** True where the system shows its own message at each change, as iOS does; the help line then says that. */
    val tellsOfChange: Boolean get() = false

    fun current(): LauncherIcon

    fun set(icon: LauncherIcon)
}
