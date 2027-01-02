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

import com.android.build.gradle.internal.tasks.CompileArtProfileTask
import com.android.tools.profgen.ArtProfile
import com.android.tools.profgen.ArtProfileSerializer
import com.android.tools.profgen.MetadataVersion
import com.android.tools.profgen.save
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

val signingProps = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.inputStream().use(::load)
}

fun signingValue(key: String): String? = signingProps.getProperty(key) ?: System.getenv("OUILEARN_${key.uppercase()}")

android {
    namespace = "app.ouilearn"
    compileSdk {
        version = release(libs.versions.androidCompileSdk.get().toInt()) {
            minorApiLevel = libs.versions.androidCompileSdkMinor.get().toInt()
        }
    }

    defaultConfig {
        applicationId = "io.github.anotheropencontributor.ouilearn"
        minSdk = libs.versions.androidMinSdk.get().toInt()
        targetSdk = libs.versions.androidTargetSdk.get().toInt()
        versionCode = 35
        versionName = "2.4.0"
        // A beta installs beside the normal app, under a name of its own, so that it can never open
        // or replace the progress there. DataFolder does the same for the desktop.
        val beta = "-beta" in versionName.orEmpty()
        if (beta) applicationIdSuffix = ".beta"
        manifestPlaceholders["appName"] = if (beta) "OuiLearn beta" else "@string/app_name"
    }

    signingConfigs {
        val storeFile = signingValue("store_file")
        if (storeFile != null) {
            create("release") {
                this.storeFile = rootProject.file(storeFile)
                storePassword = signingValue("store_password")
                keyAlias = signingValue("key_alias")
                keyPassword = signingValue("key_password")
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release")
            vcsInfo.include = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    androidResources {
        // The libraries bring their own strings in about 90 languages; only the app's own are kept.
        // Each region has to be named, since "fr" alone leaves out fr-rCA.
        localeFilters += listOf("en", "en-rCA", "en-rUS", "fr", "fr-rCA")
    }

    // Google Play would send a phone only the words of its own languages. For someone who picks French in the app
    // on an English phone, the widget, the reminders, and the shortcuts would stay in English. The APK has them all.
    bundle {
        language {
            enableSplit = false
        }
    }

    dependenciesInfo {
        // Only Google can read the list in an APK, and F-Droid takes no APK with one. In the bundle it lets
        // Google Play warn about a library version with a known fault.
        includeInApk = false
        includeInBundle = true
    }

    packaging {
        // The .kotlin_builtins files are only read by kotlin-reflect, which the app doesn't use.
        resources.excludes += setOf("META-INF/*.version", "DebugProbesKt.bin", "kotlin-tooling-metadata.json", "kotlin/**.kotlin_builtins")
        // Two libraries bring small native files (libandroidx.graphics.path.so, libdatastore_shared_counter.so).
        // Gradle strips them only when an Android NDK happens to be installed, so builds with and without
        // one would differ. Packaging them as they are keeps the APK the same everywhere, F-Droid included.
        jniLibs.keepDebugSymbols += "**/*.so"
    }

    testOptions {
        // The layout check renders real screens, so tests need the app's resources and assets.
        unitTests.isIncludeAndroidResources = true
        // A failing test prints its message in the CI log, which is the only place it runs.
        unitTests.all { test ->
            // What a test has drawn stays in memory for long, much of it outside the heap, so a new JVM takes over
            // before it fills the machine: CI runs these tests beside the desktop's, lint, and the release build.
            // The layout check's nine runs are one class and stay together.
            test.maxHeapSize = "2g"
            test.forkEvery = 8
            test.testLogging {
                events("failed")
                exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
            }
        }
    }

    lint {
        // A string Android shows (widget, shortcuts, notifications) without its French version fails
        // the build. The shared strings have the same check in tools/check_repo.py.
        error += "MissingTranslation"
        // Lint looks at the app's own code. Test code has its own checks (the tests themselves),
        // and skipping it saves the separate analysis passes for the test sources.
        ignoreTestSources = true
    }
}

dependencies {
    implementation(project(":core"))
    implementation(project(":data"))
    implementation(project(":ui"))

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.work.runtime)
    implementation(libs.androidx.window)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.androidx.window.testing)
    testImplementation(libs.robolectric)
    testImplementation(libs.kotlinx.coroutines.core)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    testImplementation(libs.androidx.work.testing)
}

/**
 * The compiled baseline profile once more, where newer Android versions look for it as they install an
 * app (assets/art-profile), in the only format they read there. Android then compiles the app's code
 * before its first start. Without this, an app from outside Google Play waits for a night on the charger.
 */
@CacheableTask
abstract class InstallProfile : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val profile: RegularFileProperty

    /** What the older format of [profile] leaves out. */
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val metadata: RegularFileProperty

    @get:OutputDirectory
    abstract val assets: DirectoryProperty

    @TaskAction
    fun write() {
        val whole = checkNotNull(ArtProfile(profile.get().asFile)).addMetadata(checkNotNull(ArtProfile(metadata.get().asFile)), MetadataVersion.V_002)
        whole.save(assets.file("art-profile/baseline.prof").get().asFile.apply { parentFile.mkdirs() }, ArtProfileSerializer.V0_1_5_S)
    }
}

androidComponents.onVariants(androidComponents.selector().withBuildType("release")) { variant ->
    val installProfile = tasks.register<InstallProfile>("installProfileRelease") {
        val compiled = tasks.named<CompileArtProfileTask>("compileReleaseArtProfile")
        profile = compiled.flatMap { it.binaryArtProfile }
        metadata = compiled.flatMap { it.binaryArtProfileMetadata }
    }
    variant.sources.assets?.addGeneratedSourceDirectory(installProfile) { it.assets }
}

// The keep rule in proguard-rules.pro that makes release builds reproducible names an internal
// kotlinx.coroutines method. R8 says nothing when a rule matches nothing, so an update that renamed
// that method would bring back builds that differ from run to run without any error. R8 lists what
// the rules kept in seeds.txt, and the release build fails if the method isn't among them.
tasks.matching { it.name == "minifyReleaseWithR8" }.configureEach {
    val seeds = layout.buildDirectory.file("outputs/mapping/release/seeds.txt")
    doLast {
        val kept = seeds.get().asFile.useLines { lines ->
            lines.any { it.startsWith("kotlinx.coroutines.flow.FlowKt__LimitKt: ") && "emitAbort" in it }
        }
        check(kept) {
            "The keep rule for kotlinx.coroutines' FlowKt__LimitKt.emitAbort in app/proguard-rules.pro matched " +
                "nothing. Find the method R8 now optimises differently from run to run and keep that instead, " +
                "as MAINTAINING.md (F-Droid) describes."
        }
    }
}
