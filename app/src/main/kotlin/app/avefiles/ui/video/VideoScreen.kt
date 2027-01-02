package app.avefiles.ui.video

import app.avefiles.data.Options
import app.avefiles.Loudness

import androidx.compose.runtime.saveable.rememberSaveable
import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.graphics.SurfaceTexture
import android.graphics.drawable.Icon
import android.media.AudioManager
import android.os.Build
import android.provider.Settings
import android.util.Rational
import android.view.TextureView
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.util.Consumer
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.avefiles.AveFilesViewModel
import app.avefiles.Frame
import app.avefiles.PlayerActivity
import app.avefiles.R
import app.avefiles.VideoSession
import app.avefiles.ui.actions.LevelPill
import app.avefiles.ui.theme.LocalReducedMotion
import app.avefiles.ui.theme.Motion
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

enum class Panel { NONE, SUBTITLES, AUDIO, SPEED, DISPLAY, QUEUE, SOUND, MORE }

private const val PIP_ACTION = "app.avefiles.VIDEO"

/** Full screen, floating window and Picture-in-Picture, all drawing on the same surface. */
@Composable
fun VideoScreen(model: AveFilesViewModel) {
    val video = model.video
    val entry = video.current ?: return
    val context = LocalContext.current
    val activity = LocalActivity.current as? ComponentActivity
    val view = LocalView.current
    val reduced = LocalReducedMotion.current
    val pip = rememberPictureInPicture(activity)
    val full = !video.floating && !pip

    var controls by remember { mutableStateOf(true) }
    var panel by remember { mutableStateOf(Panel.NONE) }
    var locked by remember { mutableStateOf(false) }
    var touched by remember { mutableIntStateOf(0) }
    var orientation by rememberSaveable { mutableIntStateOf(2) } // 1 landscape, 2 portrait (the start)
    var texture by remember { mutableStateOf<TextureView?>(null) }
    // Where the picture is on screen, so the shrink into Picture-in-Picture starts from it.
    var pictureAt by remember { mutableStateOf<android.graphics.Rect?>(null) }

    LaunchedEffect(entry.path) {
        while (true) {
            video.tick()
            delay(200)
        }
    }
    LaunchedEffect(model.revision) { video.dropMissing() }
    LaunchedEffect(controls, touched, video.playing, panel, locked) {
        if (controls && video.playing && panel == Panel.NONE) {
            delay(Options.controlsMillis.toLong())
            controls = false
        }
    }
    // The full player counts down with its own card; the small windows just move on.
    LaunchedEffect(video.ended, full, entry.path) {
        if (!full && video.ended && video.autoNext && video.index < video.queue.lastIndex) {
            delay(5000)
            video.skip(1)
        }
    }
    // Leaving the app pauses; Picture-in-Picture does not count as leaving.
    // A player handing its video on to the app's window must not pause it on the way out.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { if ((activity as? PlayerActivity)?.handedOver != true) video.pause() }

    LaunchedEffect(full, orientation, pip, locked) {
        if (pip) return@LaunchedEffect
        activity?.requestedOrientation = when {
            // Locking holds the screen the way it is, until it is unlocked.
            locked -> ActivityInfo.SCREEN_ORIENTATION_LOCKED
            !full -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            orientation == 1 -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            else -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
        }
        // Coming back from the small window can leave the old layout size behind.
        view.post { view.rootView.requestLayout() }
    }

    // System bars come and go with the controls.
    val dark = MaterialTheme.colorScheme.background.red < 0.5f
    SideEffect {
        val window = activity?.window ?: return@SideEffect
        val bars = WindowCompat.getInsetsController(window, view)
        bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (full && !controls && panel == Panel.NONE) bars.hide(WindowInsetsCompat.Type.systemBars())
        else bars.show(WindowInsetsCompat.Type.systemBars())
        bars.isAppearanceLightStatusBars = !full && !dark
        bars.isAppearanceLightNavigationBars = !full && !dark
    }
    val darkNow by rememberUpdatedState(dark)
    DisposableEffect(Unit) {
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            activity?.window?.let { window ->
                val bars = WindowCompat.getInsetsController(window, view)
                bars.show(WindowInsetsCompat.Type.systemBars())
                bars.isAppearanceLightStatusBars = !darkNow
                bars.isAppearanceLightNavigationBars = !darkNow
                window.attributes = window.attributes.also { it.screenBrightness = -1f }
            }
        }
    }

    BackHandler(enabled = full) {
        when {
            panel != Panel.NONE -> panel = Panel.NONE
            locked -> controls = true
            video.miniWindow -> video.floating = true
            else -> video.close()
        }
    }

    // Volume and brightness share one pill.
    val audio = remember { context.getSystemService(AudioManager::class.java) }
    val loud = remember { Loudness(audio, model.player.sound) }
    var volume by remember { mutableFloatStateOf(0f) }
    var light by remember { mutableFloatStateOf(0f) }
    var bar by remember { mutableIntStateOf(0) } // 1 volume, 2 brightness
    var lamp by remember { mutableStateOf(false) } // What the pill shows, kept while it fades out.
    var barTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(barTick) { delay(900); bar = 0 }
    var jump by remember { mutableIntStateOf(0) }
    LaunchedEffect(jump) { delay(800); jump = 0 }
    var swipe by remember { mutableFloatStateOf(0f) }
    var holding by remember { mutableStateOf(false) }

    val opening = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(Unit) { opening.animateTo(1f, Motion.smooth()) }
    val moving by animateFloatAsState(
        if (video.floating && !pip) 1f else 0f,
        if (reduced) Motion.fade() else Motion.smooth(), label = "shrink",
    )
    // Android's small window is filled at once, with no shrink left over inside it.
    val shrink = if (pip) 0f else moving

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val screenW = constraints.maxWidth.toFloat()
        val screenH = constraints.maxHeight.toFloat()
        val turned = video.turn % 180 != 0
        val shape = if (turned) video.height.toFloat() / video.width else video.width.toFloat() / video.height
        var smallW = screenW * video.floatScale
        var smallH = smallW / shape
        if (smallH > screenH * 0.45f) {
            smallH = screenH * 0.45f
            smallW = smallH * shape
        }
        val edge = with(density) { 10.dp.toPx() }
        // The floating window stays clear of the status bar, navigation bar and camera cutout.
        val insets = WindowInsets.safeDrawing
        val direction = androidx.compose.ui.platform.LocalLayoutDirection.current
        val insetLeft = insets.getLeft(density, direction)
        val insetTop = insets.getTop(density)
        val roomX = (screenW - smallW - edge * 2 - insetLeft - insets.getRight(density, direction)).coerceAtLeast(0f)
        val roomY = (screenH - smallH - edge * 2 - insetTop - insets.getBottom(density)).coerceAtLeast(0f)
        val boxW = screenW + (smallW - screenW) * shrink
        val boxH = screenH + (smallH - screenH) * shrink
        val x = (insetLeft + edge + roomX * video.floatX) * shrink
        val y = (insetTop + edge + roomY * video.floatY) * shrink

        Box(
            Modifier
                .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
                .size(with(density) { boxW.toDp() }, with(density) { boxH.toDp() })
                .graphicsLayer {
                    val s = 0.85f + 0.15f * opening.value
                    scaleX = s
                    scaleY = s
                    alpha = opening.value.coerceIn(0f, 1f)
                }
                .clip(RoundedCornerShape((18 * shrink).coerceAtLeast(0f).dp))
                .background(Color.Black),
            contentAlignment = Alignment.Center,
        ) {
            // Size the picture for the chosen frame, then turn, zoom and move it.
            val availableW = if (turned) boxH else boxW
            val availableH = if (turned) boxW else boxH
            val source = video.width.toFloat() / video.height
            val frame = if (full) video.frame else Frame.FIT
            val ratio = when (frame) { Frame.WIDE -> 16f / 9f; Frame.CLASSIC -> 4f / 3f; else -> source }
            val fitW = minOf(availableW, availableH * ratio)
            val (pictureW, pictureH) = when (frame) {
                Frame.STRETCH -> availableW to availableH
                Frame.FILL -> maxOf(availableW, availableH * ratio).let { it to it / ratio }
                Frame.ORIGINAL -> video.width.toFloat() to video.height.toFloat()
                else -> fitW to fitW / ratio
            }
            AndroidView(
                factory = { c ->
                    TextureView(c).also { t ->
                        t.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                            override fun onSurfaceTextureAvailable(s: SurfaceTexture, w: Int, h: Int) = video.show(t, s)
                            override fun onSurfaceTextureSizeChanged(s: SurfaceTexture, w: Int, h: Int) = Unit
                            override fun onSurfaceTextureUpdated(s: SurfaceTexture) = Unit
                            override fun onSurfaceTextureDestroyed(s: SurfaceTexture): Boolean = video.hide(t, s)
                        }
                        texture = t
                    }
                },
                update = { it.keepScreenOn = video.playing },
                modifier = Modifier
                    .requiredSize(with(density) { pictureW.toDp() }, with(density) { pictureH.toDp() })
                    .onGloballyPositioned {
                        val b = it.boundsInWindow()
                        pictureAt = android.graphics.Rect(b.left.roundToInt(), b.top.roundToInt(), b.right.roundToInt(), b.bottom.roundToInt())
                    }
                    .graphicsLayer {
                        rotationZ = video.turn.toFloat()
                        val z = if (full) video.zoom else 1f
                        scaleX = z
                        scaleY = z
                        if (full) {
                            translationX = video.panX * size.width
                            translationY = video.panY * size.height
                        }
                    },
            )

            val words = video.subtitle
            if (words.isNotEmpty()) Text(
                words,
                Modifier.align(androidx.compose.ui.BiasAlignment(video.textX, 1f - 2f * video.textUp))
                    .padding(horizontal = 16.dp, vertical = if (full && controls) 150.dp else if (full) 32.dp else 4.dp)
                    .background(when (video.textBack) { 1 -> Color.Black.copy(alpha = 0.6f); 2 -> Color.White.copy(alpha = 0.85f); else -> Color.Transparent }, RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                color = if (video.textBack == 2) Color.Black else Color.White, textAlign = TextAlign.Center,
                fontSize = if (full) video.textSize.sp else 10.sp,
                lineHeight = if (full) (video.textSize * 1.3f).sp else 13.sp,
                style = MaterialTheme.typography.bodyLarge.copy(
                    shadow = if (video.textBack == 2) null else androidx.compose.ui.graphics.Shadow(Color.Black, blurRadius = 8f),
                ),
            )

            if (video.failed) Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stringResource(R.string.video_failed), color = Color.White, textAlign = TextAlign.Center)
            } else if (!video.ready) CircularProgressIndicator(color = Color.White)

            if (full) {
                Box(
                    Modifier.fillMaxSize().videoGestures(
                        VideoTouch(
                            tap = {
                                if (panel != Panel.NONE) { panel = Panel.NONE } else { controls = !controls }
                            },
                            doubleTap = { zone ->
                                if (!locked) when (zone) {
                                    Zone.MIDDLE -> { if (video.zoom > 1f) video.resetPosition() else { video.zoom = 2f } }
                                    else -> {
                                        val step = if (zone == Zone.RIGHT) Options.jumpSeconds else -Options.jumpSeconds
                                        video.seekBy(step * 1000)
                                        jump = if (jump * step > 0) jump + step else step
                                    }
                                }
                            },
                            hold = { on ->
                                holding = on && !locked && video.playing
                                video.boost(holding)
                            },
                            scrub = { part -> if (!locked && video.queue.size > 1) swipe = part },
                            scrubEnd = {
                                if (abs(swipe) > 0.18f) video.skip(if (swipe < 0) 1 else -1)
                                swipe = 0f
                            },
                            vertical = { change, left ->
                                if (!locked && Options.videoSwipes) {
                                    jump = 0
                                    if (left) {
                                        val window = activity?.window
                                        if (window != null) {
                                            if (bar != 2) light = window.attributes.screenBrightness.takeIf { it >= 0 }
                                                ?: (Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128) / 255f)
                                            light = (light + change * 1.3f).coerceIn(0.01f, 1f)
                                            window.attributes = window.attributes.also { it.screenBrightness = light }
                                            bar = 2
                                            lamp = true
                                        }
                                    } else {
                                        if (bar != 1) volume = loud.now()
                                        volume = (volume + change * 240f).coerceIn(0f, loud.most)
                                        loud.set(volume)
                                        bar = 1
                                        lamp = false
                                    }
                                    barTick++
                                }
                            },
                            pinch = { z, pan ->
                                if (!locked) {
                                    video.zoom = (video.zoom * z).coerceIn(0.5f, 4f)
                                    if (abs(video.zoom - 1f) < 0.04f && z != 1f) video.zoom = 1f
                                    video.panX = (video.panX + pan.x / screenW).coerceIn(-1f, 1f)
                                    video.panY = (video.panY + pan.y / screenH).coerceIn(-1f, 1f)
                                }
                            },
                        ),
                    ),
                )

                LevelPill(bar != 0, if (lamp) light * 100f else volume, loud.most, lamp, Modifier.align(Alignment.Center))
                if (jump != 0) Badge(
                    app.avefiles.Words.of(app.avefiles.R.string.z_unit_seconds, if (jump > 0) "+$jump" else "$jump"),
                    Modifier.align(if (jump > 0) Alignment.CenterEnd else Alignment.CenterStart).padding(32.dp),
                )
                if (abs(swipe) > 0.18f) Badge(
                    if (swipe < 0) stringResource(R.string.s_159_next_video) else stringResource(R.string.s_160_previous_video),
                    Modifier.align(if (swipe < 0) Alignment.CenterEnd else Alignment.CenterStart).padding(32.dp),
                )
                // Same spot and size as the double tap card.
                if (holding) Badge(app.avefiles.ui.screens.shortNumber(Options.holdSpeed) + "x", Modifier.align(Alignment.CenterEnd).padding(32.dp))
                if (video.zoom != 1f && controls && !locked) TextButton(
                    { video.resetPosition() },
                    Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 64.dp),
                ) { Text("${app.avefiles.Words.percent((video.zoom * 100).roundToInt())}  ${stringResource(R.string.reset)}", color = Color.White) }

                VideoControls(
                    model, visible = controls && panel == Panel.NONE && bar == 0, locked = locked, orientation = orientation,
                    onLock = { locked = it; controls = true },
                    onRotate = { orientation = if (orientation == 1) 2 else 1; touched++ },
                    onPanel = { panel = it; controls = true },
                    onTouch = { touched++ },
                    onPip = {
                        // Enter first: moving the app back would otherwise take this screen with it.
                        // Switched off in the phone's settings: use the in-app window instead.
                        if (enterPictureInPicture(activity, video, pictureAt)) PlayerActivity.leaveBehind()
                        else video.floating = true
                    },
                )
                VideoPanel(model, panel, texture) { panel = Panel.NONE }
            } else if (!pip) {
                FloatingControls(
                    video,
                    Modifier.fillMaxSize().pointerInput(roomX, roomY) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            video.floatScale = (video.floatScale * zoom).coerceIn(0.5f, 0.95f)
                            if (roomX > 0) video.floatX = (video.floatX + pan.x / roomX).coerceIn(0f, 1f)
                            if (roomY > 0) video.floatY = (video.floatY + pan.y / roomY).coerceIn(0f, 1f)
                        }
                    },
                )
            }
        }
    }

    // The in-app window goes outside too. Not under a full page, which would be shrunk in its place.
    val covered = model.lock.locked || model.audioEdit != null ||
        model.video.floating && (model.document != null || model.preview != null || model.archive != null || model.zipping != null)
    if (video.miniWindow && !covered) PictureInPictureSetup(activity, video, pictureAt.takeUnless { pip })
}

