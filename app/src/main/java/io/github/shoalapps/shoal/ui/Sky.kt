package io.github.shoalapps.shoal.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay

/**
 * The sky over the cuttlefish. The sun, or at night the moon, is [across] the sky from 0, rising, to 1, setting.
 * [glow] is how red the horizon is and [stars] how bright they are, both up to 1. [moon] is the moon's phase:
 * 0 is new, a half is full. There are [fireworks] around the New Year, and [newYear] is the day itself.
 */
internal data class Sky(val day: Boolean, val across: Float, val glow: Float, val stars: Float, val moon: Float, val fireworks: Boolean = false, val newYear: Boolean = false)

/**
 * The sky at a [minute] of the day. It goes by the clock alone, since knowing when the sun really rises would take
 * knowing where the phone is.
 */
internal fun skyAt(minute: Int, moon: Float): Sky {
    val day = minute in SUNRISE until SUNSET
    val across = if (day) (minute - SUNRISE) / (SUNSET - SUNRISE).toFloat()
        else Math.floorMod(minute - SUNSET, DAY) / (DAY - (SUNSET - SUNRISE)).toFloat()
    // How far from the nearest sunrise or sunset, across midnight too.
    val away = listOf(SUNRISE, SUNSET).minOf { edge -> Math.floorMod(minute - edge, DAY).let { minOf(it, DAY - it) } }
    return Sky(day, across, glow = (1 - away / 75f).coerceAtLeast(0f), stars = if (day) 0f else (away / 60f).coerceAtMost(1f), moon = moon)
}

/** The moon's phase at [time]: 0 is new, a half is full. It counts whole moons from the new one of 6 January 2000. */
internal fun moonPhase(time: Long): Float {
    val moons = (time - NEW_MOON) / MOON
    return (moons - kotlin.math.floor(moons)).toFloat()
}

/** The sky now, kept up to date while it's on screen. */
@Composable
internal fun rememberSky(): State<Sky> = produceState(skyNow()) {
    while (true) {
        value = skyNow()
        delay(60_000)
    }
}

private fun skyNow(): Sky = Calendar.getInstance().let {
    val minute = it.get(Calendar.HOUR_OF_DAY) * 60 + it.get(Calendar.MINUTE)
    val day = it.get(Calendar.DAY_OF_YEAR)
    // The year may have 366 days.
    skyAt(minute, moonPhase(it.timeInMillis)).copy(fireworks = fireworksAt(day, it.getActualMaximum(Calendar.DAY_OF_YEAR), minute), newYear = day == 1)
}

/** Whether there are fireworks at a [minute] of the [day]th day of a year with [days]: on New Year's Eve and the night after. */
internal fun fireworksAt(day: Int, days: Int, minute: Int): Boolean =
    minute >= SUNSET && (day == days || day == 1) || minute < SUNRISE && day <= 2

/** Draws [sky] down to the [horizon]. [colour] is for what has no colour of its own, and [behind] is the card's. */
internal fun DrawScope.drawSky(sky: Sky, horizon: Float, tide: Float, colour: Color, behind: Color, path: Path) {
    val light = behind.luminance() > .3f
    if (sky.glow > 0f) drawRect(
        Brush.verticalGradient(listOf(Color.Transparent, SUNSET_RED.copy(alpha = (if (light) .5f else .4f) * sky.glow)), endY = horizon + 8.dp.toPx()),
        size = Size(size.width, size.height),
    )
    // It comes up out of the water and goes back into it.
    val middle = Offset(size.width * (.06f + .88f * sky.across), horizon + 4.dp.toPx() - (horizon - 11.dp.toPx()) * sin(sky.across * PI.toFloat()))
    val night = if (light) colour else Color(0xFFFFF1C9)
    if (sky.stars > 0f) STARS.forEachIndexed { i, (x, y, r) ->
        val star = Offset(size.width * x, y.dp.toPx())
        if ((star - middle).getDistance() < 13.dp.toPx()) return@forEachIndexed
        val twinkle = .65f + .35f * sin((tide + i * .37f) * 2 * PI.toFloat())
        drawCircle(night.copy(alpha = .75f * sky.stars * twinkle), r.dp.toPx(), star)
    }
    if (sky.fireworks) FIREWORKS.forEachIndexed { i, (x, y, colour) -> drawFirework(Offset(size.width * x, y.dp.toPx()), (tide + .2f + i * .23f) % 1f, if (light) night else colour) }
    if (sky.day) drawSun(middle, sky.glow, light) else drawMoon(middle, sky.moon, night, path)
}

