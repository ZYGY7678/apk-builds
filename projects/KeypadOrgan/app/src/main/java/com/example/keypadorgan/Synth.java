package com.example.keypadorgan;

import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;

/** Polyphonic wavetable synth with per-instrument envelopes and light reverb. */
public class Synth {
    public static final int SR = 22050, TS = 2048;
    public static final String[] NAMES = {"פסנתר", "אורגן", "פסנתר חשמלי", "גיטרה", "חליל", "סינתיסייזר", "תיבת נגינה"};

    // harmonic amplitudes: attack timbre (bright) and sustain timbre (mellow)
    static final float[][] BRIGHT = {
        {1, .6f, .45f, .3f, .2f, .12f, .08f, .05f},
        {1, .6f, .4f, .3f, .15f, .1f},
        {1, .1f, .05f, .35f, .02f, .1f},
        {1, .8f, .6f, .5f, .35f, .25f, .15f, .1f, .07f},
        {1, .1f, .15f, .03f},
        {1, .5f, .33f, .25f, .2f, .17f, .14f, .12f, .11f, .1f},
        {1, 0, 0, .5f, 0, 0, 0, .25f}};
    static final float[][] MELLOW = {
        {1, .3f, .08f, .03f},
        {1, .6f, .4f, .3f, .15f, .1f},
        {1, .05f},
        {1, .25f, .08f},
        {1, .1f, .15f, .03f},
        {1, .4f, .2f, .1f},
        {1, 0, 0, .1f}};
    // attack s, decay tau s, sustain, release s, timbre-fade tau s, detune
    static final float[][] P = {
        {.004f, 1.8f, 0f, .30f, .45f, .0012f},
        {.015f, 1f, 1f, .08f, 1f, 0f},
        {.004f, 1.5f, 0f, .25f, .6f, .0008f},
        {.003f, .9f, 0f, .18f, .15f, 0f},
        {.07f, 1f, 1f, .12f, 1f, 0f},
        {.02f, .8f, .8f, .15f, .8f, .004f},
        {.002f, .7f, 0f, .4f, .2f, 0f}};

    static final float[][] TA = new float[7][], TB = new float[7][];
    static {
        for (int i = 0; i < 7; i++) { TA[i] = table(BRIGHT[i]); TB[i] = table(MELLOW[i]); }
    }

    static float[] table(float[] h) {
        float[] t = new float[TS + 1];
        float mx = 0;
        for (int i = 0; i < TS; i++) {
            double s = 0;
            for (int n = 0; n < h.length; n++) s += h[n] * Math.sin(2 * Math.PI * (n + 1) * i / TS);
            t[i] = (float) s;
            mx = Math.max(mx, Math.abs(t[i]));
        }
        for (int i = 0; i < TS; i++) t[i] /= mx;
        t[TS] = t[0];
        return t;
    }

    static class V {
        boolean on, atk, rel;
        int key, inst;
        double p1, p2, inc, det;
        float env, blend, atkInc, dec, relMul, bm, sus;
    }

    final V[] vs = new V[12];
    final Object lock = new Object();
    final float[] d1 = new float[1873], d2 = new float[2791];
    int i1, i2;
    volatile boolean run;
    Thread th;

    public Synth() { for (int i = 0; i < vs.length; i++) vs[i] = new V(); }

    public void noteOn(int key, float f, int inst) {
        synchronized (lock) {
            V v = null;
            for (V x : vs) if (x.on && x.key == key) { v = x; break; }
            if (v == null) for (V x : vs) if (!x.on) { v = x; break; }
            if (v == null) for (V x : vs) if (x.rel) { v = x; break; }
            if (v == null) v = vs[0];
            float[] q = P[inst];
            v.on = true; v.atk = true; v.rel = false;
            v.key = key; v.inst = inst;
            v.p1 = 0; v.p2 = 0; v.env = 0; v.blend = 1;
            v.inc = f * TS / (double) SR;
            v.det = q[5];
            v.atkInc = 1f / (q[0] * SR);
            double tau = q[1] * Math.sqrt(262.0 / f);
            v.dec = (float) Math.exp(-1.0 / (tau * SR));
            v.sus = q[2];
            v.relMul = (float) Math.exp(-4.0 / (q[3] * SR));
            v.bm = (float) Math.exp(-1.0 / (q[4] * SR));
        }
    }

    public void noteOff(int key) {
        synchronized (lock) {
            for (V v : vs) if (v.on && v.key == key && !v.rel) { v.rel = true; v.atk = false; }
        }
    }

    static float lk(float[] t, double p) {
        int i = (int) p;
        float f = (float) (p - i);
        return t[i] + (t[i + 1] - t[i]) * f;
    }

    void mix(short[] out) {
        synchronized (lock) {
            for (int n = 0; n < out.length; n++) {
                float s = 0;
                for (V v : vs) {
                    if (!v.on) continue;
                    if (v.atk) {
                        v.env += v.atkInc;
                        if (v.env >= 1) { v.env = 1; v.atk = false; }
                    } else if (v.rel) {
                        v.env *= v.relMul;
                        if (v.env < .0005f) { v.on = false; continue; }
                    } else {
                        v.env *= v.dec;
                        if (v.env < v.sus) v.env = v.sus;
                        if (v.env < .0005f) { v.on = false; continue; }
                    }
                    v.blend *= v.bm;
                    float[] a = TA[v.inst], b = TB[v.inst];
                    float x = lk(a, v.p1) * v.blend + lk(b, v.p1) * (1 - v.blend);
                    v.p1 += v.inc;
                    if (v.p1 >= TS) v.p1 -= TS;
                    if (v.det > 0) {
                        float y = lk(a, v.p2) * v.blend + lk(b, v.p2) * (1 - v.blend);
                        v.p2 += v.inc * (1 + v.det);
                        if (v.p2 >= TS) v.p2 -= TS;
                        x = (x + y) * .5f;
                    }
                    s += x * v.env;
                }
                s *= .3f;
                float w1 = d1[i1], w2 = d2[i2];
                d1[i1] = s + w1 * .5f;
                d2[i2] = s + w2 * .45f;
                if (++i1 >= d1.length) i1 = 0;
                if (++i2 >= d2.length) i2 = 0;
                s += .18f * (w1 + w2);
                if (s > 1) s = 1;
                if (s < -1) s = -1;
                out[n] = (short) (s * 30000);
            }
        }
    }

    public void start() {
        if (run) return;
        run = true;
        th = new Thread(new Runnable() {
            public void run() {
                int mb = AudioTrack.getMinBufferSize(SR, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
                AudioTrack t = new AudioTrack(AudioManager.STREAM_MUSIC, SR, AudioFormat.CHANNEL_OUT_MONO,
                        AudioFormat.ENCODING_PCM_16BIT, Math.max(mb, 4096), AudioTrack.MODE_STREAM);
                t.play();
                short[] b = new short[256];
                while (run) { mix(b); t.write(b, 0, b.length); }
                t.stop();
                t.release();
            }
        });
        th.start();
    }

    public void stop() {
        run = false;
        if (th != null) try { th.join(); } catch (Exception e) { }
        synchronized (lock) { for (V v : vs) v.on = false; }
    }
}