package com.offline.audiostudio.dsp;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.ByteOrder;
import java.nio.MappedByteBuffer;
import java.nio.ShortBuffer;
import java.nio.channels.FileChannel;

/**
 * קובץ PCM גולמי (16 ביט, little-endian, 44.1kHz) הממופה לזיכרון.
 * המיפוי מאפשר לעבוד עם שירים ארוכים בלי להעמיס את זיכרון ה-Java.
 */
public final class PcmFile {
    public final File file;
    public final int channels;
    public final int frames;
    private final ShortBuffer buf;

    public PcmFile(File f, int channels) throws IOException {
        this.file = f;
        this.channels = channels;
        RandomAccessFile raf = new RandomAccessFile(f, "r");
        try {
            FileChannel ch = raf.getChannel();
            long size = ch.size();
            if (size > Integer.MAX_VALUE) throw new IOException("הקובץ ארוך מדי");
            if (size == 0) {
                buf = ShortBuffer.allocate(0);
            } else {
                MappedByteBuffer m = ch.map(FileChannel.MapMode.READ_ONLY, 0, size);
                m.order(ByteOrder.LITTLE_ENDIAN);
                buf = m.asShortBuffer();
            }
            frames = (int) (size / (2L * channels));
        } finally {
            raf.close();
        }
    }

    private static final float S = 1f / 32768f;

    /** מוסיף n פריימים החל מ-start אל L/R (מהיסט off) כפול gain. */
    public void addTo(int start, float[] L, float[] R, int off, int n, float gain) {
        if (gain == 0f) return;
        int end = Math.min(frames, start + n);
        if (start < 0) { off -= start; start = 0; }
        float g = gain * S;
        if (channels == 2) {
            for (int f = start, o = off; f < end; f++, o++) {
                int i = f << 1;
                L[o] += buf.get(i) * g;
                R[o] += buf.get(i + 1) * g;
            }
        } else {
            for (int f = start, o = off; f < end; f++, o++) {
                float v = buf.get(f) * g;
                L[o] += v;
                R[o] += v;
            }
        }
    }

    public float left(int f) { return buf.get(channels == 2 ? f << 1 : f) * S; }

    public float right(int f) { return buf.get(channels == 2 ? (f << 1) + 1 : f) * S; }
}
