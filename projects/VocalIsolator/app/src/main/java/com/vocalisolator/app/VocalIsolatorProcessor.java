package com.vocalisolator.app;

/**
 * Classic (non-AI) vocal isolation:
 * 1. Mid extraction: mid = (L + R) / 2  -> keeps content that is panned center
 *    (vocals are usually mixed dead-center in most stereo recordings).
 * 2. Band-pass filter tuned to the human vocal range (~180Hz - 4500Hz)
 *    to further suppress bass/drums/cymbals that also happen to be centered.
 *
 * This is a DSP-only approach (no neural network), so it runs fine on
 * very old / low-power devices such as Android 4.4.4 (API 19).
 *
 * Quality note: this will not match AI-based separation (e.g. Demucs/MDX)
 * but is a reasonable classic approximation.
 */
public class VocalIsolatorProcessor {

    public interface ProgressListener {
        void onProgress(int percent);
    }

    // Simple biquad filter (Robert Bristow-Johnson cookbook formulas)
    private static class Biquad {
        double b0, b1, b2, a1, a2;
        double x1, x2, y1, y2;

        void highPass(double sampleRate, double freq, double q) {
            double w0 = 2 * Math.PI * freq / sampleRate;
            double alpha = Math.sin(w0) / (2 * q);
            double cosw0 = Math.cos(w0);
            double a0 = 1 + alpha;
            b0 = ((1 + cosw0) / 2) / a0;
            b1 = (-(1 + cosw0)) / a0;
            b2 = ((1 + cosw0) / 2) / a0;
            a1 = (-2 * cosw0) / a0;
            a2 = (1 - alpha) / a0;
        }

        void lowPass(double sampleRate, double freq, double q) {
            double w0 = 2 * Math.PI * freq / sampleRate;
            double alpha = Math.sin(w0) / (2 * q);
            double cosw0 = Math.cos(w0);
            double a0 = 1 + alpha;
            b0 = ((1 - cosw0) / 2) / a0;
            b1 = (1 - cosw0) / a0;
            b2 = ((1 - cosw0) / 2) / a0;
            a1 = (-2 * cosw0) / a0;
            a2 = (1 - alpha) / a0;
        }

        double process(double x0) {
            double y0 = b0 * x0 + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2;
            x2 = x1;
            x1 = x0;
            y2 = y1;
            y1 = y0;
            return y0;
        }
    }

    /**
     * @param wd       parsed WAV data
     * @param listener optional progress callback (0-100), may be null
     * @return mono short[] samples containing the isolated vocal signal
     */
    public static short[] isolateVocals(WavIO.WavData wd, ProgressListener listener) {
        int n = wd.left.length;
        double[] mid = new double[n];

        if (wd.numChannels == 2 && wd.right != null) {
            for (int i = 0; i < n; i++) {
                mid[i] = (wd.left[i] + wd.right[i]) / 2.0;
            }
        } else {
            for (int i = 0; i < n; i++) {
                mid[i] = wd.left[i];
            }
        }
        if (listener != null) listener.onProgress(30);

        // Band-pass: high-pass at 180Hz then low-pass at 4500Hz
        // covers the fundamental + main formants of most singing voices.
        Biquad hp = new Biquad();
        hp.highPass(wd.sampleRate, 180.0, 0.707);
        Biquad lp = new Biquad();
        lp.lowPass(wd.sampleRate, 4500.0, 0.707);

        double[] filtered = new double[n];
        for (int i = 0; i < n; i++) {
            double v = hp.process(mid[i]);
            v = lp.process(v);
            filtered[i] = v;
            if (listener != null && i % 50000 == 0) {
                int pct = 30 + (int) (60.0 * i / n);
                listener.onProgress(Math.min(pct, 90));
            }
        }

        // Normalize to avoid clipping / boost quiet result
        double maxAbs = 1.0;
        for (double v : filtered) {
            double a = Math.abs(v);
            if (a > maxAbs) maxAbs = a;
        }
        double targetPeak = 30000.0; // leave headroom under 32767
        double gain = targetPeak / maxAbs;

        short[] out = new short[n];
        for (int i = 0; i < n; i++) {
            double v = filtered[i] * gain;
            if (v > 32767) v = 32767;
            if (v < -32768) v = -32768;
            out[i] = (short) v;
        }
        if (listener != null) listener.onProgress(100);
        return out;
    }
}
