package com.voicelock;

import java.util.Arrays;

public class Dtw {
    static double dist(float[][] a, float[][] b) {
        int n = a.length, m = b.length;
        if (n > 2 * m || m > 2 * n) return 1e9;
        int w = Math.max(Math.abs(n - m), Math.max(n, m) * 3 / 10) + 1;
        double INF = Double.MAX_VALUE / 4;
        double[] prev = new double[m + 1], cur = new double[m + 1];
        Arrays.fill(prev, INF);
        prev[0] = 0;
        for (int i = 1; i <= n; i++) {
            Arrays.fill(cur, INF);
            int center = (int) ((long) i * m / n);
            int lo = Math.max(1, center - w), hi = Math.min(m, center + w);
            for (int j = lo; j <= hi; j++) {
                double c = fd(a[i - 1], b[j - 1]);
                double best = prev[j];
                if (prev[j - 1] < best) best = prev[j - 1];
                if (cur[j - 1] < best) best = cur[j - 1];
                cur[j] = c + best;
            }
            double[] t = prev; prev = cur; cur = t;
        }
        double r = prev[m];
        if (r >= INF) return 1e9;
        return r / (n + m);
    }

    private static double fd(float[] x, float[] y) {
        double s = 0;
        for (int i = 0; i < x.length; i++) {
            double d = x[i] - y[i];
            s += d * d;
        }
        return Math.sqrt(s);
    }
}