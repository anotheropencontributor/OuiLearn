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
    alias(libs.plugins.android.kotlin.multiplatform.library)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.serialization)
}

// The screens: every interface string (Compose Multiplatform resources, in all three languages),
// the theme, the components, the screens with their view models, and the navigation between them.
// It builds for Android and the desktop JVM, like :data, and has no Android in commonMain. What
// needs the device (speech, sounds, reminders, files, the interface language) is an interface in
// app.ouilearn.ui.platform that the app implements; small things (dynamic colours, haptics, date
// names) are expect functions. The iOS targets are set up only with -Pouilearn.ios=true, as in :core.
val iosTargets = providers.gradleProperty("ouilearn.ios").map(String::toBoolean).getOrElse(false)

kotlin {
    jvm {
        compilerOptions.jvmTarget = JvmTarget.JVM_17
    }
    android {
        namespace = "app.ouilearn.ui"
        compileSdk {
            version = release(libs.versions.androidCompileSdk.get().toInt()) {
                minorApiLevel = libs.versions.androidCompileSdkMinor.get().toInt()
            }
        }
        minSdk = libs.versions.androidMinSdk.get().toInt()
        compilerOptions.jvmTarget = JvmTarget.JVM_17
        // Compose Multiplatform packs the strings as Android assets, which this plugin leaves off by default.
        androidResources.enable = true
    }
    if (iosTargets) {
        iosArm64()
        iosSimulatorArm64()
    }

    sourceSets {
        all {
            languageSettings.optIn("kotlin.time.ExperimentalTime")
        }
        // The icons beyond material-icons-core that the app uses, copied by tools/copy_icons.py.
        commonMain.get().kotlin.srcDir("src/materialIcons/kotlin")
        commonMain.dependencies {
            api(project(":data"))
            api(libs.jb.compose.runtime)
            api(libs.jb.compose.foundation)
            api(libs.jb.compose.ui)
            api(libs.jb.compose.material3)
            api(libs.jb.compose.material.icons)
            api(libs.jb.compose.resources)
            api(libs.jb.lifecycle.viewmodel.compose)
            api(libs.jb.lifecycle.runtime.compose)
            api(libs.jb.navigation.compose)
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.serialization.json)
        }
        androidMain.dependencies {
            implementation(libs.androidx.activity.compose)
        }
        jvmMain.dependencies {
            implementation(libs.jb.navigationevent.compose)
        }
        if (iosTargets) {
            iosMain.dependencies {
                implementation(libs.jb.navigationevent.compose)
            }
        }
        // The view models run on the plain JVM in tests, on the same SQLite as the data tests.
        jvmTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.junit)
            implementation(libs.androidx.sqlite.bundled)
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}

compose.resources {
    packageOfResClass = "app.ouilearn.ui.res"
    publicResClass = true
    generateResClass = always
}
