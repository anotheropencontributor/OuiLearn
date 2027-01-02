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

import org.apache.tools.ant.filters.ReplaceTokens
import org.gradle.api.artifacts.component.ModuleComponentIdentifier
import org.gradle.kotlin.dsl.support.serviceOf
import org.gradle.process.ExecOperations
import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.compose.desktop.application.tasks.AbstractJLinkTask
import org.jetbrains.compose.desktop.application.tasks.AbstractJPackageTask
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.net.URI
import java.nio.file.FileSystems
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.StandardCopyOption
import javax.inject.Inject

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose.multiplatform)
}

// The desktop app for Linux, Windows and macOS: the shared screens (:ui) on the shared data (:data),
// with the window, menu bar, tray, speech, sounds and files of each system. Its version is the
// Android app's, read from that build file, so the two never differ.
val androidBuild = rootProject.file("app/build.gradle.kts").readText()
val appVersion = Regex("versionName = \"([^\"]+)\"").find(androidBuild)!!.groupValues[1]
val appVersionCode = Regex("versionCode = (\\d+)").find(androidBuild)!!.groupValues[1]

// The Windows installer takes only numbers, and an update must count as newer: the release
// candidates of 1.0.0 installed as 0.9.N (1.0.0-rc.18 was 0.9.18), so 1.0.0 and every version after
// it, which install as their own number, replace them. A beta of X.0.0 takes 99 of the major version
// before: 2.0.0-beta.1 installs as 1.99.1, above every 1.x and below 2.0.0.
val installerVersion = Regex("""1\.0\.0-rc\.(\d+)""").matchEntire(appVersion)?.let { "0.9.${it.groupValues[1]}" }
    ?: Regex("""(\d+)\.0\.0-beta\.(\d+)""").matchEntire(appVersion)?.let { "${it.groupValues[1].toInt() - 1}.99.${it.groupValues[2]}" }
    ?: appVersion.substringBefore('-').also {
        if (it != appVersion) logger.warn("Prerelease $appVersion installs as $it on Windows, the same as the release.")
    }

// macOS refuses a version starting with 0, and a Mac app is replaced by dragging, which compares no
// versions. So a Mac shows the version without any suffix and the Android versionCode as the build:
// 1.0.0 is 1.0.0 (22), as 1.0.0-rc.18 was 1.0.0 (21).
val macVersion = appVersion.substringBefore('-')

// The Microsoft Store takes a version of four numbers, the first not 0 and the last left at 0 for the
// Store, and each upload must be higher than the one before. So the Store package carries the
// versionCode in the third number: 1.0.0 (versionCode 22) is 1.0.22.0.
val msixVersion = appVersion.substringBefore('-').split('.').let { (major, minor) -> "$major.$minor.$appVersionCode.0" }

// The package identity the Store gives OuiLearn, from Partner Center (Product management, Product
// identity). The Store only takes a package whose identity matches its own.
val msixIdentity = mapOf(
    "NAME" to "OuiLearn.OuiLearn",
    "PUBLISHER" to "CN=ECC159B5-C719-45A2-9DA5-DD13001EB09A",
    "PUBLISHER_DISPLAY_NAME" to "OuiLearn",
)

// The parts of Java the packages bundle, instead of the whole runtime. jdeps finds most of them
// (./gradlew :desktop:suggestRuntimeModules lists those beyond java.base and java.desktop). The
// rest are only reached at run time: French dates and weeks (jdk.localedata), the text encodings
// other systems' commands use (jdk.charsets) and the bridge screen readers use on Windows
// (jdk.accessibility). `runtimeTest` runs the desktop tests on a runtime made from this list.
val runtimeModules = listOf(
    "java.base", "java.desktop", "java.instrument", "java.logging", "jdk.net", "jdk.security.auth", "jdk.unsupported",
    "jdk.localedata", "jdk.charsets", "jdk.accessibility",
)

// jdk.localedata holds the date and number formats of every language Java knows, 29 MB of the runtime.
// The app formats dates in English and French only, so the packages keep just those (any region of
// either), and the runtime the tests run on is cut the same way.
val runtimeLocales = "--include-locales=en,fr"

tasks.withType<AbstractJLinkTask>().configureEach {
    freeArgs.add(runtimeLocales)
}

