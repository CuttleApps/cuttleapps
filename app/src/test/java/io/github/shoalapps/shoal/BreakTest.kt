package io.github.shoalapps.shoal

import io.github.shoalapps.shoal.data.Break
import io.github.shoalapps.shoal.data.CheckUp
import io.github.shoalapps.shoal.data.CheckUp.Facts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BreakTest {
    private val day = 24 * 60 * 60 * 1000L
    private val now = 1000 * day

    @Test fun lastsAsLongAsChosen() {
        val week = Break.of(7, now)
        assertTrue(week.isOn(now))
        assertTrue(week.isOn(now + 7 * day - 1))
        assertFalse(week.isOn(now + 7 * day))
    }

    @Test fun endsWhenTheClockIsSetBack() = assertFalse(Break.of(7, now).isOn(now - day))

    @Test fun noneIsNeverOn() {
        assertEquals(Break.NONE, Break.of(0, now))
        assertFalse(Break.NONE.isOn(now))
        assertFalse(Break.NONE.isOn(0))
    }

    @Test fun theCheckUpSaysSoWithoutCallingItWrong() {
        val facts = Facts(breakUntil = now + 3 * day, backgroundBlocked = true)
        val found = CheckUp.findings(facts, now, ago = { "In ${(it - now) / day} days" }, amount = { "" })
        assertEquals("Updates start again: in 3 days", found.single { it.title == "Updates are taking a break" }.detail)
        assertNull(CheckUp.notice(facts, now, silent = true, aside = emptySet(), ago = { "" }, amount = { "" }))
    }
}
