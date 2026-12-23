package com.aveonix.app.data

import android.content.Context
import androidx.core.content.edit

enum class ThemeMode { SYSTEM, LIGHT, BLACK }

/** Small preferences only. Room arrives when there is real data to store. */
class Preferences(context: Context) {
    private val prefs = context.getSharedPreferences("aveonix", Context.MODE_PRIVATE)

    var themeMode: ThemeMode
        get() = ThemeMode.entries.firstOrNull { it.name == prefs.getString("theme", null) }
            ?: ThemeMode.SYSTEM
        set(value) = prefs.edit { putString("theme", value.name) }

    var reduceMotion: Boolean
        get() = prefs.getBoolean("reduce_motion", false)
        set(value) = prefs.edit { putBoolean("reduce_motion", value) }
}