kotlin {
    jvm {
        compilerOptions.jvmTarget = JvmTarget.JVM_17
    }

    sourceSets {
        jvmMain {
            // The same decks and sounds the Android app ships, from where it keeps them.
            resources.srcDir("../app/src/main/assets")
            resources.srcDir("../app/src/main/res/raw")
            dependencies {
                implementation(project(":ui"))
                implementation(libs.androidx.sqlite.bundled)
                implementation(libs.kotlinx.coroutines.swing)
                implementation(libs.kotlinx.serialization.json)
                implementation(libs.dbus.java.core)
                implementation(libs.dbus.java.transport.unixsocket)
            }
        }
        jvmTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.junit)
            implementation(libs.jb.compose.ui.test.junit4)
            implementation(libs.jb.navigationevent.compose)
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}

// Built on a Mac, the app reads a trackpad's pinch through Java's Mac gesture listeners, which only
// the Mac's Java has and doesn't export (MacGestures.kt). Other systems' Java warns at an export
// of a package it doesn't have, so only a Mac build asks for it. The tests also call the method
// that macOS calls for a pinch, which isn't public, so they open the package.
val mac = System.getProperty("os.name").startsWith("Mac")
val windows = System.getProperty("os.name").startsWith("Windows")
val macGestures = if (mac) listOf("--add-exports=java.desktop/com.apple.eawt.event=ALL-UNNAMED") else emptyList()
val macGestureTests = if (mac) listOf("--add-opens=java.desktop/com.apple.eawt.event=ALL-UNNAMED") else emptyList()

// On Linux the app reaches into Java's windows to have them open in the colour of the pages (LinuxCanvas).
val linuxCanvas = if (System.getProperty("os.name").startsWith("Linux")) {
    listOf("--add-opens=java.desktop/sun.awt.X11=ALL-UNNAMED", "--add-exports=java.desktop/sun.awt=ALL-UNNAMED")
} else {
    emptyList()
}

// SQLite's library as a file of the app, for the system that the packages are built on. The driver has one
// for each system in its .jar and would unpack it into the temporary folder at every start (SqliteLibrary).
val sqliteSystem = when {
    mac -> "osx"
    windows -> "windows"
    else -> "linux"
}
val arm = System.getProperty("os.arch") == "aarch64"
val sqliteFolder = layout.buildDirectory.dir("app-resources/${if (mac) "macos" else sqliteSystem}-${if (arm) "arm64" else "x64"}/sqlite")
val sqliteLibrary = tasks.register<Sync>("sqliteLibrary") {
    val driver = configurations.named("jvmRuntimeClasspath").map { classpath ->
        classpath.incoming.artifactView { componentFilter { it is ModuleComponentIdentifier && it.module == "sqlite-bundled-jvm" } }.files
    }
    val archives = serviceOf<ArchiveOperations>()
    from(driver.map { files -> files.map(archives::zipTree) }) {
        include("natives/${sqliteSystem}_${if (arm) "arm64" else "x64"}/*")
        eachFile { path = name }
        includeEmptyDirs = false
    }
    val folder = sqliteFolder
    into(folder)
    val library = System.mapLibraryName("sqliteJni")
    doLast { check(folder.get().file(library).asFile.isFile) { "The SQLite driver's .jar has no $library for this system where it used to be." } }
}

// The app's screens, decks and database in one test JVM, as in the ui module's tests. An app that a
// test has closed stays in memory, so a new JVM takes over before they fill it.
val testHeap = "2g"
val testClassesPerJvm = 5

/** The test classes of these [folders], in the groups of [perJvm] that one Java runs, of the [part] asked for: "1/2" is the first of two. */
class TestPart(private val folders: FileCollection, private val perJvm: Int, val part: String) : Spec<FileTreeElement> {
    fun groups(): List<List<String>> {
        val tests = folders.files.flatMap { dir ->
            dir.walk().filter { it.name.endsWith("Test.class") && '$' !in it.name }
                .map { it.relativeTo(dir).path.removeSuffix(".class").replace(File.separatorChar, '.') }
        }.sorted()
        if (tests.isEmpty()) throw GradleException("No desktop tests found.")
        val (number, parts) = Regex("([1-9][0-9]?)/([1-9][0-9]?)").matchEntire(part)?.destructured
            ?.let { (number, parts) -> number.toInt() to parts.toInt() }
            ?.takeIf { (number, parts) -> number <= parts }
            ?: throw GradleException("ouilearn.testPart is $part, not a part such as 1/2.")
        // Tests of one screen are neighbours and often slow together, so the parts take turns.
        val groups = tests.chunked(perJvm).filterIndexed { index, _ -> index % parts == number - 1 }
        if (groups.isEmpty()) throw GradleException("No desktop tests in part $part.")
        return groups
    }

