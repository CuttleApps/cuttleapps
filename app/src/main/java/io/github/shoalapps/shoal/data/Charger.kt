package io.github.shoalapps.shoal.data

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager

object Charger {
    /** Whether the phone is plugged in. Once it's full it may not be charging any more, which is just as good. */
    fun pluggedIn(context: Context): Boolean {
        val battery = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return true
        return battery.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
    }
}
