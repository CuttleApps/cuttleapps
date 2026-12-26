package io.github.shoalapps.shoal

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import io.github.shoalapps.shoal.ui.palette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PaletteTest {
    private val others = IconChoice.entries - IconChoice.REEF

    private fun contrast(a: Color, b: Color): Float {
        val (dark, light) = listOf(a.luminance(), b.luminance()).sorted()
        return (light + .05f) / (dark + .05f)
    }

    @Test fun everyIconHasItsOwnColours() {
        assertEquals(others.size, others.map { palette(it, dark = false)!!.primary }.toSet().size)
        assertEquals(others.size, others.map { palette(it, dark = true)!!.primary }.toSet().size)
    }

    @Test fun textCanBeReadInAllOfThem() {
        for (choice in others) for (dark in listOf(false, true)) palette(choice, dark)!!.run {
            listOf(primary to onPrimary, primaryContainer to onPrimaryContainer, secondaryContainer to onSecondaryContainer, surface to onSurface, surfaceContainerHigh to onSurfaceVariant)
                .forEach { (behind, text) -> assertTrue("$choice, dark: $dark", contrast(behind, text) >= 4.5f) }
        }
    }
}
