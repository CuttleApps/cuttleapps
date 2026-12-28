@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package io.github.shoalapps.shoal.ui

import android.content.Context
import android.content.Intent
import android.graphics.drawable.Drawable
import android.net.Uri
import android.provider.Settings
import android.text.format.DateUtils
import android.text.format.Formatter
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import io.github.shoalapps.common.ui.LocalisedIcon as Icon
import io.github.shoalapps.common.ui.LocalisedText as Text
import io.github.shoalapps.shoal.AppLanguage
import io.github.shoalapps.shoal.AppState
import io.github.shoalapps.shoal.Graph
import io.github.shoalapps.shoal.R
import io.github.shoalapps.shoal.data.Catalog
import io.github.shoalapps.shoal.data.Changelog
import io.github.shoalapps.shoal.data.Refusal
import io.github.shoalapps.shoal.data.ShoalApp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** One app, with the one button that matters now. Tapping the row opens its page, and it's [selected] while that's next to it. */
@Composable
internal fun AppRow(app: ShoalApp, state: AppState, highlighted: Boolean, selected: Boolean, held: Boolean, showMessage: Boolean, onInstall: () -> Unit, onOpen: () -> Unit, modifier: Modifier = Modifier, restsUntil: Long? = null) {
    val context = LocalContext.current
    val icon: Drawable? = remember(state.installed) { runCatching { context.packageManager.getApplicationIcon(app.packageName) }.getOrNull() }
    val busy = state.progress != null
    // How far it has got shows under the row, which may be below the edge of the screen.
    val inView = remember { BringIntoViewRequester() }
    var room by remember { mutableStateOf(IntSize.Zero) }
    var tapped by remember { mutableStateOf(false) }
    val install = { tapped = true; onInstall() }
    val margin = with(LocalDensity.current) { 56.dp.toPx() }
    LaunchedEffect(busy, tapped) {
        if (!busy || !tapped) return@LaunchedEffect
        // Once the row has grown.
        delay(300)
        inView.bringIntoView(Rect(0f, 0f, room.width.toFloat(), room.height + margin))
        // Only now, as this starts the effect again and would stop the scrolling.
        tapped = false
    }
    val postponed by Graph.store.postponed.collectAsState()
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    val size = Graph.downloadSize(app)?.takeIf { !busy }?.let { Formatter.formatShortFileSize(context, it) }
    // With large text the button would leave the words beside it no room.
    val below = largeText()
    // Several rows have the same button, so to a screen reader it also says which app it's for.
    @Composable fun Modifier.saying(label: String): Modifier {
        val words = "${AppLanguage.text(label)}, ${app.name}"
        return semantics { contentDescription = words }
    }
    val action: @Composable (Modifier) -> Unit = { place ->
        when {
            busy -> Unit
            state.installed == null -> Pill(install, place.saying("Install"), enabled = state.latest != null) { Text("Install") }
            state.updateAvailable && !held -> Pill(install, place.saying("Update")) { Text("Update") }
            app == Catalog.manager -> Pill(onOpen, place.saying("What's new"), colours = ButtonDefaults.filledTonalButtonColors()) { Text("What's new") }
            else -> Pill({ launch(context, app) }, place.saying("Open"), colours = ButtonDefaults.filledTonalButtonColors()) { Text("Open") }
        }
    }
    Surface(
        shape = Panel,
        color = MaterialTheme.colorScheme.surfaceContainer,
        // An outline, as the words on it have to stay readable in every palette.
        border = if (selected || highlighted) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
        modifier = modifier.fillMaxWidth().bringIntoViewRequester(inView).onSizeChanged { room = it }.testTag("app-${app.packageName}").semantics { if (selected) this.selected = true },
    ) {
        Column(
            Modifier.clickable(onClickLabel = AppLanguage.text("Details"), onClick = onOpen).padding(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) {
                    Image(icon.toBitmap(144, 144).asImageBitmap(), null, Modifier.flyingIcon(app).size(52.dp).clip(RoundedCornerShape(16.dp)))
                } else {
                    // Each app's cuttlefish, in its own colours.
                    BubblingIcon(app, modifier = Modifier.flyingIcon(app))
                }
                Column(Modifier.padding(horizontal = 14.dp).weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(app.name, localise = false, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f, fill = false))
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, Modifier.padding(start = 2.dp).size(18.dp), tint = quiet)
                    }
                    when {
                        state.updateAvailable -> Text(AppLanguage.text("Build") + " ${state.installed} → ${state.latest?.build}" + (size?.let { " · $it" } ?: ""), localise = false, style = MaterialTheme.typography.bodySmall, color = quiet)
                        else -> Text(app.description, style = MaterialTheme.typography.bodySmall, color = quiet)
                    }
                    if (state.installed == null) size?.let { Text(it, localise = false, style = MaterialTheme.typography.bodySmall, color = quiet) }
                    if (!state.updateAvailable && state.installed != null) latestChange(app, state.installed)?.let {
                        Text("New: $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                    if (state.updateAvailable && !held && !busy && postponed[app.packageName]?.first == state.latest?.build) Text("Updates by itself once you're not using it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    else if (state.updateAvailable && !held && !busy && restsUntil != null) Text("Updates by itself: ${fromNow(restsUntil)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    if (held) Text("Keeping this version", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
                if (!below) action(Modifier)
            }
            if (below) action(Modifier.fillMaxWidth().padding(top = 10.dp))
            // What the update brings, before deciding on it. The rest is on its page.
            val latest = state.latest
            if (state.updateAvailable && latest != null && !held) {
                val changes = Changelog.changes(app, state.installed, latest.build)
                if (changes.isNotEmpty()) Column(Modifier.padding(top = 10.dp)) {
                    ChangeList(changes.take(SHOWN_CHANGES))
                    if (changes.size > SHOWN_CHANGES) TextButton(onClick = onOpen) { Text("Show ${changes.size - SHOWN_CHANGES} more") }
                }
            }
            if (busy) InstallProgress(app, state, Modifier.padding(top = 12.dp))
            if (showMessage) InstallMessage(app, state, install, Modifier.padding(top = 8.dp))
        }
    }
}

