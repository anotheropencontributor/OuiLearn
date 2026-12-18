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

import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.serialization)
}

// The logic every version of OuiLearn shares: scheduling, answer checking, decks, lessons and the
// backup format. Code in commonMain can't use Java or Android, so it can run on any platform.
// The JVM target covers Android and desktop (Linux, Windows and macOS). The iOS targets are set up
// only when the build asks for them with -Pouilearn.ios=true (the iOS app and its CI job do), so
// other builds, F-Droid's included, never download the Kotlin/Native toolchain. See docs/IOS.md.
val iosTargets = providers.gradleProperty("ouilearn.ios").map(String::toBoolean).getOrElse(false)

/** Where the iOS tests find the backups in src/jvmTest/resources, as a constant they compile in. */
val writeTestFolder = tasks.register("writeTestFolder") {
    val folder = layout.projectDirectory.dir("src/jvmTest/resources").asFile.absolutePath
    val out = layout.buildDirectory.dir("generated/testFolder")
    inputs.property("folder", folder)
    outputs.dir(out)
    doLast {
        val file = out.get().file("app/ouilearn/core/TestFolder.kt").asFile
        file.parentFile.mkdirs()
        file.writeText("package app.ouilearn.core\n\ninternal const val TEST_RESOURCES = \"$folder\"\n")
    }
}

kotlin {
    jvm {
        compilerOptions.jvmTarget = JvmTarget.JVM_17
    }
    if (iosTargets) {
        iosArm64()
        iosSimulatorArm64()
    }

    // BackupCodec is an expect class: each platform brings its own gzip and cryptography.
    compilerOptions.freeCompilerArgs.add("-Xexpect-actual-classes")

    sourceSets {
        commonMain.dependencies {
            implementation(libs.kotlinx.serialization.json)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
        if (iosTargets) {
            // The simulator can read the build machine's files, so the iOS tests read the backup
            // fixtures where they are in the repository.
            iosTest.configure { kotlin.srcDir(writeTestFolder) }
        }
    }
}

// The simulator's test report has no stack traces in CI's log otherwise.
tasks.withType<org.jetbrains.kotlin.gradle.targets.native.tasks.KotlinNativeTest>().configureEach {
    testLogging {
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
        showCauses = true
        showStackTraces = true
    }
}
