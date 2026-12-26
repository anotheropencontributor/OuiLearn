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

package app.ouilearn.widget

import android.content.res.ColorStateList
import android.os.Build
import android.widget.RemoteViews
import androidx.annotation.ColorRes
import androidx.annotation.RequiresApi
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import app.ouilearn.R
import app.ouilearn.data.Settings
import app.ouilearn.ui.theme.colorScheme

/** A colour of the widget by day and by night: two values, or a resource for a colour of the wallpaper's. */
private class WidgetColour(val light: Color, val dark: Color, @param:ColorRes val wallpaper: Int)

/**
 * Gives the widget the colours the learner chose for the app: their palette or the wallpaper's, pure
 * black, and higher contrast. Light or dark still follows the phone, as the rest of the home screen
 * does, whatever the app itself is set to. Android 11 and older can't set a widget's colours for both,
 * so there it keeps the Classic ones of its layouts.
 */
internal fun RemoteViews.paint(settings: Settings) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) paintInLearnersColours(settings)
}

@RequiresApi(Build.VERSION_CODES.S)
private fun RemoteViews.paintInLearnersColours(settings: Settings) {
    val light = colorScheme(settings, dark = false, dynamic = null)
    val dark = colorScheme(settings, dark = true, dynamic = null)
    val background = WidgetColour(
        light.surface,
        if (settings.pureBlack) dark.surface else dark.surfaceContainerLow,
        if (settings.pureBlack) R.color.widget_wallpaper_background_black else R.color.widget_wallpaper_background,
    )
    val text = WidgetColour(light.onSurface, dark.onSurface, R.color.widget_wallpaper_text)
    val secondary = WidgetColour(
        light.onSurfaceVariant,
        dark.onSurfaceVariant,
        if (settings.highContrast) R.color.widget_wallpaper_text else R.color.widget_wallpaper_text_secondary,
    )
    val accent = WidgetColour(light.primary, dark.primary, R.color.widget_wallpaper_accent)
    val onAccent = WidgetColour(light.onPrimary, dark.onPrimary, R.color.widget_wallpaper_on_accent)
    val track = WidgetColour(light.surfaceContainerHighest, dark.surfaceContainerHighest, R.color.widget_wallpaper_track)

    fun tint(id: Int, method: String, colour: WidgetColour) {
        if (settings.dynamicColor) {
            setColorStateList(id, method, colour.wallpaper)
        } else {
            setColorStateList(id, method, ColorStateList.valueOf(colour.light.toArgb()), ColorStateList.valueOf(colour.dark.toArgb()))
        }
    }
    // A layout without one of these leaves it out.
    tint(android.R.id.background, "setBackgroundTintList", background)
    tint(R.id.widget_study, "setBackgroundTintList", accent)
    tint(R.id.widget_done_mark, "setImageTintList", accent)
    tint(R.id.widget_goal_bar, "setProgressTintList", accent)
    tint(R.id.widget_goal_bar, "setProgressBackgroundTintList", track)
    tint(R.id.widget_study, "setTextColor", onAccent)
    for (id in listOf(R.id.widget_count, R.id.widget_title)) tint(id, "setTextColor", accent)
    tint(R.id.widget_count_label, "setTextColor", text)
    for (id in listOf(R.id.widget_goal_text, R.id.widget_breakdown, R.id.widget_streak)) tint(id, "setTextColor", secondary)
}
