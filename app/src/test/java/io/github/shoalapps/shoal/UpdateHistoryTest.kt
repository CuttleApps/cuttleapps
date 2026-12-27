package io.github.shoalapps.shoal

import io.github.shoalapps.shoal.data.Attempt
import io.github.shoalapps.shoal.data.Catalog
import io.github.shoalapps.shoal.data.HistoryEntry.Kind
import io.github.shoalapps.shoal.data.ShoalApp
import io.github.shoalapps.shoal.data.UpdateHistory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UpdateHistoryTest {
    private val app = Catalog.reminders
    private val day = UpdateHistory.ATTEMPT_EXPIRY_MILLIS

    @Test fun installingOverABuildIsAnUpdate() {
        val e = UpdateHistory.success(app, Attempt(41, 42, 0, background = true), 42, 10)
        assertEquals(Kind.UPDATED, e.kind)
        assertEquals(41, e.fromBuild)
        assertEquals(42, e.toBuild)
        assertEquals(true, e.background)
    }

    @Test fun whatHappenedWhileAwayIsOneStepForEachApp() {
        fun update(from: Int, to: Int, time: Long, background: Boolean = true, of: ShoalApp = app) = UpdateHistory.success(of, Attempt(from, to, 0, background), to, time)
        val history = listOf(update(8, 9, 50, of = Catalog.video), update(43, 44, 40), UpdateHistory.failure(app, Attempt(42, 43, 0, true), "Cancelled", 35), update(42, 43, 30), update(41, 42, 20, background = false), update(40, 41, 10))
        assertEquals(listOf(8 to 9, 42 to 44), UpdateHistory.away(history, 10).map { it.fromBuild to it.toBuild })
        assertEquals(emptyList<Any>(), UpdateHistory.away(history, 50))
    }

    @Test fun aWeekHasSevenDaysAndLeavesOutFailures() {
        val hours = 60 * 60 * 1000L
        val now = 20 * 24 * hours + 1 // Just after midnight.
        fun update(ago: Long, bytes: Long?) = UpdateHistory.success(app, Attempt(1, 2, 0, bytes = bytes), 2, now - ago * hours)
        val history = listOf(update(0, 5), UpdateHistory.failure(app, Attempt(1, 2, 0, bytes = 9), "Cancelled", now), update(1, 7), update(2, null), update(6 * 24, 3), update(6 * 24 + 1, 100))
        val week = UpdateHistory.week(history, now, java.time.ZoneOffset.UTC)
        assertEquals(listOf(1, 0, 0, 0, 0, 2, 1), week.map { it.count })
        assertEquals(15L, week.sumOf { it.bytes })
    }

    @Test fun aFirstInstallIsAnInstall() {
        assertEquals(Kind.INSTALLED, UpdateHistory.success(app, Attempt(null, 7, 0), 7, 10).kind)
        assertEquals(Kind.INSTALLED, UpdateHistory.success(app, null, 7, 10).kind)
    }

    @Test fun failuresKeepTheirReason() {
        val e = UpdateHistory.failure(app, Attempt(41, 42, 0), "Cancelled", 10)
        assertEquals(Kind.FAILED, e.kind)
        assertEquals("Cancelled", e.message)
        assertEquals(42, e.toBuild)
    }

    @Test fun newestFirstAndCapped() {
        var list = emptyList<io.github.shoalapps.shoal.data.HistoryEntry>()
        for (b in 1..5) list = UpdateHistory.add(list, UpdateHistory.success(app, Attempt(b - 1, b, 0), b, b.toLong()), limit = 3)
        assertEquals(listOf(5, 4, 3), list.map { it.toBuild })
    }

    @Test fun theSameSuccessIsOnlyRecordedOnce() {
        val first = UpdateHistory.add(emptyList(), UpdateHistory.success(app, Attempt(41, 42, 0), 42, 10))
        val again = UpdateHistory.add(first, UpdateHistory.success(app, null, 42, 20))
        assertEquals(1, again.size)
        val otherApp = UpdateHistory.add(again, UpdateHistory.success(Catalog.video, null, 42, 20))
        assertEquals(2, otherApp.size)
    }

    @Test fun puttingAnAppBackLaterIsRecorded() {
        val first = UpdateHistory.add(emptyList(), UpdateHistory.success(app, Attempt(41, 42, 0), 42, 10))
        val later = UpdateHistory.success(app, Attempt(null, 42, day), 42, day)
        assertEquals(Kind.INSTALLED, UpdateHistory.add(first, later).first().kind)
        assertEquals(2, UpdateHistory.add(first, later).size)
    }

    @Test fun repeatedFailuresAreAllKept() {
        val f = UpdateHistory.failure(app, Attempt(41, 42, 0), "Install failed", 10)
        assertEquals(2, UpdateHistory.add(UpdateHistory.add(emptyList(), f), f).size)
    }

    @Test fun anInstallFinishedWhileShoalWasStoppedIsRecorded() {
        val e = UpdateHistory.settle(Catalog.manager, Attempt(41, 42, 0), 42, 10)
        assertEquals(Kind.UPDATED, e?.kind)
    }

    @Test fun anUnfinishedInstallWaitsADayThenFails() {
        assertNull(UpdateHistory.settle(app, Attempt(41, 42, 0), 41, day - 1))
        val e = UpdateHistory.settle(app, Attempt(41, 42, 0), 41, day + 1)
        assertEquals(Kind.FAILED, e?.kind)
        assertEquals("The install didn't finish", e?.message)
    }
}