    /** Left out of the configuration cache, which is written before the tests are compiled. */
    @Transient
    private var classes: Set<String>? = null

    override fun isSatisfiedBy(file: FileTreeElement): Boolean {
        if (file.isDirectory) return true
        val mine = classes ?: groups().flatten().toSet().also { classes = it }
        return file.path.removeSuffix(".class").substringBefore('$').replace('/', '.') in mine
    }
}

tasks.withType<Test>().configureEach {
    maxHeapSize = testHeap
    forkEvery = testClassesPerJvm.toLong()
    // Each JVM needs its heap, so there is only one unless the machine has nothing else to do, as in CI.
    maxParallelForks = providers.gradleProperty("ouilearn.desktopTestForks").map { it.toInt() }.getOrElse(1)
    jvmArgs(macGestureTests)
    dependsOn(sqliteLibrary)
    providers.gradleProperty("ouilearn.testPart").orNull?.let { part ->
        inputs.property("part", part)
        include(TestPart(testClassesDirs, testClassesPerJvm, part))
    }
    systemProperty("ouilearn.test.sqlite", sqliteFolder.get().asFile.path)
    systemProperty("ouilearn.test.version", appVersion)
    systemProperty("ouilearn.test.installerVersion", installerVersion)
    // CI's log is the only place a failure can be read, so it gets the whole cause chain.
    testLogging {
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
        showCauses = true
        showStackTraces = true
    }
}

val runtimeImage = layout.buildDirectory.dir("runtime-test/image")
val runtimeTestImage = tasks.register<Exec>("runtimeTestImage") {
    description = "Links a Java runtime with only the modules the desktop packages bundle."
    val jlink = File(System.getProperty("java.home"), if (windows) "bin/jlink.exe" else "bin/jlink").path
    val output = runtimeImage.get().asFile
    inputs.property("modules", runtimeModules)
    outputs.dir(output)
    doFirst { output.deleteRecursively() }
    inputs.property("locales", runtimeLocales)
    commandLine(jlink, "--add-modules", runtimeModules.joinToString(","), runtimeLocales, "--no-header-files", "--no-man-pages", "--output", output.path)
}

// JUnit run straight on that runtime: a Test task checks its java exists while the build is planned,
// before runtimeTestImage has made it.
tasks.register<RuntimeTest>("runtimeTest") {
    description = "Runs the desktop tests on the Java runtime the packages bundle, so a module left out fails here."
    group = "verification"
    val jvmTest = tasks.named<Test>("jvmTest").get()
    dependsOn(runtimeTestImage, sqliteLibrary)
    java = runtimeImage.get().file(if (windows) "bin/java.exe" else "bin/java").asFile.path
    options = listOf("-Xmx$testHeap", "-Douilearn.test.sqlite=${sqliteFolder.get().asFile.path}") + macGestureTests
    classesPerJvm = testClassesPerJvm
    part = providers.gradleProperty("ouilearn.testPart").orElse("1/1")
    classpath.from(jvmTest.classpath)
    classes.from(jvmTest.testClassesDirs)
}

@DisableCachingByDefault(because = "It only runs tests")
abstract class RuntimeTest : DefaultTask() {
    @get:Input abstract val java: Property<String>
    @get:Input abstract val options: ListProperty<String>
    @get:Input abstract val classesPerJvm: Property<Int>
    @get:Input abstract val part: Property<String>
    @get:Classpath abstract val classpath: ConfigurableFileCollection
    @get:InputFiles @get:PathSensitive(PathSensitivity.RELATIVE) abstract val classes: ConfigurableFileCollection
    @get:Inject abstract val execOperations: ExecOperations

    @TaskAction
    fun run() {
        val groups = TestPart(classes, classesPerJvm.get(), part.get()).groups()
        logger.lifecycle("Part ${part.get()}: ${groups.sumOf { it.size }} test classes.")
        // Every group of the part runs, so one log shows all its failures.
        val failed = groups.filter { group ->
            execOperations.exec {
                executable = java.get()
                args(options.get() + listOf("-cp", classpath.asPath, "org.junit.runner.JUnitCore") + group)
                isIgnoreExitValue = true
            }.exitValue != 0
        }
        if (failed.isNotEmpty()) {
            throw GradleException("Desktop tests failed on the bundled runtime, in: ${failed.joinToString("; ") { it.joinToString() }}")
        }
    }
}

