@file:OptIn(ExperimentalFoundationApi::class)

package io.github.shoalapps.shoal.ui

import android.animation.ValueAnimator
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.shoalapps.common.ui.LocalisedText as Text
import io.github.shoalapps.shoal.AppLanguage
import io.github.shoalapps.shoal.data.Catalog
import io.github.shoalapps.shoal.data.ShoalApp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** One of an app's drawn screens and what it shows. */
private data class Picture(val screen: String, val caption: String)

private fun pictures(app: ShoalApp): List<Picture> = when (app) {
    Catalog.reminders -> listOf(
        Picture("notes-home", "Your notes, side by side"),
        Picture("notes-note", "Plain Markdown files you keep"),
    )
    Catalog.video -> listOf(
        Picture("tube-home", "Browse by topic"),
        Picture("tube-player", "Watch without the sponsors"),
        Picture("tube-sponsor", "Choose what gets skipped"),
    )
    Catalog.social -> listOf(
        Picture("feed-home", "Bluesky, RSS and X"),
        Picture("feed-discover", "Find feeds to follow"),
        Picture("feed-article", "Read whole articles"),
    )
    Catalog.cinema -> listOf(
        Picture("cinema-home", "Carry on where you stopped"),
        Picture("cinema-episode", "Choose your own stream"),
    )
    Catalog.manager -> listOf(Picture("apps-home", "Every update in one tap"))
    else -> emptyList()
}

/** The panels take turns, so that no two beside each other look the same. */
@Composable
private fun panelOf(i: Int): Pair<Color, Color> {
    val scheme = MaterialTheme.colorScheme
    val panels = scheme.panels()
    return when (i % 3) {
        0 -> panels.hero to panels.onHero
        1 -> panels.soft to panels.onSoft
        else -> scheme.secondaryContainer to scheme.onSecondaryContainer
    }
}

@Composable
private fun describe(app: ShoalApp, i: Int) = AppLanguage.text("Picture ${i + 1} of ${app.name}")

/**
 * A row of coloured panels, each with a screen of the app drawn in the phone's own colours, with its time and battery.
 * They come up on a spring the first time. Tapping one fills the screen with it.
 */
@Composable
fun PictureRow(app: ShoalApp, modifier: Modifier = Modifier) {
    val shots = remember(app) { pictures(app) }
    if (shots.isEmpty()) return
    val status by rememberPhoneStatus()
    var viewing by rememberSaveable { mutableStateOf<Int?>(null) }
    var arrived by rememberSaveable { mutableStateOf(false) }
    val rise = remember { List(shots.size) { Animatable(if (arrived || !ValueAnimator.areAnimatorsEnabled()) 0f else 1f) } }
    LaunchedEffect(Unit) {
        arrived = true
        rise.forEachIndexed { i, one -> launch { delay(80L * i); one.animateTo(0f, spring(Spring.DampingRatioLowBouncy, Spring.StiffnessLow)) } }
    }
    BoxWithConstraints(modifier) {
        // A single one has the whole width, and otherwise the next one looks in.
        val wide = if (shots.size == 1) maxWidth - EDGE * 2 else minOf(maxWidth * .78f, 320.dp)
        LazyRow(contentPadding = PaddingValues(horizontal = EDGE), horizontalArrangement = Arrangement.spacedBy(GAP)) {
            itemsIndexed(shots) { i, shot ->
                val words = "${describe(app, i)}. ${AppLanguage.text(shot.caption)}"
                val (panel, on) = panelOf(i)
                Column(
                    Modifier.width(wide).height(460.dp)
                        .clearAndSetSemantics {
                            contentDescription = words
                            onClick { viewing = i; true }
                        }
                        .clip(BigPanel).background(panel).clickable { viewing = i }
                        .padding(start = 24.dp, end = 24.dp, top = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    Text(shot.caption, Modifier.fillMaxWidth(), color = on, style = MaterialTheme.typography.headlineSmall, minLines = if (shots.size == 1) 1 else 2, maxLines = 3)
                    // The screen runs off the bottom of the panel.
                    DrawnScreen(
                        shot.screen, status,
                        Modifier.widthIn(max = 300.dp).fillMaxWidth().weight(1f)
                            .graphicsLayer { translationY = rise[i].value * 120.dp.toPx(); rotationZ = rise[i].value * 3f }
                            .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)),
                    )
                }
            }
        }
    }
    viewing?.let { first -> PictureViewer(app, shots, first, status) { viewing = null } }
}

/** The pictures filling the screen, to swipe between and look at closely. A tap closes them. */
@Composable
private fun PictureViewer(app: ShoalApp, shots: List<Picture>, first: Int, status: PhoneStatus, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val pager = rememberPagerState(first) { shots.size }
        var zoomed by remember { mutableStateOf(false) }
        val (panel, on) = panelOf(pager.currentPage)
        val behind by animateColorAsState(panel, label = "panel")
        Column(Modifier.fillMaxSize().background(behind).safeDrawingPadding().padding(vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(
                shots[pager.currentPage].caption, Modifier.fillMaxWidth().padding(horizontal = 24.dp), color = on, textAlign = TextAlign.Center,
                style = MaterialTheme.typography.headlineSmall,
            )
            HorizontalPager(pager, Modifier.fillMaxWidth().weight(1f).clipToBounds(), userScrollEnabled = !zoomed) { i ->
                ZoomablePicture(shots[i].screen, status, describe(app, i), pager.currentPage == i, onZoomed = { zoomed = it }, onClose = onClose)
            }
            if (shots.size > 1) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                shots.indices.forEach { Box(Modifier.size(8.dp).background(on.copy(alpha = if (it == pager.currentPage) 1f else .4f), CircleShape)) }
            }
        }
    }
}

/** One picture, made larger by pinching or tapping twice. */
@Composable
private fun ZoomablePicture(screen: String, status: PhoneStatus, description: String, current: Boolean, onZoomed: (Boolean) -> Unit, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    val scale = remember { Animatable(1f) }
    var moved by remember { mutableStateOf(Offset.Zero) }
    var size by remember { mutableStateOf(IntSize.Zero) }

    fun within(offset: Offset, zoom: Float): Offset {
        val x = size.width * (zoom - 1) / 2
        val y = size.height * (zoom - 1) / 2
        return Offset(offset.x.coerceIn(-x, x), offset.y.coerceIn(-y, y))
    }
    val transform = rememberTransformableState { zoom, pan, _ ->
        val to = (scale.value * zoom).coerceIn(1f, 4f)
        moved = within(moved * (to / scale.value) + pan, to)
        scope.launch { scale.snapTo(to) }
    }
    val large = scale.targetValue > 1f
    LaunchedEffect(large, current) { if (current) onZoomed(large) else scale.snapTo(1f) }

    Box(
        Modifier.fillMaxSize().onSizeChanged { size = it }
            .transformable(transform, canPan = { scale.value > 1f })
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() }, indication = null, onClickLabel = AppLanguage.text("Close"),
                onDoubleClick = { scope.launch { scale.animateTo(if (scale.targetValue > 1f) 1f else 2.5f) } }, onClick = onClose,
            )
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        DrawnScreen(
            screen, status,
            Modifier.semantics { contentDescription = description }.graphicsLayer {
                val shift = within(moved, scale.value)
                scaleX = scale.value; scaleY = scale.value
                translationX = shift.x; translationY = shift.y
            }.aspectRatio(SCREEN_WIDTH / SCREEN_HEIGHT).clip(RoundedCornerShape(28.dp)),
        )
    }
}
