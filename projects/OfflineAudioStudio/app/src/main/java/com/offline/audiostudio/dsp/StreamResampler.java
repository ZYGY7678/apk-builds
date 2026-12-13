package com.offline.audiostudio.dsp;

import java.io.IOException;

/** דוגם-מחדש זורם (אינטרפולציה קובית) – משמש בעת ייבוא קבצים בקצב דגימה שונה מ-44.1kHz. */
public final class StreamResampler {
    public interface Sink { void put(float l, float r) throws IOException; }

    private final double ratio; // פריימי קלט לכל פריים פלט
    private float[] bl = new float[8192], br = new float[8192];
    private int len;
    private double pos;

    public StreamResampler(int srcRate, int dstRate) {
        ratio = (double) srcRate / dstRate;
        len = 1; // פריים אפס יחיד כהיסטוריה
        pos = 1;
    }

    public void push(float[] l, float[] r, int n, Sink sink) throws IOException {
        if (len + n > bl.length) {
            int cap = Math.max(bl.length * 2, len + n);
            float[] nl = new float[cap], nr = new float[cap];
            System.arraycopy(bl, 0, nl, 0, len);
            System.arraycopy(br, 0, nr, 0, len);
            bl = nl; br = nr;
        }
        System.arraycopy(l, 0, bl, len, n);
        System.arraycopy(r, 0, br, len, n);
        len += n;
        while (pos + 2 < len) {
            int i = (int) pos;
            float f = (float) (pos - i);
            sink.put(cubic(bl, i, f), cubic(br, i, f));
            pos += ratio;
        }
        int drop = (int) pos - 1;
        if (drop > 0) {
            System.arraycopy(bl, drop, bl, 0, len - drop);
            System.arraycopy(br, drop, br, 0, len - drop);
            len -= drop;
            pos -= drop;
        }
    }

    public void flush(Sink sink) throws IOException {
        float[] z = new float[3];
        push(z, z, 3, sink);
    }

    static float cubic(float[] x, int i, float f) {
        float p0 = x[i - 1], p1 = x[i], p2 = x[i + 1], p3 = x[i + 2];
        return p1 + 0.5f * f * (p2 - p0 + f * (2f * p0 - 5f * p1 + 4f * p2 - p3 + f * (3f * (p1 - p2) + p3 - p0)));
    }
}