// The GNU GPL and the third-party notices go into every package, in the app folder's resources.
val licenceFiles = tasks.register<Sync>("licenceFiles") {
    from(rootProject.file("LICENSE"), rootProject.file("NOTICE.md"))
    into(layout.buildDirectory.dir("app-resources/common"))
}

// The French voice of the Linux packages, once packaging/french-voice/build.sh has made it in
// build/french-voice. Without it the app builds all the same, and reads with the computer's voices.
val frenchVoice = tasks.register<Sync>("frenchVoice") {
    from(layout.buildDirectory.dir("french-voice"))
    into(layout.buildDirectory.dir("app-resources/linux-x64/french-voice"))
}

// The library through which Skiko finds the rate of a Linux screen (ScreenRate.kt). It has the name that
// Skiko asks for, and needs the system's libXrandr.so.2. That one's own name is enough to link to it, so
// the computer that builds this needs no copy.
val screenRate = tasks.register<ScreenRateLibrary>("screenRate") {
    description = "Links the library that tells Skiko the rate of a Linux screen."
    source = layout.projectDirectory.file("packaging/screen-rate/screen-rate.c")
    folder = layout.buildDirectory.dir("app-resources/linux")
    enabled = System.getProperty("os.name").startsWith("Linux")
}

@DisableCachingByDefault(because = "It takes a moment")
abstract class ScreenRateLibrary : DefaultTask() {
    @get:InputFile @get:PathSensitive(PathSensitivity.NONE) abstract val source: RegularFileProperty
    @get:OutputDirectory abstract val folder: DirectoryProperty
    @get:Inject abstract val execOperations: ExecOperations

    @TaskAction
    fun link() {
        fun link(library: File, vararg from: String) = execOperations.exec {
            commandLine(listOf("cc", "-shared", "-fPIC", "-O2", "-s", "-Wl,-soname,${library.name}", "-Wl,--no-as-needed", "-o", library.path) + from)
        }
        val nothing = File(temporaryDir, "nothing.c").apply { writeText("") }
        val system = File(temporaryDir, "libXrandr.so.2")
        link(system, "-nostdlib", nothing.path)
        link(folder.file("libXrandr.so").get().asFile, source.get().asFile.path, system.path)
    }
}
tasks.matching { it.name == "prepareAppResources" }.configureEach { dependsOn(licenceFiles, frenchVoice, screenRate, sqliteLibrary) }
// The Compose plugin doesn't look at these files again once it has made the app folder.
tasks.withType<AbstractJPackageTask>().configureEach { inputs.files(licenceFiles, frenchVoice, screenRate, sqliteLibrary) }
// It also copies them without the permission to run, which the program that reads needs.
tasks.withType<AbstractJPackageTask>().matching { it.targetFormat == TargetFormat.AppImage }.configureEach {
    val made = destinationDir
    doLast {
        made.get().asFile.walk().filter { it.name == "ouilearn-french-voice" }.forEach {
            check(it.setExecutable(true, false)) { "$it can't be made a program." }
        }
    }
}

// About and a bug report name the package a copy came in, which its launcher says as `ouilearn.package`
// (InstalledFrom in ui). The app folder is the same for every package of a system, so the .deb, the .rpm,
// and the .msi are each made from a copy of it with their own mark, and the Store's and the portable copy,
// and the Flatpak, are marked where they are made. The app folder itself says nothing.
//
// The copies for the .deb and the .rpm also get the class archive, once packaging/class-archive.sh has made
// it in build/class-archive. Without it they start all the same, only slower.
val classArchive = layout.buildDirectory.file("class-archive/classes.jsa")
val markedApps = listOf(TargetFormat.Deb, TargetFormat.Rpm, TargetFormat.Msi).associateWith { format ->
    val name = format.name.lowercase()
    tasks.register<MarkedApp>("${name}App") {
        description = "Copies the app folder for the .$name, with a launcher that names the package."
        enabled = format.isCompatibleWithCurrentOS
        dependsOn("createDistributable")
        app = layout.buildDirectory.dir("compose/binaries/main/app")
        mark = name
        if (format != TargetFormat.Msi) archive.from(classArchive)
        output = layout.buildDirectory.dir("marked-app/$name")
    }
}
// The Compose plugin sets these up once this file is read, and would undo what is set before.
afterEvaluate {
    markedApps.forEach { (format, marked) ->
        tasks.named<AbstractJPackageTask>("package${format.name}") { appImage.set(marked.flatMap { it.output }) }
    }
    // A changed launcher would break the signature of a Mac's app folder. Only the .dmg is made from that
    // one, so it has the mark from the start.
    if (mac) {
        tasks.named<AbstractJPackageTask>("createDistributableImpl") {
            val option = "-Douilearn.package=dmg"
            launcherJvmArgs.add(option)
            val made = destinationDir
            doLast {
                val settings = made.get().asFile.walk().single { it.name == "OuiLearn.cfg" }
                check(option in settings.readText()) { "$settings doesn't name the package." }
            }
        }
    }
}

