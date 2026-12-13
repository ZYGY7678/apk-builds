package com.example.separator;

/**
 * Stereo "center channel" separator - no AI, pure signal processing.
 * Vocals are usually mixed to the center (L == R), instruments are panned or wide.
 * For every frequency bin of every short frame the engine measures how "center" the
 * bin is (mid/side energy ratio), builds a soft mask, and plays the centered part
 * (vocals) and/or the rest (music). Both parts always add up to the original.
 *
 * Pure Java 6, no Android classes: works on Android 4.4 and on a PC.
 * Input/output: interleaved 16-bit stereo PCM. Latency: N frames (~46 ms at 44.1 kHz).
 */
public class ChannelSeparator {
    public static final int N = 2048, HOP = N / 4, HALF = N / 2;
    public static final int VOCALS = 0, MUSIC = 1, BOTH = 2;

    // ---- tunables (can be changed live) ----
    public volatile float vocalGain = 1f;   // level of the centered part
    public volatile float musicGain = 1f;   // level of the side/panned part
    public volatile float width = 0.2f;     // smaller = stricter "center" (cleaner vocals, may lose some voice)
    public volatile float bassHz = 120f;    // below this everything goes to "music" (kick/bass are not voice)
    public volatile float topHz = 12000f;   // above this everything goes to "music" (hi-hats, cymbals)
    public volatile float smooth = 0.6f;    // 0..0.95 time smoothing of the mask (higher = less "bubbling")

    private final int sr;
    private final float[] cs = new float[HALF], sn = new float[HALF], win = new float[N];
    private final int[] rev = new int[N];
    private final float[] wL = new float[N], wR = new float[N], aL = new float[N], aR = new float[N];
    private final float[] re = new float[N], im = new float[N];
    private final float[] prev = new float[HALF + 1], raw = new float[HALF + 1];
    private final float[] pL = new float[HOP], pR = new float[HOP], oL = new float[HOP], oR = new float[HOP];
    private static final int CAP = 8 * HOP;
    private final float[] qL = new float[CAP], qR = new float[CAP];
    private int pFill, qHead, qCount;

    public ChannelSeparator(int sampleRate) {
        sr = sampleRate;
        for (int i = 0; i < N; i++) {
            rev[i] = Integer.reverse(i) >>> (32 - 11);
            win[i] = (float) Math.sin(Math.PI * i / N);          // sqrt-Hann, perfect OLA at 75% overlap
        }
        for (int k = 0; k < HALF; k++) {
            cs[k] = (float) Math.cos(2 * Math.PI * k / N);
            sn[k] = (float) Math.sin(2 * Math.PI * k / N);
        }
        reset();
    }

    public void setMode(int mode) {
        vocalGain = mode == MUSIC ? 0f : 1f;
        musicGain = mode == VOCALS ? 0f : 1f;
    }

    public void reset() {
        java.util.Arrays.fill(wL, 0); java.util.Arrays.fill(wR, 0);
        java.util.Arrays.fill(aL, 0); java.util.Arrays.fill(aR, 0);
        java.util.Arrays.fill(prev, 0);
        pFill = 0; qHead = 0; qCount = 0;
        for (int i = 0; i < HOP; i++) push(0, 0);               // priming keeps output in step with input
    }

    private void push(float l, float r) {
        int i = (qHead + qCount) % CAP;
        qL[i] = l; qR[i] = r; qCount++;
    }

    /** Interleaved stereo in -> interleaved stereo out (same length). Any chunk size. */
    public void process(short[] in, int frames, short[] out) {
        for (int i = 0; i < frames; i++) {
            pL[pFill] = in[2 * i] / 32768f;
            pR[pFill] = in[2 * i + 1] / 32768f;
            if (++pFill == HOP) {
                pFill = 0;
                hop();
                for (int k = 0; k < HOP; k++) push(oL[k], oR[k]);
            }
            float l = qL[qHead], r = qR[qHead];
            qHead = (qHead + 1) % CAP; qCount--;
            out[2 * i] = clip(l);
            out[2 * i + 1] = clip(r);
        }
    }