@Composable
private fun Badge(text: String, modifier: Modifier) = Text(
    text,
    modifier.background(Color.Black.copy(alpha = 0.32f), RoundedCornerShape(50)).padding(horizontal = 12.dp, vertical = 5.dp),
    color = Color.White,
    style = MaterialTheme.typography.labelLarge.copy(shadow = androidx.compose.ui.graphics.Shadow(Color.Black, blurRadius = 6f)),
)

@Composable
internal fun rememberPictureInPicture(activity: ComponentActivity?): Boolean {
    var on by remember { mutableStateOf(activity?.isInPictureInPictureMode == true) }
    DisposableEffect(activity) {
        val listener = Consumer<androidx.core.app.PictureInPictureModeChangedInfo> { on = it.isInPictureInPictureMode }
        activity?.addOnPictureInPictureModeChangedListener(listener)
        onDispose { activity?.removeOnPictureInPictureModeChangedListener(listener) }
    }
    return on
}

private fun canPictureInPicture(context: Context) =
    context.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)

private fun pictureParams(context: Context, video: VideoSession, from: android.graphics.Rect?): PictureInPictureParams {
    fun action(code: Int, icon: Int, label: Int) = RemoteAction(
        Icon.createWithResource(context, icon), context.getString(label), context.getString(label),
        PendingIntent.getBroadcast(
            context, code, Intent(PIP_ACTION).setPackage(context.packageName).putExtra("code", code),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        ),
    )
    // Android refuses windows narrower or wider than about 2.39 to 1.
    val shape = video.width.toFloat() / video.height
    val ratio = (if (video.turn % 180 != 0) 1 / shape else shape).coerceIn(0.42f, 2.38f)
    val builder = PictureInPictureParams.Builder()
        .setAspectRatio(Rational((ratio * 1000).toInt(), 1000))
        .setActions(
            listOf(
                action(1, android.R.drawable.ic_media_rew, R.string.back_ten),
                action(2, if (video.playing) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play, if (video.playing) R.string.pause else R.string.play),
                action(3, android.R.drawable.ic_media_ff, R.string.forward_ten),
            ),
        )
    if (from != null && !from.isEmpty) builder.setSourceRectHint(from)
    if (Build.VERSION.SDK_INT >= 31) builder.setAutoEnterEnabled(video.playing)
    return builder.build()
}

