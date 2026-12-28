@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package io.github.shoalapps.shoal.ui

import io.github.shoalapps.shoal.data.UpdateHistory
import android.text.format.Formatter
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import io.github.shoalapps.common.ui.LocalisedIcon as Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import io.github.shoalapps.common.ui.LocalisedText as Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.shoalapps.shoal.Graph
import io.github.shoalapps.shoal.data.Installer
import io.github.shoalapps.shoal.data.Releases
import io.github.shoalapps.shoal.data.SavedSetup
import io.github.shoalapps.shoal.data.UpdateWorker
import io.github.shoalapps.shoal.widget.ShoalWidgetReceiver
import io.github.shoalapps.shoal.widget.UpdateTile
import io.github.shoalapps.shoal.widget.redrawWidget
import kotlinx.coroutines.launch
import androidx.compose.material.icons.rounded.Favorite
import io.github.shoalapps.common.ui.SupportCard
import io.github.shoalapps.shoal.AppLanguage
import io.github.shoalapps.common.expressive.SettingsChoices
import io.github.shoalapps.common.expressive.SettingsGroupBuilder
import io.github.shoalapps.common.expressive.SettingsLink
import io.github.shoalapps.common.expressive.SettingsToggle
import io.github.shoalapps.common.expressive.settingsGroup
import io.github.shoalapps.shoal.data.Break
import io.github.shoalapps.shoal.data.Channel
import io.github.shoalapps.shoal.data.Pace
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.RadioButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.Role
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Verified