/** "in 5 hours", or "tomorrow". Never less than an hour, as that's how often Cuttle Apps looks. */
internal fun fromNow(time: Long): String {
    val now = System.currentTimeMillis()
    return DateUtils.getRelativeTimeSpanString(maxOf(time, now + DateUtils.HOUR_IN_MILLIS), now, DateUtils.HOUR_IN_MILLIS).toString().replaceFirstChar { it.lowercase() }
}

/** Whether Android's text size is set so high that things side by side need to go under each other. */
@Composable
internal fun largeText() = LocalDensity.current.fontScale >= 1.4f

internal fun launch(context: Context, app: ShoalApp) {
    context.packageManager.getLaunchIntentForPackage(app.packageName)?.let { context.startActivity(it) }
}

/** The cuttlefish bringing the download in, and how far it has got. */
@Composable
internal fun InstallProgress(app: ShoalApp, state: AppState, modifier: Modifier = Modifier, behind: Color = MaterialTheme.colorScheme.surfaceContainer) {
    val context = LocalContext.current
    val p = state.progress ?: return
    Column(modifier) {
        FishBar(progress = p.takeIf { it >= 0f }, behind = behind)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (p >= 0f) "Downloading ${(p * 100).toInt()}%" else "Installing…", style = MaterialTheme.typography.labelMedium)
            state.download?.let { d ->
                fun size(bytes: Long) = Formatter.formatShortFileSize(context, bytes)
                Text(
                    " · " + if (d.total != null) "${size(d.done)} / ${size(d.total)}" else size(d.done), localise = false,
                    style = MaterialTheme.typography.labelMedium, color = LocalContentColor.current.copy(alpha = .8f),
                )
            }
            Spacer(Modifier.weight(1f))
            if (p >= 0f) TextButton(onClick = { Graph.cancelDownload(app) }) { Text("Cancel") }
        }
    }
}

/** What went wrong, with the button that puts it right. */
@Composable
internal fun InstallMessage(app: ShoalApp, state: AppState, onInstall: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val message = state.message ?: return
    val refusal = if (state.messageKind == AppState.MessageKind.INSTALL) Refusal.of(message) else null
    if (refusal != null) return RefusalMessage(refusal, app, state.installed != null, onInstall, modifier)
    // Read out when it comes up, since the finger may be anywhere by then.
    Row(modifier.semantics { liveRegion = LiveRegionMode.Polite }, verticalAlignment = Alignment.CenterVertically) {
        Text(message, style = MaterialTheme.typography.bodySmall, color = if (state.messageKind == AppState.MessageKind.INFO) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error, modifier = Modifier.weight(1f))
        when (state.messageKind) {
            AppState.MessageKind.INSTALL -> TextButton(onClick = onInstall) { Text("Try again") }
            AppState.MessageKind.CHECK -> TextButton(onClick = { scope.launch { Graph.check() } }) { Text("Try again") }
            AppState.MessageKind.PERMISSION -> TextButton(onClick = {
                runCatching { context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))) }
            }) { Text("Allow") }
            AppState.MessageKind.INFO -> Unit
        }
    }
}

