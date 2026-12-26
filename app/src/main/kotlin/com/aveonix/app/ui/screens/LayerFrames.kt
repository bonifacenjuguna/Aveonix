package com.aveonix.app.ui.screens

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.os.Looper
import androidx.compose.runtime.mutableIntStateOf

/** Pictures from a video layer. The preview never waits for one; an export always does. */
internal object LayerFrames {
    private val readers = HashMap<String, MediaMetadataRetriever>()
    private val last = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, Bitmap>>()
    private val worker = java.util.concurrent.Executors.newSingleThreadExecutor()
    @Volatile private var busy = false
    /** Read by the preview while drawing, so that it redraws when a new picture lands. */
    private val version = mutableIntStateOf(0)

    @Synchronized
    fun read(path: String, at: Long): Bitmap? = runCatching {
        val reader = readers.getOrPut(path) { MediaMetadataRetriever().apply { setDataSource(path) } }
        reader.getFrameAtTime(at * 1000, MediaMetadataRetriever.OPTION_CLOSEST)?.let { full ->
            val scale = minOf(1f, 720f / maxOf(full.width, full.height))
            Bitmap.createScaledBitmap(full, (full.width * scale).toInt(), (full.height * scale).toInt(), true)
        }
    }.getOrNull()

    fun get(path: String, at: Long, layer: Long): Bitmap? {
        val slot = "$layer:$path" // two layers of one file keep their own pictures
        val preview = Looper.myLooper() == Looper.getMainLooper()
        val moment = if (preview) at / 100 * 100 else at
        val held = last[slot]
        if (held?.first == moment) return held.second
        if (!preview) return read(path, moment)?.also { last[slot] = moment to it }
        version.intValue
        if (!busy) {
            busy = true
            worker.execute {
                read(path, moment)?.let { last[slot] = moment to it }
                android.os.Handler(Looper.getMainLooper()).post { busy = false; version.intValue++ }
            }
        }
        return held?.second
    }
}

private val audible = java.util.concurrent.ConcurrentHashMap<String, Boolean>()

private fun metadata(path: String, key: Int): String? = runCatching {
    val reader = MediaMetadataRetriever()
    try { reader.setDataSource(path); reader.extractMetadata(key) } finally { reader.release() }
}.getOrNull()

/** The project with each layer's own sound added as a track, so preview and export both hear it. */
internal fun Project.withLayerSound() = copy(tracks = tracks + titles.filter {
    it.from >= 0 && it.volume > 0f && it.image != null &&
        audible.getOrPut(it.image) { metadata(it.image, MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) != null }
}.map {
    val to = it.from + (it.end - it.start)
    Track(it.id, it.image!!, to, start = it.start, from = it.from, to = to, volume = it.volume, fadeOut = 0, loop = false)
})

/** A layer dropped back on the main strip, after every clip whose middle is before [time]. */
internal fun Project.landed(layer: Title, id: Long, time: Long): Project {
    val path = layer.image ?: return this
    val length = metadata(path, MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: return this
    val to = (layer.from + (layer.end - layer.start)).coerceAtMost(length)
    val at = clips.indices.count { startOf(it) + clips[it].duration / 2 < time }
    val clip = Clip(id, path, length, from = layer.from, to = to, volume = layer.volume)
    return copy(clips = clips.toMutableList().apply { add(at, clip) }, titles = titles.filter { it.id != layer.id })
}