private fun enterPictureInPicture(activity: ComponentActivity?, video: VideoSession, from: android.graphics.Rect?): Boolean {
    if (activity == null || !canPictureInPicture(activity)) return false
    val entered = runCatching { activity.enterPictureInPictureMode(pictureParams(activity, video, from)) }.getOrDefault(false)
    // The flag is about the full-screen player only.
    if (entered && activity is PlayerActivity) PlayerActivity.enteredPictureInPicture()
    return entered
}

@Composable
private fun PictureInPictureSetup(activity: ComponentActivity?, video: VideoSession, from: android.graphics.Rect?) {
    val latest by rememberUpdatedState(from)
    if (activity == null || !canPictureInPicture(activity)) return
    LaunchedEffect(video.playing, video.width, video.height, video.turn, from) {
        runCatching { activity.setPictureInPictureParams(pictureParams(activity, video, from)) }
    }
    DisposableEffect(activity) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                when (intent.getIntExtra("code", 0)) {
                    1 -> video.seekBy(-10_000)
                    2 -> video.toggle()
                    3 -> video.seekBy(10_000)
                }
            }
        }
        ContextCompat.registerReceiver(activity, receiver, IntentFilter(PIP_ACTION), ContextCompat.RECEIVER_NOT_EXPORTED)
        // Before Android 12 the app has to ask for the small window itself when Home is pressed.
        val leaving = Runnable { if (Build.VERSION.SDK_INT < 31 && video.playing) enterPictureInPicture(activity, video, latest) }
        activity.addOnUserLeaveHintListener(leaving)
        onDispose {
            activity.unregisterReceiver(receiver)
            activity.removeOnUserLeaveHintListener(leaving)
            if (Build.VERSION.SDK_INT >= 31) runCatching {
                activity.setPictureInPictureParams(PictureInPictureParams.Builder().setAutoEnterEnabled(false).build())
            }
        }
    }
}
