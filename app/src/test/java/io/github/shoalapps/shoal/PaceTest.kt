package io.github.shoalapps.shoal

import io.github.shoalapps.shoal.data.HistoryEntry
import io.github.shoalapps.shoal.data.Pace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PaceTest {
    private val hour = 60 * 60 * 1000L
    private val last = 10_000 * hour

    @Test fun rightAwayNeverWaits() = assertFalse(Pace.NOW.resting(last, last + 1))

    @Test fun onceADayWaitsForTheNextDay() {
        assertTrue(Pace.DAILY.resting(last, last))
        assertTrue(Pace.DAILY.resting(last, last + 22 * hour))
        // The hourly check may come a little early.
        assertFalse(Pace.DAILY.resting(last, last + 23 * hour))
        assertEquals(last + 24 * hour, Pace.DAILY.next(last))
        assertTrue(Pace.WEEKLY.resting(last, last + 6 * 24 * hour))
        assertFalse(Pace.WEEKLY.resting(last, last + 7 * 24 * hour))
    }

    @Test fun nothingWaitsWithoutAReason() {
        assertFalse(Pace.WEEKLY.resting(null, last))
        // The clock was set back.
        assertFalse(Pace.WEEKLY.resting(last, last - hour))
        assertEquals(Pace.NOW, Pace.of("something newer"))
    }

    @Test fun aFailureIsNotAChange() {
        fun entry(time: Long, kind: HistoryEntry.Kind, of: String = "a") = HistoryEntry(time, of, of, kind)
        val history = listOf(entry(5, HistoryEntry.Kind.FAILED), entry(4, HistoryEntry.Kind.UPDATED, "b"), entry(3, HistoryEntry.Kind.UPDATED), entry(2, HistoryEntry.Kind.INSTALLED))
        assertEquals(3L, Pace.lastChange(history, "a"))
        assertNull(Pace.lastChange(history, "c"))
    }
}
