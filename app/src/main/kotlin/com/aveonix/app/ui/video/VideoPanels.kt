package com.aveonix.app.ui.video

import com.aveonix.app.ui.RulerBar
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.text.font.FontWeight
import com.aveonix.app.ui.Pick
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.PaddingValues
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaScannerConnection
import android.os.Environment
import android.view.TextureView
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aveonix.app.AveonixViewModel
import com.aveonix.app.Frame
import com.aveonix.app.R
import com.aveonix.app.data.shareFiles
import com.aveonix.app.ui.actions.SoundControls
import com.aveonix.app.ui.icons.Glyphs
import com.aveonix.app.ui.screens.Thumb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt

/** Choices slide over the picture, in the app's theme. Sideways it keeps to one side so the video stays visible. */
@Composable
fun BoxScope.VideoPanel(model: AveonixViewModel, panel: Panel, texture: TextureView?, close: () -> Unit) {
    if (panel == Panel.NONE) return
    BoxWithConstraints(Modifier.matchParentSize()) {
        val sideways = maxWidth > maxHeight
        Surface(
            modifier = if (sideways) Modifier.align(Alignment.CenterEnd).width(320.dp).fillMaxHeight()
            else Modifier.align(Alignment.BottomCenter).fillMaxWidth().heightIn(max = maxHeight * 0.5f),
            shape = if (sideways) RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp) else RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.96f),
        ) {
            // Only the edges the panel touches: the far side's camera inset left a blank strip.
            val edges = if (sideways) WindowInsetsSides.End + WindowInsetsSides.Vertical else WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal
            Column(Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(edges)).padding(horizontal = 14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(
                            when (panel) {
                                Panel.SUBTITLES -> R.string.subtitles
                                Panel.AUDIO -> R.string.audio_track
                                Panel.SPEED -> R.string.speed
                                Panel.DISPLAY -> R.string.display
                                Panel.QUEUE -> R.string.queue
                                Panel.SOUND -> R.string.equalizer
                                else -> R.string.more_label
                            },
                        ),
                        Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
                    )
                    com.aveonix.app.ui.WordButton(close, Glyphs.Close, stringResource(R.string.close))
                }
                when (panel) {
                    Panel.SUBTITLES -> Scroll { Subtitles(model) }
                    Panel.AUDIO -> Scroll {
                        val video = model.video
                        var picking by remember { mutableStateOf(false) }
                        if (picking) com.aveonix.app.ui.screens.FilePicker(stringResource(R.string.audio_import), false, { com.aveonix.core.FileKinds.of(it.name) == com.aveonix.core.FileKind.AUDIO }, { picking = false }) {
                            picking = false
                            video.useDub(android.net.Uri.fromFile(it.first()), it.first().name)
                        }
                        TextButton({ video.pause(); picking = true }) {
                            Icon(Glyphs.Plus, null)
                            Text(stringResource(R.string.audio_import))
                        }
                        if (video.audioTracks.isEmpty() && video.dubName == null) Text(stringResource(R.string.no_tracks))
                        video.audioTracks.forEachIndexed { i, track ->
                            Choice(trackName(i, track.language), video.dubName == null && track.index == video.audioTrack) { video.chooseAudio(track.index) }
                        }
                        video.dubName?.let { Choice(it, true) {} }
                        Toggle(R.string.mute_audio, video.muted, change = video::mute)
                        if (video.dubName != null) Sync(video.audioDelay) { video.shiftAudio(it) }
                        com.aveonix.app.ui.IconAct({
                            video.mute(false)
                            video.shiftAudio(0)
                            video.audioTracks.firstOrNull()?.let { video.chooseAudio(it.index) } ?: video.dropDub()
                        }, label = stringResource(R.string.reset))
                    }
                    Panel.SPEED -> Scroll {
                        SpeedPicker(model.video.speed, listOf(0.25f, 0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f, 2.5f, 3f), 0.25f..3f) { model.video.changeSpeed(it) }
                    }
                    Panel.DISPLAY -> Scroll { Display(model) }
                    Panel.QUEUE -> Queue(model)
                    Panel.SOUND -> SoundControls(model, withSpeed = false, padding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp))
                    else -> Scroll { More(model, texture, close) }
                }
            }
        }
    }
}

@Composable
private fun Scroll(content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 16.dp), content = content)

