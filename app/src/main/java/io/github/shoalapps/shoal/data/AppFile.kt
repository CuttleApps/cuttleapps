package io.github.shoalapps.shoal.data

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** An installed app as a file, to pass on to a phone nearby without internet. */
object AppFile {
    private const val FOLDER = "sending"

    /** Where Android keeps it, or null if it isn't installed or came in several pieces. */
    fun installed(context: Context, app: ShoalApp): File? = runCatching {
        val info = context.packageManager.getApplicationInfo(app.packageName, 0)
        File(info.sourceDir).takeIf { info.splitSourceDirs.isNullOrEmpty() && it.canRead() }
    }.getOrNull()

    /** Something to hand it to Quick Share, Bluetooth or another app with. */
    suspend fun send(context: Context, app: ShoalApp): Intent = withContext(Dispatchers.IO) {
        val from = checkNotNull(installed(context, app)) { "${app.name} isn't installed" }
        // Android calls every app's file base.apk, so it's copied under its own name. Only the last one is kept.
        forget(context)
        val copy = from.copyTo(File(context.cacheDir, "$FOLDER/${app.name.replace(" ", "")}.apk"))
        android.util.Log.i("CuttleApps", "Sending ${copy.name}, ${copy.length()} bytes")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", copy)
        Intent(Intent.ACTION_SEND).setType("application/vnd.android.package-archive")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            .apply { clipData = ClipData.newRawUri(copy.name, uri) }
    }

    /** Drops the copy. */
    fun forget(context: Context) {
        File(context.cacheDir, FOLDER).deleteRecursively()
    }
}
