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

package app.ouilearn.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import platform.UIKit.UINotificationFeedbackGenerator
import platform.UIKit.UINotificationFeedbackType
import platform.UIKit.UISelectionFeedbackGenerator

/** iOS's own feedback: success and error for answers, the selection tick for steps. */
private class IosHaptics : Haptics {
    private val notification = UINotificationFeedbackGenerator()
    private val selection = UISelectionFeedbackGenerator()

    init {
        // Prepared ahead, so the first answer's feedback comes without a delay.
        notification.prepare()
        selection.prepare()
    }

    override fun confirm() {
        notification.notificationOccurred(UINotificationFeedbackType.UINotificationFeedbackTypeSuccess)
        notification.prepare()
    }

    override fun reject() {
        notification.notificationOccurred(UINotificationFeedbackType.UINotificationFeedbackTypeError)
        notification.prepare()
    }

    override fun tick() {
        selection.selectionChanged()
        selection.prepare()
    }
}

private object NoHaptics : Haptics {
    override fun confirm() = Unit

    override fun reject() = Unit

    override fun tick() = Unit
}

@Composable
actual fun rememberHaptics(enabled: Boolean): Haptics = remember(enabled) { if (enabled) IosHaptics() else NoHaptics }
