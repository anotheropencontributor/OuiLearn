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

package app.ouilearn.ui.topics

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AcUnit
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Backpack
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocalMall
import androidx.compose.material.icons.outlined.MedicalServices
import androidx.compose.material.icons.outlined.Mood
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Park
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Signpost
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material.icons.outlined.SportsSoccer
import androidx.compose.material.icons.outlined.TheaterComedy
import androidx.compose.material.icons.outlined.WavingHand
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.ui.graphics.vector.ImageVector

/** The icon of the topic with this [id], or a plain one for a topic that has none here. */
internal fun topicIcon(id: String): ImageVector = when (id) {
    "people" -> Icons.Outlined.WavingHand
    "countries" -> Icons.Outlined.Public
    "places" -> Icons.Outlined.Place
    "everyday-quebec" -> Icons.Outlined.AcUnit
    "daily" -> Icons.Outlined.Bedtime
    "dates" -> Icons.Outlined.CalendarMonth
    "colours" -> Icons.Outlined.Palette
    "town" -> Icons.Outlined.Signpost
    "shopping" -> Icons.Outlined.LocalMall
    "weather" -> Icons.Outlined.CloudQueue
    "leisure" -> Icons.Outlined.SportsSoccer
    "work" -> Icons.Outlined.WorkOutline
    "health" -> Icons.Outlined.MedicalServices
    "travel" -> Icons.Outlined.Flight
    "food" -> Icons.Outlined.Restaurant
    "housing" -> Icons.Outlined.Home
    "money" -> Icons.Outlined.Payments
    "law" -> Icons.Outlined.Gavel
    "tech" -> Icons.Outlined.Computer
    "environment" -> Icons.Outlined.Park
    "animals" -> Icons.Outlined.Pets
    "politics" -> Icons.Outlined.AccountBalance
    "emotions" -> Icons.Outlined.Mood
    "education" -> Icons.Outlined.Backpack
    "slang" -> Icons.Outlined.RecordVoiceOver
    "texting" -> Icons.Outlined.Sms
    "news" -> Icons.Outlined.Newspaper
    "culture" -> Icons.Outlined.TheaterComedy
    else -> Icons.Outlined.Category
}
