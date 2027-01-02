package io.github.shoalapps.shoal.ui

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.DrawStyle
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.w3c.dom.Element
import java.util.concurrent.ConcurrentHashMap

/** How wide and high the drawn screens are, in their own units. */
internal const val SCREEN_WIDTH = 412f
internal const val SCREEN_HEIGHT = 892f

/**
 * One of the drawings in assets/screens, as wide as it's given room for and cut off below: an app's screen with
 * made-up content, in the colours in use, under the phone's own status bar.
 */
@Composable
internal fun DrawnScreen(name: String, status: PhoneStatus, modifier: Modifier = Modifier) {
    val context = LocalContext.current.applicationContext
    val scheme = MaterialTheme.colorScheme
    val inks = remember(scheme) { Inks(scheme) }
    val brush = remember { ScreenBrush() }
    val marks by produceState(Drawings.ready(name), name) { value = withContext(Dispatchers.Default) { Drawings.of(context, name) } }
    Canvas(modifier.background(scheme.surface)) {
        scale(size.width / SCREEN_WIDTH, Offset.Zero) {
            marks?.let { with(brush) { draw(it, inks, status) } }
            drawStatus(status, inks.of("s").fill ?: Color.Black, brush)
        }
    }
}

/** The drawings that have been read, which there are only a few of. */
private object Drawings {
    private val read = ConcurrentHashMap<String, List<Mark>>()
    @Volatile private var symbols: Map<String, Element>? = null

    fun ready(name: String): List<Mark>? = read[name]

    @Synchronized
    fun of(context: Context, name: String): List<Mark> = read.getOrPut(name) {
        fun file(of: String) = context.assets.open("screens/$of.svg").bufferedReader().use { it.readText() }
        Drawing.read(file(name), symbols ?: Drawing.symbols(file("symbols")).also { symbols = it })
    }
}

/** Draws marks, and keeps what's costly to make for the next time. */
private class ScreenBrush {
    private val outlines = HashMap<Mark, Path>()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)
    private val faces = HashMap<Int, Typeface>()

    fun DrawScope.draw(marks: List<Mark>, inks: Inks, status: PhoneStatus) {
        for (mark in marks) when (mark) {
            is Mark.Box -> inked(inks.of(mark.ink)) { colour, style ->
                drawRoundRect(colour, Offset(mark.x, mark.y), Size(mark.width, mark.height), CornerRadius(mark.round), style)
            }
            is Mark.Oval -> inked(inks.of(mark.ink)) { colour, style ->
                drawOval(colour, Offset(mark.x - mark.across, mark.y - mark.down), Size(mark.across * 2, mark.down * 2), style = style)
            }
            is Mark.Shape -> {
                val outline = outlines.getOrPut(mark) {
                    PathParser().parsePathString(mark.outline).toPath().apply { if (mark.evenOdd) fillType = PathFillType.EvenOdd }
                }
                inked(inks.of(mark.ink)) { colour, style -> drawPath(outline, colour, style = style) }
            }
            is Mark.Words -> words(mark, inks, status)
            is Mark.Group -> withTransform({
                mark.within?.let { clipPath(outlines.getOrPut(it) { it.outline() }) }
                translate(mark.x, mark.y)
                if (mark.turn != 0f) rotate(mark.turn, Offset.Zero)
                scale(mark.scale, mark.scale, Offset.Zero)
            }) { draw(mark.marks, inks, status) }
        }
    }

    private fun Mark.Box.outline() = Path().apply { addRoundRect(RoundRect(x, y, x + width, y + height, CornerRadius(round))) }

    private inline fun inked(ink: Ink, mark: (Color, DrawStyle) -> Unit) {
        ink.fill?.let { mark(it, Fill) }
        ink.line?.let { mark(it, Stroke(ink.width, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = ink.dash?.let { (on, off) -> PathEffect.dashPathEffect(floatArrayOf(on, off)) })) }
    }

    private fun DrawScope.words(words: Mark.Words, inks: Inks, status: PhoneStatus) {
        fun Mark.Piece.said() = if (text == "{date}") status.date else text
        var x = words.x
        if (words.anchor > 0) x -= words.anchor * words.pieces.sumOf { (it.space + it.asked().measureText(it.said())).toDouble() }.toFloat()
        for (piece in words.pieces) {
            x += piece.space
            val how = piece.asked()
            how.color = (inks.of(piece.ink).fill ?: Color.Black).toArgb()
            how.isStrikeThruText = piece.ink.endsWith(" gone")
            how.isUnderlineText = piece.ink.endsWith(" link")
            drawIntoCanvas { it.nativeCanvas.drawText(piece.said(), x, words.y, how) }
            x += how.measureText(piece.said())
        }
    }

    private fun Mark.Piece.asked() = lettering(size, weight)

    fun lettering(size: Float, weight: Int): Paint = paint.apply {
        textSize = size
        typeface = faces.getOrPut(weight) {
            if (Build.VERSION.SDK_INT >= 28) Typeface.create(Typeface.SANS_SERIF, weight, false)
            else if (weight >= 600) Typeface.DEFAULT_BOLD else if (weight >= 500) Typeface.create("sans-serif-medium", Typeface.NORMAL) else Typeface.DEFAULT
        }
        isStrikeThruText = false
        isUnderlineText = false
    }
}

