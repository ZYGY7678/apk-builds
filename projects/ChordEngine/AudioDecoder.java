package com.chordengine;

import android.content.Context;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.net.Uri;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.ShortBuffer;

/** Decodes any Android-supported audio file (m4a, mp3, wav, ogg...) to mono float PCM at 22050 Hz. */
public final class AudioDecoder {
    private AudioDecoder() {}

    public static float[] decodeMono22050(Context ctx, Uri uri) throws Exception {
        MediaExtractor ex = new MediaExtractor();
        ex.setDataSource(ctx, uri, null);
        int track = -1; MediaFormat fmt = null;
        for (int i = 0; i < ex.getTrackCount(); i++) {
            MediaFormat f = ex.getTrackFormat(i);
            String mime = f.getString(MediaFormat.KEY_MIME);
            if (mime != null && mime.startsWith("audio/")) { track = i; fmt = f; break; }
        }
        if (track < 0) throw new IllegalArgumentException("no audio track");
        ex.selectTrack(track);
        MediaCodec codec = MediaCodec.createDecoderByType(fmt.getString(MediaFormat.KEY_MIME));
        codec.configure(fmt, null, null, 0); codec.start();

        int sr = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE), ch = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
        float[] mono = new float[1 << 20]; int n = 0;
        MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
        boolean inDone = false, outDone = false;
        while (!outDone) {
            if (!inDone) {
                int ii = codec.dequeueInputBuffer(10000);
                if (ii >= 0) {
                    ByteBuffer ib = codec.getInputBuffer(ii);
                    int sz = ex.readSampleData(ib, 0);
                    if (sz < 0) { codec.queueInputBuffer(ii, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); inDone = true; }
                    else { codec.queueInputBuffer(ii, 0, sz, ex.getSampleTime(), 0); ex.advance(); }
                }
            }
            int oi = codec.dequeueOutputBuffer(info, 10000);
            if (oi >= 0) {
                MediaFormat of = codec.getOutputFormat();
                if (of.containsKey(MediaFormat.KEY_SAMPLE_RATE)) sr = of.getInteger(MediaFormat.KEY_SAMPLE_RATE);
                if (of.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) ch = of.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
                ByteBuffer ob = codec.getOutputBuffer(oi);
                ob.order(ByteOrder.nativeOrder());
                ShortBuffer sb = ob.asShortBuffer();
                int frames = sb.remaining() / ch;
                if (n + frames > mono.length) mono = java.util.Arrays.copyOf(mono, Math.max(mono.length * 2, n + frames));
                for (int i = 0; i < frames; i++) {
                    float s = 0; for (int c = 0; c < ch; c++) s += sb.get();
                    mono[n++] = s / ch / 32768f;
                }
                codec.releaseOutputBuffer(oi, false);
                if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) outDone = true;
            }
        }
        codec.stop(); codec.release(); ex.release();
        return resample(mono, n, sr, CqtExtractor.SAMPLE_RATE);
    }

    /** Box-filter (area average) resampler: adequate for chroma/CQT features. */
    static float[] resample(float[] x, int n, int srcRate, int dstRate) {
        if (srcRate == dstRate) return java.util.Arrays.copyOf(x, n);
        double ratio = (double) srcRate / dstRate;
        int outN = (int) (n / ratio);
        float[] out = new float[outN];
        for (int i = 0; i < outN; i++) {
            double a = i * ratio, b = a + ratio; int ia = (int) a, ib = Math.min(n - 1, (int) Math.ceil(b) - 1);
            double s = 0, wsum = 0;
            for (int k = ia; k <= ib; k++) {
                double w = Math.min(b, k + 1) - Math.max(a, k); if (w <= 0) continue;
                s += x[k] * w; wsum += w;
            }
            out[i] = (float) (s / Math.max(wsum, 1e-9));
        }
        return out;
    }
}