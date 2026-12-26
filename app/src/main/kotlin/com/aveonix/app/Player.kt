package com.aveonix.app

import android.content.*
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.*
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.toPath
import com.aveonix.app.data.Preferences
import com.aveonix.app.data.ThemeMode
import com.aveonix.app.ui.icons.Glyphs
import androidx.core.content.ContextCompat
import com.aveonix.core.FileEntry
import com.aveonix.core.StallWatch
import android.os.SystemClock
import kotlin.concurrent.thread

/** One player for the whole app, so music outlives the screen. */
class Player private constructor(private val context: Context) {
    var queue by mutableStateOf(emptyList<FileEntry>())
        private set
    var index by mutableIntStateOf(0)
        private set
    var playing by mutableStateOf(false)
        private set
    private val settings = context.getSharedPreferences("audio", Context.MODE_PRIVATE)
    val library = AudioLibrary(context)
    var speed by mutableFloatStateOf(settings.getFloat("speed", 1f))
        private set
    var sleepMinutes by mutableIntStateOf(0)
        private set
    var title by mutableStateOf("")
        private set
    var artist by mutableStateOf("")
        private set
    var art by mutableStateOf<Bitmap?>(null)
        private set
    var shuffled by mutableStateOf(false)
        private set
    var repeat by mutableIntStateOf(settings.getInt("repeat", 1)) // 0 off, 1 all, 2 one
        private set
    var openRequest by mutableStateOf(false)
    var direction = 1
        private set
    private var original = emptyList<FileEntry>()
    val current get() = queue.getOrNull(index)

    private var media: MediaPlayer? = null
    private var ready = false
    /** Loaded and not playing. A song still loading is not paused. */
    val paused get() = ready && !playing
    private var failures = 0
    private val main = Handler(Looper.getMainLooper())

    // Self-healing: what the person wants, where the song was, and how often it was rebuilt.
    private var wanted = true
    private var repairs = 0
    private var lastGood = 0
    private var loadedAt = 0L
    private val stall = StallWatch(8_000)
    private val watch = object : Runnable {
        override fun run() {
            val m = media ?: return
            val now = SystemClock.uptimeMillis()
            if (!ready) {
                if (now - loadedAt > 15_000) return heal()
            } else {
                val at = runCatching { m.currentPosition }.getOrDefault(lastGood)
                if (playing && pending < 0 && at > 0) lastGood = at
                if (stall.stalled(at, playing, now)) return heal()
            }
            main.postDelayed(this, 1_000)
        }
    }

    /** Rebuilds the player at the same spot; a file that still fails is skipped. */
    private fun heal() {
        if (repairs < 2) {
            repairs++
            startAt = maxOf(startAt, lastGood)
            load()
        } else if (++failures < queue.size) skip(1) else stop()
    }

    private fun fresh() {
        wanted = true
        repairs = 0
        lastGood = 0
        load()
    }
    private val sleep = Runnable { sleepMinutes = 0; pause() }
    private val audio = context.getSystemService(AudioManager::class.java)
    val sessionId = audio.generateAudioSessionId()
    val sound by lazy { Sound(context, sessionId) }
    private val attributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build()
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(attributes)
        .setOnAudioFocusChangeListener { if (it < 0) pause() }
        .build()
    val session = MediaSession(context, "Aveonix").apply {
        setSessionActivity(PlaybackService.openPlayer(context))
        setCallback(object : MediaSession.Callback() {
            override fun onPlay() = start()
            override fun onPause() = pause()
            override fun onSkipToNext() = skip(1)
            override fun onSkipToPrevious() = skip(-1)
            override fun onSeekTo(pos: Long) = seek(pos.toInt())
            override fun onStop() = stop()
            override fun onCustomAction(action: String, extras: android.os.Bundle?) =
                if (action == "shuffle") toggleShuffle() else nextRepeat()
        })
    }

