package com.aveonix.app.ui.screens

import kotlin.math.*

internal data class Fx(
    val volume: Float = 1f, val fadeIn: Float = 0f, val fadeOut: Float = 0f, val speed: Float = 1f,
    val bass: Float = 0f, val treble: Float = 0f, val echo: Float = 0f,
    val karaoke: Boolean = false, val spin: Boolean = false, val mono: Boolean = false,
    val reverse: Boolean = false, val normalize: Boolean = false,
)

/** Applies the effects one stereo frame at a time, so long songs need little memory. */
internal class Rack(private val fx: Fx, private val rate: Int, private val channels: Int, private val total: Long, peak: Float) {
    private val low = FloatArray(2)
    private val soft = FloatArray(2)
    private var middle = 0f
    private val delay = Array(2) { FloatArray(rate / 4) }
    private var n = 0L
    private val level = fx.volume * if (fx.normalize && peak > 0.01f) 0.95f / peak else 1f
    private val bass = 10f.pow(fx.bass / 20) - 1
    private val treble = 10f.pow(fx.treble / 20) - 1
    private fun step(hz: Float) = 1 - exp(-2 * PI.toFloat() * hz / rate)
    private val lowStep = step(250f)
    private val highStep = step(4000f)

    fun run(frame: FloatArray) {
        if (channels == 2 && fx.karaoke) {
            // Voices usually sit in the centre. Cancel it, but keep the bass.
            val side = (frame[0] - frame[1]) / 2
            middle += step(180f) * ((frame[0] + frame[1]) / 2 - middle)
            frame[0] = middle + side
            frame[1] = middle - side
        }
        if (channels == 2 && fx.mono) {
            frame[0] = (frame[0] + frame[1]) / 2
            frame[1] = frame[0]
        }
        val t = n.toFloat() / rate
        val left = (total - n).toFloat() / rate
        var gain = level
        if (fx.fadeIn > 0) gain *= (t / fx.fadeIn).coerceIn(0f, 1f)
        if (fx.fadeOut > 0) gain *= (left / fx.fadeOut).coerceIn(0f, 1f)
        val angle = (sin(2 * PI.toFloat() * t / 8) + 1) * PI.toFloat() / 4
        for (c in 0 until channels) {
            var x = frame[c]
            low[c] += lowStep * (x - low[c])
            soft[c] += highStep * (x - soft[c])
            x += bass * low[c] + treble * (x - soft[c])
            if (fx.echo > 0) {
                val slot = (n % delay[c].size).toInt()
                val past = delay[c][slot]
                delay[c][slot] = x + past * 0.45f
                x += past * fx.echo
            }
            if (fx.spin && channels == 2) x *= 1.2f * if (c == 0) cos(angle) else sin(angle)
            x *= gain
            // Rounds off peaks instead of clipping them.
            if (abs(x) > 0.9f) x = sign(x) * (0.9f + 0.1f * tanh((abs(x) - 0.9f) / 0.1f))
            frame[c] = x
        }
        n++
    }
}