@Composable
private fun Choice(label: String, chosen: Boolean, icon: ImageVector? = null, click: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = click).heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) Icon(icon, null, Modifier.padding(end = 12.dp).size(20.dp))
        Text(label, Modifier.weight(1f), color = if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (chosen) Icon(Glyphs.Check, null, tint = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun Toggle(label: Int, on: Boolean, icon: ImageVector? = null, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) Icon(icon, null, Modifier.padding(end = 12.dp).size(20.dp))
        Text(stringResource(label), Modifier.weight(1f))
        Switch(on, change)
    }
}

@Composable
private fun trackName(number: Int, language: String): String {
    val name = if (language.isBlank() || language == "und") "" else Locale(language).displayLanguage
    return stringResource(R.string.track_number, number + 1) + if (name.isEmpty()) "" else " · $name"
}

@Composable
private fun Subtitles(model: AveonixViewModel) {
    val video = model.video
    val context = LocalContext.current
    var picking by remember { mutableStateOf(false) }
    if (picking) com.aveonix.app.ui.screens.FilePicker(stringResource(R.string.subtitle_import), true, { it.extension.lowercase() in com.aveonix.app.SUBTITLE_TYPES }, { picking = false }) { files ->
        picking = false
        if (files.count { video.importSubtitle(it) } < files.size) Toast.makeText(context, R.string.subtitle_bad, Toast.LENGTH_SHORT).show()
    }
    TextButton({ video.pause(); picking = true }) {
        Icon(Glyphs.Plus, null)
        Text(stringResource(R.string.subtitle_import))
    }
    Choice(stringResource(R.string.off), video.subtitleFile == null && video.textTrack < 0) { video.subtitlesOff() }
    video.textTracks.forEachIndexed { i, track ->
        Choice(trackName(i, track.language), track.index == video.textTrack) { video.useTextTrack(track.index) }
    }
    video.subtitleFiles.forEach { file -> Choice(file.name, file == video.subtitleFile) { video.useSubtitle(file) } }
    if (video.subtitleFiles.isEmpty() && video.textTracks.isEmpty()) Text(stringResource(R.string.no_subtitles), color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (video.subtitleFile != null) Sync(video.delay) { video.delay = it }
    Text(stringResource(R.string.text_size))
    RulerBar(video.textSize.toFloat(), { video.style(size = it.roundToInt()) }, valueRange = 12f..32f)
    Text(stringResource(R.string.position_across))
    RulerBar(video.textX, { video.style(x = it) }, valueRange = -1f..1f)
    Text(stringResource(R.string.position_up))
    RulerBar(video.textUp, { video.style(up = it) }, valueRange = 0f..1f)
    Text(stringResource(R.string.text_background))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(R.string.off, R.string.black, R.string.white).forEachIndexed { i, label ->
            Pick(video.textBack == i, stringResource(label)) { video.style(back = i) }
        }
    }
    com.aveonix.app.ui.IconAct({ video.resetSubtitleStyle() }, label = stringResource(R.string.reset))
}

@Composable
private fun Sync(value: Int, set: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.sync, value / 1000f), Modifier.weight(1f))
        TextButton({ set(value - 250) }) { Text("-0.25") }
        TextButton({ set(value + 250) }) { Text("+0.25") }
        com.aveonix.app.ui.IconAct({ set(0) }, label = stringResource(R.string.reset))
    }
}

@Composable
private fun Display(model: AveonixViewModel) {
    val video = model.video
    Frame.entries.forEach { Choice(stringResource(it.label), it == video.frame) { video.chooseFrame(it) } }
    Text("${stringResource(R.string.zoom)}  ${(video.zoom * 100).roundToInt()}%")
    RulerBar(video.zoom, { video.zoom = it }, valueRange = 0.5f..4f)
    Text(stringResource(R.string.position_across))
    RulerBar(video.panX, { video.panX = it }, valueRange = -1f..1f)
    Text(stringResource(R.string.position_down))
    RulerBar(video.panY, { video.panY = it }, valueRange = -1f..1f)
    Row {
        com.aveonix.app.ui.IconAct({ video.turn = (video.turn + 90) % 360 }, label = stringResource(R.string.rotate_picture))
        com.aveonix.app.ui.IconAct({ video.resetPosition(); video.turn = 0; video.chooseFrame(Frame.FIT) }, label = stringResource(R.string.reset))
    }
}

