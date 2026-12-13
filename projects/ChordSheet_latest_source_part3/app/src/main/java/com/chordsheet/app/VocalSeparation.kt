package com.chordsheet.app

import android.content.Context
import android.net.Uri
import il.ozerishi.Native
import java.io.File
import java.io.RandomAccessFile
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Vocal isolation on the device: Spleeter 2stems (ONNX fp16) through ONNX Runtime, see separator.cpp.
 * The result is a stereo 44.1 kHz WAV with only the singer, used both to play the vocals alone
 * and (as 16 kHz mono) as a cleaner input for the lyrics transcriber.
 */
object VocalSeparation {
    private const val MODEL_DIR = "sep"
    private val MODELS = listOf("vocals.fp16.onnx", "accompaniment.fp16.onnx")
    private const val SR = 44100

    /** The isolated vocals are usually quieter than the full mix; they are scaled up so their peak reaches this. */
    const val VOCALS_PEAK = 0.9f
    private const val MAX_GAIN = 6f

    @Volatile
    private var running = 0L

    /** The models are in the APK (full build) or were imported from the model pack (light build). */
    fun available(ctx: Context): Boolean = ModelPack.sepReady(ctx)

    private fun vocalsFile(ctx: Context) = File(ctx.cacheDir, "vocals.wav")
    private fun keyFile(ctx: Context) = File(ctx.cacheDir, "vocals.key")

    /** The vocals of the song identified by [key], if they were already separated (only the last song is kept). */
    fun cached(ctx: Context, key: String): File? {
        val wav = vocalsFile(ctx)
        val k = keyFile(ctx)
        return if (wav.exists() && wav.length() > 44 && k.exists() && k.readText() == key) wav else null
    }

    /** Stops a running separation (the call blocked in [separate] then throws). */
    fun cancel() {
        val h = running
        if (h != 0L) Native.sepCancel(h)
    }

    /**
     * Decodes [uri] to 44.1 kHz stereo, separates the vocals and returns the WAV file.
     * [report] gets 0..1 for the whole operation. Blocking - call from a worker thread.
     */
    fun separate(ctx: Context, uri: Uri, key: String, report: (Float) -> Unit): File {
        cached(ctx, key)?.let { report(1f); return it }

        val dir = ModelPack.sepDir(ctx)
        dir.mkdirs()
        for (name in MODELS) {
            val out = File(dir, name)
            if (out.exists() && out.length() > 0) continue
            if (!ModelPack.hasAsset(ctx, "$MODEL_DIR/$name")) throw IllegalStateException(ModelPack.MISSING_SEP)
            val part = File(dir, "$name.part")
            ctx.assets.open("$MODEL_DIR/$name").use { input -> part.outputStream().use { input.copyTo(it) } }
            if (!part.renameTo(out)) throw IllegalStateException("העתקת מודל ההפרדה נכשלה")
        }

        val pcm = File(ctx.cacheDir, "sep_in.pcm")
        val tmp = File(ctx.cacheDir, "vocals.tmp")
        keyFile(ctx).delete()
        try {
            val frames = AudioDecoder.decodeStereoPcm(ctx, uri, pcm) { report(it * 0.12f) }
            if (frames < 1) throw IllegalStateException("הקובץ ריק")

            val threads = min(Runtime.getRuntime().availableProcessors(), 4)
            val h = Native.sepOpen(File(dir, MODELS[0]).absolutePath, File(dir, MODELS[1]).absolutePath, threads)
            if (h == 0L) throw IllegalStateException(Native.sepError())
            running = h
            val done = java.util.concurrent.atomic.AtomicBoolean(false)
            val poll = Thread {
                while (!done.get()) {
                    report(0.12f + Native.sepProgress(h) * 0.88f)
                    try { Thread.sleep(500) } catch (e: InterruptedException) { break }
                }
            }
            poll.start()
            var err = ""
            val ok = try {
                Native.sepRun(h, pcm.absolutePath, frames, tmp.absolutePath).also { if (!it) err = Native.sepError() }
            } finally {
                done.set(true)
                poll.interrupt()
                poll.join()
                running = 0L
                Native.sepFree(h)
            }
            if (!ok) throw IllegalStateException(err)

            val wav = vocalsFile(ctx)
            wav.delete()
            if (!tmp.renameTo(wav)) throw IllegalStateException("שמירת הקול נכשלה")
            keyFile(ctx).writeText(key)
            report(1f)
            return wav
        } finally {
            pcm.delete()
            tmp.delete()
        }
    }

    private fun accompanimentFile(ctx: Context) = File(ctx.cacheDir, "accompaniment.wav")
    private fun accompanimentKeyFile(ctx: Context) = File(ctx.cacheDir, "accompaniment.key")

