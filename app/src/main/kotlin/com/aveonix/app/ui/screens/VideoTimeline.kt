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
import kotlinx.coroutines.launch

private val Blue = Color(0xFF3B82F6)
private val Gold = Color(0xFFFFD60A)

private enum class Hold { SCRUB, CLIP_START, CLIP_END, TITLE, TITLE_START, TITLE_END, TRACK, TRACK_START, TRACK_END, REORDER }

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
    val fling = remember { Animatable(0f) }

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
                /** Pulls a moment onto a nearby cut or the playhead. */
                fun snap(time: Long): Long {
                    val points = editor.project.clips.indices.map { editor.project.startOf(it) } + editor.project.duration + editor.playhead
                    val near = points.minBy { abs(it - time) }
                    return if (abs(near - time) * perMs() < 8.dp.toPx()) near else time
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
                val clip = project.clips.getOrNull(index)
                val velocity = VelocityTracker()
                var moved = false
                var pinched = false

                // Holding still on a clip picks it up.
                if (lane == 1 && hold == Hold.SCRUB && clip != null && cross == null) {
                    val early = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                        while (true) {
                            val event = awaitPointerEvent()
                            if (event.changes.size > 1 || event.changes.none { it.pressed }) break
                            if ((event.changes[0].position - down.position).getDistance() > viewConfiguration.touchSlop) break
                        }
                        true
                    }
                    if (early == null) {
                        hold = Hold.REORDER
                        carried = clip.id to down.position.x
                        editor.select(clip = clip.id)
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                }
                if (hold != Hold.SCRUB) editor.begin()
                var last = down.position.x
                var total = 0f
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
                    if (!moved && abs(change.position.x - down.position.x) < viewConfiguration.touchSlop) continue
                    val dx = change.position.x - if (moved) last else down.position.x
                    moved = true
                    last = change.position.x
                    total = change.position.x - down.position.x
                    change.consume()
                    val shift = (total / perMs()).toLong()
                    when (hold) {
                        Hold.SCRUB -> {
                            velocity.addPosition(change.uptimeMillis, change.position)
                            editor.scrub(editor.playhead - (dx / perMs()).toLong())
                        }
                        Hold.CLIP_START -> clip?.let { c ->
                            editor.live(c.copy(from = (c.from + (shift * c.speed).toLong()).coerceIn(0, c.to - 200)))
                        }
                        Hold.CLIP_END -> clip?.let { c ->
                            editor.live(c.copy(to = (c.to + (shift * c.speed).toLong()).coerceIn(c.from + 200, c.length)))
                        }
                        Hold.TITLE -> title?.let { t ->
                            val wide = t.end - t.start
                            val start = snap(t.start + shift).coerceIn(0, (editor.project.duration - wide).coerceAtLeast(0))
                            editor.live(t.copy(start = start, end = start + wide))
                        }
                        Hold.TITLE_START -> title?.let { editor.live(it.copy(start = snap(it.start + shift).coerceIn(0, it.end - 300))) }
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
                        Hold.REORDER -> carried = carried?.first?.let { it to change.position.x }
                    }
                }
                if (hold == Hold.REORDER) {
                    carried?.let { (id, at) ->
                        val time = timeAt(at)
                        val now = editor.project
                        // Its new place is after every other clip whose middle the finger has passed.
                        val to = now.clips.indices.count { now.clips[it].id != id && now.startOf(it) + now.clips[it].duration / 2 < time }
                        if (moved) editor.reorder(id, to)
                    }
                    carried = null
                    editor.end()
                } else if (hold != Hold.SCRUB) {
                    editor.end()
                }
                if (!moved && !pinched && hold != Hold.REORDER) {
                    when {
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
                            editor.scrub(editor.playhead - ((value - before) / perMs()).toLong())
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
            drawRoundRect(if (on) Blue else Color(0xFF5B3FA8), Offset(left, row), Size(wide, 28.dp.toPx()), CornerRadius(6.dp.toPx()))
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
        carried?.let { (_, at) ->
            drawRoundRect(Blue.copy(alpha = 0.85f), Offset(at - high / 2, top - 4.dp.toPx()), Size(high, high), CornerRadius(10.dp.toPx()))
        }
        drawLine(Gold, Offset(size.width / 2, 0f), Offset(size.width / 2, size.height), 2.dp.toPx())
    }
}
