package com.chordsheet.app;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Chord recognition with BTC (Bi-directional Transformer for Chord Recognition, Park et al., ISMIR 2019, MIT licence),
 * major/minor vocabulary (25 classes: 12 major, 12 minor, no-chord).
 * Pure Java (no native code): 16 kHz audio -> 22.05 kHz -> constant-Q (144 bins) -> transformer -> chord per frame.
 */
public final class BtcEngine {

    public interface Progress { void onProgress(float p); }

    /** One chord segment. idx: 0..23 = root*2 + (minor ? 1 : 0), 24 = no chord. */
    public static final class Seg {
        public final double start, end;
        public final int idx;
        Seg(double s, double e, int i) { start = s; end = e; idx = i; }
    }

    // ---------- constants of the trained model ----------
    private static final int SR = 22050;
    private static final int CHUNK = SR * 10;        // the model was trained on independent 10 s pieces
    private static final int HOP = 2048;
    private static final int NB = 144;               // CQT bins
    private static final int BPO = 24;               // bins per octave
    private static final int OCT = 6;
    private static final int T = 108;                // frames per block
    private static final int H = 128;                // hidden size
    private static final int HEADS = 4;
    private static final int LAYERS = 8;
    private static final int NCH = 25;
    private static final int PAD = 12288;            // reflect padding of a chunk (multiple of 2^5)
    private static final double FMIN = 32.70319566257483;   // C1

    // ---------- weights ----------
    private static final class Block {
        float[] wq, wk, wv, wo, c1w, c1b, c2w, c2b, l1g, l1b, l2g, l2b;
    }
    private float mean, std;
    private float[] emb;
    private Block[][] blocks = new Block[LAYERS][2];
    private float[][] linW = new float[LAYERS][], linB = new float[LAYERS][];
    private float[] finG, finB, outW, outB;
    private final float[] timing = new float[T * H];

    // ---------- constant-Q filters (top octave, reused for every octave on the decimated signal) ----------
    private final float[][] fCos = new float[BPO][], fSin = new float[BPO][];
    private final int[] fOff = new int[BPO];
    private final double[] fLen = new double[BPO];
    private float[] lowpass;                         // decimate-by-2 FIR (odd length, zero phase)
    private static final int LP_HALF = 15;

    // ---------- resampler 16 kHz -> 22.05 kHz (polyphase, 441 phases) ----------
    private static final int RK = 12;
    private final float[][] rTab = new float[441][2 * RK];

    // =====================================================================================
    public static BtcEngine load(InputStream raw) throws IOException {
        DataInputStream in = new DataInputStream(new java.io.BufferedInputStream(raw, 1 << 16));
        byte[] magic = new byte[4];
        in.readFully(magic);
        if (magic[0] != 'B' || magic[1] != 'T' || magic[2] != 'C' || magic[3] != '1') throw new IOException("bad model file");
        byte[] nb = new byte[4];
        in.readFully(nb);
        int total = ByteBuffer.wrap(nb).order(ByteOrder.LITTLE_ENDIAN).getInt();
        BtcEngine e = new BtcEngine();
        e.unpack(in, total);
        e.initDsp();
        return e;
    }

    private final byte[] ioBuf = new byte[1 << 14];
    private int readCount;

    /** Reads n little-endian floats straight into a new array (no second copy of the model in memory). */
    private float[] rd(DataInputStream in, int n) throws IOException {
        float[] r = new float[n];
        int done = 0;
        while (done < n) {
            int cnt = Math.min(ioBuf.length / 4, n - done);
            in.readFully(ioBuf, 0, cnt * 4);
            ByteBuffer bb = ByteBuffer.wrap(ioBuf, 0, cnt * 4).order(ByteOrder.LITTLE_ENDIAN);
            for (int i = 0; i < cnt; i++) r[done + i] = bb.getFloat();
            done += cnt;
        }
        readCount += n;
        return r;
    }