@DisableCachingByDefault(because = "It only copies files")
abstract class MarkedApp : DefaultTask() {
    @get:InputDirectory @get:PathSensitive(PathSensitivity.RELATIVE) abstract val app: DirectoryProperty
    @get:Input abstract val mark: Property<String>
    @get:InputFiles @get:PathSensitive(PathSensitivity.NAME_ONLY) abstract val archive: ConfigurableFileCollection
    @get:OutputDirectory abstract val output: DirectoryProperty
    @get:Inject abstract val files: FileSystemOperations

    @TaskAction
    fun run() {
        val from = app.get().asFile.toPath()
        val to = output.get().asFile.toPath()
        files.delete { delete(to) }
        // Not Gradle's copy, which gives the files new dates and turns links into files.
        Files.walk(from).use { paths ->
            paths.forEach { Files.copy(it, to.resolve(from.relativize(it)), StandardCopyOption.COPY_ATTRIBUTES, LinkOption.NOFOLLOW_LINKS) }
        }
        val settings = to.toFile().walk().single { it.name == "OuiLearn.cfg" }
        val heading = "[JavaOptions]"
        val text = settings.readText()
        check(text.split(heading).size == 2) { "The launcher settings have no $heading to name the package under." }
        val options = mutableListOf("-Douilearn.package=${mark.get()}")
        archive.files.singleOrNull { it.exists() }?.let {
            it.copyTo(File(settings.parentFile, it.name))
            // Java checks the sums in the archive first, because it would crash on a damaged one. It starts
            // without an archive that is damaged, missing, or made for another build.
            options += listOf("-XX:SharedArchiveFile=\$APPDIR/${it.name}", "-XX:+VerifySharedSpaces")
        }
        settings.writeText(text.replace(heading, (listOf(heading) + options.map { "java-options=$it" }).joinToString(System.lineSeparator())))
    }
}

