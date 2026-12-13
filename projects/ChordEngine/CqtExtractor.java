package com.chordengine;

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
 * Constant-Q transform equivalent to librosa.cqt(sr=22050, n_bins=144, bins_per_octave=24,
 * hop_length=2048, fmin=C1), followed by log(|X| + 1e-6). Output is [frames][144].
 * Uses a sparse frequency-domain kernel stored in cqt_kernel.bin (built by python/make_kernel.py).
 */
public final class CqtExtractor {
    public static final int SAMPLE_RATE = 22050, HOP = 2048, BINS = 144;

    private final int fftSize, bins, hop;
    private final int[][] idx;
    private final float[][] kre, kim;
    private final Fft fft;

    public CqtExtractor(InputStream kernelStream) throws IOException {
        DataInputStream in = new DataInputStream(kernelStream);
        byte[] all = in.readAllBytes();
        ByteBuffer bb = ByteBuffer.wrap(all).order(ByteOrder.LITTLE_ENDIAN);
        fftSize = bb.getInt(); bins = bb.getInt(); hop = bb.getInt(); int sr = bb.getInt();
        if (bins != BINS || hop != HOP || sr != SAMPLE_RATE) throw new IOException("unexpected kernel params");
        idx = new int[bins][]; kre = new float[bins][]; kim = new float[bins][];
        for (int k = 0; k < bins; k++) {
            int c = bb.getInt();
            idx[k] = new int[c]; kre[k] = new float[c]; kim[k] = new float[c];
            for (int j = 0; j < c; j++) idx[k][j] = bb.getInt();
            for (int j = 0; j < c; j++) { kre[k][j] = bb.getFloat(); kim[k][j] = bb.getFloat(); }
        }
        fft = new Fft(fftSize);
    }

    public int frameCount(int samples) { return 1 + samples / hop; }

    /** @param pcm mono samples at 22050 Hz, range -1..1 */
    public float[][] compute(float[] pcm, int threads) throws Exception {
        final int frames = frameCount(pcm.length);
        final float[][] out = new float[frames][bins];
        final int half = fftSize / 2, pairs = (frames + 1) / 2;
        ExecutorService ex = Executors.newFixedThreadPool(Math.max(1, threads));
        try {
            List<Future<?>> fs = new ArrayList<>();
            int chunk = Math.max(1, pairs / (threads * 4));
            for (int p0 = 0; p0 < pairs; p0 += chunk) {
                final int a0 = p0, a1 = Math.min(pairs, p0 + chunk);
                fs.add(ex.submit((Callable<Void>) () -> {
                    double[] re = new double[fftSize], im = new double[fftSize];
                    for (int p = a0; p < a1; p++) {
                        int t0 = 2 * p, t1 = 2 * p + 1;
                        fill(re, pcm, t0 * hop - half);
                        if (t1 < frames) fill(im, pcm, t1 * hop - half); else java.util.Arrays.fill(im, 0);
                        fft.transform(re, im);          // z = a + j*b  ->  Z
                        project(re, im, out[t0], out[t1 < frames ? t1 : t0], t1 < frames);
                    }
                    return null;
                }));
            }
            for (Future<?> f : fs) f.get();
        } finally { ex.shutdown(); }
        return out;
    }

    private void fill(double[] dst, float[] pcm, int start) {
        for (int i = 0; i < fftSize; i++) {
            int s = start + i;
            dst[i] = (s >= 0 && s < pcm.length) ? pcm[s] : 0.0;
        }
    }

    /** Separates the two real signals packed in Z and applies the sparse kernel to each. */
    private void project(double[] zr, double[] zi, float[] outA, float[] outB, boolean hasB) {
        final int n = fftSize;
        for (int k = 0; k < bins; k++) {
            double ar = 0, ai = 0, br = 0, bi = 0;
            int[] ix = idx[k]; float[] wr = kre[k], wi = kim[k];
            for (int j = 0; j < ix.length; j++) {
                int f = ix[j], m = (n - f) & (n - 1);
                double z1r = zr[f], z1i = zi[f], z2r = zr[m], z2i = -zi[m];   // Z[f], conj(Z[N-f])
                double sAr = 0.5 * (z1r + z2r), sAi = 0.5 * (z1i + z2i);        // A[f]
                double dr = 0.5 * (z1r - z2r), di = 0.5 * (z1i - z2i);         // (Z - conj)/2
                double sBr = di, sBi = -dr;                                     // B[f] = d / j
                ar += wr[j] * sAr - wi[j] * sAi; ai += wr[j] * sAi + wi[j] * sAr;
                if (hasB) { br += wr[j] * sBr - wi[j] * sBi; bi += wr[j] * sBi + wi[j] * sBr; }
            }
            outA[k] = (float) Math.log(Math.sqrt(ar * ar + ai * ai) + 1e-6);
            if (hasB) outB[k] = (float) Math.log(Math.sqrt(br * br + bi * bi) + 1e-6);
        }
    }
}