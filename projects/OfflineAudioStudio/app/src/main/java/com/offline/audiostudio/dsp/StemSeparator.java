package com.offline.audiostudio.dsp;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;

/**
 * הפרדת ערוצים מקומית ל-4 ערוצים: שירה, ליווי, בס, תופים.
 *
 * שלב א' – רשת נוירונים (Spleeter U-Net, רצה על המעבד, ללא רשת):
 *   מפרידה שירה מול מוזיקה ומפיקה מסכת שירה לכל ערוץ (שמאל/ימין) לכל תדר ולכל פריים.
 * שלב ב' – סינתזה: STFT הפוך. המוזיקה מחולקת עוד לבס/תופים/ליווי בעזרת HPSS
 *   (חציון לאורך זמן מול חציון לאורך תדר). הליווי מחושב בחיסור – סכום 4 הערוצים = המקור.
 */
public final class StemSeparator {
    public static final int VOCALS = 0, OTHER = 1, BASS = 2, DRUMS = 3;
    public static final String MODEL_ASSET = "spleeter2.bin";

    public interface ModelSource { InputStream open() throws IOException; }

    private static final int N = 4096, HOP = 1024, BINS = N / 2 + 1;
    private static final int NET_T = 512, NET_F = 1024, OVL = 64;

    public static void separate(PcmFile mix, File[] out, boolean quality, boolean cleanTails,
                                ModelSource model, AudioDecoder.Progress pr) throws IOException {
        final int total = mix.frames;
        final int pad = N - HOP;
        final int J = (total + pad + HOP - 1) / HOP; // מספר פריימים

        float[] win = new float[N];
        for (int i = 0; i < N; i++) win[i] = (float) (0.5 - 0.5 * Math.cos(2 * Math.PI * i / N));
        FFT fft = new FFT(N);

        // ---------- שלב א': מסכות שירה מהרשת ----------
        byte[] maskL = new byte[J * NET_F], maskR = new byte[J * NET_F];
        float[] hiL = new float[J], hiR = new float[J]; // הרחבה לתדרים מעל 11kHz
        SpleeterNet net;
        InputStream ms = model.open();
        try { net = new SpleeterNet(ms); } finally { ms.close(); }
        try {
            float[] x = new float[NET_T * NET_F * 2];
            float[] re = new float[N], im = new float[N];
            int step = NET_T - OVL;
            int chunks = Math.max(1, (J - OVL + step - 1) / step);
            int ci = 0;
            for (int cs = 0; cs < J; cs += step, ci++) {
                if (pr != null && pr.isCancelled()) throw new IOException("בוטל");
                // ספקטרוגרמת עוצמה לקטע
                for (int t = 0; t < NET_T; t++) {
                    int fr = cs + t;
                    int base = t * NET_F * 2;
                    if (fr >= J) { Arrays.fill(x, base, base + NET_F * 2, 0f); continue; }
                    stft(mix, fr * HOP - pad, win, re, im, fft);
                    for (int k = 0; k < NET_F; k++) {
                        int nk = (N - k) & (N - 1);
                        float a = re[k], b = im[k], c = re[nk], d = im[nk];
                        float lr = (a + c) * 0.5f, li = (b - d) * 0.5f;
                        float rr = (b + d) * 0.5f, ri = (c - a) * 0.5f;
                        x[base + 2 * k] = (float) Math.sqrt(lr * lr + li * li);
                        x[base + 2 * k + 1] = (float) Math.sqrt(rr * rr + ri * ri);
                    }
                }
                float[] mv = net.mask(SpleeterNet.VOCALS, x, NET_T, NET_F);
                if (pr != null) pr.onProgress(0.85f * (ci + 0.5f) / chunks);
                float[] ma = quality ? net.mask(SpleeterNet.ACCOMPANIMENT, x, NET_T, NET_F) : null;
                // מסכת יחס (כמו ב-Spleeter): v² / (v² + a²)
                for (int t = 0; t < NET_T; t++) {
                    int fr = cs + t;
                    if (fr >= J) break;
                    float w = (cs > 0 && t < OVL) ? (t + 0.5f) / OVL : 1f;
                    float sumL = 0, sumR = 0;
                    for (int k = 0; k < NET_F; k++) {
                        int i = (t * NET_F + k) * 2;
                        float ml, mr;
                        if (ma != null) {
                            float v0 = mv[i] * x[i], a0 = ma[i] * x[i];
                            float v1 = mv[i + 1] * x[i + 1], a1 = ma[i + 1] * x[i + 1];
                            ml = (v0 * v0 + 5e-11f) / (v0 * v0 + a0 * a0 + 1e-10f);
                            mr = (v1 * v1 + 5e-11f) / (v1 * v1 + a1 * a1 + 1e-10f);
                        } else {
                            float v0 = mv[i], a0 = 1f - v0, v1 = mv[i + 1], a1 = 1f - v1;
                            ml = v0 * v0 / (v0 * v0 + a0 * a0 + 1e-10f);
                            mr = v1 * v1 / (v1 * v1 + a1 * a1 + 1e-10f);
                        }
                        int idx = fr * NET_F + k;
                        if (w < 1f) {
                            ml = (maskL[idx] & 0xFF) / 255f * (1f - w) + ml * w;
                            mr = (maskR[idx] & 0xFF) / 255f * (1f - w) + mr * w;
                        }
                        maskL[idx] = (byte) Math.round(ml * 255f);
                        maskR[idx] = (byte) Math.round(mr * 255f);
                        if (k >= NET_F / 2) { sumL += ml; sumR += mr; }
                    }
                    float hl = sumL / (NET_F / 2), hr = sumR / (NET_F / 2);
                    if (w < 1f) { hl = hiL[fr] * (1f - w) + hl * w; hr = hiR[fr] * (1f - w) + hr * w; }
                    hiL[fr] = hl; hiR[fr] = hr;
                }
                if (pr != null) pr.onProgress(0.85f * (ci + 1f) / chunks);
            }
        } finally {
            net.close();
        }
        net = null;

        // ---------- שלב ב': סינתזה ל-4 ערוצים ----------
        final int K = quality ? 17 : 7, M = quality ? 17 : 9, D = K / 2;
        final float sr = AudioDecoder.SR;
        float[] low = new float[BINS];
        for (int k = 0; k < BINS; k++) low[k] = 1f - smooth(140f, 320f, k * sr / N);
        float[] normArr = new float[HOP];
        for (int n = 0; n < HOP; n++) {
            double s = 0;
            for (int k = n; k < N; k += HOP) s += win[k] * win[k];
            normArr[n] = (float) (1.0 / Math.max(1e-6, s));
        }

        float[][] zRe = new float[K][N], zIm = new float[K][N], mag = new float[K][BINS];
        float[] Hm = new float[BINS], Pm = new float[BINS];
        float[] holdL = new float[BINS], holdR = new float[BINS];
        float[][] accL = new float[3][N], accR = new float[3][N];
        float[] scratch = new float[Math.max(K, M)];
        float[] yr = new float[N], yi = new float[N];
        float[] vl = new float[BINS], vr = new float[BINS], bm = new float[BINS], dm = new float[BINS];
        final float release = 0.85f;

        PcmWriter[] w = new PcmWriter[4];
        for (int i = 0; i < 4; i++) w[i] = new PcmWriter(out[i]);
        try {
            for (int t = 0; t < J + D; t++) {
                if (pr != null && pr.isCancelled()) throw new IOException("בוטל");
                int slot = t % K;
                float[] zr = zRe[slot], zi = zIm[slot];
                if (t < J) stft(mix, t * HOP - pad, win, zr, zi, fft);
                else { Arrays.fill(zr, 0f); Arrays.fill(zi, 0f); }
                float[] mg = mag[slot];
                for (int k = 0; k < BINS; k++) {
                    int nk = (N - k) & (N - 1);
                    float a = zr[k], b = zi[k], c = zr[nk], d = zi[nk];
                    float lr = (a + c) * 0.5f, li = (b - d) * 0.5f;
                    float rr = (b + d) * 0.5f, ri = (c - a) * 0.5f;
                    mg[k] = (float) (Math.sqrt(lr * lr + li * li) + Math.sqrt(rr * rr + ri * ri));
                }
                if (t < D) continue;
                int j = t - D;
                float[] cr = zRe[j % K], ci2 = zIm[j % K], cm = mag[j % K];

                // HPSS
                if (quality) {
                    for (int k = 0; k < BINS; k++) {
                        for (int q = 0; q < K; q++) scratch[q] = mag[q][k];
                        Hm[k] = median(scratch, K);
                    }
                    int hm = M / 2;
                    for (int k = 0; k < BINS; k++) {
                        int a = Math.max(0, k - hm), b = Math.min(BINS - 1, k + hm), cnt = 0;
                        for (int q = a; q <= b; q++) scratch[cnt++] = cm[q];
                        Pm[k] = median(scratch, cnt);
                    }
                } else {
                    for (int k = 0; k < BINS; k++) {
                        float s = 0;
                        for (int q = 0; q < K; q++) s += mag[q][k];
                        Hm[k] = s / K;
                    }
                    int hm = M / 2;
                    float run = 0; int cnt = 0;
                    for (int q = 0; q <= Math.min(BINS - 1, hm); q++) { run += cm[q]; cnt++; }
                    for (int k = 0; k < BINS; k++) {
                        Pm[k] = run / cnt;
                        int add = k + hm + 1, rem = k - hm;
                        if (add < BINS) { run += cm[add]; cnt++; }
                        if (rem >= 0) { run -= cm[rem]; cnt--; }
                    }
                }
                // מסכות
                int mb = j * NET_F;
                for (int k = 0; k < BINS; k++) {
                    float ml, mr;
                    if (k < NET_F) { ml = (maskL[mb + k] & 0xFF) / 255f; mr = (maskR[mb + k] & 0xFF) / 255f; }
                    else { ml = hiL[j]; mr = hiR[j]; }
                    if (cleanTails) {
                        float hl = holdL[k] * release, hr = holdR[k] * release;
                        if (ml > hl) hl = ml;
                        if (mr > hr) hr = mr;
                        holdL[k] = hl; holdR[k] = hr;
                        // זנבות הדהוד של השירה נשארים בערוץ השירה ולא דולפים לפלייבק
                        ml = Math.max(ml, 0.6f * hl);
                        mr = Math.max(mr, 0.6f * hr);
                    }
                    vl[k] = ml; vr[k] = mr;
                    float h2 = Hm[k] * Hm[k], p2 = Pm[k] * Pm[k];
                    float perc = p2 / (h2 + p2 + 1e-12f);
                    bm[k] = low[k] * (1f - perc);
                    dm[k] = perc;
                }
                // סינתזה: שירה, בס, תופים (מסכה נפרדת לשמאל ולימין)
                for (int s = 0; s < 3; s++) {
                    for (int k = 0; k <= N / 2; k++) {
                        int nk = (N - k) & (N - 1);
                        float a = cr[k], b = ci2[k], c = cr[nk], d = ci2[nk];
                        float lr = (a + c) * 0.5f, li = (b - d) * 0.5f;
                        float rr = (b + d) * 0.5f, ri = (c - a) * 0.5f;
                        float gl, gr;
                        if (s == 0) { gl = vl[k]; gr = vr[k]; }
                        else {
                            float f = s == 1 ? bm[k] : dm[k];
                            gl = (1f - vl[k]) * f; gr = (1f - vr[k]) * f;
                        }
                        lr *= gl; li *= gl; rr *= gr; ri *= gr;
                        // Y = YL + i·YR
                        yr[k] = lr - ri; yi[k] = li + rr;
                        if (k > 0 && k < N / 2) {
                            // Y[N-k] = conj(YL) + i·conj(YR)
                            yr[nk] = lr + ri; yi[nk] = rr - li;
                        }
                    }
                    fft.transform(yr, yi, true);
                    float[] al = accL[s], ar = accR[s];
                    float inv = 1f / N;
                    for (int i = 0; i < N; i++) {
                        al[i] += yr[i] * win[i] * inv;
                        ar[i] += yi[i] * win[i] * inv;
                    }
                }
                int base = j * HOP - pad;
                for (int n = 0; n < HOP; n++) {
                    int s = base + n;
                    if (s < 0 || s >= total) continue;
                    float nv = normArr[n];
                    float v0 = accL[0][n] * nv, v1 = accR[0][n] * nv;
                    float b0 = accL[1][n] * nv, b1 = accR[1][n] * nv;
                    float d0 = accL[2][n] * nv, d1 = accR[2][n] * nv;
                    float o0 = mix.left(s) - v0 - b0 - d0;
                    float o1 = mix.right(s) - v1 - b1 - d1;
                    w[VOCALS].write(v0); w[VOCALS].write(v1);
                    w[OTHER].write(o0); w[OTHER].write(o1);
                    w[BASS].write(b0); w[BASS].write(b1);
                    w[DRUMS].write(d0); w[DRUMS].write(d1);
                }
                for (int s = 0; s < 3; s++) {
                    float[] al = accL[s], ar = accR[s];
                    System.arraycopy(al, HOP, al, 0, N - HOP);
                    System.arraycopy(ar, HOP, ar, 0, N - HOP);
                    Arrays.fill(al, N - HOP, N, 0f);
                    Arrays.fill(ar, N - HOP, N, 0f);
                }
                if (pr != null && (j & 31) == 0) pr.onProgress(0.85f + 0.15f * j / J);
            }
        } finally {
            for (PcmWriter x : w) { try { x.close(); } catch (IOException ignored) { } }
        }
    }

    /** STFT של פריים יחיד (z = L + iR) החל מאינדקס start. */
    private static void stft(PcmFile mix, int start, float[] win, float[] re, float[] im, FFT fft) {
        int total = mix.frames;
        for (int i = 0; i < N; i++) {
            int s = start + i;
            if (s >= 0 && s < total) {
                re[i] = mix.left(s) * win[i];
                im[i] = mix.right(s) * win[i];
            } else { re[i] = 0; im[i] = 0; }
        }
        fft.transform(re, im, false);
    }

    static float smooth(float e0, float e1, float x) {
        float t = (x - e0) / (e1 - e0);
        if (t <= 0) return 0;
        if (t >= 1) return 1;
        return t * t * (3 - 2 * t);
    }

    static float median(float[] a, int n) {
        for (int i = 1; i < n; i++) {
            float v = a[i];
            int j = i - 1;
            while (j >= 0 && a[j] > v) { a[j + 1] = a[j]; j--; }
            a[j + 1] = v;
        }
        return a[n >> 1];
    }
}
