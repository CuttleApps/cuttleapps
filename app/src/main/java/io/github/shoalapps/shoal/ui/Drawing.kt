package io.github.shoalapps.shoal.ui

import org.w3c.dom.Element
import org.w3c.dom.Node
import javax.xml.parsers.DocumentBuilderFactory

/**
 * A picture made of shapes and words, read from the little of SVG that tools/import-screens.py writes. What says
 * how a mark looks is a role in [Inks] rather than a colour, so a drawing follows the theme.
 */
internal sealed interface Mark {
    data class Box(val x: Float, val y: Float, val width: Float, val height: Float, val round: Float, val ink: String) : Mark
    data class Oval(val x: Float, val y: Float, val across: Float, val down: Float, val ink: String) : Mark
    /** An outline in SVG's own words. */
    data class Shape(val outline: String, val evenOdd: Boolean, val ink: String) : Mark
    /** Words on the line at [y], one piece after another. [anchor] says which end of them is at [x]: 0 for the start, .5 or 1. */
    data class Words(val x: Float, val y: Float, val anchor: Float, val pieces: List<Piece>) : Mark
    data class Piece(val text: String, val size: Float, val weight: Int, val ink: String, val space: Float = 0f)
    data class Group(val marks: List<Mark>, val x: Float = 0f, val y: Float = 0f, val scale: Float = 1f, val within: Box? = null) : Mark
}

internal object Drawing {
    /** The drawings that others are made of, by name. */
    fun symbols(svg: String): Map<String, Element> = elements(root(svg)).associateBy { it.getAttribute("id") }

    fun read(svg: String, symbols: Map<String, Element>): List<Mark> = root(svg).let { root ->
        marks(root, Inside(symbols, elements(root).flatMap(::clips).associate { it }), ink = null)
    }

    private class Inside(val symbols: Map<String, Element>, val clips: Map<String, Mark.Box>)

    private fun root(svg: String): Element = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(svg.byteInputStream()).documentElement

    private fun elements(of: Element): List<Element> = (0 until of.childNodes.length).map { of.childNodes.item(it) }.filterIsInstance<Element>()

    private fun clips(of: Element): List<Pair<String, Mark.Box>> =
        if (of.tagName == "clipPath") listOf(of.getAttribute("id") to box(elements(of).single(), "")) else elements(of).flatMap(::clips)

    /** What's in [of]. A symbol's parts have no ink of their own, so they get the one it's used with. */
    private fun marks(of: Element, inside: Inside, ink: String?): List<Mark> = elements(of).flatMap { mark(it, inside, ink) }

    private fun mark(e: Element, inside: Inside, given: String?): List<Mark> {
        val ink = given ?: e.getAttribute("class").ifEmpty { e.getAttribute("fill") }.ifEmpty { "s" }
        return when (e.tagName) {
            "rect" -> listOf(box(e, ink))
            "circle" -> e.number("r").let { listOf(Mark.Oval(e.number("cx"), e.number("cy"), it, it, ink)) }
            "ellipse" -> listOf(Mark.Oval(e.number("cx"), e.number("cy"), e.number("rx"), e.number("ry"), ink))
            "path" -> listOf(Mark.Shape(e.getAttribute("d"), e.getAttribute("fill-rule") == "evenodd", ink))
            "text" -> listOf(words(e))
            "g" -> {
                val clip = e.getAttribute("clip-path").removeSurrounding("url(#", ")").takeIf { it.isNotEmpty() }?.let(inside.clips::getValue)
                moved(e.getAttribute("transform"), marks(e, inside, given), clip)
            }
            "use" -> {
                val symbol = inside.symbols.getValue(e.getAttribute("href").removePrefix("#"))
                if (symbol.tagName == "symbol") listOf(Mark.Group(marks(symbol, inside, ink), e.number("x"), e.number("y"), e.number("width") / GRID))
                else moved(e.getAttribute("transform"), mark(symbol, inside, ink), null)
            }
            "clipPath" -> emptyList()
            else -> error("Nothing draws a ${e.tagName}")
        }
    }

    /** "translate(1 2) scale(3) translate(4 5)", the last of which happens first. */
    private fun moved(transform: String, marks: List<Mark>, clip: Mark.Box?): List<Mark> {
        val steps = STEP.findAll(transform).toList()
        check(steps.sumOf { it.value.length } + maxOf(0, steps.size - 1) == transform.length) { "Unknown move: $transform" }
        var out = marks
        for (step in steps.asReversed()) {
            val (kind, first, second) = step.destructured
            out = listOf(if (kind == "scale") Mark.Group(out, scale = first.toFloat()) else Mark.Group(out, first.toFloat(), second.toFloat()))
        }
        return if (clip == null) out else listOf(Mark.Group(out, within = clip))
    }

    private fun box(e: Element, ink: String) = Mark.Box(e.number("x"), e.number("y"), e.number("width"), e.number("height"), e.number("rx"), ink)

    private fun words(e: Element): Mark.Words {
        fun piece(of: Element) = Mark.Piece(of.textContent, of.number("font-size"), of.number("font-weight", 400f).toInt(), of.getAttribute("class"), of.number("dx"))
        val anchor = when (e.getAttribute("text-anchor")) { "middle" -> .5f; "end" -> 1f; else -> 0f }
        val pieces = if (e.firstChild?.nodeType == Node.ELEMENT_NODE) elements(e).map(::piece) else listOf(piece(e))
        return Mark.Words(e.number("x"), e.number("y"), anchor, pieces)
    }

    private fun Element.number(name: String, otherwise: Float = 0f) = getAttribute(name).toFloatOrNull() ?: otherwise

    private val STEP = Regex("""(translate|scale)\((-?[\d.]+)(?: (-?[\d.]+))?\)""")
    /** Icons are drawn on a grid of this many units. */
    private const val GRID = 24f
}