// What jpackage takes in place of its own templates for the .deb and the .rpm, in one folder. The
// templates are read from the JDK Gradle runs on, which is the one that packages them, and the build
// stops if they no longer have the lines this changes.
//
// The menu entry is the Flatpak's, with its French, its search words, and the name of the window, by
// which a dock knows that the window belongs to it. jpackage fills in the words for Exec and Icon.
//
// Both packages recommend PulseAudio's library, which the French voice plays through, another voice for
// when that one can't be used, and GTK 3, which shows the desktop's own dialogs for files. They run
// without any of these.
//
// Debian writes its sections in small letters, and RPM's summary, which dnf lists beside the name, would only
// say the name again.
//
// jpackage asks the computer that builds the .rpm which packages have the libraries that Java and Skia need, and
// an Ubuntu knows no RPM package. So the .rpm asks for the libraries by their own names, as the .deb does by
// its packages.
//
// The .rpm is packed with zstd as Fedora's own packages are, where Ubuntu's rpm would take gzip.
//
// jpackage's .rpm adds OuiLearn to the applications menu once installed and takes it out before
// uninstalling. An update runs the new package's install scripts first and the old one's uninstall
// scripts after, so every update took OuiLearn out of the menu. (A .deb runs them the other way
// round and keeps it.) So the menu entry goes in at the end of the whole transaction, after the old
// package's scripts, including those of 1.1.0 and earlier. It comes out only when the package is
// erased, not when it is replaced.
val linuxResources = layout.buildDirectory.dir("linux-resources")
val linuxPackageFiles = tasks.register("linuxPackageFiles") {
    group = "compose desktop"
    description = "Writes the menu entry, the .deb's control file, and the .rpm's spec for jpackage."
    // Only a Linux JDK has the templates. The plugin keeps these packages' tasks on other systems,
    // switched off, and Gradle still runs what they depend on.
    enabled = System.getProperty("os.name").startsWith("Linux")
    val javaHome = providers.systemProperty("java.home")
    inputs.property("javaHome", javaHome)
    inputs.property("javaVersion", providers.systemProperty("java.runtime.version"))
    val flatpakEntry = file("packaging/flatpak/io.github.anotheropencontributor.ouilearn.desktop")
    inputs.file(flatpakEntry)
    val folder = linuxResources
    outputs.dir(folder)
    doLast {
        class Changed(val name: String, var text: String) {
            fun change(old: String, new: String) {
                check(text.split(old).size == 2) {
                    "$name (JDK ${System.getProperty("java.runtime.version")}) doesn't have this once:\n$old"
                }
                text = text.replace(old, new)
            }
        }
        fun template(name: String) = FileSystems.newFileSystem(URI.create("jrt:/"), mapOf("java.home" to javaHome.get())).use {
            Changed("jpackage's $name", Files.readString(it.getPath("modules/jdk.jpackage/jdk/jpackage/internal/resources/$name")))
        }
        val entry = Changed(flatpakEntry.name, flatpakEntry.readText())
        entry.change("\nExec=ouilearn %f\n", "\nExec=APPLICATION_LAUNCHER %f\n")
        entry.change("\nIcon=io.github.anotheropencontributor.ouilearn\n", "\nIcon=APPLICATION_ICON\n")
        val control = template("template.control")
        val depends = "\nDepends: PACKAGE_DEFAULT_DEPENDENCIES PACKAGE_CUSTOM_DEPENDENCIES\n"
        control.change(depends, "${depends}Recommends: libpulse0, speech-dispatcher | espeak-ng, libgtk-3-0t64 | libgtk-3-0\n")
        control.change("\nSection: APPLICATION_SECTION\n", "\nSection: education\n")
        val spec = template("template.spec")
        spec.change("Summary: APPLICATION_SUMMARY\n", "Summary: APPLICATION_DESCRIPTION\n")
        val needed = listOf("X11.so.6", "Xext.so.6", "Xi.so.6", "Xrandr.so.2", "Xrender.so.1", "Xtst.so.6", "GL.so.1", "asound.so.2", "fontconfig.so.1", "stdc++.so.6")
        val requires = needed.joinToString("") { "Requires: lib$it()(64bit)\n" }
        spec.change("\nAutoreq: 0\n", "\nAutoreq: 0\n${requires}Recommends: libpulse-simple.so.0()(64bit)\nRecommends: (/usr/bin/spd-say or espeak-ng)\nRecommends: gtk3\n")
        spec.change("\nDESKTOP_COMMANDS_INSTALL\n", "\n")
        spec.change("\n%define _build_id_links none\n", "\n%define _build_id_links none\n%define _binary_payload w19.zstdio\n")
        spec.change("\n%pre\n", "\n%posttrans\npackage_type=rpm\nDESKTOP_COMMANDS_INSTALL\n\n%pre\n")
        spec.change("\nDESKTOP_COMMANDS_UNINSTALL\n", "\nif [ \"$1\" = 0 ]; then\n  true; DESKTOP_COMMANDS_UNINSTALL\nfi\n")
        // Named after the launcher, and after the package.
        val to = folder.get().asFile
        File(to, "OuiLearn.desktop").writeText(entry.text)
        File(to, "control").writeText(control.text)
        File(to, "ouilearn.spec").writeText(spec.text)
    }
}
// The Compose plugin only passes a resource folder when it makes the app image, not to the installers,
// so the tasks for Linux get this one.
tasks.withType<AbstractJPackageTask>().matching { it.targetFormat == TargetFormat.Rpm || it.targetFormat == TargetFormat.Deb }.configureEach {
    inputs.files(linuxPackageFiles)
    freeArgs.addAll(linuxResources.map { listOf("--resource-dir", it.asFile.path) })
}
// Turned on in Settings, OuiLearn's place among what Windows starts at a login is a value it writes itself
// (RunKeyEntry), which the installer knows nothing of. So jpackage's installer gets one more step, which deletes the
// value when OuiLearn is removed, and not when a newer version replaces it.
val msiResources = layout.buildDirectory.dir("msi-resources")
val msiPackageFiles = tasks.register("msiPackageFiles") {
    description = "Writes the .msi's main.wxs for jpackage."
    enabled = windows
    val javaHome = providers.systemProperty("java.home")
    inputs.property("javaHome", javaHome)
    inputs.property("javaVersion", providers.systemProperty("java.runtime.version"))
    val folder = msiResources
    outputs.dir(folder)
    doLast {
        val text = FileSystems.newFileSystem(URI.create("jrt:/"), mapOf("java.home" to javaHome.get())).use {
            Files.readString(it.getPath("modules/jdk.jpackage/jdk/jpackage/internal/resources/main.wxs")).replace("\r\n", "\n")
        }
        val run = "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion"
        val delete = listOf("$run\\Run", "$run\\Explorer\\StartupApproved\\Run").joinToString(" &amp; ") { "reg.exe delete $it /v OuiLearn /f" }
        val action = """    <CustomAction Id="ForgetLogin" Directory="TARGETDIR" ExeCommand="&quot;[%ComSpec]&quot; /d /c $delete" Return="ignore"/>"""
        val step = """      <Custom Action="ForgetLogin" After="InstallFinalize">REMOVE="ALL" AND NOT UPGRADINGPRODUCTCODE</Custom>"""
        val changed = listOf("    <UIRef Id=\"JpUI\"/>\n" to action, "      <RemoveExistingProducts Before=\"CostInitialize\"/>\n" to step).fold(text) { it, (line, added) ->
            check(it.split(line).size == 2) { "jpackage's main.wxs (JDK ${System.getProperty("java.runtime.version")}) doesn't have this once:\n$line" }
            it.replace(line, "$line$added\n")
        }
        File(folder.get().asFile, "main.wxs").writeText(changed)
    }
}
tasks.withType<AbstractJPackageTask>().matching { it.targetFormat == TargetFormat.Msi }.configureEach {
    inputs.files(msiPackageFiles)
    freeArgs.addAll(msiResources.map { listOf("--resource-dir", it.asFile.path) })
}
// Windows' list of apps links to the project from OuiLearn, and apt and dnf name its page.
tasks.withType<AbstractJPackageTask>().matching { it.targetFormat in listOf(TargetFormat.Deb, TargetFormat.Rpm, TargetFormat.Msi) }.configureEach {
    freeArgs.addAll("--about-url", "https://github.com/anotheropencontributor/OuiLearn")
}

