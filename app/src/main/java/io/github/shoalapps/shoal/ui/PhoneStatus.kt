package io.github.shoalapps.shoal.ui

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.provider.Settings
import android.telephony.TelephonyManager
import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** What the phone's own status bar says, as far as Android tells every app without being asked for a permission. */
internal data class PhoneStatus(
    val time: String,
    /** Today, in words. */
    val date: String,
    /** From 0 to 1. */
    val battery: Float = 1f,
    val charging: Boolean = false,
    /** Of 4 bars, or null without one. */
    val wifi: Int? = BARS,
    val mobile: Int? = BARS,
    val airplane: Boolean = false,
    val alarm: Boolean = false,
    val ringer: Ringer = Ringer.ON,
) {
    enum class Ringer { ON, VIBRATE, SILENT }

    companion object {
        const val BARS = 4

        /** Status bars leave out "am" and "pm". */
        fun timeOf(now: LocalDateTime, by24: Boolean): String = now.format(DateTimeFormatter.ofPattern(if (by24) "HH:mm" else "h:mm"))
    }
}

/** The phone's status, kept up to date for as long as the screen is looked at. Android says when it changes, so nothing is polled. */
@Composable
internal fun rememberPhoneStatus(): State<PhoneStatus> {
    val context = LocalContext.current
    val status = remember { mutableStateOf(look(context)) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            changes(context.applicationContext).conflate().collect { status.value = look(context) }
        }
    }
    return status
}

private fun changes(context: Context) = callbackFlow {
    val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) { trySend(Unit) }
    }
    val news = IntentFilter().apply {
        listOf(
            Intent.ACTION_TIME_TICK, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_BATTERY_CHANGED, Intent.ACTION_AIRPLANE_MODE_CHANGED,
            AudioManager.RINGER_MODE_CHANGED_ACTION, AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED,
        ).forEach(::addAction)
    }
    ContextCompat.registerReceiver(context, receiver, news, ContextCompat.RECEIVER_NOT_EXPORTED)
    val network = object : ConnectivityManager.NetworkCallback() {
        override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) { trySend(Unit) }
        override fun onLost(network: Network) { trySend(Unit) }
    }
    val networks = context.getSystemService(ConnectivityManager::class.java)
    // Android only lets an app have so many of these, and a picture isn't worth a crash.
    val listening = runCatching { networks.registerDefaultNetworkCallback(network) }.isSuccess
    trySend(Unit)
    awaitClose {
        context.unregisterReceiver(receiver)
        if (listening) runCatching { networks.unregisterNetworkCallback(network) }
    }
}

private fun look(context: Context): PhoneStatus {
    val now = LocalDateTime.now()
    val power = runCatching { ContextCompat.registerReceiver(context, null, IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED) }.getOrNull()
    val networks = context.getSystemService(ConnectivityManager::class.java)
    val network = runCatching { networks.getNetworkCapabilities(networks.activeNetwork) }.getOrNull()
    val airplane = Settings.Global.getInt(context.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) == 1
    return PhoneStatus(
        time = PhoneStatus.timeOf(now, DateFormat.is24HourFormat(context)),
        date = DateFormat.getLongDateFormat(context).format(System.currentTimeMillis()),
        battery = power?.let { it.getIntExtra(BatteryManager.EXTRA_LEVEL, 100) / it.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1).toFloat() } ?: 1f,
        charging = (power?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0,
        wifi = network?.takeIf { it.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) }?.let(::wifiBars),
        mobile = if (airplane) null else mobileBars(context),
        airplane = airplane,
        alarm = context.getSystemService(AlarmManager::class.java)?.nextAlarmClock != null,
        ringer = when (context.getSystemService(AudioManager::class.java)?.ringerMode) {
            AudioManager.RINGER_MODE_SILENT -> PhoneStatus.Ringer.SILENT
            AudioManager.RINGER_MODE_VIBRATE -> PhoneStatus.Ringer.VIBRATE
            else -> PhoneStatus.Ringer.ON
        },
    )
}

@Suppress("DEPRECATION")
private fun wifiBars(network: NetworkCapabilities): Int {
    if (Build.VERSION.SDK_INT < 29 || network.signalStrength == NetworkCapabilities.SIGNAL_STRENGTH_UNSPECIFIED) return PhoneStatus.BARS
    return WifiManager.calculateSignalLevel(network.signalStrength, PhoneStatus.BARS + 1)
}

/** Null without a SIM that's ready. Before Android 9 its strength takes a permission, so it's taken to be full. */
private fun mobileBars(context: Context): Int? = runCatching {
    val phone = context.getSystemService(TelephonyManager::class.java)
    if (phone.simState != TelephonyManager.SIM_STATE_READY) null
    else if (Build.VERSION.SDK_INT >= 28) phone.signalStrength?.level ?: 0
    else PhoneStatus.BARS
}.getOrNull()
