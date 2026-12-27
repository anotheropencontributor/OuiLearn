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

/**
 * The most lines a field with an outline grows to before it scrolls in itself. Compose can't lay out
 * one taller than 262,142 pixels and would close the app, which a long paste comes to on a sharp screen.
 */
internal const val MOST_LINES = 500
