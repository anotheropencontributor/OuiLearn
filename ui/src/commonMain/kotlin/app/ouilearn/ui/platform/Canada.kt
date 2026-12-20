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

private val CANADIAN_TIME_ZONES = setOf(
    "America/Atikokan", "America/Blanc-Sablon", "America/Cambridge_Bay", "America/Creston",
    "America/Dawson", "America/Dawson_Creek", "America/Edmonton", "America/Fort_Nelson",
    "America/Glace_Bay", "America/Goose_Bay", "America/Halifax", "America/Inuvik",
    "America/Iqaluit", "America/Moncton", "America/Montreal", "America/Nipigon",
    "America/Pangnirtung", "America/Rainy_River", "America/Rankin_Inlet", "America/Regina",
    "America/Resolute", "America/St_Johns", "America/Swift_Current", "America/Thunder_Bay",
    "America/Toronto", "America/Vancouver", "America/Whitehorse", "America/Winnipeg",
    "America/Yellowknife",
)

/** True for a time zone that is in Canada, by its ID ("America/Toronto", "Canada/Eastern"). */
fun isCanadianTimeZone(id: String): Boolean = id.startsWith("Canada/") || id in CANADIAN_TIME_ZONES