// On Linux, Java would let its heap grow to a quarter of the computer's memory before it cleans up, and the
// system's allocator holds on to what Java and Skia free. These hand it back while the app rests, and
// halve what it then takes. A restore of 500,000 reviews and 3,000 notes gets by with a third of the limit.
// The first option is there for Linux alone.
val linuxMemory = if (System.getProperty("os.name").startsWith("Linux")) {
    listOf("-XX:TrimNativeHeapInterval=10000", "-XX:G1PeriodicGCInterval=30000", "-Xmx768m")
} else {
    emptyList()
}

// Windows shows the description as the program's name: in Task Manager, on the taskbar, above a reminder.
val packageDescription = if (windows) "OuiLearn" else "French from beginner to advanced, with spaced-repetition flashcards"

compose.desktop {
    application {
        mainClass = "app.ouilearn.desktop.MainKt"
        jvmArgs("-Douilearn.version=$appVersion")
        jvmArgs(*macGestures.toTypedArray())
        jvmArgs(*linuxCanvas.toTypedArray())
        jvmArgs(*linuxMemory.toTypedArray())

        nativeDistributions {
            targetFormats(TargetFormat.Deb, TargetFormat.Rpm, TargetFormat.Msi, TargetFormat.Dmg)
            packageName = "OuiLearn"
            packageVersion = installerVersion
            description = packageDescription
            vendor = "OuiLearn"
            copyright = "Copyright (C) 2026 Adil Amarsi. GPL-3.0-only."
            // With a licence file, a Mac shows the whole GPL and asks to agree to it before the .dmg opens.
            // Nobody has to accept it to run the app, and it is in the app folder's resources anyway.
            if (!mac) licenseFile.set(rootProject.file("LICENSE"))
            appResourcesRootDir.set(layout.buildDirectory.dir("app-resources"))
            modules(*runtimeModules.toTypedArray())

            linux {
                packageName = "ouilearn"
                // Debian wants an address here. This one takes no mail: faults are reported on the project's page.
                debMaintainer = "308574512+anotheropencontributor@users.noreply.github.com"
                iconFile.set(project.file("packaging/ouilearn.png"))
                appCategory = "Education"
                menuGroup = "Education"
                // Debian and RPM sort a tilde before the release itself: 1.0.0~rc.18 comes before 1.0.0.
                debPackageVersion = appVersion.replace('-', '~')
                rpmPackageVersion = appVersion.replace('-', '~')
                rpmLicenseType = "GPL-3.0-only"
                shortcut = true
                // It has no icon, which jpackage's uninstall script would leave behind.
                fileAssociation("application/x-ouilearn-backup", "ouilearn", "OuiLearn backup")
            }
            windows {
                iconFile.set(project.file("packaging/ouilearn.ico"))
                fileAssociation("application/x-ouilearn-backup", "ouilearn", "OuiLearn backup", project.file("packaging/ouilearn.ico"))
                menuGroup = "OuiLearn"
                perUserInstall = true
                dirChooser = true
                shortcut = true
                // Fixed for good: Windows recognises a newer OuiLearn as an update by this.
                upgradeUuid = "46c67205-c1df-4e86-a8b7-8164c2942f4e"
            }
            macOS {
                iconFile.set(project.file("packaging/ouilearn.icns"))
                bundleID = "io.github.anotheropencontributor.ouilearn"
                packageVersion = macVersion
                packageBuildVersion = appVersionCode
                dmgPackageVersion = macVersion
                dmgPackageBuildVersion = appVersionCode
                // The oldest macOS that the bundled Java and SQLite run on, and the first for Apple silicon.
                minimumSystemVersion = "11.0"
                appCategory = "public.app-category.education"
                // The languages of the app, which System Settings offers for it under Language & Region. Then its
                // backups, a double-click on which opens it, under the same name as in ios/App/Info.plist.
                infoPlist {
                    extraKeysRawXml = """
                        <key>CFBundleLocalizations</key>
                        <array>
                          <string>en</string>
                          <string>fr</string>
                          <string>fr-CA</string>
                        </array>
                        <key>CFBundleDocumentTypes</key>
                        <array>
                          <dict>
                            <key>CFBundleTypeName</key>
                            <string>OuiLearn backup</string>
                            <key>CFBundleTypeRole</key>
                            <string>Viewer</string>
                            <key>LSHandlerRank</key>
                            <string>Owner</string>
                            <key>LSItemContentTypes</key>
                            <array>
                              <string>app.ouilearn.backup</string>
                            </array>
                          </dict>
                        </array>
                        <key>UTExportedTypeDeclarations</key>
                        <array>
                          <dict>
                            <key>UTTypeConformsTo</key>
                            <array>
                              <string>public.data</string>
                            </array>
                            <key>UTTypeDescription</key>
                            <string>OuiLearn backup</string>
                            <key>UTTypeIdentifier</key>
                            <string>app.ouilearn.backup</string>
                            <key>UTTypeTagSpecification</key>
                            <dict>
                              <key>public.filename-extension</key>
                              <array>
                                <string>ouilearn</string>
                              </array>
                            </dict>
                          </dict>
                        </array>
                    """.trimIndent()
                }
            }
        }
    }
}

