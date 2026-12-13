package com.chordsheet.app

import java.io.File
import kotlin.math.pow

/** Key (tone) shifting of the song itself: pitch changes by [semitones] while the tempo stays the same (pre-rendered with ffmpeg). */
object Tone {
    const val MAX = 12

    val supported: Boolean get() = true

    fun factor(semitones: Int): Float = 2.0.pow(semitones / 12.0).toFloat()

    fun label(semitones: Int): String = if (semitones > 0) "+$semitones" else "$semitones"

    /**
     * Renders [src] shifted by [semitones] into the WAV [out] (44.1 kHz stereo): resample-style pitch change, then atempo restores the speed.
     * Blocking - call from a worker thread. 0 semitones just converts to WAV.
     */
    fun render(src: File, semitones: Int, out: File) {
        out.parentFile?.mkdirs()
        val f = 2.0.pow(semitones / 12.0)
        val af = if (semitones == 0) "aresample=44100"
        else "aresample=44100,asetrate=${"%.6f".format(java.util.Locale.ROOT, 44100 * f)},aresample=44100,atempo=${"%.6f".format(java.util.Locale.ROOT, 1.0 / f)}"
        val p = ProcessBuilder(DesktopEnv.ffmpeg(), "-hide_banner", "-nostdin", "-v", "error", "-i", src.absolutePath, "-vn", "-af", af,
            "-ac", "2", "-c:a", "pcm_s16le", "-y", out.absolutePath).redirectErrorStream(true).start()
        val text = p.inputStream.readBytes().toString(Charsets.UTF_8)
        if (p.waitFor() != 0 || !out.isFile || out.length() < 44) throw IllegalStateException("שינוי הטון נכשל: " + text.trim().take(300))
    }
}
