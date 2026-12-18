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
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose.multiplatform)
}

// The iPhone and iPad app's Kotlin part: the shared screens (:ui) on the shared data (:data), with
// iOS's speech, sounds, files and backups, built into the OuiLearnKit framework that the Xcode
// project in this folder links. Only included with -Pouilearn.ios=true (settings.gradle.kts); see
// docs/IOS.md. The version is the Android app's, read from that build file, so they never differ.
val androidBuild = rootProject.file("app/build.gradle.kts").readText()
val appVersion = Regex("versionName = \"([^\"]+)\"").find(androidBuild)!!.groupValues[1]
val appVersionCode = Regex("versionCode = (\\d+)").find(androidBuild)!!.groupValues[1]

// The App Store takes only numbers, as macOS does: the version without any suffix, with the
// versionCode as the build number (1.0.0 is 1.0.0, build 22).
val storeVersion = appVersion.substringBefore('-')

kotlin {
    listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.framework {
            baseName = "OuiLearnKit"
            isStatic = true
            binaryOption("bundleId", "app.ouilearn.kit")
        }
    }

    sourceSets {
        all {
            languageSettings.optIn("kotlinx.cinterop.ExperimentalForeignApi")
            languageSettings.optIn("kotlinx.cinterop.BetaInteropApi")
            languageSettings.optIn("kotlin.time.ExperimentalTime")
            languageSettings.optIn("androidx.compose.ui.ExperimentalComposeUiApi")
        }
        iosMain.dependencies {
            implementation(project(":ui"))
            implementation(libs.androidx.sqlite.bundled)
            implementation(libs.kotlinx.coroutines.core)
        }
    }
}

/** The version for the Xcode project, which its build settings read from build/Version.xcconfig. */
val writeVersionConfig = tasks.register("writeVersionConfig") {
    val out = layout.buildDirectory.file("Version.xcconfig")
    val text = "MARKETING_VERSION = $storeVersion\nCURRENT_PROJECT_VERSION = $appVersionCode\nOUILEARN_VERSION_NAME = $appVersion\n"
    inputs.property("text", text)
    outputs.file(out)
    doLast { out.get().asFile.writeText(text) }
}

tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinNativeLink>().configureEach { dependsOn(writeVersionConfig) }
