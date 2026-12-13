package com.offline.audiostudio.dsp;

import com.offline.audiostudio.engine.MixSettings;

import java.util.Arrays;

/** שרשרת עיבוד: אקולייזר 3 תחומים, הדהוד, דיליי ומגביל עוצמה. */
public final class Effects {
    private static final float FS = AudioDecoder.SR;

    // ---------- Biquad ----------
    static final class Biquad {
        float b0 = 1, b1, b2, a1, a2;
        float z1L, z2L, z1R, z2R;

        void set(double b0, double b1, double b2, double a0, double a1, double a2) {
            this.b0 = (float) (b0 / a0); this.b1 = (float) (b1 / a0); this.b2 = (float) (b2 / a0);
            this.a1 = (float) (a1 / a0); this.a2 = (float) (a2 / a0);
        }

        void lowShelf(double f0, double g) {
            double A = Math.pow(10, g / 40), w = 2 * Math.PI * f0 / FS, c = Math.cos(w), s = Math.sin(w);
            double al = s / 2 * Math.sqrt(2), sa = 2 * Math.sqrt(A) * al;
            set(A * ((A + 1) - (A - 1) * c + sa), 2 * A * ((A - 1) - (A + 1) * c), A * ((A + 1) - (A - 1) * c - sa),
                    (A + 1) + (A - 1) * c + sa, -2 * ((A - 1) + (A + 1) * c), (A + 1) + (A - 1) * c - sa);
        }

        void highShelf(double f0, double g) {
            double A = Math.pow(10, g / 40), w = 2 * Math.PI * f0 / FS, c = Math.cos(w), s = Math.sin(w);
            double al = s / 2 * Math.sqrt(2), sa = 2 * Math.sqrt(A) * al;
            set(A * ((A + 1) + (A - 1) * c + sa), -2 * A * ((A - 1) + (A + 1) * c), A * ((A + 1) + (A - 1) * c - sa),
                    (A + 1) - (A - 1) * c + sa, 2 * ((A - 1) - (A + 1) * c), (A + 1) - (A - 1) * c - sa);
        }

        void peaking(double f0, double g, double Q) {
            double A = Math.pow(10, g / 40), w = 2 * Math.PI * f0 / FS, c = Math.cos(w), s = Math.sin(w);
            double al = s / (2 * Q);
            set(1 + al * A, -2 * c, 1 - al * A, 1 + al / A, -2 * c, 1 - al / A);
        }

        void process(float[] L, float[] R, int n) {
            float lz1 = z1L, lz2 = z2L, rz1 = z1R, rz2 = z2R;
            for (int i = 0; i < n; i++) {
                float x = L[i];
                float y = b0 * x + lz1;
                lz1 = b1 * x - a1 * y + lz2;
                lz2 = b2 * x - a2 * y;
                L[i] = y;
                x = R[i];
                y = b0 * x + rz1;
                rz1 = b1 * x - a1 * y + rz2;
                rz2 = b2 * x - a2 * y;
                R[i] = y;
            }
            z1L = lz1; z2L = lz2; z1R = rz1; z2R = rz2;
        }

        void reset() { z1L = z2L = z1R = z2R = 0; }
    }

    // ---------- Reverb (Freeverb) ----------
    static final class Comb {
        final float[] buf; int idx; float store;
        Comb(int size) { buf = new float[size]; }
        float process(float in, float fb, float d1, float d2) {
            float out = buf[idx];
            store = out * d2 + store * d1;
            buf[idx] = in + store * fb;
            if (++idx >= buf.length) idx = 0;
            return out;
        }
    }

    static final class AllPass {
        final float[] buf; int idx;
        AllPass(int size) { buf = new float[size]; }
        float process(float in) {
            float b = buf[idx];
            float out = -in + b;
            buf[idx] = in + b * 0.5f;
            if (++idx >= buf.length) idx = 0;
            return out;
        }
    }

    private static final int[] COMBS = {1116, 1188, 1277, 1356, 1422, 1491, 1557, 1617};
    private static final int[] APS = {556, 441, 341, 225};
    private static final int SPREAD = 23;

    private final Comb[] combL = new Comb[8], combR = new Comb[8];
    private final AllPass[] apL = new AllPass[4], apR = new AllPass[4];

