package com.aveonix.app.ui.screens

import android.content.Context
import android.media.MediaMetadataRetriever
import java.io.File
import org.json.JSONArray
import org.json.JSONObject

/** How a clip arrives from the one before it. */
internal enum class Cross(val label: String) {
    NONE("Cut"), DISSOLVE("Dissolve"), BLACK("Fade black"), WHITE("Flash"), SLIDE("Slide"),
    UP("Push up"), WIPE("Wipe"), CIRCLE("Circle"), ZOOM("Zoom"), SPIN("Spin"),
}

internal enum class Anim(val label: String) { NONE("Still"), FADE("Fade"), POP("Pop"), RISE("Rise"), TYPE("Typewriter"), PULSE("Pulse") }

/** One piece of the timeline. Times are milliseconds of the file in [path]. */
internal data class Clip(
    val id: Long, val path: String, val length: Long, val from: Long = 0, val to: Long = length,
    val speed: Float = 1f, val volume: Float = 1f,
    val look: Look = Look.NONE, val strength: Float = 1f, val values: Map<Param, Float> = emptyMap(),
    val turns: Int = 0, val mirrored: Boolean = false,
    val zoom: Float = 1f, val panX: Float = 0f, val panY: Float = 0f,
    val cross: Cross = Cross.NONE, val crossMs: Int = 600,
    /** What a made clip came from: the photo of a still, or the video that was reversed. */
    val origin: String? = null, val originFrom: Long = 0, val originTo: Long = 0,
    val photo: Boolean = false, val moving: Boolean = false,
    val keys: List<Key> = emptyList(),
) {
    val duration get() = ((to - from) / speed).toLong().coerceAtLeast(1)
    val reversed get() = origin != null && !photo
    fun colours() = tones(PhotoEdit(values = values, look = look, strength = strength))
    val coloured get() = look != Look.NONE || values.isNotEmpty()
}

/** A text, sticker or picture on top. Place and size are fractions of the canvas; times are timeline milliseconds. */
internal data class Title(
    val id: Long, val text: String, val sticker: Boolean, val start: Long, val end: Long,
    val x: Float = 0.5f, val y: Float = 0.5f, val size: Float = if (sticker) 0.18f else 0.08f,
    val angle: Float = 0f, val colour: Int = -1,
    val style: TextStyle = TextStyle.SHADOW, val font: TextFont = TextFont.SANS,
    val anim: Anim = Anim.NONE, val alpha: Float = 1f, val image: String? = null,
    val keys: List<Key> = emptyList(),
    val volume: Float = 1f, // a layer's own sound
    val from: Long = -1, // 0 or more: a video layer, this far into the file named by image
)

/** Music or a voiceover: the part [from]..[to] of a file, placed at [start] on the timeline. */
internal data class Track(
    val id: Long, val path: String, val length: Long, val start: Long = 0, val from: Long = 0, val to: Long = length,
    val volume: Float = 0.8f, val fadeIn: Int = 0, val fadeOut: Int = 1000, val loop: Boolean = true, val voice: Boolean = false,
) {
    val part get() = (to - from).coerceAtLeast(1)
    fun end(total: Long) = if (loop) total else minOf(total, start + part)

    /** Loudness at a timeline moment, fades included. */
    fun gain(time: Long, total: Long): Float {
        val end = end(total)
        if (time < start || time >= end) return 0f
        val rise = if (fadeIn > 0) ((time - start) / fadeIn.toFloat()).coerceIn(0f, 1f) else 1f
        val fall = if (fadeOut > 0) ((end - time) / fadeOut.toFloat()).coerceIn(0f, 1f) else 1f
        return volume * rise * fall
    }
}

