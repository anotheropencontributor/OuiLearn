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

import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.db.writeTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext

/**
 * Before 2.1.0 no word came from a list, and every one the learner asked for had the priority that a
 * list's words have now ([app.ouilearn.data.db.LISTED]). They get the higher one, so that a list
 * pasted after the update doesn't come in among them. The other directions of words already started, which
 * moving up a level puts first, keep the lower one: there can be hundreds, and nobody asked for them.
 *
 * It runs once. That it is done is saved with the cards, in one transaction, and in backups, so the
 * words of a list are never raised with them. A backup from before 2.1.0 brings the old priority back,
 * and then it runs on those.
 */
class EarlierAsks(private val db: OuiDatabase, private val progress: Progress) {
    suspend fun run(): Unit = withContext(Dispatchers.IO) {
        if (progress.activity.asksRaised()) return@withContext
        progress.replacing {
            db.writeTransaction {
                db.cards().raiseListed()
                progress.activity.markAsksRaised()
            }
        }
    }
}
