package com.chordsheet.app

import android.content.Context
import android.net.Uri
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Desktop replacement of the Android MediaCodec decoder: ffmpeg.exe decodes any audio/video file.
 * Same API as the original: 16 kHz mono floats for the chord/lyrics engines, and 44.1 kHz stereo int16 PCM for vocal separation.
 */
object AudioDecoder {
    const val TARGET_SR = 16000

    private fun fileOf(uri: Uri): File = uri.toFile()?.takeIf { it.isFile } ?: throw IllegalStateException("הקובץ לא נמצא")

    private fun run(vararg args: String): Process =
        ProcessBuilder(listOf(DesktopEnv.ffmpeg(), "-hide_banner", "-nostdin") + args).start()

    /** Length in seconds (parsed from ffmpeg's banner), 0 when unknown. */
    private fun durationSec(f: File): Double {
        try {
            val p = ProcessBuilder(DesktopEnv.ffmpeg(), "-hide_banner", "-nostdin", "-i", f.absolutePath).redirectErrorStream(true).start()
            val text = p.inputStream.readBytes().toString(Charsets.UTF_8)
            p.waitFor()
            val m = Regex("Duration: (\\d+):(\\d+):(\\d+(?:\\.\\d+)?)").find(text) ?: return 0.0
            return m.groupValues[1].toDouble() * 3600 + m.groupValues[2].toDouble() * 60 + m.groupValues[3].toDouble()
        } catch (e: Exception) {
            return 0.0
        }
    }

    private fun ffmpegMissing(e: Exception): Nothing =
        throw IllegalStateException("ffmpeg לא נמצא (" + (e.message ?: "") + "). ודאו שהקובץ ffmpeg.exe נמצא בתיקיית ffmpeg ליד התוכנה")

    fun decode(@Suppress("UNUSED_PARAMETER") ctx: Context, uri: Uri, onProgress: (Float) -> Unit): FloatArray {
        val f = fileOf(uri)
        val total = durationSec(f)
        val p = try {
            run("-v", "error", "-i", f.absolutePath, "-vn", "-ac", "1", "-ar", TARGET_SR.toString(), "-f", "f32le", "pipe:1")
        } catch (e: Exception) { ffmpegMissing(e) }
        val err = StringBuilder()
        val errThread = Thread { err.append(p.errorStream.readBytes().toString(Charsets.UTF_8)) }
        errThread.start()

        var out = FloatArray(1 shl 20)
        var n = 0
        val buf = ByteArray(1 shl 16)
        var carry = 0                       // bytes of an unfinished float at the start of buf
        p.inputStream.use { input ->
            while (true) {
                val r = input.read(buf, carry, buf.size - carry)
                if (r < 0) break
                val have = carry + r
                val whole = have / 4
                if (n + whole > out.size) out = out.copyOf(maxOf(out.size * 2, n + whole))
                val bb = ByteBuffer.wrap(buf, 0, whole * 4).order(ByteOrder.LITTLE_ENDIAN)
                for (i in 0 until whole) out[n++] = bb.float
                carry = have - whole * 4
                if (carry > 0) System.arraycopy(buf, whole * 4, buf, 0, carry)
                if (total > 0) onProgress((n / TARGET_SR.toDouble() / total).toFloat().coerceIn(0f, 1f))
            }
        }
        val code = p.waitFor()
        errThread.join()
        if (n == 0) throw IllegalStateException(if (code != 0 || err.isNotBlank()) "פענוח האודיו נכשל: " + err.toString().trim().take(300) else "לא נמצא ערוץ אודיו בקובץ")
        onProgress(1f)
        return out.copyOf(n)
    }

    /** Writes 44.1 kHz stereo interleaved int16 (little endian) to [out]; returns the number of frames. */
    fun decodeStereoPcm(@Suppress("UNUSED_PARAMETER") ctx: Context, uri: Uri, out: File, onProgress: (Float) -> Unit): Long {
        val f = fileOf(uri)
        val total = durationSec(f)
        out.parentFile?.mkdirs()
        out.delete()
        val p = try {
            run("-v", "error", "-progress", "pipe:2", "-i", f.absolutePath, "-vn", "-ac", "2", "-ar", "44100", "-f", "s16le", "-y", out.absolutePath)
        } catch (e: Exception) { ffmpegMissing(e) }
        val err = StringBuilder()
        p.errorStream.bufferedReader(Charsets.UTF_8).useLines { lines ->
            for (line in lines) {
                if (line.startsWith("out_time_us=") || line.startsWith("out_time_ms=")) {
                    val us = line.substringAfter('=').trim().toLongOrNull()
                    if (us != null && total > 0) onProgress((us / 1e6 / total).toFloat().coerceIn(0f, 1f))
                } else if (!line.contains('=')) err.append(line).append('\n')
            }
        }
        val code = p.waitFor()
        val frames = if (out.isFile) out.length() / 4 else 0L
        if (frames < 1) throw IllegalStateException(if (code != 0) "פענוח האודיו נכשל: " + err.toString().trim().take(300) else "לא נמצא ערוץ אודיו בקובץ")
        onProgress(1f)
        return frames
    }
}
