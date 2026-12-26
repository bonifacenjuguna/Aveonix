package com.aveonix.app.ui.video

import com.aveonix.app.ui.screens.Thumb
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.LinearEasing
import com.aveonix.app.ui.SeekBar
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.sp
import android.media.AudioManager
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.Column
import android.content.res.Configuration
import androidx.compose.ui.platform.LocalConfiguration
import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aveonix.app.AveonixViewModel
import com.aveonix.app.R
import com.aveonix.app.VideoSession
import com.aveonix.app.ui.icons.Glyphs
import com.aveonix.app.ui.theme.Motion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

fun clock(ms: Int): String {
    val s = ms / 1000
    return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%d:%02d".format(s / 60, s % 60)
}

@Composable
private fun Press(icon: ImageVector, label: Int, size: Int = 48, on: Boolean = false, click: () -> Unit) {
    IconButton(click, Modifier.size(size.dp)) {
        // A filled circle marks a control that is switched on.
        Icon(
            icon, stringResource(label),
            Modifier.background(if (on) Color.White.copy(alpha = 0.3f) else Color.Transparent, CircleShape)
                .padding(6.dp).size((size / 2).coerceAtLeast(22).dp),
            tint = Color.White,
        )
    }
}

/** White on a shade over the picture; the accent follows the theme. */
@Composable
fun VideoControls(
    model: AveonixViewModel,
    visible: Boolean,
    locked: Boolean,
    orientation: Int,
    onLock: (Boolean) -> Unit,
    onRotate: () -> Unit,
    onPanel: (Panel) -> Unit,
    onTouch: () -> Unit,
    onPip: () -> Unit,
) {
    val video = model.video
    val entry = video.current ?: return
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(visible && locked, Modifier.align(Alignment.CenterStart).padding(24.dp), enter = fadeIn(Motion.quick()), exit = fadeOut(Motion.quick())) {
            Box(Modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.6f))) {
                Press(Glyphs.Unlock, R.string.unlock, 56) { onLock(false) }
            }
        }
        AnimatedVisibility(visible && !locked, Modifier.fillMaxSize(), enter = fadeIn(Motion.quick()), exit = fadeOut(Motion.quick())) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f))) {
                Row(
                    Modifier.align(Alignment.TopCenter).fillMaxWidth().safeDrawingPadding().padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Press(Glyphs.Back, R.string.back_label) { model.video.close() }
                    Text(entry.name.substringBeforeLast('.'), Modifier.weight(1f), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
                    Press(Glyphs.Captions, R.string.subtitles, 44, video.subtitleFile != null || video.textTrack >= 0) { onPanel(Panel.SUBTITLES) }
                    Press(Glyphs.Volume, R.string.audio_track, 44) { onPanel(Panel.AUDIO) }
                    Press(Glyphs.More, R.string.info, 44) { onPanel(Panel.MORE) }
                }

                Row(Modifier.align(Alignment.Center), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                    if (video.queue.size > 1) Press(Glyphs.Previous, R.string.previous) { video.skip(-1); onTouch() }
                    Jump(true, R.string.back_ten) { video.seekBy(-10_000); onTouch() }
                    Box(Modifier.size(60.dp).clip(CircleShape), Alignment.Center) {
                        Press(if (video.playing) Glyphs.Pause else Glyphs.Play, if (video.playing) R.string.pause else R.string.play, 60) { video.toggle(); onTouch() }
                    }
                    Jump(false, R.string.forward_ten) { video.seekBy(10_000); onTouch() }
                    if (video.queue.size > 1) Press(Glyphs.Next, R.string.next) { video.skip(1); onTouch() }
                }

                Column(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth().safeDrawingPadding().padding(horizontal = 12.dp),
                ) {
                    Box(Modifier.align(Alignment.End)) {
                        IconButton(onRotate) { Phone(!landscape, stringResource(if (landscape) R.string.tool_portrait else R.string.tool_landscape)) }
                    }
                    Timeline(video, onTouch)
                    val audio = LocalContext.current.getSystemService(AudioManager::class.java)
                    var muted by remember { mutableStateOf(audio.isStreamMute(AudioManager.STREAM_MUSIC)) }
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), Arrangement.SpaceBetween) {
                        Tool(Glyphs.Lock, stringResource(R.string.tool_lock)) { onLock(true) }
                        Tool(Glyphs.Pip, "PiP") { onPip() }
                        Tool(Glyphs.Gauge, "${video.speed}x") { onPanel(Panel.SPEED) }
                        Tool(Glyphs.Resize, stringResource(R.string.display)) { onPanel(Panel.DISPLAY) }
                        Tool(Glyphs.Gear, stringResource(R.string.equalizer)) { onPanel(Panel.SOUND) }
                        Tool(Glyphs.Volume, stringResource(if (muted) R.string.tool_unmute else R.string.tool_mute)) {
                            audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_TOGGLE_MUTE, 0)
                            muted = !muted
                            onTouch()
                        }
                        Tool(Glyphs.Rows, stringResource(R.string.queue)) { onPanel(Panel.QUEUE) }
                        Tool(Glyphs.Down, stringResource(R.string.minimize)) { video.floating = true }
                    }
                }
            }
        }
        if (!locked) {
            if (video.resumedFrom > 0) Resumed(video, Modifier.align(Alignment.BottomStart).navigationBarsPadding().padding(start = 16.dp, bottom = 150.dp))
            if (video.ended) Ended(video, Modifier.align(Alignment.Center))
        }
    }
}

