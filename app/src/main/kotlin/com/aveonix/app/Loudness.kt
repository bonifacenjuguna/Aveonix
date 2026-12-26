package com.aveonix.app

import android.media.AudioManager
import kotlin.math.roundToInt

/** Full phone volume is 100%. Above that the sound booster adds up to 8 dB, shown as 200%. */
class Loudness(private val audio: AudioManager, private val sound: Sound) {
    private val top = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)

    /** Phones without a booster stop at 100%. */
    val most = if (sound.hasBoost) 200f else 100f

    fun now(): Float {
        val step = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
        return if (step >= top && sound.hasBoost) 100f + sound.boost * 100f / MOST_BOOST else step * 100f / top
    }

    fun set(percent: Float) {
        val wanted = percent.coerceIn(0f, most)
        audio.setStreamVolume(AudioManager.STREAM_MUSIC, (wanted.coerceAtMost(100f) / 100f * top).roundToInt(), 0)
        if (sound.hasBoost) sound.boostTo(((wanted - 100f).coerceAtLeast(0f) * MOST_BOOST / 100f).roundToInt(), keep = false)
    }
}
