package com.aveonix.app.ui.screens

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs

/** How the picture travels from one keyframe to the next. */
internal enum class Ease(val label: String) { SMOOTH("Smooth"), LINEAR("Steady"), IN("Speed up"), OUT("Slow down"), HOLD("Jump") }

/** One pose at a moment. A clip uses x, y and size for pan and zoom. */
internal data class Key(val at: Long, val x: Float, val y: Float, val size: Float, val angle: Float = 0f, val alpha: Float = 1f, val ease: Ease = Ease.SMOOTH)

/** The pose at [time], eased between its neighbours and held beyond the ends. */
private fun List<Key>.pose(time: Long): Key {
    val next = indexOfFirst { it.at >= time }
    if (next == 0) return first()
    if (next < 0) return last()
    val a = this[next - 1]
    val b = this[next]
    val f = (time - a.at) / (b.at - a.at).coerceAtLeast(1).toFloat()
    val e = when (a.ease) {
        Ease.SMOOTH -> f * f * (3 - 2 * f)
        Ease.LINEAR -> f
        Ease.IN -> f * f
        Ease.OUT -> f * (2 - f)
        Ease.HOLD -> if (f < 1f) 0f else 1f
    }
    fun mix(from: Float, to: Float) = from + (to - from) * e
    return Key(time, mix(a.x, b.x), mix(a.y, b.y), mix(a.size, b.size), mix(a.angle, b.angle), mix(a.alpha, b.alpha))
}

private const val NEAR = 100L
private fun List<Key>.put(key: Key): List<Key> {
    // A replaced key keeps its motion; a new one follows the key before it.
    val ease = (firstOrNull { abs(it.at - key.at) <= NEAR } ?: lastOrNull { it.at < key.at })?.ease ?: key.ease
    return (filter { abs(it.at - key.at) > NEAR } + key.copy(ease = ease)).sortedBy { it.at }
}

/** [source] is a position in the clip's file, so trimming and splitting leave the motion in place. */
internal fun Clip.at(source: Long) = if (keys.isEmpty()) this else keys.pose(source).let { copy(panX = it.x, panY = it.y, zoom = it.size) }
internal fun Title.at(time: Long) = if (keys.isEmpty()) this else keys.pose(time - start).let { copy(x = it.x, y = it.y, size = it.size, angle = it.angle, alpha = it.alpha) }

private fun VideoEditorState.sourceOf(c: Clip): Long {
    val start = project.startOf(project.clips.indexOfFirst { it.id == c.id }.coerceAtLeast(0))
    return c.from + ((playhead - start).coerceIn(0, c.duration) * c.speed).toLong()
}
private fun Clip.key(time: Long) = Key(time, panX, panY, zoom)
private fun Title.key(time: Long) = Key(time - start, x, y, size, angle, alpha)

internal fun VideoEditorState.shown(c: Clip) = c.at(sourceOf(c))
internal fun VideoEditorState.shown(t: Title) = t.at(playhead)

/** With keyframes on, a new pose is recorded at the playhead. */
internal fun VideoEditorState.keyed(next: Clip): Clip {
    val old = project.clips.firstOrNull { it.id == next.id } ?: return next
    if (old.keys.isEmpty() || next.keys != old.keys) return next
    val time = sourceOf(old)
    val pose = next.key(time)
    return if (pose == old.key(time) || pose == old.at(time).key(time)) next else next.copy(keys = old.keys.put(pose))
}

internal fun VideoEditorState.keyed(next: Title): Title {
    val old = project.titles.firstOrNull { it.id == next.id } ?: return next
    if (old.keys.isEmpty() || next.keys != old.keys || next.start != old.start) return next
    val pose = next.key(playhead).copy(at = playhead - old.start)
    val base = old.key(playhead).at
    return if (pose == old.key(playhead) || pose == old.at(playhead).key(playhead).copy(at = base)) next else next.copy(keys = old.keys.put(pose))
}

internal fun VideoEditorState.hasKey(c: Clip) = sourceOf(c).let { now -> c.keys.any { abs(it.at - now) <= NEAR } }
internal fun VideoEditorState.hasKey(t: Title) = t.keys.any { abs(it.at - (playhead - t.start)) <= NEAR }

internal fun VideoEditorState.toggleKey(c: Clip) {
    val time = sourceOf(c)
    val seen = c.at(time)
    change(if (hasKey(c)) seen.copy(keys = c.keys.filter { abs(it.at - time) > NEAR }) else c.copy(keys = c.keys.put(seen.key(time))))
}

internal fun VideoEditorState.toggleKey(t: Title) {
    val seen = t.at(playhead)
    change(if (hasKey(t)) seen.copy(keys = t.keys.filter { abs(it.at - (playhead - t.start)) > NEAR }) else t.copy(keys = t.keys.put(seen.key(playhead))))
}