@Composable
private fun Tool(icon: ImageVector, text: String, click: () -> Unit) {
    Column(Modifier.clickable(onClick = click).widthIn(min = 64.dp).padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, null, Modifier.size(24.dp), tint = Color.White)
        Text(text, color = Color.White, maxLines = 1, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun Jump(back: Boolean, label: Int, click: () -> Unit) {
    val name = stringResource(label)
    IconButton(click, Modifier.size(44.dp)) {
        Box(contentAlignment = Alignment.Center) {
            Icon(Glyphs.Rotate, name, Modifier.size(32.dp).graphicsLayer { scaleX = if (back) -1f else 1f }, tint = Color.White)
            Text("10", color = Color.White, fontSize = 9.sp)
        }
    }
}

/** A small handset drawn like the real thing, lying down or standing up. */
@Composable
private fun Phone(sideways: Boolean, label: String) {
    Canvas(Modifier.size(if (sideways) 34.dp else 18.dp, if (sideways) 18.dp else 34.dp).semantics { contentDescription = label }) {
        val rim = 1.8.dp.toPx()
        drawRoundRect(Color.White, Offset(rim / 2, rim / 2), Size(size.width - rim, size.height - rim), CornerRadius(4.dp.toPx()), style = Stroke(rim))
        val camera = if (sideways) Offset(4.5.dp.toPx(), center.y) else Offset(center.x, 4.5.dp.toPx())
        drawCircle(Color.White, 1.2.dp.toPx(), camera)
    }
}

/** The seek bar, with a still of where the finger is. */
@Composable
private fun Timeline(video: VideoSession, onTouch: () -> Unit) {
    val path = video.current?.path ?: return
    var scrub by remember(path) { mutableStateOf<Float?>(null) }
    var still by remember(path) { mutableStateOf<Bitmap?>(null) }
    var remaining by remember { mutableStateOf(false) }
    // One still per two seconds; a newer position cancels the older request.
    val wanted = scrub?.let { it.toInt() / 2000 * 2000 }
    LaunchedEffect(wanted) {
        still = wanted?.let { at -> withContext(Dispatchers.IO) { video.still(path, at) } }
    }
    val length = video.duration.coerceAtLeast(1)
    scrub?.let { at ->
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val left = ((maxWidth - 140.dp) * (at / length)).coerceAtLeast(0.dp)
            Column(Modifier.padding(start = left).width(140.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                still?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxWidth().heightIn(max = 140.dp).clip(RoundedCornerShape(10.dp))) }
                Text(clock(at.toInt()), color = Color.White, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
    val accent = MaterialTheme.colorScheme.primary
    SeekBar(
        (scrub ?: video.position.toFloat()).coerceIn(0f, length.toFloat()),
        { scrub = it; onTouch() },
        valueRange = 0f..length.toFloat(),
        onValueChangeFinished = { scrub?.let { video.seek(it.toInt()) }; scrub = null },
        ink = Color.White,
    )
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
        Text(clock(scrub?.toInt() ?: video.position), color = Color.White, style = MaterialTheme.typography.labelMedium)
        if (video.loopStart >= 0) Text(
            "A ${clock(video.loopStart)}" + if (video.loopEnd >= 0) "  B ${clock(video.loopEnd)}" else "",
            color = accent, style = MaterialTheme.typography.labelMedium,
        )
        Text(
            if (remaining) "-${clock((video.duration - video.position).coerceAtLeast(0))}" else clock(video.duration),
            Modifier.clickable { remaining = !remaining }.padding(start = 12.dp),
            color = Color.White, style = MaterialTheme.typography.labelMedium,
        )
    }
}

@Composable
private fun Resumed(video: VideoSession, modifier: Modifier) {
    LaunchedEffect(video.current?.path) { delay(5000); video.resumedFrom = 0 }
    Surface(modifier = modifier, shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(Modifier.padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.resumed_at, clock(video.resumedFrom)), style = MaterialTheme.typography.bodyMedium)
            TextButton({ video.seek(0); video.resumedFrom = 0 }) { Text(stringResource(R.string.start_over)) }
        }
    }
}

/** Replay, or a short countdown to the next video that can be cancelled. */
@Composable
private fun Ended(video: VideoSession, modifier: Modifier) {
    val more = video.index < video.queue.lastIndex
    var count by remember(video.current?.path) { mutableIntStateOf(if (more && video.autoNext) 5 else 0) }
    LaunchedEffect(count) {
        if (count > 0) {
            delay(1000)
            if (count == 1) video.skip(1) else count--
        }
    }
    val colors = MaterialTheme.colorScheme
    Surface(modifier = modifier.padding(24.dp).width(244.dp), shape = RoundedCornerShape(28.dp), color = colors.surfaceContainerHigh.copy(alpha = 0.96f)) {
        Column(Modifier.padding(12.dp), Arrangement.spacedBy(10.dp), Alignment.CenterHorizontally) {
            if (more) {
                val next = video.queue[video.index + 1]
                // The next video's own picture; the ring around play is the countdown.
                Box(Modifier.fillMaxWidth().height(116.dp).clip(RoundedCornerShape(20.dp)).clickable { video.skip(1) }, Alignment.Center) {
                    Thumb(next, Modifier.fillMaxSize(), badge = false)
                    val left by animateFloatAsState(count / 5f, tween(if (count in 1..4) 1000 else 0, easing = LinearEasing), label = "count")
                    Box(Modifier.size(48.dp).background(Color.Black.copy(alpha = 0.6f), CircleShape), Alignment.Center) {
                        if (count > 0) CircularProgressIndicator({ left }, Modifier.fillMaxSize().padding(3.dp), color = Color.White, strokeWidth = 3.dp, trackColor = Color.White.copy(alpha = 0.2f))
                        Icon(Glyphs.Play, stringResource(R.string.play_next_now), Modifier.size(18.dp), tint = Color.White)
                    }
                }
                Text(next.name, maxLines = 1, overflow = TextOverflow.MiddleEllipsis, style = MaterialTheme.typography.labelLarge)
                if (count > 0) Text(stringResource(R.string.next_in, count), color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                EndPill(Glyphs.Repeat, stringResource(R.string.replay)) { count = 0; video.play() }
                if (count > 0) EndPill(Glyphs.Close, stringResource(R.string.action_cancel)) { count = 0 }
            }
        }
    }
}

@Composable
private fun EndPill(icon: ImageVector, label: String, click: () -> Unit) {
    Row(
        Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))
            .clickable(onClick = click).heightIn(min = 40.dp).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.padding(end = 6.dp).size(16.dp))
        Text(label, maxLines = 1, style = MaterialTheme.typography.labelLarge)
    }
}