    // ---------- Delay ----------
    private final float[] dlL = new float[(int) (FS * 1.2f)], dlR = new float[(int) (FS * 1.2f)];
    private int dlIdx;

    // ---------- Limiter ----------
    private float env = 1f;

    private final Biquad low = new Biquad(), mid = new Biquad(), high = new Biquad();
    private int eqVersion = -1;
    private boolean eqActive;

    public Effects() {
        for (int i = 0; i < 8; i++) { combL[i] = new Comb(COMBS[i]); combR[i] = new Comb(COMBS[i] + SPREAD); }
        for (int i = 0; i < 4; i++) { apL[i] = new AllPass(APS[i]); apR[i] = new AllPass(APS[i] + SPREAD); }
    }

    public void reset() {
        low.reset(); mid.reset(); high.reset();
        for (int i = 0; i < 8; i++) { Arrays.fill(combL[i].buf, 0); Arrays.fill(combR[i].buf, 0); combL[i].store = combR[i].store = 0; }
        for (int i = 0; i < 4; i++) { Arrays.fill(apL[i].buf, 0); Arrays.fill(apR[i].buf, 0); }
        Arrays.fill(dlL, 0); Arrays.fill(dlR, 0);
        env = 1f;
    }

    /** אקולייזר + הדהוד + דיליי + עוצמה כללית (ללא מגביל). */
    public void process(float[] L, float[] R, int n, MixSettings s) {
        if (s.eqVersion != eqVersion) {
            eqVersion = s.eqVersion;
            low.lowShelf(150, s.eqLow);
            mid.peaking(1000, s.eqMid, 0.8);
            high.highShelf(5000, s.eqHigh);
            eqActive = s.eqLow != 0 || s.eqMid != 0 || s.eqHigh != 0;
        }
        if (eqActive) {
            if (s.eqLow != 0) low.process(L, R, n);
            if (s.eqMid != 0) mid.process(L, R, n);
            if (s.eqHigh != 0) high.process(L, R, n);
        }
        if (s.reverbOn && s.reverbAmount > 0) {
            float fb = s.roomSize * 0.28f + 0.7f;
            float damp = 0.2f + 0.3f * (1f - s.roomSize);
            float d1 = damp, d2 = 1f - damp;
            float wet = s.reverbAmount * 1.2f;
            for (int i = 0; i < n; i++) {
                float in = (L[i] + R[i]) * 0.015f;
                float ol = 0, or = 0;
                for (int c = 0; c < 8; c++) {
                    ol += combL[c].process(in, fb, d1, d2);
                    or += combR[c].process(in, fb, d1, d2);
                }
                for (int a = 0; a < 4; a++) { ol = apL[a].process(ol); or = apR[a].process(or); }
                L[i] += ol * wet;
                R[i] += or * wet;
            }
        }
        if (s.delayOn && s.delayMix > 0) {
            int d = Math.max(1, Math.min(dlL.length - 1, (int) (s.delayMs * FS / 1000f)));
            float fb = s.delayFeedback, mix = s.delayMix;
            int len = dlL.length;
            for (int i = 0; i < n; i++) {
                int r = dlIdx - d; if (r < 0) r += len;
                float yl = dlL[r], yr = dlR[r];
                dlL[dlIdx] = L[i] + yr * fb; // פינג-פונג עדין
                dlR[dlIdx] = R[i] + yl * fb;
                L[i] += yl * mix;
                R[i] += yr * mix;
                if (++dlIdx >= len) dlIdx = 0;
            }
        }
        float g = s.masterGain;
        if (g != 1f) for (int i = 0; i < n; i++) { L[i] *= g; R[i] *= g; }
    }

    /** מגביל עוצמה ללא עיוות קטיעה. */
    public void limit(float[] L, float[] R, int n, boolean on) {
        final float ceil = 0.966f; // ‎-0.3dB
        for (int i = 0; i < n; i++) {
            float l = L[i], r = R[i];
            if (on) {
                float pk = Math.max(Math.abs(l), Math.abs(r));
                float target = pk > ceil ? ceil / pk : 1f;
                if (target < env) env = target; else env += (target - env) * 0.0003f;
                l *= env; r *= env;
            }
            if (l > 1f) l = 1f; else if (l < -1f) l = -1f;
            if (r > 1f) r = 1f; else if (r < -1f) r = -1f;
            L[i] = l; R[i] = r;
        }
    }
}
