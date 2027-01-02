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

import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.DpSize
import app.ouilearn.data.FileKeyValueStore
import java.awt.Dimension
import java.awt.Insets
import java.awt.Rectangle
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class WindowPlaceTest {
    private val laptop = Rectangle(0, 0, 1440, 900)

    @Test
    fun keepsAPlaceOnAScreen() {
        val place = WindowPlace(100, 80, 1200, 800, false)
        assertEquals(place, place.fitted(listOf(laptop)))
    }

    @Test
    fun neverSmallerThanTheMinimumNorBiggerThanTheScreen() {
        val tiny = WindowPlace(10, 10, 300, 200, false).fitted(listOf(laptop))
        assertEquals(WindowPlace.MIN_WIDTH, tiny.width)
        assertEquals(WindowPlace.MIN_HEIGHT, tiny.height)
        val huge = WindowPlace(0, 0, 4000, 3000, false).fitted(listOf(laptop))
        assertEquals(1440, huge.width)
        assertEquals(900, huge.height)
    }

    /** Beside another window, and with a taskbar, on a full HD laptop at 150, 200, and 300%. */
    @Test
    fun theSmallestWindowFitsHalfOfASmallScreen() {
        fun least(width: Int, height: Int, scale: Float = 1f) = WindowPlace.smallest(listOf(Rectangle(0, 0, width, height)), scale)
        assertEquals(Dimension(500, 480), least(1280, 672))
        assertEquals(Dimension(480, 480), least(960, 492))
        assertEquals(Dimension(360, 312), least(640, 312))
        assertEquals(Dimension(750, 720), least(1920, 1040, 1.5f))
        assertEquals(312, WindowPlace.DEFAULT.fitted(listOf(Rectangle(0, 0, 640, 312))).height)
    }

    /** A window manager without a panel can name no room at all, and the window mustn't open as a sliver. */
    @Test
    fun aRoomForWindowsThatCannotBeIsNotBelieved() {
        val screen = Rectangle(1920, 0, 1920, 1080)
        assertEquals(Rectangle(1970, 30, 1870, 1050), WindowPlace.usable(screen, Insets(30, 50, 0, 0)))
        assertEquals(screen, WindowPlace.usable(screen, Insets(0, 0, 1080, 1920)))
    }

    @Test
    fun aDesktopsScalingIsMadeUpWhereJavaStopsShort() {
        assertEquals(1.5f, LinuxScale.rest("Linux", "1.5", null, drawn = 1f))
        assertEquals(1.25f, LinuxScale.rest("Linux", "2.5", "2", drawn = 2f))
        assertEquals(1f, LinuxScale.rest("Linux", "2.0", "2", drawn = 2f))
        assertEquals(2f, LinuxScale.rest("Linux", "1.0", "2", drawn = 1f))
        assertEquals(1f, LinuxScale.rest("Linux", "1.0", null, drawn = 1f))
        assertEquals(1f, LinuxScale.rest("Linux", null, null, drawn = 1f))
        assertEquals(1f, LinuxScale.rest("Windows 11", "1.5", null, drawn = 1f))
    }

    /** A change of scale, or a smaller screen, leaves the old place near the edge or past it. */
    @Test
    fun aWindowThatWouldHangOffItsScreenIsMovedOntoIt() {
        val doubled = listOf(Rectangle(0, 0, 960, 500))
        assertEquals(WindowPlace(0, 0, 960, 500, false), WindowPlace(300, 100, 1280, 820, false).fitted(doubled))
        assertEquals(WindowPlace(440, 20, 520, 480, false), WindowPlace(700, 300, 520, 480, false).fitted(doubled))
        assertEquals(WindowPlace(390, 80, 640, 720, false), WindowPlace(390, 160, 500, 480, false).fitted(listOf(Rectangle(0, 0, 1280, 800)), 1.5f))
        // On the screen most of it is on.
        val beside = Rectangle(1440, -200, 1920, 1080)
        assertEquals(WindowPlace(1440, 80, 1000, 800, false), WindowPlace(1300, 500, 1000, 800, false).fitted(listOf(laptop, beside)))
        // One left partly outside, or across two screens, stays as it was.
        for (place in listOf(WindowPlace(-200, 300, 900, 700, false), WindowPlace(-7, 0, 734, 907, false), WindowPlace(900, 0, 1200, 800, false))) {
            assertEquals(place, place.fitted(listOf(laptop, beside)))
        }
    }

    @Test
    fun aWindowLeftOnAMissingMonitorComesBackCentred() {
        val place = WindowPlace(2000, 100, 1200, 800, true).fitted(listOf(laptop))
        assertNull(place.x)
        assertNull(place.y)
        assertEquals(true, place.maximized)
    }

    /** Moved to the other screen while it is maximised, it opens there, and no smaller than it was once restored. */
    @Test
    fun aMaximisedWindowOpensOnTheScreenItWasMovedTo() {
        val beside = Rectangle(1440, -200, 1920, 1080)
        val screens = listOf(laptop, beside)
        val place = WindowPlace(100, 80, 1200, 800, true)
        assertEquals(place.copy(x = 1540, y = -120), place.onScreenOf(beside, screens))
        // Windows lets a maximised window reach a little past its screen.
        assertEquals(place.copy(x = 1540, y = -120), place.onScreenOf(Rectangle(1432, -208, 1936, 1096), screens))
        assertEquals(place, place.onScreenOf(laptop, screens))
        // As far in as there is room.
        assertEquals(WindowPlace(240, 100, 1200, 800, true), WindowPlace(2100, 400, 1200, 800, true).onScreenOf(laptop, screens))
        // One that was never placed opens on the main screen by itself.
        assertEquals(WindowPlace.DEFAULT, WindowPlace.DEFAULT.onScreenOf(laptop, screens))
        assertEquals(WindowPlace.DEFAULT.copy(x = 1760, y = -70), WindowPlace.DEFAULT.onScreenOf(beside, screens))
        assertEquals(place, place.onScreenOf(beside, emptyList()))
    }

    @Test
    fun aSmallScreenKeepsRoomAroundARestoredWindow() {
        val place = WindowPlace.DEFAULT.fitted(listOf(Rectangle(0, 0, 1366, 768)))
        assertEquals(1229, place.width)
        assertEquals(691, place.height)
        assertEquals(WindowPlace.DEFAULT, WindowPlace.DEFAULT.fitted(listOf(Rectangle(0, 0, 1920, 1080))))
    }

    @Test
    fun opensMaximisedOnlyUntilASmallerWindowIsKept() {
        val store = FileKeyValueStore(File(Files.createTempDirectory("ouilearn").toFile(), "desktop.json").path)
        assertEquals(true, WindowPlace.read(store).maximized)
        WindowPlace(100, 80, 1200, 800, false).save(store)
        assertEquals(false, WindowPlace.read(store).maximized)
    }

    @Test
    fun readsBackWhatItSaved() {
        val store = FileKeyValueStore(File(Files.createTempDirectory("ouilearn").toFile(), "desktop.json").path)
        assertEquals(WindowPlace.DEFAULT, WindowPlace.read(store))
        val place = WindowPlace(-40, 30, 900, 700, true)
        place.save(store)
        assertEquals(place, WindowPlace.read(store))
    }

    @Test
    fun aWindowThatOpensAFewPixelsOffIsPutRightOnce() {
        val opened = OpenedWindow(WindowPlace(100, 80, 1200, 800, false))
        assertEquals(false, opened.maximizeAgain(maximized = false))
        assertEquals(true, opened.resizeAgain(1190, 810))
        assertEquals(false, opened.resizeAgain(1190, 810), "from then on the size is the learner's")
    }

    @Test
    fun aWindowOfAnotherSizeIsLeftAlone() {
        val place = WindowPlace(100, 80, 1200, 800, false)
        assertEquals(false, OpenedWindow(place).resizeAgain(1200, 800))
        assertEquals(false, OpenedWindow(place).resizeAgain(800, 1000))
    }

    @Test
    fun aWindowThatShouldOpenMaximisedIsMaximisedOnce() {
        val opened = OpenedWindow(WindowPlace.DEFAULT)
        assertEquals(true, opened.maximizeAgain(maximized = false))
        assertEquals(false, opened.maximizeAgain(maximized = false), "a window made smaller afterwards stays so")
        assertEquals(false, OpenedWindow(WindowPlace.DEFAULT).maximizeAgain(maximized = true))
    }

    @Test
    fun thePagesHaveTheScreenInAMaximisedWindowAndTheWindowOtherwise() {
        val screens = listOf(Rectangle(0, 0, 1920, 1036), Rectangle(1920, 0, 2560, 1400))
        assertEquals(DpSize(1920.dp, 976.dp), WindowPlace(null, null, 1280, 820, maximized = true).pageRoom(screens))
        assertEquals(DpSize(2560.dp, 1340.dp), WindowPlace(2000, 100, 1280, 820, maximized = true).pageRoom(screens))
        assertEquals(DpSize(1280.dp, 760.dp), WindowPlace(2000, 100, 1280, 820, maximized = false).pageRoom(screens))
        assertEquals(DpSize(1280.dp, 756.dp), WindowPlace(0, 0, 1600, 1020, maximized = false).pageRoom(screens, 1.25f))
    }
}