    /**
     * The song without the singer (full mix minus the separated [vocals], sample by sample), as a stereo 44.1 kHz WAV
     * with exactly the same timeline as the vocals. Only the last song is kept. Blocking - call from a worker thread.
     */
    fun accompaniment(ctx: Context, uri: Uri, key: String, vocals: File, report: (Float) -> Unit): File {
        val out = accompanimentFile(ctx)
        val kf = accompanimentKeyFile(ctx)
        if (out.exists() && out.length() > 44 && kf.exists() && kf.readText() == key) { report(1f); return out }
        kf.delete()
        val pcm = File(ctx.cacheDir, "acc_in.pcm")
        val tmp = File(ctx.cacheDir, "accompaniment.tmp")
        try {
            val frames = AudioDecoder.decodeStereoPcm(ctx, uri, pcm) { report(it * 0.6f) }
            if (frames < 1) throw IllegalStateException("הקובץ ריק")
            val block = SR
            val mix = ByteArray(block * 4)
            val voc = ByteArray(block * 4)
            RandomAccessFile(vocals, "r").use { v ->
                v.seek(44)
                java.io.DataInputStream(java.io.BufferedInputStream(pcm.inputStream(), 1 shl 16)).use { src ->
                    java.io.BufferedOutputStream(tmp.outputStream(), 1 shl 16).use { dst ->
                        val dataBytes = frames * 4
                        fun u32(x: Long) { for (i in 0 until 4) dst.write(((x shr (8 * i)) and 255).toInt()) }
                        fun u16(x: Int) { dst.write(x and 255); dst.write((x shr 8) and 255) }
                        dst.write("RIFF".toByteArray()); u32(36 + dataBytes); dst.write("WAVE".toByteArray())
                        dst.write("fmt ".toByteArray()); u32(16); u16(1); u16(2); u32(SR.toLong()); u32(SR * 4L); u16(4); u16(16)
                        dst.write("data".toByteArray()); u32(dataBytes)
                        var done = 0L
                        while (done < frames) {
                            val n = min(block.toLong(), frames - done).toInt()
                            src.readFully(mix, 0, n * 4)
                            var got = 0
                            while (got < n * 4) {
                                val r = v.read(voc, got, n * 4 - got)
                                if (r <= 0) break
                                got += r
                            }
                            if (got < n * 4) java.util.Arrays.fill(voc, got, n * 4, 0.toByte())
                            for (i in 0 until n * 2) {
                                val o = i * 2
                                val m = (mix[o + 1].toInt() shl 8) or (mix[o].toInt() and 255)
                                val q = (voc[o + 1].toInt() shl 8) or (voc[o].toInt() and 255)
                                val a = (m - q).coerceIn(-32768, 32767)
                                mix[o] = a.toByte()
                                mix[o + 1] = (a shr 8).toByte()
                            }
                            dst.write(mix, 0, n * 4)
                            done += n
                            report(0.6f + 0.4f * done / frames)
                        }
                    }
                }
            }
            out.delete()
            if (!tmp.renameTo(out)) throw IllegalStateException("שמירת המנגינה נכשלה")
            kf.writeText(key)
            report(1f)
            return out
        } finally {
            pcm.delete()
            tmp.delete()
        }
    }

    /**
     * Reads the vocals WAV written by [separate] (44-byte header, stereo 16-bit 44.1 kHz) and returns mono 16 kHz
     * floats for the transcriber. Band-limited (windowed-sinc) decimation, streamed in blocks.
     */
    fun toMono16k(wav: File, report: (Float) -> Unit): FloatArray {
        RandomAccessFile(wav, "r").use { raf ->
            val frames = (raf.length() - 44) / 4
            if (frames <= 0) return FloatArray(0)
            val step = SR / AudioDecoder.TARGET_SR.toDouble()
            val outN = ((frames - 1) / step).toLong().toInt() + 1
            val out = FloatArray(outN)

            val half = 20
            val taps = 2 * half
            val phases = 512
            val fc = 0.5 / step * 0.95            // cut-off in cycles per input sample, just under the new Nyquist
            val table = FloatArray(phases * taps)
            val w = DoubleArray(taps)
            for (p in 0 until phases) {
                val frac = p.toDouble() / phases
                var sum = 0.0
                for (m in 0 until taps) {
                    val d = frac + half - 1 - m
                    val x = 2 * fc * d
                    val sinc = if (abs(x) < 1e-9) 1.0 else sin(PI * x) / (PI * x)
                    w[m] = 2 * fc * sinc * 0.5 * (1 + cos(PI * d / half))
                    sum += w[m]
                }
                for (m in 0 until taps) table[p * taps + m] = (w[m] / sum).toFloat()
            }

            val blockOut = AudioDecoder.TARGET_SR * 8
            val maxIn = (blockOut * step).toInt() + 2 * half + 8
            val raw = ByteArray(maxIn * 4)
            val blk = FloatArray(maxIn)
            var peak = 0f
            var j0 = 0
            while (j0 < outN) {
                val j1 = min(outN, j0 + blockOut)
                val iStart = floor(j0 * step).toLong() - half + 1
                val iEnd = floor((j1 - 1) * step).toLong() + half
                val count = (iEnd - iStart + 1).toInt()
                java.util.Arrays.fill(blk, 0, count, 0f)
                val readFrom = max(iStart, 0L)
                val readTo = min(iEnd, frames - 1)
                if (readTo >= readFrom) {
                    raf.seek(44 + readFrom * 4)
                    val n = (readTo - readFrom + 1).toInt()
                    raf.readFully(raw, 0, n * 4)
                    val base = (readFrom - iStart).toInt()
                    for (k in 0 until n) {
                        val o = k * 4
                        val l = (raw[o + 1].toInt() shl 8) or (raw[o].toInt() and 255)
                        val r = (raw[o + 3].toInt() shl 8) or (raw[o + 2].toInt() and 255)
                        blk[base + k] = (l + r) / 65536f
                    }
                }
                for (j in j0 until j1) {
                    val c = j * step
                    val b = floor(c).toLong()
                    val p = ((c - b) * phases).toInt()
                    val s = (b - half + 1 - iStart).toInt()
                    var acc = 0f
                    val t = p * taps
                    for (m in 0 until taps) acc += table[t + m] * blk[s + m]
                    out[j] = acc
                    val a = abs(acc)
                    if (a > peak) peak = a
                }
                j0 = j1
                report(j0.toFloat() / outN)
            }
            if (peak > 1e-4f) {
                val gain = (VOCALS_PEAK / peak).coerceIn(1f, MAX_GAIN)
                if (gain != 1f) for (i in out.indices) out[i] *= gain
            }
            return out
        }
    }
}
