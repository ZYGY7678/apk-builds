package com.chordsheet.app

import android.media.MediaPlayer
import android.os.Build
import kotlin.math.pow

/** Key (tone) shifting of the song itself: pitch changes by [semitones] while the tempo stays the same. */
object Tone {
    const val MAX = 12

    /** MediaPlayer pitch control exists from Android 6 (API 23). Below that only the chord names follow the key. */
    val supported: Boolean get() = Build.VERSION.SDK_INT >= 23

    fun factor(semitones: Int): Float = 2.0.pow(semitones / 12.0).toFloat()

    fun label(semitones: Int): String = if (semitones > 0) "+$semitones" else "$semitones"

    /**
     * Applies the pitch to a player that is playing right now. (Setting playback params on a paused player can start it,
     * so callers apply the tone right after every start() and when the tone changes while playing.)
     */
    fun apply(p: MediaPlayer?, semitones: Int) {
        if (p == null || !supported) return
        try {
            val params = p.playbackParams
            params.pitch = factor(semitones)
            params.speed = 1f
            p.playbackParams = params
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