    private void unpack(DataInputStream in, int total) throws IOException {
        readCount = 0;
        float[] ms = rd(in, 2);
        mean = ms[0]; std = ms[1];
        emb = rd(in, H * NB);
        for (int l = 0; l < LAYERS; l++) {
            for (int b = 0; b < 2; b++) {
                Block k = new Block();
                k.wq = rd(in, H * H); k.wk = rd(in, H * H); k.wv = rd(in, H * H); k.wo = rd(in, H * H);
                k.c1w = rd(in, H * 3 * H); k.c1b = rd(in, H);
                k.c2w = rd(in, H * 3 * H); k.c2b = rd(in, H);
                k.l1g = rd(in, H); k.l1b = rd(in, H);
                k.l2g = rd(in, H); k.l2b = rd(in, H);
                blocks[l][b] = k;
            }
            linW[l] = rd(in, H * 2 * H);
            linB[l] = rd(in, H);
        }
        finG = rd(in, H); finB = rd(in, H);
        outW = rd(in, NCH * H); outB = rd(in, NCH);
        if (readCount != total) throw new IOException("model size mismatch");
    }

    private void initDsp() {
        // positional signal of the transformer
        int half = H / 2;
        double inc = Math.log(10000.0) / (half - 1);
        for (int t = 0; t < T; t++) {
            for (int i = 0; i < half; i++) {
                double a = t * Math.exp(-i * inc);
                timing[t * H + i] = (float) Math.sin(a);
                timing[t * H + half + i] = (float) Math.cos(a);
            }
        }
        // constant-Q filters of the top octave (bins 120..143), Hann window, L1 normalised
        double q = 1.0 / (Math.pow(2.0, 1.0 / BPO) - 1.0);
        for (int j = 0; j < BPO; j++) {
            double f = FMIN * Math.pow(2.0, (NB - BPO + j) / (double) BPO);
            double len = q * SR / f;
            int ilen = (int) Math.ceil(len);
            int nmin = (int) Math.floor(len);
            double[] w = new double[ilen];
            double sw = 0;
            for (int i = 0; i < nmin; i++) { w[i] = 0.5 - 0.5 * Math.cos(2.0 * Math.PI * i / nmin); sw += w[i]; }
            int off = -((ilen + 1) / 2);                    // = -ceil(ilen/2)
            float[] c = new float[ilen], s = new float[ilen];
            for (int i = 0; i < ilen; i++) {
                double ph = 2.0 * Math.PI * f * (i + off) / SR;
                c[i] = (float) (w[i] * Math.cos(ph) / sw);
                s[i] = (float) (w[i] * Math.sin(ph) / sw);
            }
            fCos[j] = c; fSin[j] = s; fOff[j] = off; fLen[j] = len;
        }
        // half-band-ish low-pass for decimation by 2 (cut-off 0.25 of the input rate, Blackman window)
        int n = 2 * LP_HALF + 1;
        lowpass = new float[n];
        double sum = 0;
        for (int i = 0; i < n; i++) {
            int m = i - LP_HALF;
            double sinc = (m == 0) ? 0.5 : Math.sin(2.0 * Math.PI * 0.25 * m) / (Math.PI * m);
            double bw = 0.42 - 0.5 * Math.cos(2.0 * Math.PI * i / (n - 1)) + 0.08 * Math.cos(4.0 * Math.PI * i / (n - 1));
            lowpass[i] = (float) (sinc * bw);
            sum += lowpass[i];
        }
        for (int i = 0; i < n; i++) lowpass[i] /= (float) sum;
        // resampler table
        for (int ph = 0; ph < 441; ph++) {
            double frac = ph / 441.0;
            double s = 0;
            double[] tmp = new double[2 * RK];
            for (int d = 0; d < 2 * RK; d++) {
                double u = (d - RK + 1) - frac;
                double sinc = (Math.abs(u) < 1e-12) ? 1.0 : Math.sin(Math.PI * u) / (Math.PI * u);
                double win = Math.abs(u) < RK ? 0.5 + 0.5 * Math.cos(Math.PI * u / RK) : 0.0;
                tmp[d] = sinc * win;
                s += tmp[d];
            }
            for (int d = 0; d < 2 * RK; d++) rTab[ph][d] = (float) (tmp[d] / s);
        }
    }

