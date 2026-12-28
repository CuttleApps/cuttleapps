package io.github.shoalapps.shoal.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

/** How a mark in a [Drawing] looks: filled, outlined or both. Widths are in the drawing's own units. */
internal data class Ink(val fill: Color? = null, val line: Color? = null, val width: Float = 1f, val dash: Pair<Float, Float>? = null)

/** The website's panels, which are more than Material's roles offer: a strong one and a soft one beside the usual container. */
internal data class Panels(val hero: Color, val onHero: Color, val soft: Color, val onSoft: Color)

internal val ColorScheme.isLight get() = surface.luminance() > .5f

internal fun ColorScheme.panels(): Panels =
    if (isLight) Panels(primary, onPrimary, lerp(tertiary, Color.White, .78f), onSurface)
    else Panels(primaryContainer, onPrimaryContainer, lerp(tertiary, Color.Black, .68f), onSurface)

/**
 * With Android's contrast raised, containers are as strong as buttons. The drawings write on them in the usual
 * dark or light, so there they get back a container's tone.
 */
private fun ColorScheme.readable(): ColorScheme {
    val paper = if (isLight) Color.White else Color.Black
    fun soften(container: Color, strong: Color) = if (isLight == container.luminance() > .4f) container else lerp(paper, strong, if (isLight) .2f else .35f)
    val first = soften(primaryContainer, primary)
    val second = soften(secondaryContainer, secondary)
    return copy(
        primaryContainer = first, onPrimaryContainer = if (first == primaryContainer) onPrimaryContainer else onSurface,
        secondaryContainer = second, onSecondaryContainer = if (second == secondaryContainer) onSecondaryContainer else onSurface,
    )
}

/** The names that the website's screens.css has for a scheme's colours, and the made-up pictures' tones between them. */
internal class Inks(colours: ColorScheme) {
    private val scheme = colours.readable()
    private val panels = scheme.panels()
    private val abyss = lerp(if (scheme.isLight) scheme.primary else scheme.primaryContainer, Color.Black, .7f)

    /** Classes such as "v gone" also say something about the words, which [Mark.Piece] deals with. */
    fun of(name: String): Ink = made.getOrPut(name) { make(name.substringBefore(' ')) }
    private val made = HashMap<String, Ink>()

    private fun make(name: String): Ink = with(scheme) {
        when (name) {
            "f" -> Ink(surface)
            "c" -> Ink(surfaceContainer)
            "h" -> Ink(surfaceContainerHighest)
            "s", "" -> Ink(onSurface)
            "v" -> Ink(onSurfaceVariant)
            "o" -> Ink(outline)
            "ov" -> Ink(outlineVariant)
            "p", "pt" -> Ink(primary)
            "op" -> Ink(onPrimary)
            "pc" -> Ink(primaryContainer)
            "opc" -> Ink(onPrimaryContainer)
            "sc" -> Ink(secondaryContainer)
            "osc" -> Ink(onSecondaryContainer)
            "tc" -> Ink(tertiary)
            "otc" -> Ink(onTertiary)
            "ts" -> Ink(panels.soft)
            "line" -> Ink(line = outline)
            "box" -> Ink(line = onSurfaceVariant, width = 2f)
            "tick" -> Ink(line = onPrimary, width = 2f)
            "track" -> Ink(surfaceContainerHighest, outline, 2f)
            "white" -> Ink(Color.White)
            "veil" -> Ink(Color.Black.copy(alpha = .53f))
            "scrim" -> Ink(Color.Black.copy(alpha = .8f))
            "wdim" -> Ink(Color.White.copy(alpha = .4f))
            "p2" -> Ink(lerp(Color.White, primary, .45f))
            "like" -> Ink(Color(0xFFE5486B))
            "sun" -> Ink(Color(0xFFFFC24B))
            // What SponsorBlock uses for each kind of segment.
            "seg1" -> Ink(Color(0xFF00D400))
            "seg2" -> Ink(Color(0xFF008FD6))
            "seg3" -> Ink(Color(0xFFCC00FF))
            "seg4" -> Ink(Color(0xFFFFE500))
            "seg5" -> Ink(Color(0xFF00E5E5))
            "seg6" -> Ink(Color(0xFF1A1AF0))
            "seg7" -> Ink(Color(0xFFFF9900))
            "seg8" -> Ink(Color(0xFF7300FF))
            "ab" -> Ink(abyss)
            "f2" -> Ink(lerp(Color.White, primaryContainer, .25f))
            "a1" -> Ink(lerp(primaryContainer, primary, .22f))
            "a2" -> Ink(lerp(abyss, primary, .45f))
            "a3" -> Ink(lerp(panels.soft, tertiary, .35f))
            "a4" -> Ink(lerp(panels.soft, tertiary, .45f))
            "dash" -> Ink(line = primaryContainer, width = 2f, dash = 2f to 8f)
            "slash" -> Ink(line = panels.soft, width = 9f)
            "stem" -> Ink(line = primary, width = 7f)
            "sea" -> Ink(panels.hero)
            "osea" -> Ink(panels.onHero)
            "wave1" -> Ink(panels.onHero.copy(alpha = .22f))
            "wave2" -> Ink(panels.onHero.copy(alpha = .32f))
            else -> Ink(hex(name))
        }
    }

    /** An app icon's own colour, such as "#FFE1DF" or "#000". */
    private fun hex(name: String): Color {
        val digits = name.removePrefix("#").let { if (it.length == 3) it.map { c -> "$c$c" }.joinToString("") else it }
        require(name.startsWith("#") && digits.length == 6) { "Unknown ink: $name" }
        return Color(0xFF000000 or digits.toLong(16))
    }
}
