package io.github.shoalapps.shoal

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.vector.PathParser
import io.github.shoalapps.shoal.ui.Drawing
import io.github.shoalapps.shoal.ui.Inks
import io.github.shoalapps.shoal.ui.Mark
import io.github.shoalapps.shoal.ui.PhoneStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDateTime

class DrawingTest {
    private val folder = File("src/main/assets/screens")
    private val symbols = Drawing.symbols(File(folder, "symbols.svg").readText())
    private fun all(marks: List<Mark>): List<Mark> = marks.flatMap { if (it is Mark.Group) listOf(it) + all(it.marks) else listOf(it) }

    @Test fun everyScreenIsDrawnWithInksThatExist() {
        val screens = folder.listFiles().orEmpty().filter { it.name != "symbols.svg" }
        assertEquals(11, screens.size)
        for (scheme in listOf(lightColorScheme(), darkColorScheme())) {
            val inks = Inks(scheme)
            for (screen in screens) {
                val marks = all(Drawing.read(screen.readText(), symbols))
                assertTrue(screen.name, marks.size > 20)
                for (mark in marks) when (mark) {
                    is Mark.Box -> inks.of(mark.ink)
                    is Mark.Oval -> inks.of(mark.ink)
                    is Mark.Shape -> { inks.of(mark.ink); assertTrue(PathParser().parsePathString(mark.outline).toNodes().isNotEmpty()) }
                    is Mark.Words -> mark.pieces.forEach { inks.of(it.ink); assertTrue(it.text, it.text.isNotBlank() && it.size > 5) }
                    is Mark.Group -> Unit
                }
                // The phone's own time is drawn there instead.
                assertTrue(marks.none { it is Mark.Words && it.pieces.any { piece -> piece.text == "10:00" } })
            }
        }
    }

    @Test fun movesHappenFromTheInsideOut() {
        val marks = Drawing.read("""<svg><use href="#fish" transform="translate(10 20) scale(2) translate(-26 -26)" class="p"/></svg>""", Drawing.symbols("""<svg><path id="fish" d="M0 0H1V1Z"/></svg>"""))
        val outer = marks.single() as Mark.Group
        assertEquals(10f, outer.x)
        val scaled = outer.marks.single() as Mark.Group
        assertEquals(2f, scaled.scale)
        val inner = scaled.marks.single() as Mark.Group
        assertEquals(-26f, inner.y)
        assertEquals(Mark.Shape("M0 0H1V1Z", false, "p"), inner.marks.single())
    }

    @Test fun aShapeCanBeTurnedAroundAPoint() {
        val turned = Drawing.read("""<svg><rect x="1" y="2" width="3" height="4" class="sun" transform="rotate(45 10 20)"/></svg>""", emptyMap()).single() as Mark.Group
        assertEquals(listOf(10f, 20f, 45f), listOf(turned.x, turned.y, turned.turn))
        assertEquals(Mark.Group(listOf(Mark.Box(1f, 2f, 3f, 4f, 0f, "sun")), -10f, -20f), turned.marks.single())
    }

    @Test fun theTimeIsWrittenAsInTheStatusBar() {
        val afternoon = LocalDateTime.of(2026, 12, 28, 15, 4)
        assertEquals("15:04", PhoneStatus.timeOf(afternoon, by24 = true))
        assertEquals("3:04", PhoneStatus.timeOf(afternoon, by24 = false))
    }
}