internal fun keysJson(keys: List<Key>) = JSONArray(keys.map {
    JSONObject().put("at", it.at).put("x", it.x.toDouble()).put("y", it.y.toDouble())
        .put("size", it.size.toDouble()).put("angle", it.angle.toDouble()).put("alpha", it.alpha.toDouble()).put("ease", it.ease.name)
})

internal fun readKeys(owner: JSONObject): List<Key> {
    val array = owner.optJSONArray("keys") ?: return emptyList()
    return List(array.length()) { i ->
        val k = array.getJSONObject(i)
        fun f(name: String) = k.getDouble(name).toFloat()
        Key(k.getLong("at"), f("x"), f("y"), f("size"), f("angle"), f("alpha"), Ease.valueOf(k.optString("ease", "SMOOTH")))
    }
}

// Keyframes act on the selected text or sticker, otherwise on the chosen clip or the one under the playhead.
internal fun VideoEditorState.keyTitle() = project.titles.firstOrNull { it.id == title }
internal fun VideoEditorState.keyClip() = if (keyTitle() != null) null
    else project.clips.firstOrNull { it.id == clip } ?: project.clips.getOrNull(project.indexAt(playhead))

/** Where each keyframe sits on the timeline, with the key itself. Trimmed-off keys are left out. */
internal fun VideoEditorState.marks(): List<Pair<Long, Key>> {
    keyTitle()?.let { t -> return t.keys.filter { it.at in 0..(t.end - t.start) }.map { t.start + it.at to it } }
    val c = keyClip() ?: return emptyList()
    val begin = project.startOf(project.clips.indexOf(c))
    return c.keys.filter { it.at in c.from..c.to }.map { begin + ((it.at - c.from) / c.speed).toLong() to it }
}

internal fun VideoEditorState.onKey() = keyTitle()?.let { hasKey(it) } ?: keyClip()?.let { hasKey(it) } ?: false

internal fun VideoEditorState.toggleKeyHere() {
    keyTitle()?.let { if (playhead in it.start..it.end) toggleKey(it); return }
    keyClip()?.let { c ->
        val begin = project.startOf(project.clips.indexOf(c))
        if (playhead in begin..(begin + c.duration)) toggleKey(c)
    }
}

internal fun VideoEditorState.jumpKey(forward: Boolean) {
    val times = marks().map { it.first }
    val to = if (forward) times.firstOrNull { it > playhead + 20 } else times.lastOrNull { it < playhead - 20 }
    to?.let { scrub(it) }
}

/** The keyframe whose motion is playing at the playhead. */
internal fun VideoEditorState.easeHere() = marks().let { all -> (all.lastOrNull { it.first <= playhead + 20 } ?: all.firstOrNull())?.second }

private fun VideoEditorState.setKeys(change: (List<Key>) -> List<Key>) {
    val t = keyTitle()
    if (t != null) live(shown(t).copy(keys = change(t.keys)))
    else keyClip()?.let { live(shown(it).copy(keys = change(it.keys))) }
}

internal fun VideoEditorState.nextEase() {
    val key = easeHere() ?: return
    begin()
    setKeys { keys -> keys.map { if (it.at == key.at) it.copy(ease = Ease.entries[(it.ease.ordinal + 1) % Ease.entries.size]) else it } }
    end()
}

/** Slides the key stored at [at] to a timeline moment, between its neighbours. Returns its new place. */
internal fun VideoEditorState.moveKey(at: Long, time: Long): Long {
    val t = keyTitle()
    val c = keyClip()
    val keys = t?.keys ?: c?.keys ?: return at
    val low = maxOf(c?.from ?: 0L, (keys.lastOrNull { it.at < at }?.at?.plus(120)) ?: 0L)
    val high = minOf(c?.to ?: (t!!.end - t.start), (keys.firstOrNull { it.at > at }?.at?.minus(120)) ?: Long.MAX_VALUE)
    if (low > high) return at
    val wanted = if (t != null) time - t.start
        else c!!.from + ((time - project.startOf(project.clips.indexOf(c))) * c.speed).toLong()
    val to = wanted.coerceIn(low, high)
    setKeys { list -> list.map { if (it.at == at) it.copy(at = to) else it } }
    return to
}

/** A ready-made push in or pull out across the whole clip. */
internal fun VideoEditorState.zoomMove(c: Clip, inward: Boolean) {
    val near = c.zoom * 1.3f
    change(c.copy(keys = listOf(
        Key(c.from, c.panX, c.panY, if (inward) c.zoom else near),
        Key(c.to, c.panX, c.panY, if (inward) near else c.zoom),
    )))
}
