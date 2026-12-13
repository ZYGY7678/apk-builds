package com.offline.audiostudio.dsp;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * מימוש Java טהור של רשת U-Net מסוג Spleeter (2 ערוצים: שירה / ליווי) – רץ מקומית על המעבד.
 * משקלי המודל (Deezer Spleeter, רישיון MIT) נטענים מקובץ assets בפורמט float16.
 * קלט: ספקטרוגרמת עוצמה סטריאו [T][F][2] (‏T,F כפולות של 64). פלט: מסכת סיגמואיד [T][F][2].
 */
public final class SpleeterNet {
    public static final int VOCALS = 0, ACCOMPANIMENT = 1;
    private static final int[] FILTERS = {16, 32, 64, 128, 256, 512};

    private static final class Net {
        float[][] encW = new float[6][], encB = new float[6][], encS = new float[6][], encH = new float[6][];
        float[][] decW = new float[6][], decB = new float[6][], decS = new float[6][], decH = new float[6][];
        float[] finW, finB;
    }

    private final Net[] nets = new Net[2];
    private final ExecutorService pool;
    private final int threads;

    public SpleeterNet(InputStream in) throws IOException {
        DataInputStream d = new DataInputStream(new java.io.BufferedInputStream(in, 1 << 16));
        byte[] magic = new byte[4];
        d.readFully(magic);
        if (magic[0] != 'S' || magic[1] != 'P' || magic[2] != 'L' || magic[3] != '1') throw new IOException("קובץ מודל פגום");
        for (int n = 0; n < 2; n++) {
            Net net = new Net();
            for (int l = 0; l < 6; l++) {
                net.encW[l] = read(d); net.encB[l] = read(d); net.encS[l] = read(d); net.encH[l] = read(d);
            }
            for (int l = 0; l < 6; l++) {
                net.decW[l] = read(d); net.decB[l] = read(d); net.decS[l] = read(d); net.decH[l] = read(d);
            }
            net.finW = read(d);
            net.finB = read(d);
            nets[n] = net;
        }
        threads = Math.max(1, Math.min(8, Runtime.getRuntime().availableProcessors()));
        pool = Executors.newFixedThreadPool(threads);
    }

    public void close() { pool.shutdownNow(); }

    private static float[] read(DataInputStream d) throws IOException {
        int n = Integer.reverseBytes(d.readInt());
        byte[] b = new byte[n * 2];
        d.readFully(b);
        float[] f = new float[n];
        for (int i = 0; i < n; i++) f[i] = half((b[2 * i] & 0xFF) | ((b[2 * i + 1] & 0xFF) << 8));
        return f;
    }

    static float half(int h) {
        int s = (h >> 15) & 1, e = (h >> 10) & 0x1F, m = h & 0x3FF;
        float v;
        if (e == 0) v = m * (1f / 16777216f);           // תת-נורמלי: m * 2^-24
        else if (e == 31) v = m == 0 ? Float.POSITIVE_INFINITY : Float.NaN;
        else v = Float.intBitsToFloat(((e - 15 + 127) << 23) | (m << 13));
        return s == 1 ? -v : v;
    }

    /** הרצת רשת: מחזיר מסכת סיגמואיד [T*F*2]. */
    public float[] mask(int which, float[] x, int T, int F) throws IOException {
        Net n = nets[which];
        float[][] raw = new float[6][];
        int[] hs = new int[7], ws = new int[7], cs = new int[7];
        hs[0] = T; ws[0] = F; cs[0] = 2;
        float[] h = x;
        for (int l = 0; l < 6; l++) {
            int oc = FILTERS[l];
            float[] c = conv5s2(h, hs[l], ws[l], cs[l], n.encW[l], n.encB[l], oc);
            hs[l + 1] = hs[l] / 2; ws[l + 1] = ws[l] / 2; cs[l + 1] = oc;
            raw[l] = c;
            if (l < 5) {
                float[] a = new float[c.length];
                float[] sc = n.encS[l], sh = n.encH[l];
                for (int i = 0, k = 0; i < c.length; i++) {
                    float v = c[i] * sc[k] + sh[k];
                    a[i] = v > 0 ? v : 0.2f * v;
                    if (++k == oc) k = 0;
                }
                h = a;
            }
        }
        float[] d = raw[5];
        int dh = hs[6], dw = ws[6], dc = cs[6];
        for (int l = 0; l < 6; l++) {
            int oc = l < 5 ? FILTERS[4 - l] : 1;
            float[] u = convT5s2(d, dh, dw, dc, n.decW[l], n.decB[l], oc);
            dh *= 2; dw *= 2;
            float[] sc = n.decS[l], sh = n.decH[l];
            for (int i = 0, k = 0; i < u.length; i++) {
                float v = u[i] > 0 ? u[i] : 0f;
                u[i] = v * sc[k] + sh[k];
                if (++k == oc) k = 0;
            }
            if (l < 5) {
                float[] r = raw[4 - l];
                int rc = cs[5 - l];
                int cc = rc + oc;
                float[] m = new float[dh * dw * cc];
                int px = dh * dw;
                for (int p = 0; p < px; p++) {
                    System.arraycopy(r, p * rc, m, p * cc, rc);
                    System.arraycopy(u, p * oc, m, p * cc + rc, oc);
                }
                d = m; dc = cc;
                raw[4 - l] = null;
            } else {
                d = u; dc = 1;
            }
        }
        return finalConv(d, dh, dw, n.finW, n.finB);
    }