@Composable
fun SettingsScreen(onBack: () -> Unit, onSetup: () -> Unit = {}, onHistory: () -> Unit = {}, onCheckUp: () -> Unit = {}, onMoving: () -> Unit = {}) {
    val context = LocalContext.current
    val store = Graph.store
    val s by store.settings.collectAsState()
    val version = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "?"
    var methodKey by remember { mutableIntStateOf(0) }
    val shizuku = remember(Graph.methodVersion, methodKey) { Installer.shizukuState(context) }
    val canAddWidget = remember { AppWidgetManager.getInstance(context).isRequestPinAppWidgetSupported }
    var saved by remember { mutableStateOf<Boolean?>(null) }
    var opened by remember { mutableStateOf<SavedSetup?>(null) }
    var unknownFile by remember { mutableStateOf(false) }
    var addingPrivate by remember { mutableStateOf(false) }
    if (addingPrivate) PrivateAppDialog { app -> addingPrivate = false; if (app != null) onBack() }
    val save = rememberSetupSaver { saved = it }
    val openSetup = rememberSetupOpener { opened = it; unknownFile = it == null }
    opened?.let { SetupBackDialog(it) { opened = null } }
    fun open(url: String) = runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }

    Scaffold(topBar = { TopAppBar(title = { Text("Settings") }, navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") } }) }) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(top = pad.calculateTopPadding()).wrapContentWidth().widthIn(max = 720.dp), contentPadding = PaddingValues(bottom = 96.dp)) {
            item(key = "support") {
                SupportCard(
                    title = AppLanguage.text("Support Cuttle Apps"),
                    description = AppLanguage.text("Free, open source and ad-free. Donations on Liberapay keep it going."),
                    donateLabel = AppLanguage.text("Donate"),
                    onDonateLabel = "Donate on Liberapay",
                    heartIcon = Icons.Rounded.Favorite,
                ) { open("https://liberapay.com/ShoalApps") }
            }
            group("Installing") {
                row { sh ->
                    val keys = listOf("auto", "standard", "shizuku", "root")
                    Choices(
                        "Install with",
                        "Automatic uses Shevery or Shizuku if running, then root if you've allowed it, otherwise Android's installer.",
                        listOf("Auto", "Android", "Shevery", "Root"),
                        keys.indexOf(s.installMethod).coerceAtLeast(0), sh,
                    ) { i -> store.updateSettings { it.copy(installMethod = keys[i]) } }
                }
            }
            item(key = "method") {
                Box(Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp)) {
                    MethodCard(s.installMethod, shizuku, methodKey + Graph.methodVersion) { methodKey++ }
                }
            }
            // While every channel offers the same builds there is nothing to choose.
            if (!io.github.shoalapps.shoal.data.Channels.TOGETHER) group("Release channel") {
                row { sh ->
                    val channel = io.github.shoalapps.shoal.data.Channel.of(s.channel)
                    ChannelChoice(channel, sh) { picked ->
                        store.updateSettings { it.copy(channel = picked.key) }
                        Graph.channelChanged()
                    }
                }
            }
            group("Background updates") {
                row { sh -> Link("Set up Cuttle Apps", "Battery, background updates and permissions", sh) { onSetup() } }
                row { sh -> Link("Check-up", "Finds out why updates aren't arriving", sh) { onCheckUp() } }
                if (canAddWidget) row { sh -> Link("Add the widget", "See and start updates from your home screen", sh) { addWidget(context) } }
                if (UpdateTile.canAdd) row { sh -> Link("Add the Quick Settings tile", "Lights up when there are updates, and starts them with a tap", sh) { UpdateTile.add(context) } }
                row { sh -> Link("Moving to Cuttle", "Which apps have changed from their old names", sh) { onMoving() } }
                row { sh -> Link("Add a private app", "With a code from whoever makes it", sh) { addingPrivate = true } }
                row { sh -> Link("Update history", "Installs, updates and failures", sh) { onHistory() } }
                row { sh ->
                    Toggle("Update automatically", "Check every hour; install silently with Shevery (or Shizuku) or root, otherwise notify", s.autoUpdate, sh) { v ->
                        store.updateSettings { it.copy(autoUpdate = v) }
                    }
                }
                row { sh ->
                    Toggle("Only on Wi-Fi", null, s.wifiOnly, sh) { v ->
                        store.updateSettings { it.copy(wifiOnly = v) }
                        UpdateWorker.schedule(context)
                    }
                }
                if (s.autoUpdate) row { sh ->
                    val history by store.history.collectAsState()
                    val bytes = remember(history) { UpdateHistory.week(history, System.currentTimeMillis()).sumOf { it.bytes } }
                    Choices(
                        "How often apps update",
                        if (bytes > 0) "For updates that go in by themselves. Downloads came to ${Formatter.formatShortFileSize(context, bytes)} in the last 7 days." else "For updates that go in by themselves. You can always start one sooner.",
                        Pace.entries.map { it.label }, Pace.of(s.pace).ordinal, sh,
                    ) { i -> store.updateSettings { it.copy(pace = Pace.entries[i].key) } }
                }
                if (s.autoUpdate) row { sh ->
                    val pause by store.pause.collectAsState()
                    val on = pause.isOn(System.currentTimeMillis())
                    Choices(
                        "Take a break from updates",
                        if (on) "Updates start again: ${fromNow(pause.until)}" else "Nothing updates by itself or sends notifications until it's over. You can still start updates yourself.",
                        listOf("Off", "3 days", "1 week", "2 weeks"), if (on) Break.LENGTHS.indexOf(pause.days) + 1 else 0, sh,
                    ) { i ->
                        store.takeBreak(if (i == 0) 0 else Break.LENGTHS[i - 1])
                        if (i > 0) UpdateWorker.clearReady(context)
                    }
                }
                if (s.autoUpdate) row { sh ->
                    Toggle("Only while charging", "For updates that go in by themselves. The ones you start don't wait.", s.chargingOnly, sh) { v ->
                        store.updateSettings { it.copy(chargingOnly = v) }
                    }
                }
                if (s.autoUpdate) row { sh ->
                    Toggle("Fewer notifications", "At most one a day about waiting updates, and no sound for the ones that went in by themselves.", s.fewerNotifications, sh) { v ->
                        store.updateSettings { it.copy(fewerNotifications = v) }
                    }
                }
            }
            item(key = "app-language") { io.github.shoalapps.shoal.AppLanguage.SettingsRow() }
            group("Appearance") {
                row { sh -> Choices("Theme", null, listOf("Auto", "Light", "Dark"), s.theme, sh) { i -> store.updateSettings { it.copy(theme = i) } } }
                if (s.theme != 1) row { sh -> Toggle("Pitch black", "Pure black backgrounds in the dark theme", s.pitchBlack, sh) { v -> store.updateSettings { it.copy(pitchBlack = v) } } }
                row { sh ->
                    ColourChoices(s, sh) { choice ->
                        store.updateSettings { if (choice == null) it.copy(dynamicColor = true) else it.copy(dynamicColor = false, colours = choice.name) }
                        Graph.scope.launch { redrawWidget(context.applicationContext) }
                    }
                }
                row { sh -> IconChoices(sh) }
            }
            group("New phone") {
                row { sh ->
                    val body = when (saved) {
                        true -> "Saved"
                        false -> "Couldn't save the file"
                        null -> "Your apps and settings, in a file to open on another phone. Your accounts aren't in it."
                    }
                    Link("Save your setup", body, sh) { save() }
                }
                row { sh -> Link("Bring back your setup", if (unknownFile) "That isn't a file saved by Cuttle Apps" else "From a file saved on another phone", sh) { openSetup() } }
            }
            group("About") {
                if (io.github.shoalapps.shoal.Telemetry.available) row { sh -> Toggle("Send error reports", "Anonymous crash and error reports help fix bugs. Never your accounts or history.", io.github.shoalapps.shoal.Telemetry.enabled, sh) { v -> io.github.shoalapps.shoal.Telemetry.setEnabled(context, v) } }
                row { sh -> Link("Privacy policy", "What Cuttle Apps sends, and to whom", sh) { open(Releases.website() + "/privacy.html") } }
                row { sh -> Link("Legal", "Licences, trademarks and notices", sh) { open(Releases.website() + "/legal.html") } }
                row { sh -> Link("Cuttle Apps $version", "Source code", sh) { open("https://github.com/ShoalApps/cuttleapps") } }
                row { sh -> Link("Cuttle Apps", "All the apps and their credits", sh) { open(Releases.website()) } }
                row { sh -> Link("GNU GPL v3 or later", "Free software. Installs only apps signed by Cuttle Apps.", sh) { open("https://www.gnu.org/licenses/gpl-3.0.html") } }
                row { sh -> Link("Shevery", "Recommended for silent updates: a Material 3 fork of Shizuku, Apache License 2.0", sh) { open("https://github.com/HmnDev-Tech/shevery") } }
                row { sh -> Link("Shizuku API", "Apache License 2.0, by RikkaApps", sh) { open("https://github.com/RikkaApps/Shizuku-API") } }
                row { sh -> Link("Google Sans Flex", "This app's lettering, SIL Open Font License 1.1", sh) { open("https://fonts.google.com/specimen/Google+Sans+Flex/license") } }
                row { sh -> Link("ZXing", "Makes the codes for sharing apps, Apache License 2.0", sh) { open("https://github.com/zxing/zxing") } }
            }
        }
    }
}