    // =====================================================================================
    //  public API
    // =====================================================================================

    /** x: mono audio at 16 kHz in [-1,1]. Returns merged chord segments (including "no chord" = idx 24). */
    public List<Seg> detect(final float[] x, Progress progress) throws Exception {
        final long n16 = x.length;
        final long n22 = (n16 * 441L + 319L) / 320L;
        final int nChunks = (int) ((n22 + CHUNK - 1) / CHUNK);
        if (nChunks == 0) return new ArrayList<Seg>();

        int threads = Math.max(1, Math.min(4, Runtime.getRuntime().availableProcessors()));
        ExecutorService ex = Executors.newFixedThreadPool(threads);
        try {
            List<Future<int[]>> fut = new ArrayList<Future<int[]>>();
            for (int c = 0; c < nChunks; c++) {
                final int ci = c;
                fut.add(ex.submit(new Callable<int[]>() {
                    public int[] call() {
                        long a = (long) ci * CHUNK;
                        int len = (int) Math.min(CHUNK, n22 - a);
                        return chunk(x, a, len);
                    }
                }));
            }
            List<Seg> segs = new ArrayList<Seg>();
            final double h = HOP / (double) SR;
            for (int c = 0; c < nChunks; c++) {
                int[] idx = fut.get(c).get();
                long a = (long) c * CHUNK;
                int len = (int) Math.min(CHUNK, n22 - a);
                double cs = a / (double) SR, ce = (a + len) / (double) SR;
                int nf = idx.length;
                for (int j = 0; j < nf; j++) {
                    double s = (j == 0) ? cs : cs + (j - 0.5) * h;
                    double e = (j == nf - 1) ? ce : cs + (j + 0.5) * h;
                    if (e <= s) continue;
                    Seg last = segs.isEmpty() ? null : segs.get(segs.size() - 1);
                    if (last != null && last.idx == idx[j]) segs.set(segs.size() - 1, new Seg(last.start, e, last.idx));
                    else segs.add(new Seg(s, e, idx[j]));
                }
                if (progress != null) progress.onProgress((c + 1f) / nChunks);
            }
            return segs;
        } finally {
            ex.shutdownNow();
        }
    }

    // =====================================================================================
    //  one 10 s chunk: resample -> CQT -> normalise -> transformer -> argmax per frame
    // =====================================================================================

    /** Debug/test hook: normalised features of a chunk, [frames][144]. */
    float[][] featuresOfChunk(float[] x16, long start22, int len) {
        return cqt(resample(x16, start22, len), len);
    }

    int[] chunk(float[] x16, long start22, int len) {
        float[][] f = cqt(resample(x16, start22, len), len);
        return infer(f);
    }

    float[] resample(float[] x, long start, int len) {
        float[] out = new float[len];
        for (int i = 0; i < len; i++) {
            long p = (start + i) * 320L;
            long i0 = p / 441L;
            int ph = (int) (p - i0 * 441L);
            float[] c = rTab[ph];
            long b = i0 - RK + 1;
            float s = 0;
            if (b >= 0 && b + 2 * RK <= x.length) {
                int bi = (int) b;
                for (int d = 0; d < 2 * RK; d++) s += x[bi + d] * c[d];
            } else {
                for (int d = 0; d < 2 * RK; d++) {
                    long k = b + d;
                    if (k >= 0 && k < x.length) s += x[(int) k] * c[d];
                }
            }
            out[i] = s;
        }
        return out;
    }

    private static int reflect(int i, int n) {
        if (n == 1) return 0;
        int p = 2 * (n - 1);
        i %= p;
        if (i < 0) i += p;
        return i < n ? i : p - i;
    }