private fun DrawScope.drawSun(middle: Offset, glow: Float, light: Boolean) {
    val high = if (light) Color(0xFFF5A300) else Color(0xFFFFCB52)
    val sun = androidx.compose.ui.graphics.lerp(high, SUNSET_RED, glow)
    drawCircle(sun.copy(alpha = .2f), 12.5f.dp.toPx(), middle)
    drawCircle(sun, 6.5f.dp.toPx(), middle)
    for (i in 0 until 8) {
        val way = Offset(cos(i * PI.toFloat() / 4), sin(i * PI.toFloat() / 4))
        drawLine(sun, middle + way * 9.dp.toPx(), middle + way * 11.dp.toPx(), 1.5f.dp.toPx(), StrokeCap.Round)
    }
}

/** One firework around its [middle], from the bang at a [life] of 0 until it has faded at 1. */
private fun DrawScope.drawFirework(middle: Offset, life: Float, colour: Color) {
    // Fast at first, then slowing down and sinking.
    val out = 1 - (1 - life) * (1 - life)
    val reach = 15.dp.toPx() * out
    val sunk = Offset(0f, 5.dp.toPx() * life * life)
    val faded = colour.copy(alpha = (1.4f * (1 - life)).coerceAtMost(1f))
    for (i in 0 until 12) {
        val way = Offset(cos(i * PI.toFloat() / 6), sin(i * PI.toFloat() / 6)) * if (i % 2 == 0) 1f else .65f
        drawLine(faded.copy(alpha = faded.alpha * .5f), middle + sunk + way * reach * .55f, middle + sunk + way * reach, 1.dp.toPx(), StrokeCap.Round)
        drawCircle(faded, 1.2f.dp.toPx(), middle + sunk + way * reach)
    }
}

private fun DrawScope.drawMoon(middle: Offset, phase: Float, colour: Color, path: Path) {
    val r = 8.dp.toPx()
    // The part in shadow shows faintly, so there's a moon even when it's new.
    drawCircle(colour.copy(alpha = .22f), r, middle)
    // Lit from the right while it grows, and from the left while it shrinks.
    val growing = phase < .5f
    val edge = cos(phase * 2 * PI.toFloat())
    val half = r * kotlin.math.abs(edge)
    path.rewind()
    path.arcTo(Rect(-r, -r, r, r), -90f, 180f, true)
    path.arcTo(Rect(-half, -r, half, r), 90f, if (edge > 0) -180f else 180f, false)
    path.close()
    withTransform({
        translate(middle.x, middle.y)
        scale(if (growing) 1f else -1f, 1f, Offset.Zero)
    }) { drawPath(path, colour) }
}

private const val DAY = 24 * 60
private const val SUNRISE = 6 * 60 + 30
private const val SUNSET = 19 * 60
private const val NEW_MOON = 947_182_440_000L
private const val MOON = 29.530588853 * 24 * 60 * 60 * 1000
private val SUNSET_RED = Color(0xFFF26B3A)
/** Each firework's place across, its height from the top in dp and its colour. */
private val FIREWORKS = listOf(
    Triple(.12f, 17f, Color(0xFFFFD166)), Triple(.31f, 13f, Color(0xFFFF8FA3)), Triple(.5f, 18f, Color(0xFF7FE7D6)), Triple(.7f, 12f, Color(0xFFFFFFFF)), Triple(.9f, 17f, Color(0xFFC7A6FF)),
)
/** Each star's place across, its height from the top in dp and its size in dp. */
private val STARS = listOf(
    Triple(.05f, 9f, 1.3f), Triple(.14f, 22f, 1f), Triple(.23f, 6f, 1f), Triple(.33f, 17f, 1.5f), Triple(.42f, 5f, 1f), Triple(.52f, 13f, 1.2f),
    Triple(.61f, 24f, 1f), Triple(.68f, 7f, 1.5f), Triple(.77f, 16f, 1f), Triple(.87f, 5f, 1.2f), Triple(.95f, 19f, 1.4f),
)
