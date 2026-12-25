package com.aveonix.app

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit

/** Where each video was left, what was watched, and the viewing choices that should stick. */
class VideoStore private constructor(context: Context) {
    val prefs = context.getSharedPreferences("video", Context.MODE_PRIVATE)

    /** Changes when progress changes, so thumbnails redraw their bars. */
    var version by mutableIntStateOf(0)
        private set
    var history by mutableStateOf(prefs.getString("history", "").orEmpty().split('\n').filter { it.isNotEmpty() })
        private set

    fun position(path: String) = prefs.getInt("at:$path", 0)
    fun fraction(path: String) = prefs.getFloat("done:$path", 0f)

    fun save(path: String, at: Int, length: Int) {
        if (length <= 0) return
        val done = at.toFloat() / length
        prefs.edit {
            // The first seconds and the credits are not worth resuming.
            if (at < 5_000 || done > 0.95f) remove("at:$path") else putInt("at:$path", at)
            if (at < 5_000) remove("done:$path") else putFloat("done:$path", done.coerceAtMost(1f))
        }
        version++
    }

    fun watched(path: String) = keep((listOf(path) + (history - path)).take(100))
    fun clearHistory() = keep(emptyList())

    private fun keep(list: List<String>) {
        history = list
        prefs.edit { putString("history", list.joinToString("\n")) }
    }

    companion object {
        private var instance: VideoStore? = null
        fun get(context: Context) = instance ?: VideoStore(context.applicationContext).also { instance = it }
    }
}