    /** Constant-Q magnitudes, log, normalised. Returns [frames][144] (bin 0 = lowest). */
    float[][] cqt(float[] y, int len) {
        int nF = 1 + len / HOP;
        float[][] out = new float[nF][NB];
        // reflect-padded chunk
        int lp = len + 2 * PAD;
        float[] cur = new float[lp];
        for (int i = 0; i < lp; i++) cur[i] = y[reflect(i - PAD, len)];
        int curLen = lp;
        for (int o = 0; o < OCT; o++) {
            int hop = HOP >> o;
            int c0 = PAD >> o;
            double sc = Math.pow(2.0, o);
            for (int j = 0; j < BPO; j++) {
                float[] cs = fCos[j], sn = fSin[j];
                int off = fOff[j], n = cs.length;
                float mag = (float) Math.sqrt(fLen[j] * sc);
                int bin = NB - BPO * (o + 1) + j;
                for (int t = 0; t < nF; t++) {
                    int base = c0 + t * hop + off;
                    float re = 0, im = 0;
                    int lim = Math.min(n, curLen - base);
                    int i = 0;
                    if (base < 0) i = -base;
                    for (; i < lim; i++) {
                        float v = cur[base + i];
                        re += v * cs[i];
                        im += v * sn[i];
                    }
                    double m = Math.sqrt((double) re * re + (double) im * im) * mag;
                    out[t][bin] = (float) ((Math.log(m + 1e-6) - mean) / std);
                }
            }
            if (o < OCT - 1) {
                int nl = (curLen + 1) / 2;
                float[] nx = new float[nl];
                for (int i = 0; i < nl; i++) {
                    int c = 2 * i;
                    float s = 0;
                    for (int k = -LP_HALF; k <= LP_HALF; k++) {
                        int q = c + k;
                        if (q < 0) q = 0; else if (q >= curLen) q = curLen - 1;
                        s += cur[q] * lowpass[k + LP_HALF];
                    }
                    nx[i] = s;
                }
                cur = nx; curLen = nl;
            }
        }
        return out;
    }

    // =====================================================================================
    //  transformer
    // =====================================================================================
    private static float dot(float[] a, int ao, float[] b, int bo, int n) {
        float s0 = 0, s1 = 0, s2 = 0, s3 = 0;
        int i = 0;
        for (; i + 3 < n; i += 4) {
            s0 += a[ao + i] * b[bo + i];
            s1 += a[ao + i + 1] * b[bo + i + 1];
            s2 += a[ao + i + 2] * b[bo + i + 2];
            s3 += a[ao + i + 3] * b[bo + i + 3];
        }
        for (; i < n; i++) s0 += a[ao + i] * b[bo + i];
        return (s0 + s1) + (s2 + s3);
    }

    private static void linear(float[] in, int rows, int din, float[] w, int dout, float[] bias, float[] out) {
        for (int t = 0; t < rows; t++) {
            int io = t * din;
            for (int o = 0; o < dout; o++) {
                float s = dot(in, io, w, o * din, din);
                out[t * dout + o] = bias == null ? s : s + bias[o];
            }
        }
    }

    private static void layerNorm(float[] x, int rows, float[] g, float[] b, float[] out) {
        for (int t = 0; t < rows; t++) {
            int o = t * H;
            double m = 0;
            for (int i = 0; i < H; i++) m += x[o + i];
            m /= H;
            double v = 0;
            for (int i = 0; i < H; i++) { double d = x[o + i] - m; v += d * d; }
            double sd = Math.sqrt(v / (H - 1));
            float inv = (float) (1.0 / (sd + 1e-6));
            float mf = (float) m;
            for (int i = 0; i < H; i++) out[o + i] = g[i] * (x[o + i] - mf) * inv + b[i];
        }
    }

    private static void conv3(float[] in, int rows, float[] w, float[] bias, float[] out) {
        for (int t = 0; t < rows; t++) {
            for (int o = 0; o < H; o++) {
                float s = bias[o];
                for (int k = 0; k < 3; k++) {
                    int q = t + k - 1;
                    if (q < 0 || q >= rows) continue;
                    s += dot(in, q * H, w, (o * 3 + k) * H, H);
                }
                out[t * H + o] = s > 0 ? s : 0;       // the reference applies ReLU after both convolutions
            }
        }
    }

