package io.github.shoalapps.shoal.ui

import android.animation.ValueAnimator
import android.text.format.DateUtils
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.shoalapps.common.ui.LocalisedText as Text
import io.github.shoalapps.shoal.Graph
import io.github.shoalapps.shoal.data.Catalog
import io.github.shoalapps.shoal.data.ShoalApp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** What the card at the top of the home screen has to say. */
internal fun tideTitle(problem: String?, ready: Int, checking: Boolean, checkedBefore: Boolean, everythingCurrent: Boolean): String = when {
    problem != null -> problem
    ready == 1 -> "1 update ready"
    ready > 1 -> "$ready updates ready"
    !checkedBefore && checking -> "Checking…"
    everythingCurrent -> "All your apps are up to date"
    else -> "No updates waiting"
}

/** How things stand, in words and with the cuttlefish at sea. It's asleep during a break from updates, which is over when it [resumes]. */
@Composable
internal fun TideCard(problem: String?, ready: Int, everythingCurrent: Boolean, wifiOnly: Boolean, autoUpdate: Boolean, silent: Boolean, resumes: Long? = null, shoal: List<Swimmer> = emptyList(), onFish: (ShoalApp) -> Unit = {}, onUpdateAll: () -> Unit) {
    val scope = rememberCoroutineScope()
    val colours = MaterialTheme.colorScheme
    val sky by rememberSky()
    // Stars need a dark sky, so with a light theme the card changes places with its words at night.
    val night = problem == null && !sky.day && colours.primaryContainer.luminance() > colours.onPrimaryContainer.luminance()
    val card by animateColorAsState(if (problem != null) colours.surfaceContainerHigh else if (night) colours.onPrimaryContainer else colours.primaryContainer, label = "card")
    val words = if (problem != null) colours.onSurface else if (night) colours.primaryContainer else colours.onPrimaryContainer
    val pills = ButtonDefaults.buttonColors(words, card, words.copy(alpha = .16f), words.copy(alpha = .7f))
    val quiet = ButtonDefaults.buttonColors(words.copy(alpha = .12f), words, words.copy(alpha = .08f), words.copy(alpha = .7f))
    Surface(shape = BigPanel, color = card, contentColor = words, modifier = Modifier.fillMaxWidth()) {
        Column {
            Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 24.dp)) {
                Text(
                    tideTitle(problem, ready, Graph.checking, Graph.lastCheck > 0, everythingCurrent), Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    style = if (problem != null) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.displaySmall,
                )
                val line = when {
                    problem != null -> null
                    resumes != null -> "Updates start again: ${fromNow(resumes)}"
                    ready == 0 && sky.newYear -> "Happy New Year!"
                    ready > 1 -> if (wifiOnly) "Downloads on Wi-Fi, one tap for all of them" else "One tap for all of them"
                    ready == 1 || !autoUpdate -> null
                    silent -> "Updates install by themselves."
                    else -> "Looks for updates every hour."
                }
                line?.let { Text(it, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 8.dp)) }
                LastChecked(Graph.lastCheck)
                FlowRow(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (ready > 1) Pill(onUpdateAll, enabled = !Graph.updatingAll, colours = pills, height = 56.dp) { Text("Update all", style = MaterialTheme.typography.titleMedium) }
                    else Pill({ scope.launch { Graph.check() } }, enabled = !Graph.checking, colours = if (problem != null) pills else quiet) {
                        Text(if (Graph.checking) "Checking…" else if (problem != null) "Try again" else "Check now")
                    }
                    if (resumes != null && problem == null) Pill({ Graph.store.takeBreak(0) }, colours = quiet) { Text("End the break") }
                }
            }
            Sea(card, seen(if (night) colours.inversePrimary else colours.primary, card, words), sky, resumes != null && problem == null, shoal, onFish)
        }
    }
}

