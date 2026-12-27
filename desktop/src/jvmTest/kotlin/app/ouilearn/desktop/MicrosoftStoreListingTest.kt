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

import java.io.IOException
import java.net.URI
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class MicrosoftStoreListingTest {
    private val review = URI("ms-windows-store://review/?ProductId=9NLR0GPDM2P5")
    private val website = URI("https://apps.microsoft.com/detail/9NLR0GPDM2P5")

    /** What is asked for on a computer that opens only what [works] says. */
    private fun opened(works: (URI) -> Boolean): List<URI> {
        val asked = mutableListOf<URI>()
        MicrosoftStoreListing { asked += it; if (!works(it)) throw IOException("no app for $it") }.rate()
        return asked
    }

    @Test
    fun theStoreAsksForTheReview() = assertEquals(listOf(review), opened { true })

    @Test
    fun withoutTheStoreItsWebsiteOpens() = assertEquals(listOf(review, website), opened { it == website })

    @Test
    fun withNeitherNothingHappens() = assertEquals(listOf(review, website), opened { false })

    @Test
    fun itsWebsiteIsWhatIsShared() = assertEquals(website.toString(), MicrosoftStoreListing {}.page)

    @Test
    fun onlyTheStoreCopyCanBeRated() {
        for (storeCopy in listOf(true, false)) {
            val container = DesktopContainer(Files.createTempDirectory("ouilearn").toFile(), "test", storeCopy)
            try {
                if (storeCopy) assertNotNull(container.storeListing) else assertNull(container.storeListing)
            } finally {
                container.quit()
            }
        }
    }
}
