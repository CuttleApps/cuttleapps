package io.github.shoalapps.shoal

import androidx.compose.ui.graphics.Color
import io.github.shoalapps.shoal.data.Catalog
import io.github.shoalapps.shoal.ui.Swimmer
import io.github.shoalapps.shoal.ui.followerStart
import io.github.shoalapps.shoal.ui.lapOf
import io.github.shoalapps.shoal.ui.leapOf
import io.github.shoalapps.shoal.ui.seen
import io.github.shoalapps.shoal.ui.shoalOf
import io.github.shoalapps.shoal.ui.swimAt
import io.github.shoalapps.shoal.ui.tideTitle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TideTest {
    @Test fun theCuttlefishStandsOutFromTheSea() {
        // Android 15's own colours, as they are and with medium contrast.
        assertEquals(Color(0xFF485D92), seen(Color(0xFF485D92), Color(0xFFD9E2FF), Color(0xFF2E4578)))
        assertEquals(Color.White, seen(Color(0xFF2A4174), Color(0xFF5E73A9), Color.White))
    }

    private fun title(problem: String? = null, ready: Int = 0, checking: Boolean = false, before: Boolean = true, current: Boolean = true) = tideTitle(problem, ready, checking, before, current)

    @Test fun saysHowThingsStand() {
        assertEquals("All your apps are up to date", title())
        assertEquals("1 update ready", title(ready = 1))
        assertEquals("3 updates ready", title(ready = 3, checking = true))
        assertEquals("Offline", title(problem = "Offline", ready = 2))
    }

    @Test fun onlyPromisesWhatItKnows() {
        assertEquals("Checking…", title(checking = true, before = false, current = false))
        // An update to a version that's being kept, or an app GitHub said nothing about.
        assertEquals("No updates waiting", title(current = false))
        assertEquals("All your apps are up to date", title(checking = true))
    }

    @Test fun onlyInstalledAppsSwimBehind() {
        val there = setOf(Catalog.manager, Catalog.video, Catalog.reminders)
        assertEquals(
            listOf(Swimmer(Catalog.reminders, false), Swimmer(Catalog.video, true)),
            shoalOf(Catalog.apps, installed = { it in there }, ready = { it == Catalog.video || it == Catalog.social }),
        )
    }

    @Test fun aLapEndsWhereItBegan() {
        for (place in 0..3) {
            val start = if (place == 0) .8f else followerStart(place - 1)
            assertEquals(1000 * start, swimAt(start, 1000f, 100f, lapOf(0f, place)), .1f)
            assertEquals(1000 * start, swimAt(start, 1000f, 100f, lapOf(1f, place)), .1f)
        }
    }

    @Test fun leapsLandBeforeTheTideSettles() {
        for (i in 0..2) {
            assertEquals(0f, leapOf(0f, i), 0f)
            assertEquals(0f, leapOf(6f, i), 0f)
            assertTrue((1..99).any { leapOf(it / 100f, i) > 0f })
        }
    }
}