    private static final class Scratch {
        float[] x = new float[T * H], xn = new float[T * H], q = new float[T * H], k = new float[T * H], v = new float[T * H];
        float[] ctx = new float[T * H], tmp = new float[T * H], h1 = new float[T * H], h2 = new float[T * H];
        float[] fo = new float[T * H], bo = new float[T * H], cat = new float[T * 2 * H], att = new float[T];
    }

    /** One self-attention block. forward: attends to the past (j<=i), backward: to the future (j>=i). Result in res. */
    private void block(Block w, boolean forward, Scratch s, float[] res) {
        layerNorm(s.x, T, w.l1g, w.l1b, s.xn);
        linear(s.xn, T, H, w.wq, H, null, s.q);
        linear(s.xn, T, H, w.wk, H, null, s.k);
        linear(s.xn, T, H, w.wv, H, null, s.v);
        final int d = H / HEADS;
        final float scale = (float) Math.pow(d, -0.5);
        for (int h = 0; h < HEADS; h++) {
            int ho = h * d;
            for (int i = 0; i < T; i++) {
                int j0 = forward ? 0 : i, j1 = forward ? i : T - 1;
                float mx = -Float.MAX_VALUE;
                for (int j = j0; j <= j1; j++) {
                    float sc = dot(s.q, i * H + ho, s.k, j * H + ho, d) * scale;
                    s.att[j] = sc;
                    if (sc > mx) mx = sc;
                }
                float sum = 0;
                for (int j = j0; j <= j1; j++) { float e = (float) Math.exp(s.att[j] - mx); s.att[j] = e; sum += e; }
                float inv = 1f / sum;
                for (int c = 0; c < d; c++) {
                    float acc = 0;
                    for (int j = j0; j <= j1; j++) acc += s.att[j] * s.v[j * H + ho + c];
                    s.ctx[i * H + ho + c] = acc * inv;
                }
            }
        }
        linear(s.ctx, T, H, w.wo, H, null, s.tmp);
        for (int i = 0; i < T * H; i++) s.tmp[i] += s.x[i];                 // residual
        layerNorm(s.tmp, T, w.l2g, w.l2b, s.xn);
        conv3(s.xn, T, w.c1w, w.c1b, s.h1);
        conv3(s.h1, T, w.c2w, w.c2b, s.h2);
        for (int i = 0; i < T * H; i++) res[i] = s.tmp[i] + s.h2[i];       // residual
    }

    /** feat: [frames <= 108][144], already normalised. Returns the chord index per frame. */
    int[] infer(float[][] feat) {
        int n = feat.length;
        float[] in = new float[T * NB];                // zero padded to a full block, like the reference
        for (int t = 0; t < n; t++) System.arraycopy(feat[t], 0, in, t * NB, NB);
        Scratch s = new Scratch();
        linear(in, T, NB, emb, H, null, s.x);
        for (int i = 0; i < T * H; i++) s.x[i] += timing[i];
        for (int l = 0; l < LAYERS; l++) {
            block(blocks[l][0], true, s, s.fo);
            block(blocks[l][1], false, s, s.bo);
            for (int t = 0; t < T; t++) {
                System.arraycopy(s.fo, t * H, s.cat, t * 2 * H, H);
                System.arraycopy(s.bo, t * H, s.cat, t * 2 * H + H, H);
            }
            linear(s.cat, T, 2 * H, linW[l], H, linB[l], s.x);
        }
        layerNorm(s.x, T, finG, finB, s.xn);
        int[] res = new int[n];
        for (int t = 0; t < n; t++) {
            int best = 0;
            float bv = -Float.MAX_VALUE;
            for (int c = 0; c < NCH; c++) {
                float v = dot(s.xn, t * H, outW, c * H, H) + outB[c];
                if (v > bv) { bv = v; best = c; }
            }
            res[t] = best;
        }
        return res;
    }
}