// The Microsoft Store package's folder: the app from createDistributable, with its launcher marking it
// as the Store copy (which keeps its own data folder, see DataFolder), AppxManifest.xml and the tiles.
// desktop.yml indexes the tiles and packs the folder into an .msix with the Windows SDK.
val msixLayout = tasks.register<Sync>("msixLayout") {
    group = "compose desktop"
    description = "Lays out the Microsoft Store package's folder in build/msix/OuiLearn."
    dependsOn("createDistributable")
    val app = layout.buildDirectory.dir("compose/binaries/main/app/OuiLearn")
    val option = "java-options=-Douilearn.package=msix"
    from(app) { exclude("app/OuiLearn.cfg") }
    from(app.map { it.file("app/OuiLearn.cfg") }) {
        into("app")
        filter { line -> if (line.trim() == "[JavaOptions]") "$line\r\n$option" else line }
    }
    from("packaging/msix/Assets") { into("Assets") }
    from("packaging/msix/AppxManifest.xml") {
        filter<ReplaceTokens>("tokens" to msixIdentity + ("VERSION" to msixVersion))
    }
    into(layout.buildDirectory.dir("msix/OuiLearn"))
    val cfg = layout.buildDirectory.file("msix/OuiLearn/app/OuiLearn.cfg")
    doLast {
        check(cfg.get().asFile.readText().contains(option)) { "The launcher settings have no [JavaOptions] to mark the Store copy." }
    }
}
