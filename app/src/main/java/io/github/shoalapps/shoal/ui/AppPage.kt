@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package io.github.shoalapps.shoal.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.text.format.DateUtils
import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.shoalapps.common.expressive.SettingsLink
import io.github.shoalapps.common.expressive.SettingsToggle
import io.github.shoalapps.common.expressive.settingsGroup
import io.github.shoalapps.common.ui.LocalisedIcon as Icon
import io.github.shoalapps.common.ui.LocalisedText as Text
import io.github.shoalapps.shoal.AppLanguage
import io.github.shoalapps.shoal.AppState
import io.github.shoalapps.shoal.Graph
import io.github.shoalapps.shoal.data.Catalog
import io.github.shoalapps.shoal.data.Feedback
import io.github.shoalapps.shoal.data.Checksum
import io.github.shoalapps.shoal.data.HistoryEntry
import io.github.shoalapps.shoal.data.PrivateApps
import io.github.shoalapps.shoal.data.ShoalApp
import java.io.File

/** Everything about one app: what it is, how it looks, what changed, and all you can do with it. */
@Composable
fun AppPage(app: ShoalApp, onBack: () -> Unit) {
    val context = LocalContext.current
    val state = Graph.states[app.packageName] ?: AppState()
    val heldPackages by Graph.store.heldPackages.collectAsState()
    val held = app.packageName in heldPackages
    val busy = state.progress != null
    val history by Graph.store.history.collectAsState()
    // Of the build that's installed now, if Cuttle Apps put it there.
    val checksum = history.filter { it.packageName == app.packageName && it.kind != HistoryEntry.Kind.FAILED }.maxByOrNull { it.time }?.takeIf { it.toBuild == state.installed }?.checksum
    val download = rememberDownloader()
    val install = { download(listOf(app)) { Graph.startInstall(app, it) } }
    var sharing by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { Graph.checkIfStale() }
    fun open(intent: Intent) = runCatching { context.startActivity(intent) }

    Scaffold(topBar = {
        TopAppBar(
            title = {},
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") } },
            actions = { if (!app.isPrivate) IconButton(onClick = { sharing = true }) { Icon(Icons.Rounded.Share, "Share") } },
        )
    }) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(top = pad.calculateTopPadding()).wrapContentWidth().widthIn(max = 720.dp),
            contentPadding = PaddingValues(bottom = 96.dp),
        ) {
            item(key = "header") {
                Surface(shape = BigPanel, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth().padding(horizontal = EDGE)) {
                    Column(Modifier.padding(24.dp)) {
                        BubblingIcon(app, 80.dp, Modifier.flyingIcon(app))
                        Text(app.name, Modifier.padding(top = 20.dp).semantics { heading() }, localise = false, style = MaterialTheme.typography.displaySmall)
                        app.formerly?.let { Text("Formerly $it", style = MaterialTheme.typography.bodyMedium) }
                        Text(app.description, Modifier.padding(top = 12.dp), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Normal)
                        Spacer(Modifier.height(24.dp))
                        val wide = Modifier.fillMaxWidth()
                        when {
                            busy -> InstallProgress(app, state, behind = MaterialTheme.colorScheme.primaryContainer)
                            state.installed == null -> Pill(install, wide, enabled = state.latest != null, height = BIG) { Text("Install", style = MaterialTheme.typography.titleMedium) }
                            state.updateAvailable -> Pill(install, wide, height = BIG) { Text("Update", style = MaterialTheme.typography.titleMedium) }
                            app != Catalog.manager -> Pill({ launch(context, app) }, wide, height = BIG) { Text("Open", style = MaterialTheme.typography.titleMedium) }
                        }
                        // On a card of its own, as its red wouldn't show on the panel in every palette.
                        if (state.message != null) Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.padding(top = 12.dp).fillMaxWidth()) {
                            InstallMessage(app, state, install, Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                        }
                    }
                }
            }
            item(key = "facts") { Facts(app, state) }
            item(key = "pictures") { PictureRow(app, Modifier.padding(top = GAP)) }
            item(key = "new") {
                Surface(shape = BigPanel, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth().padding(horizontal = EDGE).padding(top = GAP)) {
                    Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text("What's new", Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
                        ReleaseNotes(app, state.latest?.build, Modifier, installedBuild = state.installed)
                    }
                }
            }
            settingsGroup("This app") {
                if (state.installed != null || held) row { sh ->
                    val warning = if (app == Catalog.manager) "Keeping Cuttle Apps on this version means it won't get fixes." else "Updates wait until you turn this off or tap Update here"
                    SettingsToggle("Keep this version", warning, held, sh) { Graph.store.setHeld(app.packageName, it) }
                }
                if (checksum != null) row { sh ->
                    // To compare by eye with the ones listed there.
                    val said = if (checksum.matched) "Build ${state.installed} is the same file as on GitHub" else "GitHub's couldn't be read, so only the app's signature was checked"
                    val same = if (app.isPrivate) "Build ${state.installed} is the file its maker published" else said
                    SettingsLink(if (checksum.matched) "Checksum matched" else "Checksum not compared", "${AppLanguage.text(same)}\n${Checksum.grouped(checksum.sum)}", sh) {
                        if (!app.isPrivate) open(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/${app.repo}/releases/tag/build-${state.installed}")))
                    }
                }
                if (!app.isPrivate) row { sh ->
                    SettingsLink("Report a problem", "Starts a GitHub issue with your phone and versions filled in", sh) {
                        val failure = Feedback.lastFailure(app, Graph.store.history.value)
                        open(Intent(Intent.ACTION_VIEW, Uri.parse(Feedback.problem(app, state.installed, Build.VERSION.RELEASE, Feedback.phone(Build.MANUFACTURER, Build.MODEL), failure))))
                    }
                }
                if (!app.isPrivate) row { sh -> SettingsLink("Suggest an idea", "Something new, or a better way to do something", sh) { open(Intent(Intent.ACTION_VIEW, Uri.parse(Feedback.idea(app)))) } }
                if (!app.isPrivate) row { sh -> SettingsLink("Source code", "See how it's made on GitHub", sh) { open(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/${app.repo}"))) } }
                if (app.isPrivate) row { sh ->
                    SettingsLink("Stop following this app", "Takes it off this list, with no more updates. The app stays on your phone.", sh) { onBack(); PrivateApps.remove(app) }
                }
                if (state.installed != null) {
                    row { sh -> SettingsLink("App info", "Permissions, storage and notifications in Android's settings", sh) { open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${app.packageName}"))) } }
                    if (app != Catalog.manager) row { sh -> SettingsLink("Uninstall", "Removes the app and what it keeps on this phone", sh) { open(Intent(Intent.ACTION_DELETE, Uri.parse("package:${app.packageName}"))) } }
                }
            }
        }
    }
    if (sharing) ShareSheet(app) { sharing = false }
}

/** The app's version, size and age, side by side. */
@Composable
private fun Facts(app: ShoalApp, state: AppState) {
    val context = LocalContext.current
    val onPhone = remember(state.installed) { onPhone(context, app) }
    val facts = buildList {
        val build = state.installed ?: state.latest?.build
        if (build != null) add("Version" to AppLanguage.text("Build $build"))
        Graph.downloadSize(app)?.let { add("Download" to Formatter.formatShortFileSize(context, it)) }
        if (onPhone != null) {
            add("App size" to Formatter.formatShortFileSize(context, onPhone.first))
            add("Updated" to DateUtils.getRelativeTimeSpanString(onPhone.second, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS, DateUtils.FORMAT_ABBREV_RELATIVE).toString())
        }
    }.take(3)
    if (facts.isEmpty()) return
    // With large text they don't fit beside each other.
    if (largeText()) {
        Surface(shape = Panel, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth().padding(horizontal = EDGE).padding(top = GAP)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                facts.forEach { (name, value) ->
                    Column {
                        Text(name, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(value, localise = false, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        return
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = EDGE).padding(top = GAP), horizontalArrangement = Arrangement.spacedBy(GAP)) {
        facts.forEach { (name, value) ->
            Surface(shape = Panel, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.weight(1f)) {
                Column(Modifier.padding(horizontal = 8.dp, vertical = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(value, localise = false, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text(name, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
            }
        }
    }
}

/** The installed app's size and when it was last updated, or null if it isn't there. */
private fun onPhone(context: Context, app: ShoalApp): Pair<Long, Long>? = runCatching {
    val info = context.packageManager.getPackageInfo(app.packageName, 0)
    File(info.applicationInfo!!.sourceDir).length() to info.lastUpdateTime
}.getOrNull()
