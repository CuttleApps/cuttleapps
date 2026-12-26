package io.github.shoalapps.shoal.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.shoalapps.common.ui.LocalisedText as Text
import io.github.shoalapps.shoal.IconChoice
import io.github.shoalapps.shoal.data.Settings

/** The app's colours to choose from: your wallpaper's, or the ones that go with an icon. */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ColourChoices(settings: Settings, shapes: ListItemShapes, onChoose: (IconChoice?) -> Unit) {
    val context = LocalContext.current
    val dark = isDark(settings)
    val current = settings.palette()
    Surface(shape = shapes.shape, color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text("Colours", style = MaterialTheme.typography.bodyLarge)
            Text("For the app and its widget", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(Modifier.padding(top = 12.dp).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                (if (WALLPAPER_COLOURS) listOf<IconChoice?>(null) + IconChoice.entries else IconChoice.entries).forEach { choice ->
                    val chosen = choice == current
                    val scheme = remember(choice, dark) { colours(context, choice, dark) }
                    Column(
                        Modifier.widthIn(min = 76.dp).clip(RoundedCornerShape(16.dp)).selectable(chosen, role = Role.RadioButton) { onChoose(choice) }.padding(4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        SeaSample(scheme, Modifier.size(64.dp).border(3.dp, if (chosen) MaterialTheme.colorScheme.primary else Color.Transparent, CircleShape).padding(6.dp).clip(CircleShape))
                        Text(choice?.label ?: "Wallpaper", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

/** A small sea in [scheme]'s colours, with a sun over it. */
@Composable
private fun SeaSample(scheme: ColorScheme, modifier: Modifier) = Canvas(modifier) {
    fun wave(top: Float, rise: Float) = Path().apply {
        moveTo(0f, size.height * top)
        cubicTo(size.width * .3f, size.height * (top - rise), size.width * .7f, size.height * (top + rise), size.width, size.height * top)
        lineTo(size.width, size.height)
        lineTo(0f, size.height)
        close()
    }
    drawRect(scheme.primaryContainer)
    drawCircle(scheme.tertiary, size.width * .11f, Offset(size.width * .66f, size.height * .27f))
    drawPath(wave(.52f, .22f), scheme.primary.copy(alpha = .45f))
    drawPath(wave(.66f, -.2f), scheme.primary)
}
