package com.keyplayer.app.service;

public class VocalTest {
    static final int SR = 44100;

    static short[] make(int frames, double[] gl, double[] gr, double[] freqs, double[] amps) {
        short[] d = new short[frames * 2];
        for (int i = 0; i < frames; i++) {
            double l = 0, r = 0;
            for (int s = 0; s < freqs.length; s++) {
                double v = amps[s] * Math.sin(2 * Math.PI * freqs[s] * i / SR + s);
                l += v * gl[s];
                r += v * gr[s];
            }
            d[2 * i] = (short) Math.round(l * 32767);
            d[2 * i + 1] = (short) Math.round(r * 32767);
        }
        return d;
    }

    static short[] run(VocalEngine v, short[] in, int chunk) {
        short[] out = new short[in.length + 16384];
        int o = 0;
        short[] tmp = new short[8192];
        int frames = in.length / 2;
        short[] c = new short[chunk * 2];
        for (int p = 0; p < frames; p += chunk) {
            int n = Math.min(chunk, frames - p);
            System.arraycopy(in, p * 2, c, 0, n * 2);
            v.put(c, n);
            int g;
            while ((g = v.get(tmp, 4096)) > 0) { System.arraycopy(tmp, 0, out, o * 2, g * 2); o += g; }
        }
        v.flush();
        int g;
        while ((g = v.get(tmp, 4096)) > 0) { System.arraycopy(tmp, 0, out, o * 2, g * 2); o += g; }
        System.out.println("   frames in=" + frames + " out=" + o);
        return java.util.Arrays.copyOf(out, o * 2);
    }

    static double rms(short[] d, int ch, int from, int to) {
        double s = 0; int n = 0;
        for (int i = from; i < to; i++) { double x = d[2 * i + ch] / 32768.0; s += x * x; n++; }
        return Math.sqrt(s / n);
    }
    static double db(double a, double b) { return 20 * Math.log10((a + 1e-12) / (b + 1e-12)); }

    public static void main(String[] a) {
        int N = SR * 6;
        // vocal-like: 440, 880, 1320 centred. guitar 600Hz hard-left, 900Hz hard-right. bass 80Hz centred.
        double[] f = {440, 880, 1320, 600, 900, 80};
        double[] amp = {0.15, 0.1, 0.05, 0.15, 0.15, 0.2};
        double[] gl = {1, 1, 1, 1, 0, 1};
        double[] gr = {1, 1, 1, 0, 1, 1};
        short[] in = make(N, gl, gr, f, amp);

        for (int hq = 1; hq >= 0; hq--) {
            for (int mode = 1; mode <= 3; mode++) {
                VocalEngine v = new VocalEngine();
                v.init(SR, 2);
                v.setConfig(mode, true, hq == 1);
                v.reset();
                System.out.println("hq=" + (hq == 1) + " mode=" + mode);
                short[] out = run(v, in, 1000);
                int s = SR * 3, e = SR * 5;   // steady state window
                // bin-wise energy via Goertzel on L channel
                for (int k = 0; k < f.length; k++) {
                    double pin = goertzel(in, 0, s, e, f[k]);
                    double pout = goertzel(out, 0, s, e, f[k]);
                    double pinR = goertzel(in, 1, s, e, f[k]);
                    double poutR = goertzel(out, 1, s, e, f[k]);
                    System.out.printf("   f=%5.0f  L: %6.1f dB   R: %6.1f dB%n", f[k], db(pout, pin), db(poutR, pinR));
                }
                System.out.println("   mono=" + v.monoLike());
            }
        }
        // alignment + passthrough perfect reconstruction (mode 0)
        VocalEngine v0 = new VocalEngine();
        v0.init(SR, 2); v0.setConfig(0, true, true); v0.reset();
        short[] out0 = run(v0, in, 777);
        long maxDiff = 0;
        for (int i = 0; i < Math.min(in.length, out0.length); i++) maxDiff = Math.max(maxDiff, Math.abs(in[i] - out0[i]));
        System.out.println("passthrough maxDiff=" + maxDiff + " lenIn=" + in.length + " lenOut=" + out0.length);

        // fake mono
        double[] g1 = {1, 1, 1, 1, 1, 1};
        short[] mono = make(N, g1, g1, f, amp);
        VocalEngine vm = new VocalEngine();
        vm.init(SR, 2); vm.setConfig(2, true, true); vm.reset();
        short[] outm = run(vm, mono, 1000);
        System.out.println("fake-mono detected=" + vm.monoLike() + "  outRMS late=" + rms(outm, 0, SR * 4, SR * 5) + " inRMS=" + rms(mono, 0, SR * 4, SR * 5));

        // toggle on mid-stream: continuity check
        VocalEngine vt = new VocalEngine();
        vt.init(SR, 2); vt.setConfig(0, true, true); vt.reset();
        short[] tmp = new short[8192];
        short[] chunk = new short[2000];
        double maxJump = 0; double prev = 0; boolean first = true;
        for (int p = 0; p + 1000 <= N; p += 1000) {
            if (p == SR * 2) vt.setConfig(2, true, true);
            if (p == SR * 4) vt.setConfig(0, true, true);
            System.arraycopy(in, p * 2, chunk, 0, 2000);
            vt.put(chunk, 1000);
            int g;
            while ((g = vt.get(tmp, 4096)) > 0) {
                for (int i = 0; i < g; i++) {
                    double x = tmp[2 * i + 1] / 32768.0;
                    if (!first) maxJump = Math.max(maxJump, Math.abs(x - prev));
                    prev = x; first = false;
                }
            }
        }
        System.out.println("toggle maxSampleJump(R)=" + maxJump + " (signal max step ~" + (2 * Math.PI * 900 / SR * 0.15 + 2*Math.PI*80/SR*0.2 + 0.15*2*Math.PI*1320/SR*0) + ")");

        // timing
        VocalEngine vp = new VocalEngine();
        vp.init(SR, 2); vp.setConfig(2, true, true); vp.reset();
        long t0 = System.nanoTime();
        run(vp, make(SR * 30, gl, gr, f, amp), 4096);
        double sec = (System.nanoTime() - t0) / 1e9;
        System.out.println("30s of audio processed in " + sec + " s (hq)");
    }

    static double goertzel(short[] d, int ch, int from, int to, double freq) {
        double re = 0, im = 0;
        for (int i = from; i < to; i++) {
            double x = d[2 * i + ch] / 32768.0;
            double ph = 2 * Math.PI * freq * i / SR;
            re += x * Math.cos(ph); im += x * Math.sin(ph);
        }
        return Math.sqrt(re * re + im * im) * 2 / (to - from);
    }
}