@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.shoalapps.shoal.ui

import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.google.zxing.qrcode.encoder.Encoder
import io.github.shoalapps.common.ui.LocalisedText as Text
import io.github.shoalapps.shoal.data.AppFile
import io.github.shoalapps.shoal.data.Releases
import io.github.shoalapps.shoal.data.ShoalApp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Passes an app on: a code for a phone nearby to scan, the app itself for one without internet, or a link. */
@Composable
fun ShareSheet(app: ShoalApp, onClose: () -> Unit) {
    val context = LocalContext.current
    val link = remember(app) { Releases.shareLink(app) }
    val scope = rememberCoroutineScope()
    val file = remember(app) { AppFile.installed(context, app) }
    var copying by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest = onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Text("Share ${app.name}", Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            // Cameras read dark on light best, so it stays that way in dark mode too.
            Surface(shape = RoundedCornerShape(28.dp), color = Color.White) {
                val scheme = MaterialTheme.colorScheme
                Box(Modifier.padding(24.dp).size(248.dp), contentAlignment = Alignment.Center) {
                    QrCode(link, minOf(scheme.primary, scheme.inversePrimary, compareBy<Color> { it.luminance() }))
                    BubblingIcon(app, 46.dp)
                }
            }
            Text(
                "Point another Android phone's camera at this to download ${app.name}",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
            )
            Button(onClick = {
                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_SUBJECT, app.name).putExtra(Intent.EXTRA_TEXT, link)
                runCatching { context.startActivity(Intent.createChooser(send, null)) }
                onClose()
            }) { Text("Send the link") }
            if (file != null) Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(enabled = !copying, onClick = {
                    copying = true
                    scope.launch {
                        try {
                            context.startActivity(Intent.createChooser(AppFile.send(context, app), null))
                            onClose()
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            android.util.Log.w("CuttleApps", "Couldn't send ${app.name}", e)
                            failed = true
                        } finally {
                            copying = false
                        }
                    }
                }) { Text("Send the app itself") }
                Text(
                    if (failed) "Couldn't get the app ready. There may be too little space on this phone."
                    else "For a phone nearby, with Quick Share or Bluetooth. No internet needed.",
                    style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center,
                    color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** [link] as a QR code of dots, with room in the middle for an icon. */
@Composable
private fun QrCode(link: String, colour: Color) {
    val dots = remember(link) { qrDots(link) }
    Canvas(Modifier.fillMaxSize().aspectRatio(1f)) {
        val unit = size.width / dots.size
        val last = dots.size - CORNER
        dots.forEachIndexed { y, row ->
            row.forEachIndexed { x, dark ->
                val inCorner = (x < CORNER && (y < CORNER || y >= last)) || (x >= last && y < CORNER)
                if (dark && !inCorner) drawCircle(colour, unit * .46f, Offset((x + .5f) * unit, (y + .5f) * unit))
            }
        }
        listOf(0 to 0, last to 0, 0 to last).forEach { (x, y) -> corner(Offset(x * unit, y * unit), unit, colour) }
    }
}

/** One of the three rounded squares a camera finds the code by. */
private fun DrawScope.corner(at: Offset, unit: Float, colour: Color) {
    drawRoundRect(colour, at + Offset(unit / 2, unit / 2), Size(unit * 6, unit * 6), CornerRadius(unit * 1.6f), Stroke(unit))
    drawRoundRect(colour, at + Offset(unit * 2, unit * 2), Size(unit * 3, unit * 3), CornerRadius(unit))
}

private const val CORNER = 7

/**
 * Which squares of [link]'s QR code are dark, row by row. The ones in the middle are left out for the
 * icon: at the highest level of error correction a camera works out what they said.
 */
internal fun qrDots(link: String): List<List<Boolean>> {
    val code = Encoder.encode(link, ErrorCorrectionLevel.H).matrix
    val middle = (code.width - 1) / 2f
    val room = code.width * .11f
    return List(code.height) { y ->
        List(code.width) { x -> code.get(x, y).toInt() == 1 && (x - middle) * (x - middle) + (y - middle) * (y - middle) > room * room }
    }
}
