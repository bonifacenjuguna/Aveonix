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

    var showHidden: Boolean
        get() = prefs.getBoolean("hidden", false)
        set(value) = prefs.edit { putBoolean("hidden", value) }

    var favorites: Set<String>
        get() = prefs.getStringSet("favorites", null).orEmpty().toSet()
        set(value) = prefs.edit { putStringSet("favorites", value) }

    var accent: Int
        get() = prefs.getInt("accent", 0)
        set(value) = prefs.edit { putInt("accent", value) }

    var reduceMotion: Boolean
        get() = prefs.getBoolean("reduce_motion", false)
        set(value) = prefs.edit { putBoolean("reduce_motion", value) }
}