/**
 * The cuttlefish on the waves. The sea calms down after a while, so it doesn't use the battery for
 * as long as the screen is on. Touching it, or looking for updates, sends the cuttlefish on a lap.
 *
 * The [shoal] swims behind: a smaller cuttlefish for each app that's installed, which leaps while an
 * update waits. Touching one of those calls [onFish].
 *
 * The sky over them follows the clock, with a sun by day and the moon in its real phase by night.
 * At the New Year there are fireworks. While it's [asleep], the cuttlefish says so.
 */
@Composable
private fun Sea(behind: Color, colour: Color, sky: Sky, asleep: Boolean, shoal: List<Swimmer>, onFish: (ShoalApp) -> Unit) {
    val fish = remember { SwimmingCuttlefish() }
    val emblems = remember { Emblems() }
    val swimmers by rememberUpdatedState(shoal)
    val touched by rememberUpdatedState(onFish)
    val water = remember { Path() }
    val moves = remember { ValueAnimator.areAnimatorsEnabled() }
    val tide = remember { Animatable(0f) }
    val lap = remember { Animatable(0f) }
    var stirred by remember { mutableIntStateOf(0) }
    LaunchedEffect(Graph.checking) { if (Graph.checking) stirred++ }
    // A newly installed app's cuttlefish joins with a lap.
    var known by remember { mutableIntStateOf(shoal.size) }
    LaunchedEffect(shoal.size) {
        if (shoal.size > known) stirred++
        known = shoal.size
    }
    LaunchedEffect(stirred) {
        if (!moves) return@LaunchedEffect
        // Whole waves of both kinds, so it can start again from nothing without a jump.
        tide.snapTo(tide.value % 2f)
        launch { tide.animateTo(6f, tween(15_000, easing = CALMING)) }
        if (stirred > 0) {
            // Touched again part-way round: carry on from there.
            lap.animateTo(1f, tween((LAP * (1 - lap.value)).toInt().coerceAtLeast(1), easing = if (lap.value > 0f) LinearEasing else FastOutSlowInEasing))
            lap.snapTo(0f)
        }
    }
    Canvas(Modifier.fillMaxWidth().height(96.dp).clipToBounds().pointerInput(Unit) {
        detectTapGestures { at ->
            val reach = 24.dp.toPx()
            val length = FOLLOWER.dp.toPx()
            val hit = swimmers.indices.firstOrNull { abs(swimAt(followerStart(it), size.width.toFloat(), length, lapOf(lap.value, it + 1)) - at.x) < reach }
            if (hit != null) touched(swimmers[hit].app) else stirred++
        }
    }) {
        val length = 46.dp.toPx()
        val x = swimAt(LEADER_START, size.width, length, lap.value)
        val swimming = lap.value > 0f
        val turn = 2 * PI.toFloat()
        val beat = if (swimming) lap.value * 5 else tide.value
        fun surface(at: Float) = size.height * .52f + 5.dp.toPx() * sin((at / 150.dp.toPx() - tide.value) * turn)

        drawSky(sky, size.height * .42f, tide.value, colour, behind, water)
        fill(water, colour.copy(alpha = .16f)) { at -> size.height * .42f + 4.dp.toPx() * sin((at / 210.dp.toPx() + tide.value * .5f + .3f) * turn) }
        shoal.forEachIndexed { i, swimmer ->
            val long = FOLLOWER.dp.toPx()
            val at = swimAt(followerStart(i), size.width, long, lapOf(lap.value, i + 1))
            val leap = if (swimmer.ready && !swimming) leapOf(tide.value, i) else 0f
            val height = sin(leap * PI.toFloat())
            // Nose up on the way out of the water, and down on the way back in.
            val tilt = if (leap > 0f) -28f * cos(leap * PI.toFloat()) else 7f * cos((at / 150.dp.toPx() - tide.value) * turn)
            val middle = Offset(at, surface(at) + 4.dp.toPx() - 22.dp.toPx() * height)
            drawCuttlefish(fish, middle, long, tilt, sin((beat + (i + 1) * .3f) * turn), fishColour(swimmer.app, behind), behind)
            emblems.of(swimmer.app)?.let { drawEmblem(it, middle, long, tilt, behind) }
        }
        val slope = 7f * cos((x / 150.dp.toPx() - tide.value) * turn)
        drawCuttlefish(fish, Offset(x, surface(x) + 2.dp.toPx()), length, slope, sin(beat * turn), colour, behind)
        if (asleep && !swimming) for (i in 0 until 3) drawZ((tide.value * .5f + .1f + i / 3f) % 1f, Offset(x + length * .3f, surface(x) - 14.dp.toPx()), colour, water)
        if (swimming) for (i in 0 until 5) {
            val life = (beat + i / 5f) % 1f
            drawCircle(
                colour.copy(alpha = .7f * (1 - life)), (1.5f + i % 3).dp.toPx(),
                Offset(x - length * (.6f + life), surface(x) - (4 + 14 * life + i % 2 * 5).dp.toPx()), style = Stroke(1.dp.toPx()),
            )
        }
        fill(water, colour.copy(alpha = .24f)) { at -> surface(at) + 9.dp.toPx() }
    }
}

