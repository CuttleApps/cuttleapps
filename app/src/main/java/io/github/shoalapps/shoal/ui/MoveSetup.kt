package io.github.shoalapps.shoal.ui

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.shoalapps.common.ui.LocalisedText as Text
import io.github.shoalapps.shoal.Graph
import io.github.shoalapps.shoal.IconChoice
import io.github.shoalapps.shoal.data.Catalog
import io.github.shoalapps.shoal.data.SavedSetup
import io.github.shoalapps.shoal.data.ShoalApp
import io.github.shoalapps.shoal.data.UpdateWorker
import io.github.shoalapps.shoal.widget.redrawWidget
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun installed(context: Context, app: ShoalApp) = runCatching { context.packageManager.getPackageInfo(app.packageName, 0) }.isSuccess

/** Asks where to keep a file of your apps and settings, writes it there, and says whether that worked. */
@Composable
internal fun rememberSetupSaver(onDone: (saved: Boolean) -> Unit): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val where = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        // Nothing chosen, nothing to say.
        if (uri != null) scope.launch {
            onDone(attempt("save") {
                val setup = SavedSetup.of(Graph.store.settings.value, Catalog.public.filter { installed(context, it) }, (IconChoice.picked ?: IconChoice.current(context)).name)
                // "wt" also clears what was in a file that's replaced.
                (context.contentResolver.openOutputStream(uri, "wt") ?: throw IOException("Nothing to write to")).use { it.write(setup.write().toByteArray()) }
            } != null)
        }
    }
    return { runCatching { where.launch(SavedSetup.FILE_NAME) }.onFailure { onDone(false) } }
}

/** Asks for one of those files and puts its settings in place. What's in it is passed on, or null if it isn't one. */
@Composable
internal fun rememberSetupOpener(onOpened: (SavedSetup?) -> Unit): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val which = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) scope.launch {
            val setup = attempt("open") {
                (context.contentResolver.openInputStream(uri) ?: throw IOException("Nothing to read")).use { file ->
                    val bytes = ByteArray(SavedSetup.MOST_BYTES)
                    var read = 0
                    while (read < bytes.size) {
                        val more = file.read(bytes, read, bytes.size - read)
                        if (more < 0) break
                        read += more
                    }
                    SavedSetup.read(String(bytes, 0, read))
                }
            }
            setup?.let { putBack(context.applicationContext, it) }
            onOpened(setup)
        }
    }
    // File managers don't agree on what kind of file JSON is, so all of them can be picked.
    return { runCatching { which.launch(arrayOf("*/*")) }.onFailure { onOpened(null) } }
}

private suspend fun <T> attempt(what: String, work: () -> T): T? = withContext(Dispatchers.IO) {
    try {
        work()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w("CuttleApps", "Couldn't $what the setup file", e)
        null
    }
}

private fun putBack(context: Context, setup: SavedSetup) {
    val before = Graph.store.settings.value
    Graph.store.updateSettings(setup::onto)
    UpdateWorker.schedule(context)
    if (Graph.store.settings.value.channel != before.channel) Graph.channelChanged()
    IconChoice.entries.firstOrNull { it.name == setup.icon }?.let { if (it != IconChoice.current(context)) IconChoice.picked = it }
    Graph.scope.launch { redrawWidget(context) }
}

/** The apps in [setup] that this phone doesn't have yet. */
internal fun missingFrom(context: Context, setup: SavedSetup) = setup.missing { installed(context, it) }

/** Says the settings are back, and offers the apps that were on the other phone. */
@Composable
internal fun SetupBackDialog(setup: SavedSetup, onClose: () -> Unit) {
    val missing = missingFrom(LocalContext.current, setup)
    val download = rememberDownloader()
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Your settings are back") },
        text = if (missing.isEmpty()) null else ({
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("You had these apps too:")
                missing.forEach { Text(it.name, localise = false) }
            }
        }),
        confirmButton = {
            if (missing.isEmpty()) TextButton(onClick = onClose) { Text("Done") }
            else TextButton(onClick = { download(missing) { Graph.startInstallAll(missing, it); onClose() } }) { Text(if (missing.size == 1) "Install 1 app" else "Install ${missing.size} apps") }
        },
        dismissButton = { if (missing.isNotEmpty()) TextButton(onClick = onClose) { Text("Not now") } },
    )
}
