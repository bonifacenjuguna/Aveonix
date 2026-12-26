package com.aveonix.app.ui.actions

import com.aveonix.app.ui.squareFit
import com.aveonix.app.ui.SeekBar
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ExperimentalMaterial3Api
import com.aveonix.app.ui.video.SpeedPicker
import com.aveonix.app.ui.NowPlayingName
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.ui.graphics.Color
import android.media.AudioManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.*
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import kotlin.math.abs
import kotlin.math.roundToInt
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aveonix.app.AveonixViewModel
import com.aveonix.app.Player
import com.aveonix.app.R
import com.aveonix.app.ui.icons.Glyphs
import com.aveonix.app.ui.theme.Motion
import kotlinx.coroutines.delay

/** A floating glass bar that opens into the full player. */
@Composable
fun PlayerDock(model: AveonixViewModel, modifier: Modifier) {
    val player = model.player
    if (player.current == null) return
    var hidden by remember { mutableStateOf(false) }
    val lift = remember { mutableFloatStateOf(0f) }
    val slide = remember { mutableFloatStateOf(0f) }
    val screen = LocalConfiguration.current
    val density = LocalDensity.current
    val widest = with(density) { (screen.screenWidthDp - 66).dp.toPx() }
    val tallest = with(density) { (screen.screenHeightDp - 220).dp.toPx() }
    LaunchedEffect(player.openRequest) {
        if (player.openRequest) { model.playerFull = true; hidden = false; player.openRequest = false }
    }
    BackHandler(enabled = model.playerFull) { model.playerFull = false; hidden = true }
    AnimatedContent(
        model.playerFull to hidden, modifier,
        contentAlignment = Alignment.BottomCenter,
        transitionSpec = { (slideInVertically(Motion.smooth()) { it / 3 } + fadeIn(Motion.quick())) togetherWith fadeOut(Motion.quick()) using SizeTransform(clip = false) },
        label = "player",
    ) { (open, away) ->
        when {
            open -> FullPlayer(model, shrink = { model.playerFull = false; hidden = false }) { model.playerFull = false; hidden = true }
            away -> Box(Modifier.fillMaxWidth(), Alignment.CenterEnd) {
                // A small bubble: out of the way, and one tap brings the card back.
                Box(
                    Modifier.offset { IntOffset(slide.floatValue.toInt(), -lift.floatValue.toInt()) }.navigationBarsPadding()
                        .padding(end = 10.dp, bottom = 104.dp).clip(CircleShape)
                        .pointerInput(widest, tallest) {
                            detectDragGestures { change, drag ->
                                change.consume()
                                slide.floatValue = (slide.floatValue + drag.x).coerceIn(-widest, 0f)
                                lift.floatValue = (lift.floatValue - drag.y).coerceIn(0f, tallest)
                            }
                        }
                        .clickable { hidden = false },
                ) { Disc(player) }
            }
            else -> MiniPlayer(player, lift, hide = { hidden = true }) { model.playerFull = true }
        }
    }
}