    // ---------------- שכבות ----------------

    private interface RowJob { void rows(int r0, int r1); }

    private void parallel(int rows, final RowJob job) throws IOException {
        if (threads == 1 || rows < 4) { job.rows(0, rows); return; }
        int chunks = Math.min(rows, threads * 4);
        List<Future<?>> fs = new ArrayList<Future<?>>();
        for (int c = 0; c < chunks; c++) {
            final int r0 = rows * c / chunks, r1 = rows * (c + 1) / chunks;
            fs.add(pool.submit(new Runnable() { @Override public void run() { job.rows(r0, r1); } }));
        }
        try {
            for (Future<?> f : fs) f.get();
        } catch (Exception e) {
            throw new IOException("שגיאה בהרצת המודל: " + e.getMessage());
        }
    }

    /** Conv2D ‏5x5, צעד 2, ריפוד same (לפני=1). משקלים [kh][kw][ic][oc]. */
    private float[] conv5s2(final float[] in, final int H, final int W, final int C,
                            final float[] w, final float[] b, final int OC) throws IOException {
        final int OH = H / 2, OW = W / 2;
        final float[] out = new float[OH * OW * OC];
        parallel(OH, new RowJob() {
            @Override public void rows(int r0, int r1) {
                float[] acc = new float[OC];
                for (int i = r0; i < r1; i++) {
                    for (int j = 0; j < OW; j++) {
                        System.arraycopy(b, 0, acc, 0, OC);
                        for (int kh = 0; kh < 5; kh++) {
                            int y = 2 * i + kh - 1;
                            if (y < 0 || y >= H) continue;
                            for (int kw = 0; kw < 5; kw++) {
                                int x = 2 * j + kw - 1;
                                if (x < 0 || x >= W) continue;
                                int ib = (y * W + x) * C;
                                int wb = (kh * 5 + kw) * C * OC;
                                for (int c = 0; c < C; c++) {
                                    float v = in[ib + c];
                                    if (v == 0f) continue;
                                    int wo = wb + c * OC;
                                    for (int o = 0; o < OC; o++) acc[o] += v * w[wo + o];
                                }
                            }
                        }
                        System.arraycopy(acc, 0, out, (i * OW + j) * OC, OC);
                    }
                }
            }
        });
        return out;
    }

    /** Conv2DTranspose ‏5x5, צעד 2, ריפוד same. משקלים [kh][kw][ic][oc]. */
    private float[] convT5s2(final float[] in, final int H, final int W, final int C,
                             final float[] w, final float[] b, final int OC) throws IOException {
        final int OH = H * 2, OW = W * 2;
        final float[] out = new float[OH * OW * OC];
        parallel(OH, new RowJob() {
            @Override public void rows(int r0, int r1) {
                float[] acc = new float[OC];
                for (int y = r0; y < r1; y++) {
                    for (int x = 0; x < OW; x++) {
                        System.arraycopy(b, 0, acc, 0, OC);
                        // y = 2i + kh - 1  =>  kh ≡ (y+1) mod 2
                        for (int kh = (y + 1) & 1; kh < 5; kh += 2) {
                            int i = (y + 1 - kh) >> 1;
                            if (i < 0 || i >= H) continue;
                            for (int kw = (x + 1) & 1; kw < 5; kw += 2) {
                                int j = (x + 1 - kw) >> 1;
                                if (j < 0 || j >= W) continue;
                                int ib = (i * W + j) * C;
                                int wb = (kh * 5 + kw) * C * OC;
                                for (int c = 0; c < C; c++) {
                                    float v = in[ib + c];
                                    if (v == 0f) continue;
                                    int wo = wb + c * OC;
                                    for (int o = 0; o < OC; o++) acc[o] += v * w[wo + o];
                                }
                            }
                        }
                        System.arraycopy(acc, 0, out, (y * OW + x) * OC, OC);
                    }
                }
            }
        });
        return out;
    }

    /** Conv2D ‏4x4, הרחבה 2, צעד 1, same (לפני=3), ערוץ קלט 1 → 2, סיגמואיד. */
    private float[] finalConv(final float[] in, final int H, final int W, final float[] w, final float[] b) throws IOException {
        final float[] out = new float[H * W * 2];
        parallel(H, new RowJob() {
            @Override public void rows(int r0, int r1) {
                for (int y = r0; y < r1; y++) {
                    for (int x = 0; x < W; x++) {
                        float a0 = b[0], a1 = b[1];
                        for (int kh = 0; kh < 4; kh++) {
                            int yy = y + 2 * kh - 3;
                            if (yy < 0 || yy >= H) continue;
                            for (int kw = 0; kw < 4; kw++) {
                                int xx = x + 2 * kw - 3;
                                if (xx < 0 || xx >= W) continue;
                                float v = in[yy * W + xx];
                                int wo = (kh * 4 + kw) * 2;
                                a0 += v * w[wo];
                                a1 += v * w[wo + 1];
                            }
                        }
                        int o = (y * W + x) * 2;
                        out[o] = (float) (1.0 / (1.0 + Math.exp(-a0)));
                        out[o + 1] = (float) (1.0 / (1.0 + Math.exp(-a1)));
                    }
                }
            }
        });
        return out;
    }
}
