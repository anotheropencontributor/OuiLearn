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

package app.ouilearn.desktop

import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals

class OldLibrariesTest {
    private val hour = 3_600_000L
    private val now = System.currentTimeMillis()

    private fun left(os: String): List<String> {
        val folder = Files.createTempDirectory("ouilearn").toFile()
        fun file(name: String, age: Long) = File(folder, name).apply { writeText("x") }.setLastModified(now - age)
        file("androidx_sqliteJni123.tmp", 48 * hour)
        file("androidx_sqliteJni456.tmp", hour / 2)
        file("androidx_sqliteJni789.dll", 48 * hour)
        file("another.tmp", 48 * hour)
        deleteOldLibraries(folder, os, now)
        return folder.list().orEmpty().sorted().also { folder.deleteRecursively() }
    }

    @Test
    fun windowsLosesTheCopiesOfEarlierStartsAndNothingElse() =
        assertEquals(listOf("androidx_sqliteJni456.tmp", "androidx_sqliteJni789.dll", "another.tmp"), left("Windows 11"))

    @Test
    fun otherSystemsDeleteTheirOwn() = assertEquals(4, left("Linux").size)
}
