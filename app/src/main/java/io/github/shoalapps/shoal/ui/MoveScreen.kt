@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.shoalapps.shoal.ui

import android.animation.ValueAnimator
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import io.github.shoalapps.common.ui.LocalisedIcon as Icon
import io.github.shoalapps.common.ui.LocalisedText as Text
import io.github.shoalapps.shoal.AppLanguage
import io.github.shoalapps.shoal.AppState
import io.github.shoalapps.shoal.DataMover
import io.github.shoalapps.shoal.Graph
import io.github.shoalapps.shoal.data.Catalog
import io.github.shoalapps.shoal.data.Move
import io.github.shoalapps.shoal.data.ShoalApp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** An app that has, or had, its old name here. */
internal data class Mover(val app: ShoalApp, val stage: Move.Stage, val progress: Float)

/** Every app on the way from its old name, looked at again whenever one of them changes. */
@Composable
internal fun rememberMovers(): List<Mover> {
    val context = LocalContext.current
    return Catalog.apps.mapNotNull { app ->
        val state = Graph.states[app.packageName] ?: AppState()
        val installedAt = remember(state.installed) { Move.installedAt(context, app) }
        val oldCopy = remember(state.installed) { Graph.store.oldCopy(app.packageName) }
        Move.stage(app, state.installed, installedAt, oldCopy, busy = state.progress != null)?.let { stage ->
            // Android puts the update in after the download, which is the last bit of the way.
            val progress = state.progress?.let { if (it < 0f) 1f else it } ?: 0f
            Mover(app, stage, progress)
        }
    }
}

/** Looked for again on each return, as they're uninstalled outside Cuttle Apps. */
@Composable
private fun <T> onReturn(look: () -> T): T {
    var returns by remember { mutableIntStateOf(0) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) { lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { returns++ } }
    return remember(returns) { look() }
}

/** What the home screen has to say about old names: how many apps are left, or 0 when they've all moved. Null once that's been seen. */
@Composable
internal fun rememberMoveNotice(): Int? {
    val movers = rememberMovers()
    val seen by Graph.store.moveSeen.collectAsState()
    val left = movers.count { it.stage != Move.Stage.MOVED }
    return when {
        left > 0 -> left
        movers.isEmpty() || seen -> null
        else -> 0
    }
}

/** Leads to [MoveScreen]. */
@Composable
internal fun MoveCard(left: Int, modifier: Modifier, onMoving: () -> Unit) {
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.tertiaryContainer, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 8.dp)) {
            Text(moveTitle(left, moving = false), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                val colours = ButtonDefaults.textButtonColors(contentColor = LocalContentColor.current)
                if (left == 0) TextButton(onClick = { Graph.store.sawMove() }, colors = colours) { Text("Got it") }
                TextButton(onClick = onMoving, colors = colours) { Text(if (left == 0) "See the move" else "Move them over") }
            }
        }
    }
}

internal fun moveTitle(left: Int, moving: Boolean): String = when {
    moving -> "Moving your apps over…"
    left == 0 -> "Your apps all have their Cuttle names"
    left == 1 -> "1 app still has its old name"
    else -> "$left apps still have their old names"
}