/** The time on the left, and on the right whatever the phone's status bar would show, laid out as the website does. */
private fun DrawScope.drawStatus(status: PhoneStatus, colour: Color, brush: ScreenBrush) {
    val time = brush.lettering(14f, 500).apply { color = colour.toArgb() }
    drawIntoCanvas { it.nativeCanvas.drawText(status.time, 24f, 32f, time) }

    val faint = colour.copy(alpha = .3f)
    var right = 386f
    /** Room for the next thing to the left, on a grid of 24 units. */
    fun next(draw: DrawScope.() -> Unit) {
        right -= 18f
        withTransform({ translate(right, 18f); scale(.75f, .75f, Offset.Zero) }) { draw() }
        right -= 2f
    }
    next {
        drawPath(StatusIcons.battery, faint)
        clipRect(top = 22f - 20f * status.battery.coerceIn(.06f, 1f), left = 0f, right = 24f, bottom = 24f) { drawPath(StatusIcons.battery, colour) }
    }
    if (status.charging) next { drawPath(StatusIcons.bolt, colour) }
    status.mobile?.let { bars ->
        next {
            for (i in 0 until PhoneStatus.BARS) {
                val high = 6f + 4f * i
                drawRoundRect(if (i < bars) colour else faint, Offset(2.5f + 5f * i, 20f - high), Size(3.6f, high), CornerRadius(1.4f))
            }
        }
    }
    if (status.airplane) next { drawPath(StatusIcons.plane, colour) }
    status.wifi?.let { bars ->
        next {
            fun fan(of: Color, reach: Float) = drawArc(of, 225f, 90f, true, Offset(12f - reach, 20f - reach), Size(reach * 2, reach * 2))
            fan(faint, 16f)
            if (bars > 0) fan(colour, 16f * bars / PhoneStatus.BARS)
        }
    }
    when (status.ringer) {
        PhoneStatus.Ringer.ON -> Unit
        PhoneStatus.Ringer.VIBRATE -> next { drawPath(StatusIcons.vibrate, colour) }
        PhoneStatus.Ringer.SILENT -> next { drawPath(StatusIcons.silent, colour) }
    }
    if (status.alarm) next { drawPath(StatusIcons.alarm, colour) }
}

/** Material's icons for a status bar, on a grid of 24 units. */
private object StatusIcons {
    private fun path(data: String) = PathParser().parsePathString(data).toPath()
    val battery = path("M15.67 4H14V3c0-.55-.45-1-1-1h-2c-.55 0-1 .45-1 1v1H8.33C7.6 4 7 4.6 7 5.33v15.33C7 21.4 7.6 22 8.34 22h7.32c.74 0 1.34-.6 1.34-1.33V5.33C17 4.6 16.4 4 15.67 4z")
    val bolt = path("M13 3 6 13.5h5L10 21 18 10h-5.5z")
    val plane = path("M21 16v-2l-8-5V3.5c0-.83-.67-1.5-1.5-1.5S10 2.67 10 3.5V9l-8 5v2l8-2.5V19l-2 1.5V22l3.5-1 3.5 1v-1.5L13 19v-5.5l8 2.5z")
    val vibrate = path("M0 15h2V9H0v6zm3 2h2V7H3v10zm19-8v6h2V9h-2zm-3 8h2V7h-2v10zM16.5 3h-9C6.67 3 6 3.67 6 4.5v15c0 .83.67 1.5 1.5 1.5h9c.83 0 1.5-.67 1.5-1.5v-15c0-.83-.67-1.5-1.5-1.5zM16 19H8V5h8v14z")
    val silent = path("M16.5 12c0-1.77-1.02-3.29-2.5-4.03v2.21l2.45 2.45c.03-.2.05-.41.05-.63zm2.5 0c0 .94-.2 1.82-.54 2.64l1.51 1.51C20.63 14.91 21 13.5 21 12c0-4.28-2.99-7.86-7-8.77v2.06c2.89.86 5 3.54 5 6.71zM4.27 3L3 4.27 7.73 9H3v6h4l5 5v-6.73l4.25 4.25c-.67.52-1.42.93-2.25 1.18v2.06c1.38-.31 2.63-.95 3.69-1.81L19.73 21 21 19.73l-9-9L4.27 3zM12 4L9.91 6.09 12 8.18V4z")
    val alarm = path("M22 5.72l-4.6-3.86-1.29 1.53 4.6 3.86L22 5.72zM7.88 3.39L6.6 1.86 2 5.71l1.29 1.53 4.59-3.85zM12.5 8H11v6l4.75 2.85.75-1.23-4-2.37V8zM12 4c-4.97 0-9 4.03-9 9s4.02 9 9 9c4.97 0 9-4.03 9-9s-4.03-9-9-9zm0 16c-3.87 0-7-3.13-7-7s3.13-7 7-7 7 3.13 7 7-3.13 7-7 7z")
}
