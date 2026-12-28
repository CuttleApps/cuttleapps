package io.github.shoalapps.shoal

import io.github.shoalapps.shoal.data.Catalog
import io.github.shoalapps.shoal.data.Move
import io.github.shoalapps.shoal.data.Move.Stage
import io.github.shoalapps.shoal.ui.moveTitle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class MoveTest {
    private val before = Instant.parse("2026-11-20T12:00:00Z").toEpochMilli()
    private val after = Instant.parse("2026-12-30T12:00:00Z").toEpochMilli()
    private fun stage(installed: Int?, installedAt: Long?, oldCopy: Long? = null, busy: Boolean = false) = Move.stage(Catalog.video, installed, installedAt, oldCopy, busy)

    @Test fun onlyBuildsFromBeforeTheRenameAreOld() {
        assertTrue(Move.isOld(Catalog.video, 102))
        assertFalse(Move.isOld(Catalog.video, 103))
        assertTrue(Move.isOld(Catalog.reminders, 40))
        assertFalse(Move.isOld(Catalog.reminders, null))
    }

    @Test fun anOldCopyWaitsThenMovesThenHasMoved() {
        assertEquals(Stage.WAITING, stage(98, before))
        assertEquals(Stage.MOVING, stage(98, before, busy = true))
        assertEquals(Stage.MOVED, stage(148, before))
        // A later update isn't the move.
        assertEquals(Stage.MOVED, stage(148, before, busy = true))
    }

    @Test fun anOldCopyInstalledLateCountsOnceItWasSeen() {
        assertEquals(Stage.MOVED, stage(148, after, oldCopy = after))
        // Uninstalled and put back, which starts with nothing in it.
        assertNull(stage(148, after + 1000, oldCopy = after))
    }

    @Test fun anAppThatNeverHadTheOldNameIsLeftOut() {
        assertNull(stage(148, after))
        assertNull(stage(null, null))
        assertNull(stage(148, null))
    }

    @Test fun theTitleCounts() {
        assertEquals("Moving your apps over…", moveTitle(2, moving = true))
        assertEquals("1 app still has its old name", moveTitle(1, moving = false))
        assertEquals("3 apps still have their old names", moveTitle(3, moving = false))
        assertEquals("Your apps all have their Cuttle names", moveTitle(0, moving = false))
    }
}
