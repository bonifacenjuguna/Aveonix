package com.aveonix.app

import android.content.Context
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit

/** The top of extra volume, +8 dB. Held well below the point where the booster gets harsh. */
const val MOST_BOOST = 800
private const val SOFT_BASS = 150

/** Equalizer, bass and extra volume on the player's own audio session. Some phones lack some of them. */
class Sound(context: Context, session: Int) {
    private val prefs = context.getSharedPreferences("audio", Context.MODE_PRIVATE)
    private val equalizer = runCatching { Equalizer(0, session) }.getOrNull()
    private val bassBoost = runCatching { BassBoost(0, session) }.getOrNull()
    private val loudness = runCatching { LoudnessEnhancer(session) }.getOrNull()

    private val count = equalizer?.let { runCatching { it.numberOfBands.toInt() }.getOrNull() } ?: 0
    val frequencies = List(count) { equalizer!!.getCenterFreq(it.toShort()) / 1000 }
    val lowest = equalizer?.bandLevelRange?.get(0)?.toInt() ?: -1500
    val highest = equalizer?.bandLevelRange?.get(1)?.toInt() ?: 1500
    val presets = equalizer?.let { e -> List(e.numberOfPresets.toInt()) { e.getPresetName(it.toShort()) } }.orEmpty()
    val hasEqualizer get() = count > 0
    val hasBass get() = bassBoost != null
    val hasBoost get() = loudness != null

    var on by mutableStateOf(prefs.getBoolean("eq_on", false))
        private set
    var levels by mutableStateOf(List(count) { prefs.getInt("band$it", 0) })
        private set
    /** The preset in use, or -1 once a band has been moved by hand. */
    var chosen by mutableStateOf(prefs.getInt("preset", -1))
        private set
    var bass by mutableStateOf(prefs.getInt("bass", 0))
        private set
    /** Gain above normal full volume, in millibels. */
    var boost by mutableStateOf(prefs.getInt("boost_set", MOST_BOOST).coerceIn(0, MOST_BOOST))
        private set

    fun turn(value: Boolean) {
        on = value
        apply()
    }

    fun band(index: Int, level: Int) {
        chosen = -1
        levels = levels.toMutableList().also { it[index] = level }
        apply()
    }

    fun preset(index: Int) {
        val e = equalizer ?: return
        runCatching {
            e.usePreset(index.toShort())
            levels = List(count) { e.getBandLevel(it.toShort()).toInt() }
        }
        chosen = index
        on = true
        apply()
    }

    /** Every band level and no added bass. On or off stays as it was. */
    fun flat() {
        levels = List(count) { 0 }
        bass = 0
        chosen = presets.indexOf("Flat")
        apply()
    }

    fun bassTo(value: Int) {
        bass = value
        apply()
    }

    /** [keep] remembers the choice; volume swipes pass false, so the next start is full again. */
    fun boostTo(value: Int, keep: Boolean = true) {
        boost = value.coerceIn(0, MOST_BOOST)
        if (keep) prefs.edit { putInt("boost_set", boost) }
        apply()
    }

    fun apply() {
        runCatching {
            equalizer?.let { e ->
                levels.forEachIndexed { i, level -> e.setBandLevel(i.toShort(), level.coerceIn(lowest, highest).toShort()) }
                e.enabled = on
            }
        }
        runCatching {
            bassBoost?.let {
                // Extra volume brings a little bass with it, even with the equaliser off.
                val strength = maxOf(if (on) bass else 0, if (boost > 0) SOFT_BASS else 0)
                it.setStrength(strength.toShort())
                it.enabled = strength > 0
            }
        }
        runCatching {
            loudness?.let {
                it.setTargetGain(boost)
                it.enabled = boost > 0
            }
        }
        prefs.edit {
            putBoolean("eq_on", on)
            putInt("bass", bass)
            putInt("preset", chosen)
            levels.forEachIndexed { i, level -> putInt("band$i", level) }
        }
    }
}
