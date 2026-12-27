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
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
}

// The data layer every version of OuiLearn shares: the database (Room), settings (DataStore) and the
// repositories and progress stores built on them. It uses :core for the rules and leaves out
// anything that needs Android's Context, such as where the files are kept; the app passes those in.
// The JVM target runs the database tests on the build machine and serves the desktop app. The iOS
// targets are set up only with -Pouilearn.ios=true, as in :core.
val iosTargets = providers.gradleProperty("ouilearn.ios").map(String::toBoolean).getOrElse(false)

/** Where the iOS tests find the app's decks, as a constant they compile in: the simulator reads the build machine's files. */
val writeTestFolder = tasks.register("writeTestFolder") {
    val folder = rootProject.layout.projectDirectory.dir("app/src/main/assets").asFile.absolutePath
    val out = layout.buildDirectory.dir("generated/testFolder")
    inputs.property("folder", folder)
    outputs.dir(out)
    doLast {
        val file = out.get().file("app/ouilearn/data/TestFolder.kt").asFile
        file.parentFile.mkdirs()
        file.writeText("package app.ouilearn.data\n\ninternal const val TEST_ASSETS = \"$folder\"\n")
    }
}

kotlin {
    jvm {
        compilerOptions.jvmTarget = JvmTarget.JVM_17
    }
    android {
        namespace = "app.ouilearn.data"
        compileSdk {
            version = release(libs.versions.androidCompileSdk.get().toInt()) {
                minorApiLevel = libs.versions.androidCompileSdkMinor.get().toInt()
            }
        }
        minSdk = libs.versions.androidMinSdk.get().toInt()
        compilerOptions.jvmTarget = JvmTarget.JVM_17
    }
    if (iosTargets) {
        iosArm64()
        iosSimulatorArm64()
    }

    // Room generates an `actual object` for OuiDatabaseConstructor on each target.
    compilerOptions.freeCompilerArgs.add("-Xexpect-actual-classes")

    // What Android and the desktop do the same way with Java's own classes is in javaMain, between them and commonMain.
    applyDefaultHierarchyTemplate()

    sourceSets {
        all {
            languageSettings.optIn("kotlin.concurrent.atomics.ExperimentalAtomicApi")
        }
        val javaMain = create("javaMain") { dependsOn(commonMain.get()) }
        jvmMain { dependsOn(javaMain) }
        androidMain { dependsOn(javaMain) }
        commonMain.dependencies {
            api(project(":core"))
            api(libs.androidx.room.runtime)
            api(libs.androidx.datastore.preferences.core)
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.serialization.json)
            api(libs.kotlinx.datetime)
        }
        jvmTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.junit)
            implementation(libs.androidx.sqlite.bundled)
        }
        if (iosTargets) {
            iosTest.configure { kotlin.srcDir(writeTestFolder) }
            iosTest.dependencies {
                implementation(kotlin("test"))
                implementation(libs.androidx.sqlite.bundled)
            }
        }
    }
}

room {
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    add("kspAndroid", libs.androidx.room.compiler)
    add("kspJvm", libs.androidx.room.compiler)
    if (iosTargets) {
        add("kspIosArm64", libs.androidx.room.compiler)
        add("kspIosSimulatorArm64", libs.androidx.room.compiler)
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
