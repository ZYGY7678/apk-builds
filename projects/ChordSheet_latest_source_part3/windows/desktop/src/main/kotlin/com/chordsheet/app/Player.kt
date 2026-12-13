package com.chordsheet.app

import android.content.Context
import java.io.File
import java.security.MessageDigest
import javax.sound.sampled.*

/**
 * Desktop audio player (replaces Android MediaPlayer): streams a PCM WAV through a SourceDataLine, with seek.
 * Any song is first converted to a WAV (and key-shifted when asked) by ffmpeg - see [wavFor].
 */
class Player {
    private var line: SourceDataLine? = null
    private var thread: Thread? = null
    private var file: File? = null
    private var rate = 44100f
    private var frameSize = 4
    private var totalFrames = 0L

    @Volatile private var closed = false
    @Volatile private var wantPlay = false
    @Volatile private var atEnd = false
    @Volatile private var seekFrame = -1L
    @Volatile private var baseFrame = 0L
    @Volatile private var mark = 0L

    val durationMs: Int get() = (totalFrames * 1000 / rate).toInt()
    val isPlaying: Boolean get() = wantPlay && !atEnd
    val positionMs: Int get() {
        if (atEnd) return durationMs
        val l = line ?: return 0
        val f = baseFrame + (l.longFramePosition - mark)
        return (f.coerceIn(0, totalFrames) * 1000 / rate).toInt()
    }

    /** Opens [wav]; false when the file cannot be played. */
    fun open(wav: File, startMs: Int = 0, autoplay: Boolean = false): Boolean {
        close()
        try {
            val ais = AudioSystem.getAudioInputStream(wav)
            val src = ais.format
            val fmt = if (src.encoding == AudioFormat.Encoding.PCM_SIGNED && src.sampleSizeInBits == 16) src
            else AudioFormat(AudioFormat.Encoding.PCM_SIGNED, src.sampleRate, 16, src.channels, src.channels * 2, src.sampleRate, false)
            ais.close()
            rate = fmt.sampleRate; frameSize = fmt.frameSize
            totalFrames = AudioSystem.getAudioInputStream(wav).use { it.frameLength }
            val l = AudioSystem.getSourceDataLine(fmt)
            l.open(fmt, (rate * frameSize * 0.3).toInt() / frameSize * frameSize)
            line = l; file = wav; closed = false; atEnd = false
            baseFrame = (startMs * rate / 1000).toLong().coerceIn(0, totalFrames); mark = 0; seekFrame = baseFrame
            wantPlay = autoplay
            thread = Thread({ run(fmt) }, "player").also { it.isDaemon = true; it.start() }
            return true
        } catch (e: Throwable) {
            e.printStackTrace()
            close()
            return false
        }
    }

    private fun openAt(fmt: AudioFormat, frame: Long): AudioInputStream {
        var s = AudioSystem.getAudioInputStream(file!!)
        if (s.format != fmt) s = AudioSystem.getAudioInputStream(fmt, s)
        var skip = frame * frameSize
        while (skip > 0) { val n = s.skip(skip); if (n <= 0) break; skip -= n }
        return s
    }

    private fun run(fmt: AudioFormat) {
        val l = line ?: return
        var ais: AudioInputStream? = null
        val buf = ByteArray(8192 / frameSize * frameSize)
        try {
            while (!closed) {
                val s = seekFrame
                if (s >= 0) {
                    seekFrame = -1
                    l.flush(); ais?.close()
                    ais = openAt(fmt, s)
                    mark = l.longFramePosition; baseFrame = s; atEnd = false
                }
                if (!wantPlay || atEnd) { if (l.isRunning) l.stop(); Thread.sleep(12); continue }
                if (!l.isRunning) l.start()
                val n = ais!!.read(buf, 0, buf.size)
                if (n < 0) { l.drain(); atEnd = true; wantPlay = false; continue }
                if (n > 0) l.write(buf, 0, n)
            }
        } catch (e: InterruptedException) {
        } catch (e: Throwable) { e.printStackTrace() } finally {
            try { ais?.close() } catch (e: Exception) {}
        }
    }

    fun play() {
        if (line == null) return
        if (atEnd) { seekFrame = 0; baseFrame = 0 }
        wantPlay = true
    }

    fun pause() { wantPlay = false }

    fun seek(ms: Int) {
        if (line == null) return
        val f = (ms * rate / 1000).toLong().coerceIn(0, maxOf(0, totalFrames - 1))
        baseFrame = f; mark = line?.longFramePosition ?: 0; atEnd = false
        seekFrame = f
    }

    fun close() {
        closed = true; wantPlay = false
        thread?.interrupt(); try { thread?.join(500) } catch (e: Exception) {}
        thread = null
        line?.let { try { it.stop(); it.flush(); it.close() } catch (e: Exception) {} }
        line = null; file = null; totalFrames = 0
    }

    companion object {
        private fun key(f: File, semis: Int): String {
            val d = MessageDigest.getInstance("MD5").digest("${f.absolutePath}|${f.length()}|${f.lastModified()}|$semis".toByteArray())
            return d.joinToString("") { "%02x".format(it) }.take(16)
        }

        /** A playable WAV of [src] shifted by [semis] semitones (cached in the temp folder). Blocking. */
        fun wavFor(ctx: Context, src: File, semis: Int): File {
            if (semis == 0 && src.extension.equals("wav", true)) {
                try { AudioSystem.getAudioInputStream(src).use { if (it.format.sampleSizeInBits == 16 && it.format.encoding == AudioFormat.Encoding.PCM_SIGNED) return src } } catch (e: Exception) {}
            }
            val out = File(File(ctx.cacheDir, "play"), key(src, semis) + ".wav")
            if (out.isFile && out.length() > 44) return out
            val tmp = File(out.parentFile, out.name + ".part.wav")
            out.parentFile?.mkdirs()
            Tone.render(src, semis, tmp)
            tmp.renameTo(out)
            return out
        }
    }
}
