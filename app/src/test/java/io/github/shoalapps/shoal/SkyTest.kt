package io.github.shoalapps.shoal

import io.github.shoalapps.shoal.ui.fireworksAt
import io.github.shoalapps.shoal.ui.moonPhase
import io.github.shoalapps.shoal.ui.skyAt
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SkyTest {
    private fun at(hour: Int, minute: Int = 0) = skyAt(hour * 60 + minute, 0f)

    @Test fun theSunCrossesTheSkyByDay() {
        assertEquals(0f, at(6, 30).across, .001f)
        assertEquals(.5f, at(12, 45).across, .001f)
        assertTrue(at(18, 59).day && at(18, 59).across > .99f)
        assertEquals(0f, at(12).stars, 0f)
    }

    @Test fun theMoonCrossesItAtNight() {
        assertFalse(at(19).day)
        assertEquals(0f, at(19).across, .001f)
        // Past midnight it carries on from where it was.
        assertTrue(at(23, 59).across < at(0).across)
        assertTrue(at(6, 29).across > .99f)
        assertEquals(1f, at(0).stars, 0f)
    }

    @Test fun theHorizonIsRedOnlyNearSunriseAndSunset() {
        assertEquals(1f, at(6, 30).glow, 0f)
        assertEquals(1f, at(19).glow, 0f)
        for (hour in listOf(0, 3, 9, 13, 22)) assertEquals(0f, at(hour).glow, 0f)
    }

    @Test fun everyMinuteHasASky() {
        for (minute in 0 until 24 * 60) skyAt(minute, 0f).run { assertTrue(across in 0f..1f && glow in 0f..1f && stars in 0f..1f) }
    }

    @Test fun fireworksAreForTheNewYear() {
        val evening = 22 * 60
        for (days in listOf(365, 366)) {
            assertTrue(fireworksAt(days, days, evening) && fireworksAt(1, days, 0) && fireworksAt(1, days, evening) && fireworksAt(2, days, 60))
            assertFalse(fireworksAt(days, days, 12 * 60) || fireworksAt(days, days, 60) || fireworksAt(1, days, 12 * 60) || fireworksAt(2, days, evening) || fireworksAt(days - 1, days, evening))
        }
        assertFalse(fireworksAt(365, 366, evening))
    }

    /** Two eclipses: the sun's needs a new moon, and the moon's a full one. */
    @Test fun theMoonHasItsRealPhase() {
        val new = moonPhase(Instant.parse("2024-04-08T18:21:00Z").toEpochMilli())
        assertTrue("$new", new < .03f || new > .97f)
        assertEquals(.5f, moonPhase(Instant.parse("2025-03-14T06:55:00Z").toEpochMilli()), .03f)
    }
}