@Composable
private fun Queue(model: AveonixViewModel) {
    val video = model.video
    val list = rememberLazyListState((video.index - 1).coerceAtLeast(0))
    LazyColumn(state = list, contentPadding = PaddingValues(bottom = 16.dp)) {
        itemsIndexed(video.queue, key = { _, e -> e.path }) { i, item ->
            Row(Modifier.fillMaxWidth().clickable { video.jump(i) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Thumb(item, Modifier.size(96.dp, 56.dp).clip(RoundedCornerShape(10.dp)))
                Text(
                    if (i == video.index) "• ${item.name}" else item.name, Modifier.weight(1f).padding(start = 12.dp), maxLines = 2, overflow = TextOverflow.Ellipsis,
                    fontWeight = if (i == video.index) FontWeight.Bold else FontWeight.Normal,
                )
            }
        }
    }
}

@Composable
private fun More(model: AveonixViewModel, texture: TextureView?, close: () -> Unit) {
    val video = model.video
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val path = video.current?.path ?: return
    Toggle(R.string.mini_window, video.miniWindow, Glyphs.Pip, video::chooseMiniWindow)
    Toggle(R.string.auto_next, video.autoNext, Glyphs.Next, video::chooseAutoNext)
    Toggle(R.string.repeat_video, video.repeatOne, Glyphs.Repeat) { video.chooseRepeat(it) }
    Choice(
        stringResource(if (video.loopStart < 0) R.string.loop_start else if (video.loopEnd < 0) R.string.loop_end else R.string.loop_clear),
        video.loopEnd >= 0, Glyphs.RepeatOne,
    ) { video.markLoop() }
    Choice(if (video.sleepMinutes == 0) stringResource(R.string.sleep) else "${stringResource(R.string.sleep)}: ${video.sleepMinutes}m", video.sleepMinutes > 0, Glyphs.Moon) { video.nextSleep() }
    Choice(stringResource(R.string.open_in_editor), false, Glyphs.Edit) {
        // The editor lives in the main window, so bring that forward.
        video.close()
        model.videoEdit = path
        com.aveonix.app.PlayerActivity.sendAppFront(context)
    }
    Choice(stringResource(R.string.play_as_audio), false, Glyphs.Audio) {
        val entry = video.current ?: return@Choice
        val at = video.position
        com.aveonix.app.PlayerActivity.sendAppFront(context)
        video.close()
        model.player.play(listOf(entry), 0, at)
    }
    Choice(stringResource(R.string.save_frame), false, Glyphs.Image) {
        // Read the picture on screen first; writing it happens in the background.
        val picture = texture?.getBitmap(video.width, video.height)
        close()
        if (picture != null) scope.launch {
            val saved = withContext(Dispatchers.IO) { saveFrame(context, picture) }
            model.show(if (saved) R.string.frame_saved else R.string.problem_failed)
        }
    }
    Choice(stringResource(if (path in model.favorites) R.string.starred else R.string.favorite), path in model.favorites, if (path in model.favorites) Glyphs.StarFilled else Glyphs.Star) { model.toggleFavorite(path) }
    Choice(stringResource(R.string.share), false, Glyphs.Share) { shareFiles(context, listOf(path)) }
    Choice(stringResource(R.string.info), false, Glyphs.Info) { model.details = path }
    Choice(stringResource(R.string.move_to_vault), false, Glyphs.Lock) { close(); model.moveToVault(listOf(path)) }
    Choice(stringResource(R.string.delete_label), false, Glyphs.Trash) {
        video.pause()
        close()
        model.clearSelection()
        model.toggle(path)
        model.askDelete()
    }
}

private fun saveFrame(context: Context, picture: Bitmap): Boolean = runCatching {
    @Suppress("DEPRECATION")
    val folder = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "Aveonix")
    folder.mkdirs()
    val file = File(folder, "frame_${System.currentTimeMillis()}.jpg")
    file.outputStream().use { check(picture.compress(Bitmap.CompressFormat.JPEG, 95, it)) }
    MediaScannerConnection.scanFile(context, arrayOf(file.path), null, null)
}.isSuccess

@Composable
fun SpeedPicker(speed: Float, options: List<Float>, range: ClosedFloatingPointRange<Float>, set: (Float) -> Unit) {
    Text("${speed}x", style = MaterialTheme.typography.titleLarge)
    RulerBar(speed, { set((it * 20).roundToInt() / 20f) }, valueRange = range)
    options.chunked(3).forEach { line ->
        Row(Modifier.fillMaxWidth()) {
            line.forEach {
                Box(Modifier.weight(1f), Alignment.Center) { Pick(it == speed, "${it}x") { set(it) } }
            }
        }
    }
}
