package io.github.shoalapps.shoal.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.shoalapps.common.ui.LocalisedText as Text
import io.github.shoalapps.shoal.AppLanguage
import io.github.shoalapps.shoal.data.Changelog
import io.github.shoalapps.shoal.data.HistoryEntry
import io.github.shoalapps.shoal.data.ShoalApp

/** What was updated by itself since the last [onDone], and what that brought. */
@Composable
internal fun AwayCard(away: List<Pair<ShoalApp, HistoryEntry>>, modifier: Modifier, onApp: (ShoalApp) -> Unit, onDone: () -> Unit) {
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(vertical = 8.dp)) {
            Row(Modifier.padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("While you were away", Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                TextButton(onClick = onDone) { Text("Done") }
            }
            away.forEach { (app, entry) ->
                Row(
                    Modifier.fillMaxWidth().clickable(onClickLabel = AppLanguage.text("Details")) { onApp(app) }.heightIn(min = 48.dp).padding(horizontal = 20.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    BubblingIcon(app, 36.dp)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(app.name + " · " + AppLanguage.text("Build") + " " + listOfNotNull(entry.fromBuild, entry.toBuild).joinToString(" → "), localise = false, style = MaterialTheme.typography.titleSmall)
                        val changes = entry.toBuild?.let { Changelog.changes(app, entry.fromBuild, it) }.orEmpty()
                        ChangeList(changes.take(SHOWN))
                        if (changes.size > SHOWN) Text("Show ${changes.size - SHOWN} more", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}

/** How many of an app's changes fit before the rest are left to its page. */
private const val SHOWN = 3
