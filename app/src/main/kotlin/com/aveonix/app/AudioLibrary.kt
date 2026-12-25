package com.aveonix.app

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import org.json.JSONArray
import org.json.JSONObject

/** Playlists and listening history, kept as file paths. */
class AudioLibrary(context: Context) {
    private val prefs = context.getSharedPreferences("audio", Context.MODE_PRIVATE)

    var playlists by mutableStateOf(readPlaylists())
        private set
    /** Newest first, each song once. */
    var history by mutableStateOf(prefs.getString("history", "").orEmpty().split('\n').filter { it.isNotEmpty() })
        private set

    fun create(name: String): Boolean {
        val clean = name.trim()
        if (clean.isEmpty() || clean in playlists) return false
        save(playlists + (clean to emptyList()))
        return true
    }

    fun rename(old: String, new: String): Boolean {
        val clean = new.trim()
        val songs = playlists[old] ?: return false
        if (clean.isEmpty() || clean in playlists) return false
        save(playlists - old + (clean to songs))
        return true
    }

    fun delete(name: String) = save(playlists - name)

    fun add(name: String, paths: List<String>) = save(playlists + (name to (playlists[name].orEmpty() + paths).distinct()))

    fun remove(name: String, path: String) = save(playlists + (name to playlists[name].orEmpty() - path))

    fun moveUp(name: String, path: String) {
        val songs = playlists[name].orEmpty().toMutableList()
        val at = songs.indexOf(path)
        if (at <= 0) return
        songs[at] = songs[at - 1]
        songs[at - 1] = path
        save(playlists + (name to songs.toList()))
    }

    fun played(path: String) = keep((listOf(path) + (history - path)).take(100))

    fun clearHistory() = keep(emptyList())

    private fun keep(list: List<String>) {
        history = list
        prefs.edit { putString("history", list.joinToString("\n")) }
    }

    private fun save(new: Map<String, List<String>>) {
        playlists = new
        val json = JSONObject()
        new.forEach { (name, songs) -> json.put(name, JSONArray(songs)) }
        prefs.edit { putString("playlists", json.toString()) }
    }

    private fun readPlaylists(): Map<String, List<String>> = runCatching {
        val json = JSONObject(prefs.getString("playlists", null) ?: "{}")
        json.keys().asSequence().toList().associateWith { name ->
            val songs = json.getJSONArray(name)
            List(songs.length()) { songs.getString(it) }
        }
    }.getOrDefault(emptyMap())
}