@Composable
private fun Cover(player: Player, modifier: Modifier, art: android.graphics.Bitmap? = player.art) {
    Box(modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh), Alignment.Center) {
        if (art != null) Image(art.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Icon(Glyphs.of(com.aveonix.core.FileKind.AUDIO), null, Modifier.fillMaxSize(0.5f), tint = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun Control(icon: ImageVector, label: Int, size: Int = 48, glyph: Int = 24, words: Boolean = true, click: () -> Unit) {
    com.aveonix.app.ui.WordButton(click, icon, stringResource(label), words = words)
}

@Composable
private fun ticking(player: Player): MutableIntState {
    val clock = remember { mutableIntStateOf(player.position) }
    var at by clock
    LaunchedEffect(player.current, player.playing) {
        while (true) { at = player.position; delay(200) }
    }
    return clock
}

@Composable
private fun Disc(player: Player) {
    val still = com.aveonix.app.ui.theme.LocalReducedMotion.current
    var angle by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(player.playing, still) {
        var last = withFrameMillis { it }
        while (player.playing && !still) withFrameMillis { angle = (angle + (it - last) * 0.03f) % 360f; last = it }
    }
    Cover(player, Modifier.size(46.dp).graphicsLayer { rotationZ = angle }.clip(CircleShape))
}

/** Tap opens, swipe changes song, hold and drag moves it out of the way. */
@Composable
private fun MiniPlayer(player: Player, lift: MutableFloatState, hide: () -> Unit, open: () -> Unit) {
    val at by ticking(player)
    val shape = RoundedCornerShape(32.dp)
    val haptics = LocalHapticFeedback.current
    val highest = with(LocalDensity.current) { (LocalConfiguration.current.screenHeightDp - 220).dp.toPx() }
    val colors = MaterialTheme.colorScheme
    CompositionLocalProvider(LocalContentColor provides colors.onSurface) {
        Box(
            Modifier.offset { IntOffset(0, -lift.floatValue.toInt()) }
                .navigationBarsPadding().padding(start = 10.dp, end = 10.dp, bottom = 96.dp).fillMaxWidth()
                .clip(shape).background(colors.surfaceContainerHigh).border(1.dp, colors.outlineVariant, shape)
                .pointerInput(Unit) {
                    detectDragGesturesAfterLongPress(onDragStart = { haptics.performHapticFeedback(HapticFeedbackType.LongPress) }) { change, drag ->
                        change.consume()
                        lift.floatValue = (lift.floatValue - drag.y).coerceIn(0f, highest)
                    }
                }
                .pointerInput(Unit) {
                    var x = 0f
                    detectHorizontalDragGestures(onDragStart = { x = 0f }, onDragEnd = { if (abs(x) > 100f) player.skip(if (x < 0) 1 else -1) }) { _, d -> x += d }
                }
                .clickable(onClick = open),
        ) {
            Row(Modifier.padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Disc(player)
                Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                    Text(player.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
                    Text(player.artist.ifEmpty { "${time(at)} / ${time(player.duration)}" }, maxLines = 1, style = MaterialTheme.typography.bodySmall)
                }
                Control(Glyphs.Previous, R.string.previous, 38) { player.skip(-1) }
                Box(contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        progress = { if (player.duration > 0) (at.toFloat() / player.duration).coerceIn(0f, 1f) else 0f },
                        modifier = Modifier.size(36.dp), color = colors.primary, trackColor = colors.onSurface.copy(alpha = 0.15f), strokeWidth = 2.dp,
                    )
                    Control(if (player.playing) Glyphs.Pause else Glyphs.Play, if (player.playing) R.string.pause else R.string.play, 32, 18) { player.toggle() }
                }
                Control(Glyphs.Next, R.string.next, 38) { player.skip(1) }
                Control(Glyphs.Close, R.string.close, 32) { hide() }
            }
        }
    }
}

private fun time(ms: Int) = "%d:%02d".format(ms / 60000, ms / 1000 % 60)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FullPlayer(model: AveonixViewModel, shrink: () -> Unit, back: () -> Unit) {
    val player = model.player
    val context = LocalContext.current
    val path = player.current?.path ?: return
    var menu by remember { mutableStateOf(false) }
    var scrub by remember { mutableStateOf<Float?>(null) }
    fun carry(move: Boolean) {
        val file = java.io.File(path)
        val root = model.volumes.firstOrNull { path.startsWith(it.path) } ?: return
        back()
        model.collection = null
        model.browse(root.path, file.parent ?: root.path)
        model.toggle(path)
        model.startCarry(move)
    }
    var at by ticking(player)
    var list by remember { mutableStateOf(false) }
    var drag by remember { mutableFloatStateOf(0f) }
    val audio = LocalContext.current.getSystemService(AudioManager::class.java)
    val loud = remember { com.aveonix.app.Loudness(audio, player.sound) }
    var level by remember { mutableFloatStateOf(0f) }
    var touched by remember { mutableIntStateOf(0) }
    var hint by remember { mutableIntStateOf(0) }
    var bar by remember { mutableStateOf(false) }
    LaunchedEffect(touched) { delay(900); bar = false; hint = 0 }
    val colors = MaterialTheme.colorScheme
    val ink = colors.onBackground
    CompositionLocalProvider(LocalContentColor provides ink) {
        Box(Modifier.fillMaxSize().background(colors.background).pointerInput(Unit) { detectTapGestures { } }) {
            Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(Modifier.fillMaxWidth().pointerInput(Unit) {
                    detectVerticalDragGestures(onDragStart = { drag = 0f }, onDragEnd = { if (drag > 80f) shrink() }) { _, y -> drag += y }
                }) {
                    Control(Glyphs.Back, R.string.back_label) { back() }
                    Control(Glyphs.Resize, R.string.minimize, words = false) { shrink() }
                    Spacer(Modifier.weight(1f))
                    CompositionLocalProvider(LocalContentColor provides if (path in model.favorites) Color(0xFF3B82F6) else ink) {
                        Control(if (path in model.favorites) Glyphs.StarFilled else Glyphs.Star, if (path in model.favorites) R.string.starred else R.string.favorite, words = false) { model.toggleFavorite(path) }
                    }
                    Box {
                        Control(Glyphs.More, R.string.info) { menu = true }
                        DropdownMenu(menu, { menu = false }) {
                            @Composable
                            fun item(label: Int, icon: ImageVector, act: () -> Unit) =
                                DropdownMenuItem({ Text(stringResource(label)) }, { menu = false; act() }, leadingIcon = { Icon(icon, null) })
                            fun page(to: AudioPage) { shrink(); model.audioPage = to }
                            item(R.string.add_to_playlist, Glyphs.Plus) { page(AudioPage.AddTo(listOf(path))) }
                            item(R.string.playlists, Glyphs.Rows) { page(AudioPage.Playlists) }
                            item(R.string.history, Glyphs.Info) { page(AudioPage.History) }
                            item(R.string.equalizer, Glyphs.Gear) { model.audioPage = AudioPage.Equalizer }
                            item(R.string.edit_audio, Glyphs.Scissors) { shrink(); model.audioEdit = path }
                            item(R.string.share, Glyphs.Share) { com.aveonix.app.data.shareFiles(context, listOf(path)) }
                            item(R.string.copy_label, Glyphs.Copy) { carry(false) }
                            item(R.string.move_label, Glyphs.Move) { carry(true) }
                            item(R.string.move_to_vault, Glyphs.Lock) { shrink(); model.moveToVault(listOf(path)) }
                            item(R.string.delete_label, Glyphs.Trash) { model.clearSelection(); model.toggle(path); model.askDelete() }
                            item(R.string.info, Glyphs.Info) { model.details = path }
                            if (com.aveonix.core.FileKinds.of(path) == com.aveonix.core.FileKind.AUDIO) item(R.string.set_as, Glyphs.Audio) { model.setAs = path }
                            item(R.string.stop_label, Glyphs.Close) { player.stop() }
                        }
                    }
                }
                if (list) LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                    itemsIndexed(player.queue) { i, song ->
                        val row = Modifier.fillMaxWidth().clickable { player.jump(i) }.padding(vertical = 14.dp)
                        if (i == player.index) NowPlayingName(song.name, row)
                        else Text(song.name, row, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                } else Box(
                    Modifier.weight(1f).fillMaxWidth().mediaGestures(
                        onSide = { player.skip(if (it) 1 else -1) },
                        onVertical = { change, _ ->
                            if (!bar) level = loud.now()
                            level = (level + change * 260f).coerceIn(0f, loud.most)
                            loud.set(level)
                            bar = true
                            touched++
                        },
                        onDoubleTap = { player.seekBy(if (it) 10_000 else -10_000); val step = if (it) 10 else -10; hint = if (hint * step > 0) hint + step else step; touched++ },
                    ),
                    Alignment.Center,
                ) {
                    AnimatedContent(
                        path,
                        transitionSpec = {
                            val way = player.direction
                            (slideInHorizontally(tween(520, easing = FastOutSlowInEasing)) { it * way } + fadeIn(tween(520))) togetherWith
                                (slideOutHorizontally(tween(520, easing = FastOutSlowInEasing)) { -it * way } + fadeOut(tween(520))) using
                                SizeTransform(clip = false)
                        },
                        label = "song",
                    ) { song ->
                        // The leaving cover keeps its own picture while it slides out.
                        var art by remember { mutableStateOf(player.art) }
                        if (song == player.current?.path) art = player.art
                        val turn by transition.animateFloat({ tween(520, easing = FastOutSlowInEasing) }, label = "turn") {
                            if (it == EnterExitState.Visible) 0f else 1f
                        }
                        val entering = transition.targetState == EnterExitState.Visible
                        Box(
                            Modifier.fillMaxWidth().graphicsLayer {
                                rotationY = turn * player.direction * if (entering) 65f else -65f
                                scaleX = 1f - turn * 0.25f
                                scaleY = 1f - turn * 0.25f
                                cameraDistance = 12f * density
                            },
                            Alignment.Center,
                        ) {
                            Cover(player, Modifier.squareFit(0.8f).clip(RoundedCornerShape(28.dp)), art)
                        }
                    }
                    if (bar) LevelBar(level / loud.most, colors.primary, Glyphs.Volume, Modifier.align(Alignment.CenterEnd).offset(x = 20.dp), level.roundToInt())
                    if (hint != 0) Text(
                        if (hint > 0) "+${hint}s" else "${hint}s",
                        Modifier.align(if (hint > 0) Alignment.TopEnd else Alignment.TopStart).padding(8.dp),
                        style = MaterialTheme.typography.titleLarge,
                    )
                }
                Column(Modifier.fillMaxWidth().padding(top = 16.dp)) {
                    AnimatedContent(
                        player.title,
                        transitionSpec = {
                            (slideInHorizontally(tween(420)) { it / 2 * player.direction } + fadeIn(tween(420))) togetherWith
                                (slideOutHorizontally(tween(420)) { -it / 2 * player.direction } + fadeOut(tween(200)))
                        },
                        label = "title",
                    ) { Text(it, Modifier.fillMaxWidth(), style = MaterialTheme.typography.headlineSmall, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                    Text(player.artist, maxLines = 1, color = colors.onSurfaceVariant)
                }
                val length = player.duration.coerceAtLeast(1)
                SeekBar(
                    (scrub ?: if (player.duration > 0) at.toFloat() else 0f).coerceIn(0f, length.toFloat()), { scrub = it },
                    valueRange = 0f..length.toFloat(),
                    onValueChangeFinished = { scrub?.let { at = it.toInt(); player.seek(at) }; scrub = null },
                    ink = ink,
                )
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                    Text(time(scrub?.toInt() ?: if (player.duration > 0) at else 0), style = MaterialTheme.typography.labelMedium)
                    Text(time(player.duration), style = MaterialTheme.typography.labelMedium)
                }
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), Arrangement.SpaceEvenly, Alignment.CenterVertically) {
                    val dim = ink.copy(alpha = 0.4f)
                    CompositionLocalProvider(LocalContentColor provides if (player.shuffled) colors.primary else dim) {
                        Control(Glyphs.Shuffle, R.string.shuffle) { player.toggleShuffle() }
                    }
                    Control(Glyphs.Previous, R.string.previous, 52) { player.skip(-1) }
                    Box(Modifier.size(50.dp).clip(CircleShape).background(ink), Alignment.Center) {
                        CompositionLocalProvider(LocalContentColor provides colors.background) {
                            Control(if (player.playing) Glyphs.Pause else Glyphs.Play, if (player.playing) R.string.pause else R.string.play, 48, 24) { player.toggle() }
                        }
                    }
                    Control(Glyphs.Next, R.string.next, 52) { player.skip(1) }
                    CompositionLocalProvider(LocalContentColor provides if (player.repeat == 0) dim else colors.primary) {
                        Control(if (player.repeat == 2) Glyphs.RepeatOne else Glyphs.Repeat, R.string.repeat) { player.nextRepeat() }
                    }
                }
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly) {
                    var speeds by remember { mutableStateOf(false) }
                    if (speeds) ModalBottomSheet({ speeds = false }) {
                        Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 16.dp)) {
                            SpeedPicker(player.speed, listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f), 0.5f..2f) { player.changeSpeed(it) }
                        }
                    }
                    @Composable fun tool(icon: ImageVector, text: String, click: () -> Unit) =
                        TextButton(click, Modifier.weight(1f)) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(icon, null, Modifier.size(22.dp), tint = ink)
                                Text(text, color = ink, maxLines = 1, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    tool(Glyphs.Rows, stringResource(if (list) R.string.queue_hide else R.string.queue)) { list = !list }
                    tool(Glyphs.Gauge, "${player.speed}x") { speeds = true }
                    tool(Glyphs.Moon, if (player.sleepMinutes == 0) stringResource(R.string.sleep) else "${player.sleepMinutes}m") { player.nextSleep() }
                }
            }
        }
    }
}
