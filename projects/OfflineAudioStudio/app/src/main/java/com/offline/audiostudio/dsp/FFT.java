package com.offline.audiostudio.dsp;

/** FFT מרוכב רדיקס-2, בתוך המערך. */
public final class FFT {
    private final int n;
    private final int[] rev;
    private final float[] cos;
    private final float[] sin;

    public FFT(int n) {
        if (Integer.bitCount(n) != 1) throw new IllegalArgumentException("n must be power of 2");
        this.n = n;
        int bits = Integer.numberOfTrailingZeros(n);
        rev = new int[n];
        for (int i = 0; i < n; i++) rev[i] = Integer.reverse(i) >>> (32 - bits);
        cos = new float[n / 2];
        sin = new float[n / 2];
        for (int i = 0; i < n / 2; i++) {
            double a = -2.0 * Math.PI * i / n;
            cos[i] = (float) Math.cos(a);
            sin[i] = (float) Math.sin(a);
        }
    }

    public int size() { return n; }

    /** התמרה בתוך המערך. inverse=true מחשב התמרה הפוכה ללא נרמול (יש לחלק ב-n). */
    public void transform(float[] re, float[] im, boolean inverse) {
        for (int i = 0; i < n; i++) {
            int j = rev[i];
            if (j > i) {
                float t = re[i]; re[i] = re[j]; re[j] = t;
                t = im[i]; im[i] = im[j]; im[j] = t;
            }
        }
        for (int size = 2; size <= n; size <<= 1) {
            int half = size >> 1;
            int step = n / size;
            for (int j = 0; j < half; j++) {
                float wr = cos[j * step];
                float wi = inverse ? -sin[j * step] : sin[j * step];
                for (int i = j; i < n; i += size) {
                    int b = i + half;
                    float tr = re[b] * wr - im[b] * wi;
                    float ti = re[b] * wi + im[b] * wr;
                    re[b] = re[i] - tr;
                    im[b] = im[i] - ti;
                    re[i] += tr;
                    im[i] += ti;
                }
            }
        }
    }
}