/** Why Android turned an install down, over the buttons that may help. */
@Composable
private fun RefusalMessage(refusal: Refusal, app: ShoalApp, installed: Boolean, onInstall: () -> Unit, modifier: Modifier) {
    val context = LocalContext.current
    val page = when (refusal) {
        Refusal.SPACE -> Settings.ACTION_INTERNAL_STORAGE_SETTINGS
        Refusal.BLOCKED -> Settings.ACTION_SECURITY_SETTINGS
        // Developer options come with tapping the build number, which is on the page about the phone.
        Refusal.DEVELOPER -> if (Settings.Global.getInt(context.contentResolver, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) == 1) Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS else Settings.ACTION_DEVICE_INFO_SETTINGS
        else -> null
    }
    Column(modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
        Text(refusal.words, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (page != null) TextButton(onClick = { openFirst(context, Intent(page)) }) { Text("Open Android's settings") }
            if (refusal == Refusal.OTHER_SIGNER && installed) TextButton(onClick = {
                runCatching { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${app.packageName}"))) }
            }) { Text("App info") }
            // Nothing changes by trying these again.
            if (refusal != Refusal.OLDER && refusal != Refusal.UNSUITED) TextButton(onClick = onInstall) { Text("Try again") }
        }
    }
}

private const val SHOWN_CHANGES = 3

/** The main change that's installed, while it's still news. The latest build may only have put the one before right. */
@Composable
private fun latestChange(app: ShoalApp, installed: Int): String? {
    val notes = Changelog.of(app) ?: return null
    return remember(notes, installed) {
        val week = System.currentTimeMillis() - 7 * 24 * 60 * 60 * 1000L
        notes.filter { it.build <= installed && it.published > week }.firstNotNullOfOrNull { note -> note.message?.let(NotesMarkdown::titles)?.firstOrNull() }
    }
}

/** Each app's icon as (tile, cuttlefish). */
internal fun cuttleIcon(app: ShoalApp): Pair<Int, Int> = when (app) {
    Catalog.video -> R.drawable.app_cuttletube_tile to R.drawable.app_cuttletube
    Catalog.social -> R.drawable.app_cuttlefeed_tile to R.drawable.app_cuttlefeed
    Catalog.reminders -> R.drawable.app_cuttlenotes_tile to R.drawable.app_cuttlenotes
    else -> R.drawable.app_cuttleapps_tile to R.drawable.app_cuttleapps
}

/**
 * An app's icon. It stays still: touching or hovering over it sends a shine across it and a few
 * bubbles rising out of it. Nothing happens if animations are off.
 */
@Composable
internal fun BubblingIcon(app: ShoalApp, side: Dp = 52.dp, modifier: Modifier = Modifier) {
    val (tile, cuttlefish) = cuttleIcon(app)
    val context = LocalContext.current
    val own = if (!app.isPrivate) null else remember(app, Graph.states[app.packageName]?.installed) {
        runCatching { context.packageManager.getApplicationIcon(app.packageName).toBitmap(192, 192).asImageBitmap() }.getOrNull()
    }
    val moves = remember { android.animation.ValueAnimator.areAnimatorsEnabled() }
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    var burst by remember { mutableIntStateOf(0) }
    val time = remember { Animatable(1f) }
    LaunchedEffect(hovered) { if (hovered) burst++ }
    LaunchedEffect(burst) {
        if (burst > 0 && moves) {
            time.snapTo(0f)
            time.animateTo(1f, tween(1500, easing = LinearEasing))
        }
    }
    val bubbles = remember(burst) {
        val random = kotlin.random.Random(burst + app.repo.hashCode())
        List(7) { Bubble(.15f + .7f * random.nextFloat(), .35f * random.nextFloat(), 1.5f + 2.5f * random.nextFloat(), .35f + .65f * random.nextFloat(), random.nextFloat() * 6.28f) }
    }
    val ring = MaterialTheme.colorScheme.primary
    Box(
        modifier.size(side).hoverable(source).pointerInput(Unit) {
            // Only watches: the press still scrolls the list or reaches the card.
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                burst++
            }
        },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.matchParentSize().clip(RoundedCornerShape(side * (16f / 52f))).drawWithContent {
                drawContent()
                val shine = time.value / .45f
                if (shine < 1f) {
                    val x = -size.width + shine * size.width * 3f
                    drawRect(
                        Brush.linearGradient(
                            0f to Color.Transparent, .5f to Color.White.copy(alpha = .6f), 1f to Color.Transparent,
                            start = Offset(x - size.width * .3f, 0f), end = Offset(x + size.width * .3f, size.height),
                        ),
                    )
                }
            },
            contentAlignment = Alignment.Center,
        ) {
            // A private app brings its own icon, once it's on the phone.
            if (own != null) Image(own, null, Modifier.matchParentSize())
            else {
                Image(painterResource(tile), null, Modifier.requiredSize(side * (76f / 52f)))
                Image(painterResource(cuttlefish), null, Modifier.requiredSize(side * (76f / 52f)))
            }
        }
        Canvas(Modifier.matchParentSize()) {
            val t = time.value
            if (t < 1f) for (b in bubbles) {
                val life = ((t - b.delay) / (1f - b.delay)).coerceIn(0f, 1f)
                if (life <= 0f || life >= 1f) continue
                val y = size.height * (.7f - 1.15f * b.rise * life)
                val x = size.width * b.x + 3.dp.toPx() * kotlin.math.sin(b.wobble + life * 7f)
                val radius = b.radius.dp.toPx() * (.7f + .5f * life)
                val alpha = (1f - life) * .9f
                drawCircle(ring.copy(alpha = alpha), radius, Offset(x, y), style = Stroke(1.dp.toPx()))
                drawCircle(ring.copy(alpha = alpha * .9f), radius * .22f, Offset(x - radius * .35f, y - radius * .35f))
            }
        }
    }
}

private class Bubble(val x: Float, val delay: Float, val radius: Float, val rise: Float, val wobble: Float)
