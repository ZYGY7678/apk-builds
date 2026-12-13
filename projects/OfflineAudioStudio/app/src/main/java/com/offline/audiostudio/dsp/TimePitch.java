package com.offline.audiostudio.dsp;

import java.util.Arrays;

/**
 * שינוי מהירות (Tempo) וסולם (Pitch) בזמן אמת ובאופן בלתי תלוי.
 * שלב 1: WSOLA – מתיחת זמן בלי לשנות גובה צליל (קצב tempo/pitch).
 * שלב 2: דגימה מחדש קובית בקצב pitch – משנה גובה ומהירות יחד.
 * התוצאה: מהירות = tempo, גובה = pitch.
 */
public final class TimePitch {
    public interface Source { void read(float[] l, float[] r, int n); }

    private static final int N = 2048, HS = N / 2, SEARCH = 400, OV = 1024, CHUNK = 1024;

    private final Source src;
    private final float[] win = new float[N];

    private float[] inL = new float[1 << 15], inR = new float[1 << 15];
    private long inStart;
    private int inLen;
    private double anaPos;
    private long prevPos;
    private boolean first = true;

    private final float[] accL = new float[N], accR = new float[N];
    private float[] fL = new float[1 << 14], fR = new float[1 << 14];
    private int fLen;

    private float[] rL = new float[1 << 14], rR = new float[1 << 14];
    private int rLen;
    private double rPos;

    private final float[] chL = new float[CHUNK], chR = new float[CHUNK];

    private double tempo = 1, pitch = 1;

    public TimePitch(Source src) {
        this.src = src;
        for (int i = 0; i < N; i++) win[i] = (float) (0.5 - 0.5 * Math.cos(2 * Math.PI * i / N));
        reset();
    }

    public void setParams(double tempo, double pitch) {
        this.tempo = tempo;
        this.pitch = pitch;
    }

    public void reset() {
        inStart = 0; inLen = 0; anaPos = 0; prevPos = 0; first = true;
        Arrays.fill(accL, 0); Arrays.fill(accR, 0);
        fLen = 0;
        rLen = 1; rL[0] = 0; rR[0] = 0; rPos = 1;
    }

    /** הערכת מספר פריימי המקור שנקראו אך טרם הושמעו. */
    public int latencySourceFrames() {
        double sp = tempo / pitch;
        double v = (inStart + inLen - anaPos) + (fLen + (rLen - rPos) + HS) * sp;
        return (int) Math.max(0, v);
    }

    private void ensureInput(long absEnd) {
        while (inStart + inLen < absEnd) {
            if (inLen + CHUNK > inL.length) {
                float[] nl = new float[inL.length * 2], nr = new float[inR.length * 2];
                System.arraycopy(inL, 0, nl, 0, inLen);
                System.arraycopy(inR, 0, nr, 0, inLen);
                inL = nl; inR = nr;
            }
            Arrays.fill(chL, 0); Arrays.fill(chR, 0);
            src.read(chL, chR, CHUNK);
            System.arraycopy(chL, 0, inL, inLen, CHUNK);
            System.arraycopy(chR, 0, inR, inLen, CHUNK);
            inLen += CHUNK;
        }
    }

    private void compact(long keepFrom) {
        int drop = (int) (keepFrom - inStart);
        if (drop <= 0) return;
        if (drop > inLen) drop = inLen;
        System.arraycopy(inL, drop, inL, 0, inLen - drop);
        System.arraycopy(inR, drop, inR, 0, inLen - drop);
        inLen -= drop;
        inStart += drop;
    }

    private float corr(long c, long natural, int step) {
        int ci = (int) (c - inStart), ni = (int) (natural - inStart);
        float s = 0, e = 1e-9f;
        for (int i = 0; i < OV; i += step) {
            float x = inL[ci + i] + inR[ci + i];
            float y = inL[ni + i] + inR[ni + i];
            s += x * y;
            e += x * x;
        }
        return s / (float) Math.sqrt(e);
    }

    private void wsolaStep() {
        double sp = tempo / pitch;
        long nominal = Math.round(anaPos);
        long chosen;
        if (first) {
            ensureInput(nominal + N);
            chosen = nominal;
            first = false;
        } else {
            long natural = prevPos + HS;
            long lo = Math.max(nominal - SEARCH, inStart);
            long hi = nominal + SEARCH;
            ensureInput(Math.max(hi, natural) + N);
            long best = Math.max(lo, Math.min(hi, nominal));
            float bestV = -Float.MAX_VALUE;
            for (long c = lo; c <= hi; c += 4) {
                float v = corr(c, natural, 4);
                if (v > bestV) { bestV = v; best = c; }
            }
            long rlo = Math.max(lo, best - 3), rhi = Math.min(hi, best + 3);
            bestV = -Float.MAX_VALUE;
            long refined = best;
            for (long c = rlo; c <= rhi; c++) {
                float v = corr(c, natural, 2);
                if (v > bestV) { bestV = v; refined = c; }
            }
            chosen = refined;
        }
        int ci = (int) (chosen - inStart);
        for (int i = 0; i < N; i++) {
            float w = win[i];
            accL[i] += w * inL[ci + i];
            accR[i] += w * inR[ci + i];
        }
        if (fLen + HS > fL.length) {
            float[] nl = new float[fL.length * 2], nr = new float[fR.length * 2];
            System.arraycopy(fL, 0, nl, 0, fLen);
            System.arraycopy(fR, 0, nr, 0, fLen);
            fL = nl; fR = nr;
        }
        System.arraycopy(accL, 0, fL, fLen, HS);
        System.arraycopy(accR, 0, fR, fLen, HS);
        fLen += HS;
        System.arraycopy(accL, HS, accL, 0, N - HS);
        System.arraycopy(accR, HS, accR, 0, N - HS);
        Arrays.fill(accL, N - HS, N, 0f);
        Arrays.fill(accR, N - HS, N, 0f);
        prevPos = chosen;
        anaPos += HS * sp;
        compact(Math.min((long) anaPos - SEARCH, prevPos + HS) - 8);
    }

    /** מילוי n פריימי פלט מעובדים. */
    public void read(float[] l, float[] r, int n) {
        final double p = pitch;
        for (int i = 0; i < n; i++) {
            while (rPos + 2 >= rLen) pullIntoResampler();
            int ip = (int) rPos;
            float f = (float) (rPos - ip);
            l[i] = StreamResampler.cubic(rL, ip, f);
            r[i] = StreamResampler.cubic(rR, ip, f);
            rPos += p;
        }
        int drop = (int) rPos - 1;
        if (drop > 0) {
            System.arraycopy(rL, drop, rL, 0, rLen - drop);
            System.arraycopy(rR, drop, rR, 0, rLen - drop);
            rLen -= drop;
            rPos -= drop;
        }
    }

    private void pullIntoResampler() {
        if (fLen == 0) wsolaStep();
        int take = fLen;
        if (rLen + take > rL.length) {
            int cap = Math.max(rL.length * 2, rLen + take);
            float[] nl = new float[cap], nr = new float[cap];
            System.arraycopy(rL, 0, nl, 0, rLen);
            System.arraycopy(rR, 0, nr, 0, rLen);
            rL = nl; rR = nr;
        }
        System.arraycopy(fL, 0, rL, rLen, take);
        System.arraycopy(fR, 0, rR, rLen, take);
        rLen += take;
        fLen = 0;
    }
}
