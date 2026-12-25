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

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.kotlin.multiplatform.library) apply false
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.compose.multiplatform) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.room) apply false
}

// Tests in every module read files where they are in the repository, not through Gradle: the decks,
// the list of known ids, the interface strings, the database schemas, and the examples in the docs.
// Named as inputs here, a change to one of them runs the tests again. Without that, a change to a deck alone left the
// tests' inputs as they were, and Gradle took their last result from its build cache.
subprojects {
    tasks.withType<Test>().configureEach {
        val root = rootProject.layout.projectDirectory
        inputs.dir(root.dir("app/src/main/assets")).withPropertyName("bundledAssets").withPathSensitivity(PathSensitivity.RELATIVE)
        inputs.file(root.file("tools/known_ids.txt")).withPropertyName("knownIds").withPathSensitivity(PathSensitivity.RELATIVE)
        inputs.dir(root.dir("ui/src/commonMain/composeResources")).withPropertyName("interfaceStrings").withPathSensitivity(PathSensitivity.RELATIVE)
        inputs.files(root.file("docs/COURSE-ROUTINES.md"), root.file("docs/TEXTS.md")).withPropertyName("docsExamples").withPathSensitivity(PathSensitivity.RELATIVE)
        inputs.dir(root.dir("data/schemas")).withPropertyName("databaseSchemas").withPathSensitivity(PathSensitivity.RELATIVE)
    }
}