    init {
        // Unplugged headphones must not send music to the speaker.
        ContextCompat.registerReceiver(context, object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) = pause()
        }, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY), ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    private var pending = -1
    val position get() = if (!ready) 0 else if (pending >= 0) pending else media?.currentPosition ?: 0
    val duration get() = if (ready) media?.duration ?: 0 else 0

    private var startAt = 0

    fun play(list: List<FileEntry>, at: Int, from: Int = 0) {
        // The song is already on: keep it going, take the new list and show the player.
        if (from == 0 && media != null && list.getOrNull(at)?.path == current?.path) {
            queue = list
            original = list
            shuffled = false
            index = at
            openRequest = true
            if (paused) start() else publish()
            return
        }
        startAt = from
        queue = list
        original = list
        shuffled = false
        index = at
        failures = 0
        openRequest = true
        fresh()
    }

    fun jump(at: Int) {
        direction = if (at >= index) 1 else -1
        index = at
        fresh()
    }

    fun playNext(songs: List<FileEntry>) {
        val now = current ?: return play(songs, 0)
        val rest = songs - now
        queue = (queue - rest.toSet()).toMutableList().also { it.addAll(it.indexOf(now) + 1, rest) }
        original = original + (rest - original.toSet())
        index = queue.indexOf(now)
    }

    fun toggleShuffle() {
        val song = current ?: return
        shuffled = !shuffled
        queue = if (shuffled) listOf(song) + (original - song).shuffled() else original
        index = queue.indexOf(song)
        publish()
    }

    fun nextRepeat() {
        repeat = (repeat + 1) % 3
        settings.edit().putInt("repeat", repeat).apply()
        publish()
    }

    fun seekBy(ms: Int) = seek((position + ms).coerceIn(0, duration))

    private fun load() {
        release()
        val entry = current ?: return
        title = entry.name.substringBeforeLast('.')
        artist = ""
        art = null
        readTags(entry.path)
        val next = MediaPlayer()
        media = next
        next.setAudioAttributes(attributes)
        next.audioSessionId = sessionId
        sound.apply()
        next.setOnPreparedListener {
            ready = true
            failures = 0
            library.played(entry.path)
            if (startAt > 0) seek(startAt)
            startAt = 0
            if (wanted) start() else publish()
        }
        next.setOnSeekCompleteListener { pending = -1; publish() }
        next.setOnCompletionListener {
            when {
                repeat == 2 -> { seek(0); start() }
                repeat == 0 && index == queue.lastIndex -> { seek(0); pause() }
                else -> skip(1)
            }
        }
        next.setOnErrorListener { _, _, _ ->
            heal()
            true
        }
        runCatching {
            next.setDataSource(entry.path)
            next.prepareAsync()
        }.onFailure { main.post { if (media === next) heal() } }
        loadedAt = SystemClock.uptimeMillis()
        main.postDelayed(watch, 1_000)
    }

    private fun readTags(path: String) = thread {
        val tags = MediaMetadataRetriever()
        runCatching {
            tags.setDataSource(path)
            val name = tags.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
            val by = tags.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
            var picture = tags.embeddedPicture?.let {
                val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(it, 0, it.size, o)
                o.inSampleSize = maxOf(1, maxOf(o.outWidth, o.outHeight) / 720)
                o.inJustDecodeBounds = false
                BitmapFactory.decodeByteArray(it, 0, it.size, o)
            }
            // No art inside the file: ask Android, which also looks for folder covers.
            if (picture == null && android.os.Build.VERSION.SDK_INT >= 29) {
                picture = runCatching {
                    android.media.ThumbnailUtils.createAudioThumbnail(java.io.File(path), android.util.Size(720, 720), null)
                }.getOrNull()
            }
            main.post {
                if (current?.path == path) {
                    if (!name.isNullOrBlank()) title = name
                    artist = by.orEmpty()
                    art = picture
                    publish()
                }
            }
        }
        tags.release()
    }

    private fun start() {
        wanted = true
        val m = media ?: return
        if (!ready || audio.requestAudioFocus(focus) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) return
        runCatching { m.playbackParams = m.playbackParams.setSpeed(speed) }
        m.start()
        playing = true
        publish()
    }

    fun pause() {
        wanted = false
        if (ready) runCatching { media?.pause() }
        playing = false
        publish()
    }

    fun toggle() = if (playing) pause() else start()

    /** Takes deleted files out of the queue; the next song carries on if the current one went. */
    fun drop(gone: (String) -> Boolean) {
        val song = current ?: return
        val left = queue.filterNot { gone(it.path) }
        if (left.size == queue.size) return
        original = original.filterNot { gone(it.path) }
        if (left.isEmpty()) return stop()
        val next = queue.drop(index).firstOrNull { !gone(it.path) } ?: left.first()
        queue = left
        index = left.indexOf(next)
        if (next != song) { startAt = 0; fresh() } else publish()
    }

    fun skip(step: Int) {
        if (queue.isEmpty()) return
        direction = step
        index = (index + step).mod(queue.size)
        fresh()
    }

    fun seek(to: Int) {
        if (ready) {
            pending = to
            media?.seekTo(to)
        }
        publish()
    }

    fun changeSpeed(value: Float) {
        speed = value.coerceIn(0.5f, 2f)
        settings.edit().putFloat("speed", speed).apply()
        if (playing) start()
    }

    /** The theme changed, so the drawn cover on the media card is redrawn. */
    fun restyle() = publish()

    fun nextSleep() {
        sleepMinutes = when (sleepMinutes) { 0 -> 15; 15 -> 30; 30 -> 60; else -> 0 }
        main.removeCallbacks(sleep)
        if (sleepMinutes > 0) main.postDelayed(sleep, sleepMinutes * 60_000L)
    }

    /** Feeds Android's media card: lock screen, quick settings, headsets. */
    private fun publish() {
        if (current == null || !ready) return
        session.setMetadata(
            MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, title)
                .putString(MediaMetadata.METADATA_KEY_ARTIST, artist)
                .putLong(MediaMetadata.METADATA_KEY_DURATION, duration.toLong())
                .putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, art ?: blank())
                .build(),
        )
        session.setPlaybackState(
            PlaybackState.Builder()
                .setActions(
                    PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE or
                        PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS or
                        PlaybackState.ACTION_SEEK_TO or PlaybackState.ACTION_STOP,
                )
                .addCustomAction("shuffle", "Shuffle", if (shuffled) R.drawable.ic_shuffle_on else R.drawable.ic_shuffle)
                .addCustomAction("repeat", "Repeat", repeatIcon)
                .setState(if (playing) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED, position.toLong(), if (playing) speed else 0f)
                .build(),
        )
        session.isActive = true
        PlaybackService.show(context, this)
    }

    val repeatIcon get() = when (repeat) { 0 -> R.drawable.ic_repeat_off; 1 -> R.drawable.ic_repeat; else -> R.drawable.ic_repeat_one }

    private var cover: Pair<ThemeMode, Bitmap>? = null

    /** A drawn cover in the theme's colours, using the same headphones as the app. */
    fun blank(): Bitmap {
        val mode = Preferences(context).themeMode
        cover?.let { if (it.first == mode) return it.second }
        val (back, ink) = when (mode) {
            ThemeMode.LIGHT -> 0xFFE8EAF0 to 0xFF1667D9
            ThemeMode.DARK -> 0xFF2B2D39 to 0xFF6EA8FF
            ThemeMode.BLACK -> 0xFF1C1C20 to 0xFF6EA8FF
        }
        val bitmap = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        canvas.drawColor(back.toInt())
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            style = android.graphics.Paint.Style.STROKE
            color = ink.toInt()
            strokeWidth = 2f
            strokeCap = android.graphics.Paint.Cap.ROUND
            strokeJoin = android.graphics.Paint.Join.ROUND
        }
        canvas.translate(128f, 128f)
        canvas.scale(256f / 24f, 256f / 24f)
        canvas.drawPath(addPathNodes(Glyphs.HEADPHONES).toPath().asAndroidPath(), paint)
        cover = mode to bitmap
        return bitmap
    }

    private fun release() {
        main.removeCallbacks(watch)
        ready = false
        pending = -1
        playing = false
        media?.release()
        media = null
    }

    fun stop() {
        release()
        main.removeCallbacks(sleep)
        sleepMinutes = 0
        audio.abandonAudioFocusRequest(focus)
        queue = emptyList()
        session.isActive = false
        PlaybackService.close(context)
    }

    companion object {
        private var instance: Player? = null
        fun get(context: Context) = instance ?: Player(context.applicationContext).also { instance = it }
    }
}
