package com.voicelock;

import java.util.Arrays;
import java.util.List;

public class Model {
    final List<float[][]> t;
    final int rate;
    final double mu;

    Model(List<float[][]> t, int rate, double mu) {
        this.t = t; this.rate = rate; this.mu = mu;
    }

    static int k(int others) { return Math.max(1, Math.min(3, others)); }

    static Model build(List<float[][]> t, int rate) {
        int n = t.size();
        double sum = 0;
        for (int i = 0; i < n; i++) {
            double[] d = new double[n - 1];
            int q = 0;
            for (int j = 0; j < n; j++) if (j != i) d[q++] = Dtw.dist(t.get(i), t.get(j));
            sum += meanSmallest(d, k(n - 1));
        }
        return new Model(t, rate, Math.max(sum / n, 1e-3));
    }

    /** score / typical owner score. ~1.0 = like the owner's own repetitions. Lower is closer. */
    double ratio(float[][] f) {
        int n = t.size();
        double[] d = new double[n];
        for (int i = 0; i < n; i++) d[i] = Dtw.dist(f, t.get(i));
        return meanSmallest(d, k(n - 1)) / mu;
    }

    static double meanSmallest(double[] d, int k) {
        double[] c = d.clone();
        Arrays.sort(c);
        double s = 0;
        for (int i = 0; i < k; i++) s += c[i];
        return s / k;
    }
}