// The settings tiles come from the shared Cuttle Apps library (shoal-expressive), so every app looks the same.
private fun LazyListScope.group(title: String, build: SettingsGroupBuilder.() -> Unit) = settingsGroup(title, build = build)

@Composable
private fun Toggle(title: String, body: String?, checked: Boolean, shapes: ListItemShapes, onChange: (Boolean) -> Unit) =
    SettingsToggle(title, body, checked, shapes, onChange = onChange)

@Composable
private fun Link(title: String, body: String?, shapes: ListItemShapes, onClick: () -> Unit) = SettingsLink(title, body, shapes, onClick = onClick)

/** The launcher asks where to put it, or adds it once you agree. */
private fun addWidget(context: Context) {
    runCatching { AppWidgetManager.getInstance(context).requestPinAppWidget(ComponentName(context, ShoalWidgetReceiver::class.java), null, null) }
}

private fun channelIcon(channel: Channel) = when (channel) {
    Channel.STABLE -> Icons.Rounded.Verified
    Channel.BETA -> Icons.Rounded.Science
    Channel.NIGHTLY -> Icons.Rounded.Bedtime
}

private fun channelSummary(channel: Channel) = when (channel) {
    Channel.STABLE -> "Builds that have been out for a week. Fewest surprises."
    Channel.BETA -> "Builds that have been out for two days."
    Channel.NIGHTLY -> "Every build, as soon as it's published."
}

/** Stable, Beta or Nightly for every app. Switching to a slower channel never downgrades: apps wait until it catches up. */
@Composable
private fun ChannelChoice(selected: Channel, shapes: ListItemShapes, onSelect: (Channel) -> Unit) {
    val channels = Channel.entries
    Surface(shape = shapes.shape, color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text("Updates from", style = MaterialTheme.typography.bodyLarge)
            Text(channelSummary(selected), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                channels.forEachIndexed { i, c ->
                    SegmentedButton(
                        selected = selected == c,
                        onClick = { onSelect(c) },
                        shape = SegmentedButtonDefaults.itemShape(i, channels.size),
                        icon = { if (!largeText()) Icon(channelIcon(c), null, Modifier.size(SegmentedButtonDefaults.IconSize)) },
                    ) { Text(c.label, maxLines = 1) }
                }
            }
            if (selected != Channel.NIGHTLY) Text(
                "Moving to a slower channel doesn't go back a version. Apps update again once the channel catches up.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

@Composable
private fun Choices(title: String, body: String?, labels: List<String>, selected: Int, shapes: ListItemShapes, onSelect: (Int) -> Unit) =
    if (largeText()) ChoiceList(title, body, labels, selected, shapes, onSelect)
    else SettingsChoices(title, body, labels, selected, shapes, onSelect)

/** The same choices under each other, because large text cuts them off side by side. */
@Composable
private fun ChoiceList(title: String, body: String?, labels: List<String>, selected: Int, shapes: ListItemShapes, onSelect: (Int) -> Unit) {
    Surface(shape = shapes.shape, color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(vertical = 16.dp)) {
            Text(title, Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.bodyLarge)
            if (body != null) Text(body, Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Column(Modifier.selectableGroup().padding(top = 8.dp)) {
                labels.forEachIndexed { i, label ->
                    Row(
                        Modifier.fillMaxWidth().selectable(i == selected, role = Role.RadioButton) { onSelect(i) }.padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = i == selected, onClick = null)
                        Text(label, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }
    }
}