/** The floating window. Tap for the buttons, which leave on their own. Double tap changes its size. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun FloatingControls(video: VideoSession, modifier: Modifier) {
    var shown by remember { mutableStateOf(true) }
    var touched by remember { mutableIntStateOf(0) }
    LaunchedEffect(shown, touched) { if (shown) { kotlinx.coroutines.delay(2500); shown = false } }
    val round = Modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.55f))
    Box(
        modifier.combinedClickable(
            onDoubleClick = { video.floatScale = if (video.floatScale < 0.85f) 0.95f else 0.66f },
            onClick = { shown = !shown },
        ),
    ) {
        androidx.compose.animation.AnimatedVisibility(shown, Modifier.matchParentSize()) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.3f))) {
                Box(Modifier.align(Alignment.TopStart).padding(6.dp).then(round)) {
                    Press(Glyphs.Resize, R.string.open_label, 36) { video.floating = false }
                }
                Box(Modifier.align(Alignment.TopEnd).padding(6.dp).then(round)) {
                    Press(Glyphs.Close, R.string.close, 36) { video.close() }
                }
                Row(Modifier.align(Alignment.Center), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
                    Box(round) { Jump(true, R.string.back_ten) { touched++; video.seekBy(-10_000) } }
                    Box(round) {
                        Press(if (video.playing) Glyphs.Pause else Glyphs.Play, if (video.playing) R.string.pause else R.string.play, 40) { touched++; video.toggle() }
                    }
                    Box(round) { Jump(false, R.string.forward_ten) { touched++; video.seekBy(10_000) } }
                }
            }
        }
        LinearProgressIndicator(
            { video.position.toFloat() / video.duration.coerceAtLeast(1) },
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(3.dp),
        )
    }
}