/** Takes the apps from their old names to the Cuttle ones, and shows how far each has got. */
@Composable
fun MoveScreen(onBack: () -> Unit, onApp: (ShoalApp) -> Unit) {
    val context = LocalContext.current
    val held by Graph.store.heldPackages.collectAsState()
    val movers = rememberMovers()
    val waiting = movers.filter { it.stage == Move.Stage.WAITING }
    val moving = movers.any { it.stage == Move.Stage.MOVING }
    val leftovers = onReturn { Move.leftovers(context) }
    val ownLeftover = onReturn { Move.canRemoveOwn(context) }
    val download = rememberDownloader()
    LaunchedEffect(Unit) { Graph.checkIfStale() }
    // The home screen needn't say so as well.
    val done = movers.isNotEmpty() && movers.all { it.stage == Move.Stage.MOVED }
    LaunchedEffect(done) { if (done) Graph.store.sawMove() }

    Scaffold(topBar = { TopAppBar(title = { Text("Moving to Cuttle") }, navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") } }) }) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(top = pad.calculateTopPadding()).wrapContentWidth().widthIn(max = 720.dp),
            contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 96.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "sea") {
                val card = MaterialTheme.colorScheme.primaryContainer
                Surface(shape = RoundedCornerShape(28.dp), color = card, contentColor = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.fillMaxWidth()) {
                    Column {
                        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp)) {
                            AnimatedContent(
                                if (movers.isEmpty()) "Nothing here needs moving" else moveTitle(movers.count { it.stage != Move.Stage.MOVED }, moving),
                                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                                transitionSpec = { fadeIn(tween(300)) togetherWith fadeOut(tween(200)) }, label = "title",
                            ) { Text(it, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
                            Text("They're the same apps, so your sign-ins, settings and history stay in place.", Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyMedium)
                            // Not the ones whose version you chose to keep.
                            val able = waiting.map { it.app }.filter(Graph::eligible)
                            AnimatedVisibility(waiting.isNotEmpty() && !moving) {
                                Button(
                                    onClick = { download(able) { Graph.startMove(able, it) } }, enabled = able.isNotEmpty() && !Graph.updatingAll,
                                    modifier = Modifier.padding(top = 12.dp).fillMaxWidth().heightIn(min = 52.dp),
                                ) { Text("Move them over") }
                            }
                        }
                        Crossing(movers, card, MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
            }
            items(movers, key = { it.app.packageName }) { mover ->
                MoverRow(mover, mover.app.packageName in held, onOpen = { onApp(mover.app) }) { download(listOf(mover.app)) { Graph.startInstall(mover.app, it) } }
            }
            if (leftovers.isNotEmpty() || ownLeftover) item(key = "older") {
                Text("Older copies", Modifier.padding(top = 8.dp).semantics { heading() }, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            }
            items(leftovers, key = { "older-${it.packageName}" }) { app ->
                // The new app fetches the data itself, and only then offers to uninstall the old one.
                val installed = Graph.states[app.packageName]?.installed != null
                Leftover("Its Tintloom version is still on this phone. Open ${app.name} once: it brings your data over, then offers to remove the old copy.", app, if (installed) "Open" else "Install") {
                    if (installed) launch(context, app) else download(listOf(app)) { Graph.startInstall(app, it) }
                }
            }
            if (ownLeftover) item(key = "older-own") {
                Leftover("Everything from the Tintloom version is in Cuttle Apps now, so the old copy can go.", Catalog.manager, "Uninstall it") { DataMover.uninstallOld(context) }
            }
        }
    }
}

@Composable
private fun Leftover(words: String, app: ShoalApp, action: String, onAction: () -> Unit) {
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            BubblingIcon(app)
            Column(Modifier.weight(1f)) {
                Text(app.name, localise = false, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(words, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FilledTonalButton(onClick = onAction, Modifier.padding(top = 8.dp)) { Text(action) }
            }
        }
    }
}

/** One app: its old name gives way to the new one as it moves. */
@Composable
private fun MoverRow(mover: Mover, held: Boolean, onOpen: () -> Unit, onInstall: () -> Unit) {
    val app = mover.app
    val state = Graph.states[app.packageName] ?: AppState()
    val moved = mover.stage == Move.Stage.MOVED
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.clickable(onClickLabel = AppLanguage.text("Details"), onClick = onOpen).padding(14.dp).animateContentSize(spring(stiffness = Spring.StiffnessMediumLow))) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                BubblingIcon(app)
                Column(Modifier.weight(1f)) {
                    AnimatedContent(
                        if (moved) app.name else app.formerly ?: app.name,
                        transitionSpec = { (slideInVertically(tween(450)) { it } + fadeIn(tween(450))) togetherWith (slideOutVertically(tween(450)) { -it } + fadeOut(tween(300))) },
                        label = "name",
                    ) { Text(it, localise = false, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                    val line = when {
                        moved -> "Formerly ${app.formerly}"
                        held -> "Keeping this version"
                        else -> "Becomes ${app.name}"
                    }
                    Text(line, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (moved) Text("Everything it keeps on this phone is still there", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                AnimatedVisibility(moved, enter = scaleIn(spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow)) + fadeIn()) {
                    Icon(Icons.Rounded.CheckCircle, null, Modifier.size(28.dp), tint = MaterialTheme.colorScheme.primary)
                }
            }
            if (state.progress != null) InstallProgress(app, state, Modifier.padding(top = 12.dp))
            if (!moved) InstallMessage(app, state, onInstall, Modifier.padding(top = 8.dp))
        }
    }
}

/**
 * The apps' cuttlefish crossing from the old names on the left to the ring on the right, each as
 * far as its app has got. They start out grey and take on their own colours along the way.
 */
@Composable
private fun Crossing(movers: List<Mover>, behind: Color, words: Color) {
    val fish = remember { SwimmingCuttlefish() }
    val emblems = remember { Emblems() }
    val moves = remember { ValueAnimator.areAnimatorsEnabled() }
    // Those that have moved already make the crossing once more when this opens.
    var under by remember { mutableStateOf(!moves) }
    LaunchedEffect(Unit) { under = true }
    val swim = rememberInfiniteTransition(label = "crossing")
    val time by swim.animateFloat(0f, 1f, infiniteRepeatable(tween(3600, easing = LinearEasing)), label = "time")
    val places = movers.map { mover ->
        val target = when {
            !under -> 0f
            mover.stage == Move.Stage.MOVED -> 1f
            mover.stage == Move.Stage.MOVING -> .08f + .8f * mover.progress
            else -> 0f
        }
        key(mover.app.packageName) { animateFloatAsState(target, if (moves) spring(Spring.DampingRatioNoBouncy, 12f, .0005f) else snap(), label = "way") }
    }
    Canvas(Modifier.fillMaxWidth().height((36 + 40 * movers.size.coerceAtLeast(1)).dp).clipToBounds()) {
        val scene: DrawScope.() -> Unit = {
            val turn = 2 * PI.toFloat()
            val length = 40.dp.toPx()
            val from = 20.dp.toPx() + length / 2
            val to = size.width - 34.dp.toPx() - length / 2
            movers.forEachIndexed { i, mover ->
                val way = places[i].value
                val lane = (38 + 40 * i).dp.toPx()
                val beat = if (moves) time + i * .23f else 0f
                // Harder strokes while it's on its way, and gentle ones at either end.
                val going = 4 * way * (1 - way)
                val at = Offset(from + (to - from) * way, lane + 3.dp.toPx() * sin(beat * turn))
                val own = fishColour(mover.app, behind)
                val colour = lerp(lerp(words, behind, .45f), own, way)
                // The way ahead, and the ring it's heading for.
                if (way < .98f) drawLine(
                    words.copy(alpha = .22f), Offset(at.x + length * .7f, lane), Offset(to - length * .75f, lane), 2.dp.toPx(), StrokeCap.Round,
                    PathEffect.dashPathEffect(floatArrayOf(1f, 9.dp.toPx())),
                )
                drawCircle(lerp(words.copy(alpha = .25f), own.copy(alpha = .6f), way), length * .5f, Offset(to, lane), style = Stroke(2.dp.toPx()))
                if (moves && going > .05f) for (b in 0 until 4) {
                    val life = (time * 3 + b / 4f) % 1f
                    drawCircle(colour.copy(alpha = .7f * (1 - life) * going), (1.4f + b % 3 * .6f).dp.toPx(), at - Offset(length * (.5f + .7f * life), (3 + 9 * life + b % 2 * 3).dp.toPx()), style = Stroke(1.dp.toPx()))
                }
                val tilt = 5f * cos(beat * turn)
                drawCuttlefish(fish, at, length * .86f, tilt, (.4f + .6f * going) * sin(beat * 2 * turn), colour, behind)
                emblems.of(mover.app)?.let { drawEmblem(it, at, length * .86f, tilt, behind) }
            }
        }
        if (layoutDirection == LayoutDirection.Rtl) scale(-1f, 1f) { scene() } else scene()
    }
}