/**
 * [colour] if it stands out from what's [behind] it, and otherwise the colour of the [words] there, which always does.
 * With more contrast chosen in Android's settings, the main colour and its card are both dark.
 */
internal fun seen(colour: Color, behind: Color, words: Color): Color {
    val (dark, light) = listOf(colour.luminance(), behind.luminance()).sorted()
    return if ((light + .05f) / (dark + .05f) >= 3f) colour else words
}

/** An app's cuttlefish in the sea. It's [ready] when an update to the app is waiting. */
internal data class Swimmer(val app: ShoalApp, val ready: Boolean)

/** The apps that swim behind Cuttle Apps' own cuttlefish: the others that are installed. */
internal fun shoalOf(apps: List<ShoalApp>, installed: (ShoalApp) -> Boolean, ready: (ShoalApp) -> Boolean): List<Swimmer> =
    apps.filter { it != Catalog.manager && installed(it) }.map { Swimmer(it, ready(it)) }

/** How far across the sea the [index]th app's cuttlefish rests. */
internal fun followerStart(index: Int) = .55f - .2f * index

/** Where a cuttlefish is part-way round a [lap]: off the right edge, then in again from the left. */
internal fun swimAt(start: Float, width: Float, length: Float, lap: Float): Float {
    val round = width + 2 * length
    return (width * start + length + round * lap) % round - length
}

/** The lap for the cuttlefish [place] places behind the first. Each sets off a little later, and all of them arrive together. */
internal fun lapOf(lap: Float, place: Int): Float = lap.pow(1 + .2f * place)

/** How far through a leap the [index]th cuttlefish is, or 0 in the water, which it always is once the [tide] has settled. */
internal fun leapOf(tide: Float, index: Int): Float = ((tide % 1f - (.1f + .25f * (index % 3))) / .35f).let { if (it > 0f && it < 1f) it else 0f }

/** An app's own colour, lighter on a dark card so it still shows. */
internal fun fishColour(app: ShoalApp, behind: Color): Color {
    val light = behind.luminance() > .3f
    return when (app) {
        Catalog.video -> if (light) Color(0xFFC62F35) else Color(0xFFFFB3AE)
        Catalog.cinema -> if (light) Color(0xFF6A45C6) else Color(0xFFD3BFFF)
        Catalog.social -> if (light) Color(0xFF0062C4) else Color(0xFFA9D0FF)
        else -> if (light) Color.Black else Color.White
    }
}

