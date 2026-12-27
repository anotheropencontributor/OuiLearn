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

import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.ui.unit.dp
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker
import app.ouilearn.ui.components.Fold
import app.ouilearn.ui.components.HALF_OPEN_MS
import app.ouilearn.ui.components.Hinge
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.transformLatest

/**
 * The phone's hinge as [activity]'s window sees it. The outer screen of a phone that folds has no fold,
 * only the sensor.
 *
 * On Android 12L nobody may ask: its own code measures the fold again at each change of size, and closes
 * the app when the phone is shut and the window no longer reaches the fold. Android 13 looks first.
 */
internal fun hinge(activity: Activity): Flow<Hinge> {
    if (Build.VERSION.SDK_INT == Build.VERSION_CODES.S_V2) return flowOf(Hinge(folds = false))
    var folds = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && activity.packageManager.hasSystemFeature(PackageManager.FEATURE_SENSOR_HINGE_ANGLE)
    return WindowInfoTracker.getOrCreate(activity).windowLayoutInfo(activity).map { info ->
        val features = info.displayFeatures.filterIsInstance<FoldingFeature>()
        if (features.isNotEmpty()) folds = true
        Hinge(folds, features.firstOrNull { it.state == FoldingFeature.State.HALF_OPENED }?.fold(activity.resources.displayMetrics.density))
    }.steady()
}

private fun FoldingFeature.fold(density: Float): Fold {
    val across = orientation == FoldingFeature.Orientation.HORIZONTAL
    return Fold(across, ((if (across) bounds.exactCenterY() else bounds.exactCenterX()) / density).dp)
}

/** A fold shows once it has lasted [HALF_OPEN_MS], and at once where the app opens on it. Its end shows at once too. */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun Flow<Hinge>.steady(): Flow<Hinge> = flow {
    var shown: Hinge? = null
    emitAll(
        distinctUntilChanged().transformLatest { hinge ->
            if (shown?.fold == null && shown != null && hinge.fold != null) delay(HALF_OPEN_MS)
            shown = hinge
            emit(hinge)
        },
    )
}
