package com.aveonix.app

import android.content.Context
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit

/** A screen lock that uses the phone's own unlock. It does not encrypt files. */
class AppLock(context: Context) {
    private val prefs = context.getSharedPreferences("aveonix_lock", Context.MODE_PRIVATE)

    // "hash" is what 1.23.0 saved, so a lock set there stays on.
    var enabled by mutableStateOf(prefs.getBoolean("on", prefs.contains("hash")))
        private set
    var locked by mutableStateOf(enabled)
        private set
    var delaySeconds by mutableIntStateOf(prefs.getInt("delay", 0))
        private set

    /** True while the phone's unlock screen is up for a settings change, so that it does not lock the app. */
    var confirming = false

    private var leftAt: Long? = null

    fun leave() {
        if (!enabled || locked || confirming) return
        if (delaySeconds == 0) locked = true else leftAt = SystemClock.elapsedRealtime()
    }

    fun comeBack() {
        val left = leftAt ?: return
        leftAt = null
        if (SystemClock.elapsedRealtime() - left >= delaySeconds * 1000L) locked = true
    }

    fun lockNow() {
        if (enabled) locked = true
    }

    fun open() {
        locked = false
    }

    fun choose(on: Boolean) {
        enabled = on
        if (!on) locked = false
        prefs.edit {
            remove("hash")
            remove("salt")
            putBoolean("on", on)
        }
    }

    fun chooseDelay(seconds: Int) {
        delaySeconds = seconds
        prefs.edit { putInt("delay", seconds) }
    }
}
