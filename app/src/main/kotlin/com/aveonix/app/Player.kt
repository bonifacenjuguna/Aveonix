package com.aveonix.app

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import androidx.compose.runtime.*
import com.aveonix.core.FileEntry

/** Plays a queue while you move around the app. */
class Player(context: Context) {
    var queue by mutableStateOf(emptyList<FileEntry>())
        private set
    var index by mutableIntStateOf(0)
        private set
    var playing by mutableStateOf(false)
        private set
    var speed by mutableFloatStateOf(1f)
        private set
    val current get() = queue.getOrNull(index)

    private var media: MediaPlayer? = null
    private var ready = false
    private var failures = 0
    private val audio = context.getSystemService(AudioManager::class.java)
    private val attributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build()
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(attributes)
        .setOnAudioFocusChangeListener { if (it < 0) pause() }
        .build()

    val position get() = if (ready) media?.currentPosition ?: 0 else 0
    val duration get() = if (ready) media?.duration ?: 0 else 0

    fun play(list: List<FileEntry>, at: Int) {
        queue = list
        index = at
        failures = 0
        load()
    }

    private fun load() {
        release()
        val entry = current ?: return
        val next = MediaPlayer()
        media = next
        next.setAudioAttributes(attributes)
        next.setOnPreparedListener {
            ready = true
            failures = 0
            start()
        }
        next.setOnCompletionListener { skip(1) }
        // Skip a broken file, but give up once the whole queue has failed.
        next.setOnErrorListener { _, _, _ ->
            if (++failures < queue.size) skip(1) else stop()
            true
        }
        runCatching {
            next.setDataSource(entry.path)
            next.prepareAsync()
        }.onFailure { stop() }
    }

    private fun start() {
        val m = media ?: return
        if (!ready || audio.requestAudioFocus(focus) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) return
        runCatching { m.playbackParams = m.playbackParams.setSpeed(speed) }
        m.start()
        playing = true
    }

    private fun pause() {
        if (ready) media?.pause()
        playing = false
    }

    fun toggle() = if (playing) pause() else start()

    fun skip(step: Int) {
        if (queue.isEmpty()) return
        index = (index + step).mod(queue.size)
        load()
    }

    fun seek(to: Int) {
        if (ready) media?.seekTo(to)
    }

    fun nextSpeed() {
        speed = when (speed) { 1f -> 1.25f; 1.25f -> 1.5f; 1.5f -> 0.75f; else -> 1f }
        if (playing) start()
    }

    private fun release() {
        ready = false
        playing = false
        media?.release()
        media = null
    }

    fun stop() {
        release()
        audio.abandonAudioFocusRequest(focus)
        queue = emptyList()
    }
}
