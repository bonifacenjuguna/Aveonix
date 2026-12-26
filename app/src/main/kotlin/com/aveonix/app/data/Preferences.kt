package com.aveonix.app.data

import android.content.Context
import android.content.res.Configuration
import androidx.core.content.edit

enum class ThemeMode { LIGHT, DARK, BLACK }

/** Small preferences only. Room arrives when there is real data to store. */
class Preferences(private val context: Context) {
    private val prefs = context.getSharedPreferences("aveonix", Context.MODE_PRIVATE)

    /** The first launch follows the phone, light or dark; after that the choice is the person's. */
    var themeMode: ThemeMode
        get() = ThemeMode.entries.firstOrNull { it.name == prefs.getString("theme", null) }
            ?: phoneTheme().also { themeMode = it }
        set(value) = prefs.edit { putString("theme", value.name) }

    private fun phoneTheme(): ThemeMode {
        val night = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        return if (night == Configuration.UI_MODE_NIGHT_YES) ThemeMode.DARK else ThemeMode.LIGHT
    }

    var showSizes: Boolean
        get() = prefs.getBoolean("sizes", false)
        set(value) = prefs.edit { putBoolean("sizes", value) }

    var showHidden: Boolean
        get() = prefs.getBoolean("hidden", false)
        set(value) = prefs.edit { putBoolean("hidden", value) }

    var favorites: Set<String>
        get() = prefs.getStringSet("favorites", null).orEmpty().toSet()
        set(value) = prefs.edit { putStringSet("favorites", value) }

    var reduceMotion: Boolean
        get() = prefs.getBoolean("reduce_motion", false)
        set(value) = prefs.edit { putBoolean("reduce_motion", value) }

    var trashOn: Boolean
        get() = prefs.getBoolean("trash_on", true)
        set(value) = prefs.edit { putBoolean("trash_on", value) }

    var trashDays: Int
        get() = prefs.getInt("trash_days", 30).coerceIn(1, 90)
        set(value) = prefs.edit { putInt("trash_days", value.coerceIn(1, 90)) }
}
