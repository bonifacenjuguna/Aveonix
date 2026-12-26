package com.aveonix.app.ui.screens

import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import java.io.File
import kotlin.math.abs
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val Blue = Color(0xFF3B82F6)
private val Gold = Color(0xFFFFD60A)

private enum class Hold { SCRUB, CLIP_START, CLIP_END, TITLE, TITLE_START, TITLE_END, TRACK, TRACK_START, TRACK_END, REORDER, KEY }

/**
 * Ruler, clips, texts and music under a fixed playhead. Drag to move through time, pinch to zoom,
 * pull the white ends to trim, hold a clip and drag to reorder.
 */
@Composable
internal fun Timeline(editor: VideoEditorState, frames: Map<String, List<Pair<Long, Bitmap>>>, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    var scale by remember { mutableFloatStateOf(60f) } // dp per second
    var carried by remember { mutableStateOf<Pair<Long, Float>?>(null) } // clip id and finger position
    var dropping by remember { mutableStateOf(false) } // a carried clip is over the layer row
    val fling = remember { Animatable(0f) }
    var tip by remember { mutableStateOf<Pair<Float, String>?>(null) } // length shown while dragging

    /** Scrubs, with a tick on passing a cut or reaching either end. */
    fun scrubTo(time: Long) {
        val before = editor.playhead
        editor.scrub(time)
        val after = editor.playhead
        if (before == after) return
        val project = editor.project
        val cut = project.clips.indices.drop(1).any { (before < project.startOf(it)) != (after < project.startOf(it)) }
        if (cut || after == 0L || after == project.duration) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    Canvas(
        modifier.fillMaxWidth().height(178.dp).clipToBounds().pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown()
                scope.launch { fling.stop() }
                fun perMs() = scale.dp.toPx() / 1000f
                fun x(time: Long) = size.width / 2f + (time - editor.playhead) * perMs()
                fun timeAt(px: Float) = editor.playhead + ((px - size.width / 2f) / perMs()).toLong()
                val project = editor.project
                val y = down.position.y
                val lane = when {
                    y < 22.dp.toPx() -> 0
                    y < 82.dp.toPx() -> 1
                    y < 115.dp.toPx() -> 2
                    y < 145.dp.toPx() -> 3
                    else -> 4
                }
                val reach = 20.dp.toPx()
                var hold = Hold.SCRUB
                var title: Title? = null
                var index = -1
                var track: Track? = null
                var cross: Clip? = null
                var snapped = -1L
                /** Pulls a moment onto a nearby cut or the playhead. */
                fun snap(time: Long): Long {
                    val now = editor.project
                    val others = now.titles.filter { it.id != title?.id }.flatMap { listOf(it.start, it.end) } +
                        now.tracks.filter { it.id != track?.id }.flatMap { listOf(it.start, it.end(now.duration)) }
                    val points = now.clips.indices.map { now.startOf(it) } + now.duration + editor.playhead + others
                    val near = points.minBy { abs(it - time) }
                    val caught = abs(near - time) * perMs() < 8.dp.toPx()
                    if (caught && near != snapped) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    snapped = if (caught) near else -1L
                    return if (caught) near else time
                }
                if (lane == 3 || lane == 4) {
                    val at = timeAt(down.position.x)
                    val row = project.tracks.filter { it.voice == (lane == 4) }
                    val chosen = row.firstOrNull { it.id == editor.track }
                    if (chosen != null && abs(down.position.x - x(chosen.start)) < reach) { hold = Hold.TRACK_START; track = chosen }
                    else if (chosen != null && abs(down.position.x - x(chosen.end(project.duration))) < reach) { hold = Hold.TRACK_END; track = chosen }
                    else {
                        track = chosen?.takeIf { at >= it.start && at < it.end(project.duration) }
                            ?: row.lastOrNull { at >= it.start && at < it.end(project.duration) }
                        if (track != null && track.id == editor.track) hold = Hold.TRACK
                    }
                } else if (lane == 1) {
                    index = project.clips.indices.firstOrNull { down.position.x >= x(project.startOf(it)) && down.position.x < x(project.startOf(it) + project.clips[it].duration) } ?: -1
                    val chosen = project.clips.indexOfFirst { it.id == editor.clip }
                    if (chosen >= 0) {
                        val from = x(project.startOf(chosen))
                        val to = x(project.startOf(chosen) + project.clips[chosen].duration)
                        if (abs(down.position.x - from) < reach) { hold = Hold.CLIP_START; index = chosen }
                        else if (abs(down.position.x - to) < reach) { hold = Hold.CLIP_END; index = chosen }
                    }
                    if (hold == Hold.SCRUB) cross = project.clips.indices.drop(1)
                        .firstOrNull { abs(down.position.x - x(project.startOf(it))) < 14.dp.toPx() && abs(y - 51.dp.toPx()) < 18.dp.toPx() }
                        ?.let { project.clips[it] }
                } else if (lane == 2) {
                    val at = timeAt(down.position.x)
                    val chosen = project.titles.firstOrNull { it.id == editor.title }
                    if (chosen != null && abs(down.position.x - x(chosen.start)) < reach) { hold = Hold.TITLE_START; title = chosen }
                    else if (chosen != null && abs(down.position.x - x(chosen.end)) < reach) { hold = Hold.TITLE_END; title = chosen }
                    else {
                        title = chosen?.takeIf { at in it.start..it.end } ?: project.titles.lastOrNull { at in it.start..it.end }
                        if (title != null && title.id == editor.title) hold = Hold.TITLE
                    }
                }
                        // A diamond under the finger wins: tap to go there, drag to retime it.
                var keyAt = 0L
                val keyRow = (if (editor.keyTitle() != null) 108 else 72).dp.toPx()
                val key = editor.marks().minByOrNull { abs(x(it.first) - down.position.x) }
                    ?.takeIf { abs(x(it.first) - down.position.x) < 16.dp.toPx() && abs(y - keyRow) < 13.dp.toPx() }
                if (key != null) {
                    hold = Hold.KEY
                    keyAt = key.second.at
                    cross = null
                    editor.keyClip()?.let { editor.select(clip = it.id) }
                }
                val clip = project.clips.getOrNull(index)
                val velocity = VelocityTracker()
                var moved = false
                var pinched = false

                // Holding still on a clip picks it up.
                if (hold == Hold.SCRUB && cross == null && ((lane == 1 && clip != null) || title != null || track != null)) {
                    val early = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                        while (true) {
                            val event = awaitPointerEvent()
                            if (event.changes.size > 1 || event.changes.none { it.pressed }) break
                            if ((event.changes[0].position - down.position).getDistance() > viewConfiguration.touchSlop) break
                        }
                        true
                    }
                    if (early == null) {
                        when {
                            title != null -> { hold = Hold.TITLE; editor.select(title = title.id) }
                            track != null -> { hold = Hold.TRACK; editor.select(track = track.id) }
                            clip != null -> { hold = Hold.REORDER; carried = clip.id to down.position.x; editor.select(clip = clip.id) }
                        }
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                }
                var slot = index // where a carried clip would land
                var stopped = false
                /** A firm tap the moment a trim runs out of footage. */
                fun limit(wanted: Long, got: Long): Long {
                    if (wanted != got && !stopped) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    stopped = wanted != got
                    return got
                }
                if (hold != Hold.SCRUB) editor.begin()
                var last = down.position.x
                var lastY = down.position.y
                var total = 0f
                val head = editor.playhead
                var auto = 0L // how far the edges have scrolled the timeline during this drag
                fun apply() {
                    val shift = (total / perMs()).toLong() + auto
                    when (hold) {
                        Hold.SCRUB -> {}
                        Hold.KEY -> key?.let { keyAt = editor.moveKey(keyAt, snap(it.first + shift)) }
                        Hold.CLIP_START -> clip?.let { c ->
                            val wanted = c.from + (shift * c.speed).toLong()
                            editor.live(c.copy(from = limit(wanted, wanted.coerceIn(0, c.to - 200))))
                        }
                        Hold.CLIP_END -> clip?.let { c ->
                            val wanted = c.to + (shift * c.speed).toLong()
                            editor.live(c.copy(to = limit(wanted, wanted.coerceIn(c.from + 200, c.length))))
                        }
                        Hold.TITLE -> title?.let { t ->
                            val wide = t.end - t.start
                            val start = snap(t.start + shift).coerceIn(0, (editor.project.duration - wide).coerceAtLeast(0))
                            editor.live(t.copy(start = start, end = start + wide))
                        }
                        Hold.TITLE_START -> title?.let {
                            // A layer's front trims into its video, and cannot go back past the file's start.
                            val earliest = if (it.from >= 0) (it.start - it.from).coerceAtLeast(0) else 0L
                            val start = snap(it.start + shift).coerceIn(earliest, it.end - 300)
                            editor.live(it.copy(start = start, from = if (it.from >= 0) it.from + start - it.start else it.from))
                        }
                        Hold.TITLE_END -> title?.let { editor.live(it.copy(end = snap(it.end + shift).coerceIn(it.start + 300, maxOf(editor.project.duration, it.start + 300)))) }
                        Hold.TRACK -> track?.let {
                            editor.live(it.copy(start = snap(it.start + shift).coerceIn(0, (editor.project.duration - 200).coerceAtLeast(0))))
                        }
                        // Pulling the front trims into the song; the rest stays where it was.
                        Hold.TRACK_START -> track?.let {
                            val moveBy = shift.coerceIn(maxOf(-it.from, -it.start), maxOf(0L, it.part - 500))
                            editor.live(it.copy(start = it.start + moveBy, from = it.from + moveBy))
                        }
                        Hold.TRACK_END -> track?.let {
                            val to = (it.from + (snap(it.end(editor.project.duration) + shift) - it.start)).coerceAtLeast(it.from + 500).coerceAtMost(it.length)
                            editor.live(it.copy(to = to, loop = false))
                        }
                        Hold.REORDER -> carried?.first?.let { id ->
                            carried = id to last
                            val below = lastY > 90.dp.toPx() && editor.project.clips.size > 1
                            if (below != dropping) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            dropping = below
                            val now = editor.project
                            val to = now.clips.indices.count { now.clips[it].id != id && now.startOf(it) + now.clips[it].duration / 2 < timeAt(last) }
                            if (to != slot) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            slot = to
                        }
                    }
                    val now = editor.project
                    // A trimmed front keeps its handle under the finger.
                    val removed = if (hold == Hold.CLIP_START) clip?.let { c -> now.clips.firstOrNull { it.id == c.id }?.let { c.duration - it.duration } } ?: 0L else 0L
                    if (hold != Hold.REORDER) editor.scrub(head + auto - removed)
                    val length = when (hold) {
                        Hold.CLIP_START, Hold.CLIP_END -> now.clips.firstOrNull { it.id == clip?.id }?.duration
                        Hold.TITLE_START, Hold.TITLE_END, Hold.TITLE -> now.titles.firstOrNull { it.id == title?.id }?.let { if (hold == Hold.TITLE) it.start else it.end - it.start }
                        Hold.TRACK_START, Hold.TRACK_END, Hold.TRACK -> now.tracks.firstOrNull { it.id == track?.id }?.let { if (hold == Hold.TRACK) it.start else it.end(now.duration) - it.start }
                        else -> null
                    }
                    tip = length?.let { last to "%.1fs".format(it / 1000f) }
                    // A layer carried up onto the strip goes back to being a clip.
                    if (hold == Hold.TITLE && (title?.from ?: -1L) >= 0) {
                        val above = lastY < 80.dp.toPx()
                        if (above != dropping) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        dropping = above
                        if (above) tip = last to "Join"
                    }
                }
                // Resting a dragged thing near either side scrolls on.
                val edges = scope.launch {
                    while (true) {
                        delay(16)
                        if (hold == Hold.SCRUB || !moved || pinched) continue
                        val zone = 36.dp.toPx()
                        val pull = if (last < zone) -(1f - last / zone) else if (last > size.width - zone) 1f - (size.width - last) / zone else 0f
                        if (pull == 0f) continue
                        val before = editor.playhead
                        val step = (pull.coerceIn(-1f, 1f) * 8.dp.toPx() / perMs()).toLong()
                        scrubTo(before + step)
                        auto += editor.playhead - before
                        apply()
                    }
                }
                try {
                    while (true) {
                        val event = awaitPointerEvent()
                        val fingers = event.changes.count { it.pressed }
                        if (fingers == 0) break
                        if (fingers >= 2) {
                            pinched = true
                            scale = (scale * event.calculateZoom()).coerceIn(6f, 400f)
                            event.changes.forEach { it.consume() }
                            continue
                        }
                        if (pinched) continue
                        val change = event.changes.firstOrNull { it.id == down.id } ?: continue
                        val dragged = if (hold == Hold.REORDER || (hold == Hold.TITLE && (title?.from ?: -1L) >= 0)) (change.position - down.position).getDistance() else abs(change.position.x - down.position.x)
                        if (!moved && dragged < viewConfiguration.touchSlop) continue
                        val dx = change.position.x - if (moved) last else down.position.x
                        moved = true
                        last = change.position.x
                        lastY = change.position.y
                        total = change.position.x - down.position.x
                        change.consume()
                        if (hold != Hold.SCRUB) { apply(); continue }
                        velocity.addPosition(change.uptimeMillis, change.position)
                        scrubTo(editor.playhead - (dx / perMs()).toLong())
                    }
                } finally {
                    edges.cancel()
                }
                tip = null
                if (hold == Hold.TITLE && dropping) editor.project.titles.firstOrNull { it.id == title?.id }?.let {
                    editor.change(editor.project.landed(it, editor.newId(), timeAt(last)))
                    editor.select()
                }
                dropping = false
                if (hold == Hold.REORDER) {
        carried?.let { (id, at) ->
                        val time = timeAt(at)
                        val now = editor.project
                        // Its new place is after every other clip whose middle the finger has passed.
                        val to = now.clips.indices.count { now.clips[it].id != id && now.startOf(it) + now.clips[it].duration / 2 < time }
                        val piece = now.clips.firstOrNull { it.id == id }
                        if (moved && dropping && piece != null) {
                            // Off the main strip and onto a layer, where the finger let go.
                            val rest = now.copy(clips = now.clips - piece)
                            val wide = piece.to - piece.from
                            val start = (time - wide / 2).coerceIn(0, (rest.duration - wide).coerceAtLeast(0))
                            val layer = Title(editor.newId(), "▶ Layer", true, start, start + wide, x = 0.72f, y = 0.28f, size = 0.4f, image = piece.path, from = piece.from, volume = piece.volume)
                            editor.change(rest.copy(titles = rest.titles + layer))
                            editor.select(title = layer.id)
                        } else if (moved) editor.reorder(id, to)
                    }
                    carried = null
                    dropping = false
                    editor.end()
                } else if (hold != Hold.SCRUB) {
                    editor.end()
                }
                if (!moved && !pinched && hold != Hold.REORDER) {
                    when {
                        key != null -> editor.scrub(key.first)
                        cross != null -> editor.select(cross = cross.id)
                        lane == 1 && clip != null -> editor.select(clip = clip.id)
                        lane == 2 && title != null -> editor.select(title = title.id)
                        track != null -> editor.select(track = track.id)
                        lane == 0 -> editor.scrub(timeAt(down.position.x))
                        else -> editor.select()
                    }
                } else if (moved && !pinched && hold == Hold.SCRUB) {
                    val speed = velocity.calculateVelocity().x
                    var before = 0f
                    scope.launch {
                        fling.snapTo(0f)
                        fling.animateDecay(speed, exponentialDecay(1.5f)) {
                            scrubTo(editor.playhead - ((value - before) / perMs()).toLong())
                            before = value
                        }
                    }
                }
            }
        },
    ) {
        val project = editor.project
        val perMs = scale.dp.toPx() / 1000f
        fun x(time: Long) = size.width / 2 + (time - editor.playhead) * perMs
        val text = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { textSize = 10.dp.toPx(); color = 0xFF8A8A92.toInt() }
        fun label(value: String, left: Float, base: Float, white: Boolean = false) = drawIntoCanvas {
            text.color = if (white) -1 else 0xFF8A8A92.toInt()
            it.nativeCanvas.drawText(value, left, base, text)
        }
        // Ruler: the step widens as you zoom out.
        val step = listOf(500L, 1000, 2000, 5000, 10_000, 30_000, 60_000, 300_000).firstOrNull { it * perMs >= 56.dp.toPx() } ?: 600_000L
        var mark = ((editor.playhead - (size.width / 2 / perMs).toLong()).coerceAtLeast(0) / step) * step
        while (mark <= project.duration && x(mark) < size.width) {
            label("%d:%02d".format(mark / 60_000, mark / 1000 % 60), x(mark) + 3.dp.toPx(), 14.dp.toPx())
            drawLine(Color(0xFF4A4A52), Offset(x(mark), 16.dp.toPx()), Offset(x(mark), 21.dp.toPx()), 1.dp.toPx())
            mark += step
        }
        val top = 24.dp.toPx()
        val high = 54.dp.toPx()
        var start = 0L
        project.clips.forEach { clip ->
            val left = x(start)
            val wide = clip.duration * perMs
            start += clip.duration
            if (left + wide < 0 || left > size.width) return@forEach
            val faded = carried?.first == clip.id
            drawRect(Color(0xFF26262B), Offset(left, top), Size(wide, high))
            val strip = frames[clip.path].orEmpty()
            if (strip.isNotEmpty()) drawIntoCanvas {
                val canvas = it.nativeCanvas
                canvas.save()
                canvas.clipRect(left, top, left + wide - 1.dp.toPx(), top + high)
                var at = maxOf(left, left - ((left / high).toInt()) * high)
                while (at < minOf(left + wide, size.width)) {
                    val source = clip.from + ((at - left) / perMs * clip.speed).toLong()
                    val picture = strip.minBy { f -> abs(f.first - source) }.second
                    val side = minOf(picture.width, picture.height)
                    val cut = android.graphics.Rect((picture.width - side) / 2, (picture.height - side) / 2, (picture.width + side) / 2, (picture.height + side) / 2)
                    canvas.drawBitmap(picture, cut, android.graphics.RectF(at, top, at + high, top + high), null)
                    at += high
                }
                canvas.restore()
            }
            if (faded) drawRect(Color.Black.copy(alpha = 0.6f), Offset(left, top), Size(wide, high))
            val tags = listOfNotNull(
                "photo".takeIf { clip.photo }, "reversed".takeIf { clip.reversed },
                "${clip.speed}×".takeIf { clip.speed != 1f }, "muted".takeIf { clip.volume == 0f },
                clip.look.label.takeIf { clip.look != Look.NONE },
            ).joinToString(" · ")
            if (tags.isNotEmpty()) label(tags, left + 6.dp.toPx(), top + high - 5.dp.toPx(), true)
            if (clip.id == editor.clip) {
                drawRect(Color.White, Offset(left, top), Size(wide, high), style = Stroke(2.dp.toPx()))
                for (edge in listOf(left, left + wide)) {
                    drawRoundRect(Color.White, Offset(edge - 6.dp.toPx(), top), Size(12.dp.toPx(), high), CornerRadius(4.dp.toPx()))
                    drawLine(Color.Black, Offset(edge, top + high * 0.35f), Offset(edge, top + high * 0.65f), 2.dp.toPx())
                }
            }
        }
        val row = 84.dp.toPx()
        // The chosen text is drawn last so that its ends are never hidden.
        project.titles.sortedBy { it.id == editor.title }.forEach { t ->
            val left = x(t.start)
            val wide = (t.end - t.start) * perMs
            val on = t.id == editor.title
            drawRoundRect(if (on) Blue else if (t.from >= 0) Color(0xFF0F766E) else Color(0xFF5B3FA8), Offset(left, row), Size(wide, 28.dp.toPx()), CornerRadius(6.dp.toPx()))
            drawIntoCanvas {
                it.nativeCanvas.save()
                it.nativeCanvas.clipRect(left, row, left + wide, row + 28.dp.toPx())
                label(t.text.replace('\n', ' '), maxOf(left, 0f) + 8.dp.toPx(), row + 18.dp.toPx(), true)
                it.nativeCanvas.restore()
            }
            if (on) for (edge in listOf(left, left + wide)) drawRoundRect(Color.White, Offset(edge - 4.dp.toPx(), row), Size(8.dp.toPx(), 28.dp.toPx()), CornerRadius(4.dp.toPx()))
        }
        project.tracks.forEach { t ->
            val left = x(t.start)
            val wide = (t.end(project.duration) - t.start) * perMs
            val row = (if (t.voice) 148 else 118).dp.toPx()
            val on = t.id == editor.track
            drawRoundRect(if (on) Blue else if (t.voice) Color(0xFF9A4D12) else Color(0xFF1F6F54), Offset(left, row), Size(wide, 26.dp.toPx()), CornerRadius(7.dp.toPx()))
            label((if (t.voice) "Voice" else "Music: " + File(t.path).nameWithoutExtension) + if (t.loop) "  (loop)" else "", maxOf(left, 0f) + 8.dp.toPx(), row + 17.dp.toPx(), true)
            if (on) for (edge in listOf(left, left + wide)) drawRoundRect(Color.White, Offset(edge - 4.dp.toPx(), row), Size(8.dp.toPx(), 26.dp.toPx()), CornerRadius(4.dp.toPx()))
        }
        // A diamond on each cut opens its transition.
        for (i in 1 until project.clips.size) {
            val clip = project.clips[i]
            val at = Offset(x(project.startOf(i)), 51.dp.toPx())
            val on = clip.id == editor.cross
            rotate(45f, at) {
                drawRoundRect(if (on) Blue else if (clip.cross != Cross.NONE) Gold else Color.White, at - Offset(8.dp.toPx(), 8.dp.toPx()), Size(16.dp.toPx(), 16.dp.toPx()), CornerRadius(4.dp.toPx()))
            }
            drawLine(Color.Black, at - Offset(4.dp.toPx(), 0f), at + Offset(4.dp.toPx(), 0f), 2.dp.toPx())
        }
        // Keyframes: joined by a line, white and larger under the playhead.
        val marks = editor.marks()
        val keyRow = (if (editor.keyTitle() != null) 108 else 72).dp.toPx()
        if (marks.size > 1) drawLine(Gold, Offset(x(marks.first().first), keyRow), Offset(x(marks.last().first), keyRow), 2.dp.toPx())
        marks.forEach { (time, key) ->
            val at = Offset(x(time), keyRow)
            val here = kotlin.math.abs(time - editor.playhead) <= 100
            val half = (if (here) 7 else 5).dp.toPx()
            rotate(45f, at) {
                drawRect(Color.Black, at - Offset(half + 1.5.dp.toPx(), half + 1.5.dp.toPx()), Size(half * 2 + 3.dp.toPx(), half * 2 + 3.dp.toPx()))
                drawRect(if (here) Color.White else Gold, at - Offset(half, half), Size(half * 2, half * 2))
            }
            // A square-off mark shows where the picture jumps instead of gliding.
            if (key.ease == Ease.HOLD) drawLine(Color.White, at + Offset(9.dp.toPx(), -6.dp.toPx()), at + Offset(9.dp.toPx(), 6.dp.toPx()), 2.dp.toPx())
        }
        carried?.let { (id, at) ->
            val time = editor.playhead + ((at - size.width / 2) / perMs).toLong()
            val rest = project.clips.filter { it.id != id }
            val to = project.clips.indices.count { project.clips[it].id != id && project.startOf(it) + project.clips[it].duration / 2 < time }
            val moving = project.clips.firstOrNull { it.id == id }
            val from = project.clips.indexOfFirst { it.id == id }
            // The line sits on the boundary, counted with the carried clip still in place.
            val slot = if (to > from) to + 1 else to
            if (moving != null && to <= rest.size) drawRect(Color.White, Offset(x(project.startOf(slot)) - 2.dp.toPx(), top - 4.dp.toPx()), Size(4.dp.toPx(), high + 8.dp.toPx()))
            // The clip itself comes up off the strip: its own frames, on the same line.
            if (moving != null) {
                val wide = (moving.duration * perMs).coerceIn(high, high * 2)
                val left = at - wide / 2
                val up = if (dropping) 82.dp.toPx() else top - 8.dp.toPx()
                val round = CornerRadius(8.dp.toPx())
                drawRoundRect(Color.Black.copy(alpha = 0.45f), Offset(left, up + 8.dp.toPx()), Size(wide, high), round)
                drawRoundRect(Color(0xFF26262B), Offset(left, up), Size(wide, high), round)
                val picture = frames[moving.path].orEmpty().minByOrNull { abs(it.first - moving.from) }?.second
                if (picture != null) drawIntoCanvas {
                    val canvas = it.nativeCanvas
                    val shape = android.graphics.Path().apply { addRoundRect(left, up, left + wide, up + high, round.x, round.y, android.graphics.Path.Direction.CW) }
                    val side = minOf(picture.width, picture.height)
                    val cut = android.graphics.Rect((picture.width - side) / 2, (picture.height - side) / 2, (picture.width + side) / 2, (picture.height + side) / 2)
                    canvas.save()
                    canvas.clipPath(shape)
                    var tile = left
                    while (tile < left + wide) {
                        canvas.drawBitmap(picture, cut, android.graphics.RectF(tile, up, tile + high, up + high), null)
                        tile += high
                    }
                    canvas.restore()
                }
                drawRoundRect(Color.White, Offset(left, up), Size(wide, high), round, style = Stroke(2.dp.toPx()))
                label(if (dropping) "Drop as layer" else "%.1fs".format(moving.duration / 1000f), left + 6.dp.toPx(), up + high - 6.dp.toPx(), true)
            }
        }
        tip?.let { (at, value) ->
            val left = (at - 24.dp.toPx()).coerceIn(0f, size.width - 48.dp.toPx())
            drawRoundRect(Color.Black, Offset(left, 0f), Size(48.dp.toPx(), 20.dp.toPx()), CornerRadius(6.dp.toPx()))
            label(value, left + 8.dp.toPx(), 14.dp.toPx(), true)
        }
        drawLine(Gold, Offset(size.width / 2, 0f), Offset(size.width / 2, size.height), 2.dp.toPx())
    }
}