internal data class Project(
    val clips: List<Clip> = emptyList(), val titles: List<Title> = emptyList(), val tracks: List<Track> = emptyList(),
    /** Width over height; 0 keeps the shape of the first clip. */
    val ratio: Float = 0f, val fill: Boolean = false,
    val vignette: Float = 0f, val grain: Boolean = false, val bars: Boolean = false,
    val leak: Boolean = false, val meter: Boolean = false,
) {
    val duration get() = clips.sumOf { it.duration }
    fun startOf(index: Int) = clips.take(index).sumOf { it.duration }
    fun indexAt(time: Long): Int {
        var end = 0L
        clips.forEachIndexed { i, c -> end += c.duration; if (time < end) return i }
        return clips.lastIndex.coerceAtLeast(0)
    }
}

internal class Probe(val length: Long, val width: Int, val height: Int)

/** Length and upright size, or null when the file cannot be read as a video. */
internal fun probe(path: String): Probe? {
    val reader = MediaMetadataRetriever()
    return try {
        reader.setDataSource(path)
        fun number(key: Int) = reader.extractMetadata(key)?.toLongOrNull()
        val length = number(MediaMetadataRetriever.METADATA_KEY_DURATION) ?: 0
        var w = number(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toInt() ?: 0
        var h = number(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toInt() ?: 0
        if ((number(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION) ?: 0) % 180 != 0L) w = h.also { h = w }
        if (length > 0 && w > 0 && h > 0) Probe(length, w, h) else null
    } catch (e: Exception) {
        null
    } finally {
        reader.release()
    }
}

internal fun soundLength(path: String): Long {
    val reader = MediaMetadataRetriever()
    return try {
        reader.setDataSource(path)
        reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
    } catch (e: Exception) {
        0L
    } finally {
        reader.release()
    }
}

/** Where photo clips, reversed clips and voiceovers are kept. */
internal fun madeFolder(context: Context) = File(context.filesDir, "video_made").apply { mkdirs() }

/** Unsaved work, kept per starting video. */
internal object VideoDrafts {
    private fun store(context: Context) = context.getSharedPreferences("video_drafts", Context.MODE_PRIVATE)

    fun delete(context: Context, key: String) = store(context).edit().remove(key).apply()

    /** Removes made files that no draft needs any more. */
    fun sweep(context: Context) {
        val kept = store(context).all.values.joinToString()
        val old = System.currentTimeMillis() - 86_400_000
        madeFolder(context).listFiles()?.forEach { if (it.lastModified() < old && it.name !in kept) it.delete() }
    }

    fun save(context: Context, key: String, p: Project) {
        val clips = JSONArray(p.clips.map { c ->
            JSONObject().put("id", c.id).put("path", c.path).put("length", c.length).put("from", c.from).put("to", c.to)
                .put("speed", c.speed.toDouble()).put("volume", c.volume.toDouble()).put("look", c.look.name)
                .put("strength", c.strength.toDouble()).put("turns", c.turns).put("mirrored", c.mirrored)
                .put("zoom", c.zoom.toDouble()).put("panX", c.panX.toDouble()).put("panY", c.panY.toDouble()).put("keys", keysJson(c.keys))
                .put("cross", c.cross.name).put("crossMs", c.crossMs).put("origin", c.origin ?: "")
                .put("originFrom", c.originFrom).put("originTo", c.originTo).put("photo", c.photo).put("moving", c.moving)
                .put("values", JSONObject().also { v -> c.values.forEach { (k, x) -> v.put(k.name, x.toDouble()) } })
        })
        val titles = JSONArray(p.titles.map { t ->
            JSONObject().put("id", t.id).put("text", t.text).put("sticker", t.sticker).put("start", t.start).put("end", t.end)
                .put("x", t.x.toDouble()).put("y", t.y.toDouble()).put("size", t.size.toDouble())
                .put("angle", t.angle.toDouble()).put("colour", t.colour).put("style", t.style.name).put("font", t.font.name)
                .put("anim", t.anim.name).put("alpha", t.alpha.toDouble()).put("image", t.image ?: "").put("from", t.from).put("volume", t.volume.toDouble()).put("keys", keysJson(t.keys))
        })
        val tracks = JSONArray(p.tracks.map { t ->
            JSONObject().put("id", t.id).put("path", t.path).put("length", t.length).put("start", t.start)
                .put("from", t.from).put("to", t.to).put("volume", t.volume.toDouble()).put("fadeIn", t.fadeIn)
                .put("fadeOut", t.fadeOut).put("loop", t.loop).put("voice", t.voice)
        })
        val all = JSONObject().put("clips", clips).put("titles", titles).put("tracks", tracks).put("ratio", p.ratio.toDouble())
            .put("fill", p.fill).put("vignette", p.vignette.toDouble()).put("grain", p.grain).put("bars", p.bars)
            .put("leak", p.leak).put("meter", p.meter)
        store(context).edit().putString(key, all.toString()).apply()
    }

    /** Null when there is no draft or one of its files has gone. */
    fun load(context: Context, key: String): Project? = runCatching {
        val all = JSONObject(store(context).getString(key, null)!!)
        fun JSONObject.f(name: String, other: Double = 0.0) = optDouble(name, other).toFloat()
        fun <T> JSONArray?.map(read: (JSONObject) -> T) = if (this == null) emptyList() else (0 until length()).map { read(getJSONObject(it)) }
        val clips = all.getJSONArray("clips").map { c ->
            val values = c.getJSONObject("values")
            Clip(
                c.getLong("id"), c.getString("path"), c.getLong("length"), c.getLong("from"), c.getLong("to"),
                c.f("speed", 1.0), c.f("volume", 1.0), Look.valueOf(c.getString("look")), c.f("strength", 1.0),
                values.keys().asSequence().associate { Param.valueOf(it) to values.f(it) },
                c.optInt("turns"), c.optBoolean("mirrored"), c.f("zoom", 1.0), c.f("panX"), c.f("panY"),
                Cross.valueOf(c.optString("cross", if (c.optBoolean("dip")) "BLACK" else "NONE")), c.optInt("crossMs", 600),
                c.optString("origin").takeIf { it.isNotEmpty() }, c.optLong("originFrom"), c.optLong("originTo"),
                c.optBoolean("photo"), c.optBoolean("moving"), keys = readKeys(c),
            )
        }
        val titles = all.getJSONArray("titles").map { t ->
            Title(
                t.getLong("id"), t.getString("text"), t.getBoolean("sticker"), t.getLong("start"), t.getLong("end"),
                t.f("x", 0.5), t.f("y", 0.5), t.f("size", 0.08), t.f("angle"), t.optInt("colour", -1),
                TextStyle.valueOf(t.optString("style", if (t.optBoolean("boxed")) "LABEL" else "SHADOW")),
                TextFont.valueOf(t.optString("font", "SANS")), Anim.valueOf(t.optString("anim", "NONE")),
                t.f("alpha", 1.0), t.optString("image").takeIf { it.isNotEmpty() },
                keys = readKeys(t), from = t.optLong("from", -1), volume = t.optDouble("volume", 1.0).toFloat(),
            )
        }
        val tracks = all.optJSONArray("tracks").map { t ->
            Track(
                t.getLong("id"), t.getString("path"), t.getLong("length"), t.getLong("start"), t.getLong("from"), t.getLong("to"),
                t.f("volume", 0.8), t.getInt("fadeIn"), t.getInt("fadeOut"), t.getBoolean("loop"), t.getBoolean("voice"),
            )
        }.filter { File(it.path).isFile }
        Project(
            clips, titles, tracks, all.f("ratio"), all.optBoolean("fill"), all.f("vignette"), all.optBoolean("grain"),
            all.optBoolean("bars"), all.optBoolean("leak"), all.optBoolean("meter"),
        ).takeIf { clips.isNotEmpty() && clips.all { File(it.path).isFile } }
    }.getOrNull()
}
