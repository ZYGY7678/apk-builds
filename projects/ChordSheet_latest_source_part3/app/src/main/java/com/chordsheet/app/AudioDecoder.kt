package com.chordsheet.app

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.Build
import java.io.BufferedOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Decodes any audio file Android supports into 16 kHz mono float samples (works on Android 4.1+). */
@Suppress("DEPRECATION")
object AudioDecoder {
    const val TARGET_SR = 16000

    private class FloatList {
        var a = FloatArray(1 shl 20)
        var n = 0
        fun add(v: Float) {
            if (n == a.size) a = a.copyOf(a.size * 2)
            a[n++] = v
        }
    }

    fun decode(ctx: Context, uri: Uri, onProgress: (Float) -> Unit): FloatArray {
        val ex = MediaExtractor()
        ex.setDataSource(ctx, uri, null)
        var track = -1
        var fmt: MediaFormat? = null
        for (i in 0 until ex.trackCount) {
            val f = ex.getTrackFormat(i)
            if (f.getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true) {
                track = i; fmt = f; break
            }
        }
        if (track < 0 || fmt == null) throw IllegalStateException("לא נמצא ערוץ אודיו בקובץ")
        ex.selectTrack(track)
        val mime = fmt.getString(MediaFormat.KEY_MIME)!!
        val durationUs = if (fmt.containsKey(MediaFormat.KEY_DURATION)) fmt.getLong(MediaFormat.KEY_DURATION) else 0L

        val codec = MediaCodec.createDecoderByType(mime)
        codec.configure(fmt, null, null, 0)
        codec.start()

        // Android < 5.0 (API 21) has no getInputBuffer()/getOutputBuffer(): use the buffer arrays instead.
        val legacy = Build.VERSION.SDK_INT < 21
        val inBufs: Array<ByteBuffer> = if (legacy) codec.inputBuffers else emptyArray()
        var outBufs: Array<ByteBuffer> = if (legacy) codec.outputBuffers else emptyArray()

        var sr = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
        var ch = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
        var isFloat = false
        var ratio = sr.toDouble() / TARGET_SR

        val out = FloatList()
        var acc = 0.0
        var cnt = 0
        var last = 0f
        var inPos = 0.0
        var next = ratio

        val info = MediaCodec.BufferInfo()
        var inputDone = false
        var outputDone = false
        var tick = 0
        while (!outputDone) {
            if (!inputDone) {
                val i = codec.dequeueInputBuffer(10000)
                if (i >= 0) {
                    val buf = if (legacy) inBufs[i] else codec.getInputBuffer(i)!!
                    buf.clear()
                    val n = ex.readSampleData(buf, 0)
                    if (n < 0) {
                        codec.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        inputDone = true
                    } else {
                        if (durationUs > 0 && (tick++ % 50) == 0) {
                            onProgress((ex.sampleTime.toFloat() / durationUs).coerceIn(0f, 1f))
                        }
                        codec.queueInputBuffer(i, 0, n, ex.sampleTime, 0)
                        ex.advance()
                    }
                }
            }
            val o = codec.dequeueOutputBuffer(info, 10000)
            if (o >= 0) {
                val ob = if (legacy) outBufs[o] else codec.getOutputBuffer(o)!!
                ob.position(info.offset)
                ob.limit(info.offset + info.size)
                ob.order(ByteOrder.nativeOrder())
                val frames: Int
                val sb = if (!isFloat) ob.asShortBuffer() else null
                val fb = if (isFloat) ob.asFloatBuffer() else null
                frames = (if (isFloat) fb!!.remaining() else sb!!.remaining()) / ch
                for (f in 0 until frames) {
                    var s = 0f
                    for (c in 0 until ch) {
                        s += if (isFloat) fb!!.get() else sb!!.get() / 32768f
                    }
                    val x = s / ch
                    acc += x; cnt++; last = x
                    inPos += 1.0
                    while (inPos >= next) {
                        out.add(if (cnt > 0) (acc / cnt).toFloat() else last)
                        acc = 0.0; cnt = 0
                        next += ratio
                    }
                }
                codec.releaseOutputBuffer(o, false)
                if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) outputDone = true
            } else if (o == MediaCodec.INFO_OUTPUT_BUFFERS_CHANGED) {
                if (legacy) outBufs = codec.outputBuffers
            } else if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                val nf = codec.outputFormat
                sr = nf.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                ch = nf.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                isFloat = nf.containsKey(MediaFormat.KEY_PCM_ENCODING) &&
                    nf.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_FLOAT
                ratio = sr.toDouble() / TARGET_SR
                inPos = 0.0; next = ratio; acc = 0.0; cnt = 0
            }
        }
        codec.stop(); codec.release(); ex.release()
        return out.a.copyOf(out.n)
    }

    const val STEREO_SR = 44100

    /**
     * Decodes to 44.1 kHz stereo 16-bit raw PCM written to [out] (L,R,L,R...), streaming, so memory stays flat
     * whatever the song length. Mono sources are duplicated to both channels. Returns the number of frames.
     */
    fun decodeStereoPcm(ctx: Context, uri: Uri, out: File, onProgress: (Float) -> Unit): Long {
        val ex = MediaExtractor()
        ex.setDataSource(ctx, uri, null)
        var track = -1
        var fmt: MediaFormat? = null
        for (i in 0 until ex.trackCount) {
            val f = ex.getTrackFormat(i)
            if (f.getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true) {
                track = i; fmt = f; break
            }
        }
        if (track < 0 || fmt == null) throw IllegalStateException("לא נמצא ערוץ אודיו בקובץ")
        ex.selectTrack(track)
        val mime = fmt.getString(MediaFormat.KEY_MIME)!!
        val durationUs = if (fmt.containsKey(MediaFormat.KEY_DURATION)) fmt.getLong(MediaFormat.KEY_DURATION) else 0L

        val codec = MediaCodec.createDecoderByType(mime)
        codec.configure(fmt, null, null, 0)
        codec.start()

        val legacy = Build.VERSION.SDK_INT < 21
        val inBufs: Array<ByteBuffer> = if (legacy) codec.inputBuffers else emptyArray()
        var outBufs: Array<ByteBuffer> = if (legacy) codec.outputBuffers else emptyArray()

        var sr = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
        var ch = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
        var isFloat = false
        var step = sr.toDouble() / STEREO_SR      // input frames per output frame

        // Linear-interpolation resampler state (positions are in input-frame units)
        var n = 0L                 // index of the frame being consumed
        var nextOut = 0.0
        var pl = 0f
        var pr = 0f
        var frames = 0L

        val bos = BufferedOutputStream(out.outputStream(), 1 shl 16)
        val pair = ByteArray(4)
        fun emit(l: Float, r: Float) {
            val a = (l * 32767f).coerceIn(-32768f, 32767f).toInt()
            val b = (r * 32767f).coerceIn(-32768f, 32767f).toInt()
            pair[0] = a.toByte(); pair[1] = (a shr 8).toByte()
            pair[2] = b.toByte(); pair[3] = (b shr 8).toByte()
            bos.write(pair)
            frames++
        }

        try {
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var tick = 0
            while (!outputDone) {
                if (!inputDone) {
                    val i = codec.dequeueInputBuffer(10000)
                    if (i >= 0) {
                        val buf = if (legacy) inBufs[i] else codec.getInputBuffer(i)!!
                        buf.clear()
                        val cnt = ex.readSampleData(buf, 0)
                        if (cnt < 0) {
                            codec.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            if (durationUs > 0 && (tick++ % 50) == 0) {
                                onProgress((ex.sampleTime.toFloat() / durationUs).coerceIn(0f, 1f))
                            }
                            codec.queueInputBuffer(i, 0, cnt, ex.sampleTime, 0)
                            ex.advance()
                        }
                    }
                }
                val o = codec.dequeueOutputBuffer(info, 10000)
                if (o >= 0) {
                    val ob = if (legacy) outBufs[o] else codec.getOutputBuffer(o)!!
                    ob.position(info.offset)
                    ob.limit(info.offset + info.size)
                    ob.order(ByteOrder.nativeOrder())
                    val sb = if (!isFloat) ob.asShortBuffer() else null
                    val fb = if (isFloat) ob.asFloatBuffer() else null
                    val inFrames = (if (isFloat) fb!!.remaining() else sb!!.remaining()) / ch
                    for (f in 0 until inFrames) {
                        var l = 0f
                        var r = 0f
                        for (c in 0 until ch) {
                            val v = if (isFloat) fb!!.get() else sb!!.get() / 32768f
                            if (c == 0) l = v
                            if (c == 1) r = v
                        }
                        if (ch == 1) r = l
                        if (n == 0L) { pl = l; pr = r }
                        // emit every output frame whose position falls in (n-1, n]
                        while (nextOut <= n) {
                            val frac = (nextOut - (n - 1)).toFloat()
                            emit(pl + (l - pl) * frac, pr + (r - pr) * frac)
                            nextOut += step
                        }
                        pl = l; pr = r
                        n++
                    }
                    codec.releaseOutputBuffer(o, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) outputDone = true
                } else if (o == MediaCodec.INFO_OUTPUT_BUFFERS_CHANGED) {
                    if (legacy) outBufs = codec.outputBuffers
                } else if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    val nf = codec.outputFormat
                    sr = nf.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                    ch = nf.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    isFloat = nf.containsKey(MediaFormat.KEY_PCM_ENCODING) &&
                        nf.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_FLOAT
                    step = sr.toDouble() / STEREO_SR
                    n = 0L; nextOut = 0.0
                }
            }
        } finally {
            bos.close()
            codec.stop(); codec.release(); ex.release()
        }
        return frames
    }
}