/** What each app's icon has on its cuttlefish, in the icon's 108 unit grid. */
internal class Emblems {
    private fun path(data: String) = PathParser().parsePathString(data).toPath()
    private val play = path("M50.76,42.12L50.76,50.22Q50.76,50.94 51.07,51.12Q51.39,51.3 52.02,50.94L59.04,46.89Q59.67,46.53 59.67,46.17Q59.67,45.81 59.04,45.45L52.02,41.4Q51.39,41.04 51.07,41.22Q50.76,41.4 50.76,42.12Z")
    private val bubble = path("M50.6,40.2Q47.6,40.2 47.6,43.2L47.6,45.8Q47.6,48.59 50.2,48.79L50.2,51.4Q50.2,51.87 50.41,52Q50.55,52.08 50.8,52L53.49,48.8L57.4,48.8Q60.4,48.8 60.4,45.8L60.4,43.2Q60.4,40.2 57.4,40.2Z")
    private val nib = path("M51.4,38.6Q50.7,41.6 49,44.4Q50.49,48.32 53.55,52.06L53.55,45.22C53.05,45.04 52.7,44.56 52.7,44C52.7,43.28 53.28,42.7 54,42.7C54.72,42.7 55.3,43.28 55.3,44C55.3,44.56 54.95,45.04 54.45,45.22L54.45,52.06Q57.51,48.32 59,44.4Q57.3,41.6 56.6,38.6Z")
    fun of(app: ShoalApp) = when (app) {
        // A play button on both icons. Their colours tell them apart.
        Catalog.video, Catalog.cinema -> play
        Catalog.social -> bubble
        Catalog.reminders -> nib
        else -> null
    }
}

/** [emblem] the right way up on the mantle of a cuttlefish drawn by [drawCuttlefish] with the same middle, length and tilt. */
internal fun DrawScope.drawEmblem(emblem: Path, middle: Offset, length: Float, tilt: Float, colour: Color) {
    val unit = length / 37f
    withTransform({
        translate(middle.x, middle.y)
        rotate(tilt, Offset.Zero)
        translate(unit * 8f, 0f)
        scale(unit, unit, Offset.Zero)
        translate(-54f, -45.8f)
    }) { drawPath(emblem, colour) }
}

/** One of a sleeper's Zs, [life] of the way from its beginning at [from] to its end higher up. */
private fun DrawScope.drawZ(life: Float, from: Offset, colour: Color, path: Path) {
    val wide = (4 + 5 * life).dp.toPx()
    val middle = from + Offset(16.dp.toPx() * life + 2.dp.toPx() * sin(life * 6), -22.dp.toPx() * life)
    path.rewind()
    path.moveTo(middle.x - wide / 2, middle.y - wide / 2)
    path.relativeLineTo(wide, 0f)
    path.relativeLineTo(-wide, wide)
    path.relativeLineTo(wide, 0f)
    // It comes and goes softly.
    drawPath(path, colour.copy(alpha = sin(life * PI.toFloat()).pow(.6f)), style = Stroke(1.8f.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** Water from [top] down to the bottom. */
private fun DrawScope.fill(path: Path, colour: Color, top: (Float) -> Float) {
    path.rewind()
    path.moveTo(0f, size.height)
    var at = 0f
    val step = 4.dp.toPx()
    while (at < size.width + step) {
        path.lineTo(at, top(at))
        at += step
    }
    path.lineTo(size.width + step, size.height)
    path.close()
    drawPath(path, colour)
}

private const val LAP = 2200
private const val LEADER_START = .8f
/** How long an app's cuttlefish is, in dp. */
private const val FOLLOWER = 38
private val CALMING = CubicBezierEasing(.25f, .5f, .5f, 1f)

/** When Cuttle Apps last heard from GitHub, kept up to date while it's on screen. */
@Composable
private fun LastChecked(time: Long) {
    if (time <= 0) return
    val now by produceState(System.currentTimeMillis(), time) {
        while (true) {
            value = System.currentTimeMillis()
            delay(60_000)
        }
    }
    Text(
        if (now - time < DateUtils.MINUTE_IN_MILLIS) "Last checked just now" else "Last checked ${DateUtils.getRelativeTimeSpanString(time, now, DateUtils.MINUTE_IN_MILLIS)}",
        style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 2.dp),
    )
}
