package com.aveonix.app.ui.screens

import android.graphics.Bitmap
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.aveonix.app.ui.icons.Glyphs
import java.io.File
import kotlin.math.roundToInt

internal val VideoBlue = Color(0xFF3B82F6)
private val Grey = Color(0xFF8A8A92)

internal enum class Sheet(val label: String, val icon: ImageVector, val tint: Color) {
    EDIT("Edit", Glyphs.Scissors, Color(0xFF7C5CFF)), CROSS("Transition", Glyphs.Sparkles, Color(0xFFEC4899)),
    SPEED("Speed", Glyphs.Gauge, Color(0xFFF59E0B)), SOUND("Volume", Glyphs.Volume, Color(0xFF10B981)),
    AUDIO("Music", Glyphs.Audio, Color(0xFF14B8A6)), TEXT("Text", Glyphs.Type, Color(0xFF3B82F6)),
    STICKER("Sticker", Glyphs.Sticker, Color(0xFFF97316)), FILTERS("Filters", Glyphs.Wand, Color(0xFF8B5CF6)),
    ADJUST("Adjust", Glyphs.Sliders, Color(0xFF06B6D4)), EFFECTS("Effects", Glyphs.Image, Color(0xFFEF4444)),
    CANVAS("Canvas", Glyphs.Frame, Color(0xFF64748B)),
}

/** The jobs a tool panel cannot do by itself, because they need a picker, the player or a worker. */
internal class Actions(
    val addMusic: () -> Unit, val addPicture: () -> Unit, val reverse: (Clip) -> Unit,
    val freeze: () -> Unit, val extract: (Clip) -> Unit, val savePicture: () -> Unit, val move: (Clip, Boolean) -> Unit,
    val addTitle: (String, Boolean) -> Unit, val type: (Long) -> Unit,
)

@Composable
private fun Hint(text: String) = Text(text, color = Grey, style = MaterialTheme.typography.labelSmall)

/** A slider whose whole drag is one undo step. */
@Composable
private fun Drag(editor: VideoEditorState, label: String, value: Float, range: ClosedFloatingPointRange<Float>, change: (Float) -> Unit) =
    Slide(label, value, range, { editor.end() }) { editor.begin(); change(it) }

