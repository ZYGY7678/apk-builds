package com.voicelock;

public class Features {
    static final int NMEL = 26, NCEP = 12;

    /** MFCC c1..c12 (gain-invariant). Returns null if too short. */
    static float[][] extract(short[] pcm, int rate) {
        int flen = rate * 25 / 1000, hop = rate * 10 / 1000;
        if (pcm.length < flen + hop * 10) return null;
        int nfft = 1;
        while (nfft < flen) nfft <<= 1;
        int nfr = (pcm.length - flen) / hop + 1;

        double[] x = new double[pcm.length];
        x[0] = pcm[0];
        for (int i = 1; i < x.length; i++) x[i] = pcm[i] - 0.97 * pcm[i - 1];

        double[] win = new double[flen];
        for (int i = 0; i < flen; i++) win[i] = 0.54 - 0.46 * Math.cos(2 * Math.PI * i / (flen - 1));

        int nb = nfft / 2 + 1;
        double[][] fb = melBank(nfft, rate, 100, Math.min(rate / 2.0, 7000));
        double[][] dct = new double[NCEP][NMEL];
        for (int j = 0; j < NCEP; j++) {
            double lifter = 1 + 11 * Math.sin(Math.PI * (j + 1) / 22);
            for (int m = 0; m < NMEL; m++)
                dct[j][m] = lifter * Math.cos(Math.PI * (j + 1) * (m + 0.5) / NMEL);
        }

        float[][] out = new float[nfr][NCEP];
        double[] re = new double[nfft], im = new double[nfft], pw = new double[nb], le = new double[NMEL];
        for (int f = 0; f < nfr; f++) {
            int off = f * hop;
            for (int i = 0; i < nfft; i++) {
                re[i] = i < flen ? x[off + i] * win[i] : 0;
                im[i] = 0;
            }
            fft(re, im);
            for (int k = 0; k < nb; k++) pw[k] = re[k] * re[k] + im[k] * im[k];
            for (int m = 0; m < NMEL; m++) {
                double s = 0;
                for (int k = 0; k < nb; k++) s += fb[m][k] * pw[k];
                le[m] = Math.log(Math.max(s, 1e-8));
            }
            for (int j = 0; j < NCEP; j++) {
                double s = 0;
                for (int m = 0; m < NMEL; m++) s += dct[j][m] * le[m];
                out[f][j] = (float) s;
            }
        }
        return out;
    }

    private static double[][] melBank(int nfft, int rate, double lo, double hi) {
        int nb = nfft / 2 + 1;
        double mlo = mel(lo), mhi = mel(hi);
        double[] bins = new double[NMEL + 2];
        for (int i = 0; i < bins.length; i++) {
            double hz = imel(mlo + (mhi - mlo) * i / (NMEL + 1));
            bins[i] = hz * nfft / rate;
        }
        double[][] fb = new double[NMEL][nb];
        for (int m = 1; m <= NMEL; m++) {
            for (int k = 0; k < nb; k++) {
                if (k > bins[m - 1] && k <= bins[m]) fb[m - 1][k] = (k - bins[m - 1]) / (bins[m] - bins[m - 1]);
                else if (k > bins[m] && k < bins[m + 1]) fb[m - 1][k] = (bins[m + 1] - k) / (bins[m + 1] - bins[m]);
            }
        }
        return fb;
    }

    private static double mel(double f) { return 2595 * Math.log10(1 + f / 700); }
    private static double imel(double m) { return 700 * (Math.pow(10, m / 2595) - 1); }

    private static void fft(double[] re, double[] im) {
        int n = re.length;
        for (int i = 1, j = 0; i < n; i++) {
            int bit = n >> 1;
            for (; (j & bit) != 0; bit >>= 1) j ^= bit;
            j ^= bit;
            if (i < j) {
                double t = re[i]; re[i] = re[j]; re[j] = t;
                t = im[i]; im[i] = im[j]; im[j] = t;
            }
        }
        for (int len = 2; len <= n; len <<= 1) {
            double ang = -2 * Math.PI / len;
            double wr = Math.cos(ang), wi = Math.sin(ang);
            for (int i = 0; i < n; i += len) {
                double cr = 1, ci = 0;
                for (int k = 0; k < len / 2; k++) {
                    int a = i + k, b = i + k + len / 2;
                    double xr = re[b] * cr - im[b] * ci, xi = re[b] * ci + im[b] * cr;
                    re[b] = re[a] - xr; im[b] = im[a] - xi;
                    re[a] += xr; im[a] += xi;
                    double ncr = cr * wr - ci * wi;
                    ci = cr * wi + ci * wr;
                    cr = ncr;
                }
            }
        }
    }
}