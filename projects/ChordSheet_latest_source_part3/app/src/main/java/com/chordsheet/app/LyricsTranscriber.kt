package com.chordsheet.app

import android.content.Context
import il.ozerishi.Native
import java.io.File
import java.io.IOException
import kotlin.math.max
import kotlin.math.min

data class Word(val text: String, val start: Double, val end: Double)

/** Offline Hebrew transcription with word timings, Android 4.4+ (native code from ozer-ishi). */
class LyricsTranscriber(private val ctx: Context) {
    companion object {
        /** Default shift (seconds) added to all word times: the streaming recognizer reports words about half a second late. The live value is in Settings. */
        const val SHIFT = -0.5
    }

    private val weak = Settings.weak(ctx)
    private val shift = Settings.shift(ctx)
    private val handle: Long

    /** Set when transcription stopped early: the words found until then are still returned. */
    var warning: String? = null

    init {
        // ONNX Runtime opens files by path, so the model is copied out of the APK once
        // (the "light" build has no model in the APK: it is already in this folder after importing the model pack)
        val dir = ModelPack.asrDir(ctx)
        dir.mkdirs()
        try {
            for (name in ModelPack.ASR_FILES) {
                val out = File(dir, name)
                if (out.exists() && out.length() > 0) continue
                if (!ModelPack.hasAsset(ctx, ModelPack.ASR_ASSET_DIR + "/" + name)) throw IllegalStateException(ModelPack.MISSING_ASR)
                val part = File(dir, name + ".part")
                ctx.assets.open(ModelPack.ASR_ASSET_DIR + "/" + name).use { input -> part.outputStream().use { input.copyTo(it) } }
                if (!part.renameTo(out)) throw IllegalStateException("העתקת המודל נכשלה")
            }
        } catch (e: IOException) {
            throw IllegalStateException("העתקת המודל נכשלה (" + (e.message ?: "IO") + "). בדקו שיש מקום פנוי בטלפון")
        }
        if (weak) System.gc()
        val cores = Runtime.getRuntime().availableProcessors()
        val threads = if (weak) min(cores, 2) else min(cores, 4)
        handle = try {
            Native.asrLoad(dir.absolutePath, threads, weak)
        } catch (e: LinkageError) {
            throw IllegalStateException("ספריית התמלול לא נטענה במכשיר הזה: " + (e.message ?: e.javaClass.simpleName))
        } catch (e: OutOfMemoryError) {
            throw IllegalStateException("אין מספיק זיכרון לטעינת מודל התמלול")
        }
        if (handle == 0L) throw IllegalStateException(Native.asrError())
    }

    fun release() = Native.asrFree(handle)

    fun transcribe(samples: FloatArray, onProgress: (Float) -> Unit): List<Word> {
        val buf = ShortArray(if (weak) 8000 else 16000)
        var pos = 0
        try {
            while (pos < samples.size) {
                val n = min(buf.size, samples.size - pos)
                for (i in 0 until n) buf[i] = (samples[pos + i] * 32767f).coerceIn(-32768f, 32767f).toInt().toShort()
                if (!Native.asrAccept(handle, buf, n, false)) throw IllegalStateException(Native.asrError())
                pos += n
                onProgress(pos.toFloat() / samples.size)
            }
            if (!Native.asrAccept(handle, buf, 0, true)) throw IllegalStateException(Native.asrError())
        } catch (e: IllegalStateException) {
            // keep what was recognized so far; only fail if nothing came out
            if (Native.asrTokens(handle).isEmpty()) throw e
            warning = "התמלול נעצר באמצע (" + (e.message ?: "שגיאה") + "). מוצגות המילים שזוהו עד כאן"
        } catch (e: OutOfMemoryError) {
            if (Native.asrTokens(handle).isEmpty()) throw IllegalStateException("אין מספיק זיכרון לתמלול. נסו שיר קצר יותר")
            warning = "נגמר הזיכרון באמצע התמלול. מוצגות המילים שזוהו עד כאן"
        }

        val pieces = HashMap<Int, String>()
        File(ModelPack.asrDir(ctx), "tokens.txt").bufferedReader().useLines { lines ->
            for (line in lines) {
                val sp = line.lastIndexOf(' ')
                if (sp > 0) pieces[line.substring(sp + 1).trim().toInt()] = line.substring(0, sp)
            }
        }

        val tokens = Native.asrTokens(handle)
        val texts = ArrayList<StringBuilder>()
        val starts = ArrayList<Double>()
        val lasts = ArrayList<Double>()
        var newWord = true
        for (i in 0 until tokens.size / 2) {
            var piece = pieces[tokens[2 * i]] ?: continue
            val time = tokens[2 * i + 1] / 1000.0
            if (piece.startsWith("▁")) newWord = true
            piece = piece.trimStart('▁', ' ')
            if (piece.isEmpty()) continue
            if (newWord) {
                texts.add(StringBuilder()); starts.add(time); lasts.add(time)
                newWord = false
            }
            texts.last().append(piece)
            lasts[lasts.size - 1] = time
        }
        return texts.indices.map { i ->
            val limit = if (i + 1 < texts.size) starts[i + 1] else Double.MAX_VALUE
            val end = max(min(lasts[i] + 0.3, limit), starts[i] + 0.05)
            val s = max(0.0, starts[i] + shift)
            Word(texts[i].toString(), s, max(end + shift, s + 0.05))
        }
    }
}