@Composable
private fun CrossCard(cross: Cross, picture: Bitmap?, on: Boolean, p: Float, tap: () -> Unit) {
    Column(Modifier.clickable(onClick = tap), horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(
            Modifier.size(64.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFF7C5CFF))
                .border(2.dp, if (on) VideoBlue else Color.Transparent, RoundedCornerShape(14.dp)),
        ) {
            // A small live rehearsal: your clip leaving, a plain colour arriving.
            if (cross == Cross.BLACK || cross == Cross.WHITE) {
                picture?.let { if (p < 0.5f) drawIntoCanvas { c -> c.nativeCanvas.drawBitmap(it, null, android.graphics.RectF(0f, 0f, size.width, size.height), null) } }
                drawRect((if (cross == Cross.BLACK) Color.Black else Color.White).copy(alpha = 1f - kotlin.math.abs(p - 0.5f) * 2))
            } else picture?.let {
                if (cross != Cross.NONE) drawIntoCanvas { c -> drawLeaving(c.nativeCanvas, it, cross, p, size.width, size.height) }
                else drawIntoCanvas { c -> if (p < 0.5f) c.nativeCanvas.drawBitmap(it, null, android.graphics.RectF(0f, 0f, size.width, size.height), null) }
            }
        }
        Text(cross.label, color = if (on) VideoBlue else Color.White, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
internal fun ColumnScope.ToolPanel(sheet: Sheet, editor: VideoEditorState, picture: Bitmap?, act: Actions) {
    val project = editor.project
    // Without a tapped clip, the tools work on the one under the playhead.
    val clip = project.clips.firstOrNull { it.id == editor.clip } ?: project.clips.getOrNull(project.indexAt(editor.playhead)) ?: return
    val title = project.titles.firstOrNull { it.id == editor.title }?.let { editor.shown(it) }
    val track = project.tracks.firstOrNull { it.id == editor.track }
    when (sheet) {
        Sheet.EDIT -> {
            Pills {
                Pill("Split", icon = Glyphs.Scissors) { editor.split() }
                Pill("Push in", icon = Glyphs.Sparkles) { editor.zoomMove(clip, true) }
                Pill("Pull out", icon = Glyphs.Sparkles) { editor.zoomMove(clip, false) }
                if (clip.keys.isNotEmpty()) Pill("Clear keyframes", icon = Glyphs.Trash) { editor.change(editor.shown(clip).copy(keys = emptyList())) }
                Pill("Cut before playhead", icon = Glyphs.Scissors) { editor.cut(true) }
                Pill("Cut after playhead", icon = Glyphs.Scissors) { editor.cut(false) }
                Pill("Frame back", icon = Glyphs.Previous) { editor.scrub(editor.playhead - 33) }
                Pill("Frame forward", icon = Glyphs.Next) { editor.scrub(editor.playhead + 33) }
                if (project.clips.size > 1) {
                    Pill("Move earlier", icon = Glyphs.Back) { editor.shift(clip.id, -1) }
                    Pill("Move later", icon = Glyphs.Chevron) { editor.shift(clip.id, 1) }
                }
                Pill("Reset clip", icon = Glyphs.Undo) {
                    editor.change(clip.copy(speed = 1f, volume = 1f, look = Look.NONE, strength = 1f, values = emptyMap(), turns = 0, mirrored = false, zoom = 1f, panX = 0f, panY = 0f, keys = emptyList()))
                }
                Pill("Duplicate", icon = Glyphs.Copy) {
                    val twin = clip.copy(id = editor.newId(), cross = Cross.NONE)
                    editor.change(project.copy(clips = project.clips.toMutableList().apply { add(indexOf(clip) + 1, twin) }))
                }
                if (project.clips.size > 1) Pill("Delete", icon = Glyphs.Trash) {
                    editor.change(project.copy(clips = project.clips - clip))
                    editor.select()
                }
            }
            Pills {
                if (!clip.photo) Pill("Reverse", clip.reversed, icon = Glyphs.Undo) { act.reverse(clip) }
                Pill("Freeze frame", icon = Glyphs.Pause) { act.freeze() }
                if (clip.photo) Pill("Slow zoom", clip.moving, icon = Glyphs.Sparkles) { act.move(clip, !clip.moving) }
                Pill("Rotate", icon = Glyphs.Rotate) { editor.change(clip.copy(turns = (clip.turns + 1) % 4)) }
                Pill("Mirror", clip.mirrored, icon = Glyphs.Flip) { editor.change(clip.copy(mirrored = !clip.mirrored)) }
                Pill("Reset framing") { editor.change(clip.copy(zoom = 1f, panX = 0f, panY = 0f, keys = emptyList())) }
                Pill("Save picture", icon = Glyphs.Save) { act.savePicture() }
            }
            Hint("Hold a clip to reorder · pull its ends to trim · ◇ adds a transition")
        }
        Sheet.CROSS -> {
            val target = project.clips.firstOrNull { it.id == editor.cross } ?: project.clips.drop(1).firstOrNull { it.id == clip.id } ?: project.clips.getOrNull(1)
            if (target == null) Hint("Add a second clip to use transitions") else {
                val loop = rememberInfiniteTransition(label = "cross")
                val p by loop.animateFloat(0f, 1f, infiniteRepeatable(tween(1200, easing = LinearEasing), RepeatMode.Restart), label = "p")
                Hint("Between clip ${project.clips.indexOf(target)} and ${project.clips.indexOf(target) + 1}")
                Pills { Cross.entries.forEach { c -> CrossCard(c, picture, target.cross == c, p) { editor.change(target.copy(cross = c)) } } }
                if (target.cross != Cross.NONE) {
                    Drag(editor, "Length ${"%.1f".format(target.crossMs / 1000f)}s", target.crossMs.toFloat(), 200f..2000f) { editor.live(target.copy(crossMs = it.roundToInt())) }
                    Pills { Pill("Use on every cut") { editor.change(project.copy(clips = project.clips.map { it.copy(cross = target.cross, crossMs = target.crossMs) })) } }
                }
            }
        }
        Sheet.SPEED -> {
            Drag(editor, "Speed ${"%.2f".format(clip.speed)}×", clip.speed, 0.25f..4f) { editor.live(clip.copy(speed = (it * 20).roundToInt() / 20f)) }
            Pills { listOf(0.25f, 0.5f, 1f, 1.5f, 2f, 4f).forEach { Pill("$it×", clip.speed == it) { editor.change(clip.copy(speed = it)) } } }
            Pills { Pill("Speed on all clips", icon = Glyphs.Copy) { editor.change(project.copy(clips = project.clips.map { it.copy(speed = clip.speed) })) } }
        }
        Sheet.SOUND -> {
            Drag(editor, "Clip volume", clip.volume, 0f..2f) { editor.live(clip.copy(volume = it)) }
            Pills {
                Pill("Mute", clip.volume == 0f) { editor.change(clip.copy(volume = if (clip.volume == 0f) 1f else 0f)) }
                Pill("Volume on all clips", icon = Glyphs.Copy) { editor.change(project.copy(clips = project.clips.map { it.copy(volume = clip.volume) })) }
                Pill("Mute all") { editor.change(project.copy(clips = project.clips.map { it.copy(volume = 0f) })) }
                if (!clip.photo && clip.speed == 1f) Pill("Detach sound", icon = Glyphs.Audio) { act.extract(clip) }
            }
            Hint("Above 100% is heard in the saved video")
        }
        Sheet.AUDIO -> {
            Pills {
                Pill("Add music", true, icon = Glyphs.Audio) { act.addMusic() }
                if (track != null) Pill("Remove", icon = Glyphs.Trash) { editor.change(project.copy(tracks = project.tracks - track)); editor.select() }
            }
            if (track == null) Hint("Tap a sound on the timeline to trim, move and fade it") else {
                Text(File(track.path).name, color = Color.White, maxLines = 1)
                Drag(editor, "Volume", track.volume, 0f..2f) { editor.live(track.copy(volume = it)) }
                Drag(editor, "Starts in file ${"%.1f".format(track.from / 1000f)}s", track.from.toFloat(), 0f..(track.to - 500).coerceAtLeast(1).toFloat()) { editor.live(track.copy(from = it.toLong())) }
                Drag(editor, "Ends in file ${"%.1f".format(track.to / 1000f)}s", track.to.toFloat(), (track.from + 500).coerceAtMost(track.length).toFloat()..track.length.toFloat()) { editor.live(track.copy(to = it.toLong())) }
                Drag(editor, "Fade in ${"%.1f".format(track.fadeIn / 1000f)}s", track.fadeIn.toFloat(), 0f..5000f) { editor.live(track.copy(fadeIn = it.toInt())) }
                Drag(editor, "Fade out ${"%.1f".format(track.fadeOut / 1000f)}s", track.fadeOut.toFloat(), 0f..5000f) { editor.live(track.copy(fadeOut = it.toInt())) }
                Pills {
                    Pill("Repeat to the end", track.loop) { editor.change(track.copy(loop = !track.loop)) }
                    Pill("End at playhead") {
                        val length = editor.playhead - track.start
                        if (length >= 500) editor.change(track.copy(loop = false, to = (track.from + length).coerceAtMost(track.length)))
                    }
                    Pill("Start at playhead") { editor.change(track.copy(start = editor.playhead.coerceAtMost((project.duration - 200).coerceAtLeast(0)))) }
                }
            }
        }
        Sheet.TEXT, Sheet.STICKER -> {
            if (sheet == Sheet.TEXT) Pills { Pill("Add text", true, icon = Glyphs.Plus) { act.type(0L) } }
            else {
                Pills { Pill("Photo on top", true, icon = Glyphs.Image) { act.addPicture() } }
                Pills { Stickers.forEach { Text(it, Modifier.clickable { act.addTitle(it, true) }.padding(2.dp), style = MaterialTheme.typography.headlineMedium) } }
            }
            if (title == null) Hint("Drag on the video to place · pinch to size and turn") else {
                val words = !title.sticker && title.image == null
                Pills {
                    if (words) Pill("Edit words") { act.type(title.id) }
                    if (title.keys.isNotEmpty()) Pill("Clear keyframes", icon = Glyphs.Trash) { editor.change(title.copy(keys = emptyList())) }
                    Pill("Show from here") { if (editor.playhead < title.end - 200) editor.change(title.copy(start = editor.playhead)) }
                    Pill("Hide from here") { if (editor.playhead > title.start + 200) editor.change(title.copy(end = editor.playhead)) }
                    Pill("Whole video") { editor.change(title.copy(start = 0, end = project.duration)) }
                    Pill("Duplicate") {
                        val twin = title.copy(id = editor.newId(), x = (title.x + 0.05f).coerceAtMost(1f), y = (title.y + 0.05f).coerceAtMost(1f), keys = title.keys.map { it.copy(x = it.x + 0.05f, y = it.y + 0.05f) })
                        editor.change(project.copy(titles = project.titles + twin))
                        editor.select(title = twin.id)
                    }
                    Pill("Delete", icon = Glyphs.Trash) { editor.change(project.copy(titles = project.titles - title)); editor.select() }
                }
                Pills { Anim.entries.filter { words || it != Anim.TYPE }.forEach { a -> Pill(a.label, title.anim == a) { editor.change(title.copy(anim = a)) } } }
                Drag(editor, "Opacity", title.alpha, 0.1f..1f) { editor.live(title.copy(alpha = it)) }
                if (words) {
                    Dots(title.colour) { editor.change(title.copy(colour = it)) }
                    Pills { TextStyle.entries.forEach { s -> Pill(s.label, title.style == s) { editor.change(title.copy(style = s)) } } }
                    Pills { TextFont.entries.forEach { f -> Pill(f.label, title.font == f) { editor.change(title.copy(font = f)) } } }
                }
            }
        }
        Sheet.FILTERS -> {
            if (clip.look != Look.NONE) Drag(editor, "Strength", clip.strength, 0f..1f) { editor.live(clip.copy(strength = it)) }
            Pills {
                Look.entries.forEach { look ->
                    Column(Modifier.clickable { editor.change(clip.copy(look = look, strength = 1f)) }, horizontalAlignment = Alignment.CenterHorizontally) {
                        val tile = Modifier.size(64.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFF26262B))
                            .border(2.dp, if (clip.look == look) VideoBlue else Color.Transparent, RoundedCornerShape(14.dp))
                        if (picture == null) Box(tile) else Image(
                            picture.asImageBitmap(), null, tile, contentScale = ContentScale.Crop,
                            colorFilter = ColorFilter.colorMatrix(ColorMatrix(tones(PhotoEdit(), look))),
                        )
                        Text(look.label, color = if (clip.look == look) VideoBlue else Color.White, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            Pills { Pill("Apply to all clips") { editor.change(project.copy(clips = project.clips.map { it.copy(look = clip.look, strength = clip.strength, values = clip.values) })) } }
        }
        Sheet.ADJUST -> {
            var param by remember { mutableStateOf(Param.EXPOSURE) }
            val value = clip.values[param] ?: 0f
            Drag(editor, param.label, value, param.low..param.high) {
                editor.live(clip.copy(values = if (it == 0f) clip.values - param else clip.values + (param to it)))
            }
            Pills { Param.entries.filter { it != Param.VIGNETTE && it != Param.GRAIN }.forEach { Pill(it.label, param == it, it in clip.values) { param = it } } }
            Pills { Pill("Clear ${param.label.lowercase()}", icon = Glyphs.Close) { editor.change(clip.copy(values = clip.values - param)) } }
        }
        Sheet.EFFECTS -> {
            Drag(editor, "Vignette", project.vignette, 0f..1f) { editor.project = editor.project.copy(vignette = it) }
            Pills {
                Pill("Film grain", project.grain) { editor.change(project.copy(grain = !project.grain)) }
                Pill("Cinema bars", project.bars) { editor.change(project.copy(bars = !project.bars)) }
                Pill("Light leak", project.leak) { editor.change(project.copy(leak = !project.leak)) }
                Pill("Progress line", project.meter) { editor.change(project.copy(meter = !project.meter)) }
            }
            Hint("Effects cover the whole video")
        }
        Sheet.CANVAS -> {
            Pills {
                listOf("Original" to 0f, "9:16" to 9f / 16, "16:9" to 16f / 9, "1:1" to 1f, "4:5" to 0.8f, "4:3" to 4f / 3, "21:9" to 21f / 9)
                    .forEach { (name, r) -> Pill(name, project.ratio == r) { editor.change(project.copy(ratio = r)) } }
            }
            Pills {
                Pill("Fit", !project.fill) { editor.change(project.copy(fill = false)) }
                Pill("Fill", project.fill) { editor.change(project.copy(fill = true)) }
            }
            Hint("Pinch the video to frame it · double tap to reset")
        }
    }
}