    /** Whole file helper: output has the same length and is time-aligned with the input. */
    public static short[] processAll(short[] in, int sampleRate, int mode) {
        ChannelSeparator s = new ChannelSeparator(sampleRate);
        s.setMode(mode);
        int frames = in.length / 2, total = frames + N;
        short[] padded = new short[total * 2];
        System.arraycopy(in, 0, padded, 0, in.length);
        short[] outAll = new short[total * 2];
        short[] tmpIn = new short[2000], tmpOut = new short[2000];
        for (int pos = 0; pos < total; pos += 1000) {
            int n = Math.min(1000, total - pos);
            System.arraycopy(padded, pos * 2, tmpIn, 0, n * 2);
            s.process(tmpIn, n, tmpOut);
            System.arraycopy(tmpOut, 0, outAll, pos * 2, n * 2);
        }
        short[] res = new short[in.length];
        System.arraycopy(outAll, N * 2, res, 0, in.length);
        return res;
    }

    private static short clip(float v) {
        int x = Math.round(v * 32767f);
        return (short) (x > 32767 ? 32767 : (x < -32768 ? -32768 : x));
    }

    private static float ramp(float x, float a, float b) {
        float t = (x - a) / (b - a);
        if (t <= 0) return 0;
        if (t >= 1) return 1;
        return t * t * (3 - 2 * t);
    }

    private void hop() {
        final float vg = vocalGain, mg = musicGain, wd = Math.max(width, 0.01f);
        final float sm = Math.min(Math.max(smooth, 0f), 0.95f), bh = bassHz, th = topHz;
        System.arraycopy(wL, HOP, wL, 0, N - HOP); System.arraycopy(wR, HOP, wR, 0, N - HOP);
        System.arraycopy(pL, 0, wL, N - HOP, HOP); System.arraycopy(pR, 0, wR, N - HOP, HOP);
        for (int n = 0; n < N; n++) { re[n] = wL[n] * win[n]; im[n] = wR[n] * win[n]; }
        fft(re, im);                                              // L in real part, R in imaginary part

        for (int k = 0; k <= HALF; k++) {
            int nk = (N - k) & (N - 1);
            float ar = re[k], ai = im[k], br = re[nk], bi = -im[nk];
            float lr = .5f * (ar + br), li = .5f * (ai + bi);     // left spectrum
            float rr = .5f * (ai - bi), ri = -.5f * (ar - br);    // right spectrum
            float sr_ = lr + rr, si = li + ri, dr = lr - rr, di = li - ri;
            float q = ((dr * dr + di * di) / (sr_ * sr_ + si * si + 1e-12f)) / wd;   // side/mid energy
            float f = k * (float) sr / N;
            float band = ramp(f, bh * .7f, bh * 1.3f) * (1f - ramp(f, th * .85f, th * 1.15f));
            raw[k] = band / (1f + q * q);
            prev[k] = sm * prev[k] + (1f - sm) * raw[k];
        }
        for (int k = 0; k <= HALF; k++) {                         // 3-tap smoothing across frequency
            float a = prev[k == 0 ? 0 : k - 1], c = prev[k == HALF ? HALF : k + 1];
            float m = .25f * a + .5f * prev[k] + .25f * c;
            float g = vg * m + mg * (1f - m);
            re[k] *= g; im[k] *= g;
            if (k > 0 && k < HALF) { re[N - k] *= g; im[N - k] *= g; }
        }
        fft(im, re);                                              // inverse via swap trick
        final float sc = .5f / N;
        for (int n = 0; n < N; n++) { aL[n] += re[n] * win[n] * sc; aR[n] += im[n] * win[n] * sc; }
        System.arraycopy(aL, 0, oL, 0, HOP); System.arraycopy(aR, 0, oR, 0, HOP);
        System.arraycopy(aL, HOP, aL, 0, N - HOP); System.arraycopy(aR, HOP, aR, 0, N - HOP);
        java.util.Arrays.fill(aL, N - HOP, N, 0f); java.util.Arrays.fill(aR, N - HOP, N, 0f);
    }

    private void fft(float[] xr, float[] xi) {
        for (int i = 0; i < N; i++) {
            int j = rev[i];
            if (j > i) { float t = xr[i]; xr[i] = xr[j]; xr[j] = t; t = xi[i]; xi[i] = xi[j]; xi[j] = t; }
        }
        for (int len = 2; len <= N; len <<= 1) {
            int half = len >> 1, step = N / len;
            for (int i = 0; i < N; i += len) {
                for (int j = 0, k = 0; j < half; j++, k += step) {
                    float wr = cs[k], wi = -sn[k];
                    int a = i + j, b = a + half;
                    float tr = xr[b] * wr - xi[b] * wi, ti = xr[b] * wi + xi[b] * wr;
                    xr[b] = xr[a] - tr; xi[b] = xi[a] - ti;
                    xr[a] += tr; xi[a] += ti;
                }
            }
        }
    }
